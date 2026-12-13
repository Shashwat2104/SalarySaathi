'use strict';

const { initFirebaseAdmin } = require('../src/firebaseAdmin');
const { handleNotifyHttpRequest, sendJson } = require('../src/webhookHandler');

let cachedAdmin = null;

function getAdmin() {
  if (!cachedAdmin) {
    cachedAdmin = initFirebaseAdmin();
  }
  return cachedAdmin;
}

module.exports = async function notifyHandler(req, res) {
  if (req.method !== 'POST') {
    if (typeof res.setHeader === 'function') {
      res.setHeader('Allow', 'POST');
    }
    return sendJson(res, 405, { ok: false, error: 'Method not allowed' });
  }

  let adminServices;
  try {
    adminServices = getAdmin();
  } catch (err) {
    console.error('[vercel/notify] Firebase Admin initialization failed:', err && err.message ? err.message : err);
    return sendJson(res, 503, { ok: false, error: 'Notification service is not configured' });
  }

  return handleNotifyHttpRequest(req, res, adminServices);
};
