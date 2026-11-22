const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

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
  const rules = fs.readFileSync("./firestore.rules", "utf8");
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
  const staffAttRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-15_emp_ramesh`);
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
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-15_emp_ramesh`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR_UID,
      approvedByName: "Vikram Manager",
      editedBy: "Vikram Manager",
      updatedAt: serverTimestamp(),
    })
  );

  // Manager 1 submits their own attendance -> Manager 1 CANNOT self-approve -> Manager 2 CAN approve
  const mgr1AttRef = mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-15_emp_mgr1`);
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
    mgr2Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-15_emp_mgr1`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR2_UID,
      approvedByName: "Neha Manager",
      updatedAt: serverTimestamp(),
    })
  );

  // Manager CANNOT approve stale attendance (>24h old), only Owner can
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const oldTs = new Date(Date.now() - 48 * 3600 * 1000);
    await ctx.firestore().doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-10_emp_ramesh`).set({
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
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-10_emp_ramesh`).update({
      approvalStatus: "APPROVED",
      approvedByUid: MGR_UID,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-10_emp_ramesh`).update({
      approvalStatus: "APPROVED",
      approvedByUid: ALICE_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Staff re-submits REJECTED attendance back to PENDING_APPROVAL
  const rejectedRef = staffDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-16_emp_ramesh`);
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
    mgr1Db.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/attendance/2026-11-16_emp_ramesh`).update({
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

test("Audit logs and advance transactions are strictly append-only", async () => {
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

test("Approved/Paid payroll records block silent monetary edits, allow payment/WhatsApp updates and controlled reversal", async () => {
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

  await assertSucceeds(
    recRef.update({
      paymentStatus: "REVERSED",
      adjustmentReason: "Re-open for overtime correction",
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    recRef.update({
      paymentStatus: "PAID",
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
    employeeId: "emp_ramesh",
    staffUid: STAFF_UID,
    type: "DISBURSED",
    amount: 1000.0,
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
  await assertSucceeds(payRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PAID")));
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
  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      purpose: "PLAN_UPGRADE",
      referenceId: "STARTER",
      description: "SalarySaathi Starter Plan",
      amountInr: 199.0,
      amountPaise: 19900,
      environment: "TEST",
      status: "SUCCESS",
      razorpayPaymentId: "pay_Test12345678",
      verificationStatus: "TEST_SANDBOX",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(txRef.update({ status: "FAILED" }));
  await assertFails(txRef.delete());
  await assertFails(staffDb.doc(txRef.path).get());
  await assertFails(bobDb.doc(txRef.path).get());

  // Payroll APPROVED -> PAID with Razorpay payment ID & environment
  const payRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records/2026-11_emp_ramesh`);
  await assertSucceeds(payRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "APPROVED")));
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

test("AI Bot context checkpoints: owner-only read/write with valid schema, blocked for other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const sessionRef = aliceDb.doc(`users/${ALICE_UID}/ai_sessions/${COMPANY_ID}`);

  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      activeModelId: "openai",
      requestThreshold: 5,
      requestsOnActiveModel: 1,
      contextSnapshotJson: JSON.stringify({
        sourceModelId: "gemini-3.8-flash",
        rollingSummary: "Kept context",
      }),
      updatedAt: serverTimestamp(),
    })
  );

  // Valid read by Alice, blocked for Bob
  await assertSucceeds(sessionRef.get());
  await assertFails(bobDb.doc(sessionRef.path).get());
  await assertFails(
    bobDb.doc(sessionRef.path).set({
      userId: ALICE_UID,
      companyId: COMPANY_ID,
      activeModelId: "openai",
      requestThreshold: 5,
      requestsOnActiveModel: 0,
      contextSnapshotJson: "{}",
      updatedAt: serverTimestamp(),
    })
  );

  // Invalid requestThreshold (<= 0) rejected by rules
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/ai_sessions/bad_session`).set({
      userId: ALICE_UID,
      companyId: "bad_session",
      activeModelId: "openai",
      requestThreshold: 0,
      requestsOnActiveModel: 0,
      contextSnapshotJson: "{}",
      updatedAt: serverTimestamp(),
    })
  );
});


