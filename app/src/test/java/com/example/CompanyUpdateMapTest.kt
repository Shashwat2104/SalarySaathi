package com.example

import com.example.data.model.Company
import com.example.data.model.Employee
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanyUpdateMapTest {
  private val company = Company(
    id = "c1",
    name = " Test Co ",
    businessType = "Retail",
    phone = "9000000000",
    gstin = "22AAAAA0000A1Z5",
    address = "Test address",
    whatsappBusinessNumber = "9000000001",
  )

  @Test
  fun blankOptionalFieldsDeleteStoredValue() {
    val map = company.copy(gstin = "  ", address = "", whatsappBusinessNumber = null).toUpdateMap("JOIN1")
    assertEquals(FieldValue.delete(), map["gstin"])
    assertEquals(FieldValue.delete(), map["address"])
    assertEquals(FieldValue.delete(), map["whatsappBusinessNumber"])
  }

  @Test
  fun filledOptionalFieldsKeepTrimmedValue() {
    val map = company.copy(gstin = " 22AAAAA0000A1Z5 ").toUpdateMap("JOIN1")
    assertEquals("22AAAAA0000A1Z5", map["gstin"])
    assertEquals("Test address", map["address"])
  }

  @Test
  fun requiredFieldsKeepTheirValues() {
    val map = company.copy(gstin = "").toUpdateMap("JOIN1")
    assertEquals("Test Co", map["name"])
    assertEquals("Retail", map["businessType"])
    assertEquals("9000000000", map["phone"])
    assertEquals("JOIN1", map["joinCode"])
    assertEquals(26L, map["defaultWorkingDaysPerMonth"])
    assertEquals(false, "ownerEmail" in map)
  }

  @Test
  fun companyEditNeverWritesThePlan() {
    val map = company.toUpdateMap("JOIN1")
    assertEquals(false, "planTier" in map)
    assertEquals(false, "planValidUntil" in map)
  }

  @Test
  fun employeeBlankOptionalFieldsDeleteStoredValue() {
    val map = Employee(name = "A", upiId = " ", department = "Sales").toUpdateMap()
    assertEquals(FieldValue.delete(), map["upiId"])
    assertEquals(FieldValue.delete(), map["branchId"])
    assertEquals("Sales", map["department"])
    assertEquals(false, "staffUid" in map)
  }
}
