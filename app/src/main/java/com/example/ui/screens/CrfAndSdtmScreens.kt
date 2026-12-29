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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CrfDataType
import com.example.data.model.CrfField
import com.example.data.model.MappingStatus
import com.example.data.model.ReviewStatus
import com.example.data.model.SdtmMapping
import com.example.domain.PdfEngine
import com.example.ui.components.ClinicalCard
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.EvidenceBox
import com.example.ui.components.PdfPagePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalClinicalColors
import com.example.ui.viewmodel.StudyWorkspaceData

/**
 * 08. CRF BUILDER SCREEN
 */
@Composable
fun CrfBuilderScreen(
    workspaceData: StudyWorkspaceData?,
    pdfEngine: PdfEngine,
    onAddCrfField: (String, String?, String, String, CrfDataType, String?, String?, String, Boolean, Long, String) -> Unit,
    onUpdateCrfField: (String, String, String, String, CrfDataType, String?, String?, String, Boolean, Long, String, ReviewStatus, String?) -> Unit,
    onDeleteCrfField: (String, CrfField) -> Unit,
    onGoToExports: () -> Unit,
    onGoToUpload: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingField by remember { mutableStateOf<CrfField?>(null) }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_onboard_studio,
                title = "No Active Study Selected",
                message = "Create a study and upload a clinical protocol to build CRF specifications.",
                actionLabel = "Go to Upload",
                onAction = onGoToUpload
            )
        }
        return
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
                        text = "${workspaceData.study.protocolCode} • CRF Builder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("CRF Specification (${workspaceData.crfFields.size})", style = MaterialTheme.typography.headlineMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onGoToExports,
                        modifier = Modifier.testTag("crf_export_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Export CRF")
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_crf_field_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        if (workspaceData.crfFields.isEmpty()) {
            item {
                EmptyStateIllustratedCard(
                    drawableRes = R.drawable.img_onboard_studio,
                    title = "No CRF Fields Defined Yet",
                    message = "Upload a protocol for AI-proposed CRF specifications or add custom CRF variables manually.",
                    actionLabel = "Add CRF Field",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(workspaceData.crfFields, key = { it.id }) { field ->
                val statusColor = when (field.reviewStatusEnum) {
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
                            text = field.fieldName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (field.requiredField) {
                                StatusBadge(label = "REQUIRED", color = clinical.info)
                            }
                            StatusBadge(label = field.reviewStatusEnum.label, color = statusColor)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(field.fieldLabel, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            append("Type: ${field.dataTypeEnum.label}")
                            if (!field.unit.isNullOrBlank()) append(" • Unit: ${field.unit}")
                            if (field.visitTimepoint.isNotBlank()) append(" • Visit: ${field.visitTimepoint}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!field.codelist.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Codelist: ${field.codelist}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    EvidenceBox(
                        sourcePage = field.sourcePage,
                        sectionHeading = null,
                        excerpt = field.sourceExcerpt,
                        onInspectPage = { page -> previewPage = page.toInt() }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = { editingField = field }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit ${field.fieldName}")
                        }
                        IconButton(onClick = { onDeleteCrfField(workspaceData.study.id, field) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete ${field.fieldName}", tint = clinical.critical)
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                onUpdateCrfField(
                                    workspaceData.study.id, field.id,
                                    field.fieldName, field.fieldLabel, field.dataTypeEnum,
                                    field.unit, field.codelist, field.visitTimepoint,
                                    field.requiredField, field.sourcePage, field.sourceExcerpt,
                                    ReviewStatus.REJECTED, field.reviewerComment
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject")
                        }
                        Button(
                            onClick = {
                                onUpdateCrfField(
                                    workspaceData.study.id, field.id,
                                    field.fieldName, field.fieldLabel, field.dataTypeEnum,
                                    field.unit, field.codelist, field.visitTimepoint,
                                    field.requiredField, field.sourcePage, field.sourceExcerpt,
                                    ReviewStatus.APPROVED, field.reviewerComment
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CrfFieldEditorDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, label, type, unit, codelist, visit, req, page, excerpt, _ ->
                onAddCrfField(workspaceData.study.id, null, name, label, type, unit, codelist, visit, req, page, excerpt)
                showAddDialog = false
            }
        )
    }

    editingField?.let { field ->
        CrfFieldEditorDialog(
            initial = field,
            onDismiss = { editingField = null },
            onSave = { name, label, type, unit, codelist, visit, req, page, excerpt, status ->
                onUpdateCrfField(
                    workspaceData.study.id, field.id,
                    name, label, type, unit, codelist, visit, req, page, excerpt, status, field.reviewerComment
                )
                editingField = null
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrfFieldEditorDialog(
    initial: CrfField?,
    onDismiss: () -> Unit,
    onSave: (String, String, CrfDataType, String?, String?, String, Boolean, Long, String, ReviewStatus) -> Unit
) {
    var fieldName by remember { mutableStateOf(initial?.fieldName ?: "") }
    var fieldLabel by remember { mutableStateOf(initial?.fieldLabel ?: "") }
    var dataType by remember { mutableStateOf(initial?.dataTypeEnum ?: CrfDataType.TEXT) }
    var unit by remember { mutableStateOf(initial?.unit ?: "") }
    var codelist by remember { mutableStateOf(initial?.codelist ?: "") }
    var visit by remember { mutableStateOf(initial?.visitTimepoint ?: "Screening") }
    var requiredField by remember { mutableStateOf(initial?.requiredField ?: true) }
    var sourcePage by remember { mutableStateOf((initial?.sourcePage ?: 1L).toString()) }
    var sourceExcerpt by remember { mutableStateOf(initial?.sourceExcerpt ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add CRF Specification Field" else "Edit CRF Field") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fieldName,
                    onValueChange = { fieldName = it.uppercase() },
                    label = { Text("Field Name * (e.g. SYS_BP)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("crf_field_name_input")
                )
                OutlinedTextField(
                    value = fieldLabel,
                    onValueChange = { fieldLabel = it },
                    label = { Text("Field Label *") },
                    modifier = Modifier.fillMaxWidth().testTag("crf_field_label_input")
                )
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded }
                ) {
                    OutlinedTextField(
                        value = dataType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Data Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        CrfDataType.entries.forEach { t ->
                            DropdownMenuItem(text = { Text(t.label) }, onClick = { dataType = t; typeExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit (optional, e.g. mmHg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = codelist,
                    onValueChange = { codelist = it },
                    label = { Text("Codelist (optional, pipe-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = visit,
                    onValueChange = { visit = it },
                    label = { Text("Visit / Timepoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = requiredField, onCheckedChange = { requiredField = it })
                    Text("Required in protocol")
                }
                OutlinedTextField(
                    value = sourcePage,
                    onValueChange = { sourcePage = it.filter { c -> c.isDigit() } },
                    label = { Text("Source Page Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sourceExcerpt,
                    onValueChange = { sourceExcerpt = it },
                    label = { Text("Supporting Protocol Excerpt") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fieldName.isNotBlank() && fieldLabel.isNotBlank()) {
                        onSave(
                            fieldName.trim(),
                            fieldLabel.trim(),
                            dataType,
                            unit.trim().takeIf { it.isNotEmpty() },
                            codelist.trim().takeIf { it.isNotEmpty() },
                            visit.trim(),
                            requiredField,
                            sourcePage.toLongOrNull() ?: 0L,
                            sourceExcerpt.trim(),
                            if (initial == null) ReviewStatus.PENDING else ReviewStatus.EDITED
                        )
                    }
                },
                modifier = Modifier.testTag("save_crf_field_button")
            ) {
                Text("Save Field")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * 09. SDTM MAPPING STUDIO SCREEN
 */
@Composable
fun SdtmMappingStudioScreen(
    workspaceData: StudyWorkspaceData?,
    pdfEngine: PdfEngine,
    onUpdateMapping: (String, SdtmMapping, String, String, String, MappingStatus, String?) -> Unit,
    onGoToUpload: () -> Unit
) {
    var filterStatus by remember { mutableStateOf<MappingStatus?>(null) }
    var editingMapping by remember { mutableStateOf<SdtmMapping?>(null) }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    val clinical = LocalClinicalColors.current

    if (workspaceData == null || workspaceData.sdtmMappings.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateIllustratedCard(
                drawableRes = R.drawable.img_onboard_studio,
                title = "No Candidate SDTM Mappings Yet",
                message = "Upload and process a clinical protocol PDF to generate candidate CDISC SDTM mappings for expert review.",
                actionLabel = "Go to Upload",
                onAction = onGoToUpload
            )
        }
        return
    }

    val filtered = remember(workspaceData.sdtmMappings, filterStatus) {
        if (filterStatus == null) workspaceData.sdtmMappings
        else workspaceData.sdtmMappings.filter { it.mappingStatusEnum == filterStatus }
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
                    text = "${workspaceData.study.protocolCode} • SDTM Mapping Studio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Candidate SDTM Mappings (${workspaceData.sdtmMappings.size})", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = clinical.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, clinical.warning.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = clinical.warning)
                        Text(
                            text = "AI-proposed candidate SDTM mappings require expert clinical data manager review and CDISC validation. Never treat candidate mappings as automatically regulatory-compliant.",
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
                    selected = filterStatus == null,
                    onClick = { filterStatus = null },
                    label = { Text("All (${workspaceData.sdtmMappings.size})") }
                )
                MappingStatus.entries.forEach { st ->
                    val count = workspaceData.sdtmMappings.count { it.mappingStatusEnum == st }
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = if (filterStatus == st) null else st },
                        label = { Text("${st.label} ($count)") }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { mapping ->
            val stColor = when (mapping.mappingStatusEnum) {
                MappingStatus.APPROVED -> clinical.approved
                MappingStatus.REJECTED -> clinical.critical
                MappingStatus.NEEDS_REVIEW -> clinical.warning
                MappingStatus.PROPOSED -> clinical.candidate
            }
            ClinicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = "${mapping.sdtmDomain}.${mapping.sdtmVariable}",
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusBadge(label = mapping.mappingStatusEnum.label, color = stColor)
                }
                Spacer(Modifier.height(8.dp))
                Text(mapping.clinicalConcept, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = mapping.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                EvidenceBox(
                    sourcePage = mapping.sourcePage,
                    sectionHeading = null,
                    excerpt = mapping.sourceExcerpt,
                    onInspectPage = { page -> previewPage = page.toInt() }
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingMapping = mapping },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Edit / Review")
                    }
                    Button(
                        onClick = {
                            onUpdateMapping(
                                workspaceData.study.id, mapping,
                                mapping.sdtmDomain, mapping.sdtmVariable, mapping.rationale,
                                MappingStatus.APPROVED, mapping.reviewerComment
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

    editingMapping?.let { mapping ->
        var domain by remember { mutableStateOf(mapping.sdtmDomain) }
        var variable by remember { mutableStateOf(mapping.sdtmVariable) }
        var rationale by remember { mutableStateOf(mapping.rationale) }
        var comment by remember { mutableStateOf(mapping.reviewerComment ?: "") }

        AlertDialog(
            onDismissRequest = { editingMapping = null },
            title = { Text("Review Candidate SDTM Mapping") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it.uppercase() },
                        label = { Text("SDTM Domain (e.g. VS, LB, DM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = variable,
                        onValueChange = { variable = it.uppercase() },
                        label = { Text("SDTM Variable (e.g. VSORRES)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rationale,
                        onValueChange = { rationale = it },
                        label = { Text("Mapping Rationale") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Reviewer Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        onUpdateMapping(
                            workspaceData.study.id, mapping, domain, variable, rationale,
                            MappingStatus.REJECTED, comment.takeIf { it.isNotBlank() }
                        )
                        editingMapping = null
                    }) {
                        Text("Reject", color = clinical.critical)
                    }
                    Button(onClick = {
                        onUpdateMapping(
                            workspaceData.study.id, mapping, domain, variable, rationale,
                            MappingStatus.APPROVED, comment.takeIf { it.isNotBlank() }
                        )
                        editingMapping = null
                    }) {
                        Text("Approve")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMapping = null }) { Text("Cancel") }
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
