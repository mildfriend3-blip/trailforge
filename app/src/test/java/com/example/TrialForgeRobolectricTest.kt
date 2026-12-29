package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AuditEvent
import com.example.data.model.ConceptCategory
import com.example.data.model.ConfidenceLevel
import com.example.data.model.CrfDataType
import com.example.data.model.CrfField
import com.example.data.model.ExportFormat
import com.example.data.model.ExtractedConcept
import com.example.data.model.MappingStatus
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.data.model.Study
import com.example.data.model.TraceabilityLink
import com.example.domain.ExportEngine
import com.example.domain.PdfEngine
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.StudyFormDialog
import com.example.ui.theme.TrialForgeTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrialForgeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `application identity matches TrialForge AI and SyntaxTerrors package`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TrialForge AI", context.getString(R.string.app_name))
        assertEquals("com.syntaxterrors.trialforgeai", context.packageName)
    }

    @Test
    fun `export engine generates valid csv xlsx json and pdf files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ExportEngine(context)

        val study = Study(
            id = "s1",
            userId = "u1",
            title = "Phase II Trial of SYN-01",
            protocolCode = "SYN-ONC-202",
            phase = "Phase II"
        )
        val concepts = listOf(
            ExtractedConcept(
                id = "c1",
                category = ConceptCategory.PRIMARY_ENDPOINTS.name,
                title = "Overall Response Rate",
                valueText = "Confirmed ORR per RECIST 1.1",
                sourcePage = 5L,
                sectionHeading = "3.1 Primary Endpoint",
                sourceExcerpt = "The primary endpoint is ORR evaluated per RECIST v1.1.",
                confidence = ConfidenceLevel.HIGH.name,
                reviewStatus = ReviewStatus.APPROVED.name
            )
        )
        val crfs = listOf(
            CrfField(
                id = "f1",
                conceptId = "c1",
                fieldName = "ORR_RESP",
                fieldLabel = "Best Overall Tumor Response",
                dataType = CrfDataType.CODELIST.name,
                codelist = "CR|PR|SD|PD",
                visitTimepoint = "Week 8",
                requiredField = true,
                sourcePage = 5L,
                sourceExcerpt = "Evaluated per RECIST v1.1.",
                reviewStatus = ReviewStatus.APPROVED.name
            )
        )
        val mappings = listOf(
            SdtmMapping(
                id = "m1",
                crfFieldId = "f1",
                conceptId = "c1",
                clinicalConcept = "Tumor Response",
                sdtmDomain = "RS",
                sdtmVariable = "RSORRES",
                rationale = "RECIST response result.",
                sourcePage = 5L,
                sourceExcerpt = "Evaluated per RECIST v1.1.",
                mappingStatus = MappingStatus.PROPOSED.name
            )
        )
        val links = listOf(
            TraceabilityLink(
                id = "t1",
                sourcePage = 5L,
                sectionHeading = "3.1 Primary Endpoint",
                sourceExcerpt = "Evaluated per RECIST v1.1.",
                concept = concepts.first(),
                crfField = crfs.first(),
                sdtmMapping = mappings.first()
            )
        )
        val audits = listOf(
            AuditEvent(
                id = "a1",
                actorName = "Dr. Lin",
                actionType = "APPROVE",
                targetType = "CRF_FIELD",
                summary = "Approved ORR_RESP"
            )
        )

        val csvRes = engine.generateExport(ExportFormat.CSV, study, concepts, crfs, mappings, emptyList(), audits, links)
        assertTrue(csvRes.isSuccess)
        val csvFile = File(csvRes.getOrThrow().filePath)
        assertTrue(csvFile.exists())
        assertTrue(csvFile.readText().contains("ORR_RESP"))

        val xlsxRes = engine.generateExport(ExportFormat.XLSX_CRF, study, concepts, crfs, mappings, emptyList(), audits, links)
        assertTrue(xlsxRes.isSuccess)
        val xlsxFile = File(xlsxRes.getOrThrow().filePath)
        ZipFile(xlsxFile).use { zip ->
            assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null)
        }

        val jsonRes = engine.generateExport(ExportFormat.JSON, study, concepts, crfs, mappings, emptyList(), audits, links)
        assertTrue(jsonRes.isSuccess)
        assertTrue(File(jsonRes.getOrThrow().filePath).readText().contains("SYN-ONC-202"))

        val pdfRes = engine.generateExport(ExportFormat.PDF_TRACEABILITY, study, concepts, crfs, mappings, emptyList(), audits, links)
        assertTrue(pdfRes.isSuccess)
        val pdfBytes = File(pdfRes.getOrThrow().filePath).readBytes()
        assertTrue(pdfBytes.size > 100)
        assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))
    }

    @Test
    fun `onboarding skip button finishes onboarding flow`() {
        var finished = false
        composeRule.setContent {
            TrialForgeTheme(darkTheme = true) {
                OnboardingScreen(onFinishOnboarding = { finished = true })
            }
        }
        composeRule.onNodeWithText("Protocol Intelligence with Page Evidence").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        assertTrue(finished)
    }

    @Test
    fun `study creation dialog validates blank protocol code`() {
        var saved = false
        composeRule.setContent {
            TrialForgeTheme(darkTheme = true) {
                StudyFormDialog(
                    initialStudy = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _ -> saved = true }
                )
            }
        }
        composeRule.onNodeWithTag("save_study_button").performClick()
        composeRule.onNodeWithText("Please enter a study title (at least 2 characters).").assertExists()
        assertTrue(!saved)
    }

    @Test
    fun `pdf and export engines reject paths outside confined app directories`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)
        val exportEngine = ExportEngine(context)

        val outsideFile = File(context.filesDir, "outside_secret.txt").apply { writeText("test") }
        val pdfRes = pdfEngine.extractPagesFromLocalFile(outsideFile.absolutePath)
        assertTrue(pdfRes.isFailure)
        assertTrue(pdfEngine.renderPageBitmap(outsideFile.absolutePath, 1) == null)
        assertTrue(exportEngine.buildShareIntent(outsideFile.absolutePath, "text/plain", "Secret") == null)
        outsideFile.delete()
    }
}
