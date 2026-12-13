'use strict';

const { sendJson } = require('../src/webhookHandler');
const { parseServiceAccountFromEnv } = require('../src/firebaseAdmin');

module.exports = function healthHandler(req, res) {
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    if (typeof res.setHeader === 'function') {
      res.setHeader('Allow', 'GET, HEAD');
    }
    return sendJson(res, 405, { ok: false, error: 'Method not allowed' });
  }

  let firebaseConfigured = false;
  try {
    firebaseConfigured = Boolean(
      parseServiceAccountFromEnv(process.env.FIREBASE_SERVICE_ACCOUNT_JSON)
      || process.env.FIRESTORE_EMULATOR_HOST
    );
  } catch (_err) {
    firebaseConfigured = false;
  }

  return sendJson(
    res,
    200,
    {
      ok: true,
      service: 'salarysaathi-notifications',
      firebaseConfigured,
    },
    { headOnly: req.method === 'HEAD' },
  );
};
