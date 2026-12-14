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

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import java.text.SimpleDateFormat
import java.util.*

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm by viewModels<FilesModel>()
        if(vm.current.value==null && intent.action==Intent.ACTION_VIEW) intent.data?.let { vm.open(it) }
        setContent {
            val theme by vm.theme.collectAsState(0)
            val doc by vm.current.collectAsState()
            val error by vm.error.collectAsState()
            val busy by vm.busy.collectAsState()
            PaperTheme(theme){
                val light=colors.background!=ink
                SideEffect {
                    val controller=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
                    controller.isAppearanceLightStatusBars=light
                    controller.isAppearanceLightNavigationBars=light
                }
                Box(Modifier.safeDrawingPadding()){
                    Home(vm,theme)
                    doc?.let { Reader(it,vm) }
                    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    error?.let {
                        AlertDialog(onDismissRequest={vm.error.value=null},text={Text(it)},
                            confirmButton={TextButton({vm.error.value=null}){Text("Понятно")}})
                    }
                }
            }
        }
    }
}

@Composable fun Action(icon:ImageVector,label:String,click:()->Unit){
    IconButton(click){ Icon(icon,label) }
}

@Composable fun Share(doc:Doc){
    val ctx=LocalContext.current
    Action(Icons.Rounded.Share,"Поделиться"){
        val uri=Uri.parse(doc.uri)
        runCatching {
            val send=Intent(Intent.ACTION_SEND).apply {
                type=types[doc.name.substringAfterLast('.').lowercase()] ?: "*/*"
                putExtra(Intent.EXTRA_STREAM,uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send,"Поделиться"))
        }.onFailure { Toast.makeText(ctx,"Нет доступа к файлу",Toast.LENGTH_SHORT).show() }
    }
}

