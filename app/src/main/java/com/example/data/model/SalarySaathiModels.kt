package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

enum class PlanTier(
  val label: String,
  val maxEmployees: Int,
  val priceText: String,
  val monthlyPriceInr: Double,
) {
  FREE("Free", 5, "₹0 a month", 0.0),
  STARTER("Starter", 10, "₹199 a month", 199.0),
  BUSINESS("Business", 75, "₹499 a month", 499.0),
  ENTERPRISE("Enterprise", Int.MAX_VALUE, "Custom", 0.0),
}

enum class RazorpayEnvironment(
  val label: String,
  val expectedKeyPrefix: String,
) {
  TEST("Test payments", "rzp_test_"),
  LIVE("Real payments", "rzp_live_"),
}


enum class WorkspaceRole(val label: String) {
  OWNER("Owner"),
  MANAGER("Manager"),
  STAFF("Staff"),
}

enum class UserRole(val label: String) {
  ADMIN("Owner / Admin"),
  MANAGER("Manager"),
  ACCOUNTANT("Accountant"),
  SUPERVISOR("Supervisor"),
  STAFF("Staff"),
  EMPLOYEE("Employee"),
}

enum class EmploymentType(val label: String) {
  DAILY("Daily wage"),
  MONTHLY("Monthly salary"),
}

enum class EmployeeStatus(val label: String) {
  ACTIVE("Active"),
  INACTIVE("Inactive"),
}

enum class AttendanceStatus(val label: String, val shortCode: String) {
  PRESENT("Present", "P"),
  ABSENT("Absent", "A"),
  HALF_DAY("Half day", "HD"),
  PAID_LEAVE("Paid leave", "PL"),
  UNPAID_LEAVE("Unpaid leave", "UL"),
  WEEKLY_OFF("Weekly off", "WO"),
  HOLIDAY("Holiday", "H"),
}

enum class AttendanceApprovalStatus(val label: String) {
  PENDING_APPROVAL("Pending approval"),
  APPROVED("Approved"),
  REJECTED("Rejected"),
}

enum class RecoveryMode(val label: String) {
  FULL_NEXT_PAYROLL("Full in next payroll"),
  FIXED_INSTALLMENT("Fixed monthly instalment"),
  MANUAL("Manual repayment"),
}

enum class AdvanceStatus(val label: String) {
  PENDING_OWNER("Waiting for owner"),
  ACTIVE("Active"),
  REJECTED("Rejected"),
  SETTLED("Settled"),
}

enum class AdvanceTxType(val label: String) {
  DISBURSEMENT("Advance paid"),
  PAYROLL_RECOVERY("Payroll recovery"),
  MANUAL_REPAYMENT("Manual repayment"),
  CARRY_FORWARD("Carry forward"),
}

enum class ExpenseCategory(val label: String) {
  MISCELLANEOUS("Miscellaneous"),
  TRAVEL("Travel"),
  MATERIALS("Materials"),
  FOOD("Food and tea"),
  FUEL("Fuel"),
  TOOLS("Tools and hardware"),
  // Retired for new entries; kept so historical expenses still load and display.
  OTHER("Other");

  companion object {
    val selectable: List<ExpenseCategory> get() = entries.filter { it != OTHER }
  }
}

/** REIMBURSE adds the expense to net pay; DEDUCT subtracts it (employee's own cost). */
enum class ExpenseSettlementType(val label: String) {
  REIMBURSE("Reimburse in salary"),
  DEDUCT("Deduct from salary"),
}

enum class PayrollAdjustmentStatus { PENDING, APPLIED }

enum class ExpenseStatus(val label: String) {
  PENDING_MANAGER("Waiting for manager"),
  PENDING_OWNER("Waiting for owner"),
  APPROVED("Approved"),
  REJECTED("Rejected"),
  REIMBURSED("Reimbursed"),
}

enum class PayrollPeriodStatus(val label: String) {
  DRAFT("Draft"),
  APPROVED("Approved"),
  PAID("Paid"),
  REVERSED("Reversed"),
}

enum class PayrollGenerationMode { AUTO, CUSTOM }

/** The salary components an owner can set on a custom slip. */
enum class CustomSalaryField(val label: String, val isMoney: Boolean = true) {
  SALARY_RATE("Base salary (monthly salary or daily wage)"),
  PAYABLE_DAYS("Payable days", isMoney = false),
  INCENTIVE("Incentive"),
  BONUS("Bonus"),
  EXPENSES("Expense reimbursement"),
  OTHER_ADDITIONS("Additional earnings"),
  ADVANCE_RECOVERY("Advance recovery"),
  LOAN_RECOVERY("Loan recovery"),
  OTHER_DEDUCTIONS("Other deductions"),
}

enum class PaymentStatus(val label: String) {
  PENDING("Pending"),
  APPROVED("Approved"),
  PAID("Paid"),
  REVERSED("Reversed"),
}

