package com.digitalspace.app

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

private val orange=Color(0xFFF28A3A)
private val cream=Color(0xFFFFFAF4)
private val ink=Color(0xFF39312D)
private val muted=Color(0xFF8C8580)
data class Pic(val uri:Uri,val name:String,val size:Long,val hash:String)
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{Sponji()}}}

@Composable fun Sponji(){
 val ctx=androidx.compose.ui.platform.LocalContext.current
 val scope= rememberCoroutineScope()
 var tab by remember{mutableIntStateOf(0)}
 var busy by remember{mutableStateOf(false)}
 var done by remember{mutableStateOf(false)}
 var pics by remember{mutableStateOf<List<Pic>>(emptyList())}
 var groups by remember{mutableStateOf<List<List<Pic>>>(emptyList())}
 var big by remember{mutableStateOf<List<Pic>>(emptyList())}
 var selected by remember{mutableStateOf(setOf<Uri>())}
 var note by remember{mutableStateOf("Нажми «Начать проверку» — я поищу одинаковые фотографии.")}
 val perms=if(Build.VERSION.SDK_INT>=33) arrayOf(Manifest.permission.READ_MEDIA_IMAGES) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
 fun scan(){busy=true;scope.launch{val found=withContext(Dispatchers.IO){scanPics(ctx)};pics=found;groups=found.filter{it.hash.isNotBlank()}.groupBy{it.hash}.values.filter{it.size>1}.map{it.sortedBy{p->p.name}};big=found.filter{it.size>=20L*1024*1024}.sortedByDescending{it.size}.take(30);selected=groups.flatMap{it.drop(1)}.map{it.uri}.toSet();done=true;busy=false;note=if(groups.isEmpty())"Всё чисто! Дубликатов не найдено ✨" else "Найдено "+groups.sumOf{it.size-1}+" возможных копий. Проверь их перед удалением."}}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){r->if(r.values.any{it})scan()else note="Нужен доступ к фото для проверки."}
 val delete=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){r->if(r.resultCode==Activity.RESULT_OK){note="Удаление подтверждено.";scan()}else note="Удаление отменено."}
 MaterialTheme(colorScheme=lightColorScheme(primary=orange,background=cream,surface=Color.White,onSurface=ink)){
 Scaffold(containerColor=cream,bottomBar={NavigationBar(containerColor=Color.White){NavigationBarItem(tab==0,{tab=0},{Icon(Icons.Rounded.Home,null)},label={Text("Главная")});NavigationBarItem(tab==1,{tab=1},{Icon(Icons.Rounded.PhotoLibrary,null)},label={Text("Медиатека")});NavigationBarItem(tab==2,{tab=2},{Icon(Icons.Rounded.Settings,null)},label={Text("Настройки")})}}){pad->
 if(tab==0) Home(Modifier.padding(pad),busy,done,note,pics.size,groups.sumOf{it.size-1},big.size,{if(perms.all{ContextCompat.checkSelfPermission(ctx,it)==PackageManager.PERMISSION_GRANTED})scan()else permission.launch(perms)},{tab=1})
 else if(tab==1) Media(Modifier.padding(pad),done,busy,groups,big,selected,{u->selected=if(u in selected)selected-u else selected+u},{if(perms.all{ContextCompat.checkSelfPermission(ctx,it)==PackageManager.PERMISSION_GRANTED})scan()else permission.launch(perms)},{val list=pics.filter{it.uri in selected}.map{it.uri};if(list.isNotEmpty()&&Build.VERSION.SDK_INT>=30){val req=MediaStore.createDeleteRequest(ctx.contentResolver,list);delete.launch(IntentSenderRequest.Builder(req.intentSender).build())}else note="Выбери файлы. На Android ниже 11 удаление не поддерживается."})
 else Settings(Modifier.padding(pad))
 }}
}

