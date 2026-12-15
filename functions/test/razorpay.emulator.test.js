'use strict';

const test = require('node:test');
const assert = require('node:assert');
const crypto = require('node:crypto');
const { Readable } = require('node:stream');
const { skip, getDb, clearDb } = require('./emulator');
const { handleOrderHttpRequest, handleVerifyHttpRequest, handleWebhookHttpRequest } = require('../src/razorpay');
const { createWebhookServer, handleNotifyRequest } = require('../src/webhookHandler');

const SECRET = 'unit-test-secret';
const COMPANY = 'users/owner1/companies/c1';
const NOW = '2027-01-15T06:00:00.000Z';
const auth = { verifyIdToken: async (uid) => ({ uid }) }; // the token is the uid
const PRICE = { STARTER: 19900, BUSINESS: 49900 };

test.beforeEach(async () => {
  process.env.RAZORPAY_TEST_KEY_ID = 'rzp_test_unit';
  process.env.RAZORPAY_TEST_KEY_SECRET = SECRET;
  process.env.RAZORPAY_TEST_WEBHOOK_SECRET = 'unit-webhook-secret';
  if (skip) return;
  await clearDb();
  await getDb().doc(COMPANY).set({ name: 'Spark Co', planTier: 'FREE', ownerEmail: 'owner@example.com' });
});

async function call(handler, body, { uid = 'owner1', order, now = NOW } = {}) {
  const out = {};
  const res = { setHeader() {}, writeHead(code) { out.status = code; }, end(chunk) { out.json = JSON.parse(chunk); } };
  const req = { method: 'POST', headers: { 'content-type': 'application/json', authorization: `Bearer ${uid}` }, body };
  const fetchImpl = async () => ({ ok: true, json: async () => order });
  await handler(req, res, { db: getDb(), auth, fetchImpl, now: () => Date.parse(now) });
  return out;
}

const planOrder = (tier, patch) => ({
  id: 'order_1', amount: PRICE[tier], amount_paid: 0, status: 'attempted', currency: 'INR', notes: { company_id: 'c1', plan_tier: tier, owner_uid: 'owner1' }, ...patch,
});

function verify(tier, { paymentId = 'pay_1', orderPatch, bodyPatch, ...opts } = {}) {
  const signature = crypto.createHmac('sha256', SECRET).update(`order_1|${paymentId}`).digest('hex');
  const body = { razorpay_order_id: 'order_1', razorpay_payment_id: paymentId, razorpay_signature: signature, environment: 'TEST', ...bodyPatch };
  return call(handleVerifyHttpRequest, body, { order: planOrder(tier, orderPatch), ...opts });
}

const activated = (tier, validUntil) => ({ status: 200, json: { verified: true, plan: { tier, valid_until: validUntil } } });
const company = async () => (await getDb().doc(COMPANY).get()).data();
const setPlan = (planTier, until) => getDb().doc(COMPANY).update({ planTier, planValidUntil: new Date(until) });
const paymentIds = async () => (await getDb().collection(`${COMPANY}/payment_transactions`).get()).docs.map((d) => d.id);

