package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AttendanceStatus
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.WorkspaceRole
import com.example.ui.screens.AttendanceScreen
import com.example.ui.theme.SalarySaathiTheme
import com.example.ui.viewmodel.CompanyWorkspaceData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bulk attendance must mark only the staff of the chosen branch, and never follow the search text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h891dp-xxhdpi")
class AttendanceBranchScopeTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val company = Company(id = "comp-1", userId = "owner-1", name = "Sharma Electricals")

  private fun staff(id: String, name: String, branchId: String?) = Employee(
    id = id,
    employeeCode = id,
    name = name,
    branchId = branchId,
    employmentType = EmploymentType.DAILY.name,
    status = EmployeeStatus.ACTIVE.name,
  )

  private var data by mutableStateOf(
    CompanyWorkspaceData(
      currentUserId = "owner-1",
      companies = listOf(company),
      selectedCompany = company,
      myRole = WorkspaceRole.OWNER,
      branches = listOf(Branch(id = "b1", name = "Main Shop"), Branch(id = "b2", name = "Godown")),
      employees = listOf(staff("e1", "Ramesh", "b1"), staff("e2", "Suresh", "b2"), staff("e3", "Mahesh", null)),
      selectedAttendanceDate = "2026-12-14",
    ),
  )
  private val marked = mutableListOf<Pair<String, List<String>>>()
  private val ranges = mutableListOf<List<String>?>()

  private fun show() = composeRule.setContent {
    SalarySaathiTheme {
      AttendanceScreen(
        data = data,
        onSelectDate = {},
        onMarkAttendance = { _, done -> done(null) },
        onApproveStaffAttendance = {},
        onRejectStaffAttendance = { _, _, _ -> },
        onBulkMark = { status, staff -> marked += status to staff.map { it.id } },
        onOpenRangeEntry = { ranges += it },
      )
    }
  }

  @Test
  fun `holiday and date range follow the branch filter`() {
    show()
    composeRule.onNodeWithTag("attendance_branch_b2").performScrollTo().performClick()
    composeRule.onNodeWithText("0 of 1 marked").assertIsDisplayed()
    composeRule.onNodeWithTag("open_attendance_range_button").performClick()
    composeRule.onNodeWithTag("bulk_holiday_button").performClick()
    composeRule.onNodeWithText("Branch: Godown.", substring = true).assertIsDisplayed()
    composeRule.onNodeWithText("Holiday is a paid day for daily-wage staff.", substring = true).assertIsDisplayed()
    composeRule.onNodeWithText("Mark holiday").performClick()

    assertEquals(listOf(AttendanceStatus.HOLIDAY.name to listOf("e2")), marked.toList())
    assertEquals(listOf<List<String>?>(listOf("e2")), ranges.toList())
  }

  @Test
  fun `staff without a branch can be found, and a deleted branch falls back to all`() {
    show()
    composeRule.onNodeWithTag("attendance_branch_none").performScrollTo().performClick()
    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("register_filter_all"))
    composeRule.onNodeWithText("All 1").assertIsDisplayed()

    composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("branch_chip_row"))
    composeRule.onNodeWithTag("attendance_branch_b2").performScrollTo().performClick()
    composeRule.runOnIdle { data = data.copy(branches = listOf(Branch(id = "b1", name = "Main Shop"), Branch(id = "b3", name = "Site"))) }
    composeRule.onNodeWithText("0 of 3 marked").assertIsDisplayed()
  }

  @Test
  fun `search turns the bulk buttons off`() {
    show()
    composeRule.onNodeWithTag("search_attendance_input").performTextInput("rame")
    listOf("bulk_mark_present_button", "bulk_weekly_off_button", "bulk_holiday_button", "open_attendance_range_button").forEach {
      composeRule.onNodeWithTag(it).assertIsNotEnabled()
    }
    composeRule.onNodeWithTag("bulk_search_note").assertIsDisplayed()
    composeRule.onNodeWithText("Suresh").assertDoesNotExist()
  }
}
