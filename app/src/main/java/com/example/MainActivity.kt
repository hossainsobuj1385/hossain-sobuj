package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppConfig
import com.example.core.configureAppCheck
import com.example.data.AppLanguage
import com.example.data.AppRepository
import com.example.data.PreferencesStore
import com.example.data.UserPrefs
import com.example.data.signOutUser
import com.example.ui.AiViewModel
import com.example.ui.MainViewModel
import com.example.ui.components.CommentsSheet
import com.example.ui.components.ProfileSheet
import com.example.ui.components.ThemeLanguageSheet
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LearningScreen
import com.example.ui.screens.ResourcesHubScreen
import com.example.ui.theme.HossainSobujTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsStore = remember { PreferencesStore(context.applicationContext) }
            val prefs by prefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())

            HossainSobujTheme(
                colorTheme = prefs.colorTheme,
                darkTheme = prefs.darkMode
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(prefsStore = prefsStore, prefs = prefs)
                }
            }
        }
    }
}

@Composable
private fun AppRoot(prefsStore: PreferencesStore, prefs: UserPrefs) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedShell(uid = uid, prefsStore = prefsStore, prefs = prefs)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(uid: String, prefsStore: PreferencesStore, prefs: UserPrefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val repository = remember(uid) { AppRepository(context.applicationContext) }
    val mainVm: MainViewModel = viewModel(
        key = uid,
        factory = MainViewModel.provideFactory(repository, prefsStore)
    )
    val aiVm: AiViewModel = viewModel(
        key = "ai_$uid",
        factory = AiViewModel.provideFactory()
    )

    val state by mainVm.uiState.collectAsStateWithLifecycle()
    val bookmarks by mainVm.bookmarks.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Home,1=Learn,2=Hub,3=AI,4=Admin
    var learnSubTab by remember { mutableIntStateOf(0) }
    var hubSubTab by remember { mutableIntStateOf(0) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }

    val isBn = prefs.language == AppLanguage.BN

    // Return to Home on system back from secondary tabs
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    // Periodic 30-minute idle auto-exit while Admin tab is open
    LaunchedEffect(selectedTab) {
        if (selectedTab == 4 && state.staffContext.isStaff) {
            while (selectedTab == 4) {
                kotlinx.coroutines.delay(60_000L)
                if (mainVm.isAdminSessionExpired()) {
                    mainVm.showToast("৩০ মিনিট নিষ্ক্রিয় থাকায় অ্যাডমিন সেশন শেষ হয়েছে।")
                    mainVm.touchAdminActivity()
                    selectedTab = 0
                    break
                }
            }
        }
    }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainVm.clearToast()
        }
    }

    val navItems = listOf(
        Triple(0, if (isBn) "হোম" else "Home", Icons.Default.Home),
        Triple(1, if (isBn) "শেখা" else "Learn", Icons.Default.MenuBook),
        Triple(2, if (isBn) "রিসোর্স" else "Hub", Icons.Default.WorkOutline),
        Triple(3, if (isBn) "AI সহায়ক" else "AI Studio", Icons.Default.AutoAwesome)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = AppConfig.APP_NAME,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    actions = {
                        // 3 Exact Header Actions per spec: [Language/Theme] [Login/Profile] [Admin Panel]
                        IconButton(
                            onClick = { showThemeSheet = true },
                            modifier = Modifier.testTag("header_theme_lang_btn")
                        ) {
                            Icon(Icons.Default.Language, contentDescription = "Language and theme")
                        }
                        IconButton(
                            onClick = { showProfileSheet = true },
                            modifier = Modifier.testTag("header_profile_btn")
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Profile")
                        }
                        IconButton(
                            onClick = {
                                if (mainVm.isAdminSessionExpired()) mainVm.touchAdminActivity()
                                selectedTab = 4
                            },
                            modifier = Modifier.testTag("header_admin_btn")
                        ) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin panel",
                                tint = if (selectedTab == 4) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (idx, label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_$idx")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { (idx, label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_rail_$idx")
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (state.isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                state = state,
                                language = prefs.language,
                                onSearchChange = mainVm::updateSearchQuery,
                                onNavigate = { tab, sub ->
                                    if (tab == 1) learnSubTab = sub
                                    if (tab == 2) hubSubTab = sub
                                    selectedTab = tab
                                },
                                onAdClick = { adId, _ -> mainVm.recordStat(adId, "clicks") }
                            )
                            1 -> LearningScreen(
                                state = state,
                                initialSectionIndex = learnSubTab,
                                bookmarks = bookmarks,
                                onToggleBookmark = mainVm::toggleBookmark,
                                onOpenComments = mainVm::openComments,
                                onSubmitReport = mainVm::submitReport,
                                onRecordStat = mainVm::recordStat
                            )
                            2 -> ResourcesHubScreen(
                                state = state,
                                initialSubTab = hubSubTab,
                                bookmarks = bookmarks,
                                onToggleBookmark = mainVm::toggleBookmark,
                                onOpenComments = mainVm::openComments,
                                onSubmitReport = mainVm::submitReport,
                                onRecordStat = mainVm::recordStat,
                                onShowToast = mainVm::showToast
                            )
                            3 -> AiStudioScreen(aiViewModel = aiVm)
                            4 -> AdminScreen(
                                state = state,
                                viewModel = mainVm,
                                onBackHome = { selectedTab = 0 }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThemeSheet) {
        ThemeLanguageSheet(
            prefs = prefs,
            onDismiss = { showThemeSheet = false },
            onLanguageChange = mainVm::setLanguage,
            onDarkModeChange = mainVm::setDarkMode,
            onThemeChange = mainVm::setColorTheme
        )
    }

    if (showProfileSheet) {
        ProfileSheet(
            profile = state.userProfile,
            staffContext = state.staffContext,
            onDismiss = { showProfileSheet = false },
            onOpenAdmin = { selectedTab = 4 },
            onSignOut = {
                signOutUser(credentialManager, scope)
            }
        )
    }

    state.activeCommentItemId?.let { itemId ->
        CommentsSheet(
            title = state.activeCommentTitle.ifBlank { itemId },
            comments = state.activeComments,
            isLoading = state.isCommentsLoading,
            commentsEnabled = state.settings.commentsEnabled,
            onDismiss = mainVm::closeComments,
            onSubmit = { text -> mainVm.submitComment(itemId, state.activeCommentItemType, text) }
        )
    }
}
