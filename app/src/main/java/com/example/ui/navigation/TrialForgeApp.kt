package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.NetworkMonitor
import com.example.core.UserPreferences
import com.example.data.repository.StudyRepository
import com.example.domain.ExportEngine
import com.example.domain.GeminiProtocolExtractor
import com.example.domain.PdfEngine
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.TrialForgeBackdrop
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CrfBuilderScreen
import com.example.ui.screens.ExportCentreScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.HumanReviewScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrivacyPolicyDialog
import com.example.ui.screens.ProtocolIntelligenceScreen
import com.example.ui.screens.ProtocolUploadScreen
import com.example.ui.screens.SdtmMappingStudioScreen
import com.example.ui.screens.SettingsAndPrivacyScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudyWorkspaceScreen
import com.example.ui.screens.TraceabilityEngineScreen
import com.example.ui.screens.ValidationCentreScreen
import com.example.ui.theme.TrialForgeTheme
import com.example.ui.viewmodel.TrialForgeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object WorkspaceRoute
@Serializable data object UploadRoute
@Serializable data object IntelligenceRoute
@Serializable data object CrfRoute
@Serializable data object SdtmRoute
@Serializable data object TraceabilityRoute
@Serializable data object ValidationRoute
@Serializable data object ReviewRoute
@Serializable data object ExportsRoute
@Serializable data object SettingsRoute

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector
)

