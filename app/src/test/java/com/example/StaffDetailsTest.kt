package com.example

import com.example.data.model.Employee
import com.example.domain.FormValidators
import com.example.ui.screens.STAFF_NO_BRANCH
import com.example.ui.screens.filterStaffByBranch
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffDetailsTest {

  private fun errors(dob: String = "", name: String = "", relation: String = "", phone: String = "") =
    FormValidators.validateEmployeeForm(
      name = "Ramesh", mobile = "9876543210", whatsapp = "", employmentType = "DAILY", wageOrSalary = "650",
      employeeCode = "EMP-001", otRate = "", joiningDate = "2026-01-01", effectiveDate = "2026-01-01",
      upiId = "", bankAccount = "", ifsc = "",
      dateOfBirth = dob, emergencyContactName = name, emergencyContactRelation = relation, emergencyContactPhone = phone,
    ).fieldErrors.keys

  @Test
  fun `Personal details are optional and wrong values are rejected`() {
    assertEquals(emptySet<String>(), errors())
    assertEquals(emptySet<String>(), errors("1995-04-20", "Sita", "Wife", "+91 98765 43210"))
    assertEquals(setOf("dateOfBirth"), errors(dob = "2999-01-01"))
    assertEquals(
      setOf("emergencyContactName", "emergencyContactRelation", "emergencyContactPhone"),
      errors(name = "a".repeat(121), relation = "a".repeat(61), phone = "12345"),
    )
  }

  @Test
  fun `A cleared personal detail is deleted on update and left out on create`() {
    val emp = Employee(name = "Ramesh", bloodGroup = "O+", emergencyContactPhone = " ")
    assertEquals("O+", emp.toUpdateMap()["bloodGroup"])
    assertEquals(FieldValue.delete(), emp.toUpdateMap()["emergencyContactPhone"])
    val created = emp.toCreateMap("o1", "c1")
    assertEquals("O+", created["bloodGroup"])
    assertFalse("emergencyContactPhone" in created)
  }

  @Test
  fun `Branch filter finds staff without a branch or with a deleted branch`() {
    val a = Employee(id = "a", branchId = "b1")
    val none = Employee(id = "n")
    val deleted = Employee(id = "d", branchId = "gone")
    val all = listOf(a, none, deleted)
    val ids = setOf("b1", "b2")
    assertEquals(all, filterStaffByBranch(all, ids, null))
    assertEquals(listOf(a), filterStaffByBranch(all, ids, "b1"))
    assertEquals(listOf(none, deleted), filterStaffByBranch(all, ids, STAFF_NO_BRANCH))
    assertTrue(filterStaffByBranch(all, ids, "b2").isEmpty())
  }
}
