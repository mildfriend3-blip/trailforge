package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

enum class StudyStatus(val label: String) {
    DRAFT("Draft"),
    PROCESSING("Processing"),
    IN_REVIEW("In Review"),
    READY_FOR_EXPORT("Ready for Export"),
    ARCHIVED("Archived")
}

enum class DocumentStatus(val label: String) {
    QUEUED("Queued"),
    EXTRACTING("Extracting Text"),
    ANALYZING("AI Structuring"),
    COMPLETED("Completed"),
    FAILED("Failed")
}

enum class ConceptCategory(val label: String, val sortOrder: Int) {
    STUDY_TITLE("Study Title", 1),
    PROTOCOL_ID("Protocol Identifier", 2),
    STUDY_PHASE("Study Phase", 3),
    STUDY_DESIGN("Study Design", 4),
    OBJECTIVES("Study Objectives", 5),
    STUDY_ARMS("Study Arms", 6),
    POPULATION("Study Population", 7),
    INCLUSION_CRITERIA("Inclusion Criteria", 8),
    EXCLUSION_CRITERIA("Exclusion Criteria", 9),
    PRIMARY_ENDPOINTS("Primary Endpoints", 10),
    SECONDARY_ENDPOINTS("Secondary Endpoints", 11),
    VISIT_SCHEDULE("Visit Schedule", 12),
    ASSESSMENTS("Assessments", 13),
    SAFETY_INFORMATION("Safety Information", 14)
}

enum class ConfidenceLevel(val label: String) {
    HIGH("High Confidence"),
    MEDIUM("Medium Confidence"),
    NEEDS_REVIEW("Needs Review"),
    UNKNOWN("Unknown")
}

enum class ReviewStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    EDITED("Edited"),
    REJECTED("Rejected")
}

enum class CrfDataType(val label: String) {
    TEXT("Text"),
    INTEGER("Integer"),
    FLOAT("Decimal"),
    DATE("Date"),
    CODELIST("Codelist"),
    BOOLEAN("Boolean")
}

