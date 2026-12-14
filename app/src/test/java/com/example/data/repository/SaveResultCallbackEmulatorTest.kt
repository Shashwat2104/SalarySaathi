package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.WorkspaceRole
import com.example.ui.viewmodel.SalarySaathiViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

/** Forms close only on success: onResult gives null on success and the error text on failure. */
class SaveResultCallbackEmulatorTest : FirestoreEmulatorTestBase() {

  @Test
  fun saveEmployee_reportsValidationErrorThenSuccess() = runBlocking {
    val uid = signInTestUser("owner_cb_${UUID.randomUUID()}@test.com")
    val repo = SalarySaathiRepository(firestore)
    val cid = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "Callback Co", businessType = "Retail", phone = "+919876543210", defaultWorkingDaysPerMonth = 26)).getOrThrow()
    }
    val vm = SalarySaathiViewModel(repo, uid)
    val valid = Employee(employeeCode = "EMP-00001", name = "Ramesh", mobile = "+919800000001", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 650.0)

    val invalid = CompletableDeferred<String?>()
    vm.saveEmployee(cid, valid.copy(name = ""), isNew = true) { invalid.complete(it) }
    assertNotNull("Blank name must report an error", withTimeout(TIMEOUT_MS) { invalid.await() })

    val saved = CompletableDeferred<String?>()
    vm.saveEmployee(cid, valid, isNew = true) { saved.complete(it) }
    assertNull("Valid save must report success", withTimeout(TIMEOUT_MS) { saved.await() })
    withTimeout(TIMEOUT_MS) { repo.observeEmployees(uid, cid, WorkspaceRole.OWNER).first { l -> l.any { it.name == "Ramesh" } } }
    Unit
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
