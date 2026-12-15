const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

// The test SDK is the compat API, so field deletes use the compat FieldValue.
const compat = require("firebase/compat/app");
require("firebase/compat/firestore");
const deleteField = () => (compat.default || compat).firestore.FieldValue.delete();

function serverTimestamp() {
  return new Date(Date.now() - 1000);
}

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_stranger_456";
const MGR_UID = "mgr_vikram_789";
const MGR2_UID = "mgr_neha_790";
const STAFF_UID = "staff_ramesh_321";
const COMPANY_ID = "comp_sharma_01";
const JOIN_CODE = "SS48291";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCompanyPayload(uid = ALICE_UID, managerUids = [], memberUids = []) {
  return {
    userId: uid,
    name: "Sharma Constructions Pvt Ltd",
    businessType: "Construction",
    address: "Sector 18, Gurugram",
    phone: "+919876543210",
    whatsappBusinessNumber: "+919876543210",
    defaultWorkingDaysPerMonth: 26,
    overtimeHourlyMultiplier: 1.5,
    epfEnabled: true,
    epfEmployeeRate: 12.0,
    planTier: "FREE",
    joinCode: JOIN_CODE,
    managerUids,
    memberUids,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

function validEmployeePayload(
  uid = ALICE_UID,
  companyId = COMPANY_ID,
  staffUid = STAFF_UID,
  managerUids = []
) {
  const payload = {
    userId: uid,
    companyId,
    managerUids,
    employeeCode: "EMP-001",
    name: "Ramesh Kumar",
    mobile: "+919811112222",
    whatsappNumber: "+919811112222",
    role: "STAFF",
    employmentType: "DAILY",
    status: "ACTIVE",
    joiningDate: "2026-01-10",
    dailyWage: 750.0,
    monthlySalary: 0.0,
    overtimeHourlyRate: 120.0,
    epfApplicable: false,
    outstandingAdvance: 0.0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  if (staffUid) payload.staffUid = staffUid;
  return payload;
}

function validPayrollRecordPayload(uid = ALICE_UID, companyId = COMPANY_ID, status = "PENDING") {
  return {
    userId: uid,
    companyId,
    staffUid: STAFF_UID,
    periodKey: "2026-11",
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    employeeCode: "EMP-001",
    employmentType: "DAILY",
    payableDays: 24.5,
    presentDays: 24.0,
    halfDays: 1,
    absentDays: 2,
    paidLeaveDays: 0,
    unpaidLeaveDays: 0,
    weeklyOffAndHolidayDays: 3,
    overtimeHours: 4.0,
    baseEarnings: 18375.0,
    overtimeEarnings: 480.0,
    bonusAmount: 500.0,
    incentiveAmount: 0.0,
    otherAdditions: 0.0,
    grossEarnings: 19355.0,
    reimbursements: 400.0,
    advanceRecovery: 1000.0,
    loanRecovery: 0.0,
    epfDeduction: 0.0,
    otherDeductions: 0.0,
    previousPeriodAdjustment: 0.0,
    netPayable: 18755.0,
    carryForwardBalance: 0.0,
    paymentStatus: status,
    payslipGenerated: false,
    whatsappStatus: "NOT_SENT",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

async function seedCompanyAndMembers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(
      validCompanyPayload(ALICE_UID, [MGR_UID, MGR2_UID], [MGR_UID, MGR2_UID, STAFF_UID])
    );
    await db.doc(`company_directory/${JOIN_CODE}`).set({
      joinCode: JOIN_CODE,
      ownerUid: ALICE_UID,
      companyId: COMPANY_ID,
      companyName: "Sharma Constructions Pvt Ltd",
      businessType: "Construction",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/members/${MGR_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      memberUid: MGR_UID,
      role: "MANAGER",
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    });
    await db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/members/${MGR2_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      memberUid: MGR2_UID,
      role: "MANAGER",
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    });
    await db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/members/${STAFF_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      memberUid: STAFF_UID,
      role: "STAFF",
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    });
    await db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_ramesh`).set(
      validEmployeePayload(ALICE_UID, COMPANY_ID, STAFF_UID, [MGR_UID, MGR2_UID])
    );
  });
}

before(async () => {
  const rules = fs.readFileSync(require("node:path").join(__dirname, "..", "firestore.rules"), "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user: cannot read or write companies or employees", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/companies`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );
  await assertFails(unauthDb.doc(`company_directory/${JOIN_CODE}`).get());
});

test("Cross-user isolation: stranger Bob cannot read or write Alice's company or employees", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_1`).set(validEmployeePayload())
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/companies`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_2`).set(validEmployeePayload(BOB_UID))
  );
});

test("Company directory lookup allows single-doc get by joinCode and blocks full collection list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );
  await assertSucceeds(
    aliceDb.doc(`company_directory/${JOIN_CODE}`).set({
      joinCode: JOIN_CODE,
      ownerUid: ALICE_UID,
      companyId: COMPANY_ID,
      companyName: "Sharma Constructions Pvt Ltd",
      businessType: "Construction",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  await assertSucceeds(staffDb.doc(`company_directory/${JOIN_CODE}`).get());
  await assertFails(staffDb.collection("company_directory").get());
});

test("Join request & membership flow: requester can only create PENDING/STAFF; only Owner can approve & assign MANAGER/STAFF", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );

  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  // Staff cannot self-escalate on join request creation
  await assertFails(
    staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/join_requests/${STAFF_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      requesterUid: STAFF_UID,
      requesterName: "Ramesh Kumar",
      requesterEmail: "ramesh@test.com",
      requesterPhone: "+919811112222",
      assignedRole: "MANAGER",
      status: "APPROVED",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Valid join request + membership creation succeeds
  await assertSucceeds(
    staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/join_requests/${STAFF_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      requesterUid: STAFF_UID,
      requesterName: "Ramesh Kumar",
      requesterEmail: "ramesh@test.com",
      requesterPhone: "+919811112222",
      assignedRole: "STAFF",
      status: "PENDING",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    staffDb.doc(`users/${STAFF_UID}/memberships/${COMPANY_ID}`).set({
      userId: STAFF_UID,
      ownerUid: ALICE_UID,
      companyId: COMPANY_ID,
      companyName: "Sharma Constructions Pvt Ltd",
      joinCode: JOIN_CODE,
      role: "STAFF",
      status: "PENDING",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Staff cannot approve their own membership or write members doc
  await assertFails(
    staffDb.doc(`users/${STAFF_UID}/memberships/${COMPANY_ID}`).update({
      status: "APPROVED",
      role: "MANAGER",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/members/${STAFF_UID}`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      memberUid: STAFF_UID,
      role: "MANAGER",
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    })
  );

  // Owner approves join request and sets role to MANAGER
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/join_requests/${STAFF_UID}`).update({
      assignedRole: "MANAGER",
      status: "APPROVED",
      employeeId: "emp_ramesh",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${STAFF_UID}/memberships/${COMPANY_ID}`).update({
      role: "MANAGER",
      status: "APPROVED",
      employeeId: "emp_ramesh",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Attendance: Staff submits selfie+GPS+time PENDING_APPROVAL; Manager approves other Staff/Manager same-day; Manager CANNOT self-approve", async () => {
  await seedCompanyAndMembers();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mgr1Db = testEnv.authenticatedContext(MGR_UID).firestore();
  const mgr2Db = testEnv.authenticatedContext(MGR2_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Staff cannot submit pre-approved attendance
  await assertFails(
    staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/att_bad`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      staffUid: STAFF_UID,
      submittedByUid: STAFF_UID,
      submittedByRole: "STAFF",
      date: "2026-11-15",
      monthKey: "2026-11",
      status: "PRESENT",
      approvalStatus: "APPROVED",
      overtimeHours: 0.0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Staff submits valid PENDING_APPROVAL with selfie, GPS, time
  const staffAttRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-15`);
  await assertSucceeds(
    staffAttRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      staffUid: STAFF_UID,
      submittedByUid: STAFF_UID,
      submittedByRole: "STAFF",
      date: "2026-11-15",
      monthKey: "2026-11",
      status: "PRESENT",
      approvalStatus: "PENDING_APPROVAL",
      overtimeHours: 0.0,
      checkInTime: "09:15 AM",
      latitude: 28.4595,
      longitude: 77.0266,
      locationAddress: "Sector 18, Gurugram",
      selfieBase64: "ZmFrZV9zZWxmaWVfanBlZ19iYXNlNjQ=",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Client list queries aligned for Staff and Manager succeed
  await assertSucceeds(
    staffDb.collection(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance`)
      .where("staffUid", "==", STAFF_UID)
      .get()
  );
  await assertSucceeds(
    mgr1Db.collection(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance`)
      .where("managerUids", "array-contains", MGR_UID)
      .get()
  );

  // Staff cannot approve their own attendance
  await assertFails(
    staffAttRef.update({
      approvalStatus: "APPROVED",
      approvedByUid: STAFF_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Manager 1 approves Staff attendance (same day)
  await assertSucceeds(
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-15`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR_UID,
      approvedByName: "Vikram Manager",
      editedBy: "Vikram Manager",
      updatedAt: serverTimestamp(),
    })
  );

  // Manager 1 submits their own attendance -> Manager 1 CANNOT self-approve -> Manager 2 CAN approve
  const mgr1AttRef = mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_mgr1_2026-11-15`);
  await assertSucceeds(
    mgr1AttRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_mgr1",
      employeeName: "Vikram Manager",
      staffUid: MGR_UID,
      submittedByUid: MGR_UID,
      submittedByRole: "MANAGER",
      date: "2026-11-15",
      monthKey: "2026-11",
      status: "PRESENT",
      approvalStatus: "PENDING_APPROVAL",
      overtimeHours: 0.0,
      checkInTime: "09:05 AM",
      latitude: 28.4595,
      longitude: 77.0266,
      locationAddress: "Site A",
      selfieBase64: "ZmFrZV9tZ3Jfc2VsZmll",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Self-approval blocked!
  await assertFails(
    mgr1AttRef.update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Manager 2 approves Manager 1's attendance!
  await assertSucceeds(
    mgr2Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_mgr1_2026-11-15`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR2_UID,
      approvedByName: "Neha Manager",
      updatedAt: serverTimestamp(),
    })
  );

  // Manager CANNOT approve stale attendance (>24h old), only Owner can
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const oldTs = new Date(Date.now() - 48 * 3600 * 1000);
    await ctx.firestore().doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-10`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      staffUid: STAFF_UID,
      submittedByUid: STAFF_UID,
      submittedByRole: "STAFF",
      date: "2026-11-10",
      monthKey: "2026-11",
      status: "PRESENT",
      approvalStatus: "PENDING_APPROVAL",
      overtimeHours: 0.0,
      createdAt: oldTs,
      updatedAt: oldTs,
    });
  });
  await assertFails(
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-10`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR_UID,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-10`).update({
      approvalStatus: "APPROVED",
      approvedByUid: ALICE_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Staff re-submits REJECTED attendance back to PENDING_APPROVAL
  const rejectedRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-16`);
  await assertSucceeds(
    rejectedRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      staffUid: STAFF_UID,
      submittedByUid: STAFF_UID,
      submittedByRole: "STAFF",
      date: "2026-11-16",
      monthKey: "2026-11",
      status: "PRESENT",
      approvalStatus: "PENDING_APPROVAL",
      overtimeHours: 0.0,
      checkInTime: "09:10 AM",
      latitude: 28.4595,
      longitude: 77.0266,
      locationAddress: "Blurry Location",
      selfieBase64: "ZmFrZV9zZWxmaWVfanBlZ19iYXNlNjQ=",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/emp_ramesh_2026-11-16`).update({
      approvalStatus: "REJECTED",
      approvedByUid: MGR_UID,
      approvedByName: "Vikram Manager",
      rejectionReason: "Blurry selfie",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    rejectedRef.update({
      status: "PRESENT",
      approvalStatus: "PENDING_APPROVAL",
      checkInTime: "09:25 AM",
      locationAddress: "Clear Site Gate",
      selfieBase64: "ZmFrZV9jbGVhcl9zZWxmaWU=",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Miscellaneous Expenses: 2-step approval Staff -> Manager (PENDING_OWNER) -> Owner (APPROVED)", async () => {
  await seedCompanyAndMembers();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MGR_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const expRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_misc_1`);
  await assertSucceeds(
    expRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      staffUid: STAFF_UID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      category: "MISCELLANEOUS",
      description: "Site fasteners & cement bags",
      amount: 450.0,
      transactionDate: "2026-11-15",
      status: "PENDING_MANAGER",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Manager CANNOT skip straight to APPROVED
  await assertFails(
    mgrDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_misc_1`).update({
      status: "APPROVED",
      managerApprovedBy: MGR_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Manager approves Step 1 -> PENDING_OWNER
  await assertSucceeds(
    mgrDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_misc_1`).update({
      status: "PENDING_OWNER",
      managerApprovedBy: "Vikram Manager",
      updatedAt: serverTimestamp(),
    })
  );

  // Owner approves Step 2 -> APPROVED
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_misc_1`).update({
      status: "APPROVED",
      ownerApprovedBy: "Alice Owner",
      updatedAt: serverTimestamp(),
    })
  );

  // Owner can sync managerUids on existing expenses when promoting a new Manager
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_misc_1`).update({
      managerUids: [MGR_UID, MGR2_UID, "mgr_new_999"],
      updatedAt: serverTimestamp(),
    })
  );
});

test("Advance Requests: Staff creates PENDING_OWNER; Manager cannot read/approve; only Owner approves for next-month processing", async () => {
  await seedCompanyAndMembers();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MGR_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Staff cannot create pre-approved ACTIVE advance
  await assertFails(
    staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_bad`).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      staffUid: STAFF_UID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      amount: 2000.0,
      recoveredAmount: 0.0,
      remainingBalance: 2000.0,
      disbursementDate: "2026-11-15",
      recoveryMode: "FULL_NEXT_PAYROLL",
      installmentAmount: 2000.0,
      status: "ACTIVE",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Staff submits PENDING_OWNER request
  const advRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_req_1`);
  await assertSucceeds(
    advRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      staffUid: STAFF_UID,
      managerUids: [MGR_UID, MGR2_UID],
      employeeId: "emp_ramesh",
      employeeName: "Ramesh Kumar",
      amount: 2000.0,
      recoveredAmount: 0.0,
      remainingBalance: 2000.0,
      disbursementDate: "2026-11-15",
      recoveryMode: "FULL_NEXT_PAYROLL",
      installmentAmount: 2000.0,
      status: "PENDING_OWNER",
      reason: "Medical emergency",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Manager cannot approve or read Staff's advance request
  await assertFails(
    mgrDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_req_1`).get()
  );
  await assertFails(
    mgrDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_req_1`).update({
      status: "ACTIVE",
      updatedAt: serverTimestamp(),
    })
  );

  // Owner approves with recoveryStartMonth set to next month ("2026-12")
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_req_1`).update({
      status: "ACTIVE",
      recoveryStartMonth: "2026-12",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Audit logs are strictly append-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const auditRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/audit_logs/log_1`);
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      entityType: "COMPANY",
      entityId: COMPANY_ID,
      action: "CREATE",
      summary: "Created Sharma Constructions",
      actorEmail: "alice@example.com",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(auditRef.update({ summary: "Tampered" }));
  await assertFails(auditRef.delete());
});

test("Approved/Paid payroll records block silent monetary edits, allow payment/WhatsApp updates, and lock after payment", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const recRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records/2026-11_emp_ramesh`);
  await assertSucceeds(recRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PENDING")));

  // Owner can update payslipGenerated and whatsappStatus on PENDING draft record
  await assertSucceeds(
    recRef.update({
      payslipGenerated: true,
      whatsappStatus: "SENT",
      updatedAt: serverTimestamp(),
    })
  );

  // Staff can query their own payroll records via staffUid
  await assertSucceeds(
    staffDb.collection(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records`)
      .where("staffUid", "==", STAFF_UID)
      .get()
  );

  await assertSucceeds(
    recRef.update({
      paymentStatus: "APPROVED",
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    recRef.update({
      netPayable: 99999.0,
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    recRef.update({
      paymentStatus: "PAID",
      paymentMethod: "UPI",
      paymentDate: "2026-11-30",
      payslipGenerated: true,
      whatsappStatus: "SENT",
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    recRef.update({
      bonusAmount: 5000.0,
      updatedAt: serverTimestamp(),
    })
  );

  // Paid salaries are locked: no reversal; corrections use payroll_adjustments.
  await assertFails(
    recRef.update({
      paymentStatus: "REVERSED",
      adjustmentReason: "Re-open for overtime correction",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    recRef.update({
      paymentStatus: "PENDING",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Full staff delete: only Owner can delete financial records, advances, expenses, payroll, and WhatsApp logs", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();

  const advRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advances/adv_del_1`);
  const txRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/advance_transactions/tx_del_1`);
  const expRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/expenses/exp_del_1`);
  const payRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records/2026-11_emp_ramesh`);
  const waRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/whatsapp_logs/wa_del_1`);

  await assertSucceeds(advRef.set({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    managerUids: [MGR_UID, MGR2_UID],
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    staffUid: STAFF_UID,
    amount: 1000.0,
    recoveredAmount: 0.0,
    remainingBalance: 1000.0,
    disbursementDate: "2026-11-10",
    recoveryMode: "FULL_NEXT_PAYROLL",
    installmentAmount: 1000.0,
    status: "ACTIVE",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(txRef.set({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    advanceId: "adv_del_1",
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    staffUid: STAFF_UID,
    type: "DISBURSEMENT",
    amount: 1000.0,
    balanceAfter: 1000.0,
    date: "2026-11-10",
    createdAt: serverTimestamp(),
  }));
  await assertSucceeds(expRef.set({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    staffUid: STAFF_UID,
    managerUids: [MGR_UID, MGR2_UID],
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    category: "TRAVEL",
    description: "Paid ticket",
    amount: 300.0,
    transactionDate: "2026-11-10",
    status: "REIMBURSED",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(payRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PENDING")));
  await assertSucceeds(waRef.set({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    employeeId: "emp_ramesh",
    periodKey: "2026-11",
    status: "SENT",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  }));

  // Non-owners cannot delete any of them
  await assertFails(bobDb.doc(advRef.path).delete());
  await assertFails(staffDb.doc(advRef.path).delete());
  await assertFails(staffDb.doc(expRef.path).delete());
  await assertFails(staffDb.doc(payRef.path).delete());
  await assertFails(bobDb.doc(waRef.path).delete());

  // Owner can delete all for full staff purge
  await assertSucceeds(advRef.delete());
  await assertSucceeds(txRef.delete());
  await assertSucceeds(expRef.delete());
  await assertSucceeds(payRef.delete());
  await assertSucceeds(waRef.delete());
});

test("Razorpay gateway: Owner can switch TEST/LIVE mode, log immutable payment_transactions, and mark payroll PAID with Razorpay metadata", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const compRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`);
  await assertSucceeds(
    compRef.update({
      razorpayEnvironment: "LIVE",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    compRef.update({
      razorpayEnvironment: "SANDBOX_INVALID",
      updatedAt: serverTimestamp(),
    })
  );

  // Payment transaction creation allowed only for Owner, and immutable afterwards
  const txRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payment_transactions/tx_plan_01`);
  const planTx = {
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    purpose: "PLAN_UPGRADE",
    referenceId: "STARTER",
    description: "SalarySaathi Starter Plan",
    amountInr: 199.0,
    amountPaise: 19900,
    environment: "TEST",
    status: "PENDING_VERIFICATION",
    razorpayPaymentId: "pay_Test12345678",
    verificationStatus: "UNVERIFIED",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  // Only the payment server writes a successful plan payment.
  await assertFails(txRef.set({ ...planTx, status: "SUCCESS" }));
  await assertSucceeds(txRef.set(planTx));
  await assertSucceeds(txRef.parent.doc("tx_plan_02").set({ ...planTx, status: "FAILED" }));
  await assertSucceeds(txRef.parent.doc("tx_salary_01").set({ ...planTx, purpose: "SALARY_PAYOUT", status: "SUCCESS" }));
  await assertFails(txRef.update({ status: "SUCCESS", updatedAt: serverTimestamp() }));
  await assertFails(txRef.set({ ...planTx, status: "SUCCESS" }));
  await assertFails(txRef.parent.doc("tx_salary_01").update({ purpose: "PLAN_UPGRADE" }));
  await assertFails(txRef.delete());
  await assertFails(staffDb.doc(txRef.path).get());
  await assertFails(bobDb.doc(txRef.path).get());

  // Payroll APPROVED -> PAID with Razorpay payment ID & environment
  const payRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records/2026-11_emp_ramesh`);
  // Records are created only as drafts; PAID is reached through approval.
  await assertFails(payRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PAID")));
  await assertSucceeds(payRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PENDING")));
  await assertSucceeds(payRef.update({ paymentStatus: "APPROVED", updatedAt: serverTimestamp() }));
  await assertSucceeds(
    payRef.update({
      paymentStatus: "PAID",
      paymentMethod: "RAZORPAY",
      paymentDate: "2026-11-30",
      razorpayPaymentId: "pay_TestSalary999",
      razorpayEnvironment: "TEST",
      updatedAt: serverTimestamp(),
    })
  );
});




// ---------------------------------------------------------------------------
// Payroll approval, payment lock, corrections, expenses, advances, branding,
// notifications and devices.
// ---------------------------------------------------------------------------

const BASE = `users/${ALICE_UID}/companies/${COMPANY_ID}`;

test("Payroll record: draft cannot jump to PAID; approved can be reopened; payment stores advance allocations", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const recRef = aliceDb.doc(`${BASE}/payroll_records/2026-11_emp_ramesh`);
  await assertSucceeds(recRef.set({ ...validPayrollRecordPayload(), expenseDeductions: 0, expenseIds: ["exp_1"], adjustmentIds: [] }));

  // Draft -> PAID directly would skip approval and settlement.
  await assertFails(recRef.update({ paymentStatus: "PAID", paymentMethod: "UPI", updatedAt: serverTimestamp() }));

  // Draft recalculation may change the new expense fields.
  await assertSucceeds(recRef.update({ expenseDeductions: 300, expenseIds: ["exp_1", "exp_2"], netPayable: 18455, updatedAt: serverTimestamp() }));

  await assertSucceeds(recRef.update({ paymentStatus: "APPROVED", updatedAt: serverTimestamp() }));
  // Reopen: only the status may change.
  await assertFails(recRef.update({ paymentStatus: "PENDING", netPayable: 1, updatedAt: serverTimestamp() }));
  await assertSucceeds(recRef.update({ paymentStatus: "PENDING", updatedAt: serverTimestamp() }));
  await assertSucceeds(recRef.update({ paymentStatus: "APPROVED", updatedAt: serverTimestamp() }));

  await assertSucceeds(recRef.update({
    paymentStatus: "PAID",
    paymentMethod: "UPI",
    paymentDate: "2026-11-30",
    advanceAllocations: { adv_1: 1000 },
    updatedAt: serverTimestamp(),
  }));
  await assertFails(recRef.update({ advanceAllocations: { adv_1: 0 }, updatedAt: serverTimestamp() }));
});

test("Payroll approval: only an assigned manager approves, never their own salary, and cannot change amounts", async () => {
  await seedCompanyAndMembers();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    // Sita is assigned only to MGR2; the manager Vikram is also an employee.
    await db.doc(`${BASE}/employees/emp_sita`).set(validEmployeePayload(ALICE_UID, COMPANY_ID, "staff_sita", [MGR2_UID]));
    await db.doc(`${BASE}/employees/emp_vikram`).set(validEmployeePayload(ALICE_UID, COMPANY_ID, MGR_UID, [MGR_UID, MGR2_UID]));
    await db.doc(`${BASE}/payroll_records/rec_ramesh`).set({ ...validPayrollRecordPayload(), managerUids: [MGR_UID, MGR2_UID] });
    await db.doc(`${BASE}/payroll_records/rec_sita`).set({ ...validPayrollRecordPayload(), employeeId: "emp_sita", staffUid: "staff_sita", managerUids: [MGR2_UID] });
    await db.doc(`${BASE}/payroll_records/rec_vikram`).set({ ...validPayrollRecordPayload(), employeeId: "emp_vikram", staffUid: MGR_UID, managerUids: [MGR_UID, MGR2_UID] });
  });
  const mgrDb = testEnv.authenticatedContext(MGR_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const approve = (uid) => ({ paymentStatus: "APPROVED", approvedByUid: uid, updatedAt: serverTimestamp() });

  // A manager lists only the drafts assigned to them.
  await assertSucceeds(mgrDb.collection(`${BASE}/payroll_records`).where("managerUids", "array-contains", MGR_UID).get());
  await assertFails(mgrDb.collection(`${BASE}/payroll_records`).get());

  await assertFails(staffDb.doc(`${BASE}/payroll_records/rec_ramesh`).update(approve(STAFF_UID)));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_sita`).update(approve(MGR_UID)));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_vikram`).update(approve(MGR_UID)));
  // Own salary on a record created before the manager had an app account (no staffUid on the record).
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const { staffUid, ...noStaff } = { ...validPayrollRecordPayload(), employeeId: "emp_vikram", managerUids: [MGR_UID] };
    await ctx.firestore().doc(`${BASE}/payroll_records/rec_vikram_old`).set(noStaff);
  });
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_vikram_old`).update(approve(MGR_UID)));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update({ ...approve(MGR_UID), netPayable: 99999 }));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update(approve(MGR2_UID)));
  await assertSucceeds(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update(approve(MGR_UID)));
  // Reopen by the owner clears the approver.
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.doc(`${BASE}/payroll_records/rec_ramesh`).update({ paymentStatus: "PENDING", approvedByUid: deleteField(), updatedAt: serverTimestamp() }));
  await assertSucceeds(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update(approve(MGR_UID)));
  // Approval is one step: a manager cannot pay, reopen or reverse.
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update({ paymentStatus: "PENDING", updatedAt: serverTimestamp() }));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/rec_ramesh`).update({ paymentStatus: "PAID", updatedAt: serverTimestamp() }));
});

test("Custom salary slip fields: owner may store them on a draft; staff and managers may not write them", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MGR_UID).firestore();
  const recRef = aliceDb.doc(`${BASE}/payroll_records/2026-11_emp_ramesh`);
  const custom = {
    generationMode: "CUSTOM",
    customInputs: { PAYABLE_DAYS: 20 },
    systemValues: { PAYABLE_DAYS: 5 },
    managerUids: [MGR_UID],
  };
  await assertSucceeds(recRef.set({ ...validPayrollRecordPayload(), ...custom }));
  await assertSucceeds(recRef.update({ customInputs: { PAYABLE_DAYS: 18 }, payableDays: 18, updatedAt: serverTimestamp() }));
  await assertFails(recRef.update({ generationMode: "MAGIC", updatedAt: serverTimestamp() }));
  await assertFails(mgrDb.doc(recRef.path).update({ customInputs: { PAYABLE_DAYS: 31 }, updatedAt: serverTimestamp() }));
  await assertFails(mgrDb.doc(`${BASE}/payroll_records/2026-11_new`).set({ ...validPayrollRecordPayload(), ...custom }));
});

test("Payroll corrections: only for PAID records, owner-only, applied once, never deleted", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${BASE}/payroll_records/rec_paid`).set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PAID"));
    await ctx.firestore().doc(`${BASE}/payroll_records/rec_draft`).set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PENDING"));
  });
  const correction = (sourceRecordId) => ({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    staffUid: STAFF_UID,
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    sourceRecordId,
    sourcePeriodKey: "2026-11",
    amount: -250,
    reason: "Overtime counted twice",
    status: "PENDING",
    createdByEmail: "alice@example.com",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });

  await assertFails(aliceDb.doc(`${BASE}/payroll_adjustments/adj_bad`).set(correction("rec_draft")));
  await assertFails(staffDb.doc(`${BASE}/payroll_adjustments/adj_staff`).set(correction("rec_paid")));
  await assertFails(aliceDb.doc(`${BASE}/payroll_adjustments/adj_zero`).set({ ...correction("rec_paid"), amount: 0 }));
  await assertFails(aliceDb.doc(`${BASE}/payroll_adjustments/adj_applied`).set({ ...correction("rec_paid"), status: "APPLIED" }));

  const adjRef = aliceDb.doc(`${BASE}/payroll_adjustments/adj_1`);
  await assertSucceeds(adjRef.set(correction("rec_paid")));

  // Carry-forward correction created in the same batch that pays the record.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${BASE}/payroll_records/rec_appr`).set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "APPROVED"));
  });
  const batch = aliceDb.batch();
  batch.update(aliceDb.doc(`${BASE}/payroll_records/rec_appr`), { paymentStatus: "PAID", paymentMethod: "CASH", paymentDate: "2026-11-30", advanceAllocations: {}, updatedAt: serverTimestamp() });
  batch.set(aliceDb.doc(`${BASE}/payroll_adjustments/CARRY_rec_appr`), { ...correction("rec_appr"), amount: -1500 });
  await assertSucceeds(batch.commit());
  await assertSucceeds(staffDb.collection(`${BASE}/payroll_adjustments`).where("staffUid", "==", STAFF_UID).get());

  await assertFails(adjRef.update({ amount: -1, updatedAt: serverTimestamp() }));
  await assertSucceeds(adjRef.update({ status: "APPLIED", appliedPayrollId: "rec_next", updatedAt: serverTimestamp() }));
  // Applied once: cannot be re-applied or reverted.
  await assertFails(adjRef.update({ status: "PENDING", updatedAt: serverTimestamp() }));
  await assertFails(adjRef.delete());
});