enum class MappingStatus(val label: String) {
    PROPOSED("AI Candidate"),
    NEEDS_REVIEW("Needs Review"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

enum class ValidationSeverity(val label: String) {
    VALID("Valid"),
    WARNING("Warning"),
    NEEDS_REVIEW("Needs Review"),
    MISSING_EVIDENCE("Missing Evidence"),
    APPROVED("Approved")
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    CSV("CRF Specification CSV", "csv", "text/csv"),
    XLSX_CRF("CRF Specification XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    XLSX_SDTM("Candidate SDTM Mapping XLSX", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF_TRACEABILITY("Traceability Report PDF", "pdf", "application/pdf"),
    PDF_SUMMARY("Study Summary PDF", "pdf", "application/pdf"),
    JSON("Structured JSON", "json", "application/json")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val organization: String? = null,
    val role: String = "Clinical Data Manager",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName.ifBlank { "Researcher" }.take(120))
        email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(254)) }
        organization?.takeIf { it.isNotBlank() }?.let { put("organization", it.take(150)) }
        put("role", role.takeIf {
            it in listOf("Clinical Data Manager", "Study Designer", "Principal Investigator", "Researcher")
        } ?: "Clinical Data Manager")
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class Study(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val protocolCode: String = "",
    val phase: String = "Phase II",
    val therapeuticArea: String? = null,
    val description: String? = null,
    val status: String = StudyStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: StudyStatus get() = safeEnum(status, StudyStatus.DRAFT)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("title", title.trim().take(200))
        put("protocolCode", protocolCode.trim().take(64))
        put("phase", phase.trim().ifBlank { "Phase II" }.take(40))
        therapeuticArea?.trim()?.takeIf { it.isNotEmpty() }?.let { put("therapeuticArea", it.take(120)) }
        description?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it.take(2000)) }
        put("status", statusEnum.name)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ProtocolDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val fileName: String = "",
    val mimeType: String = "application/pdf",
    val sizeBytes: Long = 0L,
    val pageCount: Long = 0L,
    val sha256Hash: String? = null,
    val status: String = DocumentStatus.QUEUED.name,
    val errorMessage: String? = null,
    val consentGranted: Boolean = false,
    val localCachePath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: DocumentStatus get() = safeEnum(status, DocumentStatus.QUEUED)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        put("fileName", fileName.take(255))
        put("mimeType", mimeType.take(100))
        put("sizeBytes", sizeBytes.coerceIn(0L, 26_214_400L))
        put("pageCount", pageCount.coerceIn(0L, 2000L))
        sha256Hash?.takeIf { it.isNotBlank() }?.let { put("sha256Hash", it.take(128)) }
        put("status", statusEnum.name)
        errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(1000)) }
        put("consentGranted", consentGranted)
        localCachePath?.takeIf { it.isNotBlank() }?.let { put("localCachePath", it.take(500)) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ExtractedConcept(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val documentId: String = "",
    val category: String = ConceptCategory.STUDY_TITLE.name,
    val title: String = "",
    val valueText: String = "",
    val sourcePage: Long = 0L,
    val sectionHeading: String? = null,
    val sourceExcerpt: String = "",
    val confidence: String = ConfidenceLevel.NEEDS_REVIEW.name,
    val reviewStatus: String = ReviewStatus.PENDING.name,
    val reviewerComment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ConceptCategory get() = safeEnum(category, ConceptCategory.STUDY_TITLE)
    val confidenceEnum: ConfidenceLevel get() = safeEnum(confidence, ConfidenceLevel.NEEDS_REVIEW)
    val reviewStatusEnum: ReviewStatus get() = safeEnum(reviewStatus, ReviewStatus.PENDING)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        put("documentId", documentId)
        put("category", categoryEnum.name)
        put("title", title.ifBlank { categoryEnum.label }.take(200))
        put("valueText", valueText.ifBlank { "UNKNOWN" }.take(4000))
        put("sourcePage", sourcePage.coerceIn(0L, 2000L))
        sectionHeading?.takeIf { it.isNotBlank() }?.let { put("sectionHeading", it.take(200)) }
        put("sourceExcerpt", sourceExcerpt.take(4000))
        put("confidence", confidenceEnum.name)
        put("reviewStatus", reviewStatusEnum.name)
        reviewerComment?.takeIf { it.isNotBlank() }?.let { put("reviewerComment", it.take(2000)) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CrfField(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val conceptId: String? = null,
    val fieldName: String = "",
    val fieldLabel: String = "",
    val dataType: String = CrfDataType.TEXT.name,
    val unit: String? = null,
    val codelist: String? = null,
    val visitTimepoint: String = "",
    val requiredField: Boolean = false,
    val sourcePage: Long = 0L,
    val sourceExcerpt: String = "",
    val reviewStatus: String = ReviewStatus.PENDING.name,
    val reviewerComment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dataTypeEnum: CrfDataType get() = safeEnum(dataType, CrfDataType.TEXT)
    val reviewStatusEnum: ReviewStatus get() = safeEnum(reviewStatus, ReviewStatus.PENDING)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        conceptId?.takeIf { it.isNotBlank() }?.let { put("conceptId", it.take(128)) }
        put("fieldName", fieldName.trim().ifBlank { "FIELD_1" }.take(80))
        put("fieldLabel", fieldLabel.trim().ifBlank { "Clinical Field" }.take(200))
        put("dataType", dataTypeEnum.name)
        unit?.trim()?.takeIf { it.isNotEmpty() }?.let { put("unit", it.take(60)) }
        codelist?.trim()?.takeIf { it.isNotEmpty() }?.let { put("codelist", it.take(1000)) }
        put("visitTimepoint", visitTimepoint.trim().take(200))
        put("requiredField", requiredField)
        put("sourcePage", sourcePage.coerceIn(0L, 2000L))
        put("sourceExcerpt", sourceExcerpt.take(4000))
        put("reviewStatus", reviewStatusEnum.name)
        reviewerComment?.takeIf { it.isNotBlank() }?.let { put("reviewerComment", it.take(2000)) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SdtmMapping(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val crfFieldId: String? = null,
    val conceptId: String? = null,
    val clinicalConcept: String = "",
    val sdtmDomain: String = "",
    val sdtmVariable: String = "",
    val rationale: String = "",
    val sourcePage: Long = 0L,
    val sourceExcerpt: String = "",
    val mappingStatus: String = MappingStatus.PROPOSED.name,
    val reviewerComment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val mappingStatusEnum: MappingStatus get() = safeEnum(mappingStatus, MappingStatus.PROPOSED)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        crfFieldId?.takeIf { it.isNotBlank() }?.let { put("crfFieldId", it.take(128)) }
        conceptId?.takeIf { it.isNotBlank() }?.let { put("conceptId", it.take(128)) }
        put("clinicalConcept", clinicalConcept.trim().ifBlank { "Clinical Concept" }.take(200))
        put("sdtmDomain", sdtmDomain.trim().uppercase().ifBlank { "SUPP" }.take(24))
        put("sdtmVariable", sdtmVariable.trim().uppercase().ifBlank { "QVAL" }.take(40))
        put("rationale", rationale.trim().take(2000))
        put("sourcePage", sourcePage.coerceIn(0L, 2000L))
        put("sourceExcerpt", sourceExcerpt.take(4000))
        put("mappingStatus", mappingStatusEnum.name)
        reviewerComment?.takeIf { it.isNotBlank() }?.let { put("reviewerComment", it.take(2000)) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ValidationIssue(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val ruleCode: String = "",
    val severity: String = ValidationSeverity.NEEDS_REVIEW.name,
    val targetType: String = "",
    val targetId: String = "",
    val targetLabel: String = "",
    val message: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val severityEnum: ValidationSeverity get() = safeEnum(severity, ValidationSeverity.NEEDS_REVIEW)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        put("ruleCode", ruleCode.take(64))
        put("severity", severityEnum.name)
        put("targetType", targetType.take(40))
        put("targetId", targetId.take(128))
        put("targetLabel", targetLabel.take(200))
        put("message", message.ifBlank { "Validation finding" }.take(2000))
        put("resolved", resolved)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AuditEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val actorName: String = "",
    val actionType: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val comment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        put("actorName", actorName.ifBlank { "Researcher" }.take(120))
        put("actionType", actionType.ifBlank { "ACTION" }.take(64))
        put("targetType", targetType.ifBlank { "STUDY" }.take(64))
        put("targetId", targetId.take(128))
        put("summary", summary.ifBlank { "Updated study record" }.take(500))
        comment?.takeIf { it.isNotBlank() }?.let { put("comment", it.take(2000)) }
        put("createdAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ExportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studyId: String = "",
    val format: String = ExportFormat.CSV.name,
    val fileName: String = "",
    val localFilePath: String = "",
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val formatEnum: ExportFormat get() = safeEnum(format, ExportFormat.CSV)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("studyId", studyId)
        put("format", formatEnum.name)
        put("fileName", fileName.ifBlank { "export.txt" }.take(255))
        put("localFilePath", localFilePath.take(500))
        put("itemCount", itemCount.coerceIn(0L, 100_000L))
        put("createdAt", FieldValue.serverTimestamp())
    }
}

data class TraceabilityLink(
    val id: String,
    val sourcePage: Long,
    val sectionHeading: String,
    val sourceExcerpt: String,
    val concept: ExtractedConcept?,
    val crfField: CrfField?,
    val sdtmMapping: SdtmMapping?
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
