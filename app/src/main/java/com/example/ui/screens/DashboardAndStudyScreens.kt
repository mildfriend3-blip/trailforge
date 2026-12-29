package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ReviewStatus
import com.example.data.model.Study
import com.example.data.model.StudyStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ClinicalCard
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.MetricTile
import com.example.ui.components.OfflineBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalClinicalColors
import com.example.ui.viewmodel.DashboardMetrics
import com.example.ui.viewmodel.StudyWorkspaceData

/**
 * 04. HOME DASHBOARD SCREEN
 */
@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    studiesState: UiState<List<Study>>,
    workspaceState: UiState<StudyWorkspaceData?>,
    metrics: DashboardMetrics,
    isOnline: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateStudy: (String, String, String, String?, String?) -> Unit,
    onSelectStudy: (String) -> Unit,
    onNavigateToWorkspace: () -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToIntelligence: () -> Unit,
    onNavigateToCrf: () -> Unit,
    onNavigateToSdtm: () -> Unit,
    onNavigateToTraceability: () -> Unit,
    onNavigateToValidation: () -> Unit,
    onNavigateToReview: () -> Unit,
    onNavigateToExports: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    val clinical = LocalClinicalColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineBanner(isOnline = isOnline)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome back, ${profile?.displayName?.split(" ")?.firstOrNull() ?: "Researcher"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "TrialForge AI Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("dashboard_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle light or dark appearance"
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings and Privacy"
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        title = "Active Studies",
                        value = metrics.activeStudiesCount.toString(),
                        icon = Icons.Default.Science,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToWorkspace
                    )
                    MetricTile(
                        title = "Uploaded Protocols",
                        value = metrics.totalProtocolsCount.toString(),
                        icon = Icons.Default.Description,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToUpload
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        title = "Docs Awaiting Processing",
                        value = metrics.docsAwaitingProcessing.toString(),
                        icon = Icons.Default.HourglassTop,
                        accent = clinical.warning,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToUpload
                    )
                    MetricTile(
                        title = "CRFs Awaiting Review",
                        value = metrics.crfsAwaitingReview.toString(),
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        accent = clinical.candidate,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToCrf
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        title = "SDTM Mappings Awaiting Review",
                        value = metrics.mappingsAwaitingReview.toString(),
                        icon = Icons.Default.AccountTree,
                        accent = clinical.candidate,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToSdtm
                    )
                    ClinicalCard(
                        modifier = Modifier.weight(1f),
                        onClick = { showCreateDialog = true },
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create New Study",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Create New Study",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            when (studiesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        ClinicalCard(borderColor = clinical.critical) {
                            Text("Unable to load studies", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(studiesState.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is UiState.Success -> {
                    if (studiesState.data.isEmpty()) {
                        item {
                            EmptyStateIllustratedCard(
                                drawableRes = R.drawable.img_onboard_protocol,
                                title = "Start Your First Clinical Study",
                                message = "Create a study workspace, upload a clinical protocol PDF, and generate evidence-linked CRF specifications and candidate SDTM mappings.",
                                actionLabel = "Create New Study",
                                onAction = { showCreateDialog = true }
                            )
                        }
                    } else {
                        val activeBundle = (workspaceState as? UiState.Success)?.data
                        if (activeBundle != null) {
                            item {
                                Text(
                                    text = "Active Study Pipeline",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            item {
                                ActiveStudyQuickHubCard(
                                    data = activeBundle,
                                    onNavigateToWorkspace = onNavigateToWorkspace,
                                    onNavigateToUpload = onNavigateToUpload,
                                    onNavigateToIntelligence = onNavigateToIntelligence,
                                    onNavigateToCrf = onNavigateToCrf,
                                    onNavigateToSdtm = onNavigateToSdtm,
                                    onNavigateToTraceability = onNavigateToTraceability,
                                    onNavigateToValidation = onNavigateToValidation,
                                    onNavigateToReview = onNavigateToReview,
                                    onNavigateToExports = onNavigateToExports
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Your Studies", style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = onNavigateToWorkspace) {
                                    Text("Manage All")
                                }
                            }
                        }

                        items(studiesState.data.take(4), key = { it.id }) { study ->
                            val isSelected = activeBundle?.study?.id == study.id
                            ClinicalCard(
                                onClick = {
                                    onSelectStudy(study.id)
                                    onNavigateToWorkspace()
                                },
                                borderColor = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = study.protocolCode,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    StatusBadge(
                                        label = study.statusEnum.label,
                                        color = when (study.statusEnum) {
                                            StudyStatus.READY_FOR_EXPORT -> clinical.approved
                                            StudyStatus.IN_REVIEW -> clinical.warning
                                            StudyStatus.PROCESSING -> clinical.info
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = study.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${study.phase} • ${study.therapeuticArea ?: "General Clinical"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (metrics.recentAuditEvents.isNotEmpty()) {
                item {
                    Text("Recent Activity", style = MaterialTheme.typography.titleLarge)
                }
                items(metrics.recentAuditEvents.take(5), key = { "${it.studyId}_${it.id}" }) { event ->
                    ClinicalCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(event.summary, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${event.actionType} • ${event.actorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showCreateDialog) {
        StudyFormDialog(
            initialStudy = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, code, phase, area, desc, _ ->
                onCreateStudy(title, code, phase, area, desc)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun ActiveStudyQuickHubCard(
    data: StudyWorkspaceData,
    onNavigateToWorkspace: () -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToIntelligence: () -> Unit,
    onNavigateToCrf: () -> Unit,
    onNavigateToSdtm: () -> Unit,
    onNavigateToTraceability: () -> Unit,
    onNavigateToValidation: () -> Unit,
    onNavigateToReview: () -> Unit,
    onNavigateToExports: () -> Unit
) {
    ClinicalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data.study.protocolCode,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = data.study.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onNavigateToWorkspace) {
                Text("Workspace")
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickModuleChip("Upload PDF", Icons.Default.UploadFile, Modifier.weight(1f), onNavigateToUpload)
            QuickModuleChip("Intelligence (${data.concepts.size})", Icons.Default.AutoAwesome, Modifier.weight(1f), onNavigateToIntelligence)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickModuleChip("CRF (${data.crfFields.size})", Icons.AutoMirrored.Filled.Assignment, Modifier.weight(1f), onNavigateToCrf)
            QuickModuleChip("SDTM (${data.sdtmMappings.size})", Icons.Default.AccountTree, Modifier.weight(1f), onNavigateToSdtm)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickModuleChip("Traceability", Icons.Default.FolderOpen, Modifier.weight(1f), onNavigateToTraceability)
            QuickModuleChip("Validate (${data.validationIssues.count { !it.resolved }})", Icons.AutoMirrored.Filled.FactCheck, Modifier.weight(1f), onNavigateToValidation)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickModuleChip("Review", Icons.Default.RateReview, Modifier.weight(1f), onNavigateToReview)
            QuickModuleChip("Export (${data.exports.size})", Icons.Default.Share, Modifier.weight(1f), onNavigateToExports)
        }
    }
}

@Composable
private fun QuickModuleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * 05. STUDY WORKSPACE SCREEN
 */
@Composable
fun StudyWorkspaceScreen(
    studiesState: UiState<List<Study>>,
    workspaceState: UiState<StudyWorkspaceData?>,
    onSelectStudy: (String) -> Unit,
    onCreateStudy: (String, String, String, String?, String?) -> Unit,
    onUpdateStudy: (String, String, String, String, String?, String?, StudyStatus) -> Unit,
    onDeleteStudy: (String) -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToIntelligence: () -> Unit,
    onNavigateToTraceability: () -> Unit,
    onNavigateToValidation: () -> Unit,
    onNavigateToReview: () -> Unit,
    onNavigateToExports: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingStudy by remember { mutableStateOf<Study?>(null) }
    var deletingStudy by remember { mutableStateOf<Study?>(null) }
    val clinical = LocalClinicalColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Study Workspace", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Create studies, monitor progress, and resume design review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("workspace_new_study_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Study")
                }
            }
        }

        val activeData = (workspaceState as? UiState.Success)?.data
        if (activeData != null) {
            item {
                val approvedCount = activeData.concepts.count { it.reviewStatusEnum == ReviewStatus.APPROVED } +
                    activeData.crfFields.count { it.reviewStatusEnum == ReviewStatus.APPROVED }
                val totalItems = (activeData.concepts.size + activeData.crfFields.size).coerceAtLeast(1)
                val progress = if (activeData.documents.isEmpty()) 0.05f
                else (approvedCount.toFloat() / totalItems.toFloat()).coerceIn(0.15f, 1f)

                ClinicalCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeData.study.protocolCode} • ${activeData.study.phase}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(activeData.study.title, style = MaterialTheme.typography.titleLarge)
                        }
                        Row {
                            IconButton(onClick = { editingStudy = activeData.study }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit study")
                            }
                            IconButton(onClick = { deletingStudy = activeData.study }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete study", tint = clinical.critical)
                            }
                        }
                    }

                    if (!activeData.study.description.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = activeData.study.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Study Readiness Progress", style = MaterialTheme.typography.labelLarge)
                        Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onNavigateToUpload, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Upload PDF")
                        }
                        OutlinedButton(onClick = onNavigateToIntelligence, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Concepts (${activeData.concepts.size})")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onNavigateToTraceability, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Traceability")
                        }
                        OutlinedButton(onClick = onNavigateToValidation, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Validate")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onNavigateToReview, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Human Review")
                        }
                        OutlinedButton(onClick = onNavigateToExports, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("Exports")
                        }
                    }
                }
            }
        }

        when (studiesState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    ClinicalCard(borderColor = clinical.critical) {
                        Text(studiesState.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is UiState.Success -> {
                if (studiesState.data.isEmpty()) {
                    item {
                        EmptyStateIllustratedCard(
                            drawableRes = R.drawable.img_onboard_protocol,
                            title = "No Studies Created Yet",
                            message = "Set up a clinical study workspace to store protocol metadata, upload documents, and track design outputs.",
                            actionLabel = "Create First Study",
                            onAction = { showCreateDialog = true }
                        )
                    }
                } else {
                    item {
                        Text("All Studies (${studiesState.data.size})", style = MaterialTheme.typography.titleLarge)
                    }
                    items(studiesState.data, key = { it.id }) { study ->
                        val selected = activeData?.study?.id == study.id
                        ClinicalCard(
                            onClick = { onSelectStudy(study.id) },
                            borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${study.protocolCode} • ${study.phase}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(study.title, style = MaterialTheme.typography.titleMedium)
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Active study",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(label = study.statusEnum.label, color = MaterialTheme.colorScheme.secondary)
                                Row {
                                    IconButton(onClick = { editingStudy = study }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit ${study.title}")
                                    }
                                    IconButton(onClick = { deletingStudy = study }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${study.title}", tint = clinical.critical)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        StudyFormDialog(
            initialStudy = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, code, phase, area, desc, _ ->
                onCreateStudy(title, code, phase, area, desc)
                showCreateDialog = false
            }
        )
    }

    editingStudy?.let { study ->
        StudyFormDialog(
            initialStudy = study,
            onDismiss = { editingStudy = null },
            onSave = { title, code, phase, area, desc, status ->
                onUpdateStudy(study.id, title, code, phase, area, desc, status)
                editingStudy = null
            }
        )
    }

    deletingStudy?.let { study ->
        AlertDialog(
            onDismissRequest = { deletingStudy = null },
            title = { Text("Delete Study?") },
            text = {
                Text("This permanently deletes '${study.title}' (${study.protocolCode}) along with all extracted concepts, CRF fields, SDTM mappings, validation records, and audit events.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStudy(study.id)
                        deletingStudy = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = clinical.critical)
                ) {
                    Text("Delete Study")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStudy = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyFormDialog(
    initialStudy: Study?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, String?, StudyStatus) -> Unit
) {
    var title by remember { mutableStateOf(initialStudy?.title ?: "") }
    var protocolCode by remember { mutableStateOf(initialStudy?.protocolCode ?: "") }
    var phase by remember { mutableStateOf(initialStudy?.phase ?: "Phase II") }
    var therapeuticArea by remember { mutableStateOf(initialStudy?.therapeuticArea ?: "") }
    var description by remember { mutableStateOf(initialStudy?.description ?: "") }
    var status by remember { mutableStateOf(initialStudy?.statusEnum ?: StudyStatus.DRAFT) }
    var phaseExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val phases = listOf("Phase I", "Phase I/II", "Phase II", "Phase III", "Phase IV", "Observational")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialStudy == null) "Create Clinical Study" else "Edit Study Metadata") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Study Title *") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("study_title_input")
                )
                OutlinedTextField(
                    value = protocolCode,
                    onValueChange = { protocolCode = it; validationError = null },
                    label = { Text("Protocol Identifier * (e.g. SYN-ONC-201)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_code_input")
                )
                ExposedDropdownMenuBox(
                    expanded = phaseExpanded,
                    onExpandedChange = { phaseExpanded = !phaseExpanded }
                ) {
                    OutlinedTextField(
                        value = phase,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Study Phase") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = phaseExpanded) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = phaseExpanded, onDismissRequest = { phaseExpanded = false }) {
                        phases.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p) },
                                onClick = { phase = p; phaseExpanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = therapeuticArea,
                    onValueChange = { therapeuticArea = it },
                    label = { Text("Therapeutic Area") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Study Description / Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalClinicalColors.current.critical
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 2) {
                        validationError = "Please enter a study title (at least 2 characters)."
                    } else if (protocolCode.trim().isEmpty()) {
                        validationError = "Please enter a protocol code."
                    } else {
                        onSave(
                            title.trim(),
                            protocolCode.trim(),
                            phase,
                            therapeuticArea.trim().takeIf { it.isNotEmpty() },
                            description.trim().takeIf { it.isNotEmpty() },
                            status
                        )
                    }
                },
                modifier = Modifier.testTag("save_study_button")
            ) {
                Text(if (initialStudy == null) "Create Study" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
