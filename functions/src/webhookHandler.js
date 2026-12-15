'use strict';

const http = require('node:http');
const { buildEvents } = require('./notificationEvents');
const { deliverInApp } = require('./inAppDelivery');
const { sendPush } = require('./pushDelivery');

const ALLOWED_KINDS = new Set([
  'expenses',
  'advances',
  'attendance',
  'payroll_records',
  'payroll_adjustments',
  'audit_logs',
  'join_requests',
  'advance_transactions',
  'payroll_periods',
  'whatsapp_logs',
  'employees',
  'memberships',
  'payment_transactions',
]);

const OWNER_ONLY_KINDS = new Set([
  'payroll_records',
  'payroll_adjustments',
  'audit_logs',
  'advance_transactions',
  'payroll_periods',
  'whatsapp_logs',
  'employees',
  'memberships',
  'payment_transactions',
]);

const VALID_ID = /^[A-Za-z0-9_.-]{1,128}$/;

const ALLOWED_BEFORE_STATUS = {
  expenses: new Set(['PENDING_MANAGER', 'PENDING_OWNER', 'APPROVED', 'REJECTED', 'REIMBURSED']),
  advances: new Set(['PENDING_OWNER', 'ACTIVE', 'SETTLED', 'REJECTED']),
  attendance: new Set(['PENDING_APPROVAL', 'APPROVED', 'REJECTED']),
  payroll_records: new Set(['PENDING', 'APPROVED', 'PAID', 'REVERSED']),
  join_requests: new Set(['PENDING', 'APPROVED', 'REJECTED']),
};

