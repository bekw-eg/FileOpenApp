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
import java.nio.charset.Charset

@Composable fun TextReader(doc:Doc,vm:FilesModel,bars:Boolean,tap:()->Unit){
    val ctx=LocalContext.current
    var size by remember { mutableIntStateOf(18) }
    var query by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val lines by produceState<List<String>?>(null){
        value=withContext(Dispatchers.IO){
            runCatching {
                val raw=requireNotNull(ctx.contentResolver.openInputStream(Uri.parse(doc.uri))).use { input ->
                    val bytes=java.io.ByteArrayOutputStream()
                    val buffer=ByteArray(8192)
                    while(true){
                        val n=input.read(buffer)
                        if(n<0) break
                        require(bytes.size()+n<=8388608)
                        bytes.write(buffer,0,n)
                    }
                    bytes.toByteArray()
                }
                val text=runCatching{ raw.decodeToString(throwOnInvalidSequence=true) }
                    .getOrElse{String(raw,Charset.forName("windows-1251"))}
                text.removePrefix("\uFEFF").lineSequence().flatMap {
                    if(it.isEmpty()) listOf("") else it.chunked(2048)
                }.toList()
            }.getOrElse { failed=true;emptyList() }
        }
    }
    val scroll=rememberLazyListState(doc.page)
    val matches=remember(lines,query){ if(query.isBlank()) emptyList() else lines?.indices?.filter{ lines!![it].contains(query,true) }.orEmpty() }
    val scope=rememberCoroutineScope()
    LaunchedEffect(scroll,lines){
        if(!lines.isNullOrEmpty()) snapshotFlow{scroll.firstVisibleItemIndex}.collect{vm.save(doc,it)}
    }
    Column {
        if(bars) Row(verticalAlignment=Alignment.CenterVertically){
            TextField(query,{query=it},Modifier.weight(1f),placeholder={Text("Поиск")},singleLine=true)
            Action(Icons.Rounded.Search,"Следующее совпадение"){
                scope.launch { (matches.firstOrNull{it>scroll.firstVisibleItemIndex} ?: matches.firstOrNull())?.let{scroll.scrollToItem(it)} }
            }
            TextButton({size=maxOf(12,size-2)}){Text("A−")}
            TextButton({size=minOf(40,size+2)}){Text("A+")}
        }
        if(failed) Text("Ошибка чтения. Для TXT поддерживаются файлы до 8 МБ.",Modifier.padding(16.dp))
        else if(lines==null) CircularProgressIndicator()
        else LazyColumn(Modifier.fillMaxSize(),state=scroll,contentPadding=PaddingValues(18.dp)){
            items(lines!!){line ->
                Text(line,Modifier.fillMaxWidth().clickable{tap()},fontSize=size.sp,lineHeight=(size*1.5).sp,
                    color=if(query.isNotBlank() && line.contains(query,true)) colors.primary else colors.onSurface)
            }
        }
    }
}
