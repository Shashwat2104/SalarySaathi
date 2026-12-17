package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.JoinRequest
import com.example.data.model.UserMembership
import com.example.data.model.currentDateIso
import com.example.data.model.WorkspaceRole
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.screens.AdvancesExpensesScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotificationBell
import com.example.ui.screens.NotificationPanelSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.navigation.navIndexToStaffTab
import com.example.ui.navigation.staffTabToNavIndex
import com.example.ui.theme.SalarySaathiTheme
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.ui.viewmodel.UiState
import com.example.utils.ActionableError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ProductRedesignVerificationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val sampleCompany = Company(
    id = "comp-1",
    userId = "owner-1",
    name = "Sharma Electricals",
    joinCode = "SHARMA42",
  )

  private val sampleEmployee = Employee(
    id = "emp-1",
    employeeCode = "EMP-001",
    name = "Ramesh Kumar",
    mobile = "9876543210",
    role = "Electrician",
    status = EmployeeStatus.ACTIVE.name,
  )

  private fun sampleWorkspaceData(
    selectedAttendanceDate: String = "2026-12-14",
    advances: List<Advance> = emptyList(),
    expenses: List<Expense> = emptyList(),
    auditLogs: List<AuditLog> = emptyList(),
  ): CompanyWorkspaceData = CompanyWorkspaceData(
    currentUserId = "owner-1",
    companies = listOf(sampleCompany),
    selectedCompany = sampleCompany,
    myRole = WorkspaceRole.OWNER,
    employees = listOf(sampleEmployee),
    selectedAttendanceDate = selectedAttendanceDate,
    advances = advances,
    expenses = expenses,
    auditLogs = auditLogs,
  )

  @Test
  fun `humanizeEnumLabel converts raw system enum strings to readable title case`() {
    assertEquals("Payroll Record", humanizeEnumLabel("PAYROLL_RECORD"))
    assertEquals("Salary Paid", humanizeEnumLabel("SALARY_PAID"))
    assertEquals("Attendance Approved", humanizeEnumLabel("ATTENDANCE_APPROVED"))
    assertEquals("Expense", humanizeEnumLabel("EXPENSE"))
    assertEquals("", humanizeEnumLabel("   "))
  }

  @Test
  fun `NotificationPanelSheet shows loading state`() {
    composeRule.setContent {
      SalarySaathiTheme {
        NotificationPanelSheet(
          notificationsState = UiState.Loading,
          onOpen = {},
          onMarkAllRead = {},
          onRetry = {},
          onDismiss = {},
        )
      }
    }
    composeRule.onNodeWithTag("notifications_loading").assertIsDisplayed()
  }

  @Test
  fun `NotificationPanelSheet shows actionable error state and triggers retry`() {
    var retried = false
    composeRule.setContent {
      SalarySaathiTheme {
        NotificationPanelSheet(
          notificationsState = UiState.Error("Unable to reach server."),
          onOpen = {},
          onMarkAllRead = {},
          onRetry = { retried = true },
          onDismiss = {},
        )
      }
    }
    composeRule.onNodeWithTag("notifications_error_banner").assertIsDisplayed()
    composeRule.onNodeWithTag("error_retry_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun `NotificationPanelSheet filters between All and Unread notifications`() {
    val items = listOf(
      AppNotification(id = "n1", title = "Salary Approved", body = "Dec salary approved", read = false),
      AppNotification(id = "n2", title = "Old Alert", body = "Already seen", read = true),
    )
    composeRule.setContent {
      SalarySaathiTheme {
        NotificationPanelSheet(
          notificationsState = UiState.Success(items),
          onOpen = {},
          onMarkAllRead = {},
          onRetry = {},
          onDismiss = {},
        )
      }
    }
    composeRule.onNodeWithText("Salary Approved").assertIsDisplayed()
    composeRule.onNodeWithText("Old Alert").assertIsDisplayed()

    composeRule.onNodeWithTag("notifications_filter_unread").performClick()
    composeRule.onNodeWithText("Salary Approved").assertIsDisplayed()
    composeRule.onNodeWithText("Old Alert").assertDoesNotExist()
  }

  @Test
  fun `ActionableErrorBanner triggers both retry and dismiss callbacks`() {
    var retried = false
    var dismissed = false
    composeRule.setContent {
      SalarySaathiTheme {
        ActionableErrorBanner(
          error = ActionableError(title = "Sync paused", message = "Check connection.", canRetry = true),
          onRetry = { retried = true },
          onDismiss = { dismissed = true },
        )
      }
    }
    composeRule.onNodeWithTag("error_retry_button").performClick()
    composeRule.onNodeWithTag("error_dismiss_button").performClick()
    assertTrue(retried)
    assertTrue(dismissed)
  }

  @Test
  fun `DashboardScreen routes Expenses separately from Advances, renders inline bell, and humanized activity`() {
    var advancesTapped = 0
    var expensesTapped = 0
    val data = sampleWorkspaceData(
      auditLogs = listOf(
        AuditLog(
          id = "log-1",
          entityType = "PAYROLL_RECORD",
          action = "SALARY_PAID",
          summary = "Paid Ramesh Kumar",
        ),
      ),
    )

    composeRule.setContent {
      SalarySaathiTheme {
        DashboardScreen(
          data = data,
          userEmail = "owner@sharma.in",
          onSelectCompany = {},
          onOpenRegisterCompany = {},
          onOpenJoinCompany = {},
          onReviewPendingJoinRequests = {},
          onQuickAddEmployee = {},
          onNavigateToAttendance = {},
          onNavigateToAdvances = { advancesTapped++ },
          onNavigateToExpenses = { expensesTapped++ },
          onNavigateToPayroll = {},
          notificationBell = { NotificationBell(unreadCount = 2, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    // Settings items moved off Home (issue 15, step S1).
    composeRule.onNodeWithTag("share_invite_code_button").assertDoesNotExist()
    composeRule.onNodeWithTag("sign_out_button").assertDoesNotExist()

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_advances"))
    composeRule.onNodeWithTag("quick_advances").performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_expenses"))
    composeRule.onNodeWithTag("quick_expenses").performClick()
    assertEquals(1, advancesTapped)
    assertEquals(1, expensesTapped)

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Payroll record • salary paid"))
    composeRule.onNodeWithText("Payroll record • salary paid").assertIsDisplayed()
    composeRule.onNodeWithText("PAYROLL_RECORD • SALARY_PAID").assertDoesNotExist()
  }

  @Test
  fun `SettingsScreen shows owner setup with share code, branches, and confirmed sign-out`() {
    var signOutTapped = 0
    var billingTapped = 0
    val data = sampleWorkspaceData().copy(
      branches = listOf(Branch(id = "br-1", name = "Main Shop", address = "MG Road, Pune", isHeadOffice = true)),
    )
    composeRule.setContent {
      SalarySaathiTheme {
        SettingsScreen(
          data = data,
          userName = "Anil Sharma",
          userEmail = "owner@sharma.in",
          onBack = {},
          onSelectCompany = {},
          onOpenJoinCompany = {},
          onOpenRegisterCompany = {},
          onSignOut = { signOutTapped++ },
          onEditCompany = {},
          onAddBranch = {},
          onOpenBranding = {},
          onOpenBilling = { billingTapped++ },
          onOpenAppearance = {},
          onShowGuide = {},
        )
      }
    }

    composeRule.onNodeWithTag("settings_sign_out_button").performClick()
    assertEquals(1, signOutTapped)
    composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("share_invite_code_button"))
    composeRule.onNodeWithTag("share_invite_code_button").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Main Shop"))
    composeRule.onNodeWithText("Head office • MG Road, Pune").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("razorpay_billing_card"))
    composeRule.onNodeWithTag("razorpay_billing_card").performClick()
    assertEquals(1, billingTapped)
    composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_notifications_row"))
    composeRule.onNodeWithTag("settings_notifications_row").assertIsDisplayed()
  }

  @Test
  fun `SettingsScreen hides owner setup from staff`() {
    val data = sampleWorkspaceData().copy(myRole = WorkspaceRole.STAFF)
    composeRule.setContent {
      SalarySaathiTheme {
        SettingsScreen(
          data = data,
          userName = "Ramesh Kumar",
          userEmail = "ramesh@sharma.in",
          onBack = {},
          onSelectCompany = {},
          onOpenJoinCompany = {},
          onOpenRegisterCompany = {},
          onSignOut = {},
          onEditCompany = {},
          onAddBranch = {},
          onOpenBranding = {},
          onOpenBilling = {},
          onOpenAppearance = {},
          onShowGuide = {},
        )
      }
    }
    composeRule.onNodeWithTag("settings_sign_out_button").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_register_company"))
    composeRule.onNodeWithTag("settings_register_company").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_edit_company").assertDoesNotExist()
    composeRule.onNodeWithTag("share_invite_code_button").assertDoesNotExist()
    composeRule.onNodeWithTag("razorpay_billing_card").assertDoesNotExist()
  }

  @Test
  fun `AttendanceScreen formats register date for humans instead of raw ISO`() {
    val pendingRec = com.example.data.model.AttendanceRecord(
      id = "emp-1_2026-12-14",
      employeeId = "emp-1",
      employeeName = "Ramesh Kumar",
      date = "2026-12-14",
      monthKey = "2026-12",
      status = com.example.data.model.AttendanceStatus.PRESENT.name,
      approvalStatus = com.example.data.model.AttendanceApprovalStatus.PENDING_APPROVAL.name,
    )
    // Bulk marking skips pending records, so the bulk button needs one unmarked staff member to show.
    val unmarked = sampleEmployee.copy(id = "emp-2", employeeCode = "EMP-002", name = "Suresh Patel")
    val data = sampleWorkspaceData(selectedAttendanceDate = "2026-12-14").copy(
      employees = listOf(sampleEmployee, unmarked),
      attendance = listOf(pendingRec),
    )
    composeRule.setContent {
      SalarySaathiTheme {
        AttendanceScreen(
          data = data,
          onSelectDate = {},
          onMarkAttendance = { _, done -> done(null) },
          onApproveStaffAttendance = {},
          onRejectStaffAttendance = { _, _, _ -> },
          onBulkMark = { _, _ -> },
          onOpenRangeEntry = {},
          notificationBell = { NotificationBell(unreadCount = 0, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    composeRule.onNodeWithText("14 Dec 2026").assertIsDisplayed()
    composeRule.onNodeWithText("2026-12-14").assertDoesNotExist()
    composeRule.onNodeWithTag("bulk_mark_present_button").assertIsDisplayed()
    composeRule.onAllNodes(hasText("Weekly off"))[0].assertIsDisplayed()
    composeRule.onNodeWithTag("open_attendance_range_button").assertIsDisplayed()

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Daily Register • 14 Dec 2026", ignoreCase = true))
    composeRule.onNodeWithText("Daily Register • 14 Dec 2026", ignoreCase = true).assertIsDisplayed()
    composeRule.onNodeWithText("Daily Register • 2026-12-14", ignoreCase = true).assertDoesNotExist()
  }

  @Test
  fun `AdvancesExpensesScreen honors requestedTabEvent to open Expenses directly and filters by status`() {
    val data = sampleWorkspaceData(
      expenses = listOf(
        Expense(
          id = "exp-1",
          employeeId = "emp-1",
          employeeName = "Ramesh Kumar",
          description = "Diesel generator fuel",
          amount = 450.0,
          status = ExpenseStatus.APPROVED.name,
        ),
        Expense(
          id = "exp-2",
          employeeId = "emp-1",
          employeeName = "Ramesh Kumar",
          description = "Hardware bolts",
          amount = 200.0,
          status = ExpenseStatus.PENDING_OWNER.name,
        ),
      ),
    )

    composeRule.setContent {
      SalarySaathiTheme {
        AdvancesExpensesScreen(
          data = data,
          onDisburseAdvance = { _, done -> done(null) },
          onReviewAdvanceRequest = { _, _, _, _ -> },
          onApproveAdvanceRequest = { _, _, _, done -> done(null) },
          onRecordRepayment = { _, _, _, done -> done(null) },
          onSubmitExpense = { _, done -> done(null) },
          onApproveExpense = {},
          onRejectExpense = { _, _, _ -> },
          requestedTabEvent = 1 to 100L,
          notificationBell = { NotificationBell(unreadCount = 1, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    composeRule.onNodeWithTag("add_expense_fab").assertIsDisplayed()
    composeRule.onNodeWithText("Pending review").assertIsDisplayed()

    // Filter to Approved only
    composeRule.onNodeWithTag("expenses_filter_approved").performScrollTo().performClick()
    composeRule.onNodeWithText("Miscellaneous • Diesel generator fuel").assertIsDisplayed()
    composeRule.onNodeWithText("Miscellaneous • Hardware bolts").assertDoesNotExist()

    // Filter to Rejected (empty -> offers Show all recovery CTA)
    composeRule.onNodeWithTag("expenses_filter_rejected").performScrollTo().performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Show all"))
    composeRule.onNodeWithText("No expenses in this filter").assertIsDisplayed()
    composeRule.onNodeWithText("Show all").performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Miscellaneous • Hardware bolts"))
    composeRule.onNodeWithText("Miscellaneous • Hardware bolts").assertIsDisplayed()
  }

  @Test
  fun `DisburseAdvanceSheet stays open with inline error on save failure and preserves input`() {
    var shouldFail = true
    val data = sampleWorkspaceData(
      advances = listOf(
        Advance(
          id = "adv-1",
          employeeId = "emp-1",
          employeeName = "Ramesh Kumar",
          amount = 2000.0,
          remainingBalance = 2000.0,
          status = AdvanceStatus.ACTIVE.name,
        ),
      ),
    )

    composeRule.setContent {
      SalarySaathiTheme {
        AdvancesExpensesScreen(
          data = data,
          onDisburseAdvance = { _, onResult ->
            if (shouldFail) onResult("Network timed out. Please retry.") else onResult(null)
          },
          onReviewAdvanceRequest = { _, _, _, _ -> },
          onApproveAdvanceRequest = { _, _, _, done -> done(null) },
          onRecordRepayment = { _, _, _, done -> done(null) },
          onSubmitExpense = { _, done -> done(null) },
          onApproveExpense = {},
          onRejectExpense = { _, _, _ -> },
        )
      }
    }

    composeRule.onNodeWithTag("add_advance_fab").performClick()
    composeRule.onNodeWithTag("advance_amount_input").performTextInput("1500")
    composeRule.onNodeWithTag("advance_installment_input").performScrollTo().performTextInput("500")
    composeRule.onNodeWithTag("save_advance_button").performScrollTo().performClick()

    // Sheet remains open and shows inline save error instead of losing typed input
    composeRule.onNodeWithTag("advance_save_error").assertIsDisplayed()
    composeRule.onNodeWithText("Network timed out. Please retry.").assertIsDisplayed()
    composeRule.onNodeWithTag("advance_amount_input").assertIsDisplayed()

    // Retry succeeds -> sheet dismisses cleanly
    shouldFail = false
    composeRule.onNodeWithTag("save_advance_button").performScrollTo().performClick()
    composeRule.onNodeWithTag("advance_save_error").assertDoesNotExist()
  }

  @Test
  fun `Advance with fixed installment plan needs an installment amount`() {
    var disbursed = false
    composeRule.setContent {
      SalarySaathiTheme {
        AdvancesExpensesScreen(
          data = sampleWorkspaceData(),
          onDisburseAdvance = { _, onResult -> disbursed = true; onResult(null) },
          onReviewAdvanceRequest = { _, _, _, _ -> },
          onApproveAdvanceRequest = { _, _, _, done -> done(null) },
          onRecordRepayment = { _, _, _, done -> done(null) },
          onSubmitExpense = { _, done -> done(null) },
          onApproveExpense = {},
          onRejectExpense = { _, _, _ -> },
        )
      }
    }

    composeRule.onNodeWithTag("add_advance_fab").performClick()
    composeRule.onNodeWithTag("advance_amount_input").performTextInput("1500")
    composeRule.onNodeWithTag("save_advance_button").performScrollTo().performClick()

    composeRule.onNodeWithText("Enter the monthly installment amount.").assertExists()
    assertTrue("A blank installment must not save the advance", !disbursed)
  }

  @Test
  fun `staff tabs map to bottom bar items for staff and manager`() {
    // Staff bar: Today, Requests, History. Manager bar: Today, Approvals, Requests, History.
    (0..2).forEach { tab ->
      assertEquals(tab, staffTabToNavIndex(WorkspaceRole.STAFF, tab))
      assertEquals(tab, navIndexToStaffTab(WorkspaceRole.STAFF, tab))
    }
    assertEquals(listOf(0, 2, 3), (0..2).map { staffTabToNavIndex(WorkspaceRole.MANAGER, it) })
    assertEquals(listOf(0, 1, 2), listOf(0, 2, 3).map { navIndexToStaffTab(WorkspaceRole.MANAGER, it) })
  }

  private fun setDashboard(
    data: CompanyWorkspaceData,
    onReviewJoin: () -> Unit = {},
    onAddStaff: () -> Unit = {},
    onAdvances: () -> Unit = {},
    onExpenses: () -> Unit = {},
    onRefresh: () -> Unit = {},
  ) {
    composeRule.setContent {
      SalarySaathiTheme {
        DashboardScreen(
          data = data,
          userEmail = "user@sharma.in",
          onSelectCompany = {},
          onOpenRegisterCompany = {},
          onOpenJoinCompany = {},
          onReviewPendingJoinRequests = onReviewJoin,
          onQuickAddEmployee = onAddStaff,
          onNavigateToAttendance = {},
          onNavigateToAdvances = onAdvances,
          onNavigateToExpenses = onExpenses,
          onNavigateToPayroll = {},
          onRefresh = onRefresh,
        )
      }
    }
  }

  @Test
  fun `new owner Home shows the first-run checklist and hides it when setup is done`() {
    var addStaffTapped = 0
    setDashboard(sampleWorkspaceData().copy(employees = emptyList()), onAddStaff = { addStaffTapped++ })

    composeRule.onNodeWithTag("first_run_checklist").assertIsDisplayed()
    composeRule.onNodeWithText("Add your first staff member").assertIsDisplayed()
    composeRule.onNodeWithTag("checklist_add_staff").performClick()
    assertEquals(1, addStaffTapped)
    // Nothing needs action for an empty company.
    composeRule.onNodeWithTag("home_needs_action").assertDoesNotExist()
  }

  @Test
  fun `owner Home hides the checklist once staff, invite and attendance are done`() {
    val linked = sampleEmployee.copy(staffUid = "staff-1")
    setDashboard(
      sampleWorkspaceData().copy(
        employees = listOf(linked),
        attendance = listOf(AttendanceRecord(id = "att-1", employeeId = linked.id, date = currentDateIso())),
      ),
    )
    composeRule.onNodeWithTag("first_run_checklist").assertDoesNotExist()
  }

  @Test
  fun `Needs your action lists waiting items and opens the right place`() {
    var joinTapped = 0
    var expensesTapped = 0
    var advancesTapped = 0
    val data = sampleWorkspaceData(
      expenses = listOf(
        Expense(id = "exp-9", employeeId = "emp-1", amount = 120.0, status = ExpenseStatus.PENDING_OWNER.name),
      ),
      advances = listOf(
        Advance(id = "adv-9", employeeId = "emp-1", status = AdvanceStatus.PENDING_OWNER.name),
      ),
    ).copy(joinRequests = listOf(JoinRequest(id = "jr-1", requesterName = "Suresh", status = "PENDING")))
    setDashboard(
      data,
      onReviewJoin = { joinTapped++ },
      onExpenses = { expensesTapped++ },
      onAdvances = { advancesTapped++ },
    )

    composeRule.onNodeWithTag("home_needs_action").assertIsDisplayed()
    composeRule.onNodeWithText("1 person wants to join").assertIsDisplayed()
    composeRule.onNodeWithTag("pending_join_requests_banner").performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("home_action_expenses"))
    composeRule.onNodeWithTag("home_action_expenses").performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("home_action_advances"))
    composeRule.onNodeWithTag("home_action_advances").performClick()
    assertEquals(1, joinTapped)
    assertEquals(1, expensesTapped)
    assertEquals(1, advancesTapped)
  }

  @Test
  fun `no-company screen shows a waiting card in plain words and equal join and register choices`() {
    var refreshed = 0
    val data = CompanyWorkspaceData(
      currentUserId = "user-2",
      myMemberships = listOf(
        UserMembership(id = "m-1", companyName = "Sharma Electricals", joinCode = "SHARMA42", role = WorkspaceRole.MANAGER.name),
        UserMembership(id = "m-2", companyName = "Gupta Traders", joinCode = "GUPTA1", status = "REJECTED"),
      ),
    )
    setDashboard(data, onRefresh = { refreshed++ })

    composeRule.onNodeWithText("Waiting for Sharma Electricals to approve you").assertIsDisplayed()
    composeRule.onNodeWithText("You asked to join as a manager. You will get a notice when the owner approves.").assertIsDisplayed()
    composeRule.onNodeWithText("MANAGER", substring = true).assertDoesNotExist()
    composeRule.onNodeWithTag("join_waiting_refresh_button").performClick()
    assertEquals(1, refreshed)

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("join_try_another_code_button"))
    composeRule.onNodeWithText("Gupta Traders did not approve your request").assertIsDisplayed()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("register_first_company_button"))
    composeRule.onNodeWithTag("register_first_company_button").assertIsDisplayed()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("join_company_button"))
    composeRule.onNodeWithTag("join_company_button").assertIsDisplayed()
  }
}