@Composable fun Home(vm:FilesModel,theme:Int){
    val all by vm.db.all().collectAsState(emptyList())
    val path by vm.path.collectAsState()
    val entries by vm.entries.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var order by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var settings by rememberSaveable { mutableStateOf(false) }
    var sort by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<Doc?>(null) }
    val file=rememberLauncherForActivityResult(OpenDocument()){ it?.let { vm.open(it) } }
    val tree=rememberLauncherForActivityResult(OpenDocumentTree()){ it?.let { vm.open(it,true) } }
    val roots=tab==2 && path.isEmpty()
    val source=when(tab){
        0 -> all.filter{!it.folder && it.time>0}
        1 -> all.filter{it.star}
        else -> if(roots) all.filter{it.folder} else entries
    }
    val list=selectFiles(source,query,filter,order)
    val tabs=listOf("Главная","Избранное","Папки")
    fun reset(){query="";filter=0}
    fun up(){ reset(); vm.browse(path.dropLast(1)) }
    BackHandler(tab==2 && !roots){ up() }
    Column(Modifier.fillMaxSize()){
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            item {
                Row(verticalAlignment=Alignment.CenterVertically){
                    if(tab==2 && !roots) Action(Icons.AutoMirrored.Rounded.ArrowBack,"Назад"){up()}
                    else Image(painterResource(R.drawable.logo),null,Modifier.size(34.dp))
                    Text(if(tab==0)"FileOpener" else if(tab==2 && !roots) path.last().name else tabs[tab],
                        Modifier.weight(1f).padding(start=10.dp),style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Action(Icons.Rounded.Settings,"Настройки"){settings=true}
                }
            }
            item {
                TextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,shape=round,
                    placeholder={Text("Поиск по названию")}, leadingIcon={Icon(Icons.Rounded.Search,null)},
                    trailingIcon={if(query.isNotEmpty()) Action(Icons.Rounded.Close,"Очистить"){query=""}},
                    colors=TextFieldDefaults.colors(focusedContainerColor=colors.surfaceVariant,unfocusedContainerColor=colors.surfaceVariant,
                        focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent))
            }
            if(tab==0 || roots) item {
                Button({if(roots) tree.launch(null) else file.launch(types.values.distinct().toTypedArray())},
                    Modifier.fillMaxWidth().height(60.dp),shape=round,colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=ink)){
                    Icon(if(roots) Icons.Rounded.CreateNewFolder else Icons.Rounded.Add,null)
                    Text(if(roots)"Подключить папку" else "Открыть файл",Modifier.padding(start=10.dp),fontSize=16.sp)
                }
            }
            if(!roots) item {
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    categories.forEachIndexed { i,s ->
                        FilterChip(filter==i,{filter=i},{Text(s)},shape=round,
                            colors=FilterChipDefaults.filterChipColors(selectedContainerColor=gold,selectedLabelColor=ink))
                    }
                }
            }
            item {
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(tab==0)"Недавние" else "Файлы и папки",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=19.sp)
                    Box {
                        Action(Icons.AutoMirrored.Rounded.Sort,"Сортировка"){sort=true}
                        DropdownMenu(sort,{sort=false}){
                            listOf("По дате","По названию","По размеру").forEachIndexed { i,s ->
                                DropdownMenuItem({Text(if(i==order)"✓  "+s else s)},{order=i;sort=false})
                            }
                        }
                    }
                }
            }
            if(list.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical=32.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Icon(if(tab==1) Icons.Rounded.StarOutline else Icons.Rounded.FolderOpen,null,
                        Modifier.size(56.dp),tint=colors.primary)
                    Text(when{
                        query.isNotEmpty() || filter!=0 -> "Ничего не найдено"
                        tab==0 -> "Здесь появятся открытые файлы"
                        tab==1 -> "Отметьте файл звёздочкой"
                        roots -> "Выберите папку на устройстве"
                        else -> "Нет поддерживаемых файлов"
                    },Modifier.padding(top=12.dp),color=colors.onSurfaceVariant)
                }
            }
            items(list,key={it.uri}) { doc ->
                val star=all.any { it.uri==doc.uri && it.star }
                Row(Modifier.fillMaxWidth().background(colors.surfaceVariant,round).clickable {
                    if(doc.folder){reset(); vm.browse(path+doc)} else vm.open(Uri.parse(doc.uri))
                }.padding(start=12.dp,top=12.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
                    BadgeFile(doc)
                    Column(Modifier.weight(1f).padding(horizontal=10.dp)){
                        Text(doc.name,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(details(doc),fontSize=12.sp,color=colors.onSurfaceVariant,maxLines=1)
                    }
                    if(star) Icon(Icons.Rounded.Star,null,Modifier.size(18.dp),tint=colors.primary)
                    Action(Icons.Rounded.MoreVert,"Сведения"){info=doc}
                }
            }
        }
        NavigationBar(containerColor=colors.surfaceVariant,windowInsets=WindowInsets(0)){
            tabs.forEachIndexed { i,s ->
                NavigationBarItem(tab==i,{tab=i;reset()},icon={Icon(listOf(Icons.Rounded.Home,Icons.Rounded.Star,Icons.Rounded.Folder)[i],null)},
                    label={Text(s)},colors=NavigationBarItemDefaults.colors(indicatorColor=gold,selectedIconColor=ink))
            }
        }
    }
    info?.let { doc ->
        AlertDialog(onDismissRequest={info=null},title={Text(doc.name)},text={Text(details(doc))},
            confirmButton={TextButton({info=null}){Text("Закрыть")}},
            dismissButton={
                if(!doc.folder){
                    Action(if(all.any{it.uri==doc.uri && it.star}) Icons.Rounded.Star else Icons.Rounded.StarOutline,"Избранное"){vm.star(doc);info=null}
                    Share(doc)
                } else if(roots) TextButton({vm.unlink(doc);info=null}){Text("Отключить")}
            })
    }
    if(settings) AlertDialog(onDismissRequest={settings=false},title={Text("Настройки")},text={
        Column {
            Text("Тема оформления",fontWeight=FontWeight.Bold)
            listOf("Тёмная","Светлая","Как в системе").forEachIndexed { i,s ->
                Row(Modifier.fillMaxWidth().clickable{vm.setTheme(i)},verticalAlignment=Alignment.CenterVertically){
                    RadioButton(theme==i,{vm.setTheme(i)})
                    Text(s)
                }
            }
            HorizontalDivider()
            TextButton({vm.clear();settings=false}){Text("Очистить историю")}
            Text("Файлы и избранное сохранятся.",style=MaterialTheme.typography.bodyMedium)
        }
    },confirmButton={TextButton({settings=false}){Text("Готово")}})
}

@Composable fun details(d:Doc):String {
    val size=if(d.folder)"Папка" else if(d.size<0)"Документ" else Formatter.formatFileSize(LocalContext.current,d.size)
    return size+if(d.time>0) "  ·  "+SimpleDateFormat("dd.MM.yy, HH:mm",Locale.getDefault()).format(Date(d.time)) else ""
}

@Composable fun BadgeFile(d:Doc){
    val tint=listOf(gold,Color(0xFFFF6969),Color(0xFF669DFF),Color(0xFF49CD93),Color(0xFFFF8654),Color(0xFFB8A5E4),Color(0xFF65D6DA))[kind(d.name)]
    Box(Modifier.size(48.dp).background(tint.copy(alpha=.16f),RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){
        if(d.folder) Icon(Icons.Rounded.Folder,null,tint=colors.primary)
        else Text(d.name.substringAfterLast('.').uppercase(),fontSize=11.sp,fontWeight=FontWeight.Bold,
            color=if(colors.background==ink)tint else ink)
    }
}


