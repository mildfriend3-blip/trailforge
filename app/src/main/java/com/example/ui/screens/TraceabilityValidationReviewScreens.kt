package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CrfField
import com.example.data.model.ExtractedConcept
import com.example.data.model.MappingStatus
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.data.model.TraceabilityLink
import com.example.data.model.ValidationSeverity
import com.example.domain.PdfEngine
import com.example.ui.components.ClinicalCard
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.EvidenceBox
import com.example.ui.components.PdfPagePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalClinicalColors
import com.example.ui.viewmodel.StudyWorkspaceData

/**
 * 10. TRACEABILITY ENGINE SCREEN
 */
@Composable
fun TraceabilityEngineScreen(
    workspaceData: StudyWorkspaceData?,
    pdfEngine: PdfEngine,
    onGoToUpload: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var fullChainOnly by remember { mutableStateOf(false) }
    var inspectedLink by remember { mutableStateOf<TraceabilityLink?>(null) }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null || workspaceData.traceabilityLinks.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_onboard_trace,
                title = "No Traceability Lineage Yet",
                message = "Upload a clinical protocol PDF to build end-to-end lineage connecting protocol pages to extracted concepts, CRF fields, and candidate SDTM variables.",
                actionLabel = "Go to Protocol Upload",
                onAction = onGoToUpload
            )
        }
        return
    }

    val filteredLinks = remember(workspaceData.traceabilityLinks, searchQuery, fullChainOnly) {
        workspaceData.traceabilityLinks.filter { link ->
            val matchesChain = !fullChainOnly || (link.concept != null && link.crfField != null && link.sdtmMapping != null)
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                link.sourceExcerpt.lowercase().contains(q) ||
                (link.concept?.title?.lowercase()?.contains(q) == true) ||
                (link.crfField?.fieldName?.lowercase()?.contains(q) == true) ||
                (link.sdtmMapping?.let { "${it.sdtmDomain}.${it.sdtmVariable}".lowercase().contains(q) } == true)
            matchesChain && matchesSearch
        }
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
                    text = "${workspaceData.study.protocolCode} • Traceability Engine",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Source-to-SDTM Lineage (${workspaceData.traceabilityLinks.size})",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap any chain to inspect verbatim protocol evidence, CRF definition, and candidate SDTM rationale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Filter by concept, CRF field, SDTM variable, or text") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("traceability_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !fullChainOnly,
                    onClick = { fullChainOnly = false },
                    label = { Text("All Lineage (${workspaceData.traceabilityLinks.size})") }
                )
                val fullCount = workspaceData.traceabilityLinks.count {
                    it.concept != null && it.crfField != null && it.sdtmMapping != null
                }
                FilterChip(
                    selected = fullChainOnly,
                    onClick = { fullChainOnly = true },
                    label = { Text("Complete 4-Step ($fullCount)") }
                )
            }
        }

        items(filteredLinks, key = { it.id }) { link ->
            val hasFullChain = link.concept != null && link.crfField != null && link.sdtmMapping != null
            ClinicalCard(
                onClick = { inspectedLink = link },
                borderColor = if (hasFullChain) clinical.approved.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = if (link.sourcePage > 0) "Page ${link.sourcePage}" else "Page UNKNOWN",
                        color = if (link.sourcePage > 0) MaterialTheme.colorScheme.primary else clinical.warning
                    )
                    StatusBadge(
                        label = if (hasFullChain) "Complete Lineage" else "Partial Chain",
                        color = if (hasFullChain) clinical.approved else clinical.info
                    )
                }
                Spacer(Modifier.height(10.dp))

                TraceStepRow(
                    stepLabel = "1. PROTOCOL SOURCE",
                    valueText = link.sourceExcerpt.ifBlank { "No excerpt captured" },
                    accent = MaterialTheme.colorScheme.primary
                )
                TraceConnector()
                TraceStepRow(
                    stepLabel = "2. EXTRACTED CONCEPT",
                    valueText = link.concept?.let { "${it.title} (${it.reviewStatusEnum.label})" } ?: "Unlinked concept",
                    accent = MaterialTheme.colorScheme.secondary
                )
                TraceConnector()
                TraceStepRow(
                    stepLabel = "3. CRF FIELD",
                    valueText = link.crfField?.let { "${it.fieldName} — ${it.fieldLabel}" } ?: "No CRF field linked yet",
                    accent = MaterialTheme.colorScheme.tertiary
                )
                TraceConnector()
                TraceStepRow(
                    stepLabel = "4. CANDIDATE SDTM",
                    valueText = link.sdtmMapping?.let {
                        "${it.sdtmDomain}.${it.sdtmVariable} (${it.mappingStatusEnum.label})"
                    } ?: "No candidate SDTM mapping",
                    accent = if (link.sdtmMapping?.mappingStatusEnum == MappingStatus.APPROVED) clinical.approved else clinical.candidate
                )
            }
        }
    }

    inspectedLink?.let { link ->
        AlertDialog(
            onDismissRequest = { inspectedLink = null },
            title = {
                Text(link.crfField?.fieldName ?: link.concept?.title ?: "Traceability Detail")
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EvidenceBox(
                        sourcePage = link.sourcePage,
                        sectionHeading = link.sectionHeading.takeIf { it.isNotBlank() },
                        excerpt = link.sourceExcerpt,
                        onInspectPage = if (link.sourcePage > 0) { page ->
                            inspectedLink = null
                            previewPage = page.toInt()
                        } else null
                    )
                    link.concept?.let { c ->
                        HorizontalDivider()
                        Text("Concept: ${c.title}", style = MaterialTheme.typography.titleSmall)
                        Text(c.valueText, style = MaterialTheme.typography.bodySmall)
                    }
                    link.crfField?.let { f ->
                        HorizontalDivider()
                        Text("CRF Field: ${f.fieldName} (${f.dataTypeEnum.label})", style = MaterialTheme.typography.titleSmall)
                        Text("${f.fieldLabel} • Visit: ${f.visitTimepoint}", style = MaterialTheme.typography.bodySmall)
                    }
                    link.sdtmMapping?.let { m ->
                        HorizontalDivider()
                        Text("SDTM Candidate: ${m.sdtmDomain}.${m.sdtmVariable}", style = MaterialTheme.typography.titleSmall)
                        Text(m.rationale, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                if (link.sourcePage > 0) {
                    val hasCachedPdf = workspaceData.documents.any { !it.localCachePath.isNullOrBlank() }
                    if (hasCachedPdf) {
                        Button(onClick = {
                            previewPage = link.sourcePage.toInt()
                            inspectedLink = null
                        }) {
                            Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Page ${link.sourcePage}")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedLink = null }) { Text("Close") }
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
private fun TraceStepRow(
    stepLabel: String,
    valueText: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(stepLabel, style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(Modifier.height(2.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TraceConnector() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * 11. VALIDATION CENTRE SCREEN
 */
@Composable
fun ValidationCentreScreen(
    workspaceData: StudyWorkspaceData?,
    onRunValidation: () -> Unit,
    onResolveIssue: (String, String, Boolean) -> Unit,
    onGoToUpload: () -> Unit,
    onGoToIntelligence: () -> Unit,
    onGoToCrf: () -> Unit,
    onGoToReview: () -> Unit
) {
    var selectedSeverity by remember { mutableStateOf<ValidationSeverity?>(null) }
    var showResolved by remember { mutableStateOf(true) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_onboard_trace,
                title = "No Active Study Selected",
                message = "Create a study and upload a clinical protocol to run deterministic validation checks.",
                actionLabel = "Go to Protocol Upload",
                onAction = onGoToUpload
            )
        }
        return
    }

    val filteredIssues = remember(workspaceData.validationIssues, selectedSeverity, showResolved) {
        workspaceData.validationIssues.filter { issue ->
            (selectedSeverity == null || issue.severityEnum == selectedSeverity) &&
                (showResolved || !issue.resolved)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${workspaceData.study.protocolCode} • Validation Centre",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Deterministic Checks", style = MaterialTheme.typography.headlineMedium)
                }
                Button(
                    onClick = onRunValidation,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("run_validation_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run Checks")
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Rule checks execute deterministically on device (independent of AI): missing page evidence, conflicting study ID/phase, visit schedule mismatches, unmapped CRF fields, and pending human sign-off.",
                        style = MaterialTheme.typography.bodySmall
                    )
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
                    selected = selectedSeverity == null,
                    onClick = { selectedSeverity = null },
                    label = { Text("All (${workspaceData.validationIssues.size})") }
                )
                ValidationSeverity.entries.forEach { sev ->
                    val count = workspaceData.validationIssues.count { it.severityEnum == sev }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                            label = { Text("${sev.label} ($count)") }
                        )
                    }
                }
                FilterChip(
                    selected = !showResolved,
                    onClick = { showResolved = !showResolved },
                    label = { Text(if (showResolved) "Hide Resolved" else "Open Only") }
                )
            }
        }

        if (filteredIssues.isEmpty()) {
            item {
                EmptyStateIllustratedCard(
                    drawableRes = R.drawable.img_onboard_trace,
                    title = "No Validation Findings Match Filter",
                    message = "Tap 'Run Checks' after uploading or editing protocol concepts, CRF fields, and SDTM mappings.",
                    actionLabel = "Run Deterministic Checks",
                    onAction = onRunValidation
                )
            }
        } else {
            items(filteredIssues, key = { it.id }) { issue ->
                val sevColor = when (issue.severityEnum) {
                    ValidationSeverity.APPROVED, ValidationSeverity.VALID -> clinical.approved
                    ValidationSeverity.WARNING -> clinical.warning
                    ValidationSeverity.NEEDS_REVIEW -> clinical.candidate
                    ValidationSeverity.MISSING_EVIDENCE -> clinical.critical
                }
                ClinicalCard(
                    borderColor = if (issue.resolved) clinical.approved.copy(alpha = 0.45f)
                    else sevColor.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = issue.ruleCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(label = issue.severityEnum.label, color = sevColor)
                            if (issue.resolved) {
                                StatusBadge(label = "Resolved", color = clinical.approved)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(issue.targetLabel, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(issue.message, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                when (issue.targetType) {
                                    "CONCEPT" -> onGoToIntelligence()
                                    "CRF_FIELD" -> onGoToCrf()
                                    else -> onGoToReview()
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Inspect")
                        }
                        if (issue.ruleCode != "STUDY_VALID_00") {
                            Button(
                                onClick = {
                                    onResolveIssue(workspaceData.study.id, issue.id, !issue.resolved)
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (issue.resolved) Icons.Default.Close else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (issue.resolved) "Reopen" else "Resolve")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 12. HUMAN REVIEW SCREEN
 */
@Composable
fun HumanReviewScreen(
    workspaceData: StudyWorkspaceData?,
    pdfEngine: PdfEngine,
    onReviewConcept: (String, ExtractedConcept, String, String, ReviewStatus, String?) -> Unit,
    onUpdateCrfField: (String, String, String, String, com.example.data.model.CrfDataType, String?, String?, String, Boolean, Long, String, ReviewStatus, String?) -> Unit,
    onUpdateSdtmMapping: (String, SdtmMapping, String, String, String, MappingStatus, String?) -> Unit,
    onGoToUpload: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    var commentTarget by remember { mutableStateOf<ReviewDialogTarget?>(null) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_onboard_trace,
                title = "No Active Study Selected",
                message = "Select or create a study to review AI-proposed concepts, CRF fields, SDTM mappings, and audit history.",
                actionLabel = "Go to Protocol Upload",
                onAction = onGoToUpload
            )
        }
        return
    }

    val pendingConcepts = remember(workspaceData.concepts) {
        workspaceData.concepts.filter { it.reviewStatusEnum == ReviewStatus.PENDING }
    }
    val pendingCrfs = remember(workspaceData.crfFields) {
        workspaceData.crfFields.filter { it.reviewStatusEnum == ReviewStatus.PENDING }
    }
    val pendingMappings = remember(workspaceData.sdtmMappings) {
        workspaceData.sdtmMappings.filter {
            it.mappingStatusEnum == MappingStatus.PROPOSED || it.mappingStatusEnum == MappingStatus.NEEDS_REVIEW
        }
    }
    val totalPending = pendingConcepts.size + pendingCrfs.size + pendingMappings.size

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Review Queue ($totalPending)") },
                icon = { Icon(Icons.Default.RateReview, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Audit History (${workspaceData.auditEvents.size})") },
                icon = { Icon(Icons.Default.History, contentDescription = null) }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (totalPending == 0) {
                    item {
                        EmptyStateIllustratedCard(
                            drawableRes = R.drawable.img_onboard_trace,
                            title = "All Proposed Items Reviewed",
                            message = if (workspaceData.concepts.isEmpty() && workspaceData.crfFields.isEmpty()) {
                                "Upload a clinical protocol PDF to populate the expert human-in-the-loop review queue."
                            } else {
                                "Every extracted concept, CRF field, and candidate SDTM mapping has been reviewed and logged in the audit trail."
                            }
                        )
                    }
                } else {
                    if (pendingConcepts.isNotEmpty()) {
                        item {
                            Text("Pending Protocol Concepts (${pendingConcepts.size})", style = MaterialTheme.typography.titleLarge)
                        }
                        items(pendingConcepts, key = { "c_${it.id}" }) { concept ->
                            ClinicalCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(label = concept.categoryEnum.label, color = MaterialTheme.colorScheme.primary)
                                    StatusBadge(label = concept.confidenceEnum.label, color = clinical.warning)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Proposed Output", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(concept.title, style = MaterialTheme.typography.titleMedium)
                                Text(concept.valueText, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Text("Verbatim Protocol Source", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                EvidenceBox(
                                    sourcePage = concept.sourcePage,
                                    sectionHeading = concept.sectionHeading,
                                    excerpt = concept.sourceExcerpt,
                                    onInspectPage = { p -> previewPage = p.toInt() }
                                )
                                Spacer(Modifier.height(10.dp))
                                ReviewActionRow(
                                    onEditWithComment = { commentTarget = ReviewDialogTarget.ConceptTarget(concept) },
                                    onReject = {
                                        onReviewConcept(
                                            workspaceData.study.id, concept, concept.title, concept.valueText,
                                            ReviewStatus.REJECTED, concept.reviewerComment
                                        )
                                    },
                                    onApprove = {
                                        onReviewConcept(
                                            workspaceData.study.id, concept, concept.title, concept.valueText,
                                            ReviewStatus.APPROVED, concept.reviewerComment
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (pendingCrfs.isNotEmpty()) {
                        item {
                            Text("Pending CRF Specification Fields (${pendingCrfs.size})", style = MaterialTheme.typography.titleLarge)
                        }
                        items(pendingCrfs, key = { "f_${it.id}" }) { field ->
                            ClinicalCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatusBadge(label = field.fieldName, color = MaterialTheme.colorScheme.secondary)
                                    StatusBadge(label = field.dataTypeEnum.label, color = clinical.info)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Proposed CRF Field", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(field.fieldLabel, style = MaterialTheme.typography.titleMedium)
                                Text("Visit: ${field.visitTimepoint} • Required: ${field.requiredField}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                EvidenceBox(
                                    sourcePage = field.sourcePage,
                                    sectionHeading = null,
                                    excerpt = field.sourceExcerpt,
                                    onInspectPage = { p -> previewPage = p.toInt() }
                                )
                                Spacer(Modifier.height(10.dp))
                                ReviewActionRow(
                                    onEditWithComment = { commentTarget = ReviewDialogTarget.CrfTarget(field) },
                                    onReject = {
                                        onUpdateCrfField(
                                            workspaceData.study.id, field.id, field.fieldName, field.fieldLabel,
                                            field.dataTypeEnum, field.unit, field.codelist, field.visitTimepoint,
                                            field.requiredField, field.sourcePage, field.sourceExcerpt,
                                            ReviewStatus.REJECTED, field.reviewerComment
                                        )
                                    },
                                    onApprove = {
                                        onUpdateCrfField(
                                            workspaceData.study.id, field.id, field.fieldName, field.fieldLabel,
                                            field.dataTypeEnum, field.unit, field.codelist, field.visitTimepoint,
                                            field.requiredField, field.sourcePage, field.sourceExcerpt,
                                            ReviewStatus.APPROVED, field.reviewerComment
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (pendingMappings.isNotEmpty()) {
                        item {
                            Text("Pending Candidate SDTM Mappings (${pendingMappings.size})", style = MaterialTheme.typography.titleLarge)
                        }
                        items(pendingMappings, key = { "m_${it.id}" }) { mapping ->
                            ClinicalCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatusBadge(label = "${mapping.sdtmDomain}.${mapping.sdtmVariable}", color = clinical.candidate)
                                    StatusBadge(label = mapping.mappingStatusEnum.label, color = clinical.warning)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(mapping.clinicalConcept, style = MaterialTheme.typography.titleMedium)
                                Text(mapping.rationale, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                EvidenceBox(
                                    sourcePage = mapping.sourcePage,
                                    sectionHeading = null,
                                    excerpt = mapping.sourceExcerpt,
                                    onInspectPage = { p -> previewPage = p.toInt() }
                                )
                                Spacer(Modifier.height(10.dp))
                                ReviewActionRow(
                                    onEditWithComment = { commentTarget = ReviewDialogTarget.SdtmTarget(mapping) },
                                    onReject = {
                                        onUpdateSdtmMapping(
                                            workspaceData.study.id, mapping, mapping.sdtmDomain,
                                            mapping.sdtmVariable, mapping.rationale, MappingStatus.REJECTED, mapping.reviewerComment
                                        )
                                    },
                                    onApprove = {
                                        onUpdateSdtmMapping(
                                            workspaceData.study.id, mapping, mapping.sdtmDomain,
                                            mapping.sdtmVariable, mapping.rationale, MappingStatus.APPROVED, mapping.reviewerComment
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (workspaceData.auditEvents.isEmpty()) {
                    item {
                        EmptyStateIllustratedCard(
                            drawableRes = R.drawable.img_onboard_trace,
                            title = "No Audit Events Recorded Yet",
                            message = "Approvals, edits, rejections, document uploads, and export generations are logged chronologically here."
                        )
                    }
                } else {
                    items(workspaceData.auditEvents, key = { it.id }) { event ->
                        ClinicalCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(label = event.actionType, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = event.targetType,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(event.summary, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Actor: ${event.actorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!event.comment.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Comment: ${event.comment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    commentTarget?.let { target ->
        var comment by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { commentTarget = null },
            title = { Text("Add Reviewer Decision & Comment") },
            text = {
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Reviewer Justification / Comment") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        when (target) {
                            is ReviewDialogTarget.ConceptTarget -> onReviewConcept(
                                workspaceData.study.id, target.item, target.item.title, target.item.valueText,
                                ReviewStatus.REJECTED, comment.takeIf { it.isNotBlank() }
                            )
                            is ReviewDialogTarget.CrfTarget -> onUpdateCrfField(
                                workspaceData.study.id, target.item.id, target.item.fieldName, target.item.fieldLabel,
                                target.item.dataTypeEnum, target.item.unit, target.item.codelist, target.item.visitTimepoint,
                                target.item.requiredField, target.item.sourcePage, target.item.sourceExcerpt,
                                ReviewStatus.REJECTED, comment.takeIf { it.isNotBlank() }
                            )
                            is ReviewDialogTarget.SdtmTarget -> onUpdateSdtmMapping(
                                workspaceData.study.id, target.item, target.item.sdtmDomain,
                                target.item.sdtmVariable, target.item.rationale, MappingStatus.REJECTED,
                                comment.takeIf { it.isNotBlank() }
                            )
                        }
                        commentTarget = null
                    }) {
                        Text("Reject", color = clinical.critical)
                    }
                    Button(onClick = {
                        when (target) {
                            is ReviewDialogTarget.ConceptTarget -> onReviewConcept(
                                workspaceData.study.id, target.item, target.item.title, target.item.valueText,
                                ReviewStatus.APPROVED, comment.takeIf { it.isNotBlank() }
                            )
                            is ReviewDialogTarget.CrfTarget -> onUpdateCrfField(
                                workspaceData.study.id, target.item.id, target.item.fieldName, target.item.fieldLabel,
                                target.item.dataTypeEnum, target.item.unit, target.item.codelist, target.item.visitTimepoint,
                                target.item.requiredField, target.item.sourcePage, target.item.sourceExcerpt,
                                ReviewStatus.APPROVED, comment.takeIf { it.isNotBlank() }
                            )
                            is ReviewDialogTarget.SdtmTarget -> onUpdateSdtmMapping(
                                workspaceData.study.id, target.item, target.item.sdtmDomain,
                                target.item.sdtmVariable, target.item.rationale, MappingStatus.APPROVED,
                                comment.takeIf { it.isNotBlank() }
                            )
                        }
                        commentTarget = null
                    }) {
                        Text("Approve")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { commentTarget = null }) { Text("Cancel") }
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

private sealed interface ReviewDialogTarget {
    data class ConceptTarget(val item: ExtractedConcept) : ReviewDialogTarget
    data class CrfTarget(val item: CrfField) : ReviewDialogTarget
    data class SdtmTarget(val item: SdtmMapping) : ReviewDialogTarget
}

@Composable
private fun ReviewActionRow(
    onEditWithComment: () -> Unit,
    onReject: () -> Unit,
    onApprove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(onClick = onEditWithComment, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Note")
        }
        OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Reject")
        }
        Button(onClick = onApprove, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Approve")
        }
    }
}
