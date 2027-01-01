import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("multiplatform") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.8.2"
    id("com.android.application") version "8.7.2"
}
val edition="0.9"
val linux=System.getProperty("os.name")=="Linux"
val skiko="0.9.4.2"
val rar=listOf("com.github.junrar:junrar:8.1.2","org.slf4j:slf4j-api:2.0.17")
// The computer app brings one ONNX Runtime, with the voice. This is its Java side without five more copies.
val scans by configurations.creating
dependencies{scans("com.microsoft.onnxruntime:onnxruntime:1.28.0")}
val scansJava=tasks.register<Jar>("scansJava"){
    archiveBaseName="onnxruntime-java"
    from({zipTree(scans.singleFile)}){exclude("ai/onnxruntime/native/**","META-INF/maven/**")}
}
// On Linux the library that draws the screens offers its own C++ runtime to every library loaded after it, and the one
// that runs the voice then crashes. This marks those 66 symbols as ordinary ones, so each keeps its own.
val drawing by configurations.creating{isTransitive=false}
dependencies{drawing("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:$skiko")}
val drawingApart=tasks.register("drawingApart"){
    val jar=layout.buildDirectory.file("apart/skiko-awt-runtime-linux-x64.jar")
    val from=drawing
    inputs.files(from)
    outputs.file(jar)
    doLast{
        val name="libskiko-linux-x64.so"
        val all=ZipFile(from.singleFile).use{z->z.entries().toList().filter{!it.isDirectory}.associate{it.name to z.getInputStream(it).readBytes()}}.toMutableMap()
        val lib=all.getValue(name)
        val b=ByteBuffer.wrap(lib).order(ByteOrder.LITTLE_ENDIAN)
        val sections=b.getLong(0x28).toInt();val size=b.getShort(0x3A).toInt();var changed=0
        for(i in 0 until b.getShort(0x3C)){
            val at=sections+i*size
            if(b.getInt(at+4)!=11)continue
            val first=b.getLong(at+0x18).toInt();val length=b.getLong(at+0x20).toInt()
            for(s in first until first+length step 24){
                val info=lib[s+4].toInt() and 255
                if(info shr 4==10){lib[s+4]=(info and 15 or 16).toByte();changed++}
            }
        }
        check(changed in 1..500){"The drawing library has changed: $changed symbols"}
        all["$name.sha256"]=MessageDigest.getInstance("SHA-256").digest(lib).joinToString(""){"%02x".format(it)}.toByteArray()
        ZipOutputStream(jar.get().asFile.outputStream()).use{z->all.forEach{(n,d)->z.putNextEntry(ZipEntry(n));z.write(d);z.closeEntry()}}
    }
}
// Reads saved web pages and mends broken EPUB chapters.
val web="org.jsoup:jsoup:1.18.3"
kotlin {
    androidTarget()
    jvm("desktop")
    jvmToolchain(21)
    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.components.resources)
        }
        // Parses CommonMark on both JVM targets. BSD 2-Clause.
        val markdown=listOf("commonmark","commonmark-ext-gfm-tables","commonmark-ext-gfm-strikethrough","commonmark-ext-task-list-items")
            .map{"org.commonmark:$it:0.24.0"}
        androidMain { kotlin.srcDir("src/jvmShared/kotlin") }
        getByName("desktopMain").kotlin.srcDir("src/jvmShared/kotlin")
        androidMain.dependencies {
            markdown.forEach{implementation(it)}
            implementation(web)
            implementation("androidx.activity:activity-compose:1.10.1")
            implementation("androidx.core:core-splashscreen:1.0.1")
            implementation("androidx.profileinstaller:profileinstaller:1.4.0")
            implementation(files(".voices/sherpa.aar"))
            // Reads scanned pages with the ONNX Runtime inside the speech library.
            implementation(files(".voices/onnxruntime.jar"))
            implementation("com.tom-roush:pdfbox-android:2.0.27.0")
            rar.forEach{implementation(it)}
        }
        val desktopMain by getting { dependencies {
            implementation(compose.desktop.currentOs)
            if(linux)implementation(files(drawingApart))
            implementation(files(scansJava))
            implementation(files(".voices/sherpa.jar"))
            implementation("net.java.dev.jna:jna:5.17.0")
            implementation("org.apache.pdfbox:pdfbox:2.0.35")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
            implementation(web)
            rar.forEach{implementation(it)}
            markdown.forEach{implementation(it)}
        } }
    }
}
android {
    namespace="app.readmilton.study"
    compileSdk=35
    sourceSets.getByName("main").assets.srcDirs("src/androidMain/assets", ".voices/assets")
    sourceSets.getByName("main").jniLibs.srcDirs(".voices/jni")
    // The voice is read in place. Compressed, it would have to be unpacked into memory first.
    androidResources.noCompress+="onnx"
    packaging.jniLibs {
        excludes += setOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
        useLegacyPackaging = true
    }
    // Four megabytes of tables for ciphers that no PDF uses.
    packaging.resources.excludes += "org/bouncycastle/pqc/**"
    lint {
        // Every remaining exception is explained in lint.xml.
        warningsAsErrors = true
        checkDependencies = false
        lintConfig = file("lint.xml")
    }
    defaultConfig { applicationId="app.readmilton.study"; minSdk=28; targetSdk=35; versionCode=9; versionName=edition }
    buildTypes {
        getByName("release") {
            isMinifyEnabled=true
            isShrinkResources=true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),"proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility=JavaVersion.VERSION_21; targetCompatibility=JavaVersion.VERSION_21 }
}
compose.resources { packageOfResClass="milton.assets" }
if(linux)configurations.matching{it.name.startsWith("desktop")&&it.name.endsWith("Classpath")}.configureEach{exclude(group="org.jetbrains.skiko",module="skiko-awt-runtime-linux-x64")}
compose.desktop { application {
    mainClass = "milton.DesktopKt"
    // The voice's library is found beside the app.
    jvmArgs("-Dmilton.version=$edition","-Djava.library.path=\$APPDIR/resources","-Xmx2g")
    nativeDistributions {
        targetFormats(TargetFormat.Msi,TargetFormat.Dmg,TargetFormat.Deb)
        packageName="Milton"
        packageVersion=edition+".0"
        description="Read and listen to your own books"
        vendor="Milton"
        modules("java.naming","jdk.unsupported")
        appResourcesRootDir=layout.projectDirectory.dir(".voices/desktop")
        for((name,type) in listOf("pdf" to "application/pdf","epub" to "application/epub+zip","fb2" to "application/x-fictionbook+xml","cbz" to "application/vnd.comicbook+zip","cbr" to "application/vnd.comicbook-rar"))
            fileAssociation(type,name,"Book")
        windows{
            iconFile=file("desktop/milton.ico")
            menu=true;shortcut=true
            // Needs no administrator. An update finds the old one by this ID.
            perUserInstall=true
            upgradeUuid="6f0d1b52-3a0c-4a86-9d5f-6b1c7a4de0f9"
        }
        macOS{
            iconFile=file("desktop/milton.icns")
            bundleID="app.readmilton.desktop"
            // A Mac package refuses a version that starts with zero.
            packageVersion="1"+edition.removePrefix("0")+".0"
            minimumSystemVersion="14.0"
        }
        linux{iconFile=file("desktop/milton.png");menuGroup="Office"}
    }
    buildTypes.release.proguard{isEnabled=false}
} }

// Reading a scan runs apart: its native library and the one that draws the screens can crash in one process.
val previewEyes=tasks.register<JavaExec>("previewEyes") {
    dependsOn("desktopMainClasses")
    val main=kotlin.targets["desktop"].compilations["main"]
    classpath(main.output.allOutputs,main.runtimeDependencyFiles,scans)
    mainClass.set("milton.PreviewKt")
    systemProperty("java.awt.headless","true")
    environment("MILTON_PART","eyes")
}
// The computer app's library, PDF engine, scan reader and voice together. Needs prepare-voices.py --desktop first.
tasks.register<JavaExec>("tryComputer") {
    dependsOn("desktopMainClasses")
    val main=kotlin.targets["desktop"].compilations["main"]
    classpath(main.output.allOutputs,main.runtimeDependencyFiles)
    mainClass.set("milton.Trial")
    val native=System.getProperty("os.name").let{if(it.startsWith("Windows"))"windows-x64" else if(it.startsWith("Mac"))"macos-arm64" else "linux-x64"}
    systemProperty("java.library.path",file(".voices/desktop/$native").path)
    systemProperty("milton.version",edition)
    args((System.getenv("MILTON_TRIAL")?:"build/trial checks/fixtures/scan.pdf checks/fixtures/reading.txt checks/fixtures/paper.pdf").split(' '))
}
tasks.register<JavaExec>("previewMotion") {
    dependsOn(previewEyes)
    dependsOn("desktopMainClasses")
    val main=kotlin.targets["desktop"].compilations["main"]
    classpath(main.output.allOutputs,main.runtimeDependencyFiles)
    mainClass.set("milton.PreviewKt")
    systemProperty("java.awt.headless","true")
}