test('verify: first payment saves the plan, payment and audit log, and clears the pending entry', { skip }, async () => {
  await getDb().doc(`${COMPANY}/payment_transactions/UNMATCHED_pay_1`).set({ status: 'PENDING_VERIFICATION' });
  assert.deepStrictEqual(await verify('STARTER'), activated('STARTER', '2027-02-15T06:00:00.000Z'));

  const saved = await company();
  assert.strictEqual(saved.planTier, 'STARTER');
  assert.strictEqual(saved.planValidUntil.toDate().toISOString(), '2027-02-15T06:00:00.000Z');
  assert.ok(saved.updatedAt);

  assert.deepStrictEqual(await paymentIds(), ['PLAN_pay_1']);
  const { createdAt, updatedAt, planValidUntil, razorpaySignature, ...payment } = (await getDb().doc(`${COMPANY}/payment_transactions/PLAN_pay_1`).get()).data();
  assert.ok(createdAt && updatedAt && planValidUntil && razorpaySignature);
  assert.deepStrictEqual(payment, {
    userId: 'owner1', companyId: 'c1', purpose: 'PLAN_UPGRADE', referenceId: 'STARTER',
    description: 'SalarySaathi Starter Plan (₹199 a month)', amountInr: 199, amountPaise: 19900, currency: 'INR',
    environment: 'TEST', status: 'SUCCESS', razorpayPaymentId: 'pay_1', razorpayOrderId: 'order_1', verificationStatus: 'VERIFIED',
  });

  const logs = (await getDb().collection(`${COMPANY}/audit_logs`).get()).docs.map((d) => d.data());
  assert.strictEqual(logs.length, 1);
  assert.ok(logs[0].createdAt);
  delete logs[0].createdAt;
  assert.deepStrictEqual(logs[0], {
    userId: 'owner1', companyId: 'c1', entityType: 'RAZORPAY', entityId: 'pay_1', action: 'RAZORPAY_PLAN_UPGRADE',
    summary: 'Upgraded plan to Starter (₹199) via Razorpay TEST (pay_1)', actorEmail: 'owner@example.com',
  });

  // The app's normal notify call works for the server-written payment.
  const notice = await handleNotifyRequest({
    body: { ownerUid: 'owner1', companyId: 'c1', kind: 'payment_transactions', docId: 'PLAN_pay_1', created: true },
    actorUid: 'owner1', db: getDb(), messaging: { send: async () => 'id' },
  });
  assert.strictEqual(notice.created, 1);
});

test('verify: a repeated call returns the first end date and clears a late pending entry', { skip }, async () => {
  const first = await verify('STARTER');
  await getDb().doc(`${COMPANY}/payment_transactions/UNMATCHED_pay_1`).set({ status: 'PENDING_VERIFICATION' });
  assert.deepStrictEqual(await verify('STARTER', { now: '2027-01-20T06:00:00.000Z' }), first);
  assert.strictEqual((await company()).planValidUntil.toDate().toISOString(), first.json.plan.valid_until);
  assert.deepStrictEqual(await paymentIds(), ['PLAN_pay_1']);
  assert.strictEqual((await getDb().collection(`${COMPANY}/audit_logs`).get()).size, 1);

  // Still the first answer after a later payment moved the end date.
  await verify('STARTER', { paymentId: 'pay_2' });
  assert.deepStrictEqual(await verify('STARTER'), first);
});

test('verify: parallel calls for one payment extend the plan once', { skip }, async () => {
  const results = await Promise.all([verify('STARTER'), verify('STARTER'), verify('STARTER')]);
  for (const r of results) assert.deepStrictEqual(r, activated('STARTER', '2027-02-15T06:00:00.000Z'));
});

test('verify: an owner-made entry with the same id does not block activation', { skip }, async () => {
  await getDb().doc(`${COMPANY}/payment_transactions/PLAN_pay_1`).set({ purpose: 'SALARY_PAYOUT', status: 'SUCCESS' });
  assert.deepStrictEqual(await verify('STARTER'), activated('STARTER', '2027-02-15T06:00:00.000Z'));
});

test('verify: end dates for renewal, expiry, upgrade and month end', { skip }, async () => {
  await setPlan('STARTER', '2027-01-20T06:00:00Z');
  assert.deepStrictEqual(await verify('STARTER', { paymentId: 'pay_early' }), activated('STARTER', '2027-02-20T06:00:00.000Z'));

  await setPlan('STARTER', '2027-01-10T06:00:00Z');
  assert.deepStrictEqual(await verify('STARTER', { paymentId: 'pay_late' }), activated('STARTER', '2027-02-15T06:00:00.000Z'));

  await setPlan('STARTER', '2027-01-20T06:00:00Z');
  assert.deepStrictEqual(await verify('BUSINESS', { paymentId: 'pay_up' }), activated('BUSINESS', '2027-02-15T06:00:00.000Z'));

  // 30 January 20:00 UTC is already 31 January in India.
  await setPlan('FREE', '2026-01-01T00:00:00Z');
  assert.deepStrictEqual(await verify('STARTER', { paymentId: 'pay_jan', now: '2027-01-30T20:00:00Z' }), activated('STARTER', '2027-02-27T20:00:00.000Z'));
});

