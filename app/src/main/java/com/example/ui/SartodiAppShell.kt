package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Troubleshoot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.SartodiRepository
import com.example.ui.discussion.DiscussionScreen
import com.example.ui.fault.FaultLocatorScreen
import com.example.ui.sld.SldCanvasScreen
import com.example.viewmodel.SartodiViewModel
import com.example.viewmodel.UiState
import com.google.firebase.firestore.FirebaseFirestore

private enum class SartodiTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SLD("sld_screen", R.string.nav_sld, Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    FAULT_LOCATOR("fault_locator_screen", R.string.nav_fault_locator, Icons.Filled.Troubleshoot, Icons.Outlined.Troubleshoot),
    DISCUSSION("discussion_screen", R.string.nav_discussion, Icons.Filled.Forum, Icons.Outlined.Forum)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SartodiAppShell(
    currentUserId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SartodiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SartodiViewModel(SartodiRepository(db), currentUserId)
            }
        }
    )

    val feedersState by viewModel.feedersState.collectAsStateWithLifecycle()
    val discussionsState by viewModel.discussionsState.collectAsStateWithLifecycle()
    val faultLogsState by viewModel.faultLogsState.collectAsStateWithLifecycle()
    val selectedFeederId by viewModel.selectedFeederId.collectAsStateWithLifecycle()
    val isolationSession by viewModel.isolationSession.collectAsStateWithLifecycle()
    val busCouplerClosed by viewModel.busCouplerClosed.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(SartodiTab.SLD) }
    var showAddDiscussionDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Handle Android Back button cleanly on secondary tabs
    BackHandler(enabled = currentTab != SartodiTab.SLD) {
        currentTab = SartodiTab.SLD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.substation_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.substation_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        SartodiTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.routeId}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == SartodiTab.DISCUSSION) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddDiscussionDialog = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.AddComment,
                                contentDescription = stringResource(R.string.cd_add_discussion)
                            )
                        },
                        text = { Text("मुद्दा जोडा") },
                        modifier = Modifier.testTag("fab_add_discussion")
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        SartodiTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.routeId}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        when (currentTab) {
                            SartodiTab.SLD -> {
                                when (val state = feedersState) {
                                    UiState.Loading -> LoadingPane("सरतोडी उपकेंद्राचा SLD लोड होत आहे...")
                                    is UiState.Error -> ErrorPane(state.message)
                                    is UiState.Success -> {
                                        if (state.data.isEmpty()) {
                                            LoadingPane("चार फिडरचा प्रारंभिक SLD तयार होत आहे...")
                                        } else {
                                            SldCanvasScreen(
                                                feeders = state.data,
                                                selectedFeederId = selectedFeederId,
                                                busCouplerClosed = busCouplerClosed,
                                                onToggleBusCoupler = viewModel::toggleBusCoupler,
                                                onSelectFeeder = viewModel::selectFeeder,
                                                onToggleVcb = viewModel::toggleVcb,
                                                onToggleAbSwitch = viewModel::toggleAbSwitch,
                                                onInjectOrClearFault = viewModel::injectOrClearFault,
                                                onEditTopology = viewModel::saveFeederTopology,
                                                onLaunchFaultLocator = { feeder ->
                                                    viewModel.selectFeeder(feeder.id)
                                                    currentTab = SartodiTab.FAULT_LOCATOR
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            SartodiTab.FAULT_LOCATOR -> {
                                val feeders = (feedersState as? UiState.Success)?.data.orEmpty()
                                val logs = (faultLogsState as? UiState.Success)?.data.orEmpty()
                                if (feedersState is UiState.Loading) {
                                    LoadingPane("फिडर माहिती लोड होत आहे...")
                                } else if (feedersState is UiState.Error) {
                                    ErrorPane((feedersState as UiState.Error).message)
                                } else {
                                    FaultLocatorScreen(
                                        feeders = feeders,
                                        faultLogs = logs,
                                        activeSession = isolationSession,
                                        initialFeederId = selectedFeederId,
                                        busCouplerClosed = busCouplerClosed,
                                        onToggleBusCoupler = viewModel::toggleBusCoupler,
                                        onStartSession = viewModel::startFaultIsolation,
                                        onRecordTrial = viewModel::recordSplitTrialOutcome,
                                        onClearSession = viewModel::clearIsolationSession,
                                        onSaveFaultLog = viewModel::saveFaultLogFromSession,
                                        onApplyFaultAreaToSld = { feeder, analysis ->
                                            viewModel.applyFaultCurrentAnalysisToSld(feeder, analysis)
                                            currentTab = SartodiTab.SLD
                                        },
                                        onSaveImpedanceLog = viewModel::saveFaultCurrentAnalysisLog,
                                        onRestoreLog = viewModel::restoreFaultLog,
                                        onDeleteLog = viewModel::deleteFaultLog
                                    )
                                }
                            }

                            SartodiTab.DISCUSSION -> {
                                when (val state = discussionsState) {
                                    UiState.Loading -> LoadingPane("विचार विनिमय नोंदी लोड होत आहेत...")
                                    is UiState.Error -> ErrorPane(state.message)
                                    is UiState.Success -> {
                                        DiscussionScreen(
                                            discussions = state.data,
                                            showAddDialog = showAddDiscussionDialog,
                                            onDismissAddDialog = { showAddDiscussionDialog = false },
                                            onOpenAddDialog = { showAddDiscussionDialog = true },
                                            onAddDiscussion = viewModel::addDiscussion,
                                            onToggleResolved = viewModel::toggleDiscussionResolved,
                                            onUpvote = viewModel::upvoteDiscussion,
                                            onDelete = viewModel::deleteDiscussion
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingPane(label: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorPane(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "डेटा लोड करताना अडचण आली",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
