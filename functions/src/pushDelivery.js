'use strict';

const { FieldValue } = require('firebase-admin/firestore');
const logger = require('firebase-functions/logger');

const CHANNEL_ID = 'salarysaathi_events';
const TERMINAL = new Set(['SENT', 'NO_DEVICES', 'FAILED_PERMANENT', 'FAILED']);
const INVALID_TOKEN_CODES = new Set([
  'messaging/registration-token-not-registered',
  'messaging/invalid-registration-token',
  'messaging/invalid-argument',
]);

function buildMessage(token, notificationId, n) {
  const data = {
    notificationId, type: n.type, route: n.route, companyId: n.companyId,
    ownerUid: n.ownerUid, entityId: n.entityId, periodKey: n.periodKey,
  };
  for (const k of Object.keys(data)) data[k] = data[k] == null ? '' : String(data[k]);
  return {
    token,
    notification: { title: n.title || '', body: n.body || '' },
    data,
    android: { priority: 'high', notification: { channelId: CHANNEL_ID } },
  };
}

/**
 * Sends FCM for one in-app notification to every device of the recipient.
 * Throws on transient failure (before maxAttempts) so the platform retries the trigger.
 */
async function sendPush({ db, messaging, uid, notificationId, maxAttempts = 5 }) {
  const ref = db.doc(`users/${uid}/notifications/${notificationId}`);
  const snap = await ref.get();
  if (!snap.exists) return { status: 'MISSING' };
  const n = snap.data();
  const push = n.push || {};
  if (TERMINAL.has(push.status)) return { status: push.status, skipped: true };

  const sentTokens = new Set(Array.isArray(push.sentTokens) ? push.sentTokens : []);
  const attempts = (push.attempts || 0) + 1;

  const devices = await db.collection(`users/${uid}/devices`).get();
  const refsByToken = new Map();
  for (const d of devices.docs) {
    const token = d.get('token');
    if (typeof token !== 'string' || !token) continue;
    if (!refsByToken.has(token)) refsByToken.set(token, []);
    refsByToken.get(token).push(d.ref);
  }

  let permanent = 0;
  const transient = [];
  for (const [token, refs] of refsByToken) {
    if (sentTokens.has(token)) continue;
    try {
      await messaging.send(buildMessage(token, notificationId, n));
      sentTokens.add(token);
    } catch (err) {
      if (INVALID_TOKEN_CODES.has(err && err.code)) {
        permanent++;
        logger.info('Removing invalid FCM token', { uid, deviceIds: refs.map((r) => r.id), code: err.code });
        await Promise.all(refs.map((r) => r.delete()));
      } else {
        transient.push(err);
      }
    }
  }

  let status;
  let lastError = null;
  if (transient.length > 0) {
    lastError = String((transient[0] && (transient[0].code || transient[0].message)) || transient[0]);
    status = attempts < maxAttempts ? 'RETRYING' : 'FAILED';
  } else if (sentTokens.size > 0) {
    status = 'SENT';
  } else if (refsByToken.size === 0) {
    status = 'NO_DEVICES';
  } else {
    status = 'FAILED_PERMANENT';
    lastError = 'All device tokens are invalid';
  }

  await ref.update({
    'push.status': status,
    'push.attempts': attempts,
    'push.sentTokens': [...sentTokens],
    'push.lastError': lastError,
    'push.updatedAt': FieldValue.serverTimestamp(),
  });

  const result = { status, attempts, sent: sentTokens.size, permanent, transient: transient.length };
  if (status === 'RETRYING') {
    logger.warn('Push send failed; will retry', { uid, notificationId, ...result, lastError });
    throw new Error(`Transient push failure for ${notificationId}: ${lastError}`);
  }
  logger.info('Push delivery finished', { uid, notificationId, ...result });
  return result;
}

module.exports = { sendPush, buildMessage };
