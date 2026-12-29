package com.example.domain

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.AuditEvent
import com.example.data.model.CrfField
import com.example.data.model.ExportFormat
import com.example.data.model.ExtractedConcept
import com.example.data.model.SdtmMapping
import com.example.data.model.Study
import com.example.data.model.TraceabilityLink
import com.example.data.model.ValidationIssue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class GeneratedExportFile(
    val format: ExportFormat,
    val fileName: String,
    val filePath: String,
    val itemCount: Long
)

class ExportEngine(private val context: Context) {
    private val appContext = context.applicationContext

    suspend fun generateExport(
        format: ExportFormat,
        study: Study,
        concepts: List<ExtractedConcept>,
        crfFields: List<CrfField>,
        mappings: List<SdtmMapping>,
        validationIssues: List<ValidationIssue>,
        auditEvents: List<AuditEvent>,
        traceabilityLinks: List<TraceabilityLink>
    ): Result<GeneratedExportFile> = withContext(Dispatchers.IO) {
        try {
            val exportsDir = File(appContext.filesDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val code = study.protocolCode.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "STUDY" }
            val prefix = when (format) {
                ExportFormat.CSV -> "${code}_CRF_Spec_$stamp.csv"
                ExportFormat.XLSX_CRF -> "${code}_CRF_Spec_$stamp.xlsx"
                ExportFormat.XLSX_SDTM -> "${code}_SDTM_Candidates_$stamp.xlsx"
                ExportFormat.PDF_TRACEABILITY -> "${code}_Traceability_Report_$stamp.pdf"
                ExportFormat.PDF_SUMMARY -> "${code}_Study_Summary_$stamp.pdf"
                ExportFormat.JSON -> "${code}_Structured_Bundle_$stamp.json"
            }
            val outFile = File(exportsDir, prefix)

            val itemCount: Long = when (format) {
                ExportFormat.CSV -> {
                    writeCrfCsv(outFile, crfFields)
                    crfFields.size.toLong()
                }
                ExportFormat.XLSX_CRF -> {
                    writeCrfXlsx(outFile, study, crfFields)
                    crfFields.size.toLong()
                }
                ExportFormat.XLSX_SDTM -> {
                    writeSdtmXlsx(outFile, study, mappings)
                    mappings.size.toLong()
                }
                ExportFormat.PDF_TRACEABILITY -> {
                    writeTraceabilityPdf(outFile, study, traceabilityLinks)
                    traceabilityLinks.size.toLong()
                }
                ExportFormat.PDF_SUMMARY -> {
                    writeStudySummaryPdf(outFile, study, concepts, crfFields, mappings, validationIssues, auditEvents)
                    concepts.size.toLong()
                }
                ExportFormat.JSON -> {
                    writeStructuredJson(outFile, study, concepts, crfFields, mappings, validationIssues, auditEvents)
                    (concepts.size + crfFields.size + mappings.size).toLong()
                }
            }

            Result.success(
                GeneratedExportFile(
                    format = format,
                    fileName = prefix,
                    filePath = outFile.absolutePath,
                    itemCount = itemCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isInsideExportsDir(file: File): Boolean {
        val baseDirPath = File(appContext.filesDir, "exports").canonicalPath
        val targetPath = file.canonicalPath
        return targetPath.startsWith("$baseDirPath${File.separator}")
    }

    fun buildShareIntent(filePath: String, mimeType: String, title: String): Intent? {
        val file = File(filePath)
        if (!isInsideExportsDir(file) || !file.exists()) return null
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun copyExportToUri(sourcePath: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val file = File(sourcePath)
            if (!isInsideExportsDir(file) || !file.exists()) {
                return@withContext Result.failure(IllegalStateException("Exported file was not found in app exports directory."))
            }
            appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open destination URI."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun csvCell(raw: String?): String {
        val v = (raw ?: "").replace("\"", "\"\"")
        return "\"$v\""
    }

    private fun writeCrfCsv(file: File, fields: List<CrfField>) {
        val sb = StringBuilder()
        sb.appendLine("Field Name,Field Label,Data Type,Unit,Codelist,Visit/Timepoint,Required,Source Page,Source Evidence,Review Status")
        fields.forEach { f ->
            sb.appendLine(
                listOf(
                    csvCell(f.fieldName),
                    csvCell(f.fieldLabel),
                    csvCell(f.dataTypeEnum.label),
                    csvCell(f.unit),
                    csvCell(f.codelist),
                    csvCell(f.visitTimepoint),
                    csvCell(if (f.requiredField) "YES" else "NO"),
                    csvCell(if (f.sourcePage > 0) "Page ${f.sourcePage}" else "UNKNOWN"),
                    csvCell(f.sourceExcerpt),
                    csvCell(f.reviewStatusEnum.label)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
    }

    private fun writeCrfXlsx(file: File, study: Study, fields: List<CrfField>) {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("TrialForge AI - CRF Specification", study.protocolCode, study.title))
        rows.add(listOf("Field Name", "Field Label", "Data Type", "Unit", "Codelist", "Visit/Timepoint", "Required", "Source Page", "Source Excerpt", "Review Status"))
        fields.forEach { f ->
            rows.add(
                listOf(
                    f.fieldName,
                    f.fieldLabel,
                    f.dataTypeEnum.label,
                    f.unit ?: "",
                    f.codelist ?: "",
                    f.visitTimepoint,
                    if (f.requiredField) "Required" else "Optional",
                    if (f.sourcePage > 0) f.sourcePage.toString() else "UNKNOWN",
                    f.sourceExcerpt,
                    f.reviewStatusEnum.label
                )
            )
        }
        writeMinimalXlsx(file, sheetName = "CRF_Spec", rows = rows)
    }

    private fun writeSdtmXlsx(file: File, study: Study, mappings: List<SdtmMapping>) {
        val rows = mutableListOf<List<String>>()
        rows.add(
            listOf(
                "TrialForge AI - Candidate SDTM Mappings (${study.protocolCode})",
                "DISCLAIMER: Candidate suggestions require human expert review and CDISC validation; not regulatory-approved."
            )
        )
        rows.add(listOf("Clinical Concept", "Proposed Domain", "Proposed Variable", "Rationale", "Source Page", "Source Excerpt", "Mapping Status", "Reviewer Comment"))
        mappings.forEach { m ->
            rows.add(
                listOf(
                    m.clinicalConcept,
                    m.sdtmDomain,
                    m.sdtmVariable,
                    m.rationale,
                    if (m.sourcePage > 0) m.sourcePage.toString() else "UNKNOWN",
                    m.sourceExcerpt,
                    m.mappingStatusEnum.label,
                    m.reviewerComment ?: ""
                )
            )
        }
        writeMinimalXlsx(file, sheetName = "SDTM_Candidates", rows = rows)
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
        .replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]"), " ")

    private fun colLetter(colIdx0: Int): String {
        var idx = colIdx0
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = (idx / 26) - 1
        }
        return sb.toString()
    }

    private fun writeMinimalXlsx(file: File, sheetName: String, rows: List<List<String>>) {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colLetter(cIdx)}$rNum"
                    append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(cellVal)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${escapeXml(sheetName.take(31))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rootRels)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRels)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun writeTraceabilityPdf(file: File, study: Study, links: List<TraceabilityLink>) {
        val lines = mutableListOf<String>()
        lines.add("STUDY: ${study.protocolCode} — ${study.title}")
        lines.add("Phase: ${study.phase} | Status: ${study.statusEnum.label}")
        lines.add("Generated by TrialForge AI (SyntaxTerrors) — Evidence Traceability Report")
        lines.add("----------------------------------------------------------------------")
        if (links.isEmpty()) {
            lines.add("No traceability records found yet.")
        } else {
            links.forEachIndexed { idx, link ->
                lines.add("[${idx + 1}] Source Page: ${if (link.sourcePage > 0) "Page ${link.sourcePage}" else "UNKNOWN"} | Section: ${link.sectionHeading.ifBlank { "N/A" }}")
                lines.add("    Concept: ${link.concept?.title ?: "N/A"} (${link.concept?.reviewStatusEnum?.label ?: "-"})")
                lines.add("    CRF Field: ${link.crfField?.fieldName ?: "Unlinked"} — ${link.crfField?.fieldLabel ?: ""}")
                lines.add("    SDTM Candidate: ${link.sdtmMapping?.let { "${it.sdtmDomain}.${it.sdtmVariable} (${it.mappingStatusEnum.label})" } ?: "None"}")
                lines.add("    Evidence: ${link.sourceExcerpt.take(260)}")
                lines.add("")
            }
        }
        renderTextLinesToPdf(file, "TrialForge AI — Traceability Report", lines)
    }

    private fun writeStudySummaryPdf(
        file: File,
        study: Study,
        concepts: List<ExtractedConcept>,
        crfFields: List<CrfField>,
        mappings: List<SdtmMapping>,
        issues: List<ValidationIssue>,
        auditEvents: List<AuditEvent>
    ) {
        val lines = mutableListOf<String>()
        lines.add("Protocol Code: ${study.protocolCode}")
        lines.add("Title: ${study.title}")
        lines.add("Phase: ${study.phase} | Therapeutic Area: ${study.therapeuticArea ?: "Unspecified"}")
        lines.add("Status: ${study.statusEnum.label}")
        lines.add("Summary Metrics: ${concepts.size} Concepts | ${crfFields.size} CRF Fields | ${mappings.size} SDTM Candidates | ${issues.count { !it.resolved }} Open Validation Findings | ${auditEvents.size} Audit Events")
        lines.add("----------------------------------------------------------------------")
        lines.add("EXTRACTED PROTOCOL INTELLIGENCE:")
        concepts.forEach { c ->
            lines.add("• [${c.categoryEnum.label}] ${c.title} (Page ${c.sourcePage}, ${c.confidenceEnum.label}, ${c.reviewStatusEnum.label})")
            lines.add("  Summary: ${c.valueText.take(240)}")
        }
        lines.add("")
        lines.add("VALIDATION SUMMARY:")
        issues.forEach { issue ->
            lines.add("• [${issue.severityEnum.label}] ${issue.targetLabel}: ${issue.message}")
        }
        renderTextLinesToPdf(file, "TrialForge AI — Study Design Summary", lines)
    }

    private fun renderTextLinesToPdf(file: File, headerTitle: String, rawLines: List<String>) {
        val androidPdfOk = runCatching {
            val doc = PdfDocument()
            try {
                val pageWidth = 595
                val pageHeight = 842
                val margin = 40f
                val maxWidth = pageWidth - margin * 2

                val titlePaint = Paint().apply {
                    color = Color.rgb(14, 116, 144)
                    textSize = 16f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                val bodyPaint = Paint().apply {
                    color = Color.rgb(15, 23, 42)
                    textSize = 10.5f
                    isAntiAlias = true
                }
                val footerPaint = Paint().apply {
                    color = Color.rgb(100, 116, 139)
                    textSize = 9f
                    isAntiAlias = true
                }

                val wrappedLines = mutableListOf<String>()
                rawLines.forEach { line ->
                    if (line.isEmpty()) {
                        wrappedLines.add("")
                    } else {
                        var remaining = line
                        while (remaining.isNotEmpty()) {
                            val count = bodyPaint.breakText(remaining, true, maxWidth, null)
                            val safeCount = count.coerceAtLeast(1)
                            wrappedLines.add(remaining.substring(0, safeCount))
                            remaining = remaining.substring(safeCount).trimStart()
                        }
                    }
                }

                var lineIdx = 0
                var pageNum = 1
                while (lineIdx < wrappedLines.size || pageNum == 1) {
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    var y = 48f
                    canvas.drawText(headerTitle, margin, y, titlePaint)
                    y += 24f

                    while (lineIdx < wrappedLines.size && y < pageHeight - 52f) {
                        canvas.drawText(wrappedLines[lineIdx], margin, y, bodyPaint)
                        y += 15f
                        lineIdx++
                    }

                    canvas.drawText("Page $pageNum • TrialForge AI by SyntaxTerrors (Clinical Study Design Documentation)", margin, pageHeight - 24f, footerPaint)
                    doc.finishPage(page)
                    pageNum++
                }

                FileOutputStream(file).use { doc.writeTo(it) }
            } finally {
                doc.close()
            }
        }.isSuccess

        if (!androidPdfOk || !file.exists() || file.length() < 32L) {
            writeFallbackAsciiPdf(file, headerTitle, rawLines)
        }
    }

    private fun writeFallbackAsciiPdf(file: File, headerTitle: String, rawLines: List<String>) {
        fun pdfEsc(s: String): String = s
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .map { if (it.code in 32..126) it else ' ' }
            .joinToString("")

        val allLines = listOf(headerTitle, "") + rawLines
        val wrapped = allLines.flatMap { line ->
            if (line.length <= 88) listOf(line) else line.chunked(88)
        }.take(45)

        val stream = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf")
            var y = 790
            wrapped.forEach { line ->
                appendLine("1 0 0 1 40 $y Tm (${pdfEsc(line)}) Tj")
                y -= 15
            }
            appendLine("ET")
        }

        val objs = listOf(
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
            "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
            "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n",
            "4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n",
            "5 0 obj << /Length ${stream.toByteArray(Charsets.US_ASCII).size} >>\nstream\n${stream}endstream\nendobj\n"
        )

        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objs.forEach { obj ->
            offsets.add(pdf.length)
            pdf.append(obj)
        }
        val xrefPos = pdf.length
        pdf.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off ->
            pdf.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        pdf.append("trailer << /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        file.writeText(pdf.toString(), Charsets.US_ASCII)
    }

    private fun writeStructuredJson(
        file: File,
        study: Study,
        concepts: List<ExtractedConcept>,
        crfFields: List<CrfField>,
        mappings: List<SdtmMapping>,
        issues: List<ValidationIssue>,
        auditEvents: List<AuditEvent>
    ) {
        val root = JSONObject().apply {
            put("generator", "TrialForge AI 1.0.0 (SyntaxTerrors)")
            put("disclaimer", "AI-extracted concepts and candidate SDTM mappings require expert human review before clinical or regulatory use.")
            put("study", JSONObject().apply {
                put("id", study.id)
                put("title", study.title)
                put("protocolCode", study.protocolCode)
                put("phase", study.phase)
                put("therapeuticArea", study.therapeuticArea)
                put("status", study.status)
            })
            put("concepts", JSONArray().apply {
                concepts.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("category", c.category)
                        put("title", c.title)
                        put("valueText", c.valueText)
                        put("sourcePage", c.sourcePage)
                        put("sectionHeading", c.sectionHeading)
                        put("sourceExcerpt", c.sourceExcerpt)
                        put("confidence", c.confidence)
                        put("reviewStatus", c.reviewStatus)
                        put("reviewerComment", c.reviewerComment)
                    })
                }
            })
            put("crfFields", JSONArray().apply {
                crfFields.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("conceptId", f.conceptId)
                        put("fieldName", f.fieldName)
                        put("fieldLabel", f.fieldLabel)
                        put("dataType", f.dataType)
                        put("unit", f.unit)
                        put("codelist", f.codelist)
                        put("visitTimepoint", f.visitTimepoint)
                        put("requiredField", f.requiredField)
                        put("sourcePage", f.sourcePage)
                        put("sourceExcerpt", f.sourceExcerpt)
                        put("reviewStatus", f.reviewStatus)
                    })
                }
            })
            put("sdtmCandidateMappings", JSONArray().apply {
                mappings.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("crfFieldId", m.crfFieldId)
                        put("conceptId", m.conceptId)
                        put("clinicalConcept", m.clinicalConcept)
                        put("sdtmDomain", m.sdtmDomain)
                        put("sdtmVariable", m.sdtmVariable)
                        put("rationale", m.rationale)
                        put("sourcePage", m.sourcePage)
                        put("sourceExcerpt", m.sourceExcerpt)
                        put("mappingStatus", m.mappingStatus)
                    })
                }
            })
            put("validationIssues", JSONArray().apply {
                issues.forEach { i ->
                    put(JSONObject().apply {
                        put("ruleCode", i.ruleCode)
                        put("severity", i.severity)
                        put("targetLabel", i.targetLabel)
                        put("message", i.message)
                        put("resolved", i.resolved)
                    })
                }
            })
            put("auditEvents", JSONArray().apply {
                auditEvents.forEach { a ->
                    put(JSONObject().apply {
                        put("actorName", a.actorName)
                        put("actionType", a.actionType)
                        put("targetType", a.targetType)
                        put("summary", a.summary)
                        put("comment", a.comment)
                    })
                }
            })
        }
        file.writeText(root.toString(2), Charsets.UTF_8)
    }
}