test('verify: rejects a wrong price, another owner and a Starter order during Business', { skip }, async () => {
  for (const orderPatch of [{ amount: 100 }, { currency: 'USD' }, { notes: { company_id: 'c1', plan_tier: 'ENTERPRISE' } }]) {
    assert.strictEqual((await verify('STARTER', { orderPatch })).status, 400);
  }
  // owner2 has a company with the same id, so only the payer in the order stops a reused payment.
  const twin = getDb().doc('users/owner2/companies/c1');
  await twin.set({ planTier: 'FREE' });
  assert.strictEqual((await verify('STARTER', { uid: 'owner2' })).status, 403);
  assert.strictEqual((await verify('STARTER', { orderPatch: { notes: { company_id: 'c1', plan_tier: 'STARTER' } } })).status, 403);
  assert.strictEqual((await twin.get()).get('planTier'), 'FREE');
  assert.strictEqual((await company()).planTier, 'FREE');

  await setPlan('BUSINESS', '2027-01-20T06:00:00Z');
  assert.strictEqual((await verify('STARTER')).status, 409);
  assert.strictEqual((await company()).planTier, 'BUSINESS');
  assert.deepStrictEqual(await paymentIds(), []);
});

test('verify: plan details in the request body are ignored', { skip }, async () => {
  const bodyPatch = { amount: 49900, notes: { company_id: 'c2', plan_tier: 'BUSINESS' }, plan_tier: 'BUSINESS' };
  assert.deepStrictEqual(await verify('STARTER', { bodyPatch }), activated('STARTER', '2027-02-15T06:00:00.000Z'));
  const salary = await verify('STARTER', { bodyPatch, paymentId: 'pay_2', orderPatch: { notes: { company_id: 'c1', payroll_id: 'p1' } } });
  assert.deepStrictEqual(salary, { status: 200, json: { verified: true } });
  assert.deepStrictEqual(await paymentIds(), ['PLAN_pay_1']);
});

