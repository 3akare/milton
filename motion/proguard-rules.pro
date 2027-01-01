# Preserve line numbers for retracing Android performance traces.
-keepattributes SourceFile,LineNumberTable
# sherpa-onnx JNI resolves Kotlin configuration fields and methods by name.
-keep class com.k2fsa.sherpa.onnx.** { *; }
# ONNX Runtime's JNI builds its Java objects by name.
-keep class ai.onnxruntime.** { *; }
# PDFBox only extracts text. Android PdfRenderer owns all image rendering.
# PDFBox's optional JPEG 2000 image decoder isn't used by the text stripper.
-dontwarn com.gemalto.jp2.JP2Decoder
# Annotations jsoup compiles against but does not ship.
-dontwarn org.jspecify.annotations.**