const ATTENDANCE_STATUSES = new Set(['PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'WEEKLY_OFF', 'HOLIDAY']);

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function validateId(value, field) {
  if (typeof value !== 'string' || !VALID_ID.test(value) || value === '.' || value === '..') {
    throw new HttpError(400, `Invalid ${field}`);
  }
  return value;
}

/**
 * Reconstructs minimal, validated `before` transition context while trusting only
 * the authoritative `after` document read directly from Firestore.
 */
function buildValidatedBefore({ kind, created, beforeStatus, beforeNetPayable, beforeAttendanceStatus, beforeRangeAuditId, beforeOvertimeHours, beforePay, after }) {
  if (created) return null;
  if (kind === 'payroll_adjustments' || kind === 'audit_logs') return null;

  // Owner-only kinds below: the owner says what changed, the server still re-reads the result.
  if (kind === 'payroll_periods') return {};
  if (kind === 'whatsapp_logs') return { attemptCount: Number(after.attemptCount) - 1 };
  if (kind === 'memberships') return { status: 'APPROVED' };
  if (kind === 'employees') {
    if (beforePay == null || typeof beforePay !== 'object' || Array.isArray(beforePay)) {
      throw new HttpError(400, 'Invalid beforePay');
    }
    return beforePay; // only compared with the stored fields, never shown or stored
  }

  const allowed = ALLOWED_BEFORE_STATUS[kind];
  if (beforeStatus != null) {
    if (typeof beforeStatus !== 'string' || !allowed || !allowed.has(beforeStatus)) {
      throw new HttpError(400, 'Invalid beforeStatus');
    }
  }

  switch (kind) {
    case 'expenses':
      return beforeStatus ? { status: beforeStatus } : null;
    case 'advances':
      return beforeStatus ? { status: beforeStatus } : null;
    case 'attendance': {
      if (!beforeStatus) return null;
      // Optional prior day status and range id: without them an owner correction or an override of a
      // range-entered record looks unchanged. Trusted because ATTENDANCE_MARKED is owner-only.
      if (beforeAttendanceStatus != null && !ATTENDANCE_STATUSES.has(beforeAttendanceStatus)) {
        throw new HttpError(400, 'Invalid beforeAttendanceStatus');
      }
      if (beforeRangeAuditId != null && (typeof beforeRangeAuditId !== 'string' || !VALID_ID.test(beforeRangeAuditId))) {
        throw new HttpError(400, 'Invalid beforeRangeAuditId');
      }
      const prev = { approvalStatus: beforeStatus };
      if (beforeAttendanceStatus != null) prev.status = beforeAttendanceStatus;
      if (beforeRangeAuditId != null) prev.rangeAuditId = beforeRangeAuditId;
      if (Number.isFinite(beforeOvertimeHours)) prev.overtimeHours = beforeOvertimeHours;
      return prev;
    }
    case 'join_requests':
      return beforeStatus ? { status: beforeStatus } : null;
    case 'payroll_records': {
      const prev = { paymentStatus: beforeStatus || after.paymentStatus };
      if (typeof beforeNetPayable === 'number' && Number.isFinite(beforeNetPayable) && beforeNetPayable >= 0) {
        prev.netPayable = beforeNetPayable;
      } else if (after && typeof after.netPayable === 'number') {
        prev.netPayable = after.netPayable;
      }
      return prev;
    }
    default:
      return null;
  }
}

/**
 * Enforces role-based permissions matching firestore.rules so a staff member cannot
 * spoof approval/rejection or payroll notifications for other users.
 */
async function assertActorAuthorizedForEvents({ events, isOwner, isManager, actorUid, docId, after, companyRef }) {
  if (isOwner) return;
  for (const ev of events) {
    switch (ev.type) {
      case 'EXPENSE_SUBMITTED':
      case 'ADVANCE_REQUESTED':
      case 'ATTENDANCE_SUBMITTED':
        if (after.staffUid && after.staffUid !== actorUid && after.submittedByUid !== actorUid) {
          throw new HttpError(403, 'Not authorized to submit notification for another employee');
        }
        break;
      case 'EXPENSE_FORWARDED':
      case 'EXPENSE_REJECTED':
      case 'ATTENDANCE_APPROVED':
      case 'ATTENDANCE_REJECTED':
        if (!isManager) {
          throw new HttpError(403, 'Only owner or manager can trigger review notifications');
        }
        if (after.staffUid === actorUid || after.submittedByUid === actorUid) {
          throw new HttpError(403, 'Self-review notifications are not permitted');
        }
        break;
      case 'JOIN_REQUEST_SUBMITTED':
        // The requester is not a member yet; the request doc id is their uid.
        if (docId !== actorUid || (after.requesterUid && after.requesterUid !== actorUid)) {
          throw new HttpError(403, 'Not authorized to submit a join request for another user');
        }
        break;
      case 'SALARY_READY_TO_PAY':
      case 'SALARY_APPROVED': {
        // Mirrors firestore.rules: a manager approves drafts of employees assigned to them, never their own.
        if (!isManager || after.approvedByUid !== actorUid || after.staffUid === actorUid || !after.employeeId) {
          throw new HttpError(403, 'Only company owner can trigger this notification');
        }
        const emp = await companyRef.collection('employees').doc(String(after.employeeId)).get();
        const empManagers = emp.exists && Array.isArray(emp.get('managerUids')) ? emp.get('managerUids') : [];
        if (!empManagers.includes(actorUid) || emp.get('staffUid') === actorUid) {
          throw new HttpError(403, 'Only company owner can trigger this notification');
        }
        break;
      }
      default:
        // Owner-only events: EXPENSE_APPROVED, ADVANCE_APPROVED, ADVANCE_REJECTED, ADVANCE_RECORDED,
        // other SALARY_*, ATTENDANCE_MARKED (rules let only the owner write APPROVED attendance directly),
        // ATTENDANCE_BULK_UPDATED, JOIN_REQUEST_APPROVED/REJECTED
        throw new HttpError(403, 'Only company owner can trigger this notification');
    }
  }
}

/**
 * A cancelled join request is deleted, so there is no document to re-read. The owner's own "submitted"
 * notice is the proof and the text source: one cancel notice per submitted notice, none without one.
 */
async function buildJoinCancelEvents({ db, ownerUid, companyId, actorUid }) {
  const snap = await db.collection(`users/${ownerUid}/notifications`)
    .where('type', '==', 'JOIN_REQUEST_SUBMITTED')
    .where('companyId', '==', companyId)
    .where('entityId', '==', actorUid)
    .get();
  const created = (d) => (d.get('createdAt') ? d.get('createdAt').toMillis() : 0);
  const last = snap.docs.sort((a, b) => created(b) - created(a))[0];
  if (!last) return [];
  return [{
    type: 'JOIN_REQUEST_CANCELLED',
    recipients: ['OWNER'],
    title: 'Join request cancelled',
    body: last.get('body').replace(' asked to join ', ' cancelled the request to join '),
    route: 'home',
    entityId: actorUid,
    dedupeKey: last.id.replace('JOIN_REQUEST_SUBMITTED', 'JOIN_REQUEST_CANCELLED'),
  }];
}

function defaultEventId({ kind, after, beforeStatus }) {
  const stateToken = after.status || after.approvalStatus || after.paymentStatus || after.action || 'event';
  const netToken = kind === 'payroll_records' && typeof after.netPayable === 'number'
    ? `_${Math.round(after.netPayable * 100)}`
    : '';
  return `${beforeStatus || 'create'}_to_${stateToken}${netToken}`;
}

/**
 * Dedupe identity comes from the re-read document, never from the client: every app write sets
 * updatedAt to the server time, so a replay of the same write maps to the same key and a new write
 * to a new one. Falls back to createdAt (create-only docs such as audit_logs), then to the state.
 * eventTime is always the server clock: the rules accept any past updatedAt on a join request, so a
 * client-chosen day would let a requester re-create the request and flood the owner.
 */
function serverEventIdentity({ kind, after, beforeStatus }) {
  const eventTime = new Date().toISOString();
  const ts = [after.updatedAt, after.createdAt].find((t) => t && typeof t.toMillis === 'function');
  if (!ts) {
    return { eventId: defaultEventId({ kind, after, beforeStatus }), eventTime };
  }
  const stateToken = after.status || after.approvalStatus || after.paymentStatus || after.action || 'event';
  return { eventId: `${stateToken}_${ts.toMillis()}`, eventTime };
}

/**
 * Core handler for POST /api/notify.
 * Reads the authoritative Firestore document, verifies membership & role, writes in-app
 * notifications idempotently, and dispatches FCM push messages immediately.
 */
async function handleNotifyRequest({ body, actorUid, db, messaging }) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new HttpError(400, 'Request body must be a JSON object');
  }
  const ownerUid = validateId(body.ownerUid, 'ownerUid');
  const companyId = validateId(body.companyId, 'companyId');
  const docId = validateId(body.docId, 'docId');
  const kind = body.kind;
  if (typeof kind !== 'string' || !ALLOWED_KINDS.has(kind)) {
    throw new HttpError(400, 'Invalid kind');
  }
  const created = body.created === true;

  const companyRef = db.doc(`users/${ownerUid}/companies/${companyId}`);
  const companySnap = await companyRef.get();
  if (!companySnap.exists) {
    throw new HttpError(404, 'Company not found');
  }
  const company = companySnap.data() || {};
  const isOwner = actorUid === ownerUid;
  const memberUids = Array.isArray(company.memberUids) ? company.memberUids : [];
  const managerUids = Array.isArray(company.managerUids) ? company.managerUids : [];
  const isMember = memberUids.includes(actorUid);
  const isManager = managerUids.includes(actorUid);

  // A join requester is not a member yet: they may only notify about their own request (doc id = their uid).
  const isSelfJoinRequest = kind === 'join_requests' && docId === actorUid;
  if (!isOwner && !isMember && !isSelfJoinRequest) {
    throw new HttpError(403, 'Forbidden');
  }
  // Managers may reach payroll_records only for SALARY_APPROVED, checked per event below.
  if (OWNER_ONLY_KINDS.has(kind) && !isOwner && !(kind === 'payroll_records' && isManager)) {
    throw new HttpError(403, 'Owner role required');
  }

  // Membership docs live under the member, not the company.
  const docRef = kind === 'memberships'
    ? db.doc(`users/${docId}/memberships/${companyId}`)
    : companyRef.collection(kind).doc(docId);
  const docSnap = await docRef.get();
  if (!docSnap.exists && isSelfJoinRequest && !isMember && body.cancelled === true) {
    const events = await buildJoinCancelEvents({ db, ownerUid, companyId, actorUid });
    return deliverAndPush({ db, messaging, ownerUid, companyId, events, actorUid });
  }
  if (!docSnap.exists || (kind === 'memberships' && docSnap.get('ownerUid') !== ownerUid)) {
    throw new HttpError(404, 'Document not found');
  }
  const after = docSnap.data() || {};

  // Only the owner approves or rejects join requests, so anyone else can only produce the submit event.
  const before = kind === 'join_requests' && !isOwner ? null : buildValidatedBefore({
    kind,
    created,
    beforeStatus: body.beforeStatus,
    beforeNetPayable: body.beforeNetPayable,
    beforeAttendanceStatus: body.beforeAttendanceStatus,
    beforeRangeAuditId: body.beforeRangeAuditId,
    beforeOvertimeHours: body.beforeOvertimeHours,
    beforePay: body.beforePay,
    after,
  });
  // Any client-supplied eventId is ignored.
  const { eventId, eventTime } = serverEventIdentity({ kind, after, beforeStatus: body.beforeStatus });

  const events = buildEvents({ kind, ownerUid, companyId, docId, before, after, eventId, eventTime, actorUid });
  if (events.length === 0) {
    return { ok: true, created: 0, duplicates: 0, pushesSent: 0 };
  }

  await assertActorAuthorizedForEvents({ events, isOwner, isManager, actorUid, docId, after, companyRef });
  // A new request on the same day needs its own notice after the owner decided the earlier one, or after one
  // cancel. Only the owner can create the decision notices, so a requester still cannot flood the owner.
  for (const ev of events.filter((e) => e.type === 'JOIN_REQUEST_SUBMITTED')) {
    const decided = (await db.collection(`users/${actorUid}/notifications`)
      .where('type', 'in', ['JOIN_REQUEST_REJECTED', 'MEMBER_REMOVED']).get()).docs
      .filter((d) => d.get('companyId') === companyId && d.get('ownerUid') === ownerUid).length;
    if (decided > 0) ev.dedupeKey += `_after${decided}`;
    const cancelKey = ev.dedupeKey.replace('JOIN_REQUEST_SUBMITTED', 'JOIN_REQUEST_CANCELLED');
    if ((await db.doc(`users/${ownerUid}/notifications/${cancelKey}`).get()).exists) ev.dedupeKey += '_2';
  }
  return deliverAndPush({ db, messaging, ownerUid, companyId, events, actorUid });
}