@Composable fun Home(mod:Modifier,busy:Boolean,done:Boolean,note:String,count:Int,dups:Int,large:Int,scan:()->Unit,open:()->Unit){
 val s=remember{storage()}
 LazyColumn(mod.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
 item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Column{Text("Привет! Я Спонжи",fontSize=24.sp,fontWeight=FontWeight.Bold,color=ink);Text("Давай наведём порядок",color=muted)};Mascot(Modifier.size(82.dp))}}
 item{Card(shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(18.dp)){Text("Память телефона",fontSize=18.sp,fontWeight=FontWeight.SemiBold);Text(s.first+" свободно из "+s.second,color=orange,fontSize=21.sp,fontWeight=FontWeight.Bold);LinearProgressIndicator(progress={s.third},modifier=Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),color=orange);Text("Занято "+(s.third*100).toInt()+"%",color=muted,fontSize=12.sp)}}}
 item{Button(onClick=scan,enabled=!busy,modifier=Modifier.fillMaxWidth().height(56.dp),shape=RoundedCornerShape(20.dp),colors=ButtonDefaults.buttonColors(containerColor=orange)){if(busy)CircularProgressIndicator(Modifier.size(20.dp),color=Color.White,strokeWidth=2.dp)else Icon(Icons.Rounded.AutoFixHigh,null);Spacer(Modifier.width(8.dp));Text(if(busy)"Проверяю…" else if(done)"Проверить ещё раз" else "Начать проверку",fontSize=17.sp,fontWeight=FontWeight.Bold)}}
 item{Card(shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFFFFEEDC))){Text(note,Modifier.padding(15.dp),color=ink)}}
 item{Text("Результаты проверки",fontSize=18.sp,fontWeight=FontWeight.Bold)}
 item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Tile("Фото проверено",count.toString(),Icons.Rounded.Photo,Modifier.weight(1f));Tile("Возможные копии",dups.toString(),Icons.Rounded.ContentCopy,Modifier.weight(1f),open)}}
 item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Tile("Большие фото",large.toString(),Icons.Rounded.FolderOpen,Modifier.weight(1f),open);Tile("Удаление","с подтверждением",Icons.Rounded.VerifiedUser,Modifier.weight(1f))}}
 item{Text("Я ничего не удаляю сама: ты выбираешь файлы, а Android отдельно просит подтверждение.",fontSize=12.sp,color=muted)}
 }
}
@Composable fun Mascot(mod:Modifier){val t=rememberInfiniteTransition(label="bob");val bob by t.animateFloat(0f,5f,infiniteRepeatable(tween(1000),RepeatMode.Reverse),label="bob");Canvas(mod){val w=size.width;val h=size.height;drawCircle(Color(0xFFE8F4FF),w*.48f,Offset(w*.5f,h*.52f+bob));drawRoundRect(Color(0xFFFFD66B),Offset(w*.12f,h*.34f+bob),androidx.compose.ui.geometry.Size(w*.76f,h*.48f),androidx.compose.ui.geometry.CornerRadius(w*.17f));drawRoundRect(Color(0xFF9BCFFF),Offset(w*.12f,h*.25f+bob),androidx.compose.ui.geometry.Size(w*.76f,h*.3f),androidx.compose.ui.geometry.CornerRadius(w*.17f));listOf(.3f,.48f,.67f,.78f).forEach{drawCircle(Color(0xFF75B8F4),w*.035f,Offset(w*it,h*.4f+bob))};drawCircle(ink,w*.025f,Offset(w*.39f,h*.49f+bob));drawCircle(ink,w*.025f,Offset(w*.62f,h*.49f+bob));drawCircle(Color.White,w*.08f,Offset(w*.12f,h*.18f-bob*.3f));drawCircle(Color.White,w*.06f,Offset(w*.87f,h*.21f-bob*.3f))}}
@Composable fun Tile(title:String,value:String,icon:androidx.compose.ui.graphics.vector.ImageVector,mod:Modifier,click:(()->Unit)?=null){Card(mod.clickable(enabled=click!=null){click?.invoke()},shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(14.dp)){Icon(icon,null,tint=orange);Spacer(Modifier.height(6.dp));Text(value,fontWeight=FontWeight.Bold,fontSize=20.sp);Text(title,color=muted,fontSize=12.sp)}}}

