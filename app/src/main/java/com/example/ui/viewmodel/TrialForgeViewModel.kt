package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NetworkMonitor
import com.example.data.model.AuditEvent
import com.example.data.model.CrfDataType
import com.example.data.model.CrfField
import com.example.data.model.DocumentStatus
import com.example.data.model.ExportFormat
import com.example.data.model.ExportRecord
import com.example.data.model.ExtractedConcept
import com.example.data.model.MappingStatus
import com.example.data.model.ProtocolDocument
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.data.model.Study
import com.example.data.model.StudyStatus
import com.example.data.model.TraceabilityLink
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.ValidationIssue
import com.example.data.repository.StudyRepository
import com.example.domain.DeterministicValidator
import com.example.domain.ExportEngine
import com.example.domain.GeminiProtocolExtractor
import com.example.domain.PdfEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

data class DashboardMetrics(
    val activeStudiesCount: Int = 0,
    val totalProtocolsCount: Int = 0,
    val docsAwaitingProcessing: Int = 0,
    val crfsAwaitingReview: Int = 0,
    val mappingsAwaitingReview: Int = 0,
    val recentAuditEvents: List<AuditEvent> = emptyList()
)

data class StudyWorkspaceData(
    val study: Study,
    val documents: List<ProtocolDocument> = emptyList(),
    val concepts: List<ExtractedConcept> = emptyList(),
    val crfFields: List<CrfField> = emptyList(),
    val sdtmMappings: List<SdtmMapping> = emptyList(),
    val validationIssues: List<ValidationIssue> = emptyList(),
    val auditEvents: List<AuditEvent> = emptyList(),
    val exports: List<ExportRecord> = emptyList(),
    val traceabilityLinks: List<TraceabilityLink> = emptyList()
)

