package app.readmilton.study

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import java.io.IOException
import java.io.StringWriter
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import milton.*

/** One open renderer and one open text document, shared by every PDF. */
internal class PdfEngine {
    val pool=PagePool((Runtime.getRuntime().maxMemory()/8).coerceAtMost(36L*1024*1024))
    private var active:File?=null
    private var renderer:PdfRenderer?=null
    private val reading=Mutex()
    private var source:File?=null
    private var text:PDDocument?=null
    /** A file PDFBox gave up on. Reading it again for every page would only cost time and battery. */
    private var broken:File?=null

    fun open(file:File):PdfRenderer {
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        return try { PdfRenderer(fd) } catch(e:Exception){fd.close();throw e}
    }
    // Called only under the pool's renderer mutex, never on the UI thread.
    fun document(file:File):PdfRenderer {
        if(active!=file || renderer==null){
            close()
            renderer=open(file)
            active=file
        }
        return checkNotNull(renderer)
    }
    fun close(){
        renderer?.close()
        renderer=null
        active=null
    }
    /** Parsing a large file takes far longer than reading a page, so keep the last one. */
    suspend fun <T> read(file:File,block:CoroutineScope.(PDDocument)->T):T=withContext(Dispatchers.IO){
        reading.withLock{
            ensureActive()
            if(broken==file)throw IOException("Unreadable text")
            try{
                if(source!=file||text==null){
                    closeText()
                    text=try{PDDocument.load(file,MemoryUsageSetting.setupMixed(16L*1024*1024))}
                        catch(e:Exception){broken=file;throw e}
                        catch(e:StackOverflowError){broken=file;throw e}
                    source=file
                }
                block(checkNotNull(text))
            }catch(e:OutOfMemoryError){
                // One damaged or enormous page must not end the app. Give back what can be made again.
                closeText()
                pool.clear()
                throw IOException("Not enough memory for this page",e)
            }catch(e:StackOverflowError){throw IOException("Nested too deeply",e)}
        }
    }
    private fun closeText(){
        runCatching{text?.close()}
        text=null
        source=null
    }
    /** Listening with the screen off still needs the text, and opening a long book again is slow. */
    suspend fun release(keepText:Boolean=false){
        pool.releaseRenderer(::close)
        if(!keepText)withContext(Dispatchers.IO){reading.withLock{closeText();broken=null}}
    }
    fun bitmap(w:Int,h:Int):Bitmap {
        val made=try{Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)}catch(_:OutOfMemoryError){
            pool.clear()
            try{Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)}catch(e:OutOfMemoryError){throw IOException("Not enough memory for this page",e)}
        }
        return made.apply{eraseColor(android.graphics.Color.WHITE)}
    }
}

