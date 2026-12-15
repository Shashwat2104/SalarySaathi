'use strict';

const logger = require('firebase-functions/logger');
const { deliverInApp } = require('./inAppDelivery');
const { sanitizeKey, periodLabel } = require('./notificationEvents');
const { sendPush } = require('./pushDelivery');

const DAY_MS = 24 * 3600 * 1000;
const IST_OFFSET_MS = 5.5 * 3600 * 1000;
const PAYROLL_REMINDER_FROM_DAY = 3;

// 'YYYY-MM-DD' in Asia/Kolkata (no daylight saving, so a fixed offset is exact).
const istDate = (ms) => new Date(ms + IST_OFFSET_MS).toISOString().slice(0, 10);

const items = (n) => (n === 1 ? '1 item has' : `${n} items have`);

/** Builds today's reminder events for one company. Reads only; selfies are never loaded. */
async function buildReminders({ companyRef, company, now }) {
  const nowMs = now.getTime();
  const today = istDate(nowMs);
  const weekAgo = istDate(nowMs - 7 * DAY_MS);
  const col = (name) => companyRef.collection(name);
  const events = [];
  const add = (type, recipients, title, body, route, keyPart, extra = {}) => events.push({
    type, recipients, title, body, route, entityId: companyRef.id, staffUid: null, ...extra,
    dedupeKey: sanitizeKey(`${type}_${companyRef.id}_${keyPart}`),
  });

  // 1. Staff with no attendance today.
  const recent = (await col('attendance').where('date', '>=', weekAgo).where('date', '<=', today)
    .select('employeeId', 'date', 'status').get()).docs.map((d) => d.data());
  const holidayToday = recent.some((r) => r.date === today && r.status === 'HOLIDAY');
  // shortcut: the app has no weekly-off setting, so Sunday and last week's WEEKLY_OFF weekday count as off;
  // use the real setting when a company can configure one.
  const isSunday = new Date(`${today}T00:00:00Z`).getUTCDay() === 0;
  if (recent.length > 0 && !holidayToday && !isSunday) {
    const skip = new Set(recent
      .filter((r) => r.date === today || (r.date === weekAgo && r.status === 'WEEKLY_OFF'))
      .map((r) => r.employeeId));
    const employees = await col('employees').where('status', '==', 'ACTIVE').get();
    for (const emp of employees.docs) {
      const { name, staffUid, joiningDate, leavingDate } = emp.data();
      // A joining date after the leaving date means the person came back.
      const left = leavingDate && leavingDate < today && !(joiningDate > leavingDate);
      if (!staffUid || skip.has(emp.id) || (joiningDate && joiningDate > today) || left) continue;
      add('ATTENDANCE_REMINDER', ['STAFF'], 'Mark your attendance',
        `${name || 'Employee'}, you have not marked your attendance at {company} today.`, 'attendance',
        `${emp.id}_${today}`, { staffUid, entityId: emp.id });
    }
  }

  // 2. Items waiting for a decision for more than 24 hours.
  const waiting = async (name, field, statuses) => (await col(name).where(field, 'in', statuses)
    .select(field, 'staffUid', 'submittedByUid', 'createdAt', 'updatedAt').get()).docs.map((d) => d.data())
    .filter((d) => {
      const since = d.updatedAt || d.createdAt;
      return since && typeof since.toMillis === 'function' && since.toMillis() < nowMs - DAY_MS;
    });
  const [attendance, expenses, advances, joins] = await Promise.all([
    waiting('attendance', 'approvalStatus', ['PENDING_APPROVAL']),
    waiting('expenses', 'status', ['PENDING_MANAGER', 'PENDING_OWNER']),
    waiting('advances', 'status', ['PENDING_OWNER']),
    waiting('join_requests', 'status', ['PENDING']),
  ]);
  const addPending = (n, recipients, extra) => {
    if (n === 0) return;
    add('APPROVALS_PENDING', recipients, 'Approvals waiting',
      `${items(n)} waited more than a day for your approval at {company}.`, 'home', today, extra);
  };
  addPending(attendance.length + expenses.length + advances.length + joins.length, ['OWNER']);
  // Managers may review attendance only in its first 24 hours, so older attendance waits for the owner.
  const forManagers = expenses.filter((e) => e.status === 'PENDING_MANAGER');
  for (const uid of Array.isArray(company.managerUids) ? company.managerUids : []) {
    // A manager cannot review their own items. 'STAFF' + staffUid addresses this one manager.
    addPending(forManagers.filter((d) => d.staffUid !== uid && d.submittedByUid !== uid).length, ['STAFF'], { staffUid: uid });
  }

  // 3. Last month has attendance but no payroll.
  if (Number(today.slice(8)) >= PAYROLL_REMINDER_FROM_DAY) {
    const periodKey = istDate(Date.parse(`${today.slice(0, 7)}-01T00:00:00Z`) - DAY_MS).slice(0, 7);
    const [worked, period, active] = await Promise.all([
      col('attendance').where('date', '>=', `${periodKey}-01`).where('date', '<=', `${periodKey}-31`).select().limit(1).get(),
      col('payroll_periods').doc(periodKey).get(),
      col('employees').where('status', '==', 'ACTIVE').select('joiningDate').get(),
    ]);
    // One single salary slip also creates the period, so compare the head count.
    const due = active.docs.filter((d) => !d.get('joiningDate') || d.get('joiningDate') <= `${periodKey}-31`).length;
    if (!worked.empty && (period.get('totalEmployees') || 0) < due) {
      add('PAYROLL_REMINDER', ['OWNER'], 'Payroll not generated',
        `Payroll for ${periodLabel(periodKey)} at {company} is not generated for all staff yet.`, 'payroll', periodKey, { periodKey });
    }
  }
  return events;
}

