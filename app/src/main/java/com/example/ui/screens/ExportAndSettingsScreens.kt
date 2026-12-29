package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExportFormat
import com.example.data.model.ExportRecord
import com.example.data.model.UserProfile
import com.example.domain.ExportEngine
import com.example.ui.components.ClinicalCard
import com.example.ui.components.EmptyStateIllustratedCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalClinicalColors
import com.example.ui.viewmodel.ExportRecordPreview
import com.example.ui.viewmodel.StudyWorkspaceData
import kotlinx.coroutines.launch
import java.io.File

/**
 * 13. EXPORT CENTRE SCREEN
 */
@Composable
fun ExportCentreScreen(
    workspaceData: StudyWorkspaceData?,
    isOnline: Boolean,
    exportEngine: ExportEngine,
    onGenerateExport: (ExportFormat, (ExportRecordPreview) -> Unit) -> Unit,
    onGoToUpload: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clinical = LocalClinicalColors.current
    var latestPreview by remember { mutableStateOf<ExportRecordPreview?>(null) }
    var pendingSavePath by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val srcPath = pendingSavePath
        pendingSavePath = null
        if (uri != null && srcPath != null) {
            scope.launch {
                exportEngine.copyExportToUri(srcPath, uri)
                    .onSuccess { statusNotice = "Saved export file to device storage." }
                    .onFailure { statusNotice = it.localizedMessage ?: "Save failed." }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OfflineBanner(isOnline = isOnline)

        if (workspaceData == null) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateIllustratedCard(
                    drawableRes = R.drawable.img_onboard_studio,
                    title = "No Active Study Selected",
                    message = "Create or select a clinical study workspace to generate CSV, Excel XLSX, Traceability PDF, and JSON exports.",
                    actionLabel = "Go to Upload",
                    onAction = onGoToUpload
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "${workspaceData.study.protocolCode} • Export Centre",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Clinical Deliverables", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Generate real downloadable files stored locally and shareable offline via Android Share Sheet or Save to Device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (statusNotice != null) {
                item {
                    ClinicalCard(borderColor = clinical.approved) {
                        Text(statusNotice!!, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            latestPreview?.let { preview ->
                item {
                    ClinicalCard(borderColor = MaterialTheme.colorScheme.primary) {
                        StatusBadge(label = "Ready to Share", color = clinical.approved)
                        Spacer(Modifier.height(6.dp))
                        Text(preview.fileName, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    pendingSavePath = preview.filePath
                                    saveDocumentLauncher.launch(preview.fileName)
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save")
                            }
                            Button(
                                onClick = {
                                    exportEngine.buildShareIntent(preview.filePath, preview.mimeType, preview.fileName)?.let {
                                        context.startActivity(it)
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }

            items(ExportFormat.entries, key = { it.name }) { format ->
                val (icon, desc) = when (format) {
                    ExportFormat.CSV -> Icons.Default.TableChart to "Comma-separated CRF fields, data types, codelists, and page evidence."
                    ExportFormat.XLSX_CRF -> Icons.Default.TableChart to "Excel workbook (.xlsx) containing the full CRF specification."
                    ExportFormat.XLSX_SDTM -> Icons.Default.AccountTree to "Excel workbook (.xlsx) listing candidate SDTM mappings with review disclaimer."
                    ExportFormat.PDF_TRACEABILITY -> Icons.Default.PictureAsPdf to "Multi-page PDF report mapping Protocol Page -> Concept -> CRF -> SDTM."
                    ExportFormat.PDF_SUMMARY -> Icons.Default.Description to "Executive study summary PDF with validation and audit overview."
                    ExportFormat.JSON -> Icons.Default.Code to "Machine-readable structured study JSON bundle including audit events."
                }
                ClinicalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(format.label, style = MaterialTheme.typography.titleMedium)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onGenerateExport(format) { generated ->
                                latestPreview = generated
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_btn_${format.name.lowercase()}")
                    ) {
                        Text("Generate ${format.extension.uppercase()}")
                    }
                }
            }

            item {
                Text("Saved Exports (${workspaceData.exports.size})", style = MaterialTheme.typography.titleLarge)
            }

            if (workspaceData.exports.isEmpty()) {
                item {
                    ClinicalCard {
                        Text(
                            text = "No exports generated for this study yet. Choose any format above to create a deliverable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(workspaceData.exports, key = { it.id }) { record ->
                    SavedExportCard(
                        record = record,
                        onSave = {
                            if (File(record.localFilePath).exists()) {
                                pendingSavePath = record.localFilePath
                                saveDocumentLauncher.launch(record.fileName)
                            } else {
                                statusNotice = "File was generated on another device. Tap Generate above to recreate it locally."
                            }
                        },
                        onShare = {
                            val intent = exportEngine.buildShareIntent(
                                record.localFilePath,
                                record.formatEnum.mimeType,
                                record.fileName
                            )
                            if (intent != null) {
                                context.startActivity(intent)
                            } else {
                                statusNotice = "Local file unavailable on this device. Tap Generate above to rebuild."
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedExportCard(
    record: ExportRecord,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val fileExists = remember(record.localFilePath) { File(record.localFilePath).exists() }
    ClinicalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.fileName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${record.formatEnum.label} • ${record.itemCount} items",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                label = if (fileExists) "Offline Ready" else "Cloud Record",
                color = if (fileExists) LocalClinicalColors.current.approved else MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSave,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
            Button(
                onClick = onShare,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share")
            }
        }
    }
}

/**
 * SETTINGS, PRIVACY POLICY, DATA SAFETY & ACCOUNT DELETION SCREEN
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndPrivacyScreen(
    profile: UserProfile?,
    userEmail: String?,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onUpdateProfile: (String, String?, String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: ((Result<Unit>) -> Unit) -> Unit
) {
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var organization by remember(profile?.organization) { mutableStateOf(profile?.organization ?: "") }
    var role by remember(profile?.role) { mutableStateOf(profile?.role ?: "Clinical Data Manager") }
    var roleExpanded by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var errorNotice by remember { mutableStateOf<String?>(null) }

    val roles = listOf("Clinical Data Manager", "Study Designer", "Principal Investigator", "Researcher")
    val clinical = LocalClinicalColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Settings & Governance", style = MaterialTheme.typography.headlineMedium)

            ClinicalCard {
                Text("Researcher Identity", style = MaterialTheme.typography.titleMedium)
                if (!userEmail.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = organization,
                    onValueChange = { organization = it },
                    label = { Text("Organization / Institution") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = roleExpanded,
                    onExpandedChange = { roleExpanded = !roleExpanded }
                ) {
                    OutlinedTextField(
                        value = role,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Research Role") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                        roles.forEach { r ->
                            DropdownMenuItem(text = { Text(r) }, onClick = { role = r; roleExpanded = false })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onUpdateProfile(displayName, organization.takeIf { it.isNotBlank() }, role) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Profile")
                }
            }

            ClinicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Midnight Navy Dark Theme", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Switch between Midnight Navy dark mode and Clinical Daylight light mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("settings_dark_theme_switch")
                    )
                }
            }

            ClinicalCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Privacy, Data Safety & Non-Medical Notice", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "TrialForge AI (SyntaxTerrors) is a clinical research documentation and study-design tool — not a medical diagnosis, triage, or treatment application. Do not upload real patient records or PHI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_privacy_dialog_button")
                ) {
                    Text("View Privacy Policy & Data Safety")
                }
            }

            if (errorNotice != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = clinical.critical.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, clinical.critical.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = errorNotice!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }

            Button(
                onClick = { showDeleteConfirmDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = clinical.critical),
                enabled = !isDeleting,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_button")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isDeleting) "Deleting Account & Study Data..." else "Delete Account & All Study Data")
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            icon = { Icon(Icons.Default.Shield, contentDescription = null, tint = clinical.critical) },
            title = { Text("Permanently Delete Account?") },
            text = {
                Text("This permanently deletes your researcher profile, all clinical studies, documents, extracted concepts, CRF fields, SDTM mappings, validation findings, audit history, and local exports.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        isDeleting = true
                        onDeleteAccount { result ->
                            isDeleting = false
                            result.onFailure {
                                errorNotice = it.localizedMessage ?: "Account deletion failed. Try signing in again before deleting."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = clinical.critical)
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Policy & Data Safety") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("TrialForge AI (SyntaxTerrors • NEST 3.0)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "1. Purpose & Non-Medical Disclaimer: TrialForge AI assists clinical data managers and researchers in designing CRF specifications and candidate SDTM mappings from study protocols. It does not diagnose, treat, or provide medical advice.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "2. Data Collected & Isolation: Google account display name, email, and user-authored clinical study metadata are stored exclusively under your authenticated user ID in Google Cloud Firestore with TLS encryption in transit.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "3. AI Processing Disclosure: Protocol PDF text (or scanned page images) is transmitted via Firebase AI Logic to Google Gemini only after explicit per-upload consent. Do not upload patient-identifiable data (PHI).",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "4. Account & Data Deletion: Use 'Delete Account & All Study Data' in Settings to erase all cloud records and local exports immediately.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Developer Publication Placeholders: Replace privacy URL (https://syntaxterrors.example.com/trialforge/privacy) and contact email (support@syntaxterrors.example.com) with live production links before Google Play Console submission.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}