test("Expenses: settlement choice is validated; a settled expense cannot be reopened", async () => {
  await seedCompanyAndMembers();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expense = (extra) => ({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    staffUid: STAFF_UID,
    managerUids: [MGR_UID, MGR2_UID],
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    category: "FUEL",
    description: "Diesel for site generator",
    amount: 900,
    transactionDate: "2026-11-15",
    status: "PENDING_MANAGER",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  });
  await assertFails(staffDb.doc(`${BASE}/expenses/exp_badtype`).set(expense({ settlementType: "CASH" })));
  await assertFails(staffDb.doc(`${BASE}/expenses/exp_badmonth`).set(expense({ settlementMonth: "2026-1" })));
  await assertSucceeds(staffDb.doc(`${BASE}/expenses/exp_ded`).set(expense({ settlementType: "DEDUCT", settlementMonth: "2026-12" })));
  // New OTHER expenses are blocked at creation time, while pre-existing historical OTHER records remain readable and settleable.
  await assertFails(staffDb.doc(`${BASE}/expenses/exp_other_new`).set(expense({ category: "OTHER" })));
  await assertFails(aliceDb.doc(`${BASE}/expenses/exp_other_owner`).set(expense({ category: "OTHER", status: "APPROVED" })));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${BASE}/expenses/exp_other_legacy`).set(expense({ category: "OTHER", status: "PENDING_OWNER" }));
  });
  await assertSucceeds(aliceDb.doc(`${BASE}/expenses/exp_other_legacy`).get());
  await assertSucceeds(aliceDb.doc(`${BASE}/expenses/exp_other_legacy`).update({ status: "APPROVED", ownerApprovedBy: "Alice", updatedAt: serverTimestamp() }));
  await assertSucceeds(aliceDb.doc(`${BASE}/expenses/exp_other_legacy`).update({ status: "REIMBURSED", reimbursedPayrollId: "rec_legacy", updatedAt: serverTimestamp() }));

  const ref = aliceDb.doc(`${BASE}/expenses/exp_ded`);
  await assertSucceeds(ref.update({ status: "APPROVED", ownerApprovedBy: "Alice", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ status: "REIMBURSED", updatedAt: serverTimestamp() })); // needs payroll id
  await assertSucceeds(ref.update({ status: "REIMBURSED", reimbursedPayrollId: "rec_1", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ status: "APPROVED", updatedAt: serverTimestamp() }));

  // The owner can still approve a rejected claim. A manager and the claimant cannot.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${BASE}/expenses/exp_rej`).set(expense({ status: "REJECTED", rejectionReason: "No bill" }));
  });
  const approve = { status: "APPROVED", ownerApprovedBy: "Alice", rejectionReason: deleteField(), updatedAt: serverTimestamp() };
  for (const uid of [MGR_UID, STAFF_UID]) {
    await assertFails(testEnv.authenticatedContext(uid).firestore().doc(`${BASE}/expenses/exp_rej`).update(approve));
  }
  const rejected = aliceDb.doc(`${BASE}/expenses/exp_rej`);
  await assertFails(rejected.update({ ...approve, amount: 5000 }));
  await assertFails(rejected.update({ status: "REIMBURSED", reimbursedPayrollId: "rec_1", updatedAt: serverTimestamp() }));
  await assertSucceeds(rejected.update(approve));
});

