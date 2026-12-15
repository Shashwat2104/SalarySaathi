'use strict';

const { initFirebaseAdmin } = require('../../src/firebaseAdmin');
const { handleVerifyHttpRequest } = require('../../src/razorpay');
const { sendJson } = require('../../src/webhookHandler');

module.exports = async function razorpayVerifyHandler(req, res) {
  let adminServices;
  try {
    adminServices = initFirebaseAdmin(); // reuses the existing app on warm starts
  } catch (err) {
    console.error('[vercel/razorpay] Firebase Admin initialization failed:', err && err.message ? err.message : err);
    return sendJson(res, 503, { ok: false, error: 'Payment service is not configured' });
  }
  return handleVerifyHttpRequest(req, res, adminServices);
};
