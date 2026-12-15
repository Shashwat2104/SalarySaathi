'use strict';

const crypto = require('node:crypto');
const { FieldValue } = require('firebase-admin/firestore');
const { handleAuthedPost, validateId, HttpError } = require('./webhookHandler');

const ORDERS_URL = 'https://api.razorpay.com/v1/orders';
const MIN_PAISE = 100;
const MAX_PAISE = 1_000_000_000; // 1 crore rupees
const NOTE_KEYS = ['company_id', 'plan_tier', 'payroll_id'];
const PLANS = new Map([
  ['STARTER', { label: 'Starter', paise: 19900 }],
  ['BUSINESS', { label: 'Business', paise: 49900 }],
]); // same prices as PlanTier in the app
const IST_OFFSET_MS = 330 * 60 * 1000;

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

/** Calls the Razorpay orders API and returns the order. */
async function requestOrder({ url, init, keyId, secret, fetchImpl }) {
  let res;
  let order;
  try {
    res = await fetchImpl(url, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Basic ${Buffer.from(`${keyId}:${secret}`).toString('base64')}`,
      },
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
  return order;
}

function requirePlan(tier, amount, currency) {
  const plan = PLANS.get(tier);
  if (!plan) throw new HttpError(400, 'Invalid plan');
  if (amount !== plan.paise || currency !== 'INR') throw new HttpError(400, 'Amount does not match the plan price');
  return plan;
}

/** End of the company's active [tier] plan in milliseconds, or 0 when that plan is not active. */
function activeUntil(company, tier, nowMs) {
  const until = company.get('planValidUntil');
  const ms = until && typeof until.toMillis === 'function' ? until.toMillis() : 0;
  return company.get('planTier') === tier && ms > nowMs ? ms : 0;
}

function assertPlanAllowed(company, tier, nowMs) {
  if (tier === 'STARTER' && activeUntil(company, 'BUSINESS', nowMs)) {
    throw new HttpError(409, 'Your Business plan is still active');
  }
}

/** One calendar month later in India time; 31 January becomes the last day of February. */
function addMonth(ms) {
  const d = new Date(ms + IST_OFFSET_MS);
  const day = d.getUTCDate();
  d.setUTCMonth(d.getUTCMonth() + 1);
  if (d.getUTCDate() !== day) d.setUTCDate(0);
  return new Date(d.getTime() - IST_OFFSET_MS);
}

async function createOrder({ body, actorUid, db, fetchImpl = fetch }) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) throw new HttpError(400, 'Request body must be a JSON object');
  const { amount, currency, receipt, environment } = body;
  const notes = body.notes && typeof body.notes === 'object' ? body.notes : {};
  if (!Number.isInteger(amount) || amount < MIN_PAISE || amount > MAX_PAISE) throw new HttpError(400, 'Invalid amount');
  if (currency !== 'INR') throw new HttpError(400, 'Invalid currency');
  if (typeof receipt !== 'string' || !receipt || receipt.length > 40) throw new HttpError(400, 'Invalid receipt');
  const companyId = validateId(notes.company_id, 'company_id');
  if (notes.plan_tier != null) requirePlan(notes.plan_tier, amount, currency);
  const { keyId, secret } = testKeys(environment);

  const company = await db.doc(`users/${actorUid}/companies/${companyId}`).get();
  if (!company.exists) throw new HttpError(403, 'Only the company owner can create a payment');
  assertPlanAllowed(company, notes.plan_tier, Date.now());

  const cleanNotes = {};
  for (const k of NOTE_KEYS) {
    if (typeof notes[k] === 'string') cleanNotes[k] = notes[k].slice(0, 256);
  }
  cleanNotes.owner_uid = actorUid; // another account can have a company with the same id
  const init = { method: 'POST', body: JSON.stringify({ amount, currency, receipt, notes: cleanNotes }) };
  const order = await requestOrder({ url: ORDERS_URL, init, keyId, secret, fetchImpl });
  return { order_id: order.id, amount: order.amount, currency: order.currency };
}

/**
 * Saves the paid plan once per payment and returns its end date. A repeated call returns the first result.
 */
async function activatePlan({ db, actorUid, order, paymentId, orderId, signature, environment, now }) {
  const tier = order.notes.plan_tier;
  const plan = requirePlan(tier, order.amount, order.currency);
  if (order.notes.owner_uid !== actorUid) throw new HttpError(403, 'This payment belongs to another account');
  const companyId = validateId(order.notes.company_id, 'company_id');
  const companyRef = db.doc(`users/${actorUid}/companies/${companyId}`);
  const payments = companyRef.collection('payment_transactions');
  const safeId = paymentId.replace(/[^A-Za-z0-9_]/g, '').slice(0, 100); // same filter as the app's UNMATCHED_ id
  const paymentRef = payments.doc(`PLAN_${safeId}`);

  return db.runTransaction(async (tx) => {
    const [company, payment] = await tx.getAll(companyRef, paymentRef);
    if (!company.exists) throw new HttpError(403, 'Only the company owner can activate a plan');

    // The owner can create a failed or salary entry with this id, so the id alone does not prove activation.
    if (payment.exists && payment.get('purpose') === 'PLAN_UPGRADE' && payment.get('status') === 'SUCCESS') {
      tx.delete(payments.doc(`UNMATCHED_${safeId}`)); // the app may have saved it after a lost reply
      return { tier, valid_until: payment.get('planValidUntil').toDate().toISOString() };
    }

    const nowMs = now();
    // An old Starter order can be paid after Business started; it must not replace the bigger plan.
    assertPlanAllowed(company, tier, nowMs);
    const validUntil = addMonth(activeUntil(company, tier, nowMs) || nowMs);
    const amountInr = plan.paise / 100;
    const timestamps = { createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() };
    tx.update(companyRef, { planTier: tier, planValidUntil: validUntil, updatedAt: FieldValue.serverTimestamp() });
    tx.set(paymentRef, {
      userId: actorUid,
      companyId,
      purpose: 'PLAN_UPGRADE',
      referenceId: tier,
      description: `SalarySaathi ${plan.label} Plan (₹${amountInr} a month)`,
      amountInr,
      amountPaise: plan.paise,
      currency: 'INR',
      environment,
      status: 'SUCCESS',
      razorpayPaymentId: paymentId.slice(0, 120),
      razorpayOrderId: orderId.slice(0, 120),
      razorpaySignature: signature,
      verificationStatus: 'VERIFIED',
      planValidUntil: validUntil, // the answer for a repeated call
      ...timestamps,
    });
    tx.set(companyRef.collection('audit_logs').doc(), {
      userId: actorUid,
      companyId,
      entityType: 'RAZORPAY',
      entityId: paymentId.slice(0, 128),
      action: 'RAZORPAY_PLAN_UPGRADE',
      summary: `Upgraded plan to ${plan.label} (₹${amountInr}) via Razorpay ${environment} (${paymentId})`,
      actorEmail: company.get('ownerEmail') || 'owner@salarysaathi.app',
      createdAt: FieldValue.serverTimestamp(),
    });
    tx.delete(payments.doc(`UNMATCHED_${safeId}`));
    return { tier, valid_until: validUntil.toISOString() };
  });
}

/** Razorpay signs `order_id|payment_id` with the key secret. Plan details come only from the order at Razorpay. */
async function verifyPayment({ body, actorUid, db, fetchImpl = fetch, now = Date.now }) {
  const { razorpay_payment_id: paymentId, razorpay_order_id: orderId, razorpay_signature: signature, environment } = body || {};
  if (![paymentId, orderId, signature].every((v) => typeof v === 'string' && v && v.length <= 256)) {
    throw new HttpError(400, 'Missing payment id, order id or signature');
  }
  const { keyId, secret } = testKeys(environment);
  const expected = Buffer.from(crypto.createHmac('sha256', secret).update(`${orderId}|${paymentId}`).digest('hex'));
  const actual = Buffer.from(signature);
  if (actual.length !== expected.length || !crypto.timingSafeEqual(actual, expected)) return { verified: false };

  let order;
  try {
    order = await requestOrder({ url: `${ORDERS_URL}/${encodeURIComponent(orderId)}`, init: { method: 'GET' }, keyId, secret, fetchImpl });
  } catch (_err) {
    // The signature is valid, so a salary payment must not fail here. A plan buyer gets no plan and can check again.
    return { verified: true };
  }
  if (!order.notes || order.notes.plan_tier == null) return { verified: true };
  // order.status is not checked: an authorised payment that is not captured yet leaves it 'attempted', and the signature already proves authorisation.
  const plan = await activatePlan({ db, actorUid, order, paymentId, orderId, signature, environment, now });
  return { verified: true, plan };
}

const handleOrderHttpRequest = (req, res, { db, auth, fetchImpl }) => (
  handleAuthedPost(req, res, { auth }, (body, actorUid) => createOrder({ body, actorUid, db, fetchImpl }))
);

const handleVerifyHttpRequest = (req, res, { db, auth, fetchImpl, now }) => (
  handleAuthedPost(req, res, { auth }, (body, actorUid) => verifyPayment({ body, actorUid, db, fetchImpl, now }))
);

module.exports = { handleOrderHttpRequest, handleVerifyHttpRequest };
