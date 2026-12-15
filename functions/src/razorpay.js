'use strict';

const crypto = require('node:crypto');
const { handleAuthedPost, validateId, HttpError } = require('./webhookHandler');

const ORDERS_URL = 'https://api.razorpay.com/v1/orders';
const MIN_PAISE = 100;
const MAX_PAISE = 1_000_000_000; // 1 crore rupees
const NOTE_KEYS = ['company_id', 'plan_tier', 'payroll_id'];

/** Only Razorpay test mode is set up on this server. */
function testKeys(environment) {
  if (environment !== 'TEST' && environment !== 'LIVE') throw new HttpError(400, 'Invalid environment');
  const keyId = (process.env.RAZORPAY_TEST_KEY_ID || '').trim();
  const secret = (process.env.RAZORPAY_TEST_KEY_SECRET || '').trim();
  if (environment === 'LIVE' || !keyId.startsWith('rzp_test_') || !secret) {
    throw new HttpError(503, `Razorpay ${environment} mode is not configured`);
  }
  return { keyId, secret };
}

async function createOrder({ body, actorUid, db, fetchImpl = fetch }) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) throw new HttpError(400, 'Request body must be a JSON object');
  const { amount, currency, receipt, environment } = body;
  const notes = body.notes && typeof body.notes === 'object' ? body.notes : {};
  if (!Number.isInteger(amount) || amount < MIN_PAISE || amount > MAX_PAISE) throw new HttpError(400, 'Invalid amount');
  if (currency !== 'INR') throw new HttpError(400, 'Invalid currency');
  if (typeof receipt !== 'string' || !receipt || receipt.length > 40) throw new HttpError(400, 'Invalid receipt');
  const companyId = validateId(notes.company_id, 'company_id');
  const { keyId, secret } = testKeys(environment);

  const company = await db.doc(`users/${actorUid}/companies/${companyId}`).get();
  if (!company.exists) throw new HttpError(403, 'Only the company owner can create a payment');

  const cleanNotes = {};
  for (const k of NOTE_KEYS) {
    if (typeof notes[k] === 'string') cleanNotes[k] = notes[k].slice(0, 256);
  }
  let res;
  let order;
  try {
    res = await fetchImpl(ORDERS_URL, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Basic ${Buffer.from(`${keyId}:${secret}`).toString('base64')}`,
      },
      body: JSON.stringify({ amount, currency, receipt, notes: cleanNotes }),
      signal: AbortSignal.timeout(8_000),
    });
    order = await res.json();
  } catch (_err) {
    throw new HttpError(502, 'Could not reach Razorpay');
  }
  if (!res.ok || !order || typeof order.id !== 'string') {
    const reason = order && order.error && order.error.description;
    throw new HttpError(502, `Razorpay rejected the order${reason ? `: ${String(reason).slice(0, 100)}` : ''}`);
  }
  return { order_id: order.id, amount: order.amount, currency: order.currency };
}

/** Razorpay signs `order_id|payment_id` with the key secret. */
function verifyPayment({ body }) {
  const { razorpay_payment_id: paymentId, razorpay_order_id: orderId, razorpay_signature: signature, environment } = body || {};
  if (![paymentId, orderId, signature].every((v) => typeof v === 'string' && v && v.length <= 256)) {
    throw new HttpError(400, 'Missing payment id, order id or signature');
  }
  const { secret } = testKeys(environment);
  const expected = Buffer.from(crypto.createHmac('sha256', secret).update(`${orderId}|${paymentId}`).digest('hex'));
  const actual = Buffer.from(signature);
  return { verified: actual.length === expected.length && crypto.timingSafeEqual(actual, expected) };
}

const handleOrderHttpRequest = (req, res, { db, auth, fetchImpl }) => (
  handleAuthedPost(req, res, { auth }, (body, actorUid) => createOrder({ body, actorUid, db, fetchImpl }))
);

const handleVerifyHttpRequest = (req, res, { auth }) => (
  handleAuthedPost(req, res, { auth }, (body) => verifyPayment({ body }))
);

module.exports = { handleOrderHttpRequest, handleVerifyHttpRequest };
