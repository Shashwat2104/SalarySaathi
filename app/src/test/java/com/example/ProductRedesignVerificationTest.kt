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
import com.example.data.model.AuditLog
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.WorkspaceRole
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.humanizeEnumLabel
import com.example.ui.screens.AdvancesExpensesScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotificationBell
import com.example.ui.screens.NotificationPanelSheet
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
  fun `DashboardScreen routes Expenses separately from Advances, renders inline bell, share code, and humanized activity`() {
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
          onOpenCompanySettings = {},
          onOpenAddBranch = {},
          onQuickAddEmployee = {},
          onNavigateToAttendance = {},
          onNavigateToAdvances = { advancesTapped++ },
          onNavigateToExpenses = { expensesTapped++ },
          onNavigateToPayroll = {},
          onOpenReports = {},
          onOpenRazorpayBilling = {},
          onOpenAppearanceSettings = {},
          onOpenBranding = {},
          onSignOut = {},
          notificationBell = { NotificationBell(unreadCount = 2, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("share_invite_code_button"))
    composeRule.onNodeWithTag("share_invite_code_button").assertIsDisplayed()

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_advances"))
    composeRule.onNodeWithTag("quick_advances").performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_expenses"))
    composeRule.onNodeWithTag("quick_expenses").performClick()
    assertEquals(1, advancesTapped)
    assertEquals(1, expensesTapped)

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Payroll Record • Salary Paid"))
    composeRule.onNodeWithText("Payroll Record • Salary Paid").assertIsDisplayed()
    composeRule.onNodeWithText("PAYROLL_RECORD • SALARY_PAID").assertDoesNotExist()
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
    val data = sampleWorkspaceData(selectedAttendanceDate = "2026-12-14").copy(
      attendance = listOf(pendingRec),
    )
    composeRule.setContent {
      SalarySaathiTheme {
        AttendanceScreen(
          data = data,
          onSelectDate = {},
          onMarkAttendance = {},
          onApproveStaffAttendance = {},
          onRejectStaffAttendance = { _, _ -> },
          onBulkMark = {},
          onOpenRangeEntry = {},
          notificationBell = { NotificationBell(unreadCount = 0, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    composeRule.onNodeWithText("14 Dec 2026").assertIsDisplayed()
    composeRule.onNodeWithText("2026-12-14").assertDoesNotExist()
    composeRule.onNodeWithTag("bulk_mark_present_button").assertIsDisplayed()
    composeRule.onAllNodes(hasText("Weekly Off"))[0].assertIsDisplayed()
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
          onReviewAdvanceRequest = { _, _, _ -> },
          onApproveAdvanceRequest = { _, _, _ -> },
          onRecordRepayment = { _, _, _, done -> done(null) },
          onSubmitExpense = { _, done -> done(null) },
          onApproveExpense = {},
          onRejectExpense = { _, _ -> },
          requestedTabEvent = 1 to 100L,
          notificationBell = { NotificationBell(unreadCount = 1, onClick = {}) },
        )
      }
    }

    composeRule.onNodeWithTag("notification_bell").assertIsDisplayed()
    composeRule.onNodeWithTag("add_expense_fab").assertIsDisplayed()
    composeRule.onNodeWithText("Pending Review").assertIsDisplayed()

    // Filter to Approved only
    composeRule.onNodeWithTag("expenses_filter_approved").performScrollTo().performClick()
    composeRule.onNodeWithText("Miscellaneous • Diesel generator fuel").assertIsDisplayed()
    composeRule.onNodeWithText("Miscellaneous • Hardware bolts").assertDoesNotExist()

    // Filter to Rejected (empty -> offers Show All recovery CTA)
    composeRule.onNodeWithTag("expenses_filter_rejected").performScrollTo().performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Show All"))
    composeRule.onNodeWithText("No expenses in this filter").assertIsDisplayed()
    composeRule.onNodeWithText("Show All").performClick()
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
          onReviewAdvanceRequest = { _, _, _ -> },
          onApproveAdvanceRequest = { _, _, _ -> },
          onRecordRepayment = { _, _, _, done -> done(null) },
          onSubmitExpense = { _, done -> done(null) },
          onApproveExpense = {},
          onRejectExpense = { _, _ -> },
        )
      }
    }

    composeRule.onNodeWithTag("add_advance_fab").performClick()
    composeRule.onNodeWithTag("advance_amount_input").performTextInput("1500")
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
}
