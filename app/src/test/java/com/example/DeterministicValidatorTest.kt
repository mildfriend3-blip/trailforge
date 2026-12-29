package com.example

import com.example.data.model.ConceptCategory
import com.example.data.model.ConfidenceLevel
import com.example.data.model.CrfDataType
import com.example.data.model.CrfField
import com.example.data.model.ExtractedConcept
import com.example.data.model.MappingStatus
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.data.model.ValidationSeverity
import com.example.domain.DeterministicValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicValidatorTest {

    @Test
    fun `detects missing evidence, conflicting phase, and unmapped CRF field`() {
        val concepts = listOf(
            ExtractedConcept(
                id = "c1",
                category = ConceptCategory.STUDY_PHASE.name,
                title = "Phase Declaration A",
                valueText = "Phase II",
                sourcePage = 1L,
                sourceExcerpt = "This is a Phase II multicenter trial.",
                confidence = ConfidenceLevel.HIGH.name,
                reviewStatus = ReviewStatus.APPROVED.name
            ),
            ExtractedConcept(
                id = "c2",
                category = ConceptCategory.STUDY_PHASE.name,
                title = "Phase Declaration B",
                valueText = "Phase III",
                sourcePage = 0L,
                sourceExcerpt = "",
                confidence = ConfidenceLevel.NEEDS_REVIEW.name,
                reviewStatus = ReviewStatus.PENDING.name
            ),
            ExtractedConcept(
                id = "c3",
                category = ConceptCategory.VISIT_SCHEDULE.name,
                title = "Visit Schedule",
                valueText = "Screening, Baseline, Week 4, End of Study",
                sourcePage = 12L,
                sourceExcerpt = "Table 1 Schedule of Assessments: Screening, Baseline, Week 4.",
                confidence = ConfidenceLevel.HIGH.name,
                reviewStatus = ReviewStatus.APPROVED.name
            )
        )

        val crfs = listOf(
            CrfField(
                id = "f1",
                fieldName = "ECOG_PS",
                fieldLabel = "ECOG Performance Status",
                dataType = CrfDataType.CODELIST.name,
                codelist = null,
                visitTimepoint = "Cycle 99",
                sourcePage = 14L,
                sourceExcerpt = "ECOG score recorded prior to dosing.",
                reviewStatus = ReviewStatus.PENDING.name
            )
        )

        val issues = DeterministicValidator.validateStudy(concepts, crfs, emptyList())
        val ruleCodes = issues.map { it.ruleCode }.toSet()

        assertTrue(ruleCodes.contains("EVIDENCE_01"))
        assertTrue(ruleCodes.contains("CONFIDENCE_02"))
        assertTrue(ruleCodes.contains("CONFLICT_03"))
        assertTrue(ruleCodes.contains("VISIT_MISMATCH_06"))
        assertTrue(ruleCodes.contains("CRF_CODELIST_07"))
        assertTrue(ruleCodes.contains("MAPPING_MISSING_08"))
        assertTrue(ruleCodes.contains("REVIEW_GATE_09"))
    }

    @Test
    fun `returns approved integrity record when all checks pass and items are approved`() {
        val concepts = listOf(
            ExtractedConcept(
                id = "c1",
                category = ConceptCategory.STUDY_TITLE.name,
                title = "Official Title",
                valueText = "Randomized Trial of SYN-101",
                sourcePage = 1L,
                sourceExcerpt = "Title: Randomized Trial of SYN-101 in Solid Tumors",
                confidence = ConfidenceLevel.HIGH.name,
                reviewStatus = ReviewStatus.APPROVED.name
            )
        )
        val crfs = listOf(
            CrfField(
                id = "f1",
                conceptId = "c1",
                fieldName = "SYS_BP",
                fieldLabel = "Systolic Blood Pressure",
                dataType = CrfDataType.INTEGER.name,
                unit = "mmHg",
                visitTimepoint = "Screening",
                requiredField = true,
                sourcePage = 8L,
                sourceExcerpt = "Vital signs including systolic blood pressure will be collected at Screening.",
                reviewStatus = ReviewStatus.APPROVED.name
            )
        )
        val mappings = listOf(
            SdtmMapping(
                id = "m1",
                crfFieldId = "f1",
                conceptId = "c1",
                clinicalConcept = "Systolic Blood Pressure",
                sdtmDomain = "VS",
                sdtmVariable = "VSORRES",
                rationale = "Standard Vital Signs result variable.",
                sourcePage = 8L,
                sourceExcerpt = "Vital signs including systolic blood pressure will be collected at Screening.",
                mappingStatus = MappingStatus.APPROVED.name
            )
        )

        val issues = DeterministicValidator.validateStudy(concepts, crfs, mappings)
        assertEquals(1, issues.size)
        assertEquals("STUDY_VALID_00", issues.first().ruleCode)
        assertEquals(ValidationSeverity.APPROVED, issues.first().severityEnum)
    }
}
