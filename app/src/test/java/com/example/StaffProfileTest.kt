package com.example

import com.example.data.model.Employee
import com.example.utils.BiodataPdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffProfileTest {

  @Test
  fun emptyDetailsGiveNoRowsAndNoSection() {
    val employee = Employee(id = "e1", name = "Asha", gender = " ", emergencyContactName = "")
    assertTrue(BiodataPdfGenerator.personalRows(employee).isEmpty())
    assertTrue(BiodataPdfGenerator.emergencyRows(employee).isEmpty())
    val titles = BiodataPdfGenerator.sections(employee).map { it.first }
    assertFalse(R.string.profile_personal_title in titles)
    assertFalse(R.string.profile_emergency_title in titles)
  }

  @Test
  fun filledDetailsAreTrimmedAndKeepOrder() {
    val employee = Employee(name = "Asha", gender = "Female", bloodGroup = " O+ ")
    assertEquals(
      listOf(R.string.profile_gender to "Female", R.string.profile_blood_group to "O+"),
      BiodataPdfGenerator.personalRows(employee),
    )
  }

  @Test
  fun biodataHasNoBankUpiOrPay() {
    val employee = Employee(
      name = "Asha",
      bankAccountNumber = "123456789012",
      ifscCode = "HDFC0001234",
      upiId = "asha@upi",
      monthlySalary = 98765.0,
    )
    val values = BiodataPdfGenerator.sections(employee).flatMap { it.second }.map { it.second }
    listOf("123456789012", "9012", "HDFC0001234", "asha@upi", "98765", "98,765").forEach { secret ->
      assertTrue(secret, values.none { secret in it })
    }
  }
}