enum class WhatsAppStatus(val label: String) {
  NOT_SENT("Not sent"),
  QUEUED("Opened in WhatsApp"), // the app cannot confirm that the user tapped Send
  SENT("Sent"),
  DELIVERED("Delivered"),
  FAILED("Failed"),
}

/** Update maps: a blank optional field deletes the stored value; update() skips a dropped key. */
internal fun String?.orDelete(): Any = this?.trim()?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()

@IgnoreExtraProperties
data class CompanyDirectoryEntry(
  @DocumentId val id: String = "",
  val joinCode: String = "",
  val ownerUid: String = "",
  val companyId: String = "",
  val companyName: String = "",
  val businessType: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = mapOf(
    "joinCode" to joinCode.trim().uppercase(Locale.US).take(16),
    "ownerUid" to ownerUid,
    "companyId" to companyId,
    "companyName" to companyName.trim().take(120),
    "businessType" to businessType.trim().take(80),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp(),
  )
}

@IgnoreExtraProperties
data class UserMembership(
  @DocumentId val id: String = "",
  val companyId: String = "",
  val userId: String = "",
  val ownerUid: String = "",
  val companyName: String = "",
  val joinCode: String = "",
  val role: String = WorkspaceRole.STAFF.name,
  val status: String = "PENDING", // PENDING, APPROVED, REJECTED, REMOVED
  val employeeId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(memberUid: String): Map<String, Any> =
    mapOf(
      "userId" to memberUid,
      "ownerUid" to ownerUid,
      "companyId" to companyId,
      "companyName" to companyName.trim().take(120),
      "joinCode" to joinCode.trim().uppercase(Locale.US).take(16),
      "role" to WorkspaceRole.STAFF.name,
      "status" to "PENDING",
      "employeeId" to employeeId?.takeIf { it.isNotBlank() },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class JoinRequest(
  @DocumentId val id: String = "",
  val userId: String = "", // ownerUid
  val companyId: String = "",
  val requesterUid: String = "",
  val requesterName: String = "",
  val requesterEmail: String = "",
  val requesterPhone: String = "",
  val note: String? = null,
  val assignedRole: String = WorkspaceRole.STAFF.name,
  val status: String = "PENDING", // PENDING, APPROVED, REJECTED
  val employeeId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "userId" to userId,
      "companyId" to companyId,
      "requesterUid" to requesterUid,
      "requesterName" to requesterName.trim().take(120),
      "requesterEmail" to requesterEmail.trim().take(150),
      "requesterPhone" to requesterPhone.trim().take(24),
      "note" to note?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
      "assignedRole" to WorkspaceRole.STAFF.name,
      "status" to "PENDING",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class CompanyMember(
  @DocumentId val id: String = "",
  val memberUid: String = "",
  val userId: String = "", // ownerUid
  val companyId: String = "",
  val role: String = WorkspaceRole.STAFF.name, // MANAGER, STAFF
  val status: String = "ACTIVE", // ACTIVE, REMOVED
  val employeeId: String? = null,
  val displayName: String? = null,
  val email: String? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "memberUid" to memberUid,
      "role" to role,
      "status" to status,
      "employeeId" to employeeId?.takeIf { it.isNotBlank() },
      "displayName" to displayName?.trim()?.takeIf { it.isNotEmpty() },
      "email" to email?.trim()?.takeIf { it.isNotEmpty() },
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class Company(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val businessType: String = "Retail & Services",
  val address: String? = null,
  val phone: String = "",
  val whatsappBusinessNumber: String? = null,
  val gstin: String? = null,
  val defaultWorkingDaysPerMonth: Long = 26L,
  val overtimeHourlyMultiplier: Double = 1.5,
  val epfEnabled: Boolean = false,
  val epfEmployeeRate: Double = 12.0,
  val planTier: String = PlanTier.FREE.name,
  // End of the paid month. Null means that no plan was paid for. See domain/PlanStatus.kt.
  val planValidUntil: Timestamp? = null,
  val razorpayEnvironment: String = RazorpayEnvironment.TEST.name,
  val joinCode: String = "",
  val ownerEmail: String? = null,
  val managerUids: List<String> = emptyList(),
  val memberUids: List<String> = emptyList(),
  // Document branding (salary statements). Logo is a base64 PNG/JPEG, size-capped by rules.
  val brandHeader: String? = null,
  val brandFooter: String? = null,
  val brandLogoBase64: String? = null,
  val brandLogoMimeType: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, resolvedJoinCode: String, resolvedOwnerEmail: String?): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "name" to name.trim(),
      "businessType" to businessType.trim(),
      "address" to address?.trim()?.takeIf { it.isNotEmpty() },
      "phone" to phone.trim(),
      "whatsappBusinessNumber" to whatsappBusinessNumber?.trim()?.takeIf { it.isNotEmpty() },
      "gstin" to gstin?.trim()?.takeIf { it.isNotEmpty() },
      "defaultWorkingDaysPerMonth" to defaultWorkingDaysPerMonth,
      "overtimeHourlyMultiplier" to overtimeHourlyMultiplier,
      "epfEnabled" to epfEnabled,
      "epfEmployeeRate" to epfEmployeeRate,
      "planTier" to planTier,
      "razorpayEnvironment" to razorpayEnvironment,
      "joinCode" to resolvedJoinCode,
      "ownerEmail" to resolvedOwnerEmail?.takeIf { it.isNotBlank() },
      "managerUids" to managerUids,
      "memberUids" to memberUids,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>

  fun toUpdateMap(resolvedJoinCode: String): Map<String, Any> =
    mapOf(
      "name" to name.trim(),
      "businessType" to businessType.trim(),
      "address" to address.orDelete(),
      "phone" to phone.trim(),
      "whatsappBusinessNumber" to whatsappBusinessNumber.orDelete(),
      "gstin" to gstin.orDelete(),
      "defaultWorkingDaysPerMonth" to defaultWorkingDaysPerMonth,
      "overtimeHourlyMultiplier" to overtimeHourlyMultiplier,
      "epfEnabled" to epfEnabled,
      "epfEmployeeRate" to epfEmployeeRate,
      // No planTier: only a payment changes the plan, and an old copy of the form could undo it.
      "razorpayEnvironment" to razorpayEnvironment,
      "joinCode" to resolvedJoinCode,
      "ownerEmail" to ownerEmail?.takeIf { it.isNotBlank() },
      "managerUids" to managerUids,
      "memberUids" to memberUids,
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class Branch(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val name: String = "",
  val address: String? = null,
  val phone: String? = null,
  val isHeadOffice: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "name" to name.trim(),
      "address" to address?.trim()?.takeIf { it.isNotEmpty() },
      "phone" to phone?.trim()?.takeIf { it.isNotEmpty() },
      "isHeadOffice" to isHeadOffice,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class Employee(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val managerUids: List<String> = emptyList(),
  val branchId: String? = null,
  val branchName: String? = null,
  val employeeCode: String = "",
  val name: String = "",
  val mobile: String = "",
  val whatsappNumber: String? = null,
  val department: String? = null,
  val designation: String? = null,
  val role: String = UserRole.EMPLOYEE.name,
  val employmentType: String = EmploymentType.MONTHLY.name,
  val status: String = EmployeeStatus.ACTIVE.name,
  val joiningDate: String = "",
  val leavingDate: String? = null,
  val dailyWage: Double = 0.0,
  val monthlySalary: Double = 0.0,
  val salaryEffectiveDate: String? = null,
  val overtimeHourlyRate: Double = 0.0,
  val epfApplicable: Boolean = false,
  val bankAccountNumber: String? = null,
  val ifscCode: String? = null,
  val upiId: String? = null,
  // ISO date. Gender, marital status and blood group hold the text shown to the user.
  val dateOfBirth: String? = null,
  val gender: String? = null,
  val maritalStatus: String? = null,
  val bloodGroup: String? = null,
  val emergencyContactName: String? = null,
  val emergencyContactRelation: String? = null,
  val emergencyContactPhone: String? = null,
  val outstandingAdvance: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isDaily: Boolean get() = employmentType == EmploymentType.DAILY.name

  fun toCreateMap(ownerUid: String, compId: String, resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "branchId" to branchId?.takeIf { it.isNotBlank() },
      "branchName" to branchName?.takeIf { it.isNotBlank() },
      "employeeCode" to employeeCode.trim(),
      "name" to name.trim(),
      "mobile" to mobile.trim(),
      "whatsappNumber" to whatsappNumber?.trim()?.takeIf { it.isNotEmpty() },
      "department" to department?.trim()?.takeIf { it.isNotEmpty() },
      "designation" to designation?.trim()?.takeIf { it.isNotEmpty() },
      "role" to role,
      "employmentType" to employmentType,
      "status" to status,
      "joiningDate" to joiningDate.trim(),
      "leavingDate" to leavingDate?.trim()?.takeIf { it.isNotEmpty() },
      "dailyWage" to roundMoney(dailyWage),
      "monthlySalary" to roundMoney(monthlySalary),
      "salaryEffectiveDate" to salaryEffectiveDate?.trim()?.takeIf { it.isNotEmpty() },
      "overtimeHourlyRate" to roundMoney(overtimeHourlyRate),
      "epfApplicable" to epfApplicable,
      "bankAccountNumber" to bankAccountNumber?.trim()?.takeIf { it.isNotEmpty() },
      "ifscCode" to ifscCode?.trim()?.takeIf { it.isNotEmpty() },
      "upiId" to upiId?.trim()?.takeIf { it.isNotEmpty() },
      "dateOfBirth" to dateOfBirth?.trim()?.takeIf { it.isNotEmpty() },
      "gender" to gender?.trim()?.takeIf { it.isNotEmpty() },
      "maritalStatus" to maritalStatus?.trim()?.takeIf { it.isNotEmpty() },
      "bloodGroup" to bloodGroup?.trim()?.takeIf { it.isNotEmpty() },
      "emergencyContactName" to emergencyContactName?.trim()?.takeIf { it.isNotEmpty() },
      "emergencyContactRelation" to emergencyContactRelation?.trim()?.takeIf { it.isNotEmpty() },
      "emergencyContactPhone" to emergencyContactPhone?.trim()?.takeIf { it.isNotEmpty() },
      "outstandingAdvance" to roundMoney(outstandingAdvance),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>

  fun toUpdateMap(resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "branchId" to branchId.orDelete(),
      "branchName" to branchName.orDelete(),
      "employeeCode" to employeeCode.trim(),
      "name" to name.trim(),
      "mobile" to mobile.trim(),
      "whatsappNumber" to whatsappNumber.orDelete(),
      "department" to department.orDelete(),
      "designation" to designation.orDelete(),
      "role" to role,
      "employmentType" to employmentType,
      "status" to status,
      "joiningDate" to joiningDate.trim(),
      "leavingDate" to leavingDate.orDelete(),
      "dailyWage" to roundMoney(dailyWage),
      "monthlySalary" to roundMoney(monthlySalary),
      "salaryEffectiveDate" to salaryEffectiveDate.orDelete(),
      "overtimeHourlyRate" to roundMoney(overtimeHourlyRate),
      "epfApplicable" to epfApplicable,
      "bankAccountNumber" to bankAccountNumber.orDelete(),
      "ifscCode" to ifscCode.orDelete(),
      "upiId" to upiId.orDelete(),
      "dateOfBirth" to dateOfBirth.orDelete(),
      "gender" to gender.orDelete(),
      "maritalStatus" to maritalStatus.orDelete(),
      "bloodGroup" to bloodGroup.orDelete(),
      "emergencyContactName" to emergencyContactName.orDelete(),
      "emergencyContactRelation" to emergencyContactRelation.orDelete(),
      "emergencyContactPhone" to emergencyContactPhone.orDelete(),
      "outstandingAdvance" to roundMoney(outstandingAdvance),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class AttendanceRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val managerUids: List<String> = emptyList(),
  val employeeId: String = "",
  val employeeName: String = "",
  val date: String = "",
  val monthKey: String = "",
  val status: String = AttendanceStatus.PRESENT.name,
  val approvalStatus: String = AttendanceApprovalStatus.APPROVED.name,
  val submittedByUid: String? = null,
  val submittedByRole: String = WorkspaceRole.OWNER.name,
  val checkInTime: String? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val locationAddress: String? = null,
  val selfieBase64: String? = null,
  // Retention clock for the selfie; the server removes the image 7 days after this instant.
  val selfieCapturedAt: Timestamp? = null,
  val selfieDeletedAt: Timestamp? = null,
  val approvedByUid: String? = null,
  val approvedByName: String? = null,
  val rejectionReason: String? = null,
  val overtimeHours: Double = 0.0,
  val notes: String? = null,
  val editedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String, resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "date" to date,
      "monthKey" to monthKey,
      "status" to status,
      "approvalStatus" to approvalStatus,
      "submittedByUid" to submittedByUid?.takeIf { it.isNotBlank() },
      "submittedByRole" to submittedByRole,
      "checkInTime" to checkInTime?.takeIf { it.isNotBlank() },
      "latitude" to latitude,
      "longitude" to longitude,
      "locationAddress" to locationAddress?.takeIf { it.isNotBlank() }?.take(300),
      "selfieBase64" to selfieBase64?.takeIf { it.isNotBlank() }?.take(80000),
      "selfieCapturedAt" to selfieBase64?.takeIf { it.isNotBlank() }?.let { FieldValue.serverTimestamp() },
      "approvedByUid" to approvedByUid?.takeIf { it.isNotBlank() },
      "approvedByName" to approvedByName?.takeIf { it.isNotBlank() },
      "rejectionReason" to rejectionReason?.takeIf { it.isNotBlank() }?.take(300),
      "overtimeHours" to roundMoney(overtimeHours),
      "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
      "editedBy" to editedBy?.trim()?.takeIf { it.isNotEmpty() },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>

  fun toUpdateMap(resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "employeeName" to employeeName,
      "status" to status,
      "approvalStatus" to approvalStatus,
      "approvedByUid" to approvedByUid?.takeIf { it.isNotBlank() },
      "approvedByName" to approvedByName?.takeIf { it.isNotBlank() },
      "rejectionReason" to rejectionReason?.takeIf { it.isNotBlank() }?.take(300),
      "overtimeHours" to roundMoney(overtimeHours),
      "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
      "editedBy" to editedBy?.trim()?.takeIf { it.isNotEmpty() },
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class Advance(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val managerUids: List<String> = emptyList(),
  val employeeId: String = "",
  val employeeName: String = "",
  /** Approved (disbursed) amount. For staff requests it can be lowered at approval. */
  val amount: Double = 0.0,
  /** Amount the employee originally asked for. Never changes after the request. */
  val requestedAmount: Double? = null,
  val recoveredAmount: Double = 0.0,
  val remainingBalance: Double = 0.0,
  val disbursementDate: String = "",
  val recoveryMode: String = RecoveryMode.FIXED_INSTALLMENT.name,
  val installmentAmount: Double = 0.0,
  val recoveryStartMonth: String? = null,
  val status: String = AdvanceStatus.ACTIVE.name,
  val reason: String? = null,
  val rejectionReason: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String, resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "amount" to roundMoney(amount),
      "requestedAmount" to requestedAmount?.let { roundMoney(it) },
      "recoveredAmount" to roundMoney(recoveredAmount),
      "remainingBalance" to roundMoney(remainingBalance),
      "disbursementDate" to disbursementDate,
      "recoveryMode" to recoveryMode,
      "installmentAmount" to roundMoney(installmentAmount),
      "recoveryStartMonth" to recoveryStartMonth?.takeIf { it.isNotBlank() },
      "status" to status,
      "reason" to reason?.trim()?.takeIf { it.isNotEmpty() },
      "rejectionReason" to rejectionReason?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class AdvanceTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val advanceId: String = "",
  val employeeId: String = "",
  val employeeName: String = "",
  val type: String = AdvanceTxType.DISBURSEMENT.name,
  val amount: Double = 0.0,
  val balanceAfter: Double = 0.0,
  val date: String = "",
  val payrollPeriodKey: String? = null,
  val note: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "advanceId" to advanceId,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "type" to type,
      "amount" to roundMoney(amount),
      "balanceAfter" to roundMoney(balanceAfter),
      "date" to date,
      "payrollPeriodKey" to payrollPeriodKey?.takeIf { it.isNotBlank() },
      "note" to note?.trim()?.takeIf { it.isNotEmpty() },
      "createdAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class Expense(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val managerUids: List<String> = emptyList(),
  val employeeId: String = "",
  val employeeName: String = "",
  val category: String = ExpenseCategory.MISCELLANEOUS.name,
  val description: String = "",
  val amount: Double = 0.0,
  val transactionDate: String = "",
  val receiptUri: String? = null,
  val receiptBase64: String? = null,
  val status: String = ExpenseStatus.PENDING_MANAGER.name,
  val managerApprovedBy: String? = null,
  val ownerApprovedBy: String? = null,
  val rejectionReason: String? = null,
  /** Payroll record that settled this expense (status REIMBURSED for both settlement types). */
  val reimbursedPayrollId: String? = null,
  val settlementType: String = ExpenseSettlementType.REIMBURSE.name,
  /** First payroll month (yyyy-MM) that may settle this expense; null on legacy rows. */
  val settlementMonth: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isDeduction: Boolean get() = settlementType == ExpenseSettlementType.DEDUCT.name

  /** Legacy expenses settle in the month of their transaction date. */
  val effectiveSettlementMonth: String get() = settlementMonth?.takeIf { it.length == 7 } ?: transactionDate.take(7)

  fun toCreateMap(ownerUid: String, compId: String, resolvedManagers: List<String> = managerUids): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "managerUids" to resolvedManagers,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "category" to category,
      "description" to description.trim().take(300),
      "amount" to roundMoney(amount),
      "transactionDate" to transactionDate,
      "receiptUri" to receiptUri?.takeIf { it.isNotBlank() }?.take(500),
      "receiptBase64" to receiptBase64?.takeIf { it.isNotBlank() }?.take(80000),
      "status" to status,
      "managerApprovedBy" to managerApprovedBy?.takeIf { it.isNotBlank() },
      "ownerApprovedBy" to ownerApprovedBy?.takeIf { it.isNotBlank() },
      "rejectionReason" to rejectionReason?.takeIf { it.isNotBlank() }?.take(300),
      "reimbursedPayrollId" to reimbursedPayrollId?.takeIf { it.isNotBlank() },
      "settlementType" to settlementType,
      "settlementMonth" to settlementMonth?.takeIf { it.length == 7 },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

/**
 * Controlled post-distribution correction. Immutable once created; the next unpaid payroll
 * of the same employee picks it up into previousPeriodAdjustment and marks it APPLIED on payment.
 */
@IgnoreExtraProperties
data class PayrollAdjustment(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val employeeId: String = "",
  val employeeName: String = "",
  val sourceRecordId: String = "",
  val sourcePeriodKey: String = "",
  /** Positive = pay the employee more; negative = recover from the employee. */
  val amount: Double = 0.0,
  val reason: String = "",
  val status: String = PayrollAdjustmentStatus.PENDING.name,
  val appliedPayrollId: String? = null,
  val createdByEmail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "sourceRecordId" to sourceRecordId,
      "sourcePeriodKey" to sourcePeriodKey,
      "amount" to roundMoney(amount),
      "reason" to reason.trim().take(300),
      "status" to PayrollAdjustmentStatus.PENDING.name,
      "createdByEmail" to createdByEmail.take(150),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

/** In-app notification, written by Cloud Functions to users/{uid}/notifications. */
@IgnoreExtraProperties
data class AppNotification(
  @DocumentId val id: String = "",
  val recipientUid: String = "",
  val ownerUid: String = "",
  val companyId: String = "",
  val companyName: String = "",
  val type: String = "",
  val title: String = "",
  val body: String = "",
  /** One of: attendance, expenses, advances, payroll, home. */
  val route: String = "home",
  val entityId: String = "",
  val periodKey: String? = null,
  val read: Boolean = false,
  val readAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PayrollPeriod(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val periodKey: String = "",
  val label: String = "",
  val startDate: String = "",
  val endDate: String = "",
  val status: String = PayrollPeriodStatus.DRAFT.name,
  val totalEmployees: Long = 0L,
  val totalGross: Double = 0.0,
  val totalReimbursements: Double = 0.0,
  val totalAdvanceRecovery: Double = 0.0,
  val totalDeductions: Double = 0.0,
  val totalNetPayable: Double = 0.0,
  val approvedBy: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "periodKey" to periodKey,
      "label" to label,
      "startDate" to startDate,
      "endDate" to endDate,
      "status" to status,
      "totalEmployees" to totalEmployees,
      "totalGross" to roundMoney(totalGross),
      "totalReimbursements" to roundMoney(totalReimbursements),
      "totalAdvanceRecovery" to roundMoney(totalAdvanceRecovery),
      "totalDeductions" to roundMoney(totalDeductions),
      "totalNetPayable" to roundMoney(totalNetPayable),
      "approvedBy" to approvedBy?.takeIf { it.isNotBlank() },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class PayrollRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val staffUid: String? = null,
  val periodKey: String = "",
  val employeeId: String = "",
  val employeeName: String = "",
  val employeeCode: String = "",
  val employmentType: String = EmploymentType.MONTHLY.name,
  val department: String? = null,
  val designation: String? = null,
  val whatsappNumber: String? = null,
  val payableDays: Double = 0.0,
  val presentDays: Double = 0.0,
  val halfDays: Long = 0L,
  val absentDays: Long = 0L,
  val paidLeaveDays: Long = 0L,
  val unpaidLeaveDays: Long = 0L,
  val weeklyOffAndHolidayDays: Long = 0L,
  val overtimeHours: Double = 0.0,
  val baseEarnings: Double = 0.0,
  val overtimeEarnings: Double = 0.0,
  val bonusAmount: Double = 0.0,
  val incentiveAmount: Double = 0.0,
  val otherAdditions: Double = 0.0,
  val grossEarnings: Double = 0.0,
  val reimbursements: Double = 0.0,
  /** Approved DEDUCT-type expenses subtracted from this salary. */
  val expenseDeductions: Double = 0.0,
  val advanceRecovery: Double = 0.0,
  val loanRecovery: Double = 0.0,
  val epfDeduction: Double = 0.0,
  val otherDeductions: Double = 0.0,
  val previousPeriodAdjustment: Double = 0.0,
  val adjustmentReason: String? = null,
  val netPayable: Double = 0.0,
  val carryForwardBalance: Double = 0.0,
  /** Expenses (both types) this record settles when it is paid. */
  val expenseIds: List<String> = emptyList(),
  /** PayrollAdjustment ids folded into previousPeriodAdjustment. */
  val adjustmentIds: List<String> = emptyList(),
  /** advanceId -> amount actually recovered; written once, at payment. */
  val advanceAllocations: Map<String, Double> = emptyMap(),
  val paymentStatus: String = PaymentStatus.PENDING.name,
  val paymentMethod: String? = null,
  val paymentDate: String? = null,
  val razorpayPaymentId: String? = null,
  val razorpayEnvironment: String? = null,
  val payslipGenerated: Boolean = false,
  val whatsappStatus: String = WhatsAppStatus.NOT_SENT.name,
  val explanationSummary: String? = null,
  /** Copied from the employee: the managers who may approve this salary. */
  val managerUids: List<String> = emptyList(),
  val generationMode: String = PayrollGenerationMode.AUTO.name,
  /** Owner-entered values (CUSTOM slips only), keyed by CustomSalaryField name. */
  val customInputs: Map<String, Double> = emptyMap(),
  /** What the automatic calculation gave for the same keys, kept for the audit trail. */
  val systemValues: Map<String, Double> = emptyMap(),
  val approvedByUid: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isCustom: Boolean get() = generationMode == PayrollGenerationMode.CUSTOM.name

  private fun generationFields(): Map<String, Any> = mapOf(
    "managerUids" to managerUids,
    "generationMode" to generationMode,
    "customInputs" to customInputs.mapValues { roundMoney(it.value) },
    "systemValues" to systemValues.mapValues { roundMoney(it.value) },
  )

  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    generationFields() + mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "staffUid" to staffUid?.takeIf { it.isNotBlank() },
      "periodKey" to periodKey,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "employeeCode" to employeeCode,
      "employmentType" to employmentType,
      "department" to department?.takeIf { it.isNotBlank() },
      "designation" to designation?.takeIf { it.isNotBlank() },
      "whatsappNumber" to whatsappNumber?.takeIf { it.isNotBlank() },
      "payableDays" to roundMoney(payableDays),
      "presentDays" to roundMoney(presentDays),
      "halfDays" to halfDays,
      "absentDays" to absentDays,
      "paidLeaveDays" to paidLeaveDays,
      "unpaidLeaveDays" to unpaidLeaveDays,
      "weeklyOffAndHolidayDays" to weeklyOffAndHolidayDays,
      "overtimeHours" to roundMoney(overtimeHours),
      "baseEarnings" to roundMoney(baseEarnings),
      "overtimeEarnings" to roundMoney(overtimeEarnings),
      "bonusAmount" to roundMoney(bonusAmount),
      "incentiveAmount" to roundMoney(incentiveAmount),
      "otherAdditions" to roundMoney(otherAdditions),
      "grossEarnings" to roundMoney(grossEarnings),
      "reimbursements" to roundMoney(reimbursements),
      "expenseDeductions" to roundMoney(expenseDeductions),
      "advanceRecovery" to roundMoney(advanceRecovery),
      "loanRecovery" to roundMoney(loanRecovery),
      "epfDeduction" to roundMoney(epfDeduction),
      "otherDeductions" to roundMoney(otherDeductions),
      "previousPeriodAdjustment" to roundMoney(previousPeriodAdjustment),
      "adjustmentReason" to adjustmentReason?.takeIf { it.isNotBlank() },
      "netPayable" to roundMoney(netPayable),
      "carryForwardBalance" to roundMoney(carryForwardBalance),
      "expenseIds" to expenseIds,
      "adjustmentIds" to adjustmentIds,
      "paymentStatus" to paymentStatus,
      "paymentMethod" to paymentMethod?.takeIf { it.isNotBlank() },
      "paymentDate" to paymentDate?.takeIf { it.isNotBlank() },
      "razorpayPaymentId" to razorpayPaymentId?.takeIf { it.isNotBlank() },
      "razorpayEnvironment" to razorpayEnvironment?.takeIf { it.isNotBlank() },
      "payslipGenerated" to payslipGenerated,
      "whatsappStatus" to whatsappStatus,
      "explanationSummary" to explanationSummary?.takeIf { it.isNotBlank() },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>

  fun toDraftUpdateMap(): Map<String, Any> =
    generationFields() + mapOf(
      "payableDays" to roundMoney(payableDays),
      "presentDays" to roundMoney(presentDays),
      "halfDays" to halfDays,
      "absentDays" to absentDays,
      "paidLeaveDays" to paidLeaveDays,
      "unpaidLeaveDays" to unpaidLeaveDays,
      "weeklyOffAndHolidayDays" to weeklyOffAndHolidayDays,
      "overtimeHours" to roundMoney(overtimeHours),
      "baseEarnings" to roundMoney(baseEarnings),
      "overtimeEarnings" to roundMoney(overtimeEarnings),
      "bonusAmount" to roundMoney(bonusAmount),
      "incentiveAmount" to roundMoney(incentiveAmount),
      "otherAdditions" to roundMoney(otherAdditions),
      "grossEarnings" to roundMoney(grossEarnings),
      "reimbursements" to roundMoney(reimbursements),
      "expenseDeductions" to roundMoney(expenseDeductions),
      "advanceRecovery" to roundMoney(advanceRecovery),
      "loanRecovery" to roundMoney(loanRecovery),
      "epfDeduction" to roundMoney(epfDeduction),
      "otherDeductions" to roundMoney(otherDeductions),
      "previousPeriodAdjustment" to roundMoney(previousPeriodAdjustment),
      "adjustmentReason" to (adjustmentReason ?: ""),
      "netPayable" to roundMoney(netPayable),
      "carryForwardBalance" to roundMoney(carryForwardBalance),
      "expenseIds" to expenseIds,
      "adjustmentIds" to adjustmentIds,
      "paymentStatus" to paymentStatus,
      "explanationSummary" to (explanationSummary ?: ""),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@IgnoreExtraProperties
data class WhatsAppLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val payrollRecordId: String = "",
  val periodKey: String = "",
  val employeeId: String = "",
  val employeeName: String = "",
  val whatsappNumber: String = "",
  val status: String = WhatsAppStatus.QUEUED.name,
  val messagePreview: String? = null,
  val pdfFileName: String? = null,
  val attemptCount: Long = 1L,
  val errorMessage: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "payrollRecordId" to payrollRecordId,
      "periodKey" to periodKey,
      "employeeId" to employeeId,
      "employeeName" to employeeName,
      "whatsappNumber" to whatsappNumber,
      "status" to status,
      "messagePreview" to messagePreview?.takeIf { it.isNotBlank() },
      "pdfFileName" to pdfFileName?.takeIf { it.isNotBlank() },
      "attemptCount" to attemptCount,
      "errorMessage" to errorMessage?.takeIf { it.isNotBlank() },
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

@IgnoreExtraProperties
data class AuditLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val entityType: String = "",
  val entityId: String = "",
  val action: String = "",
  val summary: String = "",
  val actorEmail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "entityType" to entityType,
      "entityId" to entityId,
      "action" to action,
      "summary" to summary.take(500),
      "actorEmail" to actorEmail.ifBlank { "owner@salarysaathi.app" },
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

@IgnoreExtraProperties
data class PaymentTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val companyId: String = "",
  val purpose: String = "PLAN_UPGRADE", // PLAN_UPGRADE, SALARY_PAYOUT
  val referenceId: String = "",
  val description: String = "",
  val amountInr: Double = 0.0,
  val amountPaise: Long = 0L,
  val currency: String = "INR",
  val environment: String = RazorpayEnvironment.TEST.name, // TEST, LIVE
  val status: String = "SUCCESS", // SUCCESS, FAILED, PENDING_VERIFICATION
  val razorpayPaymentId: String? = null,
  val razorpayOrderId: String? = null,
  val razorpaySignature: String? = null,
  val verificationStatus: String = "TEST_SANDBOX", // TEST_SANDBOX, VERIFIED, UNVERIFIED
  val failureCode: Long? = null,
  val failureReason: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(ownerUid: String, compId: String): Map<String, Any> =
    mapOf(
      "userId" to ownerUid,
      "companyId" to compId,
      "purpose" to purpose,
      "referenceId" to referenceId.take(128),
      "description" to description.take(240),
      "amountInr" to roundMoney(amountInr),
      "amountPaise" to amountPaise,
      "currency" to currency.take(8),
      "environment" to environment,
      "status" to status,
      "razorpayPaymentId" to razorpayPaymentId?.takeIf { it.isNotBlank() }?.take(120),
      "razorpayOrderId" to razorpayOrderId?.takeIf { it.isNotBlank() }?.take(120),
      "razorpaySignature" to razorpaySignature?.takeIf { it.isNotBlank() }?.take(256),
      "verificationStatus" to verificationStatus,
      "failureCode" to failureCode,
      "failureReason" to failureReason?.takeIf { it.isNotBlank() }?.take(300),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null } as Map<String, Any>
}

fun roundMoney(value: Double): Double = (value * 100.0).roundToLong() / 100.0

fun formatInr(amount: Double): String {
  val indiaLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
  val formatter = NumberFormat.getCurrencyInstance(indiaLocale)
  // Round first so float noise (599.9999999999999) shows as a whole amount.
  val rounded = roundMoney(amount)
  formatter.maximumFractionDigits = if (rounded % 1.0 == 0.0) 0 else 2
  // Paise always show as two digits (₹378.60); whole amounts show none (₹600).
  formatter.minimumFractionDigits = formatter.maximumFractionDigits
  return formatter.format(rounded)
}

fun currentDateIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentTimeDisplay(): String = SimpleDateFormat("hh:mm a", Locale.US).format(Date())

fun nextMonthKey(monthKey: String): String {
  return try {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    val parsed = sdf.parse(monthKey) ?: Date()
    val cal = Calendar.getInstance().apply {
      time = parsed
      add(Calendar.MONTH, 1)
    }
    sdf.format(cal.time)
  } catch (_: Exception) {
    monthKey
  }
}

fun generateJoinCode(): String {
  val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
  val suffix = (1..5).map { chars.random() }.joinToString("")
  return "SS$suffix"
}

fun monthLabel(monthKey: String): String {
  return try {
    val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
    SimpleDateFormat("MMMM yyyy", Locale.US).format(parsed)
  } catch (_: Exception) {
    monthKey
  }
}

fun monthBounds(monthKey: String): Pair<String, String> {
  return try {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: Date()
    val cal = Calendar.getInstance()
    cal.time = parsed
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val start = sdf.format(cal.time)
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    val end = sdf.format(cal.time)
    start to end
  } catch (_: Exception) {
    "$monthKey-01" to "$monthKey-28"
  }
}
