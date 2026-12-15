package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AiQuestionGenerator
import com.example.data.PaperRepository
import com.example.data.PreferencesRepository
import com.example.data.QuestionBankRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.model.ExamMode
import com.example.model.SyllabusCatalog
import com.example.ui.AuthScreen
import com.example.ui.GeneratorScreen
import com.example.ui.HomeDashboardScreen
import com.example.ui.PaperPreviewScreen
import com.example.ui.QuestionBankScreen
import com.example.ui.SettingsScreen
import com.example.ui.theme.ProshnoMakerTheme
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_GENERATOR = "generator"
const val ROUTE_BANK = "question_bank"
const val ROUTE_PREVIEW = "paper_preview"
const val ROUTE_SETTINGS = "settings"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    NavTab(ROUTE_DASHBOARD, "হোম", Icons.Rounded.Home, Icons.Outlined.Home, "nav_dashboard"),
    NavTab(ROUTE_GENERATOR, "প্রশ্ন তৈরি", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_generator"),
    NavTab(ROUTE_BANK, "প্রশ্ন ব্যাংক", Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, "nav_bank"),
    NavTab(ROUTE_SETTINGS, "ডিজাইন", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        ProshnoMakerTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedApp(
                currentUserId = uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedApp(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    bankRepository = QuestionBankRepository(db),
                    paperRepository = PaperRepository(db),
                    prefsRepository = PreferencesRepository(db),
                    aiGenerator = AiQuestionGenerator(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val bankState by viewModel.questionBankState.collectAsStateWithLifecycle()
    val papersState by viewModel.papersState.collectAsStateWithLifecycle()
    val activePaper by viewModel.activePaper.collectAsStateWithLifecycle()
    val pdfConfig by viewModel.pdfConfig.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val poolQuestions by viewModel.poolQuestions.collectAsStateWithLifecycle()
    val selectedPoolIds by viewModel.selectedPoolIds.collectAsStateWithLifecycle()
    val selectedBankIds by viewModel.selectedBankIds.collectAsStateWithLifecycle()
    val importPreview by viewModel.importPreviewQuestions.collectAsStateWithLifecycle()
    val isParsingFile by viewModel.isParsingFile.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var genInitialMode by remember { mutableStateOf(ExamMode.CLASS) }
    var genInitialClassOrExam by remember { mutableStateOf(SyllabusCatalog.classesList[7]) }
    var genInitialPickMode by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    ProshnoMakerTheme(
        themeKey = preferences.themeOption(),
        darkModePreference = preferences.darkModeOption(),
        fontOption = preferences.fontOption()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp
            val showChrome = currentRoute != ROUTE_PREVIEW

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (showChrome) {
                        val titleText = when (currentRoute) {
                            ROUTE_DASHBOARD -> "প্রশ্নমেকার"
                            ROUTE_GENERATOR -> "প্রশ্নপত্র স্টুডিও"
                            ROUTE_BANK -> "নিজস্ব প্রশ্ন ব্যাংক"
                            ROUTE_SETTINGS -> "ডিজাইন, ফন্ট ও থিম"
                            else -> "প্রশ্নমেকার"
                        }
                        TopAppBar(title = { Text(titleText) })
                    }
                },
                bottomBar = {
                    if (showChrome && !useNavRail) {
                        NavigationBar {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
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
                    if (showChrome && useNavRail) {
                        NavigationRail {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                HomeDashboardScreen(
                                    preferences = preferences,
                                    papersState = papersState,
                                    bankState = bankState,
                                    onQuickStartGenerator = { mode, target, pickMode ->
                                        genInitialMode = mode
                                        genInitialClassOrExam = target
                                        genInitialPickMode = pickMode
                                        navController.navigate(ROUTE_GENERATOR) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenBank = {
                                        navController.navigate(ROUTE_BANK) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenPaperPreview = { paper ->
                                        viewModel.setActivePaper(paper)
                                        navController.navigate(ROUTE_PREVIEW)
                                    },
                                    onDeletePaper = viewModel::deleteSavedPaper
                                )
                            }

                            composable(ROUTE_GENERATOR) {
                                GeneratorScreen(
                                    initialMode = genInitialMode,
                                    initialClassOrExam = genInitialClassOrExam,
                                    initialPickMode = genInitialPickMode,
                                    generationState = generationState,
                                    poolQuestions = poolQuestions,
                                    selectedPoolIds = selectedPoolIds,
                                    bankState = bankState,
                                    selectedBankIds = selectedBankIds,
                                    onGenerateOneClick = { req ->
                                        viewModel.generateOneClickPaper(req) {
                                            navController.navigate(ROUTE_PREVIEW)
                                        }
                                    },
                                    onGeneratePool = viewModel::generatePoolForManualPick,
                                    onTogglePoolId = viewModel::togglePoolSelection,
                                    onToggleBankId = viewModel::toggleBankSelection,
                                    onBuildFromPicked = { title, mode, target, sub, topic, dur, optCount, lblStyle ->
                                        viewModel.buildPaperFromPickedQuestions(
                                            title = title,
                                            examMode = mode,
                                            classOrExam = target,
                                            subject = sub,
                                            topicSummary = topic,
                                            examDuration = dur,
                                            mcqOptionCount = optCount,
                                            optionLabelStyle = lblStyle
                                        ) {
                                            navController.navigate(ROUTE_PREVIEW)
                                        }
                                    },
                                    onResetGenerationState = viewModel::resetGenerationState
                                )
                            }

                            composable(ROUTE_BANK) {
                                QuestionBankScreen(
                                    bankState = bankState,
                                    importPreviewQuestions = importPreview,
                                    isParsingFile = isParsingFile,
                                    onSaveQuestion = viewModel::saveQuestionToBank,
                                    onDeleteQuestion = viewModel::deleteBankQuestion,
                                    onParseUploadedFile = { uri, name, mode, cls, sub, useAi ->
                                        viewModel.parseUploadedFile(
                                            context = context,
                                            uri = uri,
                                            fileName = name,
                                            examMode = mode,
                                            classOrExam = cls,
                                            subject = sub,
                                            useAiSmartParse = useAi
                                        )
                                    },
                                    onConfirmImport = viewModel::confirmImportToBank,
                                    onClearImportPreview = viewModel::clearImportPreview
                                )
                            }

                            composable(ROUTE_PREVIEW) {
                                PaperPreviewScreen(
                                    paper = activePaper,
                                    pdfConfig = pdfConfig,
                                    onBack = { navController.popBackStack() },
                                    onUpdatePdfConfig = viewModel::updatePdfConfig,
                                    onApplyJob2ColPreset = viewModel::applyJobPortrait2ColPreset,
                                    onApplyA4LandscapePreset = viewModel::applyA4LandscapePreset,
                                    onSelectFont = viewModel::updateFontQuick,
                                    onUpdateTitleDuration = viewModel::updateActivePaperTitle,
                                    onRemoveQuestion = viewModel::removeQuestionFromActivePaper,
                                    onSaveQuestionToBank = viewModel::savePaperQuestionToBank,
                                    onSavePaperToCloud = viewModel::saveActivePaperToCloud,
                                    onShowMessage = viewModel::showMessage
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    preferences = preferences,
                                    userEmail = userEmail,
                                    onSavePreferences = viewModel::savePreferences,
                                    onUpdateFontQuick = viewModel::updateFontQuick,
                                    onUpdateThemeQuick = viewModel::updateThemeQuick,
                                    onPickLogoUri = { uri -> viewModel.saveInstitutionLogoFromPicker(context, uri) },
                                    onRemoveLogo = viewModel::removeInstitutionLogo,
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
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
