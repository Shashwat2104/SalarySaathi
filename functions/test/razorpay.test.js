'use strict';

const test = require('node:test');
const assert = require('node:assert');
const crypto = require('node:crypto');
const { handleOrderHttpRequest, handleVerifyHttpRequest } = require('../src/razorpay');

const SECRET = 'unit-test-secret';
const auth = { async verifyIdToken(t) { if (t === 'tok-owner') return { uid: 'owner1' }; throw new Error('bad'); } };
const db = { doc: (path) => ({ get: async () => ({ exists: path === 'users/owner1/companies/c1', get: () => undefined }) }) };

test.beforeEach(() => {
  process.env.RAZORPAY_TEST_KEY_ID = 'rzp_test_unit';
  process.env.RAZORPAY_TEST_KEY_SECRET = SECRET;
});

async function call(handler, body, { token = 'tok-owner', fetchImpl } = {}) {
  const out = {};
  const res = { setHeader() {}, writeHead(code) { out.status = code; }, end(chunk) { out.json = JSON.parse(chunk); } };
  const headers = { 'content-type': 'application/json' };
  if (token) headers.authorization = `Bearer ${token}`;
  await handler({ method: 'POST', headers, body }, res, { db, auth, fetchImpl });
  return out;
}

const order = { amount: 19900, currency: 'INR', receipt: 'plan_c1', environment: 'TEST', notes: { company_id: 'c1', plan_tier: 'STARTER', extra: 'x' } };

test('orders: creates a Razorpay order for the company owner', async () => {
  let sent;
  const fetchImpl = async (url, init) => {
    sent = { url, init };
    return { ok: true, json: async () => ({ id: 'order_1', amount: 19900, currency: 'INR' }) };
  };
  const out = await call(handleOrderHttpRequest, order, { fetchImpl });
  assert.deepStrictEqual(out, { status: 200, json: { order_id: 'order_1', amount: 19900, currency: 'INR' } });
  assert.strictEqual(sent.url, 'https://api.razorpay.com/v1/orders');
  assert.strictEqual(sent.init.headers.Authorization, `Basic ${Buffer.from(`rzp_test_unit:${SECRET}`).toString('base64')}`);
  assert.deepStrictEqual(JSON.parse(sent.init.body).notes, { company_id: 'c1', plan_tier: 'STARTER', owner_uid: 'owner1' });
});

test('orders: rejects bad callers and bad input before it calls Razorpay', async () => {
  const fetchImpl = async () => assert.fail('Razorpay must not be called');
  const status = async (patch, opts) => (await call(handleOrderHttpRequest, { ...order, ...patch }, { fetchImpl, ...opts })).status;
  assert.strictEqual(await status({}, { token: null }), 401);
  assert.strictEqual(await status({}, { token: 'forged' }), 401);
  assert.strictEqual(await status({ notes: { company_id: 'other' } }), 403);
  assert.strictEqual(await status({ notes: { company_id: '../x' } }), 400);
  assert.strictEqual(await status({ amount: 100 }), 400);
  assert.strictEqual(await status({ amount: 49900 }), 400);
  for (const tier of ['FREE', 'ENTERPRISE', 'constructor', '', ['STARTER']]) {
    assert.strictEqual(await status({ notes: { company_id: 'c1', plan_tier: tier } }), 400);
  }
  for (const amount of [99, 100.5, '49900', -1, 1_000_000_001]) assert.strictEqual(await status({ amount }), 400);
  assert.strictEqual(await status({ currency: 'USD' }), 400);
  assert.strictEqual(await status({ receipt: 'r'.repeat(41) }), 400);
  assert.strictEqual(await status({ environment: 'LIVE' }), 503);
  process.env.RAZORPAY_TEST_KEY_ID = 'rzp_live_wrong';
  assert.strictEqual(await status({}), 503);
});

test('orders: a salary order keeps its own amount', async () => {
  const fetchImpl = async () => ({ ok: true, json: async () => ({ id: 'order_2', amount: 1234500, currency: 'INR' }) });
  const body = { ...order, amount: 1234500, notes: { company_id: 'c1', payroll_id: 'p1' } };
  assert.strictEqual((await call(handleOrderHttpRequest, body, { fetchImpl })).status, 200);
});

test('orders: a Razorpay error or timeout becomes 502', async () => {
  const rejected = await call(handleOrderHttpRequest, order, {
    fetchImpl: async () => ({ ok: false, json: async () => ({ error: { description: 'Authentication failed' } }) }),
  });
  assert.deepStrictEqual(rejected, { status: 502, json: { ok: false, error: 'Razorpay rejected the order: Authentication failed' } });
  assert.strictEqual((await call(handleOrderHttpRequest, order, { fetchImpl: async () => { throw new Error('timeout'); } })).status, 502);
});

test('verify: accepts only the signature of this order and payment', async () => {
  const signature = crypto.createHmac('sha256', SECRET).update('order_1|pay_1').digest('hex');
  const body = { razorpay_order_id: 'order_1', razorpay_payment_id: 'pay_1', razorpay_signature: signature, environment: 'TEST' };
  let url;
  const fetchImpl = async (u) => { url = u; return { ok: true, json: async () => ({ id: 'order_1', amount: 1234500, currency: 'INR', notes: { company_id: 'c1', payroll_id: 'p1' } }) }; };
  assert.deepStrictEqual(await call(handleVerifyHttpRequest, body, { fetchImpl }), { status: 200, json: { verified: true } });
  assert.strictEqual(url, 'https://api.razorpay.com/v1/orders/order_1');
  // Razorpay is not reachable: the payment stays verified, but no plan is granted.
  assert.deepStrictEqual(await call(handleVerifyHttpRequest, body, { fetchImpl: async () => { throw new Error('timeout'); } }), { status: 200, json: { verified: true } });
  for (const patch of [{ razorpay_payment_id: 'pay_2' }, { razorpay_signature: '0'.repeat(64) }, { razorpay_signature: 'short' }]) {
    assert.deepStrictEqual((await call(handleVerifyHttpRequest, { ...body, ...patch }, { fetchImpl: async () => assert.fail('Razorpay must not be called') })).json, { verified: false });
  }
  assert.strictEqual((await call(handleVerifyHttpRequest, { ...body, razorpay_signature: '' })).status, 400);
  assert.strictEqual((await call(handleVerifyHttpRequest, { ...body, environment: 'LIVE' })).status, 503);
  assert.strictEqual((await call(handleVerifyHttpRequest, body, { token: null })).status, 401);
});
