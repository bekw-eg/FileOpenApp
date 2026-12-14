package app.fileopen

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract as DC
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@Entity data class Doc(@PrimaryKey val uri:String, val name:String, val size:Long,
    val time:Long=0, val star:Boolean=false, val page:Int=0, val folder:Boolean=false)
@Dao interface Library {
    @Query("SELECT * FROM Doc ORDER BY time DESC") fun all(): Flow<List<Doc>>
    @Query("SELECT * FROM Doc WHERE uri=:uri") suspend fun find(uri:String):Doc?
    @Upsert suspend fun put(doc:Doc)
    @Query("UPDATE Doc SET page=:page WHERE uri=:uri") suspend fun position(uri:String,page:Int)
    @Query("UPDATE Doc SET time=0 WHERE folder=0") suspend fun clear()
    @Delete suspend fun forget(doc:Doc)
}
@Database(entities=[Doc::class], version=1, exportSchema=false)
abstract class DatabaseFile:RoomDatabase(){ abstract fun library():Library }
private val Application.settings by preferencesDataStore("preferences")
private val mode = intPreferencesKey("theme")

class FilesModel(private val app:Application):AndroidViewModel(app) {
    val db=Room.databaseBuilder(app,DatabaseFile::class.java,"library").build().library()
    val theme=app.settings.data.map { it[mode] ?: 0 }
    fun setTheme(value:Int) = viewModelScope.launch { app.settings.edit { it[mode]=value } }
    val current=MutableStateFlow<Doc?>(null)
    val error=MutableStateFlow<String?>(null)
    val busy=MutableStateFlow(false)
    val entries=MutableStateFlow<List<Doc>>(emptyList())
    val path=MutableStateFlow<List<Doc>>(emptyList())
    private val resolver=app.contentResolver
    private fun access(block:suspend ()->Unit) {
        if(busy.value) return
        busy.value=true
        viewModelScope.launch {
            try { withContext(Dispatchers.IO){ block() } }
            catch(e:Exception) {
                if(e is CancellationException) throw e
                error.value="Не удалось открыть файл или папку. Проверьте доступ и выберите заново."
            } finally { busy.value=false }
        }
    }
    fun open(uri:Uri,tree:Boolean=false) = access {
        require(uri.scheme=="content")
        runCatching { resolver.takePersistableUriPermission(uri,1) }
        val target=if(tree) DC.buildDocumentUriUsingTree(uri,DC.getTreeDocumentId(uri)) else uri
        var name=uri.lastPathSegment ?: "Документ"
        var size=-1L
        resolver.query(target,null,null,null,null)?.use { c ->
            if(c.moveToFirst()){
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf{it>=0}?.let{ name=c.getString(it) ?: name }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf{it>=0 && !c.isNull(it)}?.let{ size=c.getLong(it) }
            }
        }
        if(!tree) {
            if(kind(name)==0) {
                val ext=types.entries.find { it.value==resolver.getType(uri) }?.key
                if(ext==null){ error.value="Формат файла пока не поддерживается"; return@access }
                name+="."+ext
            }
            requireNotNull(resolver.openInputStream(uri)).close()
        }
        val old=db.find(uri.toString())
        val doc=Doc(uri.toString(),name,size,System.currentTimeMillis(),old?.star?:false,old?.page?:0,tree)
        db.put(doc)
        if(!tree) current.value=doc
    }
    fun browse(stack:List<Doc>) = access {
        val list=mutableListOf<Doc>()
        if(stack.isNotEmpty()){
            val u=Uri.parse(stack.last().uri)
            val id=if(stack.size==1) DC.getTreeDocumentId(u) else DC.getDocumentId(u)
            val cols=arrayOf("document_id","_display_name","_size","mime_type","last_modified")
            requireNotNull(resolver.query(DC.buildChildDocumentsUriUsingTree(u,id),cols,null,null,null)).use { c ->
                while(c.moveToNext()){
                    val folder=c.getString(3)==DC.Document.MIME_TYPE_DIR
                    val name=c.getString(1) ?: continue
                    if(folder || kind(name)!=0) list+=Doc(DC.buildDocumentUriUsingTree(u,c.getString(0)).toString(),
                        name,c.getLong(2),c.getLong(4),folder=folder)
                }
            }
        }
        entries.value=list
        path.value=stack
    }
    fun save(doc:Doc,page:Int) {
        current.update { if(it?.uri==doc.uri) it.copy(page=page) else it }
        viewModelScope.launch { db.position(doc.uri,page) }
    }
    fun star(doc:Doc) { viewModelScope.launch {
        val known=db.find(doc.uri) ?: doc.copy(time=0)
        db.put(known.copy(star=!known.star))
    } }
    fun clear() { viewModelScope.launch { db.clear() } }
    fun unlink(doc:Doc) { viewModelScope.launch(Dispatchers.IO) {
        db.forget(doc)
        runCatching { resolver.releasePersistableUriPermission(Uri.parse(doc.uri),1) }
    } }
}

