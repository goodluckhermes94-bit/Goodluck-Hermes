package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutFromGoogle
import com.example.core.AppLang
import com.example.core.stringsFor
import com.example.data.KikobaRepository
import com.example.data.UiState
import com.example.ui.KikobaViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ContributionsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoansScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.KikobaTheme
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            KikobaTheme {
                KikobaRootApp()
            }
        }
    }
}

private enum class KikobaTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD(Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    MEMBERS(Icons.Rounded.Groups, Icons.Outlined.Groups),
    CONTRIBUTIONS(Icons.Rounded.Savings, Icons.Outlined.Savings),
    LOANS(Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance),
    MORE(Icons.Rounded.Assessment, Icons.Outlined.Assessment),
}

@Composable
private fun KikobaRootApp() {
    val context = LocalContext.current
    var isInitialized by remember { mutableStateOf(false) }
    var prefs by remember { mutableStateOf<android.content.SharedPreferences?>(null) }
    var authLang by remember { mutableStateOf(AppLang.EN) }
    var currentUser by remember { mutableStateOf<com.google.firebase.auth.FirebaseUser?>(null) }

    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        val loadedPrefs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            context.applicationContext.getSharedPreferences("kikoba_prefs", Context.MODE_PRIVATE)
        }
        val savedLang = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (loadedPrefs.getString("lang", "EN") == "SW") AppLang.SW else AppLang.EN
        }
        prefs = loadedPrefs
        authLang = savedLang
        currentUser = Firebase.auth.currentUser
        isInitialized = true
    }

    DisposableEffect(isInitialized) {
        if (!isInitialized) return@DisposableEffect onDispose { }
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (!isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Navy950),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Emerald100)
        }
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = authLang,
            onLanguageChange = { lang ->
                authLang = lang
                prefs?.edit()?.putString("lang", lang.name)?.apply()
            },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedKikobaShell(
                currentUserId = uid,
                initialLang = authLang,
                onPersistLang = { lang ->
                    authLang = lang
                    prefs?.edit()?.putString("lang", lang.name)?.apply()
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedKikobaShell(
    currentUserId: String,
    initialLang: AppLang,
    onPersistLang: (AppLang) -> Unit,
) {
    val vm: KikobaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                KikobaViewModel(KikobaRepository(db), currentUserId, initialLang)
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val config by vm.groupConfig.collectAsStateWithLifecycle()
    val summary by vm.groupSummary.collectAsStateWithLifecycle()
    val members by vm.membersState.collectAsStateWithLifecycle()
    val contributions by vm.contributions.collectAsStateWithLifecycle()
    val fines by vm.fines.collectAsStateWithLifecycle()
    val loans by vm.loans.collectAsStateWithLifecycle()
    val repayments by vm.repayments.collectAsStateWithLifecycle()
    val peerLoans by vm.peerLoans.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val selectedCycle by vm.selectedCycle.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()

    val strings = stringsFor(language)
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(KikobaTab.DASHBOARD) }
    var contribInitialTab by remember { mutableIntStateOf(0) }
    var moreInitialTab by remember { mutableIntStateOf(0) }

    BackHandler(enabled = activeTab != KikobaTab.DASHBOARD) {
        activeTab = KikobaTab.DASHBOARD
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(language) {
        onPersistLang(language)
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize().background(Navy950), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Emerald100)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(pState.message, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.retryBootstrap() }) { Text("Retry") }
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            val tabLabels = mapOf(
                KikobaTab.DASHBOARD to strings.navDashboard,
                KikobaTab.MEMBERS to strings.navMembers,
                KikobaTab.CONTRIBUTIONS to strings.navContributions,
                KikobaTab.LOANS to strings.navLoans,
                KikobaTab.MORE to strings.navMore,
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 680.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                KikobaTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (tab == KikobaTab.CONTRIBUTIONS) contribInitialTab = 0
                                            if (tab == KikobaTab.MORE) moreInitialTab = 0
                                            activeTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabels[tab],
                                            )
                                        },
                                        label = { Text(tabLabels[tab] ?: "", maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Emerald700,
                                            selectedTextColor = Navy900,
                                            indicatorColor = Emerald100,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                KikobaTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (tab == KikobaTab.CONTRIBUTIONS) contribInitialTab = 0
                                            if (tab == KikobaTab.MORE) moreInitialTab = 0
                                            activeTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabels[tab],
                                            )
                                        },
                                        label = { Text(tabLabels[tab] ?: "", maxLines = 1) },
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                                when (activeTab) {
                                    KikobaTab.DASHBOARD -> DashboardScreen(
                                        profile = profile,
                                        config = config,
                                        summary = summary,
                                        members = members,
                                        contributions = contributions,
                                        transactions = transactions,
                                        notificationCount = notifications.size,
                                        strings = strings,
                                        onToggleLang = {
                                            vm.toggleLanguage(if (language == AppLang.EN) AppLang.SW else AppLang.EN)
                                        },
                                        onOpenNotifications = {
                                            moreInitialTab = 1
                                            activeTab = KikobaTab.MORE
                                        },
                                        onSeedMembers = { vm.seedFoundingMembers() },
                                        onNavigateToContributions = {
                                            contribInitialTab = 0
                                            activeTab = KikobaTab.CONTRIBUTIONS
                                        },
                                        onNavigateToLoans = { activeTab = KikobaTab.LOANS },
                                        onNavigateToFines = {
                                            contribInitialTab = 1
                                            activeTab = KikobaTab.CONTRIBUTIONS
                                        },
                                        onSendReminder = { vm.sendSundayReminder() },
                                    )
                                    KikobaTab.MEMBERS -> MembersScreen(
                                        isAdmin = profile.isAdminRole,
                                        summary = summary,
                                        members = members,
                                        contributions = contributions,
                                        fines = fines,
                                        loans = loans,
                                        currentCycleWeek = selectedCycle.cycleWeek,
                                        strings = strings,
                                        onAddMember = vm::addMember,
                                        onUpdateMember = vm::updateMember,
                                        onExportFeedback = vm::notifyMessage,
                                    )
                                    KikobaTab.CONTRIBUTIONS -> ContributionsScreen(
                                        isAdmin = profile.isAdminRole,
                                        initialTab = contribInitialTab,
                                        config = config,
                                        recentCycles = vm.recentCycles,
                                        selectedCycle = selectedCycle,
                                        members = members,
                                        contributions = contributions,
                                        fines = fines,
                                        strings = strings,
                                        onSelectCycle = vm::selectCycle,
                                        onConfirmContribution = vm::confirmContribution,
                                        onReverseContribution = vm::reverseContribution,
                                        onAddFine = vm::addManualFine,
                                        onPayFine = vm::payFine,
                                        onWaiveFine = vm::waiveFine,
                                    )
                                    KikobaTab.LOANS -> LoansScreen(
                                        isAdmin = profile.isAdminRole,
                                        summary = summary,
                                        members = members,
                                        loans = loans,
                                        repayments = repayments,
                                        peerLoans = peerLoans,
                                        strings = strings,
                                        onIssueLoan = vm::issueLoan,
                                        onRecordRepayment = vm::recordRepayment,
                                        onReverseLoan = vm::reverseLoan,
                                        onRecordPeerLoan = vm::recordPeerLoan,
                                        onRepayPeerLoan = vm::repayPeerLoan,
                                    )
                                    KikobaTab.MORE -> MoreScreen(
                                        initialTab = moreInitialTab,
                                        profile = profile,
                                        config = config,
                                        summary = summary,
                                        members = members,
                                        contributions = contributions,
                                        fines = fines,
                                        loans = loans,
                                        peerLoans = peerLoans,
                                        notifications = notifications,
                                        auditLogs = auditLogs,
                                        currentCycleWeek = selectedCycle.cycleWeek,
                                        strings = strings,
                                        onToggleLang = vm::toggleLanguage,
                                        onUpdateRules = vm::updateGroupRules,
                                        onSendSundayReminder = vm::sendSundayReminder,
                                        onSendCustomNotification = vm::sendCustomNotification,
                                        onSignOut = {
                                            signOutFromGoogle(CredentialManager.create(context), scope)
                                        },
                                        onExportFeedback = vm::notifyMessage,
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
