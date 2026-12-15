package com.example.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.WorkspaceRole
import com.example.payments.PendingRazorpayRequest
import com.example.payments.RazorpayPaymentCoordinator
import com.example.ui.viewmodel.SalarySaathiViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.filterNotNull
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

  /** Each payment result has one receiver. It must be the signed-in user, not a user who signed out before. */
  @Test
  fun paymentResultGoesToTheSignedInUserAfterAUserSwitch() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = SalarySaathiRepository(firestore)
    val first = SalarySaathiViewModel(repo, signInTestUser("owner_a_${UUID.randomUUID()}@test.com"))
    auth.signOut()
    val secondUid = signInTestUser("owner_b_${UUID.randomUUID()}@test.com")
    val cid = withTimeout(TIMEOUT_MS) {
      repo.createCompany(Company(name = "Second Co", businessType = "Retail", phone = "+919876543210", defaultWorkingDaysPerMonth = 26)).getOrThrow()
    }
    val second = SalarySaathiViewModel(repo, secondUid)

    // Two results: with a shared queue the first user would get at least one. No signature, so no server call.
    repeat(2) { n ->
      RazorpayPaymentCoordinator.setPendingRequest(
        context,
        PendingRazorpayRequest(cid, "PLAN_UPGRADE", "STARTER", "Starter plan", 199.0, RazorpayEnvironment.TEST),
      )
      RazorpayPaymentCoordinator.dispatchSuccess(context, "pay_switch_$n", null)
      withTimeout(TIMEOUT_MS) { second.feedbackMessage.filterNotNull().first() }
      second.clearFeedback()
    }
    assertNull("The signed-out user must not get the result", first.feedbackMessage.value)
    assertNull("An unverified payment must not start a plan", second.planActivated.value)
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
