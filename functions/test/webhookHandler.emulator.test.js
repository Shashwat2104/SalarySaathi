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
