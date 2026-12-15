'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { skip, getDb, clearDb } = require('./emulator');
const { createWebhookServer } = require('../src/webhookHandler');

async function startTestServer(db, tokensToUids, sentMessages) {
  const auth = {
    async verifyIdToken(token) {
      if (!Object.prototype.hasOwnProperty.call(tokensToUids, token)) {
        throw new Error('Invalid token');
      }
      return { uid: tokensToUids[token] };
    },
  };
  const messaging = {
    async send(msg) {
      sentMessages.push(msg);
      return 'msg-id';
    },
  };
  const server = createWebhookServer({ db, auth, messaging });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  return {
    baseUrl: `http://127.0.0.1:${port}`,
    close: () => new Promise((resolve) => server.close(resolve)),
  };
}

test('webhook server: health check, auth enforcement, role checks, in-app + FCM push delivery, and dedupe', { skip }, async () => {
  await clearDb();
  const db = getDb();
  const sent = [];

  await db.doc('users/owner1/companies/c1').set({
    name: 'Spark Co',
    managerUids: ['mgr1'],
    memberUids: ['mgr1', 'staff1'],
  });
  await db.doc('users/staff1/devices/d1').set({ token: 'fcm-staff-1', platform: 'android' });
  await db.doc('users/owner1/devices/d1').set({ token: 'fcm-owner-1', platform: 'android' });
  await db.doc('users/owner1/companies/c1/payroll_records/2026-11_emp1').set({
    employeeId: 'emp1',
    employeeName: 'Ramesh',
    staffUid: 'staff1',
    periodKey: '2026-11',
    netPayable: 16000,
    paymentStatus: 'PAID',
    paymentDate: '2026-11-30',
  });
  await db.doc('users/owner1/companies/c1/expenses/exp1').set({
    employeeId: 'emp1',
    employeeName: 'Ramesh',
    staffUid: 'staff1',
    amount: 450,
    status: 'APPROVED',
  });

  const srv = await startTestServer(db, {
    'tok-owner': 'owner1',
    'tok-staff': 'staff1',
    'tok-outsider': 'stranger',
  }, sent);

  try {
    // 1. Health endpoint works without auth
    const healthRes = await fetch(`${srv.baseUrl}/health`);
    assert.strictEqual(healthRes.status, 200);
    assert.strictEqual((await healthRes.json()).ok, true);

    // 2. Missing token -> 401
    const noAuth = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', kind: 'payroll_records', docId: '2026-11_emp1' }),
    });
    assert.strictEqual(noAuth.status, 401);

    // 3. Outsider cannot trigger notifications -> 403
    const outsider = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-outsider' },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'APPROVED' }),
    });
    assert.strictEqual(outsider.status, 403);

    // 4. Staff cannot spoof payroll or expense-approval notifications -> 403
    const staffPayroll = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-staff' },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'APPROVED' }),
    });
    assert.strictEqual(staffPayroll.status, 403);

    const staffApproveExpense = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-staff' },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', kind: 'expenses', docId: 'exp1', beforeStatus: 'PENDING_OWNER' }),
    });
    assert.strictEqual(staffApproveExpense.status, 403);

    // 5. Path traversal docId rejected -> 400
    const badId = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-owner' },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', kind: 'expenses', docId: '../secret' }),
    });
    assert.strictEqual(badId.status, 400);

    // 6. Owner triggers SALARY_PAID -> creates in-app notification & sends real FCM push
    const paidRes = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-owner' },
      body: JSON.stringify({
        ownerUid: 'owner1',
        companyId: 'c1',
        kind: 'payroll_records',
        docId: '2026-11_emp1',
        beforeStatus: 'APPROVED',
        eventId: 'pay_1',
      }),
    });
    assert.strictEqual(paidRes.status, 200);
    const paidJson = await paidRes.json();
    assert.deepStrictEqual(paidJson, { ok: true, created: 1, duplicates: 0, pushesSent: 1 });
    assert.strictEqual(sent.length, 1);
    assert.strictEqual(sent[0].token, 'fcm-staff-1');
    assert.strictEqual(sent[0].data.type, 'SALARY_PAID');
    assert.strictEqual(sent[0].data.route, 'payroll');
    assert.strictEqual(sent[0].data.periodKey, '2026-11');

    // 7. Replaying same eventId is idempotent (no duplicate in-app doc, no duplicate push)
    const replay = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer tok-owner' },
      body: JSON.stringify({
        ownerUid: 'owner1',
        companyId: 'c1',
        kind: 'payroll_records',
        docId: '2026-11_emp1',
        beforeStatus: 'APPROVED',
        eventId: 'pay_1',
      }),
    });
    assert.strictEqual(replay.status, 200);
    assert.deepStrictEqual(await replay.json(), { ok: true, created: 0, duplicates: 1, pushesSent: 0 });
    assert.strictEqual(sent.length, 1);
  } finally {
    await srv.close();
  }
});

