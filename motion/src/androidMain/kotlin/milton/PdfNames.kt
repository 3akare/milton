package app.readmilton.study

import java.io.File

// The same PDFBox classes under the names that PdfText.kt uses on every platform.
internal typealias PDDocument=com.tom_roush.pdfbox.pdmodel.PDDocument
internal typealias PDPage=com.tom_roush.pdfbox.pdmodel.PDPage
internal typealias PDOutlineItem=com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
internal typealias PDFTextStripper=com.tom_roush.pdfbox.text.PDFTextStripper
internal typealias TextPosition=com.tom_roush.pdfbox.text.TextPosition
internal typealias Operator=com.tom_roush.pdfbox.contentstream.operator.Operator
internal typealias COSBase=com.tom_roush.pdfbox.cos.COSBase
internal typealias COSName=com.tom_roush.pdfbox.cos.COSName
internal typealias COSNumber=com.tom_roush.pdfbox.cos.COSNumber
internal fun openWords(file:File)=PDDocument.load(file,com.tom_roush.pdfbox.io.MemoryUsageSetting.setupMixed(16L*1024*1024))!!
