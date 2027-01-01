plugins {
    kotlin("multiplatform") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
    id("org.jetbrains.compose") version "1.8.2"
    id("com.android.application") version "8.7.2"
}
val rar=listOf("com.github.junrar:junrar:8.1.2","org.slf4j:slf4j-api:2.0.17")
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
        val desktopMain by getting { dependencies { implementation(compose.desktop.currentOs);implementation("com.microsoft.onnxruntime:onnxruntime:1.28.0");implementation(web);rar.forEach{implementation(it)};markdown.forEach{implementation(it)} } }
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
    defaultConfig { applicationId="app.readmilton.study"; minSdk=28; targetSdk=35; versionCode=9; versionName="0.9" }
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
compose.desktop { application { mainClass = "milton.DesktopKt" } }

// Reading a scan runs apart: its native library and the one that draws the screens can crash in one process.
val previewEyes=tasks.register<JavaExec>("previewEyes") {
    dependsOn("desktopMainClasses")
    val main=kotlin.targets["desktop"].compilations["main"]
    classpath(main.output.allOutputs,main.runtimeDependencyFiles)
    mainClass.set("milton.PreviewKt")
    systemProperty("java.awt.headless","true")
    environment("MILTON_PART","eyes")
}
tasks.register<JavaExec>("previewMotion") {
    dependsOn(previewEyes)
    dependsOn("desktopMainClasses")
    val main=kotlin.targets["desktop"].compilations["main"]
    classpath(main.output.allOutputs,main.runtimeDependencyFiles)
    mainClass.set("milton.PreviewKt")
    systemProperty("java.awt.headless","true")
}