test('vercel serverless handlers: health endpoint, method enforcement, and pre-parsed req.body', { skip }, async () => {
  const healthHandler = require('../api/health');
  const notifyHandler = require('../api/notify');
  const { handleNotifyHttpRequest } = require('../src/webhookHandler');

  function createMockRes() {
    const headers = {};
    return {
      statusCode: 0,
      headers,
      body: '',
      setHeader(k, v) {
        headers[k.toLowerCase()] = v;
      },
      writeHead(code, hdrs) {
        this.statusCode = code;
        Object.assign(headers, hdrs || {});
      },
      end(chunk) {
        if (chunk !== undefined) this.body += String(chunk);
      },
    };
  }

  // 1. Health check returns 200 and reports firebaseConfigured = true under emulator
  const healthRes = createMockRes();
  healthHandler({ method: 'GET', headers: {} }, healthRes);
  assert.strictEqual(healthRes.statusCode, 200);
  const healthJson = JSON.parse(healthRes.body);
  assert.strictEqual(healthJson.ok, true);
  assert.strictEqual(healthJson.service, 'salarysaathi-notifications');
  assert.strictEqual(healthJson.firebaseConfigured, true);

  // 2. Non-POST on /api/notify returns 405
  const getNotifyRes = createMockRes();
  await notifyHandler({ method: 'GET', headers: {} }, getNotifyRes);
  assert.strictEqual(getNotifyRes.statusCode, 405);

  // 3. Vercel pre-parsed req.body works end-to-end without reading stream
  await clearDb();
  const db = getDb();
  const sent = [];
  await db.doc('users/owner1/companies/c1').set({
    name: 'Vercel Co',
    managerUids: [],
    memberUids: ['staff1'],
  });
  await db.doc('users/staff1/devices/d1').set({ token: 'fcm-vercel-1', platform: 'android' });
  await db.doc('users/owner1/companies/c1/advances/adv1').set({
    employeeId: 'emp1',
    employeeName: 'Ramesh',
    staffUid: 'staff1',
    amount: 2000,
    status: 'ACTIVE',
  });

  const postRes = createMockRes();
  await handleNotifyHttpRequest(
    {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        authorization: 'Bearer tok-owner',
      },
      body: {
        ownerUid: 'owner1',
        companyId: 'c1',
        kind: 'advances',
        docId: 'adv1',
        beforeStatus: 'PENDING_OWNER',
        eventId: 'vercel_adv_1',
      },
    },
    postRes,
    {
      db,
      auth: { async verifyIdToken(t) { if (t === 'tok-owner') return { uid: 'owner1' }; throw new Error('bad'); } },
      messaging: { async send(msg) { sent.push(msg); return 'mid'; } },
    },
  );
  assert.strictEqual(postRes.statusCode, 200);
  assert.deepStrictEqual(JSON.parse(postRes.body), { ok: true, created: 1, duplicates: 0, pushesSent: 1 });
  assert.strictEqual(sent.length, 1);
  assert.strictEqual(sent[0].token, 'fcm-vercel-1');
  assert.strictEqual(sent[0].data.type, 'ADVANCE_APPROVED');
});

