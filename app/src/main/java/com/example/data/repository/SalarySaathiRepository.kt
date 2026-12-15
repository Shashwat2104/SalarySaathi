package com.example.data.repository

import com.example.data.model.UserRole
import android.content.Context
import com.example.R
import com.example.data.model.Advance
import com.example.data.model.AppNotification
import com.example.data.model.PayrollAdjustment
import com.example.data.model.PayrollAdjustmentStatus
import com.example.domain.AttendanceRangePlanner
import com.example.domain.DocumentBranding
import com.example.domain.PayrollEngine
import com.example.domain.RangeDayPlan
import com.example.notifications.NotificationWebhookClient
import com.example.data.model.AdvanceStatus
import com.example.data.model.AdvanceTransaction
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.Branch
import com.example.data.model.Company
import com.example.data.model.CompanyDirectoryEntry
import com.example.data.model.CompanyMember
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.EmploymentType
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.JoinRequest
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PayrollGenerationMode
import com.example.data.model.PayrollPeriod
import com.example.data.model.PayrollPeriodStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.PlanTier
import com.example.data.model.RazorpayEnvironment
import com.example.data.model.UserMembership
import com.example.data.model.WhatsAppLog
import com.example.data.model.WhatsAppStatus
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.formatInr
import com.example.data.model.generateJoinCode
import com.example.data.model.monthBounds
import com.example.data.model.monthLabel
import com.example.data.model.nextMonthKey
import com.example.data.model.roundMoney
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.min

class SalarySaathiRepository(private val db: FirebaseFirestore) {

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private val auth = Firebase.auth

  /** True when every write saved on this phone has reached the server within [timeoutMs]. */
  suspend fun pendingWritesSent(timeoutMs: Long): Boolean =
    runCatching { withTimeoutOrNull(timeoutMs) { db.waitForPendingWrites().await(); true } ?: false }.getOrDefault(false)

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("You must be signed in with Google to use SalarySaathi.")

  private fun currentActorEmail(): String =
    auth.currentUser?.email ?: "owner@salarysaathi.app"

  private fun currentActorDisplayName(): String =
    auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: auth.currentUser?.email
      ?: "Team member"

  private fun directoryCol() = db.collection("company_directory")

  private fun membershipsCol(uid: String) =
    db.collection("users").document(uid).collection("memberships")

  private fun companiesCol(ownerUid: String) =
    db.collection("users").document(ownerUid).collection("companies")

  private fun companyDoc(ownerUid: String, companyId: String) =
    companiesCol(ownerUid).document(companyId)

  private fun membersCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("members")

  private fun joinRequestsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("join_requests")

  private fun branchesCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("branches")

  private fun employeesCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("employees")

  private fun attendanceCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("attendance")

  private fun advancesCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("advances")

  private fun advanceTxCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("advance_transactions")

  private fun expensesCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("expenses")

  private fun payrollPeriodsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("payroll_periods")

  private fun payrollRecordsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("payroll_records")

  private fun whatsappLogsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("whatsapp_logs")

  private fun auditLogsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("audit_logs")

  private fun paymentTxCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("payment_transactions")

  private fun payrollAdjustmentsCol(ownerUid: String, companyId: String) =
    companyDoc(ownerUid, companyId).collection("payroll_adjustments")

  private fun notificationsCol(uid: String) =
    db.collection("users").document(uid).collection("notifications")

  private fun devicesCol(uid: String) =
    db.collection("users").document(uid).collection("devices")

  // --- Observation Streams ---