/**
 * Daily reminders for every company. Dedupe keys hold the date or period, so a re-run sends nothing twice.
 * Pass `messaging` only where no Firestore trigger sends the push (the Spark-plan script).
 */
async function runReminders({ db, messaging = null, now = new Date(), dryRun = false }) {
  const stats = { companies: 0, failed: 0, events: {}, created: 0, duplicates: 0, notMember: 0, pushesSent: 0 };
  const companies = await db.collectionGroup('companies').select('managerUids').get();
  for (const snap of companies.docs) {
    const ownerUid = snap.ref.parent.parent.id;
    const companyId = snap.id;
    try {
      const companyRef = db.doc(snap.ref.path);
      const events = await buildReminders({ companyRef, company: snap.data(), now });
      for (const ev of events) stats.events[ev.type] = (stats.events[ev.type] || 0) + 1;
      if (!dryRun) {
        // Duplicates are pushed too: sendPush skips finished ones, so only a push lost in a failed run is sent.
        const pushDocs = [];
        const collect = (item) => pushDocs.push(item);
        const counts = await deliverInApp({ db, ownerUid, companyId, events, onCreated: collect, onDuplicate: collect });
        for (const k of Object.keys(counts)) stats[k] += counts[k];
        for (const item of messaging ? pushDocs : []) {
          const push = () => sendPush({ db, messaging, ...item, maxAttempts: 2 });
          try {
            // One retry for a transient FCM error; sendPush stores the final state on the notification.
            stats.pushesSent += await push().catch(push).then((r) => (r.skipped ? 0 : r.sent || 0));
          } catch (err) {
            logger.error('Reminder push failed', { ...item, error: String(err) });
          }
        }
      }
      stats.companies++;
    } catch (err) {
      stats.failed++;
      logger.error('Reminders failed for company', { ownerUid, companyId, error: String(err) });
    }
  }
  logger.info('Reminders finished', { dryRun, ...stats });
  return stats;
}

module.exports = { runReminders };