test('webhook: join requests, server-side dedupe identity, manager salary approval, salary reversal', { skip }, async () => {
  const { Timestamp } = require('firebase-admin/firestore');
  await clearDb();
  const db = getDb();
  const sent = [];
  const company = db.doc('users/owner1/companies/c1');
  await company.set({ name: 'Spark Co', managerUids: ['mgr1'], memberUids: ['mgr1', 'staff1'] });
  await company.collection('employees').doc('emp1').set({ name: 'Ramesh', staffUid: 'staff1', managerUids: ['mgr1'] });
  await company.collection('join_requests').doc('joiner1').set({
    requesterUid: 'joiner1',
    requesterName: 'Asha',
    assignedRole: 'STAFF',
    status: 'PENDING',
    createdAt: Timestamp.fromMillis(1765000000000),
    updatedAt: Timestamp.fromMillis(1765000000000),
  });

  const srv = await startTestServer(db, {
    'tok-owner': 'owner1',
    'tok-mgr': 'mgr1',
    'tok-joiner': 'joiner1',
    'tok-outsider': 'stranger',
  }, sent);
  const post = async (token, body) => {
    const res = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', ...body }),
    });
    return { status: res.status, json: await res.json() };
  };
  const notes = async (uid, type) => (await db.collection(`users/${uid}/notifications`).where('type', '==', type).get()).docs;

  try {
    // 1. Requester (not a member) submits their own request -> owner notified.
    const submit = await post('tok-joiner', { kind: 'join_requests', docId: 'joiner1', created: true });
    assert.strictEqual(submit.status, 200);
    assert.strictEqual(submit.json.created, 1);
    assert.strictEqual((await notes('owner1', 'JOIN_REQUEST_SUBMITTED')).length, 1);

    // 2. A different non-member cannot notify about someone else's request.
    const spoof = await post('tok-outsider', { kind: 'join_requests', docId: 'joiner1', created: true });
    assert.strictEqual(spoof.status, 403);

    // 2b. Re-creating the request with a client-chosen old updatedAt must not produce a second notice today.
    const joinRef = company.collection('join_requests').doc('joiner1');
    const request = (await joinRef.get()).data();
    await joinRef.delete();
    await joinRef.set({ ...request, createdAt: Timestamp.fromMillis(0), updatedAt: Timestamp.fromMillis(0) });
    const resubmit = await post('tok-joiner', { kind: 'join_requests', docId: 'joiner1', created: true });
    assert.deepStrictEqual([resubmit.json.created, resubmit.json.duplicates], [0, 1]);
    const [joinNote] = await notes('owner1', 'JOIN_REQUEST_SUBMITTED');
    assert.ok(joinNote.id.includes(new Date().toISOString().slice(0, 10)), joinNote.id);

    // 3. The requester cannot fake an approval of their own request.
    await company.collection('join_requests').doc('joiner1').update({ status: 'APPROVED', updatedAt: Timestamp.fromMillis(1765000100000) });
    const selfApprove = await post('tok-joiner', { kind: 'join_requests', docId: 'joiner1', beforeStatus: 'PENDING' });
    assert.strictEqual(selfApprove.status, 200);
    assert.strictEqual(selfApprove.json.created, 0);

    // 4. Owner approves -> requester notified (requester bypasses the member filter).
    const approve = await post('tok-owner', { kind: 'join_requests', docId: 'joiner1', beforeStatus: 'PENDING' });
    assert.strictEqual(approve.status, 200);
    assert.strictEqual(approve.json.created, 1);
    assert.strictEqual((await notes('joiner1', 'JOIN_REQUEST_APPROVED')).length, 1);

    // 5. Client eventId is ignored: two POSTs for the same doc state -> one notification.
    const recRef = company.collection('payroll_records').doc('2026-11_emp1');
    await recRef.set({
      employeeId: 'emp1', employeeName: 'Ramesh', staffUid: 'staff1', periodKey: '2026-11',
      netPayable: 16000, paymentStatus: 'PENDING', updatedAt: Timestamp.fromMillis(1765000200000),
    });
    await recRef.update({ netPayable: 17000, updatedAt: Timestamp.fromMillis(1765000300000) });
    const m1 = await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING', beforeNetPayable: 16000, eventId: 'a1' });
    const m2 = await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING', beforeNetPayable: 16000, eventId: 'b2' });
    assert.deepStrictEqual([m1.json.created, m2.json.created, m2.json.duplicates], [1, 0, 1]);

    // 6. A genuinely new write (new updatedAt) -> a new notification.
    await recRef.update({ netPayable: 18000, updatedAt: Timestamp.fromMillis(1765000400000) });
    const m3 = await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING', beforeNetPayable: 17000 });
    assert.strictEqual(m3.json.created, 1);
    assert.strictEqual((await notes('staff1', 'SALARY_MODIFIED')).length, 2);

    // 7. Manager may not trigger other payroll events (SALARY_MODIFIED here).
    await recRef.update({ netPayable: 18500, updatedAt: Timestamp.fromMillis(1765000450000) });
    const mgrModify = await post('tok-mgr', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING', beforeNetPayable: 18000 });
    assert.strictEqual(mgrModify.status, 403);

    // 8. Manager approval of an assigned employee's draft is allowed.
    await recRef.update({ paymentStatus: 'APPROVED', approvedByUid: 'mgr1', updatedAt: Timestamp.fromMillis(1765000500000) });
    const mgrApprove = await post('tok-mgr', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING' });
    assert.strictEqual(mgrApprove.status, 200);
    assert.strictEqual(mgrApprove.json.created, 2); // staff, and the owner who can pay now
    assert.strictEqual((await notes('owner1', 'SALARY_READY_TO_PAY')).length, 1);
    assert.strictEqual((await notes('staff1', 'SALARY_APPROVED')).length, 1);

    // 9. Manager cannot claim an approval made by someone else, nor trigger PAID / REVERSED.
    await recRef.update({ approvedByUid: 'owner1', updatedAt: Timestamp.fromMillis(1765000550000) });
    assert.strictEqual((await post('tok-mgr', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'PENDING' })).status, 403);
    await recRef.update({ paymentStatus: 'REVERSED', adjustmentReason: 'Wrong month', updatedAt: Timestamp.fromMillis(1765000600000) });
    assert.strictEqual((await post('tok-mgr', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'APPROVED' })).status, 403);

    // 10. Owner reverses the salary -> SALARY_REVERSED with the reason.
    const reversed = await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'APPROVED' });
    assert.strictEqual(reversed.status, 200);
    assert.strictEqual(reversed.json.created, 1);
    const rev = await notes('staff1', 'SALARY_REVERSED');
    assert.strictEqual(rev.length, 1);
    assert.match(rev[0].get('body'), /Reason: Wrong month/);

    // 11. REVERSED is an accepted beforeStatus.
    const fromReversed = await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_emp1', beforeStatus: 'REVERSED' });
    assert.strictEqual(fromReversed.status, 200);

    // 12. Owner corrects an APPROVED day that an earlier range entry wrote -> staff notified.
    await company.collection('attendance').doc('emp1_2026-11-02').set({
      employeeId: 'emp1', employeeName: 'Ramesh', staffUid: 'staff1', date: '2026-11-02',
      status: 'ABSENT', approvalStatus: 'APPROVED', approvedByUid: 'owner1', rangeAuditId: 'range1',
      updatedAt: Timestamp.fromMillis(1765000700000),
    });
    const correction = {
      kind: 'attendance', docId: 'emp1_2026-11-02', beforeStatus: 'APPROVED',
      beforeAttendanceStatus: 'PRESENT', beforeRangeAuditId: 'range1',
    };
    // Only the owner writes APPROVED attendance directly, so a manager cannot trigger the notice.
    assert.strictEqual((await post('tok-mgr', correction)).status, 403);
    assert.strictEqual((await post('tok-owner', correction)).json.created, 1);
    assert.strictEqual((await notes('staff1', 'ATTENDANCE_MARKED')).length, 1);
    // Same status -> no change, no notice. Invalid values are rejected.
    assert.strictEqual((await post('tok-owner', { ...correction, beforeAttendanceStatus: 'ABSENT' })).json.created, 0);
    assert.strictEqual((await post('tok-owner', { ...correction, beforeAttendanceStatus: 'NOPE' })).status, 400);
    assert.strictEqual((await post('tok-owner', { ...correction, beforeRangeAuditId: 'a/b' })).status, 400);
  } finally {
    await srv.close();
  }
});

