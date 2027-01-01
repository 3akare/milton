package app.readmilton.study

import android.content.*
import android.database.sqlite.*
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File
import milton.Book
import kotlinx.coroutines.*

internal class Catalog(context:Context):SQLiteOpenHelper(context,"catalog.db",null,1){
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE library(id TEXT PRIMARY KEY, title TEXT, author TEXT, hash TEXT, bytes INTEGER, units INTEGER, extent INTEGER)")
        db.execSQL("CREATE INDEX contents ON library(hash)")
        db.execSQL("CREATE TABLE sources(uri TEXT PRIMARY KEY, stamp TEXT, book TEXT)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int)=Unit
    fun saved(f:File):Book?=readableDatabase.rawQuery(
        "SELECT title,author,units,extent FROM library WHERE id=? AND bytes=?",arrayOf(f.name,f.length().toString())
    ).use{c->
        if(!c.moveToFirst())null else Book(f.name,c.getString(0),c.getString(1),0,c.getString(0),emptyList(),
            indexedCount=c.getInt(2),indexedLength=c.getInt(3))
    }
    /** Every row at once, with the file size it was made from. One query per book made a large shelf slow to open. */
    fun all():Map<String,Pair<Long,Book>> =readableDatabase.rawQuery("SELECT id,title,author,units,extent,bytes FROM library",null).use{c->
        buildMap{while(c.moveToNext())put(c.getString(0),c.getLong(5) to Book(c.getString(0),c.getString(1),c.getString(2),0,c.getString(1),emptyList(),
            indexedCount=c.getInt(3),indexedLength=c.getInt(4)))}
    }
    fun record(f:File,b:Book,hash:String){
        writableDatabase.execSQL("INSERT OR REPLACE INTO library VALUES(?,?,?,?,?,?,?)",
            arrayOf<Any>(b.id,b.title,b.author,hash,f.length(),b.count,b.length))
    }
    fun matches(hash:String):List<String> =readableDatabase.rawQuery("SELECT id FROM library WHERE hash=?",arrayOf(hash)).use{
        buildList{while(it.moveToNext())add(it.getString(0))}
    }
    fun forget(id:String){
        // Retain a tombstone for folder sync so removed copies stay removed.
        writableDatabase.execSQL("DELETE FROM library WHERE id=?",arrayOf(id))
        writableDatabase.execSQL("UPDATE sources SET book='' WHERE book=?",arrayOf(id))
    }
    /** Every document a folder has offered, as address to stamp and outcome. The outcome is a book ID, nothing for a
     * copy the reader removed, `!version` when that version could not read it, or `?n` when n tries were cut short. */
    fun sources():Map<String,Pair<String,String>> =readableDatabase.rawQuery("SELECT uri,stamp,book FROM sources",null).use{c->
        buildMap{while(c.moveToNext())put(c.getString(0),c.getString(1) to c.getString(2))}
    }
    fun ids():Set<String> =readableDatabase.rawQuery("SELECT id FROM library",null).use{buildSet{while(it.moveToNext())add(it.getString(0))}}
    fun remember(entry:Entry,id:String){
        writableDatabase.execSQL("INSERT OR REPLACE INTO sources VALUES(?,?,?)",arrayOf(entry.uri.toString(),entry.stamp,id))
    }
}

/** [path] holds the folders above a document, from the linked folder down. */
internal class Entry(val uri:Uri,val stamp:String,val path:List<String> = emptyList())
/** A file named by a relative path beside [from], never outside the linked folder. */
internal fun ContentResolver.beside(from:Entry,path:String):Uri? {
    val folders=from.path.toMutableList()
    val steps=Uri.decode(path.substringBefore('?').substringBefore('#')).split('/').filter{it.isNotEmpty()&&it!="."}
    for((i,name) in steps.withIndex()){
        if(name==".."){folders.removeLastOrNull();if(folders.isEmpty())return null;continue}
        val children=DocumentsContract.buildChildDocumentsUriUsingTree(from.uri,folders.lastOrNull()?:return null)
        val id=query(children,arrayOf(Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME),null,null,null)?.use{c->
            generateSequence{if(c.moveToNext())c.getString(0) to c.getString(1) else null}.firstOrNull{it.second==name}?.first
        }?:return null
        if(i==steps.lastIndex)return DocumentsContract.buildDocumentUriUsingTree(from.uri,id)
        folders.add(id)
    }
    return null
}
internal suspend fun ContentResolver.findBooks(tree:Uri):List<Entry>{
    val dirs=ArrayDeque<List<String>>()
    dirs.add(listOf(DocumentsContract.getTreeDocumentId(tree)))
    val visited=hashSetOf<String>()
    val all=mutableListOf<Entry>()
    val fields=arrayOf(Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED)
    while(dirs.isNotEmpty()){
        currentCoroutineContext().ensureActive()
        val path=dirs.removeFirst()
        val id=path.last()
        if(!visited.add(id))continue
        val children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id)
        checkNotNull(query(children,fields,null,null,null)).use{c->
            while(c.moveToNext()){
                val child=c.getString(0)
                val name=c.getString(1).orEmpty()
                if(c.getString(2)==Document.MIME_TYPE_DIR)dirs.add(path+child)
                else if(BookType.named(name)!=null){
                    all.add(Entry(DocumentsContract.buildDocumentUriUsingTree(tree,child),"$name|${c.getLong(3)}|${c.getLong(4)}",path))
                }
            }
        }
    }
    return all
}
