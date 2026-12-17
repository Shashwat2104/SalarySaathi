package com.example.ui.navigation

import com.example.ui.components.ConfirmAndWaitDialog
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.History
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
import androidx.compose.material3.NavigationBarDefaults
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
import com.example.data.model.currentDateIso
import com.example.data.preferences.UserAppearanceConfig
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.SalarySaathiRepository
import com.example.domain.FormValidators
import com.example.ui.components.OfflineBanner
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.FieldValidationText
import com.example.ui.components.OnboardingTourDialog
import com.example.ui.components.SettingsProfileButton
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
import com.example.data.model.Company
import com.example.data.model.PlanTier
import com.example.domain.planStatus
import com.example.ui.components.PlanActivatedSheet
import com.example.ui.components.PlanLimitDialog
import com.example.ui.components.RoleBar
import com.example.ui.screens.RazorpayBillingSheet
import com.example.ui.screens.ReportsAndLogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StaffHomeScreen
import com.example.ui.theme.FollowAppThemeNightMode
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

internal data class NavDestination(
  val route: String,
  @StringRes val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

/**
 * Width of the label slot in one M3 1.3 NavigationBarItem. The bar puts 8 dp between items,
 * and the item puts 4 dp padding on each side of the label. At 360 dp with 5 tabs this is 56.6 dp.
 */
internal fun navBarLabelSlot(barWidth: Dp, itemCount: Int): Dp {
  val n = itemCount.coerceAtLeast(1)
  // The last 1 dp covers pixel rounding between items.
  return (barWidth - 8.dp * (n - 1)) / n - 8.dp - 1.dp
}

/** One style for all bar labels, shrunk together until the widest label fits the real slot. */
@Composable
internal fun rememberNavBarLabelStyle(labels: List<String>, barWidth: Dp): TextStyle {
  // labelMedium uses the proportional body font; labelSmall is monospace and too wide for "Attendance".
  val base = MaterialTheme.typography.labelMedium
  val density = LocalDensity.current
  val measurer = rememberTextMeasurer()
  return remember(labels, barWidth, density, base, measurer) {
    val slotPx = with(density) { navBarLabelSlot(barWidth, labels.size).toPx() }
    fun fits(style: TextStyle) = labels.all {
      measurer.measure(it, style, maxLines = 1, softWrap = false, density = density).size.width <= slotPx
    }
    var style = base
    if (!fits(style)) {
      // The floor is in dp, not sp: a 9 sp floor is 11.7 dp at font scale 1.3, too wide for "Attendance".
      val minSp = with(density) { 8.dp.toSp().value }
      var size = if (base.fontSize.isSp) base.fontSize.value else 12f
      style = base.copy(letterSpacing = 0.sp)
      while (!fits(style) && size > minSp) {
        size = (size - 0.5f).coerceAtLeast(minSp)
        style = style.copy(fontSize = size.sp, lineHeight = (size + 4f).sp)
      }
    }
    style
  }
}

/** Phone bottom bar. The icons also carry the meaning, so the labels may shrink to fit. */
@Composable
internal fun AppBottomBar(
  destinations: List<NavDestination>,
  labels: List<String>,
  barWidth: Dp,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
) {
  val labelStyle = rememberNavBarLabelStyle(labels, barWidth)
  Column {
    androidx.compose.material3.HorizontalDivider(
      thickness = 1.dp,
      color = MaterialTheme.colorScheme.outlineVariant,
    )
    NavigationBar(
      containerColor = MaterialTheme.colorScheme.surface,
      tonalElevation = 0.dp,
    ) {
      destinations.forEachIndexed { index, dest ->
        NavigationBarItem(
          selected = selectedIndex == index,
          onClick = { onSelect(index) },
          icon = {
            Icon(
              imageVector = if (selectedIndex == index) dest.selectedIcon else dest.unselectedIcon,
              contentDescription = labels[index],
            )
          },
          label = { Text(labels[index], maxLines = 1, overflow = TextOverflow.Ellipsis, style = labelStyle) },
          modifier = Modifier.testTag("nav_${dest.route}"),
        )
      }
    }
  }
}

internal val OwnerDestinations = listOf(
  NavDestination("dashboard", R.string.shell_nav_home, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
  NavDestination("staff", R.string.shell_nav_staff, Icons.Filled.Groups, Icons.Outlined.Groups),
  NavDestination("attendance", R.string.shell_nav_attendance, Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable),
  NavDestination("finance", R.string.shell_nav_finance, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
  NavDestination("payroll", R.string.shell_nav_payroll, Icons.Filled.CurrencyRupee, Icons.Outlined.CurrencyRupee),
)

// Staff tabs. The index is the StaffHomeScreen tab (0 Today, 1 Requests, 2 History).
private val StaffDestinations = listOf(
  NavDestination("check_in", R.string.shell_nav_today, Icons.Filled.HowToReg, Icons.Outlined.HowToReg),
  NavDestination("requests", R.string.shell_nav_requests, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
  NavDestination("history", R.string.shell_nav_history, Icons.Filled.History, Icons.Outlined.History),
)

// Manager tabs: the staff tabs plus Approvals at index 1.
private val ManagerDestinations = listOf(
  StaffDestinations[0],
  NavDestination("approvals", R.string.shell_nav_approvals, Icons.Filled.Approval, Icons.Outlined.Approval),
  StaffDestinations[1],
  StaffDestinations[2],
)

/** Maps a StaffHomeScreen tab (0 Today, 1 Requests, 2 History) to the bottom-bar index for [role]. */
internal fun staffTabToNavIndex(role: WorkspaceRole?, staffTab: Int): Int =
  if (role == WorkspaceRole.MANAGER && staffTab > 0) staffTab + 1 else staffTab

/** Maps a bottom-bar index back to the StaffHomeScreen tab. The manager Approvals index (1) has no staff tab. */
internal fun navIndexToStaffTab(role: WorkspaceRole?, navIndex: Int): Int =
  if (role == WorkspaceRole.MANAGER && navIndex > 1) navIndex - 1 else navIndex

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun SalarySaathiApp(auth: FirebaseAuth = Firebase.auth) {
  val context = LocalContext.current
  // The system splash is the only splash. The Compose splash stays off.
  val showSplash = false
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
    FollowAppThemeNightMode {
      Crossfade(
        targetState = showSplash,
        animationSpec = tween(durationMillis = 320),
        label = "splash_transition",
      ) { isSplashing ->
        if (isSplashing) {
          SplashScreen(onSplashFinished = {})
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
  val planActivated by viewModel.planActivated.collectAsStateWithLifecycle()
  val planLimitHit by viewModel.planLimitHit.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val joinLookupResult by viewModel.joinLookupResult.collectAsStateWithLifecycle()
  val joinLookupError by viewModel.joinLookupError.collectAsStateWithLifecycle()
  val notifications by viewModel.notifications.collectAsStateWithLifecycle()
  val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
  val sessionExpired by viewModel.sessionExpired.collectAsStateWithLifecycle()
  val attendanceRangePreview by viewModel.attendanceRangePreview.collectAsStateWithLifecycle()
  val pendingNotificationTarget by NotificationNavigation.pending.collectAsStateWithLifecycle()

  // Register this device for push off the main thread. Independent of the permission, so a later grant works at once.
  LaunchedEffect(currentUserId) {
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
  var editingBranchId by rememberSaveable { mutableStateOf<String?>(null) }
  var triggerAddEmployee by rememberSaveable { mutableStateOf(false) }
  var ledgerEmployeeId by rememberSaveable { mutableStateOf<String?>(null) }
  var showReportsScreen by rememberSaveable { mutableStateOf(false) }
  var showRazorpayBillingSheet by rememberSaveable { mutableStateOf(false) }
  var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
  var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }
  var showUnsentWritesWarning by rememberSaveable { mutableStateOf(false) }
  var checkingUnsentWrites by remember { mutableStateOf(false) }
  var showOnboardingTour by rememberSaveable(currentUserId) { mutableStateOf(!appearanceConfig.onboardingCompleted) }
  var deferredJoinRequestIds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
  // J3: the join-request dialog opens only when the owner taps the Home row, never by itself.
  var reviewingJoinRequests by rememberSaveable { mutableStateOf(false) }
  var showRangeSheet by rememberSaveable { mutableStateOf(false) }
  // Staff ids of the branch chosen in Attendance; null means all staff.
  var rangeStaffIds by rememberSaveable { mutableStateOf<List<String>?>(null) }
  var showBrandingSheet by rememberSaveable { mutableStateOf(false) }
  var showNotificationPanel by rememberSaveable { mutableStateOf(false) }
  var showSettings by rememberSaveable { mutableStateOf(false) }
  var approvalsTabRequest by remember { mutableStateOf<Pair<Int, Long>?>(null) }
  var financeTabRequest by remember { mutableStateOf<Pair<Int, Long>?>(null) }

  fun signOutNow() {
    scope.launch {
      NotificationNavigation.unregisterCurrentToken(context)
      GoogleAuthHelper.signOut(credentialManager, scope)
    }
  }

  if (showSignOutConfirm) {
    ConfirmActionDialog(
      title = stringResource(R.string.shell_sign_out_confirm_title),
      message = stringResource(R.string.shell_sign_out_confirm_message),
      confirmLabel = if (checkingUnsentWrites) stringResource(R.string.shell_sign_out_checking) else stringResource(R.string.shell_sign_out),
      affectedItemLabel = userEmail,
      isDestructive = true,
      isProcessing = checkingUnsentWrites,
      confirmTestTag = "confirm_sign_out_button",
      cancelTestTag = "cancel_sign_out_button",
      onConfirm = {
        if (checkingUnsentWrites) return@ConfirmActionDialog
        checkingUnsentWrites = true
        scope.launch {
          val allSent = viewModel.pendingWritesSent()
          checkingUnsentWrites = false
          showSignOutConfirm = false
          if (allSent) signOutNow() else showUnsentWritesWarning = true
        }
      },
      onDismiss = { if (!checkingUnsentWrites) showSignOutConfirm = false },
    )
  }

  if (showUnsentWritesWarning) {
    ConfirmActionDialog(
      title = stringResource(R.string.shell_unsent_title),
      message = stringResource(R.string.shell_unsent_message),
      confirmLabel = stringResource(R.string.shell_unsent_sign_out_anyway),
      cancelLabel = stringResource(R.string.shell_unsent_stay_signed_in),
      isDestructive = true,
      confirmTestTag = "confirm_sign_out_unsent_button",
      cancelTestTag = "cancel_sign_out_unsent_button",
      onConfirm = {
        showUnsentWritesWarning = false
        signOutNow()
      },
      onDismiss = { showUnsentWritesWarning = false },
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
              text = stringResource(R.string.shell_loading_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
            )
            if (isTakingLong) {
              Text(
                text = stringResource(R.string.shell_loading_slow),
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
                  modifier = Modifier.heightIn(min = 48.dp).testTag("loading_retry_button"),
                ) {
                  Text(stringResource(R.string.shell_loading_try_again))
                }
                OutlinedButton(
                  onClick = { showSignOutConfirm = true },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("loading_sign_out_button"),
                ) {
                  Text(stringResource(R.string.shell_sign_out))
                }
              }
            } else {
              Text(
                text = stringResource(R.string.shell_loading_syncing),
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
                title = if (sessionExpired) stringResource(R.string.shell_error_session_expired_title) else stringResource(R.string.shell_error_sync_title),
                message = if (sessionExpired) stringResource(R.string.shell_error_session_expired_message) else state.message,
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
                modifier = Modifier.heightIn(min = 48.dp).testTag("error_sign_in_again_button"),
              ) {
                Text(stringResource(R.string.shell_sign_in_again))
              }
            } else {
              OutlinedButton(
                onClick = { showSignOutConfirm = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("error_sign_out_button"),
              ) {
                Text(stringResource(R.string.shell_error_sign_out_switch))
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
      val ledgerEmployee = data.employees.firstOrNull { it.id == ledgerEmployeeId }
      val selectCompanyFirst = stringResource(R.string.shell_select_company_first)
      val staffProfileMissing = stringResource(R.string.staff_profile_not_set_up)

      LaunchedEffect(company?.id, company?.joinCode, role) {
        if (company != null && role == WorkspaceRole.OWNER) {
          viewModel.ensureCompanyJoinCode(company)
        }
      }

      // Open the screen a tapped push notification points to, then clear it.
      // data, role and company are read after the delay below; keep every one of them an effect key.
      LaunchedEffect(pendingNotificationTarget, role, company?.id, data.companies.size) {
        val target = pendingNotificationTarget ?: return@LaunchedEffect
        if (target.companyId != null && target.companyId != company?.id) {
          // Switch only to a loaded company. Pending, rejected or removed memberships never load.
          if (data.companies.any { it.id == target.companyId }) {
            // They follow the open company, so the owner could pay for the wrong one.
            showRazorpayBillingSheet = false
            viewModel.setPlanLimitHit(false)
            viewModel.selectCompany(target.companyId)
            return@LaunchedEffect // runs again when the company switches
          }
          // A just-approved join can arrive before the joined company loads. When it loads,
          // companies.size changes and restarts this effect; if it does not, stay where we are.
          if (target.type == "JOIN_REQUEST_APPROVED") delay(3_000)
        }
        target.periodKey?.let(viewModel::selectMonthKey)
        // Close any screen that covers the tabs, so the user sees the target.
        showSettings = false
        showRazorpayBillingSheet = false
        showReportsScreen = false
        ledgerEmployeeId = null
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
              "home" -> 0
              // The owner reviews join requests from Home, so open that review there.
              "staff" -> {
                deferredJoinRequestIds = emptySet()
                reviewingJoinRequests = true
                0
              }
              else -> selectedTab
            }
          }
          WorkspaceRole.MANAGER, WorkspaceRole.STAFF -> {
            val approvalsTab = when (target.type) {
              "ATTENDANCE_SUBMITTED" -> 0
              "EXPENSE_SUBMITTED", "APPROVALS_PENDING" -> 1
              "SALARY_APPROVAL_PENDING" -> 2
              else -> null
            }
            if (role == WorkspaceRole.MANAGER && approvalsTab != null) {
              selectedTab = 1
              approvalsTabRequest = approvalsTab to System.currentTimeMillis()
            } else {
              val staffTab = when (target.route) {
                "home" -> 0
                "expenses", "advances" -> 1
                "payroll" -> 2
                "attendance" -> if (target.type == "ATTENDANCE_REJECTED" || target.type == "ATTENDANCE_REMINDER") 0 else 2
                else -> null
              }
              staffTab?.let { selectedTab = staffTabToNavIndex(role, it) }
            }
          }
        }
        target.notificationId?.let { viewModel.markNotificationsRead(listOf(it)) }
        NotificationNavigation.consume()
      }

      // The role can differ in the next company, so an open tab or owner screen must not carry over.
      val switchCompany: (String) -> Unit = { id ->
        viewModel.selectCompany(id)
        selectedTab = 0
        ledgerEmployeeId = null
        showReportsScreen = false
      }

      // Secondary full-screen routes (Owner only) with BackHandler inside each screen
      if (ledgerEmployee != null && role == WorkspaceRole.OWNER) {
        WithRoleBar(role, company) {
          EmployeeLedgerScreen(
            employee = ledgerEmployee,
            data = data,
            onBack = { ledgerEmployeeId = null },
            onOpenPayslip = { rec ->
              viewModel.selectMonthKey(rec.periodKey)
              ledgerEmployeeId = null
              selectedTab = 4
            },
          )
        }
        return
      }

      if (showReportsScreen && role == WorkspaceRole.OWNER) {
        WithRoleBar(role, company) {
          ReportsAndLogsScreen(
            data = data,
            onRetryWhatsApp = { log, newStatus ->
              company?.let { viewModel.retryWhatsAppDelivery(it.id, log, newStatus) }
            },
            onBack = { showReportsScreen = false },
            snackbarHostState = snackbarHostState,
          )
        }
        return
      }

      val activeDestinations = when {
        company == null -> emptyList()
        role == WorkspaceRole.OWNER -> OwnerDestinations
        role == WorkspaceRole.MANAGER -> ManagerDestinations
        else -> StaffDestinations
      }
      val safeTab = if (activeDestinations.isEmpty()) 0 else selectedTab.coerceIn(0, activeDestinations.lastIndex)

      BackHandler(enabled = safeTab != 0) { selectedTab = 0 }
      // Settings replaces the content and hides the tab bar; its own BackHandler closes it.
      val showBars = !showSettings && activeDestinations.isNotEmpty()

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        // NavigationBar pads its items by the side system-bar insets, so the items share less than maxWidth.
        val barInsets = NavigationBarDefaults.windowInsets
        val barDensity = LocalDensity.current
        val barLayoutDirection = LocalLayoutDirection.current
        val barWidth = maxWidth - with(barDensity) {
          (barInsets.getLeft(barDensity, barLayoutDirection) + barInsets.getRight(barDensity, barLayoutDirection)).toDp()
        }
        val destLabels = activeDestinations.map { stringResource(it.labelRes) }

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            if (!useRail && showBars) {
              AppBottomBar(
                destinations = activeDestinations,
                labels = destLabels,
                barWidth = barWidth,
                selectedIndex = safeTab,
                onSelect = { selectedTab = it },
              )
            }
          },
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            if (useRail && showBars) {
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
                        contentDescription = destLabels[index],
                      )
                    },
                    label = { Text(destLabels[index], maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                if (company != null) RoleBar(role = role, companyName = company.name)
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

                val homeTabState = rememberSaveableStateHolder()
                // Every top bar shows the bell and the profile button that opens Settings.
                val bellSlot: @Composable () -> Unit = {
                  NotificationBell(
                    unreadCount = notifications.count { !it.read },
                    onClick = { showNotificationPanel = true },
                  )
                  SettingsProfileButton(
                    onClick = { showSettings = true },
                    memberPlan = company?.takeIf { role == WorkspaceRole.OWNER }
                      ?.let { planStatus(it, data.employees).tier }?.takeIf { it != PlanTier.FREE },
                  )
                }

                when {
                  showSettings -> SettingsScreen(
                    data = data,
                    userName = userName,
                    userEmail = userEmail,
                    onBack = { showSettings = false },
                    onSelectCompany = switchCompany,
                    onOpenJoinCompany = { showJoinCompanySheet = true },
                    onOpenRegisterCompany = { showRegisterCompanySheet = true },
                    onSignOut = { showSignOutConfirm = true },
                    onEditCompany = { showEditCompanySheet = true },
                    onAddBranch = { showAddBranchDialog = true },
                    onOpenBranding = { showBrandingSheet = true },
                    onOpenBilling = { showRazorpayBillingSheet = true },
                    onOpenAppearance = { showAppearanceSheet = true },
                    onShowGuide = {
                      onUpdateAppearance(appearanceConfig.copy(onboardingCompleted = false))
                      showOnboardingTour = true
                    },
                    onEditBranch = { editingBranchId = it.id },
                  )

                  company == null || role == WorkspaceRole.OWNER -> {
                    when (safeTab) {
                      // Keeps Home saveable state (e.g. the invite-shared tick) when the owner switches tabs.
                      0 -> homeTabState.SaveableStateProvider("owner_home") {
                      DashboardScreen(
                        data = data,
                        userEmail = userEmail,
                        onSelectCompany = switchCompany,
                        onOpenRegisterCompany = { showRegisterCompanySheet = true },
                        onOpenJoinCompany = { showJoinCompanySheet = true },
                        onReviewPendingJoinRequests = {
                          deferredJoinRequestIds = emptySet()
                          reviewingJoinRequests = true
                        },
                        onQuickAddEmployee = {
                          if (company != null && planStatus(company, data.employees).isFull) {
                            viewModel.setPlanLimitHit(true)
                          } else {
                            triggerAddEmployee = true
                            selectedTab = 1
                          }
                        },
                        onOpenPlans = { showRazorpayBillingSheet = true },
                        onRecheckPlanPayment = { tx, done ->
                          company?.let { viewModel.recheckPlanPayment(it.id, tx, done) } ?: done(selectCompanyFirst)
                        },
                        // Home items are about today, so open the register on today's date.
                        onNavigateToAttendance = {
                          viewModel.selectAttendanceDate(currentDateIso())
                          selectedTab = 2
                        },
                        onNavigateToAdvances = {
                          financeTabRequest = 0 to System.currentTimeMillis()
                          selectedTab = 3
                        },
                        onNavigateToExpenses = {
                          financeTabRequest = 1 to System.currentTimeMillis()
                          selectedTab = 3
                        },
                        onNavigateToPayroll = { selectedTab = 4 },
                        onOpenPayrollMonth = { monthKey ->
                          viewModel.selectMonthKey(monthKey)
                          selectedTab = 4
                        },
                        onRefresh = viewModel::retryWorkspaceSync,
                        onCancelJoinRequest = { mem, onResult -> viewModel.cancelJoinRequest(mem, onResult) },
                        notificationBell = bellSlot,
                      )
                      }

                      1 -> EmployeesScreen(
                        data = data,
                        onSaveEmployee = { emp, isNew, onResult ->
                          company?.let { viewModel.saveEmployee(it.id, emp, isNew, it.managerUids, onResult = onResult) }
                            ?: onResult(selectCompanyFirst)
                        },
                        onDeleteEmployee = { emp, keepFinancialHistory, onResult ->
                          company?.let { viewModel.deleteEmployee(it, emp, keepFinancialHistory, onResult) } ?: onResult(selectCompanyFirst)
                        },
                        onOpenEmployeeLedger = { emp -> ledgerEmployeeId = emp.id },
                        onOpenPlans = { showRazorpayBillingSheet = true },
                        onPlanLimit = { viewModel.setPlanLimitHit(true) },
                        externalTriggerAdd = triggerAddEmployee,
                        onResetExternalTriggerAdd = { triggerAddEmployee = false },
                        onChangeAccess = { emp, newRole, onResult ->
                          company?.let { viewModel.changeMemberAccess(it, emp, newRole, onResult) } ?: onResult(selectCompanyFirst)
                        },
                        notificationBell = bellSlot,
                      )

                      2 -> AttendanceScreen(
                        data = data,
                        onSelectDate = viewModel::selectAttendanceDate,
                        onMarkAttendance = { rec, onResult ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == rec.employeeId }?.staffUid
                            viewModel.recordAttendance(it.id, rec, it.managerUids, staffUid, onResult = onResult)
                          } ?: onResult(selectCompanyFirst)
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
                        onRejectStaffAttendance = { rec, reason, onResult ->
                          company?.let {
                            viewModel.approveOrRejectAttendance(
                              company = it,
                              record = rec,
                              approve = false,
                              approverRole = WorkspaceRole.OWNER,
                              rejectionReason = reason,
                              onResult = onResult,
                            )
                          } ?: onResult(selectCompanyFirst)
                        },
                        onBulkMark = { status, staff ->
                          company?.let {
                            viewModel.bulkMarkAttendance(
                              companyId = it.id,
                              employees = staff,
                              date = data.selectedAttendanceDate,
                              status = status,
                              companyManagers = it.managerUids,
                            )
                          }
                        },
                        onOpenRangeEntry = { staffIds ->
                          rangeStaffIds = staffIds
                          showRangeSheet = true
                        },
                        onClearAttendance = { rec, onResult ->
                          company?.let { viewModel.deleteAttendance(it.id, rec, onResult) } ?: onResult(selectCompanyFirst)
                        },
                        notificationBell = bellSlot,
                      )

                      3 -> AdvancesExpensesScreen(
                        data = data,
                        onDisburseAdvance = { adv, onResult ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == adv.employeeId }?.staffUid
                            viewModel.disburseAdvance(it.id, adv, it.managerUids, staffUid, onResult = onResult)
                          } ?: onResult(selectCompanyFirst)
                        },
                        onReviewAdvanceRequest = { adv, approve, reason, onResult ->
                          company?.let {
                            viewModel.reviewAdvanceRequest(
                              companyId = it.id,
                              advance = adv,
                              approve = approve,
                              recoveryMode = adv.recoveryMode,
                              installmentAmount = adv.installmentAmount,
                              rejectionReason = reason,
                              onResult = onResult,
                            )
                          } ?: onResult(selectCompanyFirst)
                        },
                        onApproveAdvanceRequest = { adv, amount, fromCurrentMonth, onResult ->
                          company?.let {
                            viewModel.reviewAdvanceRequest(
                              companyId = it.id,
                              advance = adv,
                              approve = true,
                              recoveryMode = adv.recoveryMode,
                              installmentAmount = adv.installmentAmount,
                              approvedAmount = amount,
                              recoverFromCurrentMonth = fromCurrentMonth,
                              onResult = onResult,
                            )
                          } ?: onResult(selectCompanyFirst)
                        },
                        onRecordRepayment = { adv, amt, note, onResult ->
                          company?.let { viewModel.recordManualRepayment(it.id, adv, amt, note, onResult = onResult) }
                            ?: onResult(selectCompanyFirst)
                        },
                        onSubmitExpense = { exp, onResult ->
                          company?.let {
                            val staffUid = data.employees.firstOrNull { e -> e.id == exp.employeeId }?.staffUid
                            viewModel.submitExpense(it, exp, WorkspaceRole.OWNER, staffUid, onResult = onResult)
                          } ?: onResult(selectCompanyFirst)
                        },
                        onApproveExpense = { exp ->
                          company?.let { viewModel.reviewExpense(it.id, exp, approve = true) }
                        },
                        onRejectExpense = { exp, reason, onResult ->
                          company?.let { viewModel.reviewExpense(it.id, exp, approve = false, reason = reason, onResult = onResult) } ?: onResult(selectCompanyFirst)
                        },
                        onCancelAdvance = { adv, onResult ->
                          company?.let { viewModel.cancelAdvance(it.id, adv, onResult) } ?: onResult(selectCompanyFirst)
                        },
                        onDeleteExpense = { exp, onResult ->
                          company?.let { viewModel.deleteExpense(it.id, exp, onResult) } ?: onResult(selectCompanyFirst)
                        },
                        requestedTabEvent = financeTabRequest,
                        notificationBell = bellSlot,
                      )

                      4 -> PayrollScreen(
                        data = data,
                        onSelectMonth = viewModel::selectMonthKey,
                        onGeneratePayroll = { viewModel.generatePayroll(data) },
                        onApplyAdjustment = { rec, adj, onResult -> viewModel.applyPayrollAdjustment(data, rec, adj, onResult) },
                        onOpenAttendance = { selectedTab = 2 },
                        onOpenReports = { showReportsScreen = true },
                        onApproveAllDrafts = { viewModel.approveAllDraftPayroll(data) },
                        onApproveRecord = { rec -> viewModel.approvePayrollRecord(data, rec) },
                        onMarkPaid = { rec, method, onResult -> viewModel.markRecordPaid(data, rec, method, onResult) },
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
                        onReopenRecord = { rec, reason, onResult ->
                          if (company != null) viewModel.reopenPayrollRecord(company.id, rec, reason, onResult)
                          else onResult(selectCompanyFirst)
                        },
                        onCreateCorrection = { rec, amount, reason, onResult ->
                          if (company != null) viewModel.createPayrollCorrection(company.id, rec, amount, reason, onResult)
                          else onResult(selectCompanyFirst)
                        },
                        onDeleteDraft = { rec, onResult ->
                          if (company != null) viewModel.deleteDraftSalary(company.id, rec, onResult)
                          else onResult(selectCompanyFirst)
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
                      0, 2, 3 -> StaffHomeScreen(
                        data = data,
                        userEmail = userEmail,
                        onSelectCompany = switchCompany,
                        onOpenJoinCompany = { showJoinCompanySheet = true },
                        onApplyAttendance = { status, time, lat, lng, addr, selfie, notes, onResult ->
                          val emp = data.myEmployee ?: return@StaffHomeScreen onResult(staffProfileMissing)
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
                        activeTab = navIndexToStaffTab(role, safeTab),
                        notificationBell = bellSlot,
                      )

                      else -> ManagerApprovalsScreen(
                        data = data,
                        requestedTabEvent = approvalsTabRequest,
                        onApproveAttendance = { rec, onResult ->
                          viewModel.approveOrRejectAttendance(
                            company = company,
                            record = rec,
                            approve = true,
                            approverRole = WorkspaceRole.MANAGER,
                            onResult = onResult,
                          )
                        },
                        onRejectAttendance = { rec, reason, onResult ->
                          viewModel.approveOrRejectAttendance(
                            company = company,
                            record = rec,
                            approve = false,
                            approverRole = WorkspaceRole.MANAGER,
                            rejectionReason = reason,
                            onResult = onResult,
                          )
                        },
                        onManagerApproveExpense = { exp, onResult ->
                          viewModel.managerReviewExpense(company, exp, approve = true, onResult = onResult)
                        },
                        onManagerRejectExpense = { exp, reason, onResult ->
                          viewModel.managerReviewExpense(company, exp, approve = false, reason = reason, onResult = onResult)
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
                      onSelectCompany = switchCompany,
                      onOpenJoinCompany = { showJoinCompanySheet = true },
                      onApplyAttendance = { status, time, lat, lng, addr, selfie, notes, onResult ->
                        val emp = data.myEmployee ?: return@StaffHomeScreen onResult(staffProfileMissing)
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
                      activeTab = safeTab,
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
          employees = rangeStaffIds?.let { ids -> data.employees.filter { it.id in ids } } ?: data.employees,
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

      val editingBranch = editingBranchId?.let { id -> data.branches.firstOrNull { it.id == id } }
      if (editingBranch != null && company != null && role == WorkspaceRole.OWNER) {
        AddBranchDialog(
          existing = editingBranch,
          onDismiss = { editingBranchId = null },
          onConfirm = { branch, done ->
            viewModel.updateBranch(company.id, branch) { err ->
              if (err == null) editingBranchId = null
              done(err)
            }
          },
          onDelete = { done -> viewModel.deleteBranch(company.id, editingBranch, done) },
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
          plan = planStatus(company, data.employees),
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
          onRecheckPayment = { tx, done -> viewModel.recheckPlanPayment(company.id, tx, done) },
          onDismiss = { showRazorpayBillingSheet = false },
        )
      }

      if (planLimitHit && company != null && role == WorkspaceRole.OWNER) {
        PlanLimitDialog(
          plan = planStatus(company, data.employees),
          onSeePlans = {
            viewModel.setPlanLimitHit(false)
            showRazorpayBillingSheet = true
          },
          onDismiss = { viewModel.setPlanLimitHit(false) },
        )
      }

      planActivated?.takeIf { it.companyId == company?.id && role == WorkspaceRole.OWNER }?.let { (_, tier, validUntil) ->
        PlanActivatedSheet(
          tier = tier,
          validUntil = validUntil,
          onAddStaff = {
            viewModel.clearPlanActivated()
            showRazorpayBillingSheet = false
            showSettings = false
            triggerAddEmployee = true
            selectedTab = 1
          },
          onDismiss = viewModel::clearPlanActivated,
        )
      }

      // Join-request review (J3): opens only after the owner taps the Home row, and only
      // on Home with nothing else open. "Later" or an empty queue ends the review.
      val pendingToReview = data.pendingJoinRequests.filter { it.id !in deferredJoinRequestIds }
      LaunchedEffect(reviewingJoinRequests, pendingToReview.isEmpty()) {
        if (reviewingJoinRequests && pendingToReview.isEmpty()) reviewingJoinRequests = false
      }
      val ownerIsIdleOnHome = reviewingJoinRequests && selectedTab == 0 && ledgerEmployee == null && !showReportsScreen &&
        !showRegisterCompanySheet && !showJoinCompanySheet && !showEditCompanySheet && !showAddBranchDialog &&
        !showRazorpayBillingSheet && !showAppearanceSheet && !showSignOutConfirm && !showOnboardingTour &&
        !showRangeSheet && !showBrandingSheet && !showNotificationPanel && !showSettings
      val activePendingJoinRequest = if (company != null && role == WorkspaceRole.OWNER && ownerIsIdleOnHome) {
        pendingToReview.firstOrNull()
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
            reviewingJoinRequests = false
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

      // A1: no tour on the no-company screen. The flag stays set, so the tour for the right role
      // shows once the user registers a company or an owner approves their join request.
      if (showOnboardingTour && company != null && !showAppearanceSheet) {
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
  existing: Branch? = null,
  onDelete: ((String?) -> Unit) -> Unit = {},
) {
  var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
  var address by rememberSaveable { mutableStateOf(existing?.address.orEmpty()) }
  var phone by rememberSaveable { mutableStateOf(existing?.phone.orEmpty()) }
  var confirmDelete by remember { mutableStateOf(false) }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by rememberSaveable { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  val nameFocus = remember { FocusRequester() }
  val phoneFocus = remember { FocusRequester() }

  if (existing != null && confirmDelete) {
    ConfirmAndWaitDialog(
      title = stringResource(R.string.shell_branch_delete_title),
      message = stringResource(R.string.shell_branch_delete_message, existing.name),
      confirmLabel = stringResource(R.string.shell_branch_delete),
      confirmTestTag = "confirm_delete_branch",
      onConfirm = onDelete,
      onDismiss = onDismiss,
    )
    return
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(if (existing == null) R.string.shell_branch_dialog_title else R.string.shell_branch_edit_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            if (hasSubmitted) fieldErrors = FormValidators.validateBranchForm(it, phone).fieldErrors
          },
          label = { Text(stringResource(R.string.shell_branch_name_label)) },
          placeholder = { Text(stringResource(R.string.shell_branch_name_placeholder)) },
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
          label = { Text(stringResource(R.string.shell_branch_address_label)) },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            if (hasSubmitted) fieldErrors = FormValidators.validateBranchForm(name, it).fieldErrors
          },
          label = { Text(stringResource(R.string.shell_branch_phone_label)) },
          placeholder = { Text(stringResource(R.string.shell_branch_phone_placeholder)) },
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
            (existing ?: Branch()).copy(
              name = name.trim(),
              address = address.trim().takeIf { it.isNotEmpty() },
              phone = phone.trim().takeIf { it.isNotEmpty() },
            )
          ) { err ->
            isSubmitting = false
            saveError = err
          }
        },
        enabled = !isSubmitting,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_add_branch_button"),
      ) {
        Text(stringResource(if (existing == null) R.string.shell_branch_add else R.string.shell_branch_save))
      }
    },
    dismissButton = {
      // The head office stays, because a company always has one.
      if (existing != null && !existing.isHeadOffice) {
        TextButton(
          onClick = { confirmDelete = true },
          enabled = !isSubmitting,
          modifier = Modifier.heightIn(min = 48.dp).testTag("delete_branch_button"),
        ) {
          Text(stringResource(R.string.shell_branch_delete), color = MaterialTheme.colorScheme.error)
        }
      }
      TextButton(onClick = onDismiss, enabled = !isSubmitting, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.shell_cancel))
      }
    },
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
        text = stringResource(R.string.shell_session_expired_banner),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.weight(1f),
      )
      TextButton(
        onClick = onSignInAgain,
        modifier = Modifier.heightIn(min = 48.dp).testTag("session_expired_sign_in_button"),
      ) {
        Text(
          stringResource(R.string.shell_sign_in_again),
          color = MaterialTheme.colorScheme.onErrorContainer,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

/** The role bar above a full screen that has its own Scaffold. The padding here stops that Scaffold from adding it again. */
@Composable
private fun WithRoleBar(role: WorkspaceRole, company: Company?, content: @Composable () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.background) {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
      if (company != null) RoleBar(role = role, companyName = company.name)
      Box(modifier = Modifier.weight(1f)) { content() }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

