package app.readmilton.study

import android.graphics.BitmapFactory
import java.util.zip.ZipFile
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.view.WindowCompat
import kotlinx.coroutines.*
import milton.*
import milton.State
import java.io.File
import java.util.UUID

private class Pages(val file:File):Pdf {
    private fun open()=PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY))
    override val count=open().use{it.pageCount}
    override suspend fun render(index:Int,width:Int)=withContext(Dispatchers.IO){
        open().use{doc->
            doc.openPage(index).use{page->
                val h=(width.toLong()*page.height/page.width).coerceIn(1,4000).toInt()
                val bitmap=Bitmap.createBitmap(width,h,Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap.asImageBitmap()
            }
        }
    }
}
class MainActivity:ComponentActivity(){
    private val prefs by lazy{getSharedPreferences("milton",MODE_PRIVATE)}
    private val shelf by lazy{File(filesDir,"books").apply{mkdirs()}}
    private fun cover(f:File,path:String):androidx.compose.ui.graphics.ImageBitmap? = runCatching {
        ZipFile(f).use { zip->
            val entry=requireNotNull(zip.getEntry(path))
            require(entry.size in 1..5_000_000L)
            val data=ByteArray(entry.size.toInt())
            java.io.DataInputStream(zip.getInputStream(entry)).use{it.readFully(data)}
            val options=BitmapFactory.Options().apply{inJustDecodeBounds=true;inSampleSize=1}
            BitmapFactory.decodeByteArray(data,0,data.size,options)
            require(options.outWidth in 1..12000 && options.outHeight in 1..12000)
            options.inJustDecodeBounds=false
            while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>560)options.inSampleSize*=2
            BitmapFactory.decodeByteArray(data,0,data.size,options)?.asImageBitmap()
        }
    }.getOrNull()
    private fun decode(f:File,title:String):Book {
        val pdf=if(f.extension=="pdf")Pages(f) else null
        val epub=if(f.extension=="epub")edition(f) else null
        val source=epub?.source ?: if(pdf==null) TextSource(f.readText().replace("\r","").trim()) else null
        val pages=if(source==null)emptyList() else splitPages(source.text)
        val b=Book(f.name,epub?.title.orEmpty().ifBlank{title},epub?.author.orEmpty().ifBlank{"On this device"},
            0,title,pages,pdf,source,epub?.cover?.let{cover(f,it)})
        require(b.count in 1..5000)
        return b
    }
    private var state:State?=null
    override fun onResume(){
        super.onResume()
        state?.systemReduce=!android.animation.ValueAnimator.areAnimatorsEnabled()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val s=State({prefs.getString(it,null)},{k,v->prefs.edit().putString(k,v).apply()}){
            window.decorView.performHapticFeedback(if(Build.VERSION.SDK_INT>=30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK)
        }
        state=s
        setContent {
            val scope=rememberCoroutineScope()
            LaunchedEffect(s.theme){
                WindowCompat.getInsetsController(window,window.decorView).apply{
                    isAppearanceLightStatusBars=s.theme<2
                    isAppearanceLightNavigationBars=s.theme<2
                }
            }
            LaunchedEffect(Unit){
                val stored=withContext(Dispatchers.IO){
                    shelf.listFiles().orEmpty().sortedByDescending{it.lastModified()}.mapNotNull{f->
                        val title=prefs.getString("title:"+f.name,null)?:return@mapNotNull null
                        runCatching{decode(f,title)}.getOrNull()
                    }
                }
                s.books.addAll(0,stored)
                savedInstanceState?.getString("book")?.let{id->s.books.find{it.id==id}?.let{s.open(it)}}
            }
            val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
                if(uri!=null)scope.launch {
                    s.message="Opening file…"
                    try {
                        val b=withContext(Dispatchers.IO){
                            val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                                if(it.moveToFirst())it.getString(0) else null
                            }?:"Imported book"
                            val pdf=contentResolver.getType(uri)=="application/pdf"||name.endsWith(".pdf",true)
                            val epub=contentResolver.getType(uri)=="application/epub+zip"||name.endsWith(".epub",true)
                            val limit=if(pdf||epub)32*1024*1024 else 1024*1024
                            val f=File(shelf,UUID.randomUUID().toString()+if(pdf)".pdf" else if(epub)".epub" else ".txt")
                            try{
                                contentResolver.openInputStream(uri)!!.use{input->
                                    f.outputStream().use{output->
                                        val buf=ByteArray(65536)
                                        var total=0
                                        while(true){
                                            val n=input.read(buf)
                                            if(n<0)break
                                            total+=n
                                            require(total<=limit)
                                            output.write(buf,0,n)
                                        }
                                    }
                                }
                                decode(f,name.substringBeforeLast('.')).also{prefs.edit().putString("title:"+f.name,it.title).apply()}
                            }catch(e:Exception){f.delete();throw e}
                        }
                        s.books.add(0,b)
                        s.message=""
                        s.open(b)
                    }catch(e:CancellationException){throw e}
                    catch(e:Exception){s.message="Try an unlocked PDF or text EPUB under 32 MB, or TXT under 1 MB."}
                }
            }
            BackHandler(s.reader!=null||s.panel!=null||s.tab!=0){s.back()}
            Milton(s){picker.launch(arrayOf("application/pdf","text/plain","application/epub+zip"))}
        }
    }
    override fun onSaveInstanceState(outState:Bundle){
        outState.putString("book",state?.reader?.id)
        super.onSaveInstanceState(outState)
    }
}
