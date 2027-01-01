package milton

import app.readmilton.study.*
import java.io.*
import kotlin.io.path.createTempDirectory

internal fun checkBackup(){
    val root=createTempDirectory("milton").toFile()
    try{
        fun shelf(name:String)=File(root,name).apply{mkdirs()}
        val a="11111111-1111-1111-1111-111111111111.txt"
        val b="22222222-2222-2222-2222-222222222222.pdf"
        val c="33333333-3333-3333-3333-333333333333.txt"
        val from=shelf("from")
        File(from,a).writeText("A shared book")
        File(from,b).writeBytes(ByteArray(300_000){(it*31).toByte()})
        val data=mapOf("title:$a" to "Shared = one","title:$b" to "Paper","pos:$a" to "7","p$a" to "0","done:$a" to "1",
            "note$a:0" to "From the backup\nßecond line","ranges:$a" to "0-4,6-9","quads:$b" to "0|0.1,0.1,0.2,0.2|words",
            "note$a#6-9" to "On three letters","note$b#0|0.1,0.1,0.2,0.2" to "On a page",
            "history" to "$b,$a,2701","recent" to a,"shelves" to "Work\nLater","shelf:Work:$a" to "1","seconds:$a" to "90",
            "theme" to "2","tree" to "content://private","bookmark2701:3" to "1")
        fun pack()=ByteArrayOutputStream().also{writeBackup(it,from.listFiles()!!.sorted(),data)}.toByteArray()
        val zip=pack()
        val stage=File(root,"stage")
        // An empty profile gets everything back under the same IDs.
        val empty=shelf("empty")
        val clean=readBackup(ByteArrayInputStream(zip),stage,empty,{emptyMap()})
        check(clean.books.map{it.name}.toSet()==setOf(a,b)&&clean.already==0)
        check(clean.changes==data-"tree"){clean.changes}
        check(File(empty,b).readBytes().contentEquals(File(from,b).readBytes())&&!stage.exists())
        // Restoring twice changes nothing.
        val again=readBackup(ByteArrayInputStream(zip),stage,empty,{clean.changes})
        check(again.books.isEmpty()&&again.changes.isEmpty()){again.changes}
        // A library that already has one of the books, under another ID and with its own notes.
        val busy=shelf("busy")
        File(busy,c).writeText("A shared book")
        val mine=mapOf("title:$c" to "My title","pos:$c" to "3","note$c:0" to "Mine","ranges:$c" to "0-4","theme" to "1","history" to c,"recent" to c)
        val mixed=readBackup(ByteArrayInputStream(zip),stage,busy,{mine})
        val after=mine+mixed.changes
        check(mixed.books.single().name==b&&mixed.already==1&&busy.list()!!.toSet()==setOf(c,b))
        check(after["note$c:0"]=="Mine\n\nFrom the backup\nßecond line"&&after["ranges:$c"]=="0-4,6-9")
        check(after["note$c#6-9"]=="On three letters"&&after["note$b#0|0.1,0.1,0.2,0.2"]=="On a page")
        check(after["pos:$c"]=="3"&&"done:$c" !in after&&after["title:$c"]=="My title"&&after["theme"]=="1"&&after["recent"]==c)
        check(after["history"]=="$c,$b,2701"&&after["shelf:Work:$c"]=="1"&&after.keys.none{a in it})
        // Damaged, truncated, foreign and hostile files leave the shelf alone.
        fun refused(bytes:ByteArray):String {
            val target=shelf("bad")
            val said=try{readBackup(ByteArrayInputStream(bytes),stage,target,{emptyMap()});""}catch(e:BadBackup){e.message!!}
            check(said.isNotEmpty()&&target.list()!!.isEmpty()&&!stage.exists()){said}
            return said
        }
        refused(zip.copyOf(zip.size/2))
        refused("not a zip".toByteArray())
        refused(zip.copyOf().also{it[zip.size/3]=(it[zip.size/3]+1).toByte()})
        fun odd(vararg parts:Pair<String,String>)=ByteArrayOutputStream().also{o->java.util.zip.ZipOutputStream(o).use{z->
            parts.forEach{(n,v)->z.putNextEntry(java.util.zip.ZipEntry(n));z.write(v.toByteArray());z.closeEntry()}}}.toByteArray()
        check("newer" in refused(odd("milton.properties" to "format=9")))
        val sly=readBackup(ByteArrayInputStream(odd("books/../../escape.txt" to "x","milton.properties" to "format=1\ndata.evil=1\ndata.pos\\:2701=5")),stage,shelf("sly"),{emptyMap()})
        check(sly.books.isEmpty()&&sly.changes==mapOf("pos:2701" to "5")&&root.walk().none{it.name=="escape.txt"})
        println("Backup round trip, merge into a used library, and damaged files passed")
    }finally{root.deleteRecursively()}
}
