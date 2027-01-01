package app.readmilton.study

import java.io.File

// The same PDFBox classes under the names that PdfText.kt uses on every platform.
internal typealias PDDocument=org.apache.pdfbox.pdmodel.PDDocument
internal typealias PDPage=org.apache.pdfbox.pdmodel.PDPage
internal typealias PDOutlineItem=org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
internal typealias PDFTextStripper=org.apache.pdfbox.text.PDFTextStripper
internal typealias TextPosition=org.apache.pdfbox.text.TextPosition
internal typealias Operator=org.apache.pdfbox.contentstream.operator.Operator
internal typealias COSBase=org.apache.pdfbox.cos.COSBase
internal typealias COSName=org.apache.pdfbox.cos.COSName
internal typealias COSNumber=org.apache.pdfbox.cos.COSNumber
internal fun openWords(file:File)=PDDocument.load(file,org.apache.pdfbox.io.MemoryUsageSetting.setupMixed(64L*1024*1024))!!