test("Advances: owner may approve less than requested, never more; recovery cannot exceed the amount", async () => {
  await seedCompanyAndMembers();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const request = (extra) => ({
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    staffUid: STAFF_UID,
    managerUids: [MGR_UID, MGR2_UID],
    employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar",
    amount: 10000,
    requestedAmount: 10000,
    recoveredAmount: 0,
    remainingBalance: 10000,
    disbursementDate: "2026-11-15",
    recoveryMode: "FULL_NEXT_PAYROLL",
    installmentAmount: 10000,
    status: "PENDING_OWNER",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  });
  await assertFails(staffDb.doc(`${BASE}/advances/adv_mismatch`).set(request({ requestedAmount: 50000 })));
  await assertSucceeds(staffDb.doc(`${BASE}/advances/adv_1`).set(request({})));

  const ref = aliceDb.doc(`${BASE}/advances/adv_1`);
  await assertFails(ref.update({ status: "ACTIVE", amount: 12000, remainingBalance: 12000, updatedAt: serverTimestamp() }));
  await assertSucceeds(ref.update({ status: "ACTIVE", amount: 8000, requestedAmount: 10000, remainingBalance: 8000, installmentAmount: 8000, updatedAt: serverTimestamp() }));
  // Once active, the amount is fixed.
  await assertFails(ref.update({ amount: 9000, updatedAt: serverTimestamp() }));
  // Partial recovery: 4000 of 8000.
  await assertSucceeds(ref.update({ recoveredAmount: 4000, remainingBalance: 4000, updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ recoveredAmount: 9000, remainingBalance: 0, updatedAt: serverTimestamp() }));

  const txRef = aliceDb.doc(`${BASE}/advance_transactions/PAYREC_rec_1_adv_1`);
  const tx = {
    userId: ALICE_UID, companyId: COMPANY_ID, staffUid: STAFF_UID, advanceId: "adv_1", employeeId: "emp_ramesh",
    employeeName: "Ramesh Kumar", type: "PAYROLL_RECOVERY", amount: 4000, balanceAfter: 4000, date: "2026-11-30",
    payrollPeriodKey: "2026-11", createdAt: serverTimestamp(),
  };
  await assertFails(aliceDb.doc(`${BASE}/advance_transactions/tx_neg`).set({ ...tx, amount: -5 }));
  await assertFails(aliceDb.doc(`${BASE}/advance_transactions/tx_type`).set({ ...tx, type: "GIFT" }));
  await assertSucceeds(txRef.set(tx));
  // Retry with the same id is an update, which is denied: no duplicate recovery.
  await assertFails(txRef.set(tx));
});