/** Writes the in-app notices, then sends a push for each new one. */
async function deliverAndPush({ db, messaging, ownerUid, companyId, events, actorUid }) {
  const createdDocs = [];
  const counts = await deliverInApp({
    db,
    ownerUid,
    companyId,
    events,
    actorUid,
    onCreated: (item) => createdDocs.push(item),
  });

  let pushesSent = 0;
  for (const item of createdDocs) {
    try {
      const pushResult = await sendPush({
        db,
        messaging,
        uid: item.uid,
        notificationId: item.notificationId,
        maxAttempts: 2,
      });
      pushesSent += pushResult.sent || 0;
    } catch (_retryableErr) {
      // One quick inline retry for transient FCM errors so the webhook never crashes.
      try {
        const retryResult = await sendPush({
          db,
          messaging,
          uid: item.uid,
          notificationId: item.notificationId,
          maxAttempts: 2,
        });
        pushesSent += retryResult.sent || 0;
      } catch (_finalErr) {
        // sendPush already persisted FAILED status on the notification document.
      }
    }
  }

  return {
    ok: true,
    created: counts.created,
    duplicates: counts.duplicates,
    pushesSent,
  };
}

function sendJson(res, status, payload, { headOnly = false } = {}) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
  });
  res.end(headOnly ? undefined : body);
}

