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
const BOB_UID = "bob_owner_456";
const COMPANY_ID = "comp_sharma_01";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCompanyPayload(uid = ALICE_UID) {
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
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

function validEmployeePayload(uid = ALICE_UID, companyId = COMPANY_ID) {
  return {
    userId: uid,
    companyId,
    employeeCode: "EMP-001",
    name: "Ramesh Kumar",
    mobile: "+919811112222",
    whatsappNumber: "+919811112222",
    role: "EMPLOYEE",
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
}

function validPayrollRecordPayload(uid = ALICE_UID, companyId = COMPANY_ID, status = "PENDING") {
  return {
    userId: uid,
    companyId,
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
});

test("Cross-user isolation: Bob cannot read or write Alice's company or employees", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_1`).set(validEmployeePayload())
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/companies`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_2`).set(validEmployeePayload(BOB_UID))
  );
});

test("Shadow Update & Identity Spoofing rejected on Company and Employee", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  // Ghost field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set({
      ...validCompanyPayload(),
      isVerifiedAdmin: true,
    })
  );
  // Identity spoofing rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload(BOB_UID))
  );
  // Valid company succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}`).set(validCompanyPayload())
  );
  // Invalid employmentType rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/employees/emp_bad`).set({
      ...validEmployeePayload(),
      employmentType: "CONTRACTOR",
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
  const recRef = aliceDb.doc(`users/${ALICE_UID}/companies/${COMPANY_ID}/payroll_records/2026-11_emp_ramesh`);
  await assertSucceeds(recRef.set(validPayrollRecordPayload(ALICE_UID, COMPANY_ID, "PENDING")));

  // Approve while PENDING
  await assertSucceeds(
    recRef.update({
      paymentStatus: "APPROVED",
      updatedAt: serverTimestamp(),
    })
  );

  // Silent monetary edit after APPROVED must fail!
  await assertFails(
    recRef.update({
      netPayable: 99999.0,
      updatedAt: serverTimestamp(),
    })
  );

  // Marking PAID is allowed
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

  // Silent edit after PAID must fail
  await assertFails(
    recRef.update({
      bonusAmount: 5000.0,
      updatedAt: serverTimestamp(),
    })
  );

  // Controlled reversal is allowed
  await assertSucceeds(
    recRef.update({
      paymentStatus: "REVERSED",
      adjustmentReason: "Re-open for overtime correction",
      updatedAt: serverTimestamp(),
    })
  );

  // Further updates after terminal REVERSED must fail
  await assertFails(
    recRef.update({
      paymentStatus: "PAID",
      updatedAt: serverTimestamp(),
    })
  );
});