sealed interface ProcessingUiState {
    data object Idle : ProcessingUiState
    data class Running(val stepLabel: String, val progress: Float) : ProcessingUiState
    data class Completed(val message: String) : ProcessingUiState
    data class Failed(val message: String, val canRetry: Boolean) : ProcessingUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class TrialForgeViewModel(
    private val currentUserId: String,
    private val repository: StudyRepository,
    private val pdfEngine: PdfEngine,
    private val extractor: GeminiProtocolExtractor,
    private val exportEngine: ExportEngine,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    companion object {
        private const val TAG = "TrialForgeVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val profileState: StateFlow<UserProfile?> = repository.observeProfile(currentUserId)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Profile stream error", unwrapFirestoreError(error))
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val studiesState: StateFlow<UiState<List<Study>>> = repository.observeStudies(currentUserId)
        .map<List<Study>, UiState<List<Study>>> { list ->
            val sorted = list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            UiState.Success(sorted)
        }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Studies stream error", root)
            emit(UiState.Error(root.message ?: "Unable to load studies."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedStudyId = MutableStateFlow<String?>(null)
    val selectedStudyId: StateFlow<String?> = _selectedStudyId.asStateFlow()

    val workspaceState: StateFlow<UiState<StudyWorkspaceData?>> = combine(
        studiesState,
        _selectedStudyId
    ) { studiesUi, selectedId ->
        studiesUi to selectedId
    }.flatMapLatest { (studiesUi, selectedId) ->
        when (studiesUi) {
            is UiState.Loading -> flowOf(UiState.Loading)
            is UiState.Error -> flowOf(UiState.Error(studiesUi.message))
            is UiState.Success -> {
                val targetStudy = studiesUi.data.firstOrNull { it.id == selectedId }
                    ?: studiesUi.data.firstOrNull()
                if (targetStudy == null) {
                    flowOf(UiState.Success(null))
                } else {
                    observeStudyBundle(targetStudy)
                        .map<StudyWorkspaceData, UiState<StudyWorkspaceData?>> { UiState.Success(it) }
                        .catch { err ->
                            val fsError = unwrapFirestoreError(err)
                            if (fsError == null && err is CancellationException) throw err
                            emit(UiState.Error((fsError ?: err).message ?: "Failed to load study workspace."))
                        }
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dashboardMetrics: StateFlow<DashboardMetrics> = studiesState.flatMapLatest { studiesUi ->
        if (studiesUi !is UiState.Success || studiesUi.data.isEmpty()) {
            flowOf(DashboardMetrics())
        } else {
            val activeStudies = studiesUi.data
            val perStudyFlows = activeStudies.take(12).map { study ->
                combine(
                    repository.observeDocuments(currentUserId, study.id).catch { emit(emptyList()) },
                    repository.observeCrfFields(currentUserId, study.id).catch { emit(emptyList()) },
                    repository.observeSdtmMappings(currentUserId, study.id).catch { emit(emptyList()) },
                    repository.observeAuditEvents(currentUserId, study.id).catch { emit(emptyList()) }
                ) { docs, crfs, maps, audits ->
                    StudySummaryCounts(
                        docsCount = docs.size,
                        pendingDocs = docs.count {
                            it.statusEnum == DocumentStatus.QUEUED ||
                                it.statusEnum == DocumentStatus.EXTRACTING ||
                                it.statusEnum == DocumentStatus.ANALYZING ||
                                it.statusEnum == DocumentStatus.FAILED
                        },
                        pendingCrfs = crfs.count { it.reviewStatusEnum == ReviewStatus.PENDING },
                        pendingMappings = maps.count {
                            it.mappingStatusEnum == MappingStatus.PROPOSED ||
                                it.mappingStatusEnum == MappingStatus.NEEDS_REVIEW
                        },
                        audits = audits
                    )
                }
            }
            combine(perStudyFlows) { countsArray ->
                DashboardMetrics(
                    activeStudiesCount = activeStudies.count { it.statusEnum.name != "ARCHIVED" },
                    totalProtocolsCount = countsArray.sumOf { it.docsCount },
                    docsAwaitingProcessing = countsArray.sumOf { it.pendingDocs },
                    crfsAwaitingReview = countsArray.sumOf { it.pendingCrfs },
                    mappingsAwaitingReview = countsArray.sumOf { it.pendingMappings },
                    recentAuditEvents = countsArray
                        .flatMap { it.audits }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(8)
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DashboardMetrics())

    private val _processingState = MutableStateFlow<ProcessingUiState>(ProcessingUiState.Idle)
    val processingState: StateFlow<ProcessingUiState> = _processingState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeUploadJob: Job? = null
    private var lastRetryParams: Pair<String, String>? = null // studyId to localFilePath

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserProfile(
                    userId = currentUserId,
                    displayName = user.displayName ?: "Clinical Researcher",
                    email = user.email
                )
            }
        }
    }

    private fun observeStudyBundle(study: Study): Flow<StudyWorkspaceData> {
        val sid = study.id
        return combine(
            repository.observeDocuments(currentUserId, sid),
            repository.observeConcepts(currentUserId, sid),
            repository.observeCrfFields(currentUserId, sid),
            repository.observeSdtmMappings(currentUserId, sid),
            repository.observeValidationIssues(currentUserId, sid),
            repository.observeAuditEvents(currentUserId, sid),
            repository.observeExports(currentUserId, sid)
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            val docs = (arr[0] as List<ProtocolDocument>).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            @Suppress("UNCHECKED_CAST")
            val concepts = (arr[1] as List<ExtractedConcept>).sortedBy { it.categoryEnum.sortOrder }
            @Suppress("UNCHECKED_CAST")
            val crfs = (arr[2] as List<CrfField>).sortedBy { it.sourcePage }
            @Suppress("UNCHECKED_CAST")
            val maps = (arr[3] as List<SdtmMapping>).sortedBy { it.sdtmDomain }
            @Suppress("UNCHECKED_CAST")
            val issues = (arr[4] as List<ValidationIssue>).sortedBy { it.resolved }
            @Suppress("UNCHECKED_CAST")
            val audits = (arr[5] as List<AuditEvent>).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            @Suppress("UNCHECKED_CAST")
            val exports = (arr[6] as List<ExportRecord>).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

            val links = buildTraceabilityLinks(concepts, crfs, maps)
            StudyWorkspaceData(
                study = study,
                documents = docs,
                concepts = concepts,
                crfFields = crfs,
                sdtmMappings = maps,
                validationIssues = issues,
                auditEvents = audits,
                exports = exports,
                traceabilityLinks = links
            )
        }
    }

    private fun buildTraceabilityLinks(
        concepts: List<ExtractedConcept>,
        crfs: List<CrfField>,
        mappings: List<SdtmMapping>
    ): List<TraceabilityLink> {
        val conceptById = concepts.associateBy { it.id }
        val mappingsByCrf = mappings.groupBy { it.crfFieldId }
        val links = mutableListOf<TraceabilityLink>()

        crfs.forEach { crf ->
            val concept = crf.conceptId?.let { conceptById[it] }
            val matchingMaps = mappingsByCrf[crf.id].orEmpty()
            if (matchingMaps.isEmpty()) {
                links.add(
                    TraceabilityLink(
                        id = "crf_${crf.id}",
                        sourcePage = if (crf.sourcePage > 0) crf.sourcePage else (concept?.sourcePage ?: 0L),
                        sectionHeading = concept?.sectionHeading ?: "",
                        sourceExcerpt = crf.sourceExcerpt.ifBlank { concept?.sourceExcerpt ?: "" },
                        concept = concept,
                        crfField = crf,
                        sdtmMapping = null
                    )
                )
            } else {
                matchingMaps.forEach { map ->
                    links.add(
                        TraceabilityLink(
                            id = "map_${map.id}",
                            sourcePage = when {
                                map.sourcePage > 0 -> map.sourcePage
                                crf.sourcePage > 0 -> crf.sourcePage
                                else -> concept?.sourcePage ?: 0L
                            },
                            sectionHeading = concept?.sectionHeading ?: "",
                            sourceExcerpt = map.sourceExcerpt.ifBlank { crf.sourceExcerpt.ifBlank { concept?.sourceExcerpt ?: "" } },
                            concept = concept,
                            crfField = crf,
                            sdtmMapping = map
                        )
                    )
                }
            }
        }

        // Also include concepts with no CRF fields yet so full protocol coverage is traceable
        val linkedConceptIds = crfs.mapNotNull { it.conceptId }.toSet()
        concepts.filter { it.id !in linkedConceptIds }.forEach { concept ->
            val map = mappings.firstOrNull { it.conceptId == concept.id }
            links.add(
                TraceabilityLink(
                    id = "concept_${concept.id}",
                    sourcePage = concept.sourcePage,
                    sectionHeading = concept.sectionHeading ?: "",
                    sourceExcerpt = concept.sourceExcerpt,
                    concept = concept,
                    crfField = null,
                    sdtmMapping = map
                )
            )
        }

        return links.sortedBy { if (it.sourcePage <= 0) Long.MAX_VALUE else it.sourcePage }
    }

    fun selectStudy(studyId: String) {
        _selectedStudyId.value = studyId
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun resetProcessingState() {
        _processingState.value = ProcessingUiState.Idle
    }

    fun createStudy(
        title: String,
        protocolCode: String,
        phase: String,
        therapeuticArea: String?,
        description: String?,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.createStudy(currentUserId, title, protocolCode, phase, therapeuticArea, description)
            res.onSuccess { newId ->
                _selectedStudyId.value = newId
                _statusBanner.value = "Study $protocolCode created."
                onCreated(newId)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to create study."
            }
        }
    }

    fun updateStudy(
        studyId: String,
        title: String,
        protocolCode: String,
        phase: String,
        therapeuticArea: String?,
        description: String?,
        status: StudyStatus
    ) {
        viewModelScope.launch {
            repository.updateStudy(currentUserId, studyId, title, protocolCode, phase, therapeuticArea, description, status)
                .onSuccess { _statusBanner.value = "Study metadata updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update study." }
        }
    }

    fun deleteStudy(studyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStudyCascade(currentUserId, studyId)
                .onSuccess {
                    if (_selectedStudyId.value == studyId) _selectedStudyId.value = null
                    _statusBanner.value = "Study and all linked records deleted."
                    onDeleted()
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete study." }
        }
    }

    fun cancelUploadOrExtraction() {
        activeUploadJob?.cancel()
        activeUploadJob = null
        _processingState.value = ProcessingUiState.Failed("Processing cancelled by user.", canRetry = lastRetryParams != null)
    }

    fun uploadAndExtractProtocol(studyId: String, pdfUri: Uri, consentGranted: Boolean) {
        if (!consentGranted) {
            _statusBanner.value = "External AI processing consent is required before analyzing a protocol."
            return
        }
        activeUploadJob?.cancel()
        activeUploadJob = viewModelScope.launch {
            var docId: String? = null
            var localFilePath: String? = null
            try {
                _processingState.value = ProcessingUiState.Running("Validating PDF header & extracting pages...", 0.2f)
                val pdfResult = pdfEngine.ingestAndExtract(pdfUri).getOrElse { err ->
                    _processingState.value = ProcessingUiState.Failed(
                        err.localizedMessage ?: "Invalid PDF file.",
                        canRetry = false
                    )
                    return@launch
                }
                localFilePath = pdfResult.localFilePath
                lastRetryParams = studyId to pdfResult.localFilePath

                _processingState.value = ProcessingUiState.Running("Registering protocol metadata...", 0.35f)
                docId = repository.createDocument(
                    userId = currentUserId,
                    studyId = studyId,
                    fileName = pdfResult.fileName,
                    mimeType = pdfResult.mimeType,
                    sizeBytes = pdfResult.sizeBytes,
                    pageCount = pdfResult.pageCount.toLong(),
                    sha256Hash = pdfResult.sha256Hash,
                    consentGranted = true,
                    localCachePath = pdfResult.localFilePath
                ).getOrThrow()

                executeAiPipeline(
                    studyId = studyId,
                    documentId = docId,
                    fileName = pdfResult.fileName,
                    pages = pdfResult.pages,
                    sparsePages = pdfResult.sparseTextPages,
                    localPath = pdfResult.localFilePath
                )
            } catch (e: CancellationException) {
                if (docId != null) {
                    withContext(NonCancellable) {
                        repository.updateDocumentStatus(
                            currentUserId, studyId, docId, DocumentStatus.FAILED,
                            errorMessage = "Cancelled by user."
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Protocol upload/extraction failed", e)
                if (docId != null) {
                    repository.updateDocumentStatus(
                        currentUserId, studyId, docId, DocumentStatus.FAILED,
                        errorMessage = e.localizedMessage ?: "Processing failed."
                    )
                }
                _processingState.value = ProcessingUiState.Failed(
                    message = e.localizedMessage ?: "AI extraction failed. Check connectivity and retry.",
                    canRetry = localFilePath != null
                )
            }
        }
    }

    fun retryLocalDocumentExtraction(studyId: String, document: ProtocolDocument) {
        val localPath = document.localCachePath
        if (localPath.isNullOrBlank() || !File(localPath).exists()) {
            _processingState.value = ProcessingUiState.Failed(
                "Original PDF cache is unavailable on this device. Please select the PDF again.",
                canRetry = false
            )
            return
        }
        activeUploadJob?.cancel()
        activeUploadJob = viewModelScope.launch {
            try {
                _processingState.value = ProcessingUiState.Running("Re-reading cached protocol pages...", 0.25f)
                val (pageCount, pages, sparse) = pdfEngine.extractPagesFromLocalFile(localPath).getOrThrow()
                repository.updateDocumentStatus(currentUserId, studyId, document.id, DocumentStatus.ANALYZING, pageCount.toLong())
                executeAiPipeline(studyId, document.id, document.fileName, pages, sparse, localPath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Retry extraction failed", e)
                repository.updateDocumentStatus(
                    currentUserId, studyId, document.id, DocumentStatus.FAILED,
                    errorMessage = e.localizedMessage ?: "Retry failed."
                )
                _processingState.value = ProcessingUiState.Failed(
                    e.localizedMessage ?: "Retry failed.",
                    canRetry = true
                )
            }
        }
    }

    private suspend fun executeAiPipeline(
        studyId: String,
        documentId: String,
        fileName: String,
        pages: List<com.example.domain.ExtractedPdfPage>,
        sparsePages: List<Int>,
        localPath: String
    ) {
        if (!isOnline.value) {
            repository.updateDocumentStatus(
                currentUserId, studyId, documentId, DocumentStatus.FAILED,
                errorMessage = "Internet connection required for Gemini AI extraction."
            )
            _processingState.value = ProcessingUiState.Failed(
                "Offline: Internet connection is required to run AI protocol extraction. Your PDF is saved locally for retry.",
                canRetry = true
            )
            return
        }

        repository.updateDocumentStatus(currentUserId, studyId, documentId, DocumentStatus.EXTRACTING)
        val ocrBitmaps = mutableMapOf<Int, android.graphics.Bitmap>()
        if (sparsePages.isNotEmpty()) {
            _processingState.value = ProcessingUiState.Running("Preparing OCR fallback for scanned pages...", 0.48f)
            for (pageNum in sparsePages.take(4)) {
                pdfEngine.renderPageBitmap(localPath, pageNum, targetWidthPx = 1024)?.let {
                    ocrBitmaps[pageNum] = it
                }
            }
        }

        repository.updateDocumentStatus(currentUserId, studyId, documentId, DocumentStatus.ANALYZING)
        _processingState.value = ProcessingUiState.Running("Extracting evidence-linked study design with Gemini...", 0.68f)
        val aiBundle = extractor.extractStudyDesign(pages, ocrBitmaps) { msg ->
            _processingState.value = ProcessingUiState.Running(msg, 0.78f)
        }

        _processingState.value = ProcessingUiState.Running("Saving verified concepts & running deterministic validation...", 0.90f)
        repository.saveExtractionBundle(
            userId = currentUserId,
            studyId = studyId,
            documentId = documentId,
            documentFileName = fileName,
            concepts = aiBundle.concepts,
            crfDrafts = aiBundle.crfDrafts,
            mappingDrafts = aiBundle.mappingDrafts
        ).getOrThrow()

        repository.updateDocumentStatus(currentUserId, studyId, documentId, DocumentStatus.COMPLETED)

        // Run deterministic validator on freshly stored data
        val issues = DeterministicValidator.validateStudy(
            concepts = aiBundle.concepts,
            crfFields = aiBundle.crfDrafts.map { it.second },
            mappings = aiBundle.mappingDrafts.map { it.third }
        )
        repository.replaceValidationIssues(currentUserId, studyId, issues)

        _processingState.value = ProcessingUiState.Completed(
            "Extracted ${aiBundle.concepts.size} protocol concepts, ${aiBundle.crfDrafts.size} CRF fields, and ${aiBundle.mappingDrafts.size} candidate SDTM mappings."
        )
    }

    fun deleteDocument(studyId: String, doc: ProtocolDocument) {
        viewModelScope.launch {
            doc.localCachePath?.let { runCatching { File(it).delete() } }
            repository.deleteDocument(currentUserId, studyId, doc.id)
                .onSuccess { _statusBanner.value = "Document ${doc.fileName} removed." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to remove document." }
        }
    }

    fun reviewConcept(
        studyId: String,
        concept: ExtractedConcept,
        newTitle: String,
        newValue: String,
        status: ReviewStatus,
        comment: String?
    ) {
        viewModelScope.launch {
            repository.updateConceptReview(currentUserId, studyId, concept.id, newTitle, newValue, status, comment)
                .onSuccess {
                    _statusBanner.value = "Concept marked ${status.label}."
                    refreshValidationForActiveStudy(studyId)
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun addCrfField(
        studyId: String,
        conceptId: String?,
        fieldName: String,
        fieldLabel: String,
        dataType: CrfDataType,
        unit: String?,
        codelist: String?,
        visitTimepoint: String,
        requiredField: Boolean,
        sourcePage: Long,
        sourceExcerpt: String
    ) {
        viewModelScope.launch {
            val field = CrfField(
                userId = currentUserId,
                studyId = studyId,
                conceptId = conceptId,
                fieldName = fieldName,
                fieldLabel = fieldLabel,
                dataType = dataType.name,
                unit = unit,
                codelist = codelist,
                visitTimepoint = visitTimepoint,
                requiredField = requiredField,
                sourcePage = sourcePage,
                sourceExcerpt = sourceExcerpt,
                reviewStatus = ReviewStatus.PENDING.name
            )
            repository.createCrfField(currentUserId, studyId, field)
                .onSuccess {
                    _statusBanner.value = "CRF field $fieldName added."
                    refreshValidationForActiveStudy(studyId)
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add CRF field." }
        }
    }

    fun updateCrfField(
        studyId: String,
        fieldId: String,
        fieldName: String,
        fieldLabel: String,
        dataType: CrfDataType,
        unit: String?,
        codelist: String?,
        visitTimepoint: String,
        requiredField: Boolean,
        sourcePage: Long,
        sourceExcerpt: String,
        reviewStatus: ReviewStatus,
        comment: String?
    ) {
        viewModelScope.launch {
            repository.updateCrfField(
                userId = currentUserId,
                studyId = studyId,
                fieldId = fieldId,
                fieldName = fieldName,
                fieldLabel = fieldLabel,
                dataType = dataType,
                unit = unit,
                codelist = codelist,
                visitTimepoint = visitTimepoint,
                requiredField = requiredField,
                sourcePage = sourcePage,
                sourceExcerpt = sourceExcerpt,
                reviewStatus = reviewStatus,
                reviewerComment = comment
            ).onSuccess {
                _statusBanner.value = "CRF field $fieldName updated (${reviewStatus.label})."
                refreshValidationForActiveStudy(studyId)
            }.onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update CRF field." }
        }
    }

    fun deleteCrfField(studyId: String, field: CrfField) {
        viewModelScope.launch {
            repository.deleteCrfField(currentUserId, studyId, field.id, field.fieldName)
                .onSuccess {
                    _statusBanner.value = "CRF field ${field.fieldName} deleted."
                    refreshValidationForActiveStudy(studyId)
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to delete CRF field." }
        }
    }

    fun updateSdtmMapping(
        studyId: String,
        mapping: SdtmMapping,
        domain: String,
        variable: String,
        rationale: String,
        status: MappingStatus,
        comment: String?
    ) {
        viewModelScope.launch {
            repository.updateSdtmMapping(
                userId = currentUserId,
                studyId = studyId,
                mappingId = mapping.id,
                sdtmDomain = domain,
                sdtmVariable = variable,
                rationale = rationale,
                mappingStatus = status,
                reviewerComment = comment
            ).onSuccess {
                _statusBanner.value = "Mapping $domain.$variable marked ${status.label}."
                refreshValidationForActiveStudy(studyId)
            }.onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update SDTM mapping." }
        }
    }

    fun runDeterministicValidationNow() {
        val bundle = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val issues = DeterministicValidator.validateStudy(
                concepts = bundle.concepts,
                crfFields = bundle.crfFields,
                mappings = bundle.sdtmMappings
            )
            repository.replaceValidationIssues(currentUserId, bundle.study.id, issues)
                .onSuccess { _statusBanner.value = "Deterministic validation complete (${issues.size} checks evaluated)." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Validation run failed." }
        }
    }

    private fun refreshValidationForActiveStudy(studyId: String) {
        val bundle = (workspaceState.value as? UiState.Success)?.data ?: return
        if (bundle.study.id != studyId) return
        viewModelScope.launch {
            val issues = DeterministicValidator.validateStudy(
                concepts = bundle.concepts,
                crfFields = bundle.crfFields,
                mappings = bundle.sdtmMappings
            )
            repository.replaceValidationIssues(currentUserId, studyId, issues)
        }
    }

    fun resolveValidationIssue(studyId: String, issueId: String, resolved: Boolean) {
        viewModelScope.launch {
            repository.resolveValidationIssue(currentUserId, studyId, issueId, resolved)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update issue." }
        }
    }

    fun generateExport(format: ExportFormat, onGenerated: (ExportRecordPreview) -> Unit = {}) {
        val bundle = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            exportEngine.generateExport(
                format = format,
                study = bundle.study,
                concepts = bundle.concepts,
                crfFields = bundle.crfFields,
                mappings = bundle.sdtmMappings,
                validationIssues = bundle.validationIssues,
                auditEvents = bundle.auditEvents,
                traceabilityLinks = bundle.traceabilityLinks
            ).onSuccess { generated ->
                repository.recordExport(
                    userId = currentUserId,
                    studyId = bundle.study.id,
                    format = generated.format,
                    fileName = generated.fileName,
                    localFilePath = generated.filePath,
                    itemCount = generated.itemCount
                )
                _statusBanner.value = "Generated ${generated.fileName}"
                onGenerated(
                    ExportRecordPreview(
                        fileName = generated.fileName,
                        filePath = generated.filePath,
                        mimeType = generated.format.mimeType
                    )
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to generate export."
            }
        }
    }

    fun updateProfile(displayName: String, organization: String?, role: String) {
        viewModelScope.launch {
            repository.updateUserProfile(currentUserId, displayName, organization, role)
                .onSuccess { _statusBanner.value = "Researcher profile updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Profile update failed." }
        }
    }

    fun deleteAccountAndAllData(
        context: Context,
        credentialManager: CredentialManager,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    repository.deleteAllUserData(currentUserId).getOrThrow()
                    runCatching { File(context.filesDir, "protocols").deleteRecursively() }
                    runCatching { File(context.filesDir, "exports").deleteRecursively() }
                    val user = Firebase.auth.currentUser
                    if (user != null) {
                        runCatching { user.delete().await() }
                    }
                    runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                    Firebase.auth.signOut()
                    onResult(Result.success(Unit))
                } catch (e: Exception) {
                    Log.e(TAG, "Account deletion failed", e)
                    onResult(Result.failure(e))
                }
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun isPureCancellation(error: Throwable): Boolean =
        unwrapFirestoreError(error) == null && error is CancellationException

    private data class StudySummaryCounts(
        val docsCount: Int,
        val pendingDocs: Int,
        val pendingCrfs: Int,
        val pendingMappings: Int,
        val audits: List<AuditEvent>
    )
}

data class ExportRecordPreview(
    val fileName: String,
    val filePath: String,
    val mimeType: String
)
