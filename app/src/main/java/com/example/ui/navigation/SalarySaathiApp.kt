package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.auth.GoogleAuthHelper
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.model.WorkspaceRole
import com.example.data.preferences.UserAppearanceConfig
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.FormValidators
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.OnboardingTourDialog
import com.example.ui.screens.AdvancesExpensesScreen
import com.example.ui.screens.AppearanceSettingsSheet
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BrandingSheet
import com.example.ui.screens.BulkAttendanceRangeSheet
import com.example.ui.screens.NotificationBell
import com.example.ui.screens.NotificationPanelSheet
import com.example.notifications.NotificationNavigation
import kotlinx.coroutines.launch
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompanyFormSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeeLedgerScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.JoinCompanySheet
import com.example.ui.screens.JoinRequestApprovalDialog
import com.example.ui.screens.ManagerApprovalsScreen
import com.example.ui.screens.PayrollScreen
import com.example.ui.screens.RazorpayBillingSheet
import com.example.ui.screens.ReportsAndLogsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StaffHomeScreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SalarySaathiTheme
import com.example.ui.viewmodel.SalarySaathiViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.nextEmployeeNumber
import com.example.utils.ActionableError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextAlign
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

private data class NavDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private val OwnerDestinations = listOf(
  NavDestination("dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
  NavDestination("staff", "Staff", Icons.Filled.Groups, Icons.Outlined.Groups),
  NavDestination("attendance", "Attend", Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable),
  NavDestination("finance", "Finance", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
  NavDestination("payroll", "Payroll", Icons.Filled.CurrencyRupee, Icons.Outlined.CurrencyRupee),
)

private val ManagerDestinations = listOf(
  NavDestination("check_in", "Check-In", Icons.Filled.HowToReg, Icons.Outlined.HowToReg),
  NavDestination("approvals", "Approvals", Icons.Filled.Approval, Icons.Outlined.Approval),
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun SalarySaathiApp(auth: FirebaseAuth = Firebase.auth) {
  val context = LocalContext.current
  var showSplash by rememberSaveable { mutableStateOf(true) }
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
  val activeUid = currentUser?.uid

  // Load isolated per-user appearance preferences whenever the authenticated user changes
  var appearanceConfig by remember(activeUid) { mutableStateOf(prefsStore.load(activeUid)) }
  val activeCustomFontFamily = remember(activeUid, appearanceConfig.selectedFontId, appearanceConfig.customFonts) {
    val customRec = appearanceConfig.customFonts.firstOrNull { it.id == appearanceConfig.selectedFontId }
    prefsStore.loadCustomFontFamily(activeUid, customRec)
  }

  SalarySaathiTheme(
    appearanceConfig = appearanceConfig,
    customFontFamily = activeCustomFontFamily,
  ) {
    Crossfade(
      targetState = showSplash,
      animationSpec = tween(durationMillis = 320),
      label = "splash_transition",
    ) { isSplashing ->
      if (isSplashing) {
        SplashScreen(onSplashFinished = { showSplash = false })
      } else {
        val user = currentUser
        if (user == null) {
          AuthScreen(onAuthSuccess = {})
        } else {
          val email = user.email ?: "member@salarysaathi.app"
          val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
          key(user.uid) {
            AuthenticatedWorkspace(
              currentUserId = user.uid,
              userEmail = email,
              userName = displayName,
              appearanceConfig = appearanceConfig,
              prefsStore = prefsStore,
              onUpdateAppearance = { updated ->
                prefsStore.save(user.uid, updated)
                appearanceConfig = updated
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AuthenticatedWorkspace(
  currentUserId: String,
  userEmail: String,
  userName: String,
  appearanceConfig: UserAppearanceConfig,
  prefsStore: UserPreferencesStore,
  onUpdateAppearance: (UserAppearanceConfig) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: SalarySaathiViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        SalarySaathiViewModel(SalarySaathiRepository(db), currentUserId)
      }
    },
  )

  val uiState by viewModel.workspaceState.collectAsStateWithLifecycle()
  val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val joinLookupResult by viewModel.joinLookupResult.collectAsStateWithLifecycle()
  val joinLookupError by viewModel.joinLookupError.collectAsStateWithLifecycle()
  val notifications by viewModel.notifications.collectAsStateWithLifecycle()
  val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
  val sessionExpired by viewModel.sessionExpired.collectAsStateWithLifecycle()
  val attendanceRangePreview by viewModel.attendanceRangePreview.collectAsStateWithLifecycle()
  val pendingNotificationTarget by NotificationNavigation.pending.collectAsStateWithLifecycle()

  // Ask for push permission only if not yet granted (Android 13+) and register this device off the main thread.
  val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  LaunchedEffect(currentUserId) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    withContext(Dispatchers.IO) {
      NotificationNavigation.registerCurrentToken(context)
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(feedback) {
    feedback?.let { msg ->
      // The slow-save notice is long; the default 4 s is too short to read it.
      snackbarHostState.showSnackbar(
        msg,
        duration = if (msg == SalarySaathiViewModel.SLOW_SAVE_MESSAGE) SnackbarDuration.Long else SnackbarDuration.Short
      )
      viewModel.clearFeedback()
    }
  }

  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var showRegisterCompanySheet by rememberSaveable { mutableStateOf(false) }
  var showJoinCompanySheet by rememberSaveable { mutableStateOf(false) }
  var showEditCompanySheet by rememberSaveable { mutableStateOf(false) }
  var showAddBranchDialog by rememberSaveable { mutableStateOf(false) }
  var triggerAddEmployee by rememberSaveable { mutableStateOf(false) }
  var ledgerEmployee by remember { mutableStateOf<Employee?>(null) }
  var showReportsScreen by rememberSaveable { mutableStateOf(false) }
  var showRazorpayBillingSheet by rememberSaveable { mutableStateOf(false) }
  var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
  var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }
  var showOnboardingTour by rememberSaveable(currentUserId) { mutableStateOf(!appearanceConfig.onboardingCompleted) }
  var deferredJoinRequestIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  var showRangeSheet by rememberSaveable { mutableStateOf(false) }
  var showBrandingSheet by rememberSaveable { mutableStateOf(false) }
  var showNotificationPanel by rememberSaveable { mutableStateOf(false) }
  var staffTabRequest by remember { mutableStateOf<Pair<Int, Long>?>(null) }
  var financeTabRequest by remember { mutableStateOf<Pair<Int, Long>?>(null) }

  if (showSignOutConfirm) {
    ConfirmActionDialog(
      title = "Confirm sign-out",
      message = "Are you sure you want to sign out of your account? Your cloud payroll ledger stays safely saved.",
      confirmLabel = "Sign out",
      affectedItemLabel = userEmail,
      isDestructive = true,
      confirmTestTag = "confirm_sign_out_button",
      cancelTestTag = "cancel_sign_out_button",
      onConfirm = {
        showSignOutConfirm = false
        scope.launch {
          NotificationNavigation.unregisterCurrentToken(context)
          GoogleAuthHelper.signOut(credentialManager, scope)
        }
      },
      onDismiss = { showSignOutConfirm = false },
    )
  }

  when (val state = uiState) {
    is UiState.Loading -> {
      var loadingAttempt by remember { mutableIntStateOf(0) }
      var isTakingLong by remember(loadingAttempt) { mutableStateOf(false) }
      LaunchedEffect(loadingAttempt) {
        delay(8_000L)
        isTakingLong = true
      }

      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 420.dp),
          ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
              text = "Loading SalarySaathi Ledger...",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
            )
            if (isTakingLong) {
              Text(
                text = "Sync is taking longer than expected. Please check your internet connection and retry.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = {
                    loadingAttempt += 1
                    viewModel.retryWorkspaceSync()
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("loading_retry_button"),
                ) {
                  Text("Retry Sync")
                }
                OutlinedButton(
                  onClick = { showSignOutConfirm = true },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("loading_sign_out_button"),
                ) {
                  Text("Sign Out")
                }
              }
            } else {
              Text(
                text = "Syncing your companies and payroll workspace...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }

    is UiState.Error -> {
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
      ) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 460.dp),
          ) {
            ActionableErrorBanner(
              error = ActionableError(
                title = if (sessionExpired) "Session expired" else "Unable to sync workspace",
                message = if (sessionExpired) "Please sign in again to continue syncing your payroll ledger." else state.message,
                canRetry = !sessionExpired,
              ),
              onRetry = if (sessionExpired) null else ({ viewModel.retryWorkspaceSync() }),
            )
            if (sessionExpired) {
              Button(
                onClick = {
                  viewModel.clearSessionExpired()
                  scope.launch {
                    NotificationNavigation.unregisterCurrentToken(context)
                    GoogleAuthHelper.signOut(credentialManager, scope)
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("error_sign_in_again_button"),
              ) {
                Text("Sign In Again")
              }
            } else {
              OutlinedButton(
                onClick = { showSignOutConfirm = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("error_sign_out_button"),
              ) {
                Text("Sign Out & Switch Account")
              }
            }
          }
        }
      }
    }

    is UiState.Success -> {
      val data = state.data
      val company = data.selectedCompany
      val role = data.myRole

      LaunchedEffect(company?.id, company?.joinCode, role) {
        if (company != null && role == WorkspaceRole.OWNER) {
          viewModel.ensureCompanyJoinCode(company)
        }
      }

      // Open the screen a tapped push notification points to, then clear it.
      LaunchedEffect(pendingNotificationTarget, role, company?.id) {
        val target = pendingNotificationTarget ?: return@LaunchedEffect
        if (target.companyId != null && target.companyId != company?.id &&
          (data.companies.any { it.id == target.companyId } || data.myMemberships.any { it.companyId == target.companyId })
        ) {
          viewModel.selectCompany(target.companyId)
          return@LaunchedEffect // runs again when the company switches
        }
        target.periodKey?.let(viewModel::selectMonthKey)
        when (role) {
          WorkspaceRole.OWNER -> {
            selectedTab = when (target.route) {
              "attendance" -> 2
              "expenses" -> {
                financeTabRequest = 1 to System.currentTimeMillis()
                3
              }
              "advances" -> {
                financeTabRequest = 0 to System.currentTimeMillis()
                3
              }
              "payroll" -> 4
              else -> selectedTab
            }
          }
          WorkspaceRole.MANAGER -> {
            val isApprovalTask = target.type in setOf("ATTENDANCE_SUBMITTED", "EXPENSE_SUBMITTED")
            if (isApprovalTask) {
              selectedTab = 1
            } else {
              selectedTab = 0
              val subTab = when (target.route) {
                "expenses", "advances" -> 1
                "payroll" -> 2
                "attendance" -> if (target.type == "ATTENDANCE_REJECTED") 0 else 2
                else -> null
              }
              subTab?.let { staffTabRequest = it to System.currentTimeMillis() }
            }
          }
          WorkspaceRole.STAFF -> {
            val subTab = when (target.route) {
              "expenses", "advances" -> 1
              "payroll" -> 2
              "attendance" -> if (target.type == "ATTENDANCE_REJECTED") 0 else 2
              else -> null
            }
            subTab?.let { staffTabRequest = it to System.currentTimeMillis() }
          }
        }
        target.notificationId?.let { viewModel.markNotificationsRead(listOf(it)) }
        NotificationNavigation.consume()
      }

      // Secondary full-screen routes (Owner only) with BackHandler inside each screen
      if (ledgerEmployee != null && role == WorkspaceRole.OWNER) {
        val freshEmployee = data.employees.firstOrNull { it.id == ledgerEmployee!!.id } ?: ledgerEmployee!!
        EmployeeLedgerScreen(
          employee = freshEmployee,
          data = data,
          onBack = { ledgerEmployee = null },
          onOpenPayslip = { rec ->
            viewModel.selectMonthKey(rec.periodKey)
            ledgerEmployee = null
            selectedTab = 4
          },
        )
        return
      }

      if (showReportsScreen && role == WorkspaceRole.OWNER) {
        ReportsAndLogsScreen(
          data = data,
          onRetryWhatsApp = { log, newStatus ->
            company?.let { viewModel.retryWhatsAppDelivery(it.id, log, newStatus) }
          },
          onBack = { showReportsScreen = false },
          snackbarHostState = snackbarHostState,
        )
        return
      }

      val activeDestinations = when {
        company == null -> emptyList()
        role == WorkspaceRole.OWNER -> OwnerDestinations
        role == WorkspaceRole.MANAGER -> ManagerDestinations
        else -> emptyList()
      }
      val safeTab = if (activeDestinations.isEmpty()) 0 else selectedTab.coerceIn(0, activeDestinations.lastIndex)

      BackHandler(enabled = safeTab != 0) { selectedTab = 0 }

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            if (!useRail && activeDestinations.isNotEmpty()) {
              Column {
                androidx.compose.material3.HorizontalDivider(
                  thickness = 1.dp,
                  color = MaterialTheme.colorScheme.outlineVariant,
                )
                NavigationBar(
                  containerColor = MaterialTheme.colorScheme.surface,
                  tonalElevation = 0.dp,
                ) {
                  activeDestinations.forEachIndexed { index, dest ->
                    NavigationBarItem(
                      selected = safeTab == index,
                      onClick = { selectedTab = index },
                      icon = {
                        Icon(
                          imageVector = if (safeTab == index) dest.selectedIcon else dest.unselectedIcon,
                          contentDescription = dest.label,
                        )
                      },
                      label = { Text(dest.label, maxLines = 1) },
                      modifier = Modifier.testTag("nav_${dest.route}"),
                    )
                  }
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
            if (useRail && activeDestinations.isNotEmpty()) {
              NavigationRail(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxHeight(),
              ) {
                Spacer(Modifier.size(12.dp))
                activeDestinations.forEachIndexed { index, dest ->
                  NavigationRailItem(
                    selected = safeTab == index,
                    onClick = { selectedTab = index },
                    icon = {
                      Icon(
                        imageVector = if (safeTab == index) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label,
                      )
                    },
                    label = { Text(dest.label) },
                    modifier = Modifier.testTag("rail_${dest.route}"),
                  )
                }
              }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .widthIn(max = 840.dp)
                  .align(Alignment.TopCenter),
              ) {
                if (isBusy) {
                  LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                OfflineBanner()
                if (sessionExpired) {
                  SessionExpiredBanner(
                    onSignInAgain = {
                      viewModel.clearSessionExpired()
                      scope.launch {
                        NotificationNavigation.unregisterCurrentToken(context)
                        GoogleAuthHelper.signOut(credentialManager, scope)
                      }
                    },
                  )
                }

                val bellSlot: @Composable () -> Unit = {
                  NotificationBell(
                    unreadCount = notifications.count { !it.read },
                    onClick = { showNotificationPanel = true },
                  )
                }

                when {
                  company == null || role == WorkspaceRole.OWNER -> {
                    when (safeTab) {
                      0 -> DashboardScreen(
                        data = data,
                        userEmail = userEmail,
                        onSelectCompany = viewModel::selectCompany,
                        onOpenRegisterCompany = { showRegisterCompanySheet = true },
                        onOpenJoinCompany = { showJoinCompanySheet = true },
                        onReviewPendingJoinRequests = { deferredJoinRequestIds = emptySet() },
                        onOpenCompanySettings = { showEditCompanySheet = true },
                        onOpenAddBranch = { showAddBranchDialog = true },
                        onQuickAddEmployee = {
                          triggerAddEmployee = true
                          selectedTab = 1
                        },
                        onNavigateToAttendance = { selectedTab = 2 },
                        onNavigateToAdvances = {
                          financeTabRequest = 0 to System.currentTimeMillis()
                          selectedTab = 3
                        },
                        onNavigateToExpenses = {
                          financeTabRequest = 1 to System.currentTimeMillis()
                          selectedTab = 3
                        },
                        onNavigateToPayroll = { selectedTab = 4 },
                        onOpenReports = { showReportsScreen = true },
                        onOpenRazorpayBilling = { showRazorpayBillingSheet = true },
                        onOpenAppearanceSettings = { showAppearanceSheet = true },
                        onOpenBranding = { showBrandingSheet = true },
                        onSignOut = { showSignOutConfirm = true },
                        notificationBell = bellSlot,
                      )

                      1 -> EmployeesScreen(
                        data = data,
                        onSaveEmployee = { emp, isNew, onResult ->
                          company?.let { viewModel.saveEmployee(it.id, emp, isNew, it.managerUids, onResult = onResult) }
                            ?: onResult("Select a company first.")
                        },
                        onDeleteEmployee = { emp, keepFinancialHistory ->
                          company?.let { viewModel.deleteEmployee(it, emp, keepFinancialHistory) }
                        },
                        onOpenEmployeeLedger = { emp -> ledgerEmployee = emp },
                        externalTriggerAdd = triggerAddEmployee,
                        onResetExternalTriggerAdd = { triggerAddEmployee = false },
                        notificationBell = bellSlot,
                      )

                      2 -> AttendanceScreen(
                        data = data,
                        onSelectDate = viewModel::selectAttendanceDate,
                        onMarkAttendance = { rec ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == rec.employeeId }?.staffUid
                            viewModel.recordAttendance(it.id, rec, it.managerUids, staffUid)
                          }
                        },
                        onApproveStaffAttendance = { rec ->
                          company?.let {
                            viewModel.approveOrRejectAttendance(
                              company = it,
                              record = rec,
                              approve = true,
                              approverRole = WorkspaceRole.OWNER,
                            )
                          }
                        },
                        onRejectStaffAttendance = { rec, reason ->
                          company?.let {
                            viewModel.approveOrRejectAttendance(
                              company = it,
                              record = rec,
                              approve = false,
                              approverRole = WorkspaceRole.OWNER,
                              rejectionReason = reason,
                            )
                          }
                        },
                        onBulkMark = { status ->
                          company?.let {
                            viewModel.bulkMarkAttendance(
                              companyId = it.id,
                              employees = data.employees,
                              date = data.selectedAttendanceDate,
                              status = status,
                              companyManagers = it.managerUids,
                            )
                          }
                        },
                        onOpenRangeEntry = { showRangeSheet = true },
                        notificationBell = bellSlot,
                      )

                      3 -> AdvancesExpensesScreen(
                        data = data,
                        onDisburseAdvance = { adv, onResult ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == adv.employeeId }?.staffUid
                            viewModel.disburseAdvance(it.id, adv, it.managerUids, staffUid, onResult = onResult)
                          } ?: onResult("Select a company first.")
                        },
                        onReviewAdvanceRequest = { adv, approve, reason ->
                          company?.let {
                            viewModel.reviewAdvanceRequest(
                              companyId = it.id,
                              advance = adv,
                              approve = approve,
                              recoveryMode = adv.recoveryMode,
                              installmentAmount = adv.installmentAmount,
                              rejectionReason = reason,
                            )
                          }
                        },
                        onApproveAdvanceRequest = { adv, amount, fromCurrentMonth ->
                          company?.let {
                            viewModel.reviewAdvanceRequest(
                              companyId = it.id,
                              advance = adv,
                              approve = true,
                              recoveryMode = adv.recoveryMode,
                              installmentAmount = adv.installmentAmount,
                              approvedAmount = amount,
                              recoverFromCurrentMonth = fromCurrentMonth,
                            )
                          }
                        },
                        onRecordRepayment = { adv, amt, note, onResult ->
                          company?.let { viewModel.recordManualRepayment(it.id, adv, amt, note, onResult = onResult) }
                            ?: onResult("Select a company first.")
                        },
                        onSubmitExpense = { exp, onResult ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == exp.employeeId }?.staffUid
                            viewModel.submitExpense(it, exp, WorkspaceRole.OWNER, staffUid, onResult = onResult)
                          } ?: onResult("Select a company first.")
                        },
                        onApproveExpense = { exp ->
                          company?.let { viewModel.reviewExpense(it.id, exp, approve = true) }
                        },
                        onRejectExpense = { exp, reason ->
                          company?.let { viewModel.reviewExpense(it.id, exp, approve = false, reason = reason) }
                        },
                        requestedTabEvent = financeTabRequest,
                        notificationBell = bellSlot,
                      )

                      4 -> PayrollScreen(
                        data = data,
                        onSelectMonth = viewModel::selectMonthKey,
                        onGeneratePayroll = { viewModel.generatePayroll(data) },
                        onApplyAdjustment = { rec, adj -> viewModel.applyPayrollAdjustment(data, rec, adj) },
                        onApproveAllDrafts = { viewModel.approveAllDraftPayroll(data) },
                        onApproveRecord = { rec -> viewModel.approvePayrollRecord(data, rec) },
                        onMarkPaid = { rec, method -> viewModel.markRecordPaid(data, rec, method) },
                        onPayWithRazorpay = { rec ->
                          val activity = context.findActivity()
                          if (activity != null && company != null) {
                            viewModel.startPayrollRazorpayCheckout(
                              activity = activity,
                              company = company,
                              record = rec,
                              userEmail = userEmail,
                            )
                          }
                        },
                        onReopenRecord = { rec, reason ->
                          company?.let { viewModel.reopenPayrollRecord(it.id, rec, reason) }
                        },
                        onCreateCorrection = { rec, amount, reason ->
                          company?.let { viewModel.createPayrollCorrection(it.id, rec, amount, reason) }
                        },
                        onLogPayslipDispatch = { rec, fileName, preview, status ->
                          company?.let {
                            viewModel.logPayslipDispatch(it.id, rec, fileName, preview, status)
                          }
                        },
                        onSaveSalarySlip = { emp, customInputs, onResult -> viewModel.saveSalarySlip(data, emp, customInputs, onResult = onResult) },
                        notificationBell = bellSlot,
                      )
                    }
                  }

                  role == WorkspaceRole.MANAGER -> {
                    when (safeTab) {
                      0 -> StaffHomeScreen(
                        data = data,
                        userEmail = userEmail,
                        onSelectCompany = viewModel::selectCompany,
                        onOpenRegisterCompany = { showRegisterCompanySheet = true },
                        onOpenJoinCompany = { showJoinCompanySheet = true },
                        onApplyAttendance = { status, time, lat, lng, addr, selfie, notes, onResult ->
                          val emp = data.myEmployee ?: return@StaffHomeScreen onResult("Your staff profile is not set up yet. Ask your Owner.")
                          viewModel.applyStaffAttendance(
                            company = company,
                            employee = emp,
                            status = status,
                            checkInTime = time,
                            latitude = lat,
                            longitude = lng,
                            locationAddress = addr,
                            selfieBase64 = selfie,
                            notes = notes,
                            myRole = WorkspaceRole.MANAGER,
                            onResult = onResult,
                          )
                        },
                        onSubmitExpense = { exp, onResult ->
                          viewModel.submitExpense(
                            company = company,
                            expense = exp,
                            myRole = WorkspaceRole.MANAGER,
                            staffUid = currentUserId,
                            onResult = onResult,
                          )
                        },
                        onRequestAdvance = { adv, onResult ->
                          viewModel.requestAdvance(company, adv, onResult = onResult)
                        },
                        onOpenAppearanceSettings = { showAppearanceSheet = true },
                        onSignOut = { showSignOutConfirm = true },
                        requestedTabEvent = staffTabRequest,
                        notificationBell = bellSlot,
                      )

                      else -> ManagerApprovalsScreen(
                        data = data,
                        onApproveAttendance = { rec, onResult ->
                          viewModel.approveOrRejectAttendance(
                            company = company,
                            record = rec,
                            approve = true,
                            approverRole = WorkspaceRole.MANAGER,
                            onResult = onResult,
                          )
                        },
                        onRejectAttendance = { rec, reason ->
                          viewModel.approveOrRejectAttendance(
                            company = company,
                            record = rec,
                            approve = false,
                            approverRole = WorkspaceRole.MANAGER,
                            rejectionReason = reason,
                          )
                        },
                        onManagerApproveExpense = { exp ->
                          viewModel.managerReviewExpense(company, exp, approve = true)
                        },
                        onManagerRejectExpense = { exp, reason ->
                          viewModel.managerReviewExpense(company, exp, approve = false, reason = reason)
                        },
                        onApproveSalary = { rec, onResult -> viewModel.approvePayrollRecord(data, rec, onResult = onResult) },
                        notificationBell = bellSlot,
                      )
                    }
                  }

                  else -> {
                    StaffHomeScreen(
                      data = data,
                      userEmail = userEmail,
                      onSelectCompany = viewModel::selectCompany,
                      onOpenRegisterCompany = { showRegisterCompanySheet = true },
                      onOpenJoinCompany = { showJoinCompanySheet = true },
                      onApplyAttendance = { status, time, lat, lng, addr, selfie, notes, onResult ->
                        val emp = data.myEmployee ?: return@StaffHomeScreen onResult("Your staff profile is not set up yet. Ask your Owner.")
                        viewModel.applyStaffAttendance(
                          company = company,
                          employee = emp,
                          status = status,
                          checkInTime = time,
                          latitude = lat,
                          longitude = lng,
                          locationAddress = addr,
                          selfieBase64 = selfie,
                          notes = notes,
                          myRole = WorkspaceRole.STAFF,
                          onResult = onResult,
                        )
                      },
                      onSubmitExpense = { exp, onResult ->
                        viewModel.submitExpense(
                          company = company,
                          expense = exp,
                          myRole = WorkspaceRole.STAFF,
                          staffUid = currentUserId,
                          onResult = onResult,
                        )
                      },
                      onRequestAdvance = { adv, onResult ->
                        viewModel.requestAdvance(company, adv, onResult = onResult)
                      },
                      onOpenAppearanceSettings = { showAppearanceSheet = true },
                      onSignOut = { showSignOutConfirm = true },
                      requestedTabEvent = staffTabRequest,
                      notificationBell = bellSlot,
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (showRegisterCompanySheet) {
        CompanyFormSheet(
          existingCompany = null,
          onDismiss = { showRegisterCompanySheet = false },
          onSave = { comp, branchName, done ->
            viewModel.registerCompany(comp, branchName) { err ->
              if (err == null) showRegisterCompanySheet = false
              done(err)
            }
          },
        )
      }

      if (showJoinCompanySheet) {
        JoinCompanySheet(
          defaultName = userName,
          lookupResult = joinLookupResult,
          lookupError = joinLookupError,
          myMemberships = data.myMemberships,
          onLookupCode = viewModel::lookupCompanyCode,
          onClearLookup = viewModel::clearJoinLookup,
          onSubmitJoinRequest = { entry, name, phone, note, done ->
            viewModel.submitJoinRequest(entry, name, phone, note, done)
          },
          onDismiss = { showJoinCompanySheet = false },
        )
      }

      if (showEditCompanySheet && company != null && role == WorkspaceRole.OWNER) {
        CompanyFormSheet(
          existingCompany = company,
          onDismiss = { showEditCompanySheet = false },
          onSave = { comp, _, done ->
            viewModel.updateCompany(comp) { err ->
              if (err == null) showEditCompanySheet = false
              done(err)
            }
          },
        )
      }

      if (showRangeSheet && company != null && role == WorkspaceRole.OWNER) {
        BulkAttendanceRangeSheet(
          employees = data.employees,
          preview = attendanceRangePreview,
          isBusy = isBusy,
          onPreview = { emps, statusByDate -> viewModel.previewAttendanceRange(company.id, emps, statusByDate) },
          onApply = { emps, statusByDate, overwrite ->
            viewModel.applyAttendanceRange(company, emps, statusByDate, overwrite)
            showRangeSheet = false
            viewModel.clearAttendanceRangePreview()
          },
          onDismiss = {
            showRangeSheet = false
            viewModel.clearAttendanceRangePreview()
          },
        )
      }

      if (showBrandingSheet && company != null && role == WorkspaceRole.OWNER) {
        BrandingSheet(
          company = company,
          onSave = { header, footer, logoBytes, removeLogo, done ->
            viewModel.updateBranding(company, header, footer, logoBytes, removeLogo) { err ->
              done(err)
              if (err == null) showBrandingSheet = false
            }
          },
          onDismiss = { showBrandingSheet = false },
        )
      }

      if (showNotificationPanel) {
        NotificationPanelSheet(
          notificationsState = notificationsState,
          onOpen = { n ->
            showNotificationPanel = false
            viewModel.markNotificationsRead(listOf(n.id))
            NotificationNavigation.open(n)
          },
          onMarkAllRead = { viewModel.markNotificationsRead(notifications.filter { !it.read }.map { it.id }) },
          onRetry = viewModel::retryNotifications,
          onDismiss = { showNotificationPanel = false },
        )
      }

      if (showAddBranchDialog && company != null && role == WorkspaceRole.OWNER) {
        AddBranchDialog(
          onDismiss = { showAddBranchDialog = false },
          onConfirm = { branch, done ->
            viewModel.addBranch(company.id, branch) { err ->
              if (err == null) showAddBranchDialog = false
              done(err)
            }
          },
        )
      }

      if (showRazorpayBillingSheet && company != null && role == WorkspaceRole.OWNER) {
        RazorpayBillingSheet(
          company = company,
          transactions = data.paymentTransactions,
          onSwitchEnvironment = { env, done ->
            viewModel.switchRazorpayEnvironment(company, env, done)
          },
          onPayForPlan = { tier ->
            val activity = context.findActivity()
            if (activity != null) {
              showRazorpayBillingSheet = false
              viewModel.startPlanUpgradeRazorpayCheckout(
                activity = activity,
                company = company,
                targetTier = tier,
                userEmail = userEmail,
              )
            }
          },
          onDismiss = { showRazorpayBillingSheet = false },
        )
      }

      // Automatic pop-up for Company Owner whenever someone submits a Join Request
      val activePendingJoinRequest = if (company != null && role == WorkspaceRole.OWNER) {
        data.pendingJoinRequests.firstOrNull { it.id !in deferredJoinRequestIds }
      } else {
        null
      }
      if (company != null && activePendingJoinRequest != null) {
        val unlinkedEmployees = remember(data.employees) {
          data.employees.filter { it.staffUid.isNullOrBlank() }
        }
        JoinRequestApprovalDialog(
          company = company,
          request = activePendingJoinRequest,
          unlinkedEmployees = unlinkedEmployees,
          onApprove = { assignedRole, employmentType, wageOrSalary, existingEmp, done ->
            viewModel.approveJoinRequest(
              company = company,
              request = activePendingJoinRequest,
              assignedRole = assignedRole,
              employmentType = employmentType,
              wageOrSalary = wageOrSalary,
              existingEmployee = existingEmp,
              nextEmployeeCount = nextEmployeeNumber(data.employees),
              onResult = done,
            )
          },
          onReject = { done ->
            viewModel.rejectJoinRequest(company.id, activePendingJoinRequest, done)
          },
          onReviewLater = {
            deferredJoinRequestIds = deferredJoinRequestIds + activePendingJoinRequest.id
          },
        )
      }

      if (showAppearanceSheet) {
        AppearanceSettingsSheet(
          userId = currentUserId,
          config = appearanceConfig,
          prefsStore = prefsStore,
          onUpdateConfig = onUpdateAppearance,
          onRestartOnboarding = {
            showAppearanceSheet = false
            onUpdateAppearance(appearanceConfig.copy(onboardingCompleted = false))
            showOnboardingTour = true
          },
          onDismiss = { showAppearanceSheet = false },
        )
      }

      if (showOnboardingTour && !showAppearanceSheet) {
        OnboardingTourDialog(
          role = role,
          hasCompany = company != null,
          onOpenAppearanceSettings = {
            showOnboardingTour = false
            onUpdateAppearance(appearanceConfig.copy(onboardingCompleted = true))
            showAppearanceSheet = true
          },
          onComplete = {
            showOnboardingTour = false
            onUpdateAppearance(appearanceConfig.copy(onboardingCompleted = true))
          },
          onSkip = {
            showOnboardingTour = false
            onUpdateAppearance(appearanceConfig.copy(onboardingCompleted = true))
          },
          onDismiss = { showOnboardingTour = false },
        )
      }
    }
  }
}

@Composable
private fun AddBranchDialog(
  onDismiss: () -> Unit,
  onConfirm: (Branch, (String?) -> Unit) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf("") }
  var address by rememberSaveable { mutableStateOf("") }
  var phone by rememberSaveable { mutableStateOf("") }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by rememberSaveable { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  val nameFocus = remember { FocusRequester() }
  val phoneFocus = remember { FocusRequester() }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Add Branch / Worksite") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            if (hasSubmitted) fieldErrors = FormValidators.validateBranchForm(it, phone).fieldErrors
          },
          label = { Text("Branch / Site Name *") },
          placeholder = { Text("e.g. Sector 62 Site") },
          isError = fieldErrors.containsKey("name"),
          supportingText = { FieldValidationText(fieldErrors["name"]) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(nameFocus)
            .testTag("branch_name_input"),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("Address (Optional)") },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            if (hasSubmitted) fieldErrors = FormValidators.validateBranchForm(name, it).fieldErrors
          },
          label = { Text("Contact Phone (Optional)") },
          placeholder = { Text("+91 9876543210") },
          isError = fieldErrors.containsKey("phone"),
          supportingText = { FieldValidationText(fieldErrors["phone"]) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(phoneFocus)
            .testTag("branch_phone_input"),
        )
        FieldValidationText(errorMessage = saveError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val validation = FormValidators.validateBranchForm(name, phone)
          fieldErrors = validation.fieldErrors
          if (!validation.isValid) {
            when (validation.firstErrorField) {
              "name" -> runCatching { nameFocus.requestFocus() }
              "phone" -> runCatching { phoneFocus.requestFocus() }
            }
            return@Button
          }
          isSubmitting = true
          saveError = null
          onConfirm(
            Branch(
              name = name.trim(),
              address = address.trim().takeIf { it.isNotEmpty() },
              phone = phone.trim().takeIf { it.isNotEmpty() },
              isHeadOffice = false,
            )
          ) { err ->
            isSubmitting = false
            saveError = err
          }
        },
        enabled = !isSubmitting,
        modifier = Modifier.testTag("confirm_add_branch_button"),
      ) {
        Text("Add Branch")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}

@Composable
private fun SessionExpiredBanner(onSignInAgain: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("session_expired_banner"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Your sign-in session expired. Sign in again to keep syncing changes.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      TextButton(
        onClick = onSignInAgain,
        modifier = Modifier.testTag("session_expired_sign_in_button"),
      ) {
        Text(
          "Sign In Again",
          color = MaterialTheme.colorScheme.onErrorContainer,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

