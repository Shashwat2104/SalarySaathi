package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Advance
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.Expense
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollPeriod
import com.example.data.model.PayrollPeriodStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.currentDateIso
import com.example.data.model.formatInr
import com.example.data.model.monthBounds
import com.example.data.model.monthLabel
import com.example.data.model.roundMoney
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.min

class SalarySaathiRepository(private val db: FirebaseFirestore) {

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private val auth = Firebase.auth

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing SalarySaathi.")

  private fun currentActorEmail(): String =
    auth.currentUser?.email ?: "owner@salarysaathi.app"

  private fun companiesCol(uid: String) =
    db.collection("users").document(uid).collection("companies")

  private fun companyDoc(uid: String, companyId: String) =
    companiesCol(uid).document(companyId)

  private fun branchesCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("branches")

  private fun employeesCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("employees")

  private fun attendanceCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("attendance")

  private fun advancesCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("advances")

  private fun advanceTxCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("advance_transactions")

  private fun expensesCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("expenses")

  private fun payrollPeriodsCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("payroll_periods")

  private fun payrollRecordsCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("payroll_records")

  private fun whatsappLogsCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("whatsapp_logs")

  private fun auditLogsCol(uid: String, companyId: String) =
    companyDoc(uid, companyId).collection("audit_logs")

  // --- Observation Streams ---