internal class Pages(val file:File,val engine:PdfEngine):Pdf {
    @Volatile private var firstRatio=1.414f
    private val ratios=java.util.concurrent.ConcurrentHashMap<Int,Float>()
    override val count=try{engine.open(file)}catch(_:SecurityException){throw Refused("This PDF is locked with a password")}.use{pdf->
        if(pdf.pageCount>0)pdf.openPage(0).use{firstRatio=it.height.toFloat()/it.width.coerceAtLeast(1)}
        if(pdf.pageCount>5000)throw Refused("This PDF has more than 5,000 pages")
        pdf.pageCount
    }
    // Leave room for the current page, its neighbors and small thumbnails.
    override val baseWidth=when {
        engine.pool.budget<14L*1024*1024->720
        engine.pool.budget<22L*1024*1024->900
        else->1080
    }
    override fun ratio(index:Int)=ratios[index]?:firstRatio
    override suspend fun extract(index:Int)=engine.read(file){doc->
        check(doc.currentAccessPermission.canExtractContent())
        PDFTextStripper().apply{
            startPage=index+1;endPage=index+1;sortByPosition=true
        }.getText(doc).replace(Regex("-\\r?\\n(?=[a-z])"),"")
    }
    private fun key(index:Int,width:Int)=PageKey(file.name,index,width)
    override fun cached(index:Int,width:Int)=engine.pool.peek(key(index,width))
    override suspend fun render(index:Int,width:Int)=engine.pool.load(key(index,width)){
        engine.document(file).openPage(index).use{page->
            ratios[index]=page.height.toFloat()/page.width.coerceAtLeast(1)
            // A long strip such as a receipt gets narrower at the height limit. It must not be squashed.
            val tall=width.toLong()*page.height/page.width.coerceAtLeast(1)
            val bitmap=if(tall<=4000)engine.bitmap(width,tall.toInt().coerceAtLeast(1))
                else engine.bitmap((width*4000L/tall).toInt().coerceAtLeast(1),4000)
            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }
    override suspend fun tile(index:Int,box:Rect,width:Int):ImageBitmap?=engine.pool.direct{
        engine.document(file).openPage(index).use{page->
            val scale=width.toFloat()/page.width
            val w=(box.width*width).roundToInt().coerceIn(1,4096)
            val h=(box.height*page.height*scale).roundToInt().coerceIn(1,4096)
            if(w.toLong()*h>16_000_000)return@use null
            val bitmap=engine.bitmap(w,h)
            page.render(bitmap,null,Matrix().apply{
                setScale(scale,scale)
                postTranslate(-box.left*width,-box.top*page.height*scale)
            },PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }

    // Small LRU. A dense page is roughly 100 KB once analyzed.
    private val layers=LinkedHashMap<Int,PageText>()
    private fun keep(index:Int,text:PageText)=synchronized(layers){
        layers.remove(index)
        while(layers.size>=14)layers.remove(layers.keys.first())
        layers[index]=text
    }
    private val edges=java.util.concurrent.ConcurrentHashMap<Int,Set<String>>()
    override fun known(index:Int)=synchronized(layers){layers[index]}
    override suspend fun layer(index:Int):PageText? {
        known(index)?.let{return it.takeIf{t->t.rows.isNotEmpty()}}
        val result=engine.read(file){doc->
            known(index)?:run{
                if(!doc.currentAccessPermission.canExtractContent())return@run PageText("",FloatArray(0),emptyList())
                fun scan(n:Int)=PageScan(doc.getPage(n)).also{edges[n]=it.edges()}
                val page=scan(index)
                // Running heads alternate on facing pages, so look two pages away as well.
                val near=listOf(index-2,index-1,index+1,index+2).filter{it in 0 until count}
                // A skipped page stops here instead of keeping the next one waiting.
                near.filter{!edges.containsKey(it)}.forEach{ensureActive();runCatching{scan(it)}}
                analyze(page.glyphs,page.ratio,page.figures(),near.flatMap{edges[it].orEmpty()}.toSet())
            }.also{keep(index,it)}
        }
        return result.takeIf{it.rows.isNotEmpty()}
    }
    override suspend fun outline():List<Heading> = engine.read(file){doc->
        val root=doc.documentCatalog.documentOutline?:return@read emptyList()
        val pages=HashMap<COSBase,Int>()
        doc.pages.forEachIndexed{i,p->pages[p.cosObject]=i}
        val out=mutableListOf<Heading>()
        fun walk(item:com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem?,depth:Int){
            var node=item
            var guard=0
            while(node!=null && out.size<2000 && guard++<2000){
                val page=runCatching{node!!.findDestinationPage(doc)}.getOrNull()?.let{pages[it.cosObject]}
                val title=node.title.orEmpty().replace(Regex("\\s+")," ").trim().take(200)
                if(page!=null&&title.isNotEmpty())out.add(Heading(page,"\t".repeat(depth.coerceAtMost(4))+title))
                if(depth<6)walk(node.firstChild,depth+1)
                node=node.nextSibling
            }
        }
        walk(root.firstChild,0)
        out
    }
}

/** Collects glyphs with their positions, and the bounds of images and drawings. */
private class PageScan(page:PDPage):PDFTextStripper(){
    val glyphs=ArrayList<Glyph>()
    private val crop=page.cropBox
    private val turn=((page.rotation%360)+360)%360
    private val sideways=turn==90||turn==270
    private val pageWidth=(if(sideways)crop.height else crop.width).coerceAtLeast(1f)
    val ratio=(if(sideways)crop.width else crop.height)/pageWidth
    private val columns=48
    private val lines=(columns*ratio).roundToInt().coerceIn(8,240)
    private val ink=BooleanArray(columns*lines)
    private var path:Rect?=null
    private val fonts=HashMap<Any,Int>()

    init {
        startPage=0
        endPage=Int.MAX_VALUE
        output=StringWriter()
        processPage(page)
    }
    override fun processTextPosition(t:TextPosition){
        val value=t.unicode?:return
        if(glyphs.size>=60000)return
        // Labels running up the side of a chart are never part of the prose.
        if(((t.dir-turn)%360).toInt()!=0)return
        val size=(t.fontSizeInPt.takeIf{it>.5f}?:t.height*1.4f)/pageWidth
        val x=t.x/pageWidth
        val y=t.y/pageWidth
        val font=t.font
        val style=fonts.getOrPut(font){
            val name=font.name.orEmpty().lowercase()
            val desc=runCatching{font.fontDescriptor}.getOrNull()
            var flags=0
            if(listOf("mono","courier","consol","code","cmtt","typewriter","menlo").any{it in name}||desc?.isFixedPitch==true)flags=flags or 1
            if(listOf("bold","black","heavy","cmbx","semib").any{it in name}||(desc?.fontWeight?:0f)>=600f)flags=flags or 2
            if(listOf("cmmi","cmsy","cmex","math","msbm","msam","symbol").any{it in name})flags=flags or 4
            flags
        }
        glyphs.add(Glyph(value,x,y-size*.76f,x+t.width/pageWidth,y+size*.22f,size,style and 1!=0,style and 2!=0,style and 4!=0))
    }
    /** Convert user space to rotated, top-left page-width units. */
    private fun point(px:Float,py:Float):Pair<Float,Float> {
        val p=graphicsState.currentTransformationMatrix.transformPoint(px,py)
        val x=p.x-crop.lowerLeftX
        val y=p.y-crop.lowerLeftY
        return when(turn){
            90->y/pageWidth to x/pageWidth
            180->(crop.width-x)/pageWidth to y/pageWidth
            270->(crop.height-y)/pageWidth to (crop.width-x)/pageWidth
            else->x/pageWidth to (crop.height-y)/pageWidth
        }
    }
    private fun extend(px:Float,py:Float){
        val (x,y)=point(px,py)
        val r=path
        path=if(r==null)Rect(x,y,x,y) else Rect(minOf(r.left,x),minOf(r.top,y),maxOf(r.right,x),maxOf(r.bottom,y))
    }
    private fun paint(r:Rect){
        // Skip full-page backgrounds, and rules above footnotes or below headings.
        if(r.width>.9f&&r.height>.8f*ratio)return
        if(r.height<.004f&&r.width>.2f)return
        val a=(r.left*columns).toInt().coerceIn(0,columns-1)
        val b=(r.right*columns).toInt().coerceIn(0,columns-1)
        val c=(r.top/ratio*lines).toInt().coerceIn(0,lines-1)
        val d=(r.bottom/ratio*lines).toInt().coerceIn(0,lines-1)
        for(y in c..d)for(x in a..b)ink[y*columns+x]=true
    }
    override fun processOperator(op:Operator,args:MutableList<COSBase>){
        runCatching{
            fun n(i:Int)=(args[i] as COSNumber).floatValue()
            when(op.name){
                "re"->{extend(n(0),n(1));extend(n(0)+n(2),n(1)+n(3))}
                "m","l"->extend(n(0),n(1))
                "c"->{extend(n(0),n(1));extend(n(2),n(3));extend(n(4),n(5))}
                "v","y"->{extend(n(0),n(1));extend(n(2),n(3))}
                "S","s","f","F","f*","B","B*","b","b*"->{path?.let(::paint);path=null}
                "n"->path=null
                "Do"->if(resources.isImageXObject(args[0] as COSName)){
                    path=null
                    for((x,y) in listOf(0f to 0f,1f to 0f,0f to 1f,1f to 1f))extend(x,y)
                    path?.let(::paint)
                    path=null
                }
            }
        }
        super.processOperator(op,args)
    }
    /** Join painted cells that touch and keep areas large enough to be a figure or table. */
    fun figures():List<Rect> {
        val seen=BooleanArray(ink.size)
        val out=mutableListOf<Rect>()
        val queue=IntArray(ink.size)
        for(start in ink.indices){
            if(!ink[start]||seen[start])continue
            var head=0
            var tail=0
            queue[tail++]=start
            seen[start]=true
            var a=columns;var b=0;var c=lines;var d=0
            while(head<tail){
                val i=queue[head++]
                val x=i%columns
                val y=i/columns
                a=minOf(a,x);b=maxOf(b,x);c=minOf(c,y);d=maxOf(d,y)
                for(v in maxOf(0,y-2)..minOf(lines-1,y+2))for(u in maxOf(0,x-2)..minOf(columns-1,x+2)){
                    val k=v*columns+u
                    if(ink[k]&&!seen[k]){seen[k]=true;queue[tail++]=k}
                }
            }
            val r=Rect(a.toFloat()/columns,c*ratio/lines,(b+1f)/columns,(d+1)*ratio/lines)
            if(r.width>.12f&&r.height>.05f)out.add(r)
        }
        return out
    }
    fun edges():Set<String> = glyphs.filter{it.bottom<ratio*.075f||it.top>ratio*.925f}
        .groupBy{(it.bottom*200).roundToInt()}.values.map{row->edgeLabel(row.sortedBy{it.left}.joinToString(""){it.text})}
        .filter{it.length>3}.toSet()
}
