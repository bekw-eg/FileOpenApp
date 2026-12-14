package app.fileopen

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.*

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage

@Composable fun Reader(doc:Doc,vm:FilesModel){
    val view=LocalView.current
    val activity=LocalContext.current as MainActivity
    var bars by remember { mutableStateOf(true) }
    val all by vm.db.all().collectAsState(emptyList())
    val starred=all.any{it.uri==doc.uri && it.star}
    fun back(){
        if(!bars) bars=true
        else if(activity.intent.action==android.content.Intent.ACTION_VIEW) activity.finish()
        else vm.current.value=null
    }
    BackHandler { back() }
    DisposableEffect(bars){
        val controller=WindowCompat.getInsetsController(activity.window,view)
        val masks=WindowInsetsCompat.Type.systemBars()
        controller.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if(!bars) controller.hide(masks)
        onDispose { controller.show(masks) }
    }
    val toggle={bars=!bars}
    Surface(Modifier.fillMaxSize()){
        Column {
            if(bars) Row(verticalAlignment=Alignment.CenterVertically){
                Action(Icons.AutoMirrored.Rounded.ArrowBack,"Закрыть"){back()}
                Text(doc.name,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Bold)
                Action(if(starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,"Избранное"){vm.star(doc)}
                Share(doc)
                Action(Icons.Rounded.Fullscreen,"На весь экран",toggle)
            }
            Box(Modifier.weight(1f)){
                when(kind(doc.name)){
                    1 -> Pdf(doc,vm,bars,toggle)
                    2,3,4 -> Office(doc,vm,bars)
                    5 -> TextReader(doc,vm,bars,toggle)
                    6 -> ZoomCanvas(toggle){
                        var failed by remember { mutableStateOf(false) }
                        AsyncImage(Uri.parse(doc.uri),doc.name,Modifier.fillMaxSize(),onError={failed=true})
                        if(failed) Text("Не удалось прочитать изображение",Modifier.padding(24.dp))
                    }
                }
            }
        }
    }
}

