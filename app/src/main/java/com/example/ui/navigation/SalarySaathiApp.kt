package com.example.ui.navigation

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.example.R
import com.example.auth.GoogleAuthHelper
import com.example.data.model.Branch
import com.example.data.model.Employee
import com.example.data.repository.SalarySaathiRepository
import com.example.ui.screens.AdvancesExpensesScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompanyFormSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeeLedgerScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.PayrollScreen
import com.example.ui.screens.ReportsAndLogsScreen
import com.example.ui.viewmodel.SalarySaathiViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private data class NavDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private val PrimaryDestinations = listOf(
  NavDestination("dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
  NavDestination("staff", "Staff", Icons.Filled.Groups, Icons.Outlined.Groups),
  NavDestination("attendance", "Attend", Icons.Filled.EventAvailable, Icons.Outlined.EventAvailable),
  NavDestination("finance", "Finance", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
  NavDestination("payroll", "Payroll", Icons.Filled.CurrencyRupee, Icons.Outlined.CurrencyRupee),
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun SalarySaathiApp(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      AuthenticatedWorkspace(
        currentUserId = user.uid,
        userEmail = user.email ?: "owner@salarysaathi.app",
      )
    }
  }
}

@Composable
private fun AuthenticatedWorkspace(
  currentUserId: String,
  userEmail: String,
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

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(feedback) {
    feedback?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearFeedback()
    }
  }

  var selectedTab by remember { mutableIntStateOf(0) }
  var showRegisterCompanySheet by remember { mutableStateOf(false) }
  var showEditCompanySheet by remember { mutableStateOf(false) }
  var showAddBranchDialog by remember { mutableStateOf(false) }
  var triggerAddEmployee by remember { mutableStateOf(false) }
  var ledgerEmployee by remember { mutableStateOf<Employee?>(null) }
  var showReportsScreen by remember { mutableStateOf(false) }

  when (val state = uiState) {
    is UiState.Loading -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator()
          Text("Loading SalarySaathi Ledger...", style = MaterialTheme.typography.bodyMedium)
        }
      }
    }

    is UiState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Unable to sync workspace", style = MaterialTheme.typography.titleLarge)
          Text(
            state.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
          Button(
            onClick = {
              GoogleAuthHelper.signOut(credentialManager, scope)
            }
          ) {
            Text("Sign Out & Retry")
          }
        }
      }
    }

    is UiState.Success -> {
      val data = state.data
      val company = data.selectedCompany

      // Secondary full-screen routes with BackHandler inside each screen
      if (ledgerEmployee != null) {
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

      if (showReportsScreen) {
        ReportsAndLogsScreen(
          data = data,
          onRetryWhatsApp = { log ->
            company?.let { viewModel.retryWhatsAppDelivery(it.id, log) }
          },
          onBack = { showReportsScreen = false },
        )
        return
      }

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            if (!useRail && company != null) {
              NavigationBar {
                PrimaryDestinations.forEachIndexed { index, dest ->
                  NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    icon = {
                      Icon(
                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label,
                      )
                    },
                    label = { Text(dest.label, maxLines = 1) },
                    modifier = Modifier.testTag("nav_${dest.route}"),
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
            if (useRail && company != null) {
              NavigationRail(modifier = Modifier.fillMaxHeight()) {
                Spacer(Modifier.size(12.dp))
                PrimaryDestinations.forEachIndexed { index, dest ->
                  NavigationRailItem(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    icon = {
                      Icon(
                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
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

                when (selectedTab) {
                  0 -> DashboardScreen(
                    data = data,
                    userEmail = userEmail,
                    onSelectCompany = viewModel::selectCompany,
                    onOpenRegisterCompany = { showRegisterCompanySheet = true },
                    onOpenCompanySettings = { showEditCompanySheet = true },
                    onOpenAddBranch = { showAddBranchDialog = true },
                    onQuickAddEmployee = {
                      triggerAddEmployee = true
                      selectedTab = 1
                    },
                    onNavigateToAttendance = { selectedTab = 2 },
                    onNavigateToAdvances = { selectedTab = 3 },
                    onNavigateToPayroll = { selectedTab = 4 },
                    onOpenReports = { showReportsScreen = true },
                    onSignOut = { GoogleAuthHelper.signOut(credentialManager, scope) },
                  )

                  1 -> EmployeesScreen(
                    data = data,
                    onSaveEmployee = { emp, isNew ->
                      company?.let { viewModel.saveEmployee(it.id, emp, isNew) }
                    },
                    onOpenEmployeeLedger = { emp -> ledgerEmployee = emp },
                    externalTriggerAdd = triggerAddEmployee,
                    onResetExternalTriggerAdd = { triggerAddEmployee = false },
                  )

                  2 -> AttendanceScreen(
                    data = data,
                    onSelectDate = viewModel::selectAttendanceDate,
                    onMarkAttendance = { rec ->
                      company?.let { viewModel.recordAttendance(it.id, rec) }
                    },
                    onBulkMark = { status ->
                      company?.let {
                        viewModel.bulkMarkAttendance(it.id, data.employees, data.selectedAttendanceDate, status)
                      }
                    },
                  )

                  3 -> AdvancesExpensesScreen(
                    data = data,
                    onDisburseAdvance = { adv ->
                      company?.let { viewModel.disburseAdvance(it.id, adv) }
                    },
                    onRecordRepayment = { adv, amt, note ->
                      company?.let { viewModel.recordManualRepayment(it.id, adv, amt, note) }
                    },
                    onSubmitExpense = { exp ->
                      company?.let { viewModel.submitExpense(it.id, exp) }
                    },
                    onApproveExpense = { exp ->
                      company?.let { viewModel.reviewExpense(it.id, exp, approve = true) }
                    },
                    onRejectExpense = { exp, reason ->
                      company?.let { viewModel.reviewExpense(it.id, exp, approve = false, reason = reason) }
                    },
                  )

                  4 -> PayrollScreen(
                    data = data,
                    onSelectMonth = viewModel::selectMonthKey,
                    onGeneratePayroll = { viewModel.generatePayroll(data) },
                    onApplyAdjustment = { rec, adj -> viewModel.applyPayrollAdjustment(data, rec, adj) },
                    onApprovePayroll = { viewModel.approvePayroll(data) },
                    onMarkPaid = { rec, method -> viewModel.markRecordPaid(data, rec, method) },
                    onReverseRecord = { rec, reason ->
                      company?.let { viewModel.reversePayrollRecord(it.id, rec, reason) }
                    },
                    onLogPayslipDispatch = { rec, fileName, preview, status ->
                      company?.let {
                        viewModel.logPayslipDispatch(it.id, rec, fileName, preview, status)
                      }
                    },
                  )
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
          onSave = { comp, branchName ->
            viewModel.registerCompany(comp, branchName)
            showRegisterCompanySheet = false
          },
        )
      }

      if (showEditCompanySheet && company != null) {
        CompanyFormSheet(
          existingCompany = company,
          onDismiss = { showEditCompanySheet = false },
          onSave = { comp, _ ->
            viewModel.updateCompany(comp)
            showEditCompanySheet = false
          },
        )
      }

      if (showAddBranchDialog && company != null) {
        AddBranchDialog(
          onDismiss = { showAddBranchDialog = false },
          onConfirm = { branch ->
            viewModel.addBranch(company.id, branch)
            showAddBranchDialog = false
          },
        )
      }
    }
  }
}

@Composable
private fun AddBranchDialog(
  onDismiss: () -> Unit,
  onConfirm: (Branch) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Branch / Worksite") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Branch / Site Name *") },
          singleLine = true,
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text("Address") },
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("Contact Phone") },
          singleLine = true,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(
            Branch(
              name = name.trim(),
              address = address.trim().takeIf { it.isNotEmpty() },
              phone = phone.trim().takeIf { it.isNotEmpty() },
              isHeadOffice = false,
            )
          )
        },
        enabled = name.isNotBlank(),
      ) {
        Text("Add Branch")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
