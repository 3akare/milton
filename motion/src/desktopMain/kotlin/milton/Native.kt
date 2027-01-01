package app.readmilton.study

import java.io.File

/** Files that ship beside the app: the voice, the reader of scans and the native libraries. */
internal object Parts{
    private val native=when{
        System.getProperty("os.name").startsWith("Windows")->"windows-x64"
        System.getProperty("os.name").startsWith("Mac")->"macos-arm64"
        else->"linux-x64"
    }
    /** One folder in the app. Before packaging they lie where prepare-voices.py puts them. */
    private val homes=System.getProperty("compose.application.resources.dir")?.let{listOf(File(it))}?:listOf(File(".voices/desktop/common"),File(".voices/desktop/$native"))
    private val windows=System.getProperty("os.name").startsWith("Windows")
    val mac=System.getProperty("os.name").startsWith("Mac")
    val version=System.getProperty("milton.version").orEmpty()
    fun file(name:String)=homes.map{File(it,name)}.let{all->all.firstOrNull{it.exists()}?:all.first()}
    fun bytes(name:String)=file(name).readBytes()
    fun library(name:String)=file(System.mapLibraryName(name)).absoluteFile
    /** The voice and the reader of scans share this one. Loaded by its full path, because Windows has an older one of
     * the same name that it would find first. */
    val runtime by lazy{
        System.setProperty("onnxruntime.native.path",homes.last().absolutePath)
        System.load(library("onnxruntime").path)
    }
}
