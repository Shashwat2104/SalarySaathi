'use strict';

const { initializeApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { setGlobalOptions } = require('firebase-functions/v2');
const {
  onDocumentWrittenWithAuthContext,
  onDocumentCreatedWithAuthContext,
  onDocumentCreated,
} = require('firebase-functions/v2/firestore');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const logger = require('firebase-functions/logger');

const { DB_ID } = require('./src/config');
const { buildEvents } = require('./src/notificationEvents');
const { deliverInApp } = require('./src/inAppDelivery');
const { sendPush } = require('./src/pushDelivery');
const { runSelfieCleanup } = require('./src/selfieCleanup');
const { runReminders } = require('./src/reminders');

// Region must match the Firestore database location, or Firestore triggers fail to deploy.
setGlobalOptions({ region: process.env.FUNCTIONS_REGION || 'asia-southeast1' });

const app = initializeApp();
const db = getFirestore(app, DB_ID);

const COMPANY_PATH = 'users/{ownerUid}/companies/{companyId}';

function handler(kind) {
  return async (event) => {
    const { ownerUid, companyId, docId } = event.params;
    const before = event.data && event.data.before ? (event.data.before.exists ? event.data.before.data() : null) : null;
    const afterSnap = event.data && event.data.after ? event.data.after : event.data;
    const after = afterSnap && afterSnap.exists ? afterSnap.data() : null;
    const actorUid = event.authId;
    const events = buildEvents({ kind, ownerUid, companyId, docId, before, after, eventId: event.id, eventTime: event.time, actorUid });
    if (events.length === 0) return;
    const counts = await deliverInApp({ db, ownerUid, companyId, events, actorUid });
    logger.info('In-app notifications delivered', { kind, ownerUid, companyId, docId, eventId: event.id, ...counts });
  };
}

const opts = (kind) => ({ document: `${COMPANY_PATH}/${kind}/{docId}`, database: DB_ID, retry: true });

exports.notifyExpenses = onDocumentWrittenWithAuthContext(opts('expenses'), handler('expenses'));
exports.notifyAdvances = onDocumentWrittenWithAuthContext(opts('advances'), handler('advances'));
exports.notifyAttendance = onDocumentWrittenWithAuthContext(opts('attendance'), handler('attendance'));
exports.notifyPayrollRecords = onDocumentWrittenWithAuthContext(opts('payroll_records'), handler('payroll_records'));
exports.notifyPayrollAdjustments = onDocumentCreatedWithAuthContext(opts('payroll_adjustments'), handler('payroll_adjustments'));
exports.notifyJoinRequests = onDocumentWrittenWithAuthContext(opts('join_requests'), handler('join_requests'));
exports.notifyAuditLogs = onDocumentCreatedWithAuthContext(opts('audit_logs'), handler('audit_logs'));

exports.notifyAdvanceTransactions = onDocumentCreatedWithAuthContext(opts('advance_transactions'), handler('advance_transactions'));
// shortcut: only the first payroll run of a month notifies managers here; the webhook path covers later runs.
exports.notifyPayrollPeriods = onDocumentCreatedWithAuthContext(opts('payroll_periods'), handler('payroll_periods'));
exports.notifyWhatsAppLogs = onDocumentWrittenWithAuthContext(opts('whatsapp_logs'), handler('whatsapp_logs'));
exports.notifyEmployees = onDocumentWrittenWithAuthContext(opts('employees'), handler('employees'));
exports.notifyPaymentTransactions = onDocumentCreatedWithAuthContext(opts('payment_transactions'), handler('payment_transactions'));
exports.notifyMemberships = onDocumentWrittenWithAuthContext(
  { document: 'users/{docId}/memberships/{companyId}', database: DB_ID, retry: true },
  async (event) => {
    const after = event.data && event.data.after && event.data.after.exists ? event.data.after.data() : null;
    if (!after || !after.ownerUid) return;
    await handler('memberships')({ ...event, params: { ...event.params, ownerUid: after.ownerUid } });
  },
);

exports.sendNotificationPush = onDocumentCreated(
  { document: 'users/{uid}/notifications/{notificationId}', database: DB_ID, retry: true },
  async (event) => {
    const { uid, notificationId } = event.params;
    await sendPush({ db, messaging: getMessaging(app), uid, notificationId });
  },
);

exports.cleanupAttendanceSelfies = onSchedule(
  { schedule: 'every day 02:30', timeZone: 'Asia/Kolkata', retryCount: 3 },
  async () => {
    await runSelfieCleanup({ db });
  },
);

exports.sendDailyReminders = onSchedule(
  { schedule: 'every day 11:00', timeZone: 'Asia/Kolkata', timeoutSeconds: 540, retryCount: 3 },
  async () => {
    await runReminders({ db }); // sendNotificationPush sends the push for each created notification
  },
);
