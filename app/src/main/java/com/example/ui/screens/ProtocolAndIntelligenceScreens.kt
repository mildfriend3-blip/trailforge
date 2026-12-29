package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ConceptCategory
import com.example.data.model.ConfidenceLevel
import com.example.data.model.DocumentStatus
import com.example.data.model.ExtractedConcept
import com.example.data.model.ProtocolDocument
import com.example.data.model.ReviewStatus
import com.example.domain.PdfEngine
import com.example.ui.components.ClinicalCard
import com.example.ui.components.ClinicalIllustration
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.EvidenceBox
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PdfPagePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalClinicalColors
import com.example.ui.viewmodel.ProcessingUiState
import com.example.ui.viewmodel.StudyWorkspaceData

/**
 * 06. PROTOCOL UPLOAD SCREEN
 */
@Composable
fun ProtocolUploadScreen(
    workspaceData: StudyWorkspaceData?,
    processingState: ProcessingUiState,
    isOnline: Boolean,
    pdfEngine: PdfEngine,
    onUploadWithConsent: (String, Uri) -> Unit,
    onCancelProcessing: () -> Unit,
    onRetryDocument: (String, ProtocolDocument) -> Unit,
    onDeleteDocument: (String, ProtocolDocument) -> Unit,
    onDismissProcessingResult: () -> Unit,
    onGoToStudyWorkspace: () -> Unit,
    onGoToIntelligence: () -> Unit
) {
    var pendingPdfUri by remember { mutableStateOf<Uri?>(null) }
    var previewRequest by remember { mutableStateOf<Pair<ProtocolDocument, Int>?>(null) }
    val clinical = LocalClinicalColors.current

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingPdfUri = uri
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineBanner(isOnline = isOnline)

        if (workspaceData == null) {
            Column(modifier = Modifier.padding(16.dp)) {
                EmptyStateIllustratedCard(
                    drawableRes = R.drawable.img_onboard_protocol,
                    title = "Select or Create a Study First",
                    message = "Protocol PDFs are linked to a clinical study workspace so extracted concepts, CRFs, and SDTM candidates stay organized.",
                    actionLabel = "Open Study Workspace",
                    onAction = onGoToStudyWorkspace
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "${workspaceData.study.protocolCode} • Protocol Upload",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Protocol PDF Ingestion", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Select a clinical protocol PDF (max 25 MB). Pages are extracted locally before Gemini structures study concepts with page references.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (processingState is ProcessingUiState.Running) {
                item {
                    ClinicalCard(borderColor = MaterialTheme.colorScheme.primary) {
                        ClinicalIllustration(
                            drawableRes = R.drawable.img_ai_processing,
                            contentDescription = "AI analyzing protocol PDF",
                            aspectRatio = 16f / 9f
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Analyzing Clinical Protocol...",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(processingState.stepLabel, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { processingState.progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onCancelProcessing,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Cancel Processing")
                        }
                    }
                }
            } else {
                item {
                    ClinicalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Upload Clinical Protocol PDF", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Validates PDF MIME type, %PDF- header, and 25 MB limit.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            enabled = isOnline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("select_protocol_pdf_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isOnline) "Select Protocol PDF" else "Internet Required for AI Extraction")
                        }
                    }
                }
            }

            if (processingState is ProcessingUiState.Completed) {
                item {
                    ClinicalCard(borderColor = clinical.approved) {
                        Text("Extraction Complete", style = MaterialTheme.typography.titleMedium, color = clinical.approved)
                        Spacer(Modifier.height(6.dp))
                        Text(processingState.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onDismissProcessingResult()
                                onGoToIntelligence()
                            }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Inspect Intelligence")
                            }
                            TextButton(onClick = onDismissProcessingResult, modifier = Modifier.height(48.dp)) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            if (processingState is ProcessingUiState.Failed) {
                item {
                    ClinicalCard(borderColor = clinical.critical) {
                        Text("Processing Failed", style = MaterialTheme.typography.titleMedium, color = clinical.critical)
                        Spacer(Modifier.height(4.dp))
                        Text(processingState.message, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val latestDoc = workspaceData.documents.firstOrNull()
                            if (processingState.canRetry && latestDoc != null) {
                                Button(
                                    onClick = { onRetryDocument(workspaceData.study.id, latestDoc) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry Extraction")
                                }
                            }
                            TextButton(onClick = onDismissProcessingResult, modifier = Modifier.height(48.dp)) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Study Documents (${workspaceData.documents.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (workspaceData.documents.isEmpty()) {
                item {
                    EmptyStateIllustratedCard(
                        drawableRes = R.drawable.img_ai_processing,
                        title = "No Protocol Uploaded Yet",
                        message = "Choose a synthetic or non-PHI clinical trial protocol PDF to extract structured concepts, CRF variables, and candidate SDTM mappings."
                    )
                }
            } else {
                items(workspaceData.documents, key = { it.id }) { doc ->
                    val statusColor = when (doc.statusEnum) {
                        DocumentStatus.COMPLETED -> clinical.approved
                        DocumentStatus.FAILED -> clinical.critical
                        DocumentStatus.ANALYZING, DocumentStatus.EXTRACTING -> clinical.info
                        DocumentStatus.QUEUED -> clinical.warning
                    }
                    ClinicalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(doc.fileName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${doc.pageCount} pages • ${doc.sizeBytes / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(label = doc.statusEnum.label, color = statusColor)
                        }
                        if (!doc.sha256Hash.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "SHA-256: ${doc.sha256Hash.take(16)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!doc.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = doc.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = clinical.critical
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!doc.localCachePath.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { previewRequest = doc to 1 },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Preview")
                                }
                            }
                            if (doc.statusEnum == DocumentStatus.FAILED || doc.statusEnum == DocumentStatus.QUEUED) {
                                Button(
                                    onClick = { onRetryDocument(workspaceData.study.id, doc) },
                                    enabled = isOnline,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                            IconButton(
                                onClick = { onDeleteDocument(workspaceData.study.id, doc) }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = clinical.critical)
                            }
                        }
                    }
                }
            }
        }
    }

    // Explicit Consent & Non-PHI Confirmation Dialog before sending to Gemini
    pendingPdfUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingPdfUri = null },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("External AI Processing & Privacy Consent") },
            text = {
                Text(
                    "TrialForge AI will extract text pages on your device and send protocol text (or scanned page images) to Google Gemini via Firebase AI Logic to generate structured study design concepts.\n\n" +
                        "Please confirm:\n" +
                        "1. This document is a clinical study protocol and contains NO patient-level identifiable health information (PHI).\n" +
                        "2. You consent to external Gemini processing for study-design assistance."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPdfUri = null
                        workspaceData?.study?.id?.let { sid ->
                            onUploadWithConsent(sid, uri)
                        }
                    },
                    modifier = Modifier.testTag("confirm_ai_consent_button")
                ) {
                    Text("I Consent & Process")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPdfUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    previewRequest?.let { (doc, initialPage) ->
        doc.localCachePath?.let { path ->
            PdfPagePreviewDialog(
                filePath = path,
                fileName = doc.fileName,
                totalPages = doc.pageCount.toInt(),
                initialPage = initialPage,
                pdfEngine = pdfEngine,
                onDismiss = { previewRequest = null }
            )
        }
    }
}

/**
 * 07. PROTOCOL INTELLIGENCE SCREEN
 */
@Composable
fun ProtocolIntelligenceScreen(
    workspaceData: StudyWorkspaceData?,
    pdfEngine: PdfEngine,
    onReviewConcept: (String, ExtractedConcept, String, String, ReviewStatus, String?) -> Unit,
    onGoToUpload: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<ConceptCategory?>(null) }
    var editingConcept by remember { mutableStateOf<ExtractedConcept?>(null) }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null || workspaceData.concepts.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_ai_processing,
                title = "No Extracted Protocol Intelligence Yet",
                message = "Upload and process a clinical trial protocol PDF to inspect structured study title, phase, arms, criteria, endpoints, visit schedules, and safety sections.",
                actionLabel = "Go to Protocol Upload",
                onAction = onGoToUpload
            )
        }
        return
    }

    val filtered = remember(workspaceData.concepts, selectedCategory) {
        if (selectedCategory == null) workspaceData.concepts
        else workspaceData.concepts.filter { it.categoryEnum == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "${workspaceData.study.protocolCode} • Protocol Intelligence",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Evidence-Linked Concepts (${workspaceData.concepts.size})", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Every extracted section cites its actual source page and verbatim passage. Items marked UNKNOWN or Needs Review require human confirmation.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${workspaceData.concepts.size})") }
                )
                ConceptCategory.entries.forEach { cat ->
                    val count = workspaceData.concepts.count { it.categoryEnum == cat }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { concept ->
            val confColor = when (concept.confidenceEnum) {
                ConfidenceLevel.HIGH -> clinical.approved
                ConfidenceLevel.MEDIUM -> clinical.info
                ConfidenceLevel.NEEDS_REVIEW -> clinical.warning
                ConfidenceLevel.UNKNOWN -> clinical.critical
            }
            val revColor = when (concept.reviewStatusEnum) {
                ReviewStatus.APPROVED -> clinical.approved
                ReviewStatus.EDITED -> clinical.info
                ReviewStatus.REJECTED -> clinical.critical
                ReviewStatus.PENDING -> clinical.warning
            }
            ClinicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = concept.categoryEnum.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(label = concept.confidenceEnum.label, color = confColor)
                        StatusBadge(label = concept.reviewStatusEnum.label, color = revColor)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(concept.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(concept.valueText, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                EvidenceBox(
                    sourcePage = concept.sourcePage,
                    sectionHeading = concept.sectionHeading,
                    excerpt = concept.sourceExcerpt,
                    onInspectPage = { page -> previewPage = page.toInt() }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingConcept = concept },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Edit / Comment")
                    }
                    Button(
                        onClick = {
                            onReviewConcept(
                                workspaceData.study.id,
                                concept,
                                concept.title,
                                concept.valueText,
                                ReviewStatus.APPROVED,
                                concept.reviewerComment
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Approve")
                    }
                }
            }
        }
    }

    editingConcept?.let { concept ->
        ConceptEditDialog(
            concept = concept,
            onDismiss = { editingConcept = null },
            onSave = { title, value, status, comment ->
                onReviewConcept(workspaceData.study.id, concept, title, value, status, comment)
                editingConcept = null
            }
        )
    }

    previewPage?.let { page ->
        val cachedDoc = workspaceData.documents.firstOrNull { !it.localCachePath.isNullOrBlank() }
        if (cachedDoc?.localCachePath != null) {
            PdfPagePreviewDialog(
                filePath = cachedDoc.localCachePath,
                fileName = cachedDoc.fileName,
                totalPages = cachedDoc.pageCount.toInt(),
                initialPage = page,
                pdfEngine = pdfEngine,
                onDismiss = { previewPage = null }
            )
        }
    }
}

@Composable
fun ConceptEditDialog(
    concept: ExtractedConcept,
    onDismiss: () -> Unit,
    onSave: (String, String, ReviewStatus, String?) -> Unit
) {
    var title by remember { mutableStateOf(concept.title) }
    var valueText by remember { mutableStateOf(concept.valueText) }
    var comment by remember { mutableStateOf(concept.reviewerComment ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inspect & Edit Concept") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Extracted Clinical Specification") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Reviewer Comment") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    onSave(title, valueText, ReviewStatus.REJECTED, comment.takeIf { it.isNotBlank() })
                }) {
                    Text("Reject", color = LocalClinicalColors.current.critical)
                }
                Button(onClick = {
                    onSave(title, valueText, ReviewStatus.APPROVED, comment.takeIf { it.isNotBlank() })
                }) {
                    Text("Approve")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