function readJsonBody(req, maxBodyBytes) {
  if (req.body !== undefined) {
    if (Buffer.isBuffer(req.body)) {
      if (req.body.length > maxBodyBytes) {
        return Promise.reject(new HttpError(413, 'Payload too large'));
      }
      try {
        const raw = req.body.toString('utf8');
        return Promise.resolve(raw ? JSON.parse(raw) : {});
      } catch (_err) {
        return Promise.reject(new HttpError(400, 'Malformed JSON body'));
      }
    }
    if (typeof req.body === 'string') {
      if (Buffer.byteLength(req.body, 'utf8') > maxBodyBytes) {
        return Promise.reject(new HttpError(413, 'Payload too large'));
      }
      try {
        return Promise.resolve(req.body ? JSON.parse(req.body) : {});
      } catch (_err) {
        return Promise.reject(new HttpError(400, 'Malformed JSON body'));
      }
    }
    if (typeof req.body === 'object' && req.body !== null) {
      let serializedSize = 0;
      try {
        serializedSize = Buffer.byteLength(JSON.stringify(req.body), 'utf8');
      } catch (_err) {
        return Promise.reject(new HttpError(400, 'Malformed JSON body'));
      }
      if (serializedSize > maxBodyBytes) {
        return Promise.reject(new HttpError(413, 'Payload too large'));
      }
      return Promise.resolve(req.body);
    }
    return Promise.reject(new HttpError(400, 'Request body must be a JSON object'));
  }

  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on('data', (chunk) => {
      total += chunk.length;
      if (total > maxBodyBytes) {
        reject(new HttpError(413, 'Payload too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      try {
        const raw = Buffer.concat(chunks).toString('utf8');
        resolve(raw ? JSON.parse(raw) : {});
      } catch (_err) {
        reject(new HttpError(400, 'Malformed JSON body'));
      }
    });
    req.on('error', () => reject(new HttpError(400, 'Request stream error')));
  });
}

