package app.fileopen

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.*

import android.net.Uri
import com.mjrfusion.docxion.bridge.*
import com.mjrfusion.docxion.callback.*
import com.mjrfusion.docxion.ui.compose.DocxionViewer
import java.io.File

@Composable fun Office(doc:Doc,vm:FilesModel,bars:Boolean){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var api by remember { mutableStateOf<DocxionWebViewApi?>(null) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var searching by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    val callbacks=remember {
        object:DocxionCallbacks,PaginationCallbacks {
            override fun onReady(timestamp:Long){ scope.launch {ready=true} }
            override fun onError(message:String,code:String?){scope.launch {failed=true}}
            override fun onPageChanged(page:Int,totalPages:Int){
                scope.launch {
                    val restore=total==0 && doc.page in 2..totalPages
                    total=totalPages
                    if(restore) (api as? PaginatedDocumentApi)?.goToPage(doc.page)
                    else { update(page); vm.save(doc,page) }
                }
            }
            fun update(value:Int){page=value}
        }
    }
    LaunchedEffect(ready){
        if(!ready) return@LaunchedEffect
        var temp:File?=null
        try {
            withContext(Dispatchers.IO){
                val file=File.createTempFile("reader-", "."+doc.name.substringAfterLast('.').lowercase(),ctx.cacheDir)
                temp=file
                requireNotNull(ctx.contentResolver.openInputStream(Uri.parse(doc.uri))).use { source ->
                    file.outputStream().use { source.copyTo(it) }
                }
            }
            api?.openFile(requireNotNull(temp).absolutePath)
            awaitCancellation()
        } catch(e:CancellationException){throw e}
        catch(e:Exception){failed=true}
        finally {temp?.delete()}
    }
    DisposableEffect(Unit){ onDispose { api?.destroy() } }
    Column {
        val search=api as? SearchableDocumentApi
        val pages=api as? PaginatedDocumentApi
        if(bars && searching) Row(verticalAlignment=Alignment.CenterVertically){
            TextField(input,{input=it},Modifier.weight(1f),singleLine=true,placeholder={Text("Найти текст")})
            Action(Icons.Rounded.Search,"Искать"){search?.search(input){}}
            Action(Icons.Rounded.KeyboardArrowDown,"Далее"){search?.goToNextMatch()}
            Action(Icons.Rounded.Close,"Закрыть"){searching=false;search?.clearSearch()}
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            DocxionViewer(Modifier.fillMaxSize(),callbacks){api=it}
            if(!ready) CircularProgressIndicator()
            if(failed) Surface(Modifier.fillMaxSize()){
                Text("Не удалось прочитать документ. Возможно, он повреждён или защищён паролем.",Modifier.padding(24.dp))
            }
        }
        if(bars) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
            Action(Icons.Rounded.Remove,"Уменьшить"){api?.zoomOut()}
            Action(Icons.Rounded.Add,"Увеличить"){api?.zoomIn()}
            if(search!=null && kind(doc.name)!=3) Action(Icons.Rounded.Search,"Поиск"){searching=true}
            if(total>1 && pages!=null){
                Action(Icons.Rounded.ChevronLeft,"Предыдущая"){pages.goToPage(maxOf(1,page-1))}
                Text("$page / $total")
                Action(Icons.Rounded.ChevronRight,"Следующая"){pages.goToPage(minOf(total,page+1))}
            }
        }
    }
}