test("Attendance: selfie timestamps are validated", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const rec = {
    userId: ALICE_UID, companyId: COMPANY_ID, staffUid: STAFF_UID, managerUids: [MGR_UID],
    employeeId: "emp_ramesh", employeeName: "Ramesh Kumar", date: "2026-11-20", monthKey: "2026-11",
    status: "PRESENT", approvalStatus: "APPROVED", submittedByRole: "OWNER", overtimeHours: 0,
    selfieBase64: "abc", createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
  };
  await assertFails(aliceDb.doc(`${BASE}/attendance/emp_ramesh_2026-11-20`).set({ ...rec, selfieCapturedAt: "yesterday" }));
  await assertSucceeds(aliceDb.doc(`${BASE}/attendance/emp_ramesh_2026-11-20`).set({ ...rec, selfieCapturedAt: serverTimestamp() }));
});

test("Branding: owner-only, validated logo type and size, isolated per business", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = aliceDb.doc(BASE);
  await assertSucceeds(ref.update({ brandHeader: "Sharma Constructions", brandFooter: "Thank you", brandLogoBase64: "iVBORw0KGgo=", brandLogoMimeType: "image/png", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ brandLogoMimeType: "image/svg+xml", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ brandLogoBase64: "A".repeat(210001), updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ brandHeader: "H".repeat(121), updatedAt: serverTimestamp() }));
  await assertFails(bobDb.doc(BASE).update({ brandHeader: "Hijacked", updatedAt: serverTimestamp() }));
});

