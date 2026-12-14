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

import androidx.compose.foundation.text.KeyboardOptions
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import kotlin.math.*

@Composable fun ZoomCanvas(tap:()->Unit,turn:(Int)->Unit={},content:@Composable ()->Unit){
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val transform=rememberTransformableState { scale,offset,_ ->
        zoom=(zoom*scale).coerceIn(1f,6f)
        val x=bounds.width*(zoom-1)/2
        val y=bounds.height*(zoom-1)/2
        pan=Offset((pan.x+offset.x).coerceIn(-x,x),(pan.y+offset.y).coerceIn(-y,y))
    }
    val toggle by rememberUpdatedState(tap)
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged{bounds=it}
        .pointerInput(Unit){detectTapGestures(onTap={toggle()},onDoubleTap={zoom=if(zoom==1f)2.5f else 1f;pan=Offset.Zero})}
        .pointerInput(zoom==1f){
            if(zoom==1f) {
                var distance=0f
                detectHorizontalDragGestures(onDragStart={distance=0f},onDragEnd={
                    if(abs(distance)>70.dp.toPx()) turn(if(distance<0)1 else -1)
                }){_,dx->distance+=dx}
            }
        }.transformable(transform,canPan={zoom>1f}),contentAlignment=Alignment.Center){
        Box(Modifier.fillMaxSize().graphicsLayer{
            scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y
        }){content()}
    }
}

@Composable fun Pdf(doc:Doc,vm:FilesModel,bars:Boolean,tap:()->Unit){
    val resolver=LocalContext.current.contentResolver
    var page by remember { mutableIntStateOf(doc.page) }
    var total by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var jump by remember { mutableStateOf(false) }
    fun go(i:Int){if(i in 0 until total) page=i}
    LaunchedEffect(page){
        bitmap=null
        try {
            val (count,image)=withContext(Dispatchers.IO){
                val fd=requireNotNull(resolver.openFileDescriptor(Uri.parse(doc.uri),"r"))
                val pdf=try { PdfRenderer(fd) } catch(e:Exception){ fd.close();throw e }
                pdf.use {
                    val n=it.pageCount
                    n to it.openPage(page.coerceIn(0,n-1)).use { p ->
                        val scale=2600f/max(p.width,p.height)
                        Bitmap.createBitmap(max(1,(p.width*scale).toInt()),max(1,(p.height*scale).toInt()),Bitmap.Config.ARGB_8888).apply {
                            eraseColor(android.graphics.Color.WHITE)
                            p.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
            total=count;page=page.coerceAtMost(count-1);bitmap=image;vm.save(doc,page)
        } catch(e:CancellationException){ throw e } catch(e:Exception){failed=true}
    }
    Column {
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            val image=bitmap
            if(failed) Text("Не удалось прочитать PDF. Проверьте, не защищён ли файл паролем.",Modifier.padding(24.dp))
            else if(image==null) CircularProgressIndicator()
            else key(page){ZoomCanvas(tap,{go(page+it)}){Image(image.asImageBitmap(),doc.name,Modifier.fillMaxSize())}}
        }
        if(bars && total>0) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
            Action(Icons.Rounded.ChevronLeft,"Назад"){go(page-1)}
            TextButton({jump=true}){Text("${page+1} / $total")}
            Action(Icons.Rounded.ChevronRight,"Вперёд"){go(page+1)}
        }
    }
    if(jump){
        var input by remember { mutableStateOf("") }
        val target=input.toIntOrNull()?:0
        AlertDialog(onDismissRequest={jump=false},title={Text("Перейти к странице")},text={
            OutlinedTextField(input,{input=it},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),placeholder={Text("1 – $total")})
        },confirmButton={TextButton({go(target-1);jump=false},enabled=target in 1..total){Text("Перейти")}})
    }
}