test('webhook: repayment, approval pending, slip, pay terms, removal, payments, join cancel', { skip }, async () => {
  const { Timestamp } = require('firebase-admin/firestore');
  await clearDb();
  const db = getDb();
  const sent = [];
  const at = (n) => Timestamp.fromMillis(1765000000000 + n);
  const company = db.doc('users/owner1/companies/c1');
  await company.set({ name: 'Spark Co', managerUids: ['mgr1'], memberUids: ['mgr1', 'staff1'] });
  await company.collection('employees').doc('emp1').set({
    name: 'Ramesh', staffUid: 'staff1', monthlySalary: 22000, dailyWage: 0, status: 'ACTIVE', updatedAt: at(1),
  });
  await company.collection('advance_transactions').doc('tx1').set({
    employeeId: 'emp1', employeeName: 'Ramesh', staffUid: 'staff1', type: 'MANUAL_REPAYMENT', amount: 500, balanceAfter: 0, createdAt: at(2),
  });
  await company.collection('payroll_periods').doc('2026-11').set({ periodKey: '2026-11', totalEmployees: 2, updatedAt: at(3) });
  await company.collection('whatsapp_logs').doc('log1').set({
    employeeId: 'emp1', employeeName: 'Ramesh', periodKey: '2026-11', status: 'QUEUED', attemptCount: 1, updatedAt: at(4),
  });
  await company.collection('payment_transactions').doc('pay1').set({
    purpose: 'PLAN_UPGRADE', status: 'SUCCESS', amountInr: 499, environment: 'TEST', description: 'Pro', createdAt: at(5),
  });
  await db.doc('users/gone1/memberships/c1').set({ ownerUid: 'owner1', companyId: 'c1', status: 'REMOVED', updatedAt: at(6) });
  await db.doc('users/staff1/memberships/c1').set({ ownerUid: 'owner1', companyId: 'c1', status: 'APPROVED', updatedAt: at(6) });
  await db.doc('users/other1/memberships/c1').set({ ownerUid: 'owner2', companyId: 'c1', status: 'REMOVED', updatedAt: at(6) });
  await db.doc('users/owner1/devices/d1').set({ token: 'fcm-owner-1', platform: 'android' });

  const srv = await startTestServer(db, {
    'tok-owner': 'owner1', 'tok-mgr': 'mgr1', 'tok-staff': 'staff1', 'tok-joiner': 'joiner1', 'tok-outsider': 'stranger',
  }, sent);
  const post = async (token, body) => {
    const res = await fetch(`${srv.baseUrl}/api/notify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ ownerUid: 'owner1', companyId: 'c1', ...body }),
    });
    return { status: res.status, json: await res.json() };
  };
  const count = async (uid, type) => (await db.collection(`users/${uid}/notifications`).where('type', '==', type).get()).size;

  try {
    const cases = [
      [{ kind: 'advance_transactions', docId: 'tx1', created: true }, 'staff1', 'ADVANCE_REPAID'],
      [{ kind: 'payroll_periods', docId: '2026-11' }, 'mgr1', 'SALARY_APPROVAL_PENDING'],
      [{ kind: 'whatsapp_logs', docId: 'log1', created: true }, 'staff1', 'SALARY_SLIP_SHARED'],
      [{ kind: 'employees', docId: 'emp1', beforePay: { monthlySalary: 20000 } }, 'staff1', 'SALARY_TERMS_UPDATED'],
      [{ kind: 'memberships', docId: 'gone1' }, 'gone1', 'MEMBER_REMOVED'],
      [{ kind: 'payment_transactions', docId: 'pay1', created: true }, 'owner1', 'PLAN_UPGRADED'],
    ];
    for (const [body, uid, type] of cases) {
      for (const tok of ['tok-mgr', 'tok-staff', 'tok-outsider']) {
        assert.strictEqual((await post(tok, body)).status, 403, `${type} by ${tok}`);
      }
      const first = await post('tok-owner', body);
      assert.deepStrictEqual([first.status, first.json.created], [200, 1], type);
      const replay = await post('tok-owner', body);
      assert.deepStrictEqual([replay.json.created, replay.json.duplicates], [0, 1], type);
      assert.strictEqual(await count(uid, type), 1, type);
    }
    // The owner is the actor of a payment and still gets the push.
    assert.deepStrictEqual(sent.map((m) => m.data.type), ['PLAN_UPGRADED']);

    // Unchanged pay, an active member, and another owner's member produce nothing.
    assert.strictEqual((await post('tok-owner', { kind: 'employees', docId: 'emp1', beforePay: { monthlySalary: 22000 } })).json.created, 0);
    assert.strictEqual((await post('tok-owner', { kind: 'employees', docId: 'emp1' })).status, 400);
    assert.strictEqual((await post('tok-owner', { kind: 'memberships', docId: 'staff1' })).json.created, 0);
    assert.strictEqual((await post('tok-owner', { kind: 'memberships', docId: 'other1' })).status, 404);

    // Join cancel: nothing without an earlier notice, then exactly one per submitted notice.
    const cancel = { kind: 'join_requests', docId: 'joiner1', cancelled: true };
    assert.strictEqual((await post('tok-joiner', cancel)).json.created, 0);
    const joinRef = company.collection('join_requests').doc('joiner1');
    await joinRef.set({ requesterUid: 'joiner1', requesterName: 'Asha', assignedRole: 'STAFF', status: 'PENDING', createdAt: at(7), updatedAt: at(7) });
    assert.strictEqual((await post('tok-joiner', { kind: 'join_requests', docId: 'joiner1', created: true })).json.created, 1);
    await joinRef.delete();
    assert.strictEqual((await post('tok-outsider', cancel)).status, 403);
    assert.strictEqual((await post('tok-joiner', cancel)).json.created, 1);
    assert.strictEqual((await post('tok-joiner', cancel)).json.created, 0);
    const [note] = (await db.collection('users/owner1/notifications').where('type', '==', 'JOIN_REQUEST_CANCELLED').get()).docs;
    assert.strictEqual(note.get('body'), 'Asha cancelled the request to join Spark Co as staff.');
    // A new request on the same day, after the cancel, reaches the owner again.
    await joinRef.set({ requesterUid: 'joiner1', requesterName: 'Asha', assignedRole: 'STAFF', status: 'PENDING', createdAt: at(8), updatedAt: at(8) });
    assert.strictEqual((await post('tok-joiner', { kind: 'join_requests', docId: 'joiner1', created: true })).json.created, 1);
    assert.strictEqual(await count('owner1', 'JOIN_REQUEST_SUBMITTED'), 2);
    // Declined, then corrected and sent again on the same day: the owner is told again, once.
    await joinRef.update({ status: 'REJECTED', updatedAt: at(9) });
    assert.strictEqual((await post('tok-owner', { kind: 'join_requests', docId: 'joiner1', beforeStatus: 'PENDING' })).json.created, 1);
    await joinRef.set({ requesterUid: 'joiner1', requesterName: 'Asha K', assignedRole: 'STAFF', status: 'PENDING', createdAt: at(10), updatedAt: at(10) });
    const again = { kind: 'join_requests', docId: 'joiner1', created: true };
    assert.deepStrictEqual([(await post('tok-joiner', again)).json.created, (await post('tok-joiner', again)).json.created], [1, 0]);

    // Marked inactive in the edit form -> staff told.
    await company.collection('employees').doc('emp1').update({ status: 'INACTIVE', updatedAt: at(11) });
    await post('tok-owner', { kind: 'employees', docId: 'emp1', beforePay: { status: 'ACTIVE', monthlySalary: 22000 } });
    assert.strictEqual(await count('staff1', 'EMPLOYMENT_STATUS_CHANGED'), 1);

    // Overtime-only correction -> staff told.
    await company.collection('attendance').doc('emp1_2026-11-03').set({
      employeeName: 'Ramesh', staffUid: 'staff1', date: '2026-11-03', status: 'PRESENT', overtimeHours: 0, approvalStatus: 'APPROVED', updatedAt: at(12),
    });
    const ot = { kind: 'attendance', docId: 'emp1_2026-11-03', beforeStatus: 'APPROVED', beforeAttendanceStatus: 'PRESENT' };
    assert.strictEqual((await post('tok-owner', { ...ot, beforeOvertimeHours: 0 })).json.created, 0);
    assert.strictEqual((await post('tok-owner', { ...ot, beforeOvertimeHours: 3 })).json.created, 1);

    // The only manager's own salary is reopened: no approval request to that manager.
    await company.collection('payroll_records').doc('2026-11_mgr').set({
      employeeName: 'Ravi', staffUid: 'mgr1', periodKey: '2026-11', netPayable: 1, paymentStatus: 'PENDING', updatedAt: at(13),
    });
    const before = await count('mgr1', 'SALARY_APPROVAL_PENDING');
    await post('tok-owner', { kind: 'payroll_records', docId: '2026-11_mgr', beforeStatus: 'APPROVED' });
    assert.strictEqual(await count('mgr1', 'SALARY_APPROVAL_PENDING'), before);
    assert.strictEqual(await count('mgr1', 'SALARY_REOPENED'), 1);
  } finally {
    await srv.close();
  }
});