test("Plan: the owner cannot create or change a paid plan; other company edits still work", async () => {
  const ref = testEnv.authenticatedContext(ALICE_UID).firestore().doc(BASE);
  const until = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  await assertFails(ref.set({ ...validCompanyPayload(), planTier: "STARTER" }));
  await assertFails(ref.set({ ...validCompanyPayload(), planValidUntil: until }));
  await assertSucceeds(ref.set(validCompanyPayload()));

  await assertFails(ref.update({ planTier: "BUSINESS", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ planValidUntil: until, updatedAt: serverTimestamp() }));

  await testEnv.withSecurityRulesDisabled((ctx) => ctx.firestore().doc(BASE).update({ planTier: "STARTER", planValidUntil: until }));
  await assertSucceeds(ref.update({ name: "New Name", planTier: "STARTER", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ planTier: "FREE", updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ planValidUntil: new Date(until.getTime() + 1000), updatedAt: serverTimestamp() }));
  await assertFails(ref.update({ planValidUntil: deleteField(), updatedAt: serverTimestamp() }));
});

test("Notifications: recipient reads and marks read only; nobody else; clients cannot create", async () => {
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${STAFF_UID}/notifications/n1`).set({
      recipientUid: STAFF_UID, ownerUid: ALICE_UID, companyId: COMPANY_ID, type: "SALARY_PAID",
      title: "Salary paid", body: "Paid", route: "payroll", read: false, createdAt: serverTimestamp(),
    });
  });
  const ref = staffDb.doc(`users/${STAFF_UID}/notifications/n1`);
  await assertSucceeds(staffDb.collection(`users/${STAFF_UID}/notifications`).get());
  await assertFails(bobDb.collection(`users/${STAFF_UID}/notifications`).get());
  await assertFails(ref.update({ title: "Changed", read: true, readAt: serverTimestamp() }));
  await assertSucceeds(ref.update({ read: true, readAt: serverTimestamp() }));
  await assertFails(staffDb.doc(`users/${STAFF_UID}/notifications/fake`).set({ title: "x", read: false }));
  await assertFails(bobDb.doc(`users/${STAFF_UID}/notifications/n1`).update({ read: true, readAt: serverTimestamp() }));
  await assertFails(ref.delete());
});

test("Devices: a user registers only their own push tokens", async () => {
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dev = { token: "fcm-token-1", platform: "android", appVersion: "1.0", updatedAt: serverTimestamp() };
  await assertSucceeds(staffDb.doc(`users/${STAFF_UID}/devices/dev1`).set(dev));
  await assertSucceeds(staffDb.doc(`users/${STAFF_UID}/devices/dev2`).set({ ...dev, token: "fcm-token-2" }));
  await assertFails(bobDb.doc(`users/${STAFF_UID}/devices/dev3`).set(dev));
  await assertFails(bobDb.doc(`users/${STAFF_UID}/devices/dev1`).get());
  await assertFails(staffDb.doc(`users/${STAFF_UID}/devices/dev4`).set({ ...dev, extra: "x" }));
  await assertFails(staffDb.doc(`users/${STAFF_UID}/devices/dev5`).set({ ...dev, token: "" }));
});

test("Audit logs: only owner can create BULK_ATTENDANCE_RANGE logs (prevents spoofed bulk notifications)", async () => {
  await seedCompanyAndMembers();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MGR_UID).firestore();
  const bulkLog = {
    userId: ALICE_UID,
    companyId: COMPANY_ID,
    actorUid: STAFF_UID,
    actorEmail: "staff@test.com",
    action: "BULK_ATTENDANCE_RANGE",
    entityType: "ATTENDANCE",
    entityId: "emp_ramesh",
    summary: "2026-11-01 to 2026-11-05",
    createdAt: serverTimestamp(),
  };
  await assertFails(staffDb.doc(`${BASE}/audit_logs/spoof_1`).set(bulkLog));
  await assertFails(mgrDb.doc(`${BASE}/audit_logs/spoof_2`).set({ ...bulkLog, actorUid: MGR_UID }));
  await assertSucceeds(aliceDb.doc(`${BASE}/audit_logs/owner_bulk`).set({ ...bulkLog, actorUid: ALICE_UID, actorEmail: "alice@test.com" }));
});

// One document of the same employee in every collection that staff read through staffUid.
async function seedStaffRecords() {
  await seedCompanyAndMembers();
  const common = {
    userId: ALICE_UID, companyId: COMPANY_ID, staffUid: STAFF_UID, managerUids: [MGR_UID],
    employeeId: "emp_ramesh", employeeName: "Ramesh Kumar", createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
  };
  const { managerUids, updatedAt, ...txCommon } = common;
  const docs = {
    "attendance/att_1": { ...common, date: "2026-11-15", monthKey: "2026-11", status: "PRESENT", approvalStatus: "APPROVED", submittedByRole: "OWNER", overtimeHours: 0 },
    "advances/adv_1": { ...common, amount: 1000, recoveredAmount: 0, remainingBalance: 1000, disbursementDate: "2026-11-10", recoveryMode: "MANUAL", installmentAmount: 0, status: "ACTIVE" },
    "advance_transactions/tx_1": { ...txCommon, advanceId: "adv_1", type: "DISBURSEMENT", amount: 1000, balanceAfter: 1000, date: "2026-11-10" },
    "expenses/exp_1": { ...common, category: "TRAVEL", description: "Bus ticket", amount: 300, transactionDate: "2026-11-10", status: "REIMBURSED", reimbursedPayrollId: "rec_paid" },
    "payroll_records/rec_paid": { ...validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PAID"), managerUids: [MGR_UID] },
    "payroll_adjustments/adj_1": { ...common, sourceRecordId: "rec_paid", sourcePeriodKey: "2026-11", amount: -250, reason: "Overtime counted twice", status: "APPLIED", appliedPayrollId: "rec_next" },
  };
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    for (const [path, data] of Object.entries(docs)) await ctx.firestore().doc(`${BASE}/${path}`).set(data);
  });
  return Object.keys(docs);
}

test("Removed member: cannot get or query own records; an active member can", async () => {
  const paths = [...(await seedStaffRecords()), "employees/emp_ramesh"];
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const reads = (path) => [
    () => staffDb.doc(`${BASE}/${path}`).get(),
    () => staffDb.collection(`${BASE}/${path.split("/")[0]}`).where("staffUid", "==", STAFF_UID).get(),
  ];
  for (const path of paths) for (const read of reads(path)) await assertSucceeds(read());
  await testEnv.withSecurityRulesDisabled((ctx) => ctx.firestore().doc(`${BASE}/members/${STAFF_UID}`).delete());
  for (const path of paths) for (const read of reads(path)) await assertFails(read());
});

test("Rejoin: only the owner moves records to the new account, and nothing else becomes editable", async () => {
  const paths = await seedStaffRecords();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const move = (path, extra = {}) => ({
    staffUid: "staff_new_uid",
    ...(path.startsWith("advance_transactions") ? {} : { updatedAt: serverTimestamp() }),
    ...extra,
  });
  const amountField = (path) => (path.startsWith("attendance") ? "employeeId" : path.startsWith("payroll_records") ? "netPayable" : "amount");
  for (const path of paths) {
    for (const uid of [STAFF_UID, MGR_UID, BOB_UID]) {
      await assertFails(testEnv.authenticatedContext(uid).firestore().doc(`${BASE}/${path}`).update(move(path)));
    }
    const ref = aliceDb.doc(`${BASE}/${path}`);
    await assertFails(ref.update(move(path, { [amountField(path)]: 1 })));
    await assertSucceeds(ref.update(move(path)));
  }
  // Attendance and advances already let the owner edit staffUid; the locked collections check its value.
  for (const path of paths.filter((p) => !/^(attendance|advances)\//.test(p))) {
    const ref = aliceDb.doc(`${BASE}/${path}`);
    await assertFails(ref.update(move(path, { staffUid: 5 })));
    await assertFails(ref.update(move(path, { staffUid: deleteField() })));
  }
  await assertFails(aliceDb.doc(`${BASE}/advance_transactions/tx_1`).update({ staffUid: "staff_x", date: "2026-11-11" }));
  await assertFails(aliceDb.doc(`${BASE}/expenses/exp_1`).update(move("expenses", { staffUid: "staff_x", status: "APPROVED" })));
  await assertFails(aliceDb.doc(`${BASE}/payroll_adjustments/adj_1`).update(move("payroll_adjustments", { staffUid: "staff_x", status: "PENDING" })));

  // Draft and approved salaries move too; a reversed one stays locked.
  const rec = aliceDb.doc(`${BASE}/payroll_records/rec_state`);
  for (const status of ["PENDING", "APPROVED", "REVERSED"]) {
    await testEnv.withSecurityRulesDisabled((ctx) => ctx.firestore().doc(rec.path).set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, status)));
    if (status === "REVERSED") await assertFails(rec.update(move("payroll_records")));
    else await assertSucceeds(rec.update(move("payroll_records")));
  }
});

test("Self check-in: a staff member or manager cannot add overtime; the owner can", async () => {
  await seedCompanyAndMembers();
  const BASE = `users/${ALICE_UID}/companies/${COMPANY_ID}`;
  const checkIn = (uid, role, employeeId, overtimeHours) => ({
    userId: ALICE_UID, companyId: COMPANY_ID, managerUids: [MGR_UID, MGR2_UID], employeeId, employeeName: "Ramesh Kumar",
    staffUid: uid, submittedByUid: uid, submittedByRole: role, date: "2026-11-15", monthKey: "2026-11",
    status: "PRESENT", approvalStatus: "PENDING_APPROVAL", overtimeHours, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
  });
  for (const [uid, role, employeeId] of [[STAFF_UID, "STAFF", "emp_ramesh"], [MGR_UID, "MANAGER", "emp_vikram"]]) {
    const ref = testEnv.authenticatedContext(uid).firestore().doc(`${BASE}/attendance/${employeeId}_2026-11-15`);
    await assertFails(ref.set(checkIn(uid, role, employeeId, 4)));
    await assertFails(ref.set(checkIn(uid, role, employeeId, 0.5)));
    // Nobody can take a coworker's record for the day, or add a second record.
    for (const id of ["emp_sita_2026-11-15", `${employeeId}_2026-11-16`, "other"]) {
      await assertFails(testEnv.authenticatedContext(uid).firestore().doc(`${BASE}/attendance/${id}`).set(checkIn(uid, role, employeeId, 0)));
    }
    // The app sends a double. The test SDK sends 0 as an integer and -0 as a double.
    await assertSucceeds(ref.set(checkIn(uid, role, employeeId, -0)));
  }
  await assertSucceeds(
    testEnv.authenticatedContext(ALICE_UID).firestore().doc(`${BASE}/attendance/emp_ramesh_2026-11-16`).set(checkIn(ALICE_UID, "OWNER", "emp_ramesh", 4))
  );
});

test("Employee ID: a member writes only for their own employee; old member documents without an ID still work", async () => {
  await seedCompanyAndMembers();
  const BASE = `users/${ALICE_UID}/companies/${COMPANY_ID}`;
  const NEW_UID = "staff_ramesh_new";
  const payloads = (uid, employeeId) => {
    const common = {
      userId: ALICE_UID, companyId: COMPANY_ID, managerUids: [MGR_UID, MGR2_UID], staffUid: uid, employeeId,
      employeeName: "Ramesh Kumar", createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    };
    return {
      attendance: {
        ...common, submittedByUid: uid, submittedByRole: "STAFF", date: "2026-11-15", monthKey: "2026-11",
        status: "PRESENT", approvalStatus: "PENDING_APPROVAL", overtimeHours: 0,
      },
      advances: {
        ...common, amount: 500, requestedAmount: 500, recoveredAmount: 0, remainingBalance: 500, disbursementDate: "2026-11-15",
        recoveryMode: "FULL_NEXT_PAYROLL", installmentAmount: 0, status: "PENDING_OWNER",
      },
      expenses: {
        ...common, category: "TRAVEL", description: "Bus ticket", amount: 50, transactionDate: "2026-11-15", status: "PENDING_MANAGER",
      },
    };
  };
  let n = 0;
  const writeAll = async (assertion, uid, employeeId) => {
    const db = testEnv.authenticatedContext(uid).firestore();
    n++;
    const date = `2026-11-${String(n).padStart(2, "0")}`;
    const { attendance, ...others } = payloads(uid, employeeId);
    await assertion(db.doc(`${BASE}/attendance/${employeeId}_${date}`).set({ ...attendance, date }));
    for (const [col, data] of Object.entries(others)) await assertion(db.doc(`${BASE}/${col}/doc_${n}`).set(data));
  };
  // The owner writes the member document, as an approval does.
  const link = (uid, role, extra) =>
    assertSucceeds(
      testEnv.authenticatedContext(ALICE_UID).firestore().doc(`${BASE}/members/${uid}`).set({
        userId: ALICE_UID, companyId: COMPANY_ID, memberUid: uid, role, status: "ACTIVE", updatedAt: serverTimestamp(), ...extra,
      })
    );

  for (const [uid, role, own] of [[STAFF_UID, "STAFF", "emp_ramesh"], [MGR_UID, "MANAGER", "emp_vikram"]]) {
    await link(uid, role, { employeeId: own });
    await writeAll(assertSucceeds, uid, own);
    await writeAll(assertFails, uid, "emp_sita");
  }

  for (const extra of [{}, { employeeId: "" }, { employeeId: null }]) {
    await link(STAFF_UID, "STAFF", extra);
    await writeAll(assertSucceeds, STAFF_UID, "emp_ramesh");
  }

  // Rejoin with another account: the new account is linked to the same employee, the old one is removed.
  await writeAll(assertFails, NEW_UID, "emp_ramesh");
  await assertSucceeds(testEnv.authenticatedContext(ALICE_UID).firestore().doc(`${BASE}/members/${STAFF_UID}`).delete());
  await link(NEW_UID, "STAFF", { employeeId: "emp_ramesh" });
  await writeAll(assertSucceeds, NEW_UID, "emp_ramesh");
  await writeAll(assertFails, STAFF_UID, "emp_ramesh");

  // The owner still writes for any employee.
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  for (const [col, data] of Object.entries(payloads(STAFF_UID, "emp_sita"))) await assertSucceeds(aliceDb.doc(`${BASE}/${col}/owner_1`).set(data));
});
