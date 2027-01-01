package app.readmilton.study

import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import java.util.Base64
import java.util.zip.ZipFile
import kotlinx.coroutines.*
import milton.*

/** Read any kind of book. Drawing the cover of a PDF takes as long as a page, so [drawn] says whether to. [beside] holds the pictures copied in with a Markdown file, and [cache] what can be made again. */
internal suspend fun readBook(f:File,title:String,pool:PagePool,cache:File,beside:File,drawn:Boolean=true,pdfOf:(File)->Pdf):Book {
    val pdf=when(f.extension){
        "pdf"->pdfOf(f)
        "cbz","cbr"->Comics(f,pool,File(cache,"comic-"+f.name))
        else->null
    }
    val edition=when(f.extension){"epub"->edition(f);"fb2"->fiction(f);"md"->markdown(decodeText(f.readBytes()));"docx"->wordFile(f);"odt"->openText(f);"rtf"->richText(f.readBytes())
        "html"->webPage(f.readBytes());else->null}
    val words=if(f.extension in setOf("txt","md"))decoded(f.readBytes()) else null
    val source=(edition?.source ?: words?.let{plainText(it.text)})?.let{x->
        // Only pictures that were copied in take up room on a page.
        if(f.extension=="md"&&x.pictures.isNotEmpty())TextSource(x.text,x.marks,x.chapters,x.pictures.filter{File(beside,pictureName(it.path)).isFile},x.quiet,x.links) else x
    }
    val pages=if(source==null)emptyList() else splitPages(source.text)
    val cover=try {
        when {
            pdf is Comics->pdf.cover()
            pdf!=null->if(drawn)pdf.render(0,260) else null
            edition?.cover==null->null
            f.extension=="fb2"->decodePicture(Base64.getMimeDecoder().decode(edition.cover),300)
            else->ZipFile(f).use{decodePicture(it.readBounded(edition.cover,5000000),300)}
        }
    }catch(e:CancellationException){throw e}catch(_:Exception){null}
    val imageLoader:(suspend (String)->ImageBitmap)?=
        if(source?.pictures.isNullOrEmpty())null else {path->withContext(Dispatchers.IO) {
            decodePicture(when(f.extension){
                "fb2"->fictionPicture(f,path)
                "rtf"->richPicture(f,path)
                "md"->File(beside,pictureName(path)).readBytes()
                else->ZipFile(f).use{it.readBounded(path)}
            },800)
        }}
    val b=Book(f.name,edition?.title.orEmpty().ifBlank{title},edition?.author.orEmpty().ifBlank{"On this device"},
        0,title,pages,pdf,source,cover,imageLoader,rtl=edition?.rtl==true||(pdf as? Comics)?.rtl==true,
        raw=if(f.extension=="md")words!!.text else "",guess=words?.guess.orEmpty())
    require(b.count in 1..5000)
    if(pdf==null)b.starts
    return b
}
internal fun pictureName(path:String)=path.hashCode().toUInt().toString(16)