/** Shared POST shell: method, content type, Firebase ID token, JSON body and error mapping. */
async function handleAuthedPost(req, res, { auth, maxBodyBytes = 16 * 1024 }, run) {
  try {
    if (req.method !== 'POST') {
      if (typeof res.setHeader === 'function') {
        res.setHeader('Allow', 'POST');
      }
      return sendJson(res, 405, { ok: false, error: 'Method not allowed' });
    }

    const contentType = String((req.headers && req.headers['content-type']) || '').toLowerCase();
    if (!contentType.startsWith('application/json')) {
      throw new HttpError(415, 'Content-Type must be application/json');
    }
    const authHeader = String((req.headers && req.headers.authorization) || '');
    if (!authHeader.startsWith('Bearer ')) {
      throw new HttpError(401, 'Missing Bearer token');
    }
    const idToken = authHeader.slice(7).trim();
    if (!idToken) {
      throw new HttpError(401, 'Empty Bearer token');
    }

    let decoded;
    try {
      decoded = await auth.verifyIdToken(idToken);
    } catch (_err) {
      throw new HttpError(401, 'Invalid or expired authentication token');
    }

    const body = await readJsonBody(req, maxBodyBytes);
    return sendJson(res, 200, await run(body, decoded.uid));
  } catch (err) {
    if (err instanceof HttpError) {
      return sendJson(res, err.status, { ok: false, error: err.message });
    }
    console.error('[webhook] Unhandled error:', err && err.message ? err.message : err);
    return sendJson(res, 500, { ok: false, error: 'Internal server error' });
  }
}

function handleNotifyHttpRequest(req, res, { db, auth, messaging, maxBodyBytes }) {
  return handleAuthedPost(req, res, { auth, maxBodyBytes }, (body, actorUid) => (
    handleNotifyRequest({ body, actorUid, db, messaging })
  ));
}

async function handleHttpRequest(req, res, { db, auth, messaging, maxBodyBytes = 16 * 1024 }) {
  const urlPath = (req.url || '/').split('?')[0];

  if ((req.method === 'GET' || req.method === 'HEAD') && (urlPath === '/' || urlPath === '/health' || urlPath === '/api/health')) {
    return sendJson(res, 200, { ok: true, service: 'salarysaathi-notifications' }, { headOnly: req.method === 'HEAD' });
  }

  if (urlPath === '/api/notify') {
    return handleNotifyHttpRequest(req, res, { db, auth, messaging, maxBodyBytes });
  }

  // Required here, not at the top: razorpay.js uses the helpers of this module.
  if (urlPath === '/api/razorpay/orders') {
    return require('./razorpay').handleOrderHttpRequest(req, res, { db, auth });
  }
  if (urlPath === '/api/razorpay/verify') {
    return require('./razorpay').handleVerifyHttpRequest(req, res, { db, auth });
  }
  if (urlPath === '/api/razorpay/webhook') {
    return require('./razorpay').handleWebhookHttpRequest(req, res, { db, messaging });
  }

  return sendJson(res, 404, { ok: false, error: 'Not found' });
}

function createWebhookServer({ db, auth, messaging, maxBodyBytes = 16 * 1024 }) {
  return http.createServer((req, res) => handleHttpRequest(req, res, { db, auth, messaging, maxBodyBytes }));
}

module.exports = {
  createWebhookServer,
  handleHttpRequest,
  handleNotifyHttpRequest,
  handleNotifyRequest,
  handleAuthedPost,
  validateId,
  sendJson,
  HttpError,
};
