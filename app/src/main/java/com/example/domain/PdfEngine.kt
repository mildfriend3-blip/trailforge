package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class ExtractedPdfPage(
    val pageNumber: Int,
    val text: String
)

data class PdfExtractionResult(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256Hash: String,
    val localFilePath: String,
    val pageCount: Int,
    val pages: List<ExtractedPdfPage>,
    val sparseTextPages: List<Int>
)

class PdfEngine(private val context: Context) {
    private val appContext = context.applicationContext

    companion object {
        const val MAX_PDF_BYTES = 25L * 1024L * 1024L // 25 MB
    }

    suspend fun ingestAndExtract(uri: Uri): Result<PdfExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            val detectedMime = resolver.getType(uri) ?: "application/pdf"
            var fileName = "protocol_${System.currentTimeMillis()}.pdf"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                        }
                        if (sizeIdx >= 0) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val isPdfMime = detectedMime.equals("application/pdf", ignoreCase = true) ||
                fileName.endsWith(".pdf", ignoreCase = true)
            if (!isPdfMime) {
                return@withContext Result.failure(IllegalArgumentException("Only PDF clinical protocol files are supported."))
            }
            if (reportedSize > MAX_PDF_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Protocol PDF exceeds the 25 MB size limit."))
            }

            val protocolsDir = File(appContext.filesDir, "protocols").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(80)
            val destFile = File(protocolsDir, "${UUID.randomUUID().toString().take(8)}_$safeName")

            val digest = MessageDigest.getInstance("SHA-256")
            var totalCopied = 0L
            val headerBytes = ByteArray(5)
            var headerRead = 0

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (headerRead < 5) {
                            val toCopy = minOf(read, 5 - headerRead)
                            System.arraycopy(buffer, 0, headerBytes, headerRead, toCopy)
                            headerRead += toCopy
                        }
                        totalCopied += read
                        if (totalCopied > MAX_PDF_BYTES) {
                            destFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("Protocol PDF exceeds the 25 MB limit.")
                            )
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected PDF document."))

            val headerStr = String(headerBytes, 0, headerRead, Charsets.US_ASCII)
            if (!headerStr.startsWith("%PDF-")) {
                destFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Selected file does not have a valid PDF signature (%PDF-)."))
            }

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            val extracted = extractPagesFromFile(destFile)
            Result.success(
                PdfExtractionResult(
                    fileName = fileName,
                    mimeType = "application/pdf",
                    sizeBytes = totalCopied,
                    sha256Hash = sha256,
                    localFilePath = destFile.absolutePath,
                    pageCount = extracted.first,
                    pages = extracted.second,
                    sparseTextPages = extracted.third
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isInsideProtocolsDir(file: File): Boolean {
        val baseDirPath = File(appContext.filesDir, "protocols").canonicalPath
        val targetPath = file.canonicalPath
        return targetPath.startsWith("$baseDirPath${File.separator}")
    }

    suspend fun extractPagesFromLocalFile(filePath: String): Result<Triple<Int, List<ExtractedPdfPage>, List<Int>>> =
        withContext(Dispatchers.IO) {
            try {
                val file = File(filePath)
                if (!isInsideProtocolsDir(file) || !file.exists()) {
                    return@withContext Result.failure(IllegalStateException("Cached protocol PDF is not present in app protocols storage."))
                }
                Result.success(extractPagesFromFile(file))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun extractPagesFromFile(file: File): Triple<Int, List<ExtractedPdfPage>, List<Int>> {
        PDFBoxResourceLoader.init(appContext)
        PDDocument.load(file).use { doc ->
            val totalPages = doc.numberOfPages.coerceAtLeast(1)
            val stripper = PDFTextStripper()
            val pages = mutableListOf<ExtractedPdfPage>()
            val sparsePages = mutableListOf<Int>()

            for (pageNum in 1..totalPages) {
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                val text = stripper.getText(doc).orEmpty().trim()
                pages.add(ExtractedPdfPage(pageNumber = pageNum, text = text))
                if (text.length < 30) {
                    sparsePages.add(pageNum)
                }
            }
            return Triple(totalPages, pages, sparsePages)
        }
    }

    suspend fun renderPageBitmap(
        filePath: String,
        pageNumber1Based: Int,
        targetWidthPx: Int = 1080
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!isInsideProtocolsDir(file) || !file.exists()) return@withContext null
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val index = (pageNumber1Based - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
            if (renderer.pageCount == 0) return@withContext null
            renderer.openPage(index).use { page ->
                val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                val height = (page.height * scale).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(targetWidthPx, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }
}
