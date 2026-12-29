package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AuditEvent
import com.example.data.model.ConceptCategory
import com.example.data.model.ConfidenceLevel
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
import com.example.data.model.UserProfile
import com.example.data.model.ValidationIssue
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing study records.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in session changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun userDoc(userId: String) = db.collection("users").document(userId)
    private fun studiesCol(userId: String) = userDoc(userId).collection("studies")
    private fun studyDoc(userId: String, studyId: String) = studiesCol(userId).document(studyId)

    private fun <T> safeCollectionFlow(
        path: String,
        uid: String,
        query: Query,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = flow {
        requireUserId(uid)
        emitAll(
            query.snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull(mapper) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        requireUserId(userId)
        val docRef = userDoc(userId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeStudies(userId: String): Flow<List<Study>> =
        safeCollectionFlow(
            path = "users/$userId/studies",
            uid = userId,
            query = studiesCol(userId)
        ) { doc ->
            doc.toObject(Study::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeStudy(userId: String, studyId: String): Flow<Study?> = flow {
        requireUserId(userId)
        val docRef = studyDoc(userId, studyId)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(Study::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeDocuments(userId: String, studyId: String): Flow<List<ProtocolDocument>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/documents",
            uid = userId,
            query = studyDoc(userId, studyId).collection("documents")
        ) { doc ->
            doc.toObject(ProtocolDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeConcepts(userId: String, studyId: String): Flow<List<ExtractedConcept>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/concepts",
            uid = userId,
            query = studyDoc(userId, studyId).collection("concepts")
        ) { doc ->
            doc.toObject(ExtractedConcept::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeCrfFields(userId: String, studyId: String): Flow<List<CrfField>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/crfFields",
            uid = userId,
            query = studyDoc(userId, studyId).collection("crfFields")
        ) { doc ->
            doc.toObject(CrfField::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeSdtmMappings(userId: String, studyId: String): Flow<List<SdtmMapping>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/sdtmMappings",
            uid = userId,
            query = studyDoc(userId, studyId).collection("sdtmMappings")
        ) { doc ->
            doc.toObject(SdtmMapping::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeValidationIssues(userId: String, studyId: String): Flow<List<ValidationIssue>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/validationIssues",
            uid = userId,
            query = studyDoc(userId, studyId).collection("validationIssues")
        ) { doc ->
            doc.toObject(ValidationIssue::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeAuditEvents(userId: String, studyId: String): Flow<List<AuditEvent>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/auditEvents",
            uid = userId,
            query = studyDoc(userId, studyId).collection("auditEvents")
        ) { doc ->
            doc.toObject(AuditEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeExports(userId: String, studyId: String): Flow<List<ExportRecord>> =
        safeCollectionFlow(
            path = "users/$userId/studies/$studyId/exports",
            uid = userId,
            query = studyDoc(userId, studyId).collection("exports")
        ) { doc ->
            doc.toObject(ExportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Clinical Researcher" },
                    email = email,
                    organization = "SyntaxTerrors Research",
                    role = "Clinical Data Manager"
                )
                userDoc(uid).set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        organization: String?,
        role: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            require(displayName.trim().length in 1..120) { "Display name must be 1–120 characters." }
            val allowedRole = if (role in listOf(
                    "Clinical Data Manager",
                    "Study Designer",
                    "Principal Investigator",
                    "Researcher"
                )
            ) role else "Clinical Data Manager"
            val updates = buildMap<String, Any> {
                put("displayName", displayName.trim().take(120))
                organization?.trim()?.takeIf { it.isNotEmpty() }?.let { put("organization", it.take(150)) }
                put("role", allowedRole)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStudy(
        userId: String,
        title: String,
        protocolCode: String,
        phase: String,
        therapeuticArea: String?,
        description: String?
    ): Result<String> {
        val colPath = "users/$userId/studies"
        return try {
            val uid = requireUserId(userId)
            require(title.trim().length in 2..200) { "Study title must be 2–200 characters." }
            require(protocolCode.trim().length in 1..64) { "Protocol code is required (max 64 chars)." }
            val docRef = studiesCol(uid).document()
            val study = Study(
                userId = uid,
                title = title.trim(),
                protocolCode = protocolCode.trim(),
                phase = phase.trim().ifBlank { "Phase II" },
                therapeuticArea = therapeuticArea?.trim(),
                description = description?.trim(),
                status = StudyStatus.DRAFT.name
            )
            docRef.set(study.toCreateMap()).await()
            logAuditEventInternal(
                uid = uid,
                studyId = docRef.id,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "STUDY_CREATED",
                targetType = "STUDY",
                targetId = docRef.id,
                summary = "Created study ${study.protocolCode}: ${study.title}"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudy(
        userId: String,
        studyId: String,
        title: String,
        protocolCode: String,
        phase: String,
        therapeuticArea: String?,
        description: String?,
        status: StudyStatus
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId"
        return try {
            val uid = requireUserId(userId)
            require(studyId.isNotBlank()) { "Study ID required" }
            require(title.trim().length in 2..200) { "Study title must be 2–200 characters." }
            require(protocolCode.trim().length in 1..64) { "Protocol code is required." }
            val updates = buildMap<String, Any> {
                put("title", title.trim().take(200))
                put("protocolCode", protocolCode.trim().take(64))
                put("phase", phase.trim().ifBlank { "Phase II" }.take(40))
                therapeuticArea?.trim()?.takeIf { it.isNotEmpty() }?.let { put("therapeuticArea", it.take(120)) }
                description?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it.take(2000)) }
                put("status", status.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            studyDoc(uid, studyId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudyStatus(userId: String, studyId: String, status: StudyStatus): Result<Unit> {
        val path = "users/$userId/studies/$studyId"
        return try {
            val uid = requireUserId(userId)
            studyDoc(uid, studyId).update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyCascade(userId: String, studyId: String): Result<Unit> {
        val path = "users/$userId/studies/$studyId"
        return try {
            val uid = requireUserId(userId)
            val studyRef = studyDoc(uid, studyId)
            val subcollections = listOf(
                "documents",
                "concepts",
                "crfFields",
                "sdtmMappings",
                "validationIssues",
                "auditEvents",
                "exports"
            )
            for (sub in subcollections) {
                val snap = studyRef.collection(sub).get().await()
                if (!snap.isEmpty) {
                    val chunks = snap.documents.chunked(400)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
            }
            studyRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val studiesSnap = studiesCol(uid).get().await()
            for (doc in studiesSnap.documents) {
                val res = deleteStudyCascade(uid, doc.id)
                if (res.isFailure) return res
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createDocument(
        userId: String,
        studyId: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        pageCount: Long,
        sha256Hash: String?,
        consentGranted: Boolean,
        localCachePath: String?
    ): Result<String> {
        val colPath = "users/$userId/studies/$studyId/documents"
        return try {
            val uid = requireUserId(userId)
            val docRef = studyDoc(uid, studyId).collection("documents").document()
            val document = ProtocolDocument(
                userId = uid,
                studyId = studyId,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                pageCount = pageCount,
                sha256Hash = sha256Hash,
                status = DocumentStatus.QUEUED.name,
                consentGranted = consentGranted,
                localCachePath = localCachePath
            )
            docRef.set(document.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentStatus(
        userId: String,
        studyId: String,
        documentId: String,
        status: DocumentStatus,
        pageCount: Long? = null,
        errorMessage: String? = null
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId/documents/$documentId"
        return try {
            val uid = requireUserId(userId)
            val updates = buildMap<String, Any> {
                put("status", status.name)
                pageCount?.let { put("pageCount", it.coerceIn(0L, 2000L)) }
                errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(1000)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            studyDoc(uid, studyId).collection("documents").document(documentId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(userId: String, studyId: String, documentId: String): Result<Unit> {
        val path = "users/$userId/studies/$studyId/documents/$documentId"
        return try {
            val uid = requireUserId(userId)
            studyDoc(uid, studyId).collection("documents").document(documentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExtractionBundle(
        userId: String,
        studyId: String,
        documentId: String,
        documentFileName: String,
        concepts: List<ExtractedConcept>,
        crfDrafts: List<Pair<Int, CrfField>>,
        mappingDrafts: List<Triple<Int?, Int?, SdtmMapping>>
    ): Result<Unit> {
        val basePath = "users/$userId/studies/$studyId"
        return try {
            val uid = requireUserId(userId)
            val studyRef = studyDoc(uid, studyId)
            val batch = db.batch()

            val conceptRefs = concepts.map { concept ->
                val ref = studyRef.collection("concepts").document()
                batch.set(ref, concept.copy(userId = uid, studyId = studyId, documentId = documentId).toCreateMap())
                ref.id
            }

            val crfRefs = crfDrafts.map { (conceptIdx, crf) ->
                val ref = studyRef.collection("crfFields").document()
                val linkedConceptId = conceptRefs.getOrNull(conceptIdx)
                batch.set(
                    ref,
                    crf.copy(userId = uid, studyId = studyId, conceptId = linkedConceptId).toCreateMap()
                )
                ref.id
            }

            mappingDrafts.forEach { (crfIdx, conceptIdx, mapping) ->
                val ref = studyRef.collection("sdtmMappings").document()
                val linkedCrfId = crfIdx?.let { crfRefs.getOrNull(it) }
                val linkedConceptId = conceptIdx?.let { conceptRefs.getOrNull(it) }
                batch.set(
                    ref,
                    mapping.copy(
                        userId = uid,
                        studyId = studyId,
                        crfFieldId = linkedCrfId,
                        conceptId = linkedConceptId
                    ).toCreateMap()
                )
            }

            val auditRef = studyRef.collection("auditEvents").document()
            batch.set(
                auditRef,
                AuditEvent(
                    userId = uid,
                    studyId = studyId,
                    actorName = auth.currentUser?.displayName ?: "Researcher",
                    actionType = "AI_EXTRACTION_COMPLETED",
                    targetType = "DOCUMENT",
                    targetId = documentId,
                    summary = "Extracted ${concepts.size} concepts, ${crfDrafts.size} CRF fields, ${mappingDrafts.size} SDTM candidates from $documentFileName"
                ).toCreateMap()
            )

            batch.update(
                studyRef,
                mapOf("status" to StudyStatus.IN_REVIEW.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun updateConceptReview(
        userId: String,
        studyId: String,
        conceptId: String,
        title: String,
        valueText: String,
        reviewStatus: ReviewStatus,
        reviewerComment: String?
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId/concepts/$conceptId"
        return try {
            val uid = requireUserId(userId)
            val updates = buildMap<String, Any> {
                put("title", title.trim().ifBlank { "Concept" }.take(200))
                put("valueText", valueText.trim().ifBlank { "UNKNOWN" }.take(4000))
                put("reviewStatus", reviewStatus.name)
                reviewerComment?.trim()?.takeIf { it.isNotEmpty() }?.let { put("reviewerComment", it.take(2000)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            studyDoc(uid, studyId).collection("concepts").document(conceptId).update(updates).await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "CONCEPT_${reviewStatus.name}",
                targetType = "CONCEPT",
                targetId = conceptId,
                summary = "${reviewStatus.label}: ${title.take(100)}",
                comment = reviewerComment
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createCrfField(userId: String, studyId: String, field: CrfField): Result<String> {
        val colPath = "users/$userId/studies/$studyId/crfFields"
        return try {
            val uid = requireUserId(userId)
            require(field.fieldName.trim().isNotEmpty()) { "Field name is required." }
            require(field.fieldLabel.trim().isNotEmpty()) { "Field label is required." }
            val docRef = studyDoc(uid, studyId).collection("crfFields").document()
            docRef.set(field.copy(userId = uid, studyId = studyId).toCreateMap()).await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "CRF_FIELD_ADDED",
                targetType = "CRF_FIELD",
                targetId = docRef.id,
                summary = "Added CRF field ${field.fieldName} (${field.dataTypeEnum.label})"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun updateCrfField(
        userId: String,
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
        reviewerComment: String?
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId/crfFields/$fieldId"
        return try {
            val uid = requireUserId(userId)
            require(fieldName.trim().isNotEmpty()) { "Field name is required." }
            val updates = buildMap<String, Any> {
                put("fieldName", fieldName.trim().take(80))
                put("fieldLabel", fieldLabel.trim().ifBlank { fieldName }.take(200))
                put("dataType", dataType.name)
                unit?.trim()?.takeIf { it.isNotEmpty() }?.let { put("unit", it.take(60)) }
                codelist?.trim()?.takeIf { it.isNotEmpty() }?.let { put("codelist", it.take(1000)) }
                put("visitTimepoint", visitTimepoint.trim().take(200))
                put("requiredField", requiredField)
                put("sourcePage", sourcePage.coerceIn(0L, 2000L))
                put("sourceExcerpt", sourceExcerpt.take(4000))
                put("reviewStatus", reviewStatus.name)
                reviewerComment?.trim()?.takeIf { it.isNotEmpty() }?.let { put("reviewerComment", it.take(2000)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            studyDoc(uid, studyId).collection("crfFields").document(fieldId).update(updates).await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "CRF_${reviewStatus.name}",
                targetType = "CRF_FIELD",
                targetId = fieldId,
                summary = "${reviewStatus.label} CRF field ${fieldName.take(80)}",
                comment = reviewerComment
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCrfField(userId: String, studyId: String, fieldId: String, fieldName: String): Result<Unit> {
        val path = "users/$userId/studies/$studyId/crfFields/$fieldId"
        return try {
            val uid = requireUserId(userId)
            studyDoc(uid, studyId).collection("crfFields").document(fieldId).delete().await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "CRF_FIELD_DELETED",
                targetType = "CRF_FIELD",
                targetId = fieldId,
                summary = "Deleted CRF field $fieldName"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSdtmMapping(
        userId: String,
        studyId: String,
        mappingId: String,
        sdtmDomain: String,
        sdtmVariable: String,
        rationale: String,
        mappingStatus: MappingStatus,
        reviewerComment: String?
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId/sdtmMappings/$mappingId"
        return try {
            val uid = requireUserId(userId)
            require(sdtmDomain.trim().isNotEmpty()) { "SDTM domain required." }
            require(sdtmVariable.trim().isNotEmpty()) { "SDTM variable required." }
            val updates = buildMap<String, Any> {
                put("sdtmDomain", sdtmDomain.trim().uppercase().take(24))
                put("sdtmVariable", sdtmVariable.trim().uppercase().take(40))
                put("rationale", rationale.trim().take(2000))
                put("mappingStatus", mappingStatus.name)
                reviewerComment?.trim()?.takeIf { it.isNotEmpty() }?.let { put("reviewerComment", it.take(2000)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            studyDoc(uid, studyId).collection("sdtmMappings").document(mappingId).update(updates).await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "SDTM_${mappingStatus.name}",
                targetType = "SDTM_MAPPING",
                targetId = mappingId,
                summary = "${mappingStatus.label}: ${sdtmDomain.uppercase()}.${sdtmVariable.uppercase()}",
                comment = reviewerComment
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createSdtmMapping(userId: String, studyId: String, mapping: SdtmMapping): Result<String> {
        val colPath = "users/$userId/studies/$studyId/sdtmMappings"
        return try {
            val uid = requireUserId(userId)
            val docRef = studyDoc(uid, studyId).collection("sdtmMappings").document()
            docRef.set(mapping.copy(userId = uid, studyId = studyId).toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun replaceValidationIssues(
        userId: String,
        studyId: String,
        issues: List<ValidationIssue>
    ): Result<Unit> {
        val colPath = "users/$userId/studies/$studyId/validationIssues"
        return try {
            val uid = requireUserId(userId)
            val colRef = studyDoc(uid, studyId).collection("validationIssues")
            val existingSnap = colRef.get().await()
            val batch = db.batch()
            existingSnap.documents.forEach { batch.delete(it.reference) }
            issues.forEach { issue ->
                val ref = colRef.document()
                batch.set(ref, issue.copy(userId = uid, studyId = studyId).toCreateMap())
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun resolveValidationIssue(
        userId: String,
        studyId: String,
        issueId: String,
        resolved: Boolean
    ): Result<Unit> {
        val path = "users/$userId/studies/$studyId/validationIssues/$issueId"
        return try {
            val uid = requireUserId(userId)
            studyDoc(uid, studyId).collection("validationIssues").document(issueId).update(
                mapOf("resolved" to resolved, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordExport(
        userId: String,
        studyId: String,
        format: ExportFormat,
        fileName: String,
        localFilePath: String,
        itemCount: Long
    ): Result<String> {
        val colPath = "users/$userId/studies/$studyId/exports"
        return try {
            val uid = requireUserId(userId)
            val docRef = studyDoc(uid, studyId).collection("exports").document()
            val record = ExportRecord(
                userId = uid,
                studyId = studyId,
                format = format.name,
                fileName = fileName,
                localFilePath = localFilePath,
                itemCount = itemCount
            )
            docRef.set(record.toCreateMap()).await()
            logAuditEventInternal(
                uid = uid,
                studyId = studyId,
                actorName = auth.currentUser?.displayName ?: "Researcher",
                actionType = "EXPORT_GENERATED",
                targetType = "EXPORT",
                targetId = docRef.id,
                summary = "Generated ${format.label}: $fileName"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    private suspend fun logAuditEventInternal(
        uid: String,
        studyId: String,
        actorName: String,
        actionType: String,
        targetType: String,
        targetId: String,
        summary: String,
        comment: String? = null
    ) {
        val ref = studyDoc(uid, studyId).collection("auditEvents").document()
        val event = AuditEvent(
            userId = uid,
            studyId = studyId,
            actorName = actorName,
            actionType = actionType,
            targetType = targetType,
            targetId = targetId,
            summary = summary,
            comment = comment
        )
        ref.set(event.toCreateMap()).await()
    }

    companion object {
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val databaseId = context.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            }
            return instance
        }
    }
}