@Composable fun Media(mod:Modifier,done:Boolean,busy:Boolean,groups:List<List<Pic>>,big:List<Pic>,selected:Set<Uri>,toggle:(Uri)->Unit,scan:()->Unit,remove:()->Unit){
 Column(mod.fillMaxSize().padding(horizontal=16.dp)){Text("Медиатека",Modifier.padding(top=18.dp),fontSize=24.sp,fontWeight=FontWeight.Bold);Text("Одинаковые и большие фотографии",color=muted);Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick=scan,enabled=!busy,modifier=Modifier.weight(1f)){Text("Сканировать")};Button(onClick=remove,enabled=selected.isNotEmpty(),modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=orange)){Text("Удалить ("+selected.size+")")}}
 if(!done)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Mascot(Modifier.size(110.dp));Text("Сначала запусти проверку",color=muted)}}
 else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=20.dp)){item{Text("Возможные дубликаты",fontWeight=FontWeight.Bold,fontSize=18.sp)};if(groups.isEmpty())item{Text("Дубликатов не найдено ✨",color=muted)};items(groups.flatten(),key={it.uri.toString()}){p->Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White).clickable{toggle(p.uri)}.padding(9.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(p.uri in selected,{toggle(p.uri)},colors=CheckboxDefaults.colors(checkedColor=orange));Column(Modifier.weight(1f)){Text(p.name,maxLines=1,fontWeight=FontWeight.Medium);Text(format(p.size),color=muted,fontSize=12.sp)}}};item{Spacer(Modifier.height(8.dp));Text("Большие фото (от 20 МБ)",fontWeight=FontWeight.Bold,fontSize=18.sp)};items(big,key={"big"+it.uri.toString()}){p->Row(Modifier.fillMaxWidth().background(Color.White,RoundedCornerShape(14.dp)).padding(12.dp)){Icon(Icons.Rounded.Image,null,tint=orange);Spacer(Modifier.width(10.dp));Column{Text(p.name,maxLines=1);Text(format(p.size),color=muted,fontSize=12.sp)}}}}
 }
}
@Composable fun Settings(mod:Modifier){Column(mod.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("Настройки",fontSize=24.sp,fontWeight=FontWeight.Bold);Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(16.dp)){Text("Безопасность",fontWeight=FontWeight.Bold);Text("Спонжи только находит файлы. Удаление выполняется после твоего выбора и подтверждения Android.",color=muted)}};Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.padding(16.dp)){Text("Спонжи · версия 1.1",fontWeight=FontWeight.Bold);Text("Мягкая уборка телефона без скрытого удаления.",color=muted)}}}}
private suspend fun scanPics(ctx:android.content.Context):List<Pic>{
    val base=MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val cols=arrayOf(MediaStore.Images.Media._ID,MediaStore.Images.Media.DISPLAY_NAME,MediaStore.Images.Media.SIZE)
    val raw= mutableListOf<Pic>()
    ctx.contentResolver.query(base,cols,null,null,MediaStore.Images.Media.DATE_ADDED+" DESC")?.use{c->
        val id=c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val name=c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val size=c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
        while(c.moveToNext()){
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val bytes=c.getLong(size)
            if(bytes>0L) raw.add(Pic(ContentUris.withAppendedId(base,c.getLong(id)),c.getString(name)?:"Фото",bytes,""))
        }
    }
    val candidateSizes=raw.groupingBy{it.size}.eachCount().filterValues{it>1}.keys
    val hashed= mutableMapOf<Uri,Pic>()
    for(p in raw.filter{it.size in candidateSizes}){
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        val hash=try{
            val md=MessageDigest.getInstance("SHA-256")
            ctx.contentResolver.openInputStream(p.uri)?.use{input->
                val b=ByteArray(65536)
                while(true){
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val n=input.read(b)
                    if(n<0) break
                    md.update(b,0,n)
                }
            }
            md.digest().joinToString(""){"%02x".format(it)}
        }catch(_:Exception){""}
        hashed[p.uri]=p.copy(hash=hash)
    }
    return raw.map{hashed[it.uri] ?: it}
}
private fun storage():Triple<String,String,Float>{return try{val s=StatFs(Environment.getDataDirectory().path);val t=s.totalBytes;val f=s.availableBytes;Triple(format(f),format(t),(1f-f.toFloat()/t).coerceIn(0f,1f))}catch(_:Exception){Triple("—","—",0f)}}
private fun format(n:Long):String{if(n<1024)return n.toString()+" Б";var x=n.toDouble();val u=listOf("КБ","МБ","ГБ","ТБ");var i=-1;do{x/=1024;i++}while(x>=1024&&i<u.lastIndex);return String.format(Locale.getDefault(),"%.1f %s",x,u[i])}
