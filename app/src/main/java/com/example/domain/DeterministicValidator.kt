package com.example.domain

import com.example.data.model.ConceptCategory
import com.example.data.model.ConfidenceLevel
import com.example.data.model.CrfDataType
import com.example.data.model.CrfField
import com.example.data.model.ExtractedConcept
import com.example.data.model.MappingStatus
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.data.model.ValidationIssue
import com.example.data.model.ValidationSeverity

/**
 * Pure deterministic study-design validation engine.
 * Executes repeatable rules completely independent of LLM outputs.
 */
object DeterministicValidator {

    fun validateStudy(
        concepts: List<ExtractedConcept>,
        crfFields: List<CrfField>,
        mappings: List<SdtmMapping>
    ): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()

        // 1. Missing source evidence on concepts
        concepts.forEach { concept ->
            if (concept.sourcePage <= 0L || concept.sourceExcerpt.isBlank()) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "EVIDENCE_01",
                        severity = ValidationSeverity.MISSING_EVIDENCE.name,
                        targetType = "CONCEPT",
                        targetId = concept.id,
                        targetLabel = concept.title,
                        message = "Concept '${concept.title}' lacks a verified source page or supporting excerpt."
                    )
                )
            }
            if (concept.confidenceEnum == ConfidenceLevel.UNKNOWN ||
                concept.confidenceEnum == ConfidenceLevel.NEEDS_REVIEW ||
                concept.valueText.equals("UNKNOWN", ignoreCase = true)
            ) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "CONFIDENCE_02",
                        severity = ValidationSeverity.NEEDS_REVIEW.name,
                        targetType = "CONCEPT",
                        targetId = concept.id,
                        targetLabel = concept.title,
                        message = "Concept '${concept.title}' is marked ${concept.confidenceEnum.label} and requires expert verification."
                    )
                )
            }
        }

        // 2. Conflicting study information (Protocol ID or Phase duplicates with differing values)
        listOf(ConceptCategory.PROTOCOL_ID, ConceptCategory.STUDY_PHASE).forEach { cat ->
            val values = concepts
                .filter { it.categoryEnum == cat && !it.valueText.equals("UNKNOWN", ignoreCase = true) }
                .map { it.valueText.trim() }
                .distinct()
            if (values.size > 1) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "CONFLICT_03",
                        severity = ValidationSeverity.WARNING.name,
                        targetType = "CONCEPT",
                        targetId = concepts.first { it.categoryEnum == cat }.id,
                        targetLabel = cat.label,
                        message = "Conflicting ${cat.label} values detected: ${values.joinToString(" vs ")}"
                    )
                )
            }
        }

        // 3. CRF completeness & visit consistency
        val visitText = concepts
            .filter { it.categoryEnum == ConceptCategory.VISIT_SCHEDULE }
            .joinToString(" ") { it.valueText.lowercase() }

        val mappedCrfIds = mappings.mapNotNull { it.crfFieldId }.toSet()

        crfFields.forEach { field ->
            if (field.sourcePage <= 0L || field.sourceExcerpt.isBlank()) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "CRF_EVIDENCE_04",
                        severity = ValidationSeverity.MISSING_EVIDENCE.name,
                        targetType = "CRF_FIELD",
                        targetId = field.id,
                        targetLabel = field.fieldName,
                        message = "CRF field '${field.fieldName}' has no source page or excerpt."
                    )
                )
            }
            if (field.visitTimepoint.isBlank()) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "CRF_INCOMPLETE_05",
                        severity = ValidationSeverity.WARNING.name,
                        targetType = "CRF_FIELD",
                        targetId = field.id,
                        targetLabel = field.fieldName,
                        message = "CRF field '${field.fieldName}' is missing a Visit/Timepoint assignment."
                    )
                )
            } else if (visitText.isNotBlank() &&
                !field.visitTimepoint.equals("Screening", ignoreCase = true) &&
                !field.visitTimepoint.equals("Baseline", ignoreCase = true) &&
                !field.visitTimepoint.equals("Unscheduled", ignoreCase = true)
            ) {
                val token = field.visitTimepoint.lowercase().split(Regex("\\s+")).firstOrNull().orEmpty()
                if (token.length >= 3 && !visitText.contains(token)) {
                    issues.add(
                        ValidationIssue(
                            ruleCode = "VISIT_MISMATCH_06",
                            severity = ValidationSeverity.WARNING.name,
                            targetType = "CRF_FIELD",
                            targetId = field.id,
                            targetLabel = field.fieldName,
                            message = "Visit '${field.visitTimepoint}' on '${field.fieldName}' was not matched in extracted Visit Schedule."
                        )
                    )
                }
            }

            if (field.dataTypeEnum == CrfDataType.CODELIST && field.codelist.isNullOrBlank()) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "CRF_CODELIST_07",
                        severity = ValidationSeverity.WARNING.name,
                        targetType = "CRF_FIELD",
                        targetId = field.id,
                        targetLabel = field.fieldName,
                        message = "Codelist CRF field '${field.fieldName}' has no enumerated values defined."
                    )
                )
            }

            if (field.id.isNotBlank() && field.id !in mappedCrfIds) {
                issues.add(
                    ValidationIssue(
                        ruleCode = "MAPPING_MISSING_08",
                        severity = ValidationSeverity.WARNING.name,
                        targetType = "CRF_FIELD",
                        targetId = field.id,
                        targetLabel = field.fieldName,
                        message = "CRF field '${field.fieldName}' does not have a candidate SDTM mapping yet."
                    )
                )
            }
        }

        // 4. Unapproved outputs check
        val unapprovedConcepts = concepts.count { it.reviewStatusEnum == ReviewStatus.PENDING }
        val unapprovedCrfs = crfFields.count { it.reviewStatusEnum == ReviewStatus.PENDING }
        val unapprovedMappings = mappings.count {
            it.mappingStatusEnum == MappingStatus.PROPOSED || it.mappingStatusEnum == MappingStatus.NEEDS_REVIEW
        }

        if (unapprovedConcepts + unapprovedCrfs + unapprovedMappings > 0) {
            issues.add(
                ValidationIssue(
                    ruleCode = "REVIEW_GATE_09",
                    severity = ValidationSeverity.NEEDS_REVIEW.name,
                    targetType = "STUDY",
                    targetId = "review_gate",
                    targetLabel = "Expert Review Gate",
                    message = "Pending sign-off: $unapprovedConcepts concepts, $unapprovedCrfs CRF fields, $unapprovedMappings candidate SDTM mappings."
                )
            )
        }

        if (issues.isEmpty() && (concepts.isNotEmpty() || crfFields.isNotEmpty())) {
            issues.add(
                ValidationIssue(
                    ruleCode = "STUDY_VALID_00",
                    severity = ValidationSeverity.APPROVED.name,
                    targetType = "STUDY",
                    targetId = "all",
                    targetLabel = "Study Specification Integrity",
                    message = "All deterministic checks passed and all study design outputs are approved.",
                    resolved = true
                )
            )
        }

        return issues
    }
}