  fun observePayrollAdjustments(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<PayrollAdjustment>> = flow {
    val uid = requireUserId()
    val base = payrollAdjustmentsCol(ownerUid, companyId)
    val query: Query = if (myRole == WorkspaceRole.OWNER) base else base.whereEqualTo("staffUid", uid)
    query.snapshots()
      .map { snap ->
        snap.toObjects(PayrollAdjustment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeNotifications(limit: Long = 100): Flow<List<AppNotification>> = flow {
    val uid = requireUserId()
    val ref = notificationsCol(uid)
    ref.orderBy("createdAt", Query.Direction.DESCENDING).limit(limit).snapshots()
      .map { snap -> snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  suspend fun markNotificationsRead(ids: List<String>): Result<Unit> = runCatching {
    val uid = requireUserId()
    for (chunk in ids.distinct().chunked(400)) {
      val batch = db.batch()
      chunk.forEach { id ->
        batch.update(
          notificationsCol(uid).document(id),
          mapOf("read" to true, "readAt" to FieldValue.serverTimestamp()),
        )
      }
      batch.commit().await()
    }
  }

  private fun deviceId(token: String): String = java.security.MessageDigest.getInstance("SHA-256")
    .digest(token.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)

  /** One doc per FCM token, so an employee or owner can receive pushes on several devices. */
  suspend fun registerDeviceToken(token: String, appVersion: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(token.isNotBlank() && token.length <= 4096) { "Could not turn on notifications for this phone." }
    val deviceId = deviceId(token)
    devicesCol(uid).document(deviceId).set(
      mapOf(
        "token" to token,
        "platform" to "android",
        "appVersion" to appVersion.take(40),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    ).await()
  }

  /** Called before sign-out so this phone stops receiving the signed-out user's pushes. */
  suspend fun unregisterDeviceToken(token: String): Result<Unit> = runCatching {
    devicesCol(requireUserId()).document(deviceId(token)).delete().await()
  }

  fun observeCompanies(): Flow<List<Company>> = flow {
    val uid = requireUserId()
    val ref = companiesCol(uid)
    ref.snapshots()
      .map { snap -> snap.toObjects(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeMyMemberships(): Flow<List<UserMembership>> = flow {
    val uid = requireUserId()
    val ref = membershipsCol(uid)
    ref.snapshots()
      .map { snap -> snap.toObjects(UserMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeJoinedCompany(ownerUid: String, companyId: String): Flow<Company?> = flow {
    val uid = requireUserId()
    val ref = companyDoc(ownerUid, companyId)
    ref.snapshots()
      .map { snap -> snap.toObject(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.GET, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeJoinRequests(ownerUid: String, companyId: String): Flow<List<JoinRequest>> = flow {
    val uid = requireUserId()
    val ref = joinRequestsCol(ownerUid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeMembers(ownerUid: String, companyId: String): Flow<List<CompanyMember>> = flow {
    val uid = requireUserId()
    val ref = membersCol(ownerUid, companyId)
    ref.snapshots()
      .map { snap -> snap.toObjects(CompanyMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeBranches(ownerUid: String, companyId: String): Flow<List<Branch>> = flow {
    val uid = requireUserId()
    val ref = branchesCol(ownerUid, companyId)
    ref.snapshots()
      .map { snap -> snap.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeEmployees(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<Employee>> = flow {
    val uid = requireUserId()
    val base = employeesCol(ownerUid, companyId)
    val query: Query = when (myRole) {
      WorkspaceRole.OWNER -> base
      WorkspaceRole.MANAGER -> base.whereArrayContains("managerUids", uid)
      WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid)
    }
    query.snapshots()
      .map { snap ->
        snap.toObjects(Employee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.employeeCode }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAttendance(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<AttendanceRecord>> = flow {
    val uid = requireUserId()
    val base = attendanceCol(ownerUid, companyId)
    val query: Query = when (myRole) {
      WorkspaceRole.OWNER -> base
      WorkspaceRole.MANAGER -> base.whereArrayContains("managerUids", uid)
      WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid)
    }
    query.snapshots()
      .map { snap ->
        snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.date }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAdvances(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<Advance>> = flow {
    val uid = requireUserId()
    val base = advancesCol(ownerUid, companyId)
    val query: Query = when (myRole) {
      WorkspaceRole.OWNER -> base
      WorkspaceRole.MANAGER, WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid)
    }
    query.snapshots()
      .map { snap ->
        snap.toObjects(Advance::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.disbursementDate }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAdvanceTransactions(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<AdvanceTransaction>> = flow {
    val uid = requireUserId()
    val base = advanceTxCol(ownerUid, companyId)
    val query: Query = when (myRole) {
      WorkspaceRole.OWNER -> base
      WorkspaceRole.MANAGER, WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid)
    }
    query.snapshots()
      .map { snap ->
        snap.toObjects(AdvanceTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeExpenses(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<Expense>> = flow {
    val uid = requireUserId()
    val base = expensesCol(ownerUid, companyId)
    val query: Query = when (myRole) {
      WorkspaceRole.OWNER -> base
      WorkspaceRole.MANAGER -> base.whereArrayContains("managerUids", uid)
      WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid)
    }
    query.snapshots()
      .map { snap ->
        snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.transactionDate }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observePayrollPeriods(ownerUid: String, companyId: String): Flow<List<PayrollPeriod>> = flow {
    val uid = requireUserId()
    val ref = payrollPeriodsCol(ownerUid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(PayrollPeriod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.periodKey }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observePayrollRecords(
    ownerUid: String,
    companyId: String,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
  ): Flow<List<PayrollRecord>> = flow {
    val uid = requireUserId()
    val base = payrollRecordsCol(ownerUid, companyId)
    fun Query.records() = snapshots().map {
      it.toObjects(PayrollRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }
    val records: Flow<List<PayrollRecord>> = when (myRole) {
      WorkspaceRole.OWNER -> base.records()
      WorkspaceRole.MANAGER ->
        combine(base.whereEqualTo("staffUid", uid).records(), base.whereArrayContains("managerUids", uid).records()) { own, team ->
          (own + team).distinctBy { it.id }
        }
      WorkspaceRole.STAFF -> base.whereEqualTo("staffUid", uid).records()
    }
    records
      .map { list -> list.sortedBy { it.employeeCode } }
      .catch { e -> handleStreamError(e, OperationType.LIST, base.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeWhatsAppLogs(ownerUid: String, companyId: String): Flow<List<WhatsAppLog>> = flow {
    val uid = requireUserId()
    val ref = whatsappLogsCol(ownerUid, companyId)
    ref.snapshots()
      .map { snap ->
        snap.toObjects(WhatsAppLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e -> handleStreamError(e, OperationType.LIST, ref.path, uid); throw e }
      .collect { emit(it) }
  }

  fun observeAuditLogs(ownerUid: String, companyId: String): Flow<List<AuditLog>> = flow {
    val uid = requireUserId()
    val ref = auditLogsCol(ownerUid, companyId).orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
    ref.snapshots()
      .map { snap -> snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, "audit_logs", uid); throw e }
      .collect { emit(it) }
  }

  fun observePaymentTransactions(ownerUid: String, companyId: String): Flow<List<PaymentTransaction>> = flow {
    val uid = requireUserId()
    val ref = paymentTxCol(ownerUid, companyId).orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
    ref.snapshots()
      .map { snap -> snap.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
      .catch { e -> handleStreamError(e, OperationType.LIST, "payment_transactions", uid); throw e }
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

  // --- Company, Branch & Multi-User Join Operations ---

  suspend fun createCompany(company: Company, headBranchName: String = "Head office"): Result<String> =
    runCatching {
      val uid = requireUserId()
      val docRef = companiesCol(uid).document()
      val resolvedJoinCode = company.joinCode.trim().uppercase(Locale.US).ifBlank { generateJoinCode() }
      val actorEmail = currentActorEmail()
      val batch = db.batch()
      batch.set(docRef, company.toCreateMap(uid, resolvedJoinCode, actorEmail))

      val directoryEntry = CompanyDirectoryEntry(
        joinCode = resolvedJoinCode,
        ownerUid = uid,
        companyId = docRef.id,
        companyName = company.name,
        businessType = company.businessType,
      )
      batch.set(directoryCol().document(resolvedJoinCode), directoryEntry.toCreateMap())

      val branchRef = branchesCol(uid, docRef.id).document()
      val branch = Branch(
        userId = uid,
        companyId = docRef.id,
        name = headBranchName.ifBlank { "Head office" },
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
          summary = "Registered company ${company.name} (Join Code: $resolvedJoinCode)",
          actorEmail = actorEmail,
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
    require(company.id.isNotBlank()) { "Choose a business first." }
    val docRef = companyDoc(uid, company.id)
    val resolvedCode = company.joinCode.trim().uppercase(Locale.US).ifBlank { generateJoinCode() }
    try {
      val batch = db.batch()
      batch.update(docRef, company.copy(ownerEmail = company.ownerEmail ?: currentActorEmail()).toUpdateMap(resolvedCode))
      val dirEntry = CompanyDirectoryEntry(
        joinCode = resolvedCode,
        ownerUid = uid,
        companyId = company.id,
        companyName = company.name,
        businessType = company.businessType,
      )
      batch.set(directoryCol().document(resolvedCode), dirEntry.toCreateMap())
      batch.commit().await()
      writeAuditLog(uid, company.id, "COMPANY", company.id, "UPDATE_COMPANY", "Updated settings for ${company.name}")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  /**
   * Saves document branding on the owner's own company document (the path is built from the
   * signed-in uid, and rules allow only the owner to write it). logoBytes == null keeps the
   * current logo; removeLogo clears it. Existing payroll data is not touched.
   */
  suspend fun updateBranding(
    company: Company,
    header: String,
    footer: String,
    logoBytes: ByteArray?,
    removeLogo: Boolean = false,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(company.id.isNotBlank() && company.userId == uid) { "Only the business owner can change branding." }
    DocumentBranding.validateText(header, footer)?.let { throw IllegalArgumentException(it) }
    val updates = mutableMapOf<String, Any>(
      "brandHeader" to (header.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
      "brandFooter" to (footer.trim().takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (logoBytes != null) {
      DocumentBranding.validateLogo(logoBytes)?.let { throw IllegalArgumentException(it) }
      updates["brandLogoBase64"] = android.util.Base64.encodeToString(logoBytes, android.util.Base64.NO_WRAP)
      updates["brandLogoMimeType"] = DocumentBranding.detectImageMime(logoBytes)!!
    } else if (removeLogo) {
      updates["brandLogoBase64"] = FieldValue.delete()
      updates["brandLogoMimeType"] = FieldValue.delete()
    }
    val docRef = companyDoc(uid, company.id)
    try {
      val batch = db.batch()
      batch.update(docRef, updates)
      batch.set(
        auditLogsCol(uid, company.id).document(),
        AuditLog(
          entityType = "COMPANY",
          entityId = company.id,
          action = "UPDATE_BRANDING",
          summary = "Updated document branding for ${company.name}" +
            when {
              logoBytes != null -> " (new logo)"
              removeLogo -> " (logo removed)"
              else -> ""
            },
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, company.id),
      )
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun ensureCompanyDirectoryRegistered(company: Company): Result<Company> = runCatching {
    val uid = requireUserId()
    if (company.joinCode.isNotBlank()) return@runCatching company
    val resolvedCode = generateJoinCode()
    val updated = company.copy(
      joinCode = resolvedCode,
      ownerEmail = company.ownerEmail ?: currentActorEmail(),
    )
    updateCompany(updated).getOrThrow()
    updated
  }

  suspend fun lookupCompanyByJoinCode(joinCode: String): Result<CompanyDirectoryEntry?> = runCatching {
    requireUserId()
    val normalized = joinCode.trim().uppercase(Locale.US)
    require(normalized.length in 4..16 && normalized.matches(Regex("^[A-Za-z0-9_-]+$"))) {
      "Enter a valid invite code. It has 4 to 16 letters or numbers."
    }
    val docRef = directoryCol().document(normalized)
    try {
      val snap = docRef.get().await()
      if (!snap.exists()) null
      else snap.toObject(CompanyDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      throw e
    }
  }

  suspend fun submitJoinRequest(
    entry: CompanyDirectoryEntry,
    name: String,
    phone: String,
    note: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(entry.ownerUid != uid) { "You are already the owner of ${entry.companyName}." }
    val email = currentActorEmail()
    val reqRef = joinRequestsCol(entry.ownerUid, entry.companyId).document(uid)
    val memRef = membershipsCol(uid).document(entry.companyId)

    try {
      val existingMem = memRef.get().await()
      if (existingMem.exists()) {
        val st = existingMem.getString("status")
        if (st == "APPROVED") {
          throw IllegalStateException("You are already a member of ${entry.companyName}.")
        }
        memRef.delete().await()
      }
      val existingReq = reqRef.get().await()
      val previousStatus = if (existingReq.exists()) existingReq.getString("status") else null
      if (existingReq.exists()) {
        reqRef.delete().await()
      }

      val joinReq = JoinRequest(
        id = uid,
        userId = entry.ownerUid,
        companyId = entry.companyId,
        requesterUid = uid,
        requesterName = name.trim(),
        requesterEmail = email,
        requesterPhone = phone.trim(),
        note = note?.trim()?.takeIf { it.isNotEmpty() },
        assignedRole = WorkspaceRole.STAFF.name,
        status = "PENDING",
      )
      val membership = UserMembership(
        companyId = entry.companyId,
        userId = uid,
        ownerUid = entry.ownerUid,
        companyName = entry.companyName,
        joinCode = entry.joinCode,
        role = WorkspaceRole.STAFF.name,
        status = "PENDING",
      )

      val batch = db.batch()
      batch.set(reqRef, joinReq.toCreateMap())
      batch.set(memRef, membership.toCreateMap(uid))
      batch.commit().await()
      // The old request was deleted above, so this is always a fresh document.
      NotificationWebhookClient.notifyAsync(
        ownerUid = entry.ownerUid,
        companyId = entry.companyId,
        kind = "join_requests",
        docId = uid,
        created = true,
        beforeStatus = previousStatus,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, reqRef.path)
      throw e
    }
  }

  suspend fun approveJoinRequest(
    company: Company,
    request: JoinRequest,
    assignedRole: WorkspaceRole,
    employmentType: String,
    wageOrSalary: Double,
    existingEmployee: Employee? = null,
    nextEmployeeCount: Int = 1,
  ): Result<String> = runCatching {
    val ownerUid = requireUserId()
    require(assignedRole == WorkspaceRole.MANAGER || assignedRole == WorkspaceRole.STAFF) {
      "Choose Manager or Staff as the role."
    }
    val roleName = assignedRole.name
    val updatedManagers =
      if (assignedRole == WorkspaceRole.MANAGER) (company.managerUids + request.requesterUid).distinct()
      else (company.managerUids - request.requesterUid).distinct()
    val updatedMembers = (company.memberUids + request.requesterUid).distinct()

    val empRef =
      if (existingEmployee != null) employeesCol(ownerUid, company.id).document(existingEmployee.id)
      else employeesCol(ownerUid, company.id).document()
    val empId = empRef.id

    val resolvedEmp = (existingEmployee ?: Employee(
      employeeCode = "EMP-${nextEmployeeCount.toString().padStart(3, '0')}",
      name = request.requesterName,
      mobile = request.requesterPhone,
      whatsappNumber = request.requesterPhone,
      employmentType = employmentType,
      joiningDate = currentDateIso(),
      dailyWage = if (employmentType == EmploymentType.DAILY.name) wageOrSalary else 0.0,
      monthlySalary = if (employmentType == EmploymentType.MONTHLY.name) wageOrSalary else 0.0,
    )).copy(
      staffUid = request.requesterUid,
      managerUids = updatedManagers,
      role = roleName,
    )

    val reqRef = joinRequestsCol(ownerUid, company.id).document(request.requesterUid)
    val memUserRef = membershipsCol(request.requesterUid).document(company.id)
    val memberDocRef = membersCol(ownerUid, company.id).document(request.requesterUid)
    val compRef = companyDoc(ownerUid, company.id)

    try {
      // Sync existing employees, attendance, expenses managerUids so a newly promoted Manager has query access
      val docsToSync = if (assignedRole == WorkspaceRole.MANAGER) {
        docsWithManagers(ownerUid, company.id).filter { it.id != empId }
      } else {
        emptyList()
      }
      writeStaffUid(ownerUid, company.id, empId, request.requesterUid)

      val batch = db.batch()
      batch.set(
        memberDocRef,
        CompanyMember(
          memberUid = request.requesterUid,
          userId = ownerUid,
          companyId = company.id,
          role = roleName,
          status = "ACTIVE",
          employeeId = empId,
          displayName = request.requesterName,
          email = request.requesterEmail,
        ).toCreateMap(ownerUid, company.id)
      )

      if (existingEmployee != null) {
        batch.update(empRef, resolvedEmp.toUpdateMap(updatedManagers))
      } else {
        batch.set(empRef, resolvedEmp.toCreateMap(ownerUid, company.id, updatedManagers))
      }

      batch.update(
        compRef,
        mapOf(
          "managerUids" to updatedManagers,
          "memberUids" to updatedMembers,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        reqRef,
        mapOf(
          "assignedRole" to roleName,
          "status" to "APPROVED",
          "employeeId" to empId,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        memUserRef,
        mapOf(
          "role" to roleName,
          "status" to "APPROVED",
          "employeeId" to empId,
          "companyName" to company.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )

      batch.set(
        auditLogsCol(ownerUid, company.id).document(),
        AuditLog(
          entityType = "MEMBER",
          entityId = request.requesterUid,
          action = "APPROVE_JOIN_REQUEST",
          summary = "Approved ${request.requesterName} (${request.requesterEmail}) as $roleName",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, company.id)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = company.id,
        kind = "join_requests",
        docId = request.requesterUid,
        created = false,
        beforeStatus = "PENDING",
      )

      writeManagerUids(docsToSync, updatedManagers)

      empId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
      throw e
    }
  }

  /**
   * Every document whose managerUids list decides what a manager can read.
   * Only draft salaries: the rules lock approved and paid ones, so those keep the managers of their time.
   */
  private suspend fun docsWithManagers(ownerUid: String, companyId: String): List<DocumentSnapshot> =
    employeesCol(ownerUid, companyId).get().await().documents +
      attendanceCol(ownerUid, companyId).get().await().documents +
      expensesCol(ownerUid, companyId).get().await().documents +
      payrollRecordsCol(ownerUid, companyId).whereEqualTo("paymentStatus", PaymentStatus.PENDING.name).get().await().documents

  private suspend fun writeManagerUids(docs: List<DocumentSnapshot>, managers: List<String>) {
    for (chunk in docs.filter { it.get("managerUids") != managers }.chunked(350)) {
      val batch = db.batch()
      chunk.forEach { batch.update(it.reference, mapOf("managerUids" to managers, "updatedAt" to FieldValue.serverTimestamp())) }
      batch.commit().await()
    }
  }

  /**
   * Moves the old records of an employee to the account that joins now, and takes that account off the
   * records of anyone else, which an earlier link to the wrong person leaves behind. Safe to run again.
   * Reads the server copy: a record missing from the phone's cache would stay hidden from the member.
   */
  private suspend fun writeStaffUid(ownerUid: String, companyId: String, employeeId: String, staffUid: String) {
    val transactions = advanceTxCol(ownerUid, companyId)
    val collections = listOf(
      attendanceCol(ownerUid, companyId),
      advancesCol(ownerUid, companyId),
      transactions,
      expensesCol(ownerUid, companyId),
      payrollRecordsCol(ownerUid, companyId),
      payrollAdjustmentsCol(ownerUid, companyId),
    )
    for (col in collections) {
      try {
        // The rules lock reversed salaries.
        val docs = col.whereEqualTo("employeeId", employeeId).get(Source.SERVER).await().documents
          .filter { it.getString("staffUid") != staffUid }.map { it to staffUid } +
          col.whereEqualTo("staffUid", staffUid).get(Source.SERVER).await().documents
            .filter { it.getString("employeeId") != employeeId }.map { it to UNLINKED_UID }
        for (chunk in docs.filter { (doc, _) -> doc.getString("paymentStatus") != PaymentStatus.REVERSED.name }.chunked(350)) {
          val batch = db.batch()
          chunk.forEach { (doc, newUid) ->
            val updates = mutableMapOf<String, Any>("staffUid" to newUid)
            if (col != transactions) updates["updatedAt"] = FieldValue.serverTimestamp()
            batch.update(doc.reference, updates)
          }
          batch.commit().await()
        }
      } catch (e: FirebaseFirestoreException) {
        // The live rules are deployed by hand and can be older. That must not block the approval.
        if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
        handleFirestoreError(e, OperationType.UPDATE, col.path)
      }
    }
  }

  /** Adds the writes that end a member's app access. The employee document is the caller's job. */
  private fun revokeAccess(batch: WriteBatch, ownerUid: String, companyId: String, staffUid: String, membershipSnap: DocumentSnapshot?) {
    batch.update(
      companyDoc(ownerUid, companyId),
      mapOf(
        "managerUids" to FieldValue.arrayRemove(staffUid),
        "memberUids" to FieldValue.arrayRemove(staffUid),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.delete(membersCol(ownerUid, companyId).document(staffUid))
    batch.delete(joinRequestsCol(ownerUid, companyId).document(staffUid))
    if (membershipSnap?.exists() == true) {
      batch.update(membershipSnap.reference, mapOf("status" to "REMOVED", "updatedAt" to FieldValue.serverTimestamp()))
    }
  }

  /**
   * Changes the app role of a linked employee, or ends their app access when [newRole] is null.
   * The employee stays on the roster with all records. The manager lists are written first, so a
   * failure leaves the old role in place and the owner can run the same change again.
   */
  suspend fun changeMemberAccess(company: Company, employee: Employee, newRole: WorkspaceRole?): Result<Unit> = runCatching {
    val uid = requireUserId()
    val staffUid = requireNotNull(employee.staffUid?.takeIf { it.isNotBlank() }) { "${employee.name} has no app access." }
    require(newRole == null || newRole == WorkspaceRole.MANAGER || newRole == WorkspaceRole.STAFF) { "Choose Manager or Staff as the role." }
    val companyRef = companyDoc(uid, company.id)
    val empRef = employeesCol(uid, company.id).document(employee.id)
    val memberRef = membersCol(uid, company.id).document(staffUid)
    try {
      // The server copy, because the list on the phone can be older than a change made a moment ago.
      val current = companyRef.get(Source.SERVER).await().toObject(Company::class.java)?.managerUids.orEmpty()
      val managers = if (newRole == WorkspaceRole.MANAGER) (current + staffUid).distinct() else current - staffUid
      val membershipSnap = try {
        membershipsCol(staffUid).document(company.id).get().await()
      } catch (e: FirebaseFirestoreException) {
        // The rules deny a read of a membership that does not exist. Any other error stops the change.
        if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
        null
      }
      writeManagerUids(docsWithManagers(uid, company.id), managers)

      val batch = db.batch()
      if (newRole == null) {
        revokeAccess(batch, uid, company.id, staffUid, membershipSnap)
        batch.update(
          empRef,
          mapOf(
            "staffUid" to FieldValue.delete(),
            "role" to UserRole.EMPLOYEE.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      } else {
        val roleUpdate = mapOf("role" to newRole.name, "updatedAt" to FieldValue.serverTimestamp())
        batch.update(memberRef, roleUpdate)
        batch.update(empRef, roleUpdate)
        if (membershipSnap?.exists() == true) batch.update(membershipSnap.reference, roleUpdate)
        batch.update(
          companyRef,
          mapOf(
            "managerUids" to if (newRole == WorkspaceRole.MANAGER) FieldValue.arrayUnion(staffUid) else FieldValue.arrayRemove(staffUid),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
      }
      batch.set(
        auditLogsCol(uid, company.id).document(),
        AuditLog(
          entityType = "MEMBER",
          entityId = staffUid,
          action = if (newRole == null) "REMOVE_APP_ACCESS" else "CHANGE_MEMBER_ROLE",
          summary = if (newRole == null) "Removed app access of ${employee.name} (${employee.employeeCode})"
          else "Changed ${employee.name} (${employee.employeeCode}) to ${newRole.name}",
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, company.id)
      )
      batch.commit().await()
      if (membershipSnap?.exists() == true) {
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = company.id,
          kind = "memberships",
          docId = staffUid,
          created = false,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, memberRef.path)
      throw e
    }
  }

  /** The requester withdraws their own pending request: removes the request and the pending membership. */
  suspend fun cancelJoinRequest(membership: UserMembership): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(membership.status == "PENDING") { "This request is no longer waiting." }
    val reqRef = joinRequestsCol(membership.ownerUid, membership.companyId).document(uid)
    val memRef = membershipsCol(uid).document(membership.companyId)
    try {
      val batch = db.batch()
      batch.delete(reqRef)
      batch.delete(memRef)
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = membership.ownerUid,
        companyId = membership.companyId,
        kind = "join_requests",
        docId = uid,
        created = false,
        cancelled = true,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, reqRef.path)
      throw e
    }
  }

  suspend fun rejectJoinRequest(companyId: String, request: JoinRequest): Result<Unit> = runCatching {
    val ownerUid = requireUserId()
    val reqRef = joinRequestsCol(ownerUid, companyId).document(request.requesterUid)
    val memUserRef = membershipsCol(request.requesterUid).document(companyId)
    try {
      val batch = db.batch()
      batch.update(
        reqRef,
        mapOf(
          "assignedRole" to request.assignedRole,
          "status" to "REJECTED",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        memUserRef,
        mapOf(
          "role" to request.assignedRole,
          "status" to "REJECTED",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = companyId,
        kind = "join_requests",
        docId = request.requesterUid,
        created = false,
        beforeStatus = "PENDING",
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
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

  suspend fun updateBranch(companyId: String, branch: Branch): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = branchesCol(uid, companyId).document(branch.id)
    val name = branch.name.trim()
    try {
      docRef.update(
        mapOf(
          "name" to name,
          "address" to (branch.address?.trim()?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
          "phone" to (branch.phone?.trim()?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      // Employees keep a copy of the branch name.
      val staff = employeesCol(uid, companyId).whereEqualTo("branchId", branch.id).get().await().documents
      for (chunk in staff.filter { it.getString("branchName") != name }.chunked(350)) {
        val batch = db.batch()
        chunk.forEach { batch.update(it.reference, mapOf("branchName" to name, "updatedAt" to FieldValue.serverTimestamp())) }
        batch.commit().await()
      }
      writeAuditLog(uid, companyId, "COMPANY", branch.id, "UPDATE_BRANCH", "Updated branch $name")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun deleteBranch(companyId: String, branch: Branch): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(!branch.isHeadOffice) { "You cannot delete the head office. You can change its name and address." }
    val docRef = branchesCol(uid, companyId).document(branch.id)
    try {
      val staff = employeesCol(uid, companyId).whereEqualTo("branchId", branch.id).get().await().size()
      require(staff == 0) { "$staff staff use ${branch.name}. Move them to another branch first." }
      docRef.delete().await()
      writeAuditLog(uid, companyId, "COMPANY", branch.id, "DELETE_BRANCH", "Deleted branch ${branch.name}")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  // --- Employee Operations ---

  suspend fun saveEmployee(
    companyId: String,
    employee: Employee,
    isNew: Boolean,
    companyManagers: List<String> = emptyList(),
  ): Result<String> =
    runCatching {
      val uid = requireUserId()
      val docRef =
        if (isNew || employee.id.isBlank()) employeesCol(uid, companyId).document()
        else employeesCol(uid, companyId).document(employee.id)
      val managers = companyManagers.ifEmpty { employee.managerUids }
      try {
        if (isNew || employee.id.isBlank()) {
          docRef.set(employee.toCreateMap(uid, companyId, managers)).await()
          writeAuditLog(
            uid,
            companyId,
            "EMPLOYEE",
            docRef.id,
            "ADD_EMPLOYEE",
            "Added ${employee.employmentType} employee ${employee.name} (${employee.employeeCode})"
          )
        } else {
          val before = if (employee.staffUid.isNullOrBlank()) null else readForOfflineWrite(docRef)
          docRef.update(employee.toUpdateMap(managers)).await()
          if (before != null) {
            val pay = listOf("employmentType", "dailyWage", "monthlySalary", "overtimeHourlyRate", "epfApplicable", "status")
              .mapNotNull { field -> before.get(field)?.let { field to it } }.toMap()
            // Only a flag: the account numbers themselves must not leave the app.
            val paymentDetailsChanged = listOf(
              "bankAccountNumber" to employee.bankAccountNumber,
              "ifscCode" to employee.ifscCode,
              "upiId" to employee.upiId,
            ).any { (field, new) -> before.getString(field).orEmpty() != new?.trim().orEmpty() }
            NotificationWebhookClient.notifyAsync(
              ownerUid = uid,
              companyId = companyId,
              kind = "employees",
              docId = docRef.id,
              created = false,
              beforePay = pay + ("paymentDetailsChanged" to paymentDetailsChanged),
            )
          }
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

  suspend fun deleteEmployee(
    company: Company,
    employee: Employee,
    keepFinancialHistory: Boolean,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val empRef = employeesCol(uid, company.id).document(employee.id)
    val staffUid = employee.staffUid?.takeIf { it.isNotBlank() }

    try {
      // Load membership doc if linked to an app account
      val membershipSnap = if (staffUid != null) {
        runCatching { membershipsCol(staffUid).document(company.id).get().await() }.getOrNull()
      } else null
      if (staffUid != null && staffUid in company.managerUids) {
        // Without this, a removed manager can still read the records that list them.
        writeManagerUids(docsWithManagers(uid, company.id), company.managerUids - staffUid)
      }

      if (keepFinancialHistory) {
        val batch = db.batch()
        val empUpdates = mutableMapOf<String, Any>(
          "status" to EmployeeStatus.INACTIVE.name,
          "staffUid" to FieldValue.delete(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        // Someone already inactive left earlier; today would pay them for days they did not work.
        if (employee.status == EmployeeStatus.ACTIVE.name) empUpdates["leavingDate"] = currentDateIso()
        batch.update(empRef, empUpdates)

        if (staffUid != null) revokeAccess(batch, uid, company.id, staffUid, membershipSnap)

        batch.set(
          auditLogsCol(uid, company.id).document(),
          AuditLog(
            entityType = "EMPLOYEE",
            entityId = employee.id,
            action = "ARCHIVE_EMPLOYEE_KEEP_FINANCE",
            summary = "Removed ${employee.name} (${employee.employeeCode}) from active roster while keeping previous payment & financial records",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, company.id)
        )
        batch.commit().await()
      } else {
        // Delete Fully: employee doc + attendance + advances + advance_transactions + expenses + payroll_records + whatsapp_logs
        val attDocs = attendanceCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents
        val advDocs = advancesCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents
        val advTxDocs = advanceTxCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents
        val expDocs = expensesCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents
        val payrollDocs = payrollRecordsCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents
        val waDocs = whatsappLogsCol(uid, company.id).whereEqualTo("employeeId", employee.id).get().await().documents

        val affectedPeriodKeys = payrollDocs.mapNotNull { it.getString("periodKey") }.distinct()
        val deletedPayrollIds = payrollDocs.map { it.id }.toSet()

        val docRefsToDelete = (attDocs + advDocs + advTxDocs + expDocs + payrollDocs + waDocs).map { it.reference } + empRef
        for (chunk in docRefsToDelete.chunked(350)) {
          val delBatch = db.batch()
          chunk.forEach { delBatch.delete(it) }
          delBatch.commit().await()
        }

        // Recompute affected payroll_periods totals and revoke app access in final batch
        val finalBatch = db.batch()
        for (periodKey in affectedPeriodKeys) {
          val periodRef = payrollPeriodsCol(uid, company.id).document(periodKey)
          val periodSnap = periodRef.get().await()
          if (periodSnap.exists()) {
            val periodStatus = periodSnap.getString("status") ?: PayrollPeriodStatus.DRAFT.name
            if (periodStatus != PayrollPeriodStatus.REVERSED.name) {
              val remaining = payrollRecordsCol(uid, company.id)
                .whereEqualTo("periodKey", periodKey)
                .get()
                .await()
                .documents
                .filter { it.id !in deletedPayrollIds }
                .mapNotNull { it.toObject(PayrollRecord::class.java) }

              if (remaining.isEmpty() && periodStatus == PayrollPeriodStatus.DRAFT.name) {
                finalBatch.delete(periodRef)
              } else {
                finalBatch.update(periodRef, periodAfterDelete(remaining))
              }
            }
          }
        }

        if (staffUid != null) revokeAccess(finalBatch, uid, company.id, staffUid, membershipSnap)

        finalBatch.set(
          auditLogsCol(uid, company.id).document(),
          AuditLog(
            entityType = "EMPLOYEE",
            entityId = employee.id,
            action = "DELETE_EMPLOYEE_FULL",
            summary = "Permanently deleted ${employee.name} (${employee.employeeCode}) and all attendance & financial records",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, company.id)
        )
        finalBatch.commit().await()
      }
      if (staffUid != null && membershipSnap?.exists() == true) {
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = company.id,
          kind = "memberships",
          docId = staffUid,
          created = false,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (keepFinancialHistory) OperationType.UPDATE else OperationType.DELETE, empRef.path)
      throw e
    }
  }

  // --- Attendance Operations (Owner Direct + Staff/Manager Selfie+Location+Time Check-In & Approvals) ---

  suspend fun recordAttendance(
    companyId: String,
    record: AttendanceRecord,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
  ): Result<Unit> =
    runCatching {
      val uid = requireUserId()
      val docId = "${record.employeeId}_${record.date}"
      val docRef = attendanceCol(uid, companyId).document(docId)
      val managers = record.managerUids.ifEmpty { companyManagers }
      try {
        val existing = readForOfflineWrite(docRef)?.takeIf { it.exists() }
        if (existing != null) {
          docRef.update(
            record.copy(
              staffUid = record.staffUid ?: staffUid,
              approvalStatus = AttendanceApprovalStatus.APPROVED.name,
              approvedByUid = uid,
              approvedByName = currentActorDisplayName(),
              editedBy = currentActorEmail(),
            ).toUpdateMap(managers)
          ).await()
          writeAuditLog(
            uid,
            companyId,
            "ATTENDANCE",
            docId,
            "CORRECT_ATTENDANCE",
            "Updated ${record.employeeName} attendance on ${record.date} to ${record.status} (OT ${record.overtimeHours}h)"
          )
        } else {
          docRef.set(
            record.copy(
              staffUid = record.staffUid ?: staffUid,
              approvalStatus = AttendanceApprovalStatus.APPROVED.name,
              submittedByUid = uid,
              submittedByRole = WorkspaceRole.OWNER.name,
              approvedByUid = uid,
              approvedByName = currentActorDisplayName(),
              editedBy = currentActorEmail(),
            ).toCreateMap(uid, companyId, managers)
          ).await()
        }
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "attendance",
          docId = docId,
          created = existing == null,
          // Legacy records without approvalStatus were owner-entered, so they count as APPROVED.
          beforeStatus = existing?.let { it.getString("approvalStatus") ?: AttendanceApprovalStatus.APPROVED.name },
          beforeAttendanceStatus = existing?.getString("status"),
          beforeRangeAuditId = existing?.getString("rangeAuditId"),
          beforeOvertimeHours = existing?.getDouble("overtimeHours"),
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, docRef.path)
        throw e
      }
    }

  /**
   * Reads [docRef] from the server. When the server cannot be reached, reads the phone cache instead,
   * so the caller can queue its write offline. Returns null when neither source has the document.
   * shortcut: a record that exists on the server but not in the cache is treated as new; the queued
   * set() changes createdAt, so the update rule rejects it on sync. The attendance listener keeps
   * the month in cache, so this is rare; add a server-side merge if it shows up in error logs.
   */
  private suspend fun readForOfflineWrite(docRef: DocumentReference): DocumentSnapshot? {
    val serverTask = docRef.get()
    var serverUnavailable = false
    val fromServer = try {
      withTimeoutOrNull(SERVER_READ_TIMEOUT_MS) { serverTask.await() }
    } catch (e: FirebaseFirestoreException) {
      if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
      serverUnavailable = true
      null
    }
    if (fromServer != null) return fromServer
    val fromCache = try {
      docRef.get(Source.CACHE).await()
    } catch (e: FirebaseFirestoreException) {
      // The cache throws UNAVAILABLE when it has no copy of the document.
      if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
      null
    }
    if (fromCache != null || serverUnavailable) return fromCache
    // Slow but online: a cache miss must not become a blind set(), so wait for the server answer.
    return try {
      serverTask.await()
    } catch (e: FirebaseFirestoreException) {
      if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE) throw e
      null
    }
  }

  suspend fun applyStaffAttendance(
    ownerUid: String,
    company: Company,
    employee: Employee,
    status: String,
    checkInTime: String,
    latitude: Double,
    longitude: Double,
    locationAddress: String,
    selfieBase64: String,
    notes: String?,
    myRole: WorkspaceRole,
  ): Result<Unit> = runCatching {
    val myUid = requireUserId()
    val today = currentDateIso()
    val docId = "${employee.id}_$today"
    val docRef = attendanceCol(ownerUid, company.id).document(docId)
    val existing = docRef.get().await()
    val isReapply = if (existing.exists()) {
      val curApproval = existing.getString("approvalStatus") ?: AttendanceApprovalStatus.PENDING_APPROVAL.name
      if (curApproval != AttendanceApprovalStatus.REJECTED.name) {
        throw IllegalStateException("You already sent today's attendance.")
      }
      true
    } else {
      false
    }
    require(selfieBase64.isNotBlank()) { "Please capture your selfie before submitting attendance." }
    require(locationAddress.isNotBlank()) { "Please capture your current location before submitting attendance." }

    val cleanLocation = locationAddress.take(300)
    val cleanSelfie = selfieBase64.take(80000)
    val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
    val actorName = currentActorDisplayName()

    val record = AttendanceRecord(
      id = docId,
      userId = ownerUid,
      companyId = company.id,
      staffUid = myUid,
      managerUids = company.managerUids,
      employeeId = employee.id,
      employeeName = employee.name,
      date = today,
      monthKey = today.take(7),
      status = status,
      approvalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
      submittedByUid = myUid,
      submittedByRole = myRole.name,
      checkInTime = checkInTime,
      latitude = latitude,
      longitude = longitude,
      locationAddress = cleanLocation,
      selfieBase64 = cleanSelfie,
      notes = cleanNotes,
      editedBy = actorName,
    )

    try {
      val batch = db.batch()
      if (isReapply) {
        val reapplyPayload = mapOf<String, Any>(
          "status" to status,
          "approvalStatus" to AttendanceApprovalStatus.PENDING_APPROVAL.name,
          "checkInTime" to checkInTime,
          "latitude" to latitude,
          "longitude" to longitude,
          "locationAddress" to cleanLocation,
          "selfieBase64" to cleanSelfie,
          "selfieCapturedAt" to FieldValue.serverTimestamp(),
          "selfieDeletedAt" to FieldValue.delete(),
          "notes" to (cleanNotes ?: FieldValue.delete()),
          "approvedByUid" to FieldValue.delete(),
          "approvedByName" to FieldValue.delete(),
          "rejectionReason" to FieldValue.delete(),
          "editedBy" to actorName,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        batch.update(docRef, reapplyPayload)
      } else {
        batch.set(docRef, record.toCreateMap(ownerUid, company.id, company.managerUids))
      }
      batch.set(
        auditLogsCol(ownerUid, company.id).document(),
        AuditLog(
          entityType = "ATTENDANCE",
          entityId = docId,
          action = if (isReapply) "REAPPLY_SELFIE_ATTENDANCE" else "APPLY_SELFIE_ATTENDANCE",
          summary = "${employee.name} ${if (isReapply) "re-applied" else "applied"} for $today attendance at $checkInTime ($cleanLocation)",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, company.id)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = company.id,
        kind = "attendance",
        docId = docId,
        created = !isReapply,
        beforeStatus = if (isReapply) AttendanceApprovalStatus.REJECTED.name else null,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isReapply) OperationType.UPDATE else OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun approveOrRejectAttendance(
    ownerUid: String,
    companyId: String,
    record: AttendanceRecord,
    approve: Boolean,
    approverRole: WorkspaceRole,
    rejectionReason: String? = null,
  ): Result<Unit> = runCatching {
    val myUid = requireUserId()
    val approverName = currentActorDisplayName()
    if (approverRole == WorkspaceRole.MANAGER) {
      require(record.staffUid != myUid && record.submittedByUid != myUid) {
        "Managers cannot approve their own attendance. Another Manager or the Owner must approve it."
      }
      require(record.date == currentDateIso()) {
        "Managers can only approve attendance on the same day."
      }
    }
    val docRef = attendanceCol(ownerUid, companyId).document(record.id)
    val newApprovalStatus =
      if (approve) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.REJECTED.name

    val payload = buildMap<String, Any> {
      put("status", record.status)
      put("approvalStatus", newApprovalStatus)
      put("approvedByUid", myUid)
      put("approvedByName", approverName)
      put("editedBy", approverName)
      if (!approve && !rejectionReason.isNullOrBlank()) {
        put("rejectionReason", rejectionReason.trim().take(300))
      }
      put("updatedAt", FieldValue.serverTimestamp())
    }

    try {
      val batch = db.batch()
      batch.update(docRef, payload)
      batch.set(
        auditLogsCol(ownerUid, companyId).document(),
        AuditLog(
          entityType = "ATTENDANCE",
          entityId = record.id,
          action = if (approve) "APPROVE_ATTENDANCE" else "REJECT_ATTENDANCE",
          summary = "${if (approve) "Approved" else "Rejected"} ${record.employeeName} attendance on ${record.date}",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, companyId)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = companyId,
        kind = "attendance",
        docId = record.id,
        created = false,
        beforeStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  /** Puts a day back to "not marked". Refused when the salary of that month is approved or paid. */
  suspend fun deleteAttendance(companyId: String, record: AttendanceRecord): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = attendanceCol(uid, companyId).document(record.id)
    val salaryRef = payrollRecordsCol(uid, companyId).document("${record.monthKey}_${record.employeeId}")
    try {
      db.runTransaction { tx ->
        require(!isSalaryLocked(tx.get(salaryRef))) {
          "The ${monthLabel(record.monthKey)} salary of ${record.employeeName} is approved or paid. Reopen it before you clear attendance."
        }
        tx.delete(docRef)
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "ATTENDANCE",
            entityId = record.id,
            action = "DELETE_ATTENDANCE",
            summary = "Cleared ${record.employeeName} attendance on ${record.date} (was ${record.status})",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
        null
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      throw e
    }
  }

  suspend fun bulkMarkAttendance(
    companyId: String,
    employees: List<Employee>,
    date: String,
    status: String,
    overtimeHours: Double = 0.0,
    companyManagers: List<String> = emptyList(),
  ): Result<AttendanceRangeResult> = runCatching {
    val uid = requireUserId()
    val monthKey = date.take(7)
    val actor = currentActorEmail()
    val actorName = currentActorDisplayName()
    var created = 0
    var updated = 0
    var skipped = 0
    try {
      for (chunk in employees.chunked(200)) {
        val batch = db.batch()
        var opsInBatch = 0
        // docId, previous approvalStatus (null = new record), previous snapshot; notified only after the batch commits.
        val written = mutableListOf<Triple<String, String?, DocumentSnapshot>>()
        for (emp in chunk) {
          val salarySnap = payrollRecordsCol(uid, companyId).document("${monthKey}_${emp.id}").get().await()
          if (isSalaryLocked(salarySnap)) {
            skipped++
            continue
          }
          val docId = "${emp.id}_$date"
          val docRef = attendanceCol(uid, companyId).document(docId)
          val existingSnap = docRef.get().await()
          val existing = if (existingSnap.exists()) existingSnap.toObject(AttendanceRecord::class.java) else null
          val plan = AttendanceRangePlanner.plan(date, status, existing, salaryLocked = false)
          if (!AttendanceRangePlanner.shouldWrite(plan, overwriteConflicts = false)) {
            skipped++
            continue
          }
          if (existing == null) {
            val rec = AttendanceRecord(
              employeeId = emp.id,
              employeeName = emp.name,
              staffUid = emp.staffUid,
              managerUids = emp.managerUids.ifEmpty { companyManagers },
              date = date,
              monthKey = monthKey,
              status = status,
              approvalStatus = AttendanceApprovalStatus.APPROVED.name,
              submittedByUid = uid,
              submittedByRole = WorkspaceRole.OWNER.name,
              approvedByUid = uid,
              approvedByName = actorName,
              overtimeHours = overtimeHours,
              notes = "Owner bulk entry",
              editedBy = actor,
            )
            batch.set(docRef, rec.toCreateMap(uid, companyId))
            written += Triple(docId, null, existingSnap)
            created++
            opsInBatch++
          } else {
            batch.update(
              docRef,
              mapOf(
                "status" to status,
                "approvalStatus" to AttendanceApprovalStatus.APPROVED.name,
                "approvedByUid" to uid,
                "approvedByName" to actorName,
                "overtimeHours" to roundMoney(overtimeHours),
                "rejectionReason" to FieldValue.delete(),
                "editedBy" to actor,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            written += Triple(docId, existing.approvalStatus, existingSnap)
            updated++
            opsInBatch++
          }
        }
        if (opsInBatch > 0) {
          batch.commit().await()
          written.forEach { (docId, beforeStatus, before) ->
            NotificationWebhookClient.notifyAsync(
              ownerUid = uid,
              companyId = companyId,
              kind = "attendance",
              docId = docId,
              created = beforeStatus == null,
              beforeStatus = beforeStatus,
              beforeAttendanceStatus = before.getString("status"),
              beforeRangeAuditId = before.getString("rangeAuditId"),
            )
          }
        }
      }
      if (created > 0 || updated > 0) {
        writeAuditLog(
          uid,
          companyId,
          "ATTENDANCE",
          date,
          "BULK_ATTENDANCE",
          "Bulk marked $status on $date: $created added, $updated updated, $skipped protected/skipped"
        )
      }
      AttendanceRangeResult(created = created, updated = updated, skipped = skipped)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "attendance/bulk")
      throw e
    }
  }

  private fun isSalaryLocked(snap: DocumentSnapshot): Boolean =
    snap.exists() && snap.getString("paymentStatus") in setOf(PaymentStatus.APPROVED.name, PaymentStatus.PAID.name)

  /** Read-only: shows the owner what a bulk range entry would do to each day before anything is written. */
  suspend fun previewAttendanceRange(
    companyId: String,
    employee: Employee,
    statusByDate: Map<String, String>,
  ): Result<List<RangeDayPlan>> = runCatching {
    val uid = requireUserId()
    val lockedMonths = statusByDate.keys.map { it.take(7) }.distinct().filter { month ->
      isSalaryLocked(payrollRecordsCol(uid, companyId).document("${month}_${employee.id}").get().await())
    }.toSet()
    statusByDate.toSortedMap().map { (date, status) ->
      val snap = attendanceCol(uid, companyId).document("${employee.id}_$date").get().await()
      val existing = if (snap.exists()) snap.toObject(AttendanceRecord::class.java) else null
      AttendanceRangePlanner.plan(date, status, existing, date.take(7) in lockedMonths)
    }
  }

  data class AttendanceRangeResult(val created: Int, val updated: Int, val skipped: Int)

  /**
   * Owner bulk entry for one employee over a date range. Writes ordinary daily records
   * ("{employeeId}_{date}"), re-checks every day inside one transaction, and writes one audit entry.
   */
  suspend fun applyAttendanceRange(
    companyId: String,
    employee: Employee,
    statusByDate: Map<String, String>,
    overwriteConflicts: Boolean,
    companyManagers: List<String> = emptyList(),
  ): Result<AttendanceRangeResult> = runCatching {
    val uid = requireUserId()
    require(statusByDate.isNotEmpty() && statusByDate.size <= AttendanceRangePlanner.MAX_DAYS) {
      "Choose between 1 and ${AttendanceRangePlanner.MAX_DAYS} days."
    }
    val dates = statusByDate.keys.sorted()
    val actorEmail = currentActorEmail()
    val actorName = currentActorDisplayName()
    val managers = employee.managerUids.ifEmpty { companyManagers }
    val auditRef = auditLogsCol(uid, companyId).document()
    try {
      db.runTransaction { tx ->
        val lockedMonths = dates.map { it.take(7) }.distinct().filter { month ->
          isSalaryLocked(tx.get(payrollRecordsCol(uid, companyId).document("${month}_${employee.id}")))
        }.toSet()
        val plans = dates.map { date ->
          val snap = tx.get(attendanceCol(uid, companyId).document("${employee.id}_$date"))
          val existing = if (snap.exists()) snap.toObject(AttendanceRecord::class.java) else null
          AttendanceRangePlanner.plan(date, statusByDate.getValue(date), existing, date.take(7) in lockedMonths)
        }
        var created = 0
        var updated = 0
        plans.forEach { p ->
          if (!AttendanceRangePlanner.shouldWrite(p, overwriteConflicts)) return@forEach
          val ref = attendanceCol(uid, companyId).document("${employee.id}_${p.date}")
          if (p.existingStatus == null) {
            tx.set(
              ref,
              AttendanceRecord(
                employeeId = employee.id,
                employeeName = employee.name,
                staffUid = employee.staffUid,
                date = p.date,
                monthKey = p.date.take(7),
                status = p.desiredStatus,
                approvalStatus = AttendanceApprovalStatus.APPROVED.name,
                submittedByUid = uid,
                submittedByRole = WorkspaceRole.OWNER.name,
                approvedByUid = uid,
                approvedByName = actorName,
                notes = "Owner bulk entry",
                editedBy = actorEmail,
              ).toCreateMap(uid, companyId, managers) +
                // Tells the notify trigger to skip per-day pushes; the audit log sends one summary.
                ("rangeAuditId" to auditRef.id),
            )
            created++
          } else {
            tx.update(
              ref,
              mapOf(
                "status" to p.desiredStatus,
                "approvalStatus" to AttendanceApprovalStatus.APPROVED.name,
                "approvedByUid" to uid,
                "approvedByName" to actorName,
                "rejectionReason" to FieldValue.delete(),
                "editedBy" to actorEmail,
                "rangeAuditId" to auditRef.id,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            updated++
          }
        }
        val skipped = plans.size - created - updated
        val present = plans.count { it.desiredStatus == "PRESENT" }
        tx.set(
          auditRef,
          AuditLog(
            entityType = "ATTENDANCE",
            entityId = employee.id,
            action = "BULK_ATTENDANCE_RANGE",
            summary = "$actorName set ${employee.name} attendance ${dates.first()} to ${dates.last()} " +
              "($present Present, ${plans.size - present} Absent/other): $created new, $updated updated, $skipped skipped",
            actorEmail = actorEmail,
          ).toCreateMap(uid, companyId),
        )
        AttendanceRangeResult(created, updated, skipped)
      }.await().also { result ->
        if (result.created + result.updated > 0) NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "audit_logs",
          docId = auditRef.id,
          created = true,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "attendance/range")
      throw e
    }
  }

  // --- Advance Operations (Owner Disburse, Staff Request -> Owner Approve -> Next Month Processing) ---

  suspend fun disburseAdvance(
    companyId: String,
    advance: Advance,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val advRef = advancesCol(uid, companyId).document()
    val txRef = advanceTxCol(uid, companyId).document()
    val empRef = employeesCol(uid, companyId).document(advance.employeeId)
    val auditRef = auditLogsCol(uid, companyId).document()

    val cleanAdvance = advance.copy(
      staffUid = advance.staffUid ?: staffUid,
      managerUids = advance.managerUids.ifEmpty { companyManagers },
      recoveredAmount = 0.0,
      remainingBalance = roundMoney(advance.amount),
      recoveryStartMonth = advance.recoveryStartMonth ?: nextMonthKey(advance.disbursementDate.take(7).ifBlank { currentMonthKey() }),
      status = AdvanceStatus.ACTIVE.name,
    )
    val tx = AdvanceTransaction(
      staffUid = cleanAdvance.staffUid,
      advanceId = advRef.id,
      employeeId = advance.employeeId,
      employeeName = advance.employeeName,
      type = AdvanceTxType.DISBURSEMENT.name,
      amount = roundMoney(advance.amount),
      balanceAfter = roundMoney(advance.amount),
      date = advance.disbursementDate,
      note = advance.reason ?: "Salary advance paid",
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
            summary = "Paid ${formatInr(cleanAdvance.amount)} advance to ${advance.employeeName} (recovery starts ${cleanAdvance.recoveryStartMonth?.let { monthLabel(it) } ?: "next month"})",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
      }.await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "advances",
        docId = advRef.id,
        created = true,
      )
      advRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, advRef.path)
      throw e
    }
  }

  suspend fun requestAdvance(
    ownerUid: String,
    company: Company,
    advance: Advance,
  ): Result<String> = runCatching {
    val myUid = requireUserId()
    val advRef = advancesCol(ownerUid, company.id).document()
    val nextMonth = nextMonthKey(currentMonthKey())
    val reqAdvance = advance.copy(
      staffUid = myUid,
      managerUids = company.managerUids,
      requestedAmount = roundMoney(advance.amount),
      recoveredAmount = 0.0,
      remainingBalance = roundMoney(advance.amount),
      disbursementDate = currentDateIso(),
      recoveryStartMonth = nextMonth,
      status = AdvanceStatus.PENDING_OWNER.name,
    )
    try {
      val batch = db.batch()
      batch.set(advRef, reqAdvance.toCreateMap(ownerUid, company.id, company.managerUids))
      batch.set(
        auditLogsCol(ownerUid, company.id).document(),
        AuditLog(
          entityType = "ADVANCE",
          entityId = advRef.id,
          action = "REQUEST_ADVANCE",
          summary = "${advance.employeeName} requested ${formatInr(advance.amount)} advance (for $nextMonth)",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, company.id)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = company.id,
        kind = "advances",
        docId = advRef.id,
        created = true,
      )
      advRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, advRef.path)
      throw e
    }
  }

  suspend fun reviewAdvanceRequest(
    companyId: String,
    advance: Advance,
    approve: Boolean,
    recoveryMode: String = advance.recoveryMode,
    installmentAmount: Double = advance.installmentAmount,
    rejectionReason: String? = null,
    approvedAmount: Double = advance.amount,
    recoverFromCurrentMonth: Boolean = false,
  ): Result<Unit> = runCatching {
    val ownerUid = requireUserId()
    val advRef = advancesCol(ownerUid, companyId).document(advance.id)
    val empRef = employeesCol(ownerUid, companyId).document(advance.employeeId)
    val txRef = advanceTxCol(ownerUid, companyId).document("DISB_${advance.id}")
    val auditRef = auditLogsCol(ownerUid, companyId).document()
    val startMonth = if (recoverFromCurrentMonth) currentMonthKey() else nextMonthKey(currentMonthKey())
    val today = currentDateIso()
    val requested = advance.requestedAmount ?: advance.amount
    val granted = roundMoney(approvedAmount)
    if (approve) {
      require(granted > 0.0 && granted <= requested) {
        "Approved amount must be between ₹1 and the requested ${formatInr(requested)}."
      }
    }

    try {
      if (approve) {
        db.runTransaction { transaction ->
          val advSnap = transaction.get(advRef)
          require(advSnap.getString("status") == AdvanceStatus.PENDING_OWNER.name) {
            "This advance request was already reviewed."
          }
          val empSnap = transaction.get(empRef)
          val currentOutstanding = empSnap.getDouble("outstandingAdvance") ?: 0.0
          val newOutstanding = roundMoney(currentOutstanding + granted)

          transaction.update(
            advRef,
            mapOf(
              "status" to AdvanceStatus.ACTIVE.name,
              "amount" to granted,
              "requestedAmount" to roundMoney(requested),
              "remainingBalance" to granted,
              "disbursementDate" to today,
              "recoveryMode" to recoveryMode,
              "installmentAmount" to roundMoney(min(installmentAmount, granted)),
              "recoveryStartMonth" to startMonth,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          transaction.set(
            txRef,
            AdvanceTransaction(
              staffUid = advance.staffUid,
              advanceId = advance.id,
              employeeId = advance.employeeId,
              employeeName = advance.employeeName,
              type = AdvanceTxType.DISBURSEMENT.name,
              amount = granted,
              balanceAfter = granted,
              date = today,
              note = "Approved ${formatInr(granted)} of ${formatInr(requested)} requested (recovery from ${monthLabel(startMonth)})",
            ).toCreateMap(ownerUid, companyId)
          )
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
              entityId = advance.id,
              action = "APPROVE_ADVANCE",
              summary = "Approved ${formatInr(granted)} of ${formatInr(requested)} advance for ${advance.employeeName} (recovery from $startMonth)",
              actorEmail = currentActorEmail(),
            ).toCreateMap(ownerUid, companyId)
          )
        }.await()
      } else {
        val payload = buildMap<String, Any> {
          put("status", AdvanceStatus.REJECTED.name)
          if (!rejectionReason.isNullOrBlank()) {
            put("rejectionReason", rejectionReason.trim().take(300))
          }
          put("updatedAt", FieldValue.serverTimestamp())
        }
        advRef.update(payload).await()
        writeAuditLog(
          ownerUid,
          companyId,
          "ADVANCE",
          advance.id,
          "REJECT_ADVANCE",
          "Rejected advance request of ${formatInr(advance.amount)} from ${advance.employeeName}"
        )
      }
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = companyId,
        kind = "advances",
        docId = advance.id,
        created = false,
        beforeStatus = AdvanceStatus.PENDING_OWNER.name,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, advRef.path)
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
      "Repayment cannot be more than the remaining balance of ${formatInr(advance.remainingBalance)}."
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
        require(actualRepay > 0.0) { "This advance is already fully repaid." }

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
            staffUid = advance.staffUid,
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
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "advance_transactions",
        docId = txRef.id,
        created = true,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, advRef.path)
      throw e
    }
  }

  /** Removes an advance recorded by mistake. Refused after any recovery, because money already moved against it. */
  suspend fun cancelAdvance(companyId: String, advance: Advance): Result<Unit> = runCatching {
    val uid = requireUserId()
    val advRef = advancesCol(uid, companyId).document(advance.id)
    val empRef = employeesCol(uid, companyId).document(advance.employeeId)
    try {
      val salary = payrollRecordsCol(uid, companyId).whereEqualTo("employeeId", advance.employeeId).get().await().documents.firstOrNull {
        it.getString("paymentStatus") in listOf(PaymentStatus.PENDING.name, PaymentStatus.APPROVED.name) && (it.getDouble("advanceRecovery") ?: 0.0) > 0.0
      }
      require(salary == null) {
        "The unpaid ${monthLabel(salary?.getString("periodKey").orEmpty())} salary of ${advance.employeeName} takes back an advance. Delete that draft salary first. Reopen it if it is approved."
      }
      val txRefs = advanceTxCol(uid, companyId).whereEqualTo("advanceId", advance.id).get().await().documents.map { it.reference }
      db.runTransaction { tx ->
        val advSnap = tx.get(advRef)
        val empSnap = tx.get(empRef)
        require(advSnap.getString("status") == AdvanceStatus.ACTIVE.name) { "This advance is no longer active." }
        require((advSnap.getDouble("recoveredAmount") ?: 0.0) == 0.0) {
          "Part of this advance is already recovered, so you cannot cancel it. Record a repayment for the rest."
        }
        val amount = advSnap.getDouble("remainingBalance") ?: 0.0
        tx.delete(advRef)
        txRefs.forEach { tx.delete(it) }
        if (empSnap.exists()) {
          tx.update(
            empRef,
            mapOf(
              "outstandingAdvance" to roundMoney(((empSnap.getDouble("outstandingAdvance") ?: 0.0) - amount).coerceAtLeast(0.0)),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "ADVANCE",
            entityId = advance.id,
            action = "CANCEL_ADVANCE",
            summary = "Cancelled ${formatInr(amount)} advance of ${advance.employeeName} dated ${advance.disbursementDate}",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
        null
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, advRef.path)
      throw e
    }
  }

  // --- Expense Operations (Two-Step Approval: Staff -> Manager -> Owner -> Same-Month Payroll) ---

  suspend fun submitExpense(
    ownerUid: String,
    companyId: String,
    expense: Expense,
    myRole: WorkspaceRole = WorkspaceRole.OWNER,
    companyManagers: List<String> = emptyList(),
    staffUid: String? = null,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    require(expense.category != ExpenseCategory.OTHER.name) {
      "You cannot use the Other category for new expenses. Choose a different category."
    }
    val docRef = expensesCol(ownerUid, companyId).document()
    val initialStatus =
      if (myRole == WorkspaceRole.OWNER && expense.status == ExpenseStatus.APPROVED.name) {
        ExpenseStatus.APPROVED.name
      } else {
        ExpenseStatus.PENDING_MANAGER.name
      }
    val resolvedStaffUid =
      if (myRole == WorkspaceRole.OWNER) (expense.staffUid ?: staffUid)
      else uid
    val managers = expense.managerUids.ifEmpty { companyManagers }

    try {
      val batch = db.batch()
      batch.set(
        docRef,
        expense.copy(
          staffUid = resolvedStaffUid,
          managerUids = managers,
          status = initialStatus,
        ).toCreateMap(ownerUid, companyId, managers)
      )
      batch.set(
        auditLogsCol(ownerUid, companyId).document(),
        AuditLog(
          entityType = "EXPENSE",
          entityId = docRef.id,
          action = "SUBMIT_EXPENSE",
          summary = "${expense.employeeName} submitted ${expense.category} expense of ${formatInr(expense.amount)} ($initialStatus)",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, companyId)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = companyId,
        kind = "expenses",
        docId = docRef.id,
        created = true,
      )
      docRef.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  suspend fun managerReviewExpense(
    ownerUid: String,
    companyId: String,
    expense: Expense,
    approve: Boolean,
    rejectionReason: String? = null,
  ): Result<Unit> = runCatching {
    val myUid = requireUserId()
    val managerName = currentActorDisplayName()
    require(expense.staffUid != myUid) { "Managers cannot approve their own expense claim." }
    require(expense.status == ExpenseStatus.PENDING_MANAGER.name) { "This expense is no longer waiting for a manager to review it." }

    val docRef = expensesCol(ownerUid, companyId).document(expense.id)
    val newStatus = if (approve) ExpenseStatus.PENDING_OWNER.name else ExpenseStatus.REJECTED.name
    val payload = buildMap<String, Any> {
      put("status", newStatus)
      put("managerApprovedBy", managerName)
      if (!approve && !rejectionReason.isNullOrBlank()) {
        put("rejectionReason", rejectionReason.trim().take(300))
      }
      put("updatedAt", FieldValue.serverTimestamp())
    }
    try {
      val batch = db.batch()
      batch.update(docRef, payload)
      batch.set(
        auditLogsCol(ownerUid, companyId).document(),
        AuditLog(
          entityType = "EXPENSE",
          entityId = expense.id,
          action = if (approve) "MANAGER_APPROVE_EXPENSE" else "MANAGER_REJECT_EXPENSE",
          summary = "$managerName ${if (approve) "forwarded to Owner" else "rejected"} ${expense.employeeName} expense (${formatInr(expense.amount)})",
          actorEmail = currentActorEmail(),
        ).toCreateMap(ownerUid, companyId)
      )
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = ownerUid,
        companyId = companyId,
        kind = "expenses",
        docId = expense.id,
        created = false,
        beforeStatus = ExpenseStatus.PENDING_MANAGER.name,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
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
    val ownerName = currentActorDisplayName()
    val docRef = expensesCol(uid, companyId).document(expense.id)
    val newStatus = if (approve) ExpenseStatus.APPROVED.name else ExpenseStatus.REJECTED.name
    val payload = buildMap<String, Any> {
      put("status", newStatus)
      put("ownerApprovedBy", ownerName)
      if (!approve && !rejectionReason.isNullOrBlank()) {
        put("rejectionReason", rejectionReason.trim().take(300))
      }
      // The owner can approve a claim that was rejected before; the old reason no longer applies.
      if (approve) put("rejectionReason", FieldValue.delete())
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
        "${if (approve) "Owner approved for same-month payroll" else "Rejected"} ${expense.employeeName} expense of ${formatInr(expense.amount)}"
      )
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "expenses",
        docId = expense.id,
        created = false,
        beforeStatus = expense.status,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  /** Deletes a wrong or duplicate expense. Refused when it is settled, or when a salary already counts it. */
  suspend fun deleteExpense(companyId: String, expense: Expense): Result<Unit> = runCatching {
    val uid = requireUserId()
    val docRef = expensesCol(uid, companyId).document(expense.id)
    try {
      val salary = payrollRecordsCol(uid, companyId).whereArrayContains("expenseIds", expense.id).get().await().documents
        .firstOrNull { it.getString("paymentStatus") != PaymentStatus.REVERSED.name }
      require(salary == null) {
        "This expense is in the ${monthLabel(salary?.getString("periodKey").orEmpty())} salary of ${expense.employeeName}. Delete that draft salary first. Reopen it if it is approved."
      }
      db.runTransaction { tx ->
        require(tx.get(docRef).getString("status") != ExpenseStatus.REIMBURSED.name) { "This expense is already settled in a paid salary." }
        tx.delete(docRef)
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "EXPENSE",
            entityId = expense.id,
            action = "DELETE_EXPENSE",
            summary = "Deleted ${expense.employeeName} expense of ${formatInr(expense.amount)} dated ${expense.transactionDate} (${expense.status})",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
        null
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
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
      // Locking is per employee record: only PENDING records are recalculated below; APPROVED/PAID stay untouched.
      val existingPeriod = periodRef.get().await()
      val existingRecs = records.associate { rec ->
        rec.employeeId to payrollRecordsCol(uid, companyId).document("${periodKey}_${rec.employeeId}").get().await()
      }
      // Totals use the stored figures of approved/paid records, which this run does not rewrite.
      val calculated = records.map { rec ->
        val snap = existingRecs.getValue(rec.employeeId)
        if (snap.exists() && (snap.getString("paymentStatus") != PaymentStatus.PENDING.name || snap.isCustomSlip())) {
          snap.toObject(PayrollRecord::class.java) ?: rec
        } else {
          rec
        }
      }

      // Salaries of staff who left, or were made one by one, are part of the month too.
      val calculatedIds = records.map { it.employeeId }.toSet()
      val effective = calculated + payrollRecordsCol(uid, companyId).whereEqualTo("periodKey", periodKey).get().await().documents
        .filter { it.getString("employeeId") !in calculatedIds }
        .mapNotNull { it.toObject(PayrollRecord::class.java) }

      val (startDate, endDate) = monthBounds(periodKey)
      val period = PayrollPeriod(
        periodKey = periodKey,
        label = monthLabel(periodKey),
        startDate = startDate,
        endDate = endDate,
        status = PayrollPeriodStatus.DRAFT.name,
        totalEmployees = effective.size.toLong(),
        totalGross = roundMoney(effective.sumOf { it.grossEarnings }),
        totalReimbursements = roundMoney(effective.sumOf { it.reimbursements }),
        totalAdvanceRecovery = roundMoney(effective.sumOf { it.advanceRecovery }),
        totalDeductions = roundMoney(effective.sumOf { it.advanceRecovery + it.expenseDeductions + it.loanRecovery + it.epfDeduction + it.otherDeductions }),
        totalNetPayable = roundMoney(effective.sumOf { it.netPayable }),
      )

      val batch = db.batch()
      if (existingPeriod.exists()) {
        batch.update(
          periodRef,
          mapOf(
            "totalEmployees" to period.totalEmployees,
            "totalGross" to period.totalGross,
            "totalReimbursements" to period.totalReimbursements,
            "totalAdvanceRecovery" to period.totalAdvanceRecovery,
            "totalDeductions" to period.totalDeductions,
            "totalNetPayable" to period.totalNetPayable,
            "updatedAt" to FieldValue.serverTimestamp(),
          ) + if (effective.any { it.paymentStatus == PaymentStatus.PENDING.name }) reopenIfPaid(existingPeriod) else emptyMap()
        )
      } else {
        batch.set(periodRef, period.toCreateMap(uid, companyId))
      }

      for (rec in records) {
        val recId = "${periodKey}_${rec.employeeId}"
        val recRef = payrollRecordsCol(uid, companyId).document(recId)
        val existingRec = existingRecs.getValue(rec.employeeId)
        if (existingRec.exists()) {
          val recStatus = existingRec.getString("paymentStatus") ?: PaymentStatus.PENDING.name
          if (recStatus == PaymentStatus.PENDING.name && !existingRec.isCustomSlip()) {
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
      // Only drafts that a manager other than the payee can approve.
      if (records.any { r -> !existingRecs.getValue(r.employeeId).exists() && r.managerUids.any { it != r.staffUid } }) {
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "payroll_periods",
          docId = periodKey,
          created = !existingPeriod.exists(),
        )
      }
      for (rec in records) {
        val recId = "${periodKey}_${rec.employeeId}"
        val existingRec = existingRecs.getValue(rec.employeeId)
        if (!existingRec.exists()) {
          NotificationWebhookClient.notifyAsync(
            ownerUid = uid,
            companyId = companyId,
            kind = "payroll_records",
            docId = recId,
            created = true,
          )
        } else if ((existingRec.getString("paymentStatus") ?: PaymentStatus.PENDING.name) == PaymentStatus.PENDING.name && !existingRec.isCustomSlip()) {
          val prevNet = existingRec.getDouble("netPayable") ?: rec.netPayable
          if (prevNet != rec.netPayable) {
            NotificationWebhookClient.notifyAsync(
              ownerUid = uid,
              companyId = companyId,
              kind = "payroll_records",
              docId = recId,
              created = false,
              beforeStatus = PaymentStatus.PENDING.name,
              beforeNetPayable = prevNet,
            )
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, periodRef.path)
      throw e
    }
  }

  /**
   * Saves one owner-generated salary slip, automatic or custom. There is one record per employee
   * and month: a draft is replaced in place, and an approved or paid record is never overwritten.
   * Only the payroll record, the period totals and the audit log are written; attendance,
   * expense and advance documents are not touched.
   */
  suspend fun saveSinglePayrollRecord(companyId: String, record: PayrollRecord): Result<Unit> = runCatching {
    val uid = requireUserId()
    val recId = "${record.periodKey}_${record.employeeId}"
    require(record.id == recId && record.paymentStatus == PaymentStatus.PENDING.name) { "This salary slip can no longer be changed." }
    val recRef = payrollRecordsCol(uid, companyId).document(recId)
    val periodRef = payrollPeriodsCol(uid, companyId).document(record.periodKey)
    var previous: PayrollRecord? = null
    try {
      db.runTransaction { tx ->
        val snap = tx.get(recRef)
        val periodSnap = tx.get(periodRef)
        val old = if (snap.exists()) snap.toObject(PayrollRecord::class.java) else null
        if (old != null) {
          require(old.paymentStatus == PaymentStatus.PENDING.name) {
            val month = monthLabel(record.periodKey)
            when (old.paymentStatus) {
              PaymentStatus.PAID.name -> "${record.employeeName} already has a paid salary for $month. You cannot make a new slip for this month."
              PaymentStatus.REVERSED.name -> "${record.employeeName} already has a reversed salary for $month. You cannot make a new slip for this month."
              else -> "${record.employeeName} already has an approved salary for $month. Reopen it before you make a new slip."
            }
          }
        }
        previous = old
        if (old == null) tx.set(recRef, record.toCreateMap(uid, companyId)) else tx.update(recRef, record.toDraftUpdateMap())

        fun PayrollRecord?.deductions() =
          if (this == null) 0.0 else advanceRecovery + expenseDeductions + loanRecovery + epfDeduction + otherDeductions
        fun total(field: String, new: Double, oldValue: Double) =
          roundMoney((periodSnap.getDouble(field) ?: 0.0) + new - oldValue)
        if (periodSnap.exists()) {
          tx.update(
            periodRef,
            mapOf(
              "totalEmployees" to (periodSnap.getLong("totalEmployees") ?: 0L) + if (old == null) 1L else 0L,
              "totalGross" to total("totalGross", record.grossEarnings, old?.grossEarnings ?: 0.0),
              "totalReimbursements" to total("totalReimbursements", record.reimbursements, old?.reimbursements ?: 0.0),
              "totalAdvanceRecovery" to total("totalAdvanceRecovery", record.advanceRecovery, old?.advanceRecovery ?: 0.0),
              "totalDeductions" to total("totalDeductions", record.deductions(), old.deductions()),
              "totalNetPayable" to total("totalNetPayable", record.netPayable, old?.netPayable ?: 0.0),
              "updatedAt" to FieldValue.serverTimestamp(),
            ) + reopenIfPaid(periodSnap),
          )
        } else {
          val (startDate, endDate) = monthBounds(record.periodKey)
          tx.set(
            periodRef,
            PayrollPeriod(
              periodKey = record.periodKey,
              label = monthLabel(record.periodKey),
              startDate = startDate,
              endDate = endDate,
              status = PayrollPeriodStatus.DRAFT.name,
              totalEmployees = 1L,
              totalGross = roundMoney(record.grossEarnings),
              totalReimbursements = roundMoney(record.reimbursements),
              totalAdvanceRecovery = roundMoney(record.advanceRecovery),
              totalDeductions = roundMoney(record.deductions()),
              totalNetPayable = roundMoney(record.netPayable),
            ).toCreateMap(uid, companyId),
          )
        }

        val changes = record.customInputs.entries.joinToString("; ") { (k, v) -> "$k ${record.systemValues[k] ?: 0.0} -> $v" }
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "PAYROLL",
            entityId = recId,
            action = if (record.isCustom) "CUSTOM_SALARY_SLIP" else "AUTO_SALARY_SLIP",
            summary = buildString {
              append(if (record.isCustom) "Custom" else "Automatic")
              append(" salary slip for ${record.employeeName}, ${monthLabel(record.periodKey)}: Net ${formatInr(record.netPayable)}")
              if (changes.isNotEmpty()) append(". Changed: $changes")
            }.take(500),
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId),
        )
      }.await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payroll_records",
        docId = recId,
        created = previous == null,
        beforeStatus = previous?.let { PaymentStatus.PENDING.name },
        beforeNetPayable = previous?.netPayable,
      )
      if (previous == null && record.managerUids.any { it != record.staffUid }) {
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "payroll_periods",
          docId = record.periodKey,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, recRef.path)
      throw e
    }
  }

  private fun periodTotals(records: List<PayrollRecord>): Map<String, Any> = mapOf(
    "totalEmployees" to records.size.toLong(),
    "totalGross" to roundMoney(records.sumOf { it.grossEarnings }),
    "totalReimbursements" to roundMoney(records.sumOf { it.reimbursements }),
    "totalAdvanceRecovery" to roundMoney(records.sumOf { it.advanceRecovery }),
    "totalDeductions" to roundMoney(records.sumOf { it.advanceRecovery + it.expenseDeductions + it.loanRecovery + it.epfDeduction + it.otherDeductions }),
    "totalNetPayable" to roundMoney(records.sumOf { it.netPayable }),
    "updatedAt" to FieldValue.serverTimestamp(),
  )

  /** When only paid salaries remain after a delete, no later payment would close the month. */
  private fun periodAfterDelete(rest: List<PayrollRecord>): Map<String, Any> {
    val allPaid = rest.isNotEmpty() && rest.all { it.paymentStatus == PaymentStatus.PAID.name }
    return periodTotals(rest) + if (allPaid) mapOf("status" to PayrollPeriodStatus.PAID.name) else emptyMap()
  }

  /** A month with an unpaid draft is not paid. A reversed month keeps its status. */
  private fun reopenIfPaid(period: DocumentSnapshot): Map<String, Any> =
    if (period.getString("status") == PayrollPeriodStatus.PAID.name) mapOf("status" to PayrollPeriodStatus.DRAFT.name) else emptyMap()

  /** Deletes a draft salary. Approved and paid salaries stay: the owner reopens or corrects those. */
  suspend fun deleteDraftPayrollRecord(companyId: String, record: PayrollRecord): Result<Unit> = runCatching {
    val uid = requireUserId()
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    val periodRef = payrollPeriodsCol(uid, companyId).document(record.periodKey)
    try {
      // Client transactions cannot run queries, so find the other salaries first and re-read each one inside.
      val otherRefs = payrollRecordsCol(uid, companyId).whereEqualTo("periodKey", record.periodKey).get().await().documents
        .map { it.reference }.filter { it.id != record.id }
      db.runTransaction { tx ->
        val old = requireNotNull(tx.get(recRef).toObject(PayrollRecord::class.java)) { "This draft salary is already deleted." }
        val period = tx.get(periodRef)
        val rest = otherRefs.mapNotNull { tx.get(it).toObject(PayrollRecord::class.java) }
        require(old.paymentStatus == PaymentStatus.PENDING.name) { "Only a draft salary can be deleted. Reopen an approved salary first." }
        tx.delete(recRef)
        val status = period.getString("status")
        if (rest.isEmpty() && status == PayrollPeriodStatus.DRAFT.name) {
          tx.delete(periodRef)
        } else if (period.exists() && status != PayrollPeriodStatus.REVERSED.name) {
          tx.update(periodRef, periodAfterDelete(rest))
        }
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "PAYROLL",
            entityId = record.id,
            action = "DELETE_DRAFT_SALARY",
            summary = "Deleted the draft ${monthLabel(record.periodKey)} salary of ${record.employeeName} (Net ${formatInr(old.netPayable)})",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId)
        )
        null
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, recRef.path)
      throw e
    }
  }

  private fun DocumentSnapshot.isCustomSlip() = getString("generationMode") == PayrollGenerationMode.CUSTOM.name

  suspend fun updateDraftPayrollRecord(
    companyId: String,
    periodKey: String,
    updatedRecord: PayrollRecord,
    allPeriodRecords: List<PayrollRecord>,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(updatedRecord.paymentStatus == PaymentStatus.PENDING.name) {
      "You cannot change a salary after it is approved or paid."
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
          "totalDeductions" to roundMoney(mergedList.sumOf { it.expenseDeductions + it.advanceRecovery + it.loanRecovery + it.epfDeduction + it.otherDeductions }),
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
      val prevNet = allPeriodRecords.firstOrNull { it.id == updatedRecord.id }?.netPayable
      if (prevNet != null && prevNet != updatedRecord.netPayable) {
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "payroll_records",
          docId = updatedRecord.id,
          created = false,
          beforeStatus = PaymentStatus.PENDING.name,
          beforeNetPayable = prevNet,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  /**
   * Approves the given PENDING records one by one. Each record keeps its own status;
   * approval moves no money (advances and expenses settle only when the record is PAID).
   */
  suspend fun approvePayrollRecords(
    companyId: String,
    records: List<PayrollRecord>,
    /** The company owner's uid; a manager approving passes it. Defaults to the signed-in owner. */
    companyOwnerUid: String? = null,
  ): Result<Int> = runCatching {
    val approverUid = requireUserId()
    val uid = companyOwnerUid ?: approverUid
    val isManager = uid != approverUid
    // A manager never approves their own salary; the rules enforce this too.
    val pending = records.filter {
      it.paymentStatus == PaymentStatus.PENDING.name && !(isManager && it.staffUid == approverUid)
    }
    require(pending.isNotEmpty()) { "No draft salaries to approve." }
    val actor = currentActorEmail()
    var approved = 0
    val approvedIds = mutableListOf<String>()
    try {
      for (chunk in pending.chunked(200)) {
        val chunkApprovedIds = mutableListOf<String>()
        db.runTransaction { tx ->
          chunkApprovedIds.clear()
          val refs = chunk.map { payrollRecordsCol(uid, companyId).document(it.id) }
          val fresh = refs.map { tx.get(it) }
          fresh.forEachIndexed { i, snap ->
            // A record edited or approved elsewhere since the screen loaded is skipped, not overwritten.
            if (snap.getString("paymentStatus") != PaymentStatus.PENDING.name) return@forEachIndexed
            approved++
            chunkApprovedIds.add(chunk[i].id)
            tx.update(
              refs[i],
              mapOf(
                "paymentStatus" to PaymentStatus.APPROVED.name,
                "approvedByUid" to approverUid,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            tx.set(
              auditLogsCol(uid, companyId).document(),
              AuditLog(
                entityType = "PAYROLL",
                entityId = chunk[i].id,
                action = "APPROVE_SALARY",
                summary = "Approved ${chunk[i].employeeName} salary for ${monthLabel(chunk[i].periodKey)} (Net ${formatInr(snap.getDouble("netPayable") ?: 0.0)})",
                actorEmail = actor,
              ).toCreateMap(uid, companyId),
            )
          }
        }.await()
        approvedIds.addAll(chunkApprovedIds)
      }
      approvedIds.forEach { recId ->
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "payroll_records",
          docId = recId,
          created = false,
          beforeStatus = PaymentStatus.PENDING.name,
        )
      }
      approved
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "payroll_records/approve")
      throw e
    }
  }

  /** APPROVED -> PENDING so an unsent salary can be corrected. Paid salaries cannot be reopened. */
  suspend fun reopenPayrollRecord(companyId: String, record: PayrollRecord, reason: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(reason.isNotBlank()) { "A reason is required to reopen an approved salary." }
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    try {
      db.runTransaction { tx ->
        val snap = tx.get(recRef)
        require(snap.getString("paymentStatus") == PaymentStatus.APPROVED.name) {
          "Only approved, unpaid salaries can be reopened. Use a correction for paid salaries."
        }
        tx.update(
          recRef,
          mapOf(
            "paymentStatus" to PaymentStatus.PENDING.name,
            "approvedByUid" to FieldValue.delete(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "PAYROLL",
            entityId = record.id,
            action = "REOPEN_SALARY",
            summary = "Reopened ${record.employeeName} salary for ${monthLabel(record.periodKey)}: ${reason.trim()}",
            actorEmail = currentActorEmail(),
          ).toCreateMap(uid, companyId),
        )
      }.await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payroll_records",
        docId = record.id,
        created = false,
        beforeStatus = PaymentStatus.APPROVED.name,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  /**
   * Controlled correction of a PAID salary. The paid record and its statement stay unchanged;
   * the signed amount is carried into the employee's next unpaid payroll.
   */
  suspend fun createPayrollCorrection(
    companyId: String,
    record: PayrollRecord,
    amount: Double,
    reason: String,
  ): Result<String> = runCatching {
    val uid = requireUserId()
    val cleanAmount = roundMoney(amount)
    require(cleanAmount != 0.0 && kotlin.math.abs(cleanAmount) <= 10_000_000.0) { "Enter a non-zero correction amount." }
    require(reason.trim().length >= 3) { "A reason is required for a salary correction." }
    require(record.paymentStatus == PaymentStatus.PAID.name) { "Corrections apply only to paid salaries. Reopen an approved salary instead." }
    val ref = payrollAdjustmentsCol(uid, companyId).document()
    val batch = db.batch()
    batch.set(
      ref,
      PayrollAdjustment(
        staffUid = record.staffUid,
        employeeId = record.employeeId,
        employeeName = record.employeeName,
        sourceRecordId = record.id,
        sourcePeriodKey = record.periodKey,
        amount = cleanAmount,
        reason = reason,
        createdByEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId),
    )
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = "PAYROLL",
        entityId = record.id,
        action = "SALARY_CORRECTION",
        summary = "Correction ${if (cleanAmount > 0) "+" else ""}${formatInr(cleanAmount)} for ${record.employeeName} (${record.periodKey}), applied in next payroll: ${reason.trim()}",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId),
    )
    try {
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payroll_adjustments",
        docId = ref.id,
        created = true,
      )
      ref.id
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, ref.path)
      throw e
    }
  }

  suspend fun updateRazorpayEnvironment(
    company: Company,
    environment: RazorpayEnvironment,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(company.id.isNotBlank()) { "Choose a business first." }
    val docRef = companyDoc(uid, company.id)
    val batch = db.batch()
    batch.update(
      docRef,
      mapOf(
        "razorpayEnvironment" to environment.name,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      auditLogsCol(uid, company.id).document(),
      AuditLog(
        entityType = "RAZORPAY",
        entityId = company.id,
        action = "SWITCH_RAZORPAY_ENV",
        summary = "Switched Razorpay gateway mode for ${company.name} to ${environment.label} (${environment.name})",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, company.id)
    )
    try {
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      throw e
    }
  }

  suspend fun recordRazorpayPlanUpgradeSuccess(
    companyId: String,
    targetTier: PlanTier,
    amountInr: Double,
    environment: RazorpayEnvironment,
    paymentId: String,
    orderId: String?,
    signature: String?,
    verificationStatus: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val compRef = companyDoc(uid, companyId)
    val txRef = paymentTxCol(uid, companyId).document()
    val amountPaise = kotlin.math.round(amountInr * 100.0).toLong()
    val batch = db.batch()
    batch.update(
      compRef,
      mapOf(
        "planTier" to targetTier.name,
        "razorpayEnvironment" to environment.name,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    )
    batch.set(
      txRef,
      PaymentTransaction(
        purpose = "PLAN_UPGRADE",
        referenceId = targetTier.name,
        description = "SalarySaathi ${targetTier.label} Plan (${targetTier.priceText})",
        amountInr = amountInr,
        amountPaise = amountPaise,
        environment = environment.name,
        status = "SUCCESS",
        razorpayPaymentId = paymentId,
        razorpayOrderId = orderId,
        razorpaySignature = signature,
        verificationStatus = verificationStatus,
      ).toCreateMap(uid, companyId)
    )
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = "RAZORPAY",
        entityId = paymentId.ifBlank { txRef.id },
        action = "RAZORPAY_PLAN_UPGRADE",
        summary = "Upgraded plan to ${targetTier.label} (${formatInr(amountInr)}) via Razorpay ${environment.name} ($paymentId)",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payment_transactions",
        docId = txRef.id,
        created = true,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, compRef.path)
      throw e
    }
  }

  /** A captured payment that could not be verified, or not applied to its payroll record. Kept for manual reconciliation. */
  suspend fun recordUnmatchedSalaryPayment(
    companyId: String,
    recordId: String,
    description: String,
    amountInr: Double,
    environment: RazorpayEnvironment,
    paymentId: String,
    orderId: String?,
    purpose: String = "SALARY_PAYOUT",
    verificationStatus: String = "UNMATCHED",
    signature: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    // Fixed id per gateway payment: a repeated callback does not create a second entry.
    val txRef = paymentTxCol(uid, companyId).document("UNMATCHED_${paymentId.filter { it.isLetterOrDigit() || it == '_' }.take(100)}")
    val batch = db.batch()
    batch.set(
      txRef,
      PaymentTransaction(
        purpose = purpose,
        referenceId = recordId,
        description = description,
        amountInr = amountInr,
        amountPaise = kotlin.math.round(amountInr * 100.0).toLong(),
        environment = environment.name,
        status = "PENDING_VERIFICATION",
        razorpayPaymentId = paymentId,
        razorpayOrderId = orderId,
        razorpaySignature = signature,
        verificationStatus = verificationStatus,
      ).toCreateMap(uid, companyId),
    )
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = if (purpose == "SALARY_PAYOUT") "PAYROLL" else "RAZORPAY",
        entityId = recordId,
        action = if (purpose == "SALARY_PAYOUT") "SALARY_PAYMENT_UNMATCHED" else "RAZORPAY_PAYMENT_UNVERIFIED",
        summary = "Razorpay payment $paymentId (${formatInr(amountInr)}) received but not applied ($verificationStatus)",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId),
    )
    batch.commit().await()
    NotificationWebhookClient.notifyAsync(
      ownerUid = uid,
      companyId = companyId,
      kind = "payment_transactions",
      docId = txRef.id,
      created = true,
    )
  }

  suspend fun recordRazorpayFailure(
    companyId: String,
    purpose: String,
    referenceId: String,
    description: String,
    amountInr: Double,
    environment: RazorpayEnvironment,
    errorCode: Int,
    errorMessage: String,
    orderId: String?,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val txRef = paymentTxCol(uid, companyId).document()
    val amountPaise = kotlin.math.round(amountInr * 100.0).toLong()
    val batch = db.batch()
    batch.set(
      txRef,
      PaymentTransaction(
        purpose = purpose,
        referenceId = referenceId,
        description = description,
        amountInr = amountInr,
        amountPaise = amountPaise,
        environment = environment.name,
        status = "FAILED",
        razorpayOrderId = orderId,
        verificationStatus = "FAILED",
        failureCode = errorCode.toLong(),
        failureReason = errorMessage,
      ).toCreateMap(uid, companyId)
    )
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = "RAZORPAY",
        entityId = txRef.id,
        action = "RAZORPAY_PAYMENT_FAILED",
        summary = "Razorpay ${environment.name} payment failed for $description: $errorMessage",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payment_transactions",
        docId = txRef.id,
        created = true,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, txRef.path)
      throw e
    }
  }

  /**
   * APPROVED -> PAID for one employee, atomically. In the same transaction it records each advance
   * deduction (dated the payment day), lowers advance balances, settles the linked expenses and
   * corrections, and logs the payment. Transaction ids are fixed per record, so a retry or a second
   * tap can never deduct twice.
   */
  suspend fun markRecordPaid(
    companyId: String,
    record: PayrollRecord,
    paymentMethod: String,
    allPeriodRecords: List<PayrollRecord>,
    razorpayPaymentId: String? = null,
    razorpayOrderId: String? = null,
    razorpaySignature: String? = null,
    razorpayEnvironment: RazorpayEnvironment? = null,
    verificationStatus: String? = null,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    val recRef = payrollRecordsCol(uid, companyId).document(record.id)
    val empRef = employeesCol(uid, companyId).document(record.employeeId)
    val today = currentDateIso()
    val actor = currentActorEmail()
    // Client transactions cannot run queries, so find candidate advances first and re-read each one inside.
    val advanceRefs = advancesCol(uid, companyId)
      .whereEqualTo("employeeId", record.employeeId)
      .whereEqualTo("status", AdvanceStatus.ACTIVE.name)
      .get().await().documents.map { it.reference }
    val otherRecordRefs = allPeriodRecords.filter { it.id != record.id }.map { payrollRecordsCol(uid, companyId).document(it.id) }

    try {
      db.runTransaction { tx ->
        val recSnap = tx.get(recRef)
        val status = recSnap.getString("paymentStatus")
        if (status == PaymentStatus.PAID.name) {
          // Same gateway payment delivered twice: already recorded, nothing to do.
          require(!razorpayPaymentId.isNullOrBlank() && recSnap.getString("razorpayPaymentId") == razorpayPaymentId) {
            "This salary is already marked as paid."
          }
          return@runTransaction null
        }
        require(status == PaymentStatus.APPROVED.name) { "Approve this salary before recording payment." }
        val fresh = requireNotNull(recSnap.toObject(PayrollRecord::class.java)) { "Could not read this salary. Try again." }

        val empSnap = tx.get(empRef)
        val advances = advanceRefs.mapNotNull { tx.get(it).toObject(Advance::class.java) }
        val expenseSnaps = fresh.expenseIds.map { tx.get(expensesCol(uid, companyId).document(it)) }
        val correctionSnaps = fresh.adjustmentIds.map { tx.get(payrollAdjustmentsCol(uid, companyId).document(it)) }
        val allOthersPaid = otherRecordRefs.all { tx.get(it).getString("paymentStatus") == PaymentStatus.PAID.name }

        expenseSnaps.forEach {
          require(it.exists() && it.getString("status") == ExpenseStatus.APPROVED.name) {
            "An expense in this salary was changed or already settled. Reopen and recalculate this salary (for a custom slip, generate the slip again)."
          }
        }
        correctionSnaps.forEach {
          require(it.exists() && it.getString("status") == PayrollAdjustmentStatus.PENDING.name) {
            "A salary correction in this payroll was already applied. Reopen and recalculate this salary (for a custom slip, generate the slip again)."
          }
        }
        val allocation = PayrollEngine.allocateAdvanceRecovery(advances, fresh.advanceRecovery)

        // --- writes ---
        val recUpdates = mutableMapOf<String, Any>(
          "paymentStatus" to PaymentStatus.PAID.name,
          "paymentMethod" to paymentMethod,
          "paymentDate" to today,
          "advanceAllocations" to allocation,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!razorpayPaymentId.isNullOrBlank()) recUpdates["razorpayPaymentId"] = razorpayPaymentId
        if (razorpayEnvironment != null) recUpdates["razorpayEnvironment"] = razorpayEnvironment.name
        tx.update(recRef, recUpdates)

        allocation.forEach { (advId, amt) ->
          val adv = advances.first { it.id == advId }
          val newRemaining = roundMoney(adv.remainingBalance - amt)
          tx.update(
            advancesCol(uid, companyId).document(advId),
            mapOf(
              "recoveredAmount" to roundMoney(adv.recoveredAmount + amt),
              "remainingBalance" to newRemaining,
              "status" to if (newRemaining <= 0.0) AdvanceStatus.SETTLED.name else AdvanceStatus.ACTIVE.name,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.set(
            advanceTxCol(uid, companyId).document("PAYREC_${record.id}_$advId"),
            AdvanceTransaction(
              staffUid = adv.staffUid,
              advanceId = advId,
              employeeId = record.employeeId,
              employeeName = record.employeeName,
              type = AdvanceTxType.PAYROLL_RECOVERY.name,
              amount = amt,
              balanceAfter = newRemaining,
              date = today,
              payrollPeriodKey = record.periodKey,
              note = "Deducted from ${monthLabel(record.periodKey)} salary (paid $today)",
            ).toCreateMap(uid, companyId),
          )
        }
        if (allocation.isNotEmpty()) {
          val curOut = empSnap.getDouble("outstandingAdvance") ?: 0.0
          tx.update(
            empRef,
            mapOf(
              "outstandingAdvance" to roundMoney((curOut - allocation.values.sum()).coerceAtLeast(0.0)),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        expenseSnaps.forEach {
          tx.update(
            it.reference,
            mapOf(
              "status" to ExpenseStatus.REIMBURSED.name,
              "reimbursedPayrollId" to record.id,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        correctionSnaps.forEach {
          tx.update(
            it.reference,
            mapOf(
              "status" to PayrollAdjustmentStatus.APPLIED.name,
              "appliedPayrollId" to record.id,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        if (!razorpayPaymentId.isNullOrBlank() && razorpayEnvironment != null) {
          tx.set(
            paymentTxCol(uid, companyId).document("SALARY_${record.id}"),
            PaymentTransaction(
              purpose = "SALARY_PAYOUT",
              referenceId = record.id,
              description = "Salary ${monthLabel(record.periodKey)} • ${record.employeeName} (${record.employeeCode})",
              amountInr = fresh.netPayable,
              amountPaise = kotlin.math.round(fresh.netPayable * 100.0).toLong(),
              environment = razorpayEnvironment.name,
              status = "SUCCESS",
              razorpayPaymentId = razorpayPaymentId,
              razorpayOrderId = razorpayOrderId,
              razorpaySignature = razorpaySignature,
              verificationStatus = verificationStatus ?: "TEST_SANDBOX",
            ).toCreateMap(uid, companyId),
          )
        }
        if (fresh.carryForwardBalance > 0.0) {
          // Deductions larger than the pay are not lost: the unpaid part is due in the next payroll.
          tx.set(
            payrollAdjustmentsCol(uid, companyId).document("CARRY_${record.id}"),
            PayrollAdjustment(
              staffUid = record.staffUid,
              employeeId = record.employeeId,
              employeeName = record.employeeName,
              sourceRecordId = record.id,
              sourcePeriodKey = record.periodKey,
              amount = -fresh.carryForwardBalance,
              reason = "Unrecovered deductions from ${monthLabel(record.periodKey)} salary",
              createdByEmail = actor,
            ).toCreateMap(uid, companyId),
          )
        }
        if (allOthersPaid) {
          tx.update(
            payrollPeriodsCol(uid, companyId).document(record.periodKey),
            mapOf("status" to PayrollPeriodStatus.PAID.name, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        val rzpSuffix = if (!razorpayPaymentId.isNullOrBlank()) " (${razorpayEnvironment?.name ?: "TEST"} • $razorpayPaymentId)" else ""
        tx.set(
          auditLogsCol(uid, companyId).document(),
          AuditLog(
            entityType = "PAYROLL",
            entityId = record.id,
            action = "RECORD_PAYMENT",
            summary = "Paid ${formatInr(fresh.netPayable)} to ${record.employeeName} via $paymentMethod$rzpSuffix" +
              (if (allocation.isNotEmpty()) "; advance deducted ${formatInr(allocation.values.sum())}" else "") +
              (if (expenseSnaps.isNotEmpty()) "; ${expenseSnaps.size} expense(s) settled" else ""),
            actorEmail = actor,
          ).toCreateMap(uid, companyId),
        )
        null
      }.await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payroll_records",
        docId = record.id,
        created = false,
        beforeStatus = PaymentStatus.APPROVED.name,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, recRef.path)
      throw e
    }
  }

  /** Cancels an APPROVED (unpaid) salary. Paid salaries are immutable: use createPayrollCorrection. */
  suspend fun reversePayrollRecord(
    companyId: String,
    record: PayrollRecord,
    reason: String,
  ): Result<Unit> = runCatching {
    val uid = requireUserId()
    require(reason.isNotBlank()) { "Enter a reason to reverse an approved salary." }
    require(record.paymentStatus == PaymentStatus.APPROVED.name) {
      "Only approved, unpaid salaries can be reversed. Use a salary correction for paid salaries."
    }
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
      ).toCreateMap(uid, companyId),
    )
    try {
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "payroll_records",
        docId = record.id,
        created = false,
        beforeStatus = PaymentStatus.APPROVED.name,
        beforeNetPayable = record.netPayable,
      )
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
    val isResend = record.payslipGenerated ||
      record.whatsappStatus == WhatsAppStatus.SENT.name ||
      record.whatsappStatus == WhatsAppStatus.DELIVERED.name
    batch.set(
      auditLogsCol(uid, companyId).document(),
      AuditLog(
        entityType = "WHATSAPP",
        entityId = logRef.id,
        action = if (isResend) "RESEND_PAYSLIP" else "DISPATCH_PAYSLIP",
        summary = "${if (isResend) "Resent payslip" else "Payslip"} $pdfFileName for ${record.employeeName} -> $whatsappStatus",
        actorEmail = currentActorEmail(),
      ).toCreateMap(uid, companyId)
    )
    try {
      batch.commit().await()
      NotificationWebhookClient.notifyAsync(
        ownerUid = uid,
        companyId = companyId,
        kind = "whatsapp_logs",
        docId = logRef.id,
        created = true,
      )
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
          "whatsappNumber" to log.whatsappNumber,
          "attemptCount" to (log.attemptCount + 1L),
          "errorMessage" to if (newStatus == WhatsAppStatus.FAILED.name) "Delivery retry failed" else "",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.update(
        recRef,
        mapOf(
          "payslipGenerated" to true,
          "whatsappStatus" to newStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      batch.set(
        auditLogsCol(uid, companyId).document(),
        AuditLog(
          entityType = "WHATSAPP",
          entityId = log.id,
          action = "RESEND_PAYSLIP",
          summary = "Resent payslip for ${log.employeeName} (${log.periodKey}) -> $newStatus (Attempt ${log.attemptCount + 1})",
          actorEmail = currentActorEmail(),
        ).toCreateMap(uid, companyId)
      )
      try {
        batch.commit().await()
        NotificationWebhookClient.notifyAsync(
          ownerUid = uid,
          companyId = companyId,
          kind = "whatsapp_logs",
          docId = log.id,
          created = false,
        )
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

/** Takes the place of an account on records; the rules do not let staffUid be removed from them. */
private const val UNLINKED_UID = "unlinked"

/** How long a pre-write read waits for the server before it uses the phone cache. */
private const val SERVER_READ_TIMEOUT_MS = 5_000L