test('verify: the standalone server route activates a plan', { skip }, async (t) => {
  const realFetch = globalThis.fetch;
  t.mock.method(globalThis, 'fetch', async (url) => {
    assert.strictEqual(url, 'https://api.razorpay.com/v1/orders/order_1');
    return { ok: true, json: async () => planOrder('STARTER') };
  });
  const server = createWebhookServer({ db: getDb(), auth, messaging: {} });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  try {
    const signature = crypto.createHmac('sha256', SECRET).update('order_1|pay_1').digest('hex');
    const res = await realFetch(`http://127.0.0.1:${server.address().port}/api/razorpay/verify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner1' },
      body: JSON.stringify({ razorpay_order_id: 'order_1', razorpay_payment_id: 'pay_1', razorpay_signature: signature, environment: 'TEST' }),
    });
    assert.strictEqual(res.status, 200);
    assert.strictEqual((await res.json()).plan.tier, 'STARTER');
    assert.strictEqual((await company()).planTier, 'STARTER');

    const raw = JSON.stringify(paidEvent(planOrder('STARTER'), 'pay_2'));
    const hook = await realFetch(`http://127.0.0.1:${server.address().port}/api/razorpay/webhook`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Razorpay-Signature': crypto.createHmac('sha256', 'unit-webhook-secret').update(raw).digest('hex') },
      body: raw,
    });
    assert.deepStrictEqual(await hook.json(), { ok: true, result: 'activated' });
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test('orders: Starter is refused only while Business is active', { skip }, async () => {
  const body = { amount: 19900, currency: 'INR', receipt: 'plan_c1', environment: 'TEST', notes: { company_id: 'c1', plan_tier: 'STARTER' } };
  const status = async (patch) => (await call(handleOrderHttpRequest, { ...body, ...patch }, { order: { id: 'order_1' } })).status;
  await setPlan('BUSINESS', Date.now() + 60_000);
  assert.strictEqual(await status(), 409);
  assert.strictEqual(await status({ amount: 49900, notes: { company_id: 'c1', plan_tier: 'BUSINESS' } }), 200);
  assert.strictEqual(await status({ amount: 50000, notes: { company_id: 'c1', payroll_id: 'p1' } }), 200);
  await setPlan('BUSINESS', Date.now() - 60_000);
  assert.strictEqual(await status(), 200);
});

const paidEvent = (order, paymentId = 'pay_1') => ({
  entity: 'event', event: 'order.paid', contains: ['payment', 'order'],
  payload: { payment: { entity: { id: paymentId, order_id: order.id, status: 'captured', amount: order.amount } }, order: { entity: { ...order, status: 'paid' } } },
});
const salaryOrder = { id: 'order_1', amount: 1234550, currency: 'INR', notes: { company_id: 'c1', payroll_id: 'p1', owner_uid: 'owner1' } };

/** Like Vercel: the request is already read, and only 'data' and 'end' listeners get the body again. */
function replayedRequest(raw) {
  const req = Readable.from([]);
  req.destroy();
  const on = req.on.bind(req);
  req.on = (name, listener) => {
    if (name === 'data') listener(raw);
    else if (name === 'end') process.nextTick(listener);
    else on(name, listener);
    return req;
  };
  return req;
}

async function webhook(event, { secret = 'unit-webhook-secret', tamper = '', now = NOW, replayed = false } = {}) {
  const raw = JSON.stringify(event, null, 1); // spaces: only the raw bytes match the signature
  const req = replayed ? replayedRequest(Buffer.from(raw + tamper)) : Readable.from([Buffer.from(raw + tamper)]);
  req.method = 'POST';
  req.headers = { 'x-razorpay-signature': crypto.createHmac('sha256', secret).update(raw).digest('hex') };
  const out = {};
  const res = { setHeader() {}, writeHead(code) { out.status = code; }, end(chunk) { out.json = JSON.parse(chunk); } };
  await handleWebhookHttpRequest(req, res, { db: getDb(), messaging: { send: async () => 'id' }, now: () => Date.parse(now) });
  return out;
}
const entry = async (id) => (await getDb().doc(`${COMPANY}/payment_transactions/${id}`).get()).data();
const notices = async () => (await getDb().collection('users/owner1/notifications').get()).docs.map((d) => d.get('type'));

test('webhook: a paid plan starts without the app, once, with one notice', { skip }, async () => {
  const event = paidEvent(planOrder('STARTER'));
  assert.deepStrictEqual(await webhook(event), { status: 200, json: { ok: true, result: 'activated' } });
  assert.strictEqual((await company()).planTier, 'STARTER');
  assert.strictEqual((await entry('PLAN_pay_1')).environment, 'TEST');

  // Razorpay can send an event again, and the app can check the same payment later.
  assert.strictEqual((await webhook(event, { now: '2027-01-20T06:00:00.000Z' })).status, 200);
  assert.deepStrictEqual(await verify('STARTER'), activated('STARTER', '2027-02-15T06:00:00.000Z'));
  assert.deepStrictEqual(await paymentIds(), ['PLAN_pay_1']);
  assert.deepStrictEqual(await notices(), ['PLAN_UPGRADED']);
});

test('webhook: works when Vercel has already read the body', { skip }, async () => {
  assert.deepStrictEqual((await webhook(paidEvent(planOrder('STARTER')), { replayed: true })).json, { ok: true, result: 'activated' });
});

test('webhook: the app and the webhook at the same time extend the plan once', { skip }, async () => {
  const [hook, app] = await Promise.all([webhook(paidEvent(planOrder('STARTER'))), verify('STARTER')]);
  assert.strictEqual(hook.status, 200);
  assert.deepStrictEqual(app, activated('STARTER', '2027-02-15T06:00:00.000Z'));
  assert.deepStrictEqual(await paymentIds(), ['PLAN_pay_1']);
});

test('webhook: a paid plan that cannot start is kept for a check', { skip }, async () => {
  await setPlan('BUSINESS', '2027-01-20T06:00:00Z');
  const event = paidEvent(planOrder('STARTER'));
  assert.deepStrictEqual((await webhook(event)).json, { ok: true, result: 'recorded' });
  await webhook(event);
  assert.strictEqual((await company()).planTier, 'BUSINESS');
  assert.deepStrictEqual(await paymentIds(), ['UNMATCHED_pay_1']);
  const saved = await entry('UNMATCHED_pay_1');
  assert.deepStrictEqual([saved.status, saved.purpose, saved.amountInr], ['PENDING_VERIFICATION', 'PLAN_UPGRADE', 199]);
  assert.deepStrictEqual(await notices(), ['PAYMENT_UNMATCHED']);

  // After Business ends, 'Check again' in the app starts the plan with the saved signature.
  assert.deepStrictEqual(
    await verify('STARTER', { now: '2027-01-21T06:00:00.000Z', bodyPatch: { razorpay_signature: saved.razorpaySignature } }),
    activated('STARTER', '2027-02-21T06:00:00.000Z'),
  );
});

test('webhook: the owner gets a notice when the app saved a plan payment that cannot start', { skip }, async () => {
  await setPlan('BUSINESS', '2027-01-20T06:00:00Z');
  await getDb().doc(`${COMPANY}/payment_transactions/UNMATCHED_pay_1`).set({
    purpose: 'PLAN_UPGRADE', status: 'PENDING_VERIFICATION', razorpayPaymentId: 'pay_1', verificationStatus: 'VERIFYING',
  });
  await webhook(paidEvent(planOrder('STARTER')));
  await webhook(paidEvent(planOrder('STARTER')));
  assert.strictEqual((await entry('UNMATCHED_pay_1')).verificationStatus, 'VERIFYING');
  assert.deepStrictEqual(await notices(), ['PAYMENT_UNMATCHED']);
});

test('webhook: a salary payment is saved once and never replaces the app entry', { skip }, async () => {
  await webhook(paidEvent(salaryOrder));
  await webhook(paidEvent(salaryOrder));
  const saved = await entry('UNMATCHED_pay_1');
  assert.deepStrictEqual(
    [saved.status, saved.verificationStatus, saved.purpose, saved.referenceId, saved.amountPaise],
    ['PENDING_VERIFICATION', 'VERIFIED', 'SALARY_PAYOUT', 'p1', 1234550],
  );

  const ref = (id) => getDb().doc(`${COMPANY}/payment_transactions/${id}`);
  // Already paid in the app: no second entry.
  await ref('SALARY_p1').set({ purpose: 'SALARY_PAYOUT', status: 'SUCCESS', razorpayPaymentId: 'pay_2' });
  await webhook(paidEvent(salaryOrder, 'pay_2'));
  assert.deepStrictEqual(await paymentIds(), ['SALARY_p1', 'UNMATCHED_pay_1']);
  // The app could not check the payment: now it is verified. A changed salary stays with the owner.
  for (const [id, before, after] of [['pay_3', 'VERIFICATION_ERROR', 'VERIFIED'], ['pay_4', 'UNMATCHED', 'UNMATCHED']]) {
    await ref(`UNMATCHED_${id}`).set({ purpose: 'SALARY_PAYOUT', status: 'PENDING_VERIFICATION', razorpayPaymentId: id, verificationStatus: before });
    await webhook(paidEvent(salaryOrder, id));
    assert.strictEqual((await entry(`UNMATCHED_${id}`)).verificationStatus, after);
  }
  assert.deepStrictEqual(await notices(), []);
});

test('webhook: refuses a wrong signature and ignores other events and orders', { skip }, async () => {
  const event = paidEvent(planOrder('STARTER'));
  assert.strictEqual((await webhook(event, { secret: SECRET })).status, 401);
  assert.strictEqual((await webhook(event, { tamper: ' ' })).status, 401);
  for (const other of [{ ...event, event: 'payment.failed' }, paidEvent(planOrder('STARTER', { notes: [] })), paidEvent(planOrder('STARTER', { notes: { company_id: 'c1', plan_tier: 'STARTER' } }))]) {
    assert.deepStrictEqual(await webhook(other), { status: 200, json: { ok: true, result: 'ignored' } });
  }
  // The business was deleted: there is nowhere to save it, so a new delivery would not help.
  assert.strictEqual((await webhook(paidEvent(planOrder('STARTER', { notes: { company_id: 'gone', plan_tier: 'STARTER', owner_uid: 'owner1' } })))).status, 200);
  assert.deepStrictEqual(await paymentIds(), []);
  assert.strictEqual((await company()).planTier, 'FREE');
  delete process.env.RAZORPAY_TEST_WEBHOOK_SECRET;
  assert.strictEqual((await webhook(event)).status, 503);
});
