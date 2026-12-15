'use strict';

const { initFirebaseAdmin } = require('../../src/firebaseAdmin');
const { handleWebhookHttpRequest } = require('../../src/razorpay');
const { sendJson } = require('../../src/webhookHandler');

module.exports = async function razorpayWebhookHandler(req, res) {
  let adminServices;
  try {
    adminServices = initFirebaseAdmin(); // reuses the existing app on warm starts
  } catch (err) {
    console.error('[vercel/razorpay] Firebase Admin initialization failed:', err && err.message ? err.message : err);
    return sendJson(res, 503, { ok: false, error: 'Payment service is not configured' });
  }
  return handleWebhookHttpRequest(req, res, adminServices);
};

// The signature covers the exact bytes, so Vercel must not parse the body.
module.exports.config = { api: { bodyParser: false } };
