package com.example.domain

import com.example.data.model.Employee
import com.example.ui.viewmodel.nextEmployeeNumber
import org.junit.Assert.assertEquals
import org.junit.Test

class NextEmployeeNumberTest {
  private fun emp(code: String) = Employee(employeeCode = code)

  @Test
  fun usesHighestNumberPlusOne_notListSize() {
    // EMP-002 was deleted: size + 1 would give 3 again.
    assertEquals(4, nextEmployeeNumber(listOf(emp("EMP-001"), emp("EMP-003"))))
    assertEquals(6, nextEmployeeNumber(listOf(emp("EMP-00005"), emp("EMP-002"), emp("custom"))))
    assertEquals(1, nextEmployeeNumber(emptyList()))
  }
}
