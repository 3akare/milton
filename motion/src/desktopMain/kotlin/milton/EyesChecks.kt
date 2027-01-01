package milton

import app.readmilton.study.*
import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import kotlinx.coroutines.runBlocking

private val page=listOf("On Reading Slowly",
    "The first thing a slow reader learns is that a page",
    "holds more than its words. There is the pause before a",
    "new thought, and the small surprise when a sentence",
    "turns the other way. In 1897 he read for 45 minutes a",
    "day, and never lost his place.",
    "",
    "Nobody taught him this. He found it by himself, on a",
    "bench near the harbor, with one book and no clock.")
/** A photocopy of a page: tilted, gray, speckled and a little soft. */
private fun copied(tilt:Double,columns:Int=1):Gray {
    val w=if(columns==1)1240 else 1900;val h=1500
    val image=BufferedImage(w,h,BufferedImage.TYPE_BYTE_GRAY)
    image.createGraphics().apply{
        color=Color(236,236,236);fillRect(0,0,w,h)
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        rotate(Math.toRadians(tilt),w/2.0,h/2.0)
        color=Color(48,48,48)
        repeat(columns){c->
            var y=230
            page.forEachIndexed{i,line->
                font=Font("DejaVu Serif",Font.PLAIN,if(i==0)46 else 28)
                drawString(line,130+c*870,y)
                y+=if(i==0)90 else if(line.isEmpty())26 else 46
            }
        }
        dispose()
    }
    val noise=java.util.Random(4)
    val raw=(image.raster.dataBuffer as java.awt.image.DataBufferByte).data
    val out=ByteArray(raw.size){i->
        val n=listOf(0,1,w,w+1).map{raw[(i+it).coerceAtMost(raw.lastIndex)].toInt() and 255}.average()
        (n+noise.nextGaussian()*11).toInt().coerceIn(0,255).toByte()
    }
    return Gray(w,h,out)
}
/** Scanned pages are read with the models the app ships. Without them, `prepare-voices.py --reading` has not run. */
internal fun checkEyes(){
    val home=File(".voices/assets/reading")
    if(!File(home,"latin.onnx").isFile){
        check(System.getenv("CI")==null){"The reader of scanned pages is missing"}
        println("Scanned pages were not checked. Run python3 prepare-voices.py --reading first");return
    }
    Eyes(File(home,"find.onnx").readBytes(),File(home,"latin.onnx").readBytes(),File(home,"latin.txt").readText(),2).use{eyes->
        val want=page.filter{it.isNotEmpty()}.joinToString(" ").split(' ')
        fun wrong(said:String,times:Int=1):Int {
            val left=said.split(Regex("\\s+")).toMutableList()
            return List(times){want}.flatten().count{!left.remove(it)}
        }
        for((tilt,columns) in listOf(0.0 to 1,1.4 to 1,-.8 to 2)){
            val picture=copied(tilt,columns)
            val glyphs=eyes.glyphs(picture)
            val text=analyze(unpackGlyphs(packGlyphs(glyphs)),picture.height.toFloat()/picture.width,emptyList(),emptySet())
            val said=text.spoken.text
            check(wrong(said,columns)<=2*columns){"$tilt degrees, $columns columns: ${wrong(said,columns)} wrong\n$said"}
            // Lines join into paragraphs, and the places match what is on the page.
            check("that a page holds more than its words" in said&&"\n\nNobody taught him" in said){said}
            if(columns==2)check(said.indexOf("no clock")<said.lastIndexOf("On Reading Slowly")){said}
            val at=text.box(text.find("harbor").first().first)
            if(tilt==0.0)check(at.left*picture.width in 330f..400f&&at.center.y*picture.height in 600f..700f){"$at ${at.left*picture.width} ${at.center.y*picture.height}"}
        }
        // In this page the white after a T and around a 1 is wide, but narrower than a space.
        val scan=org.apache.pdfbox.pdmodel.PDDocument.load(File("checks/fixtures/scan.pdf")).use{doc->
            org.apache.pdfbox.rendering.PDFRenderer(doc).renderImage(0,1600/doc.getPage(0).cropBox.width,org.apache.pdfbox.rendering.ImageType.GRAY)
        }
        val said=eyes.glyphs(Gray(scan.width,scan.height,(scan.raster.dataBuffer as java.awt.image.DataBufferByte).data)).joinToString(""){it.text}
        check("There is the pause" in said&&"In 1897 he read" in said&&"learns is that a page" in said){"A word is split: $said"}
        check(eyes.glyphs(Gray(900,1200,ByteArray(900*1200){-1})).isEmpty())
        // Leaving the page stops the work.
        class Left:Exception()
        check(runCatching{eyes.glyphs(copied(0.0)){throw Left()}}.exceptionOrNull() is Left)
    }
    println("Scanned pages passed: level, tilted, two columns, blank and abandoned")
}
