package com.example

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.CryoBagViewModel
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.DocsReviewScreen
import com.example.ui.screens.EngineScreen
import com.example.ui.screens.ForgeScreen
import com.example.ui.screens.sharePlainText
import com.example.ui.theme.CryoBagTheme
import com.example.ui.theme.CyanContainer

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    ENGINE("engine", "Engine", Icons.Rounded.Sensors, Icons.Outlined.Sensors),
    FORGE("forge", "Forge", Icons.Rounded.Code, Icons.Outlined.Code),
    DOCS("docs", "Docs", Icons.Rounded.Description, Icons.Outlined.Description),
    ANALYZE("analyze", "Analyze", Icons.Rounded.Analytics, Icons.Outlined.Analytics)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            CryoBagTheme {
                CryoBagApp()
            }
        }
    }
}

@Composable
fun CryoBagApp(vm: CryoBagViewModel = viewModel()) {
    val context = LocalContext.current
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val activeProfile by vm.activeProfile.collectAsStateWithLifecycle()
    val repoFiles by vm.repoFiles.collectAsStateWithLifecycle()
    val docReviews by vm.docReviews.collectAsStateWithLifecycle()
    val docAuditState by vm.docAuditState.collectAsStateWithLifecycle()
    val reports by vm.reports.collectAsStateWithLifecycle()
    val testSignals by vm.testSignals.collectAsStateWithLifecycle()
    val analysisState by vm.analysisState.collectAsStateWithLifecycle()
    val logDraft by vm.logDraft.collectAsStateWithLifecycle()
    val logSourceLabel by vm.logSourceLabel.collectAsStateWithLifecycle()
    val selectedInputType by vm.selectedInputType.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.ENGINE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            vm.clearBanner()
        }
    }

    val zipExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) vm.exportRepoZip(context, uri)
    }

    val logImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            vm.importLogFromUri(context, uri, queryDisplayName(context, uri))
        }
    }

    val launchZipExport: () -> Unit = {
        val slug = (activeProfile?.name ?: "windhawk").lowercase()
            .replace(Regex("[^a-z0-9]+"), "-").trim('-')
        zipExportLauncher.launch("cryobag-windhawk-$slug.zip")
    }

    val launchLogImport: () -> Unit = {
        logImportLauncher.launch(arrayOf("text/*", "application/json", "application/xml", "*/*"))
    }

    BackHandler(enabled = currentTab != AppTab.ENGINE) {
        currentTab = AppTab.ENGINE
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .fillMaxHeight()
                    ) {
                        val totalDocCount = repoFiles.count { it.isDoc }
                        when (currentTab) {
                            AppTab.ENGINE -> EngineScreen(
                                profiles = profiles,
                                activeProfile = activeProfile,
                                docReviews = docReviews,
                                totalDocCount = totalDocCount,
                                repoFileCount = repoFiles.size,
                                testSignals = testSignals,
                                onUpdateSignals = vm::updateTestSignals,
                                onSelectProfile = vm::selectProfile,
                                onCreateProfile = vm::createProfile,
                                onNavigateForge = { currentTab = AppTab.FORGE },
                                onNavigateDocs = { currentTab = AppTab.DOCS },
                                onNavigateAnalyze = { currentTab = AppTab.ANALYZE },
                                onExportZip = launchZipExport
                            )

                            AppTab.FORGE -> ForgeScreen(
                                activeProfile = activeProfile,
                                profileCount = profiles.size,
                                repoFiles = repoFiles,
                                onUpdateProfile = vm::updateActiveProfile,
                                onDeleteActiveProfile = vm::deleteActiveProfile,
                                onAddProtected = vm::addProcessToProtected,
                                onRemoveProtected = vm::removeProcessFromProtected,
                                onAddWatch = vm::addProcessToWatchlist,
                                onRemoveWatch = vm::removeProcessFromWatchlist,
                                onExportZip = launchZipExport,
                                onShowMessage = vm::emitBanner
                            )

                            AppTab.DOCS -> DocsReviewScreen(
                                repoFiles = repoFiles,
                                docReviews = docReviews,
                                docAuditState = docAuditState,
                                onSaveDocReview = vm::saveDocReview,
                                onAuditDoc = vm::auditDoc,
                                onClearAudit = vm::clearDocAudit,
                                onShareReviewSummary = {
                                    sharePlainText(context, "CryoBag Doc Review Summary", vm.buildReviewSummaryText())
                                },
                                onExportZip = launchZipExport,
                                onShowMessage = vm::emitBanner
                            )

                            AppTab.ANALYZE -> AnalyzeScreen(
                                logDraft = logDraft,
                                sourceLabel = logSourceLabel,
                                selectedInputType = selectedInputType,
                                analysisState = analysisState,
                                reports = reports,
                                activeProfileName = activeProfile?.name ?: "Profile",
                                onDraftChange = vm::updateLogDraft,
                                onSourceLabelChange = vm::updateLogSourceLabel,
                                onSelectInputType = vm::selectInputType,
                                onImportLogFile = launchLogImport,
                                onRunAnalysis = vm::runAiAnalysis,
                                onApplyReport = vm::applyReportToActiveProfile,
                                onOpenReport = vm::openSavedReport,
                                onDeleteReport = vm::deleteReport,
                                onClearResult = vm::clearAnalysisView,
                                onShowMessage = vm::emitBanner
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