@Composable
fun TrialForgeApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val userPreferences = remember(appContext) { UserPreferences(appContext) }
    val isDarkTheme by userPreferences.darkThemeEnabled.collectAsStateWithLifecycle(initialValue = true)
    val onboardingCompleted by userPreferences.onboardingCompleted.collectAsStateWithLifecycle(initialValue = false)
    // A public CI build may not contain google-services.json. Never access Firebase.auth
    // unless the default FirebaseApp was successfully configured.
    val firebaseConfigured = remember(appContext) {
        com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty()
    }

    var showSplash by remember { mutableStateOf(true) }
    var showPrivacyFromAuth by remember { mutableStateOf(false) }

    TrialForgeTheme(darkTheme = isDarkTheme) {
        if (!firebaseConfigured) {
            FirebaseSetupScreen()
        } else {
            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            when {
            showSplash -> {
                SplashScreen(onSplashFinished = { showSplash = false })
            }
            !onboardingCompleted -> {
                OnboardingScreen(
                    onFinishOnboarding = {
                        scope.launch { userPreferences.setOnboardingCompleted(true) }
                    }
                )
            }
            currentUser == null -> {
                AuthScreen(
                    onAuthSuccess = { /* Reactive authStateFlow transitions automatically */ },
                    onOpenPrivacyPolicy = { showPrivacyFromAuth = true }
                )
                if (showPrivacyFromAuth) {
                    PrivacyPolicyDialog(onDismiss = { showPrivacyFromAuth = false })
                }
            }
            else -> {
                val signedInUser = currentUser!!
                key(signedInUser.uid) {
                    AuthenticatedTrialForgeShell(
                        userId = signedInUser.uid,
                        userEmail = signedInUser.email,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { enabled ->
                            scope.launch { userPreferences.setDarkThemeEnabled(enabled) }
                        }
                    )
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedTrialForgeShell(
    userId: String,
    userEmail: String?,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val repository = remember(appContext) { StudyRepository(appContext) }
    val pdfEngine = remember(appContext) { PdfEngine(appContext) }
    val extractor = remember { GeminiProtocolExtractor() }
    val exportEngine = remember(appContext) { ExportEngine(appContext) }
    val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TrialForgeViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                TrialForgeViewModel(
                    currentUserId = userId,
                    repository = repository,
                    pdfEngine = pdfEngine,
                    extractor = extractor,
                    exportEngine = exportEngine,
                    networkMonitor = networkMonitor
                )
            }
        }
    )

    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val studiesState by viewModel.studiesState.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val processingState by viewModel.processingState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val topLevelDestinations = remember {
        listOf(
            TopLevelDestination(HomeRoute, "Home", Icons.Default.Home),
            TopLevelDestination(WorkspaceRoute, "Studies", Icons.Default.FolderOpen),
            TopLevelDestination(UploadRoute, "Upload", Icons.Default.UploadFile),
            TopLevelDestination(CrfRoute, "CRF", Icons.AutoMirrored.Filled.Assignment),
            TopLevelDestination(ReviewRoute, "Review", Icons.Default.RateReview)
        )
    }

    val secondaryTitle = when {
        currentDestination?.hasRoute<IntelligenceRoute>() == true -> "Protocol Intelligence"
        currentDestination?.hasRoute<SdtmRoute>() == true -> "SDTM Mapping Studio"
        currentDestination?.hasRoute<TraceabilityRoute>() == true -> "Traceability Engine"
        currentDestination?.hasRoute<ValidationRoute>() == true -> "Validation Centre"
        currentDestination?.hasRoute<ExportsRoute>() == true -> "Export Centre"
        currentDestination?.hasRoute<SettingsRoute>() == true -> "Settings & Privacy"
        else -> null
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeWorkspaceData = (workspaceState as? com.example.data.model.UiState.Success)?.data

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (secondaryTitle != null) {
                    TopAppBar(
                        title = {
                            Text(
                                text = secondaryTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Navigate back"
                                )
                            }
                        },
                        actions = {
                            if (currentDestination?.hasRoute<SettingsRoute>() != true) {
                                IconButton(onClick = { navController.navigate(SettingsRoute) }) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        )
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            TrialForgeBackdrop(modifier = Modifier.padding(innerPadding)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                            NavigationRailItem(
                                selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                                onClick = { navController.navigate(SettingsRoute) },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute
                        ) {
                            composable<HomeRoute> {
                                HomeDashboardScreen(
                                    profile = profile,
                                    studiesState = studiesState,
                                    workspaceState = workspaceState,
                                    metrics = metrics,
                                    isOnline = isOnline,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = { onToggleTheme(!isDarkTheme) },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onCreateStudy = { title, code, phase, area, desc ->
                                        viewModel.createStudy(title, code, phase, area, desc)
                                    },
                                    onSelectStudy = viewModel::selectStudy,
                                    onNavigateToWorkspace = { navigateTopLevel(WorkspaceRoute) },
                                    onNavigateToUpload = { navigateTopLevel(UploadRoute) },
                                    onNavigateToIntelligence = { navController.navigate(IntelligenceRoute) },
                                    onNavigateToCrf = { navigateTopLevel(CrfRoute) },
                                    onNavigateToSdtm = { navController.navigate(SdtmRoute) },
                                    onNavigateToTraceability = { navController.navigate(TraceabilityRoute) },
                                    onNavigateToValidation = { navController.navigate(ValidationRoute) },
                                    onNavigateToReview = { navigateTopLevel(ReviewRoute) },
                                    onNavigateToExports = { navController.navigate(ExportsRoute) }
                                )
                            }

                            composable<WorkspaceRoute> {
                                StudyWorkspaceScreen(
                                    studiesState = studiesState,
                                    workspaceState = workspaceState,
                                    onSelectStudy = viewModel::selectStudy,
                                    onCreateStudy = { title, code, phase, area, desc ->
                                        viewModel.createStudy(title, code, phase, area, desc)
                                    },
                                    onUpdateStudy = viewModel::updateStudy,
                                    onDeleteStudy = { id -> viewModel.deleteStudy(id) },
                                    onNavigateToUpload = { navigateTopLevel(UploadRoute) },
                                    onNavigateToIntelligence = { navController.navigate(IntelligenceRoute) },
                                    onNavigateToTraceability = { navController.navigate(TraceabilityRoute) },
                                    onNavigateToValidation = { navController.navigate(ValidationRoute) },
                                    onNavigateToReview = { navigateTopLevel(ReviewRoute) },
                                    onNavigateToExports = { navController.navigate(ExportsRoute) }
                                )
                            }

                            composable<UploadRoute> {
                                ProtocolUploadScreen(
                                    workspaceData = activeWorkspaceData,
                                    processingState = processingState,
                                    isOnline = isOnline,
                                    pdfEngine = pdfEngine,
                                    onUploadWithConsent = { studyId, uri ->
                                        viewModel.uploadAndExtractProtocol(studyId, uri, consentGranted = true)
                                    },
                                    onCancelProcessing = viewModel::cancelUploadOrExtraction,
                                    onRetryDocument = viewModel::retryLocalDocumentExtraction,
                                    onDeleteDocument = viewModel::deleteDocument,
                                    onDismissProcessingResult = viewModel::resetProcessingState,
                                    onGoToStudyWorkspace = { navigateTopLevel(WorkspaceRoute) },
                                    onGoToIntelligence = { navController.navigate(IntelligenceRoute) }
                                )
                            }

                            composable<IntelligenceRoute> {
                                ProtocolIntelligenceScreen(
                                    workspaceData = activeWorkspaceData,
                                    pdfEngine = pdfEngine,
                                    onReviewConcept = viewModel::reviewConcept,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<CrfRoute> {
                                CrfBuilderScreen(
                                    workspaceData = activeWorkspaceData,
                                    pdfEngine = pdfEngine,
                                    onAddCrfField = viewModel::addCrfField,
                                    onUpdateCrfField = viewModel::updateCrfField,
                                    onDeleteCrfField = viewModel::deleteCrfField,
                                    onGoToExports = { navController.navigate(ExportsRoute) },
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<SdtmRoute> {
                                SdtmMappingStudioScreen(
                                    workspaceData = activeWorkspaceData,
                                    pdfEngine = pdfEngine,
                                    onUpdateMapping = viewModel::updateSdtmMapping,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<TraceabilityRoute> {
                                TraceabilityEngineScreen(
                                    workspaceData = activeWorkspaceData,
                                    pdfEngine = pdfEngine,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<ValidationRoute> {
                                ValidationCentreScreen(
                                    workspaceData = activeWorkspaceData,
                                    onRunValidation = viewModel::runDeterministicValidationNow,
                                    onResolveIssue = viewModel::resolveValidationIssue,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) },
                                    onGoToIntelligence = { navController.navigate(IntelligenceRoute) },
                                    onGoToCrf = { navigateTopLevel(CrfRoute) },
                                    onGoToReview = { navigateTopLevel(ReviewRoute) }
                                )
                            }

                            composable<ReviewRoute> {
                                HumanReviewScreen(
                                    workspaceData = activeWorkspaceData,
                                    pdfEngine = pdfEngine,
                                    onReviewConcept = viewModel::reviewConcept,
                                    onUpdateCrfField = viewModel::updateCrfField,
                                    onUpdateSdtmMapping = viewModel::updateSdtmMapping,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<ExportsRoute> {
                                ExportCentreScreen(
                                    workspaceData = activeWorkspaceData,
                                    isOnline = isOnline,
                                    exportEngine = exportEngine,
                                    onGenerateExport = viewModel::generateExport,
                                    onGoToUpload = { navigateTopLevel(UploadRoute) }
                                )
                            }

                            composable<SettingsRoute> {
                                SettingsAndPrivacyScreen(
                                    profile = profile,
                                    userEmail = userEmail,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleTheme,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onSignOut = {
                                        signOut(credentialManager, scope)
                                    },
                                    onDeleteAccount = { onResult ->
                                        viewModel.deleteAccountAndAllData(appContext, credentialManager, onResult)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