  fun observeCompanies(): Flow<List<Company>> = flow {
    val uid = requireUserId()
    val ref = companiesCol(uid)
    ref.snapshots()
      .map { snap -> snap.toObjects(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeBranches(companyId: String): Flow<List<Branch>> = flow {
    val uid = requireUserId()
    val ref = branchesCol(uid, companyId)
    ref.snapshots()
      .map { snap -> snap.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeEmployees(companyId: String): Flow<List<Employee>> = flow {
    val uid = requireUserId()
    val ref = employeesCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(Employee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.employeeCode }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAttendance(companyId: String): Flow<List<AttendanceRecord>> = flow {
    val uid = requireUserId()
    val ref = attendanceCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.date }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAdvances(companyId: String): Flow<List<Advance>> = flow {
    val uid = requireUserId()
    val ref = advancesCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(Advance::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.disbursementDate }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAdvanceTransactions(companyId: String): Flow<List<AdvanceTransaction>> = flow {
    val uid = requireUserId()
    val ref = advanceTxCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(AdvanceTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeExpenses(companyId: String): Flow<List<Expense>> = flow {
    val uid = requireUserId()
    val ref = expensesCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.transactionDate }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observePayrollPeriods(companyId: String): Flow<List<PayrollPeriod>> = flow {
    val uid = requireUserId()
    val ref = payrollPeriodsCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(PayrollPeriod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.periodKey }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observePayrollRecords(companyId: String): Flow<List<PayrollRecord>> = flow {
    val uid = requireUserId()
    val ref = payrollRecordsCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(PayrollRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.employeeCode }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeWhatsAppLogs(companyId: String): Flow<List<WhatsAppLog>> = flow {
    val uid = requireUserId()
    val ref = whatsappLogsCol(uid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(WhatsAppLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAuditLogs(companyId: String): Flow<List<AuditLog>> = flow {
    val uid = requireUserId()
    val ref = auditLogsCol(uid, companyId).orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
    ref.snapshots()
      .map { snap -> snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, "audit_logs", uid); throw e }
      .collect { emit(it) }
  }

  private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val ex = firestoreError ?: (error as? Exception)
    if (ex != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(ex, op, path)
    }
  }

  // --- Company & Branch Operations ---

  suspend fun createCompany(company: Company, headBranchName: String = "Head Office"): Result<String> =
    runCatching {
      val uid = requireUserId()
      val docRef = companiesCol(uid).document()
      val batch = db.batch()
      batch.set(docRef, company.toCreateMap(uid))

      val branchRef = branchesCol(uid, docRef.id).document()
      val branch = Branch(
        userId = uid,
        companyId = docRef.id,
        name = headBranchName.ifBlank { "Head Office" },
        address = company.address,
        phone = company.phone,
        isHeadOffice = true,
      )
      batch.set(branchRef, branch.toCreateMap(uid, docRef.id))

      val auditRef = auditLogsCol(uid, docRef.id).document()
      batch.set(
        auditRef,
        AuditLog(
          entityType = "COMPANY",
          entityId = docRef.id,
          action = "REGISTER_COMPANY",
          summary = "Registered company ${company.name} (${company.businessType})",
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, docRef.id)
      )

      try {
        batch.commit().await()
        docRef.id
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, docRef.path)
        throw e
      }
    }

  suspend fun updateCompany(company: Company): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(company.id.isNotBlank())
    val docRef = companyDoc(uid, company.id)
    try {
      docRef.update(company.toUpdateMap()).await()
      writeAuditLog(uid, company.id, "COMPANY", company.id, "UPDATE_COMPANY", "Updated settings for ${company.name}")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun addBranch(companyId: String, branch: Branch): Result<String> = runCatching {
    val uid = requireUserId()
    val docRef = branchesCol(uid, companyId).document()
    try {
      docRef.set(branch.toCreateMap(uid, companyId)).await()
      writeAuditLog(uid, companyId, "COMPANY", docRef.id, "ADD_BRANCH", "Added branch ${branch.name}")
      docRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  // --- Employee Operations ---

  suspend fun saveEmployee(companyId: String, employee: Employee, isNew: Boolean): Result<String> =
    runCatching {
      val uid = requireUserId()
      val docRef =
        if (isNew || employee.id.isBlank()) employeesCol(uid, companyId).document()
        else employeesCol(uid, companyId).document(employee.id)
      try {
        if (isNew || employee.id.isBlank()) {
          docRef.set(employee.toCreateMap(uid, companyId)).await()
          writeAuditLog(
            uid,
            companyId,
            "EMPLOYEE",
            docRef.id,
            "ADD_EMPLOYEE",
            "Added ${employee.employmentType} employee ${employee.name} (${employee.employeeCode})"
          )
        } else {
          docRef.update(employee.toUpdateMap()).await()
          writeAuditLog(
            uid,
            companyId,
            "EMPLOYEE",
            docRef.id,
            "UPDATE_EMPLOYEE",
            "Updated profile/salary for ${employee.name} (${employee.employeeCode})"
          )
        }
        docRef.id
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
        throw e
      }
    }

  // --- Attendance Operations ---

  suspend fun recordAttendance(companyId: String, record: AttendanceRecord): Result<Unit> =
    runCatching {
      val uid = requireUserId()
      val docId = "${record.employeeId}_${record.date}"
      val docRef = attendanceCol(uid, companyId).document(docId)
      try {
        val existingSnap = docRef.get().await()
        if (existingSnap.exists()) {
          docRef.update(record.copy(editedBy = currentActorEmail()).toUpdateMap()).await()
          writeAuditLog(
            uid,
            companyId,
            "ATTENDANCE",
            docId,
            "CORRECT_ATTENDANCE",
            "Corrected ${record.employeeName} attendance on ${record.date} to ${record.status} (OT ${record.overtimeHours}h)"
          )
        } else {
          docRef.set(record.copy(editedBy = currentActorEmail()).toCreateMap(uid, companyId)).await()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, docRef.path)
        throw e
      }
    }

  suspend fun bulkMarkAttendance(
    companyId: String,
    employees: List<Employee>,
    date: String,
    status: String,
    overtimeHours: Double = 0.0,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val monthKey = date.take(7)
    val actor = currentActorEmail()
    try {
      for (chunk in employees.chunked(200)) {
        val batch = db.batch()
        for (emp in chunk) {
          val docId = "${emp.id}_$date"
          val docRef = attendanceCol(uid, companyId).document(docId)
          val rec = AttendanceRecord(
            employeeId = emp.id,
            employeeName = emp.name,
            date = date,
            monthKey = monthKey,
            status = status,
            overtimeHours = overtimeHours,
            editedBy = actor,
          )
          batch.set(docRef, rec.toCreateMap(uid, companyId))
        }
        batch.commit().await()
      }
      writeAuditLog(
        uid,
        companyId,
        "ATTENDANCE",
        date,
        "BULK_ATTENDANCE",
        "Marked ${employees.size} employees as $status on $date"
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "attendance/bulk")
      throw e
    }
  }

  // --- Advance Operations (Transactional & Auditable) ---

  suspend fun disburseAdvance(companyId: String, advance: Advance): Result<String> = runCatching {
    val uid = requireUserId()
    val advRef = advancesCol(uid, companyId).document()
    val txRef = advanceTxCol(uid, companyId).document()
    val empRef = employeesCol(uid, companyId).document(advance.employeeId)
    val auditRef = auditLogsCol(uid, companyId).document()

    val cleanAdvance = advance.copy(
      recoveredAmount = 0.0,
      remainingBalance = roundMoney(advance.amount),
      status = AdvanceStatus.ACTIVE.name,
    )
    val tx = AdvanceTransaction(
      advanceId = advRef.id,
      employeeId = advance.employeeId,
      employeeName = advance.employeeName,
      type = AdvanceTxType.DISBURSEMENT.name,
      amount = roundMoney(advance.amount),
      balanceAfter = roundMoney(advance.amount),
      date = advance.disbursementDate,
      note = advance.reason ?: "Salary advance disbursed",
    )

    try {
      db.runTransaction { transaction ->
        val empSnap = transaction.get(empRef)
        val currentOutstanding = empSnap.getDouble("outstandingAdvance") ?: 0.0
        val newOutstanding = roundMoney(currentOutstanding + cleanAdvance.amount)

        transaction.set(advRef, cleanAdvance.toCreateMap(uid, companyId))
        transaction.set(txRef, tx.toCreateMap(uid, companyId))
        transaction.update(
          empRef,
          mapOf(
            "outstandingAdvance" to newOutstanding,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        transaction.set(
          auditRef,
          AuditLog(
            entityType = "ADVANCE",
            entityId = advRef.id,
            action = "DISBURSE_ADVANCE",
            summary = "Disbursed ${formatInr(cleanAdvance.amount)} advance to ${advance.employeeName}",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
      }.await()
      advRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, advRef.path)
      throw e
    }
  }

  suspend fun recordManualRepayment(
    companyId: String,
    advance: Advance,
    repayAmount: Double,
    note: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(repayAmount > 0.0 && repayAmount <= advance.remainingBalance) {
      "Repayment cannot exceed remaining balance (${formatInr(advance.remainingBalance)})"
    }
    val advRef = advancesCol(uid, companyId).document(advance.id)
    val empRef = employeesCol(uid, companyId).document(advance.employeeId)
    val txRef = advanceTxCol(uid, companyId).document()
    val auditRef = auditLogsCol(uid, companyId).document()

    try {
      db.runTransaction { transaction ->
        val advSnap = transaction.get(advRef)
        val empSnap = transaction.get(empRef)
        val curRemaining = advSnap.getDouble("remainingBalance") ?: 0.0
        val curRecovered = advSnap.getDouble("recoveredAmount") ?: 0.0
        val actualRepay = roundMoney(min(repayAmount, curRemaining))
        require(actualRepay > 0.0) { "Advance is already settled." }

        val newRemaining = roundMoney(curRemaining - actualRepay)
        val newRecovered = roundMoney(curRecovered + actualRepay)
        val newStatus = if (newRemaining <= 0.0) AdvanceStatus.SETTLED.name else AdvanceStatus.ACTIVE.name

        val empOutstanding = empSnap.getDouble("outstandingAdvance") ?: 0.0
        val newEmpOutstanding = roundMoney((empOutstanding - actualRepay).coerceAtLeast(0.0))

        transaction.update(
          advRef,
          mapOf(
            "recoveredAmount" to newRecovered,
            "remainingBalance" to newRemaining,
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        transaction.update(
          empRef,
          mapOf(
            "outstandingAdvance" to newEmpOutstanding,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        transaction.set(
          txRef,
          AdvanceTransaction(
            advanceId = advance.id,
            employeeId = advance.employeeId,
            employeeName = advance.employeeName,
            type = AdvanceTxType.MANUAL_REPAYMENT.name,
            amount = actualRepay,
            balanceAfter = newRemaining,
            date = currentDateIso(),
            note = note.ifBlank { "Manual advance repayment" },
          ).toCreateMap(uid, companyId)
        )
        transaction.set(
          auditRef,
          AuditLog(
            entityType = "ADVANCE",
            entityId = advance.id,
            action = "MANUAL_REPAYMENT",
            summary = "Recorded ${formatInr(actualRepay)} repayment from ${advance.employeeName}",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, advRef.path)
      throw e
    }
  }

  // --- Expense Operations ---

  suspend fun submitExpense(companyId: String, expense: Expense): Result<String> = runCatching {
    val uid = requireUserId()
    val docRef = expensesCol(uid, companyId).document()
    try {
      docRef.set(expense.copy(status = ExpenseStatus.PENDING.name).toCreateMap(uid, companyId)).await()
      writeAuditLog(
        uid,
        companyId,
        "EXPENSE",
        docRef.id,
        "SUBMIT_EXPENSE",
        "${expense.employeeName} submitted ${expense.category} expense of ${formatInr(expense.amount)}"
      )
      docRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun reviewExpense(
    companyId: String,
    expense: Expense,
    approve: Boolean,
    rejectionReason: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = expensesCol(uid, companyId).document(expense.id)
    val newStatus = if (approve) ExpenseStatus.APPROVED.name else ExpenseStatus.REJECTED.name
    val payload = buildMap<String, Any> {
      put("status", newStatus)
      if (!approve && !rejectionReason.isNullOrBlank()) {
        put("rejectionReason", rejectionReason.trim())
      }
      put("updatedAt", FieldValue.serverTimestamp())
    }
    try {
      docRef.update(payload).await()
      writeAuditLog(
        uid,
        companyId,
        "EXPENSE",
        expense.id,
        if (approve) "APPROVE_EXPENSE" else "REJECT_EXPENSE",
        "${if (approve) "Approved" else "Rejected"} ${expense.employeeName} expense of ${formatInr(expense.amount)}"
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  // --- Payroll Generation, Approval, Payment, and Controlled Reversal ---

  suspend fun generateDraftPayroll(
    companyId: String,
    periodKey: String,
    records: List<PayrollRecord>,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val periodRef = payrollPeriodsCol(uid, companyId).document(periodKey)

    try {
      val existingPeriod = periodRef.get().await()
      if (existingPeriod.exists()) {
        val currentStatus = existingPeriod.getString("status") ?: PayrollPeriodStatus.DRAFT.name
        if (currentStatus == PayrollPeriodStatus.APPROVED.name || currentStatus == PayrollPeriodStatus.PAID.name) {
          throw IllegalStateException("Payroll for $periodKey is $currentStatus and locked. Reverse it before regenerating.")
        }
      }

      val (startDate, endDate) = monthBounds(periodKey)
      val period = PayrollPeriod(
        periodKey = periodKey,
        label = monthLabel(periodKey),
        startDate = startDate,
        endDate = endDate,
        status = PayrollPeriodStatus.DRAFT.name,
        totalEmployees = records.size.toLong(),
        totalGross = roundMoney(records.sumOf { it.grossEarnings }),
        totalReimbursements = roundMoney(records.sumOf { it.reimbursements }),
        totalAdvanceRecovery = roundMoney(records.sumOf { it.advanceRecovery }),
        totalDeductions = roundMoney(records.sumOf { it.advanceRecovery + it.loanRecovery + it.epfDeduction + it.otherDeductions }),
        totalNetPayable = roundMoney(records.sumOf { it.netPayable }),
      )

      val batch = db.batch()
      if (existingPeriod.exists()) {
        batch.update(
          periodRef,
          mapOf(
            "status" to PayrollPeriodStatus.DRAFT.name,
            "totalEmployees" to period.totalEmployees,
            "totalGross" to period.totalGross,
            "totalReimbursements" to period.totalReimbursements,
            "totalAdvanceRecovery" to period.totalAdvanceRecovery,
            "totalDeductions" to period.totalDeductions,
            "totalNetPayable" to period.totalNetPayable,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      } else {
        batch.set(periodRef, period.toCreateMap(uid, companyId))
      }

      for (rec in records) {
        val recId = "${periodKey}_${rec.employeeId}"
        val recRef = payrollRecordsCol(uid, companyId).document(recId)
        val existingRec = recRef.get().await()
        if (existingRec.exists()) {
          val recStatus = existingRec.getString("paymentStatus") ?: PaymentStatus.PENDING.name
          if (recStatus == PaymentStatus.PENDING.name) {
            batch.update(recRef, rec.toDraftUpdateMap())
          }
        } else {
          batch.set(recRef, rec.toCreateMap(uid, companyId))
        }
      }

      val auditRef = auditLogsCol(uid, companyId).document()
      batch.set(
        auditRef,
        AuditLog(
          entityType = "PAYROLL",
          entityId = periodKey,
          action = "GENERATE_PAYROLL",
          summary = "Generated draft payroll for ${monthLabel(periodKey)} (${records.size} staff, Net ${formatInr(period.totalNetPayable)})",
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, companyId)
      )
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, periodRef.path)
      throw e
    }
  }

  suspend fun updateDraftPayrollRecord(
    companyId: String,
    periodKey: String,
    updatedRecord: PayrollRecord,
    allPeriodRecords: List<PayrollRecord>,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(updatedRecord.paymentStatus == PaymentStatus.PENDING.name) {
      "Approved or paid payroll records are immutable."
    }
    val recRef = payrollRecordsCol(uid, companyId).document(updatedRecord.id)
    val periodRef = payrollPeriodsCol(uid, companyId).document(periodKey)

    val mergedList = allPeriodRecords.map { if (it.id == updatedRecord.id) updatedRecord else it }

    try {
      val batch = db.batch()
      batch.update(recRef, updatedRecord.toDraftUpdateMap())
      batch.update(
        periodRef,
        mapOf(
          "totalGross" to roundMoney(mergedList.sumOf { it.grossEarnings }),
          "totalReimbursements" to roundMoney(mergedList.sumOf { it.reimbursements }),
          "totalAdvanceRecovery" to roundMoney(mergedList.sumOf { it.advanceRecovery }),
          "totalDeductions" to roundMoney(mergedList.sumOf { it.advanceRecovery + it.loanRecovery + it.epfDeduction + it.otherDeductions }),
          "totalNetPayable" to roundMoney(mergedList.sumOf { it.netPayable }),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      val auditRef = auditLogsCol(uid, companyId).document()
      batch.set(
        auditRef,
        AuditLog(
          entityType = "PAYROLL",
          entityId = updatedRecord.id,
          action = "ADJUST_PAYROLL",
          summary = "Adjusted ${updatedRecord.employeeName} (${updatedRecord.adjustmentReason ?: "Manual adjustment"}): Net ${formatInr(updatedRecord.netPayable)}",
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, companyId)
      )
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  /**
   * Approves & locks the payroll period atomically:
   * - Locks PayrollPeriod & PayrollRecords as APPROVED
   * - Deducts advanceRecovery across active Advances & writes PAYROLL_RECOVERY AdvanceTransactions
   * - Marks APPROVED Expenses for included employees as REIMBURSED
   * - Writes AuditLog
   */
  suspend fun approvePayrollPeriod(
    companyId: String,
    periodKey: String,
    records: List<PayrollRecord>,
    activeAdvances: List<Advance>,
    approvedExpenses: List<Expense>,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val periodRef = payrollPeriodsCol(uid, companyId).document(periodKey)
    val actor = currentActorEmail()
    val today = currentDateIso()

    try {
      val batch = db.batch()
      batch.update(
        periodRef,
        mapOf(
          "status" to PayrollPeriodStatus.APPROVED.name,
          "approvedBy" to actor,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      for (rec in records.filter { it.paymentStatus == PaymentStatus.PENDING.name }) {
        val recRef = payrollRecordsCol(uid, companyId).document(rec.id)
        batch.update(
          recRef,
          mapOf(
            "paymentStatus" to PaymentStatus.APPROVED.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )

        // Apply advance recoveries safely (Rule 8.2: never recover more than outstanding)
        var recoveryRemaining = rec.advanceRecovery
        if (recoveryRemaining > 0.0) {
          val empAdvances =
            activeAdvances.filter {
              it.employeeId == rec.employeeId && it.status == AdvanceStatus.ACTIVE.name && it.remainingBalance > 0.0
            }.sortedBy { it.disbursementDate }
          var deductedTotal = 0.0
          for (adv in empAdvances) {
            if (recoveryRemaining <= 0.0) break
            val take = roundMoney(min(recoveryRemaining, adv.remainingBalance))
            if (take > 0.0) {
              val newAdvRemaining = roundMoney(adv.remainingBalance - take)
              val newAdvRecovered = roundMoney(adv.recoveredAmount + take)
              val advRef = advancesCol(uid, companyId).document(adv.id)
              batch.update(
                advRef,
                mapOf(
                  "recoveredAmount" to newAdvRecovered,
                  "remainingBalance" to newAdvRemaining,
                  "status" to if (newAdvRemaining <= 0.0) AdvanceStatus.SETTLED.name else AdvanceStatus.ACTIVE.name,
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              val txRef = advanceTxCol(uid, companyId).document()
              batch.set(
                txRef,
                AdvanceTransaction(
                  advanceId = adv.id,
                  employeeId = rec.employeeId,
                  employeeName = rec.employeeName,
                  type = AdvanceTxType.PAYROLL_RECOVERY.name,
                  amount = take,
                  balanceAfter = newAdvRemaining,
                  date = today,
                  payrollPeriodKey = periodKey,
                  note = "Recovered in ${monthLabel(periodKey)} payroll",
                ).toCreateMap(uid, companyId)
              )
              recoveryRemaining = roundMoney(recoveryRemaining - take)
              deductedTotal = roundMoney(deductedTotal + take)
            }
          }
          if (deductedTotal > 0.0) {
            val empSnap = employeesCol(uid, companyId).document(rec.employeeId).get().await()
            val curOut = empSnap.getDouble("outstandingAdvance") ?: 0.0
            val newOut = roundMoney((curOut - deductedTotal).coerceAtLeast(0.0))
            batch.update(
              employeesCol(uid, companyId).document(rec.employeeId),
              mapOf(
                "outstandingAdvance" to newOut,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
          }
        }

        // Mark approved expenses as REIMBURSED
        val empExpenses =
          approvedExpenses.filter {
            it.employeeId == rec.employeeId && it.status == ExpenseStatus.APPROVED.name
          }
        for (exp in empExpenses) {
          batch.update(
            expensesCol(uid, companyId).document(exp.id),
            mapOf(
              "status" to ExpenseStatus.REIMBURSED.name,
              "reimbursedPayrollId" to rec.id,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }

      val auditRef = auditLogsCol(uid, companyId).document()
      batch.set(
        auditRef,
        AuditLog(
          entityType = "PAYROLL",
          entityId = periodKey,
          action = "APPROVE_PAYROLL",
          summary = "Approved & locked ${monthLabel(periodKey)} payroll for ${records.size} employees",
          actorEmail = actor,
        ).toCreateMap(uid, companyId)
      )
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, periodRef.path)
      throw e
    }
  }

  suspend fun markRecordPaid(
    companyId: String,
    record: PayrollRecord,
    paymentMethod: String,
    allPeriodRecords: List<PayrollRecord>,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    val today = currentDateIso()
    val batch = db.batch()
    batch.update(
      recRef,
      mapOf(
        "paymentStatus" to PaymentStatus.PAID.name,
        "paymentMethod" to paymentMethod,
        "paymentDate" to today,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    val allOthersPaid =
      allPeriodRecords.filter { it.id != record.id }.all { it.paymentStatus == PaymentStatus.PAID.name }
    if (allOthersPaid) {
      batch.update(
        payrollPeriodsCol(uid, companyId).document(record.periodKey),
        mapOf(
          "status" to PayrollPeriodStatus.PAID.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
    }
    val auditRef = auditLogsCol(uid, companyId).document()
    batch.set(
      auditRef,
      AuditLog(
        entityType = "PAYROLL",
        entityId = record.id,
        action = "RECORD_PAYMENT",
        summary = "Paid ${formatInr(record.netPayable)} to ${record.employeeName} via $paymentMethod",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  suspend fun reversePayrollRecord(
    companyId: String,
    record: PayrollRecord,
    reason: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(reason.isNotBlank()) { "A reason is mandatory to reverse approved payroll." }
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    val batch = db.batch()
    batch.update(
      recRef,
      mapOf(
        "paymentStatus" to PaymentStatus.REVERSED.name,
        "adjustmentReason" to reason.trim(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    val auditRef = auditLogsCol(uid, companyId).document()
    batch.set(
      auditRef,
      AuditLog(
        entityType = "PAYROLL",
        entityId = record.id,
        action = "REVERSE_PAYROLL",
        summary = "Reversed ${record.employeeName} (${record.periodKey}) payroll: $reason",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  // --- Payslip & WhatsApp Delivery Logs ---

  suspend fun recordPayslipAndWhatsAppDispatch(
    companyId: String,
    record: PayrollRecord,
    whatsappStatus: String,
    pdfFileName: String,
    messagePreview: String,
    errorMessage: String? = null,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    val logRef = whatsappLogsCol(uid, companyId).document()
    val batch = db.batch()
    batch.update(
      recRef,
      mapOf(
        "payslipGenerated" to true,
        "whatsappStatus" to whatsappStatus,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      logRef,
      WhatsAppLog(
        payrollRecordId = record.id,
        periodKey = record.periodKey,
        employeeId = record.employeeId,
        employeeName = record.employeeName,
        whatsappNumber = record.whatsappNumber ?: "",
        status = whatsappStatus,
        messagePreview = messagePreview,
        pdfFileName = pdfFileName,
        attemptCount = 1L,
        errorMessage = errorMessage,
      ).toCreateMap(uid, companyId)
    )
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = "WHATSAPP",
        entityId = logRef.id,
        action = "DISPATCH_PAYSLIP",
        summary = "Payslip $pdfFileName for ${record.employeeName} -> $whatsappStatus",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
      logRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, logRef.path)
      throw e
    }
  }

  suspend fun retryWhatsAppLog(companyId: String, log: WhatsAppLog, newStatus: String): Result<Unit> =
    runCatching {
      val uid = requireUserId()
      val logRef = whatsappLogsCol(uid, companyId).document(log.id)
      val recRef = payrollRecordsCol(uid, companyId).document(log.payrollRecordId)
      val batch = db.batch()
      batch.update(
        logRef,
        mapOf(
          "status" to newStatus,
          "attemptCount" to (log.attemptCount + 1L),
          "errorMessage" to if (newStatus == WhatsAppStatus.FAILED.name) "Delivery retry failed" else "",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        recRef,
        mapOf(
          "whatsappStatus" to newStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      try {
        batch.commit().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, logRef.path)
        throw e
      }
    }

  private suspend fun writeAuditLog(
    uid: String,
    companyId: String,
    entityType: String,
    entityId: String,
    action: String,
    summary: String,
  ) {
    val ref = auditLogsCol(uid, companyId).document()
    ref.set(
      AuditLog(
        entityType = entityType,
        entityId = entityId,
        action = action,
        summary = summary,
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    ).await()
  }
}
