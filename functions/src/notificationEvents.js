'use strict';

const crypto = require('node:crypto');

const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July',
  'August', 'September', 'October', 'November', 'December'];

const inr = new Intl.NumberFormat('en-IN', {
  style: 'currency', currency: 'INR', minimumFractionDigits: 0, maximumFractionDigits: 2,
});

function money(n) {
  return inr.format(Number(n) || 0);
}

function signedMoney(n) {
  const v = Number(n) || 0;
  return (v < 0 ? '-' : '+') + money(Math.abs(v));
}

function periodLabel(periodKey) {
  const m = /^(\d{4})-(\d{2})$/.exec(periodKey || '');
  if (!m || +m[2] < 1 || +m[2] > 12) return periodKey || '';
  return `${MONTHS[+m[2] - 1]} ${m[1]}`;
}

function sanitizeKey(raw) {
  const clean = String(raw).replace(/[^A-Za-z0-9_-]/g, '_');
  if (clean.length <= 140) return clean;
  const hash = crypto.createHash('sha1').update(clean.slice(99)).digest('hex'); // 40 chars
  return `${clean.slice(0, 99)}_${hash}`; // 99 + 1 + 40 = 140
}

function name(doc) {
  return (doc && doc.employeeName) || 'Employee';
}

/**
 * Pure: maps one Firestore write to zero or more notification events.
 */
function buildEvents({ kind, docId, before, after, eventId }) {
  if (!after) return []; // deletes produce no events
  const created = !before;
  const events = [];
  const emp = name(after);

  const add = (type, recipients, title, body, route, extra = {}) => {
    const key = created ? `${type}_${docId}` : `${type}_${docId}_${eventId}`;
    // staffUid / staffEmployeeId are routing hints for deliverInApp; they are not stored.
    events.push({
      type, recipients, title, body, route, entityId: docId, staffUid: after.staffUid || null,
      ...extra, dedupeKey: sanitizeKey(key),
    });
  };

  switch (kind) {
    case 'expenses': {
      const s0 = before && before.status;
      const s1 = after.status;
      const amt = money(after.amount);
      if (created) {
        if (s1 === 'PENDING_MANAGER') {
          add('EXPENSE_SUBMITTED', ['OWNER', 'MANAGERS'], 'Expense submitted',
            `${emp} submitted an expense of ${amt}.`, 'expenses');
        }
        break;
      }
      if (s0 === s1) break;
      if (s0 === 'PENDING_MANAGER' && s1 === 'PENDING_OWNER') {
        add('EXPENSE_FORWARDED', ['OWNER'], 'Expense forwarded',
          `${emp}'s expense of ${amt} was forwarded for your approval.`, 'expenses');
      } else if (s1 === 'APPROVED' && /^PENDING_/.test(s0 || '')) {
        add('EXPENSE_APPROVED', ['STAFF'], 'Expense approved',
          `${emp}, your expense of ${amt} was approved.`, 'expenses');
      } else if (s1 === 'REJECTED') {
        const reason = after.rejectionReason ? ` Reason: ${after.rejectionReason}` : '';
        add('EXPENSE_REJECTED', ['STAFF'], 'Expense rejected',
          `${emp}, your expense of ${amt} was rejected.${reason}`, 'expenses');
      }
      break;
    }
    case 'advances': {
      const s0 = before && before.status;
      const s1 = after.status;
      if (created) {
        if (s1 === 'PENDING_OWNER') {
          add('ADVANCE_REQUESTED', ['OWNER'], 'Advance requested',
            `${emp} requested an advance of ${money(after.requestedAmount ?? after.amount)}.`, 'advances');
        } else if (s1 === 'ACTIVE') {
          add('ADVANCE_RECORDED', ['STAFF'], 'Advance recorded',
            `${emp}, an advance of ${money(after.amount)} was recorded for you.`, 'advances');
        }
        break;
      }
      if (s0 !== 'PENDING_OWNER' || s0 === s1) break;
      if (s1 === 'ACTIVE') {
        const req = Number(after.requestedAmount);
        const lower = Number.isFinite(req) && Number(after.amount) < req
          ? ` (requested ${money(req)})` : '';
        add('ADVANCE_APPROVED', ['STAFF'], 'Advance approved',
          `${emp}, your advance of ${money(after.amount)} was approved${lower}.`, 'advances');
      } else if (s1 === 'REJECTED') {
        add('ADVANCE_REJECTED', ['STAFF'], 'Advance rejected',
          `${emp}, your advance request of ${money(after.requestedAmount ?? after.amount)} was rejected.`, 'advances');
      }
      break;
    }
    case 'attendance': {
      const s0 = before && before.approvalStatus;
      const s1 = after.approvalStatus;
      const date = after.date || '';
      if (s1 === 'PENDING_APPROVAL' && (created || s0 === 'REJECTED')) {
        add('ATTENDANCE_SUBMITTED', ['OWNER', 'MANAGERS'], 'Attendance submitted',
          `${emp} submitted attendance for ${date}.`, 'attendance');
      } else if (!created && s0 === 'PENDING_APPROVAL' && s1 === 'APPROVED') {
        add('ATTENDANCE_APPROVED', ['STAFF'], 'Attendance approved',
          `${emp}, your attendance for ${date} was approved.`, 'attendance');
      } else if (!created && s0 === 'PENDING_APPROVAL' && s1 === 'REJECTED') {
        add('ATTENDANCE_REJECTED', ['STAFF'], 'Attendance rejected',
          `${emp}, your attendance for ${date} was rejected.`, 'attendance');
      }
      break;
    }
    case 'payroll_records': {
      const periodKey = after.periodKey;
      const label = periodLabel(periodKey);
      const extra = { periodKey };
      if (created) {
        add('SALARY_GENERATED', ['STAFF'], 'Salary generated',
          `${emp}, your salary for ${label} is ${money(after.netPayable)}.`, 'payroll', extra);
        break;
      }
      const p0 = before.paymentStatus;
      const p1 = after.paymentStatus;
      if (p0 !== p1) {
        if (p1 === 'PAID') {
          add('SALARY_PAID', ['STAFF'], 'Salary paid',
            `${emp}, your salary of ${money(after.netPayable)} for ${label} was paid on ${after.paymentDate || ''}.`,
            'payroll', extra);
        } else if (p0 === 'PENDING' && p1 === 'APPROVED') {
          add('SALARY_APPROVED', ['STAFF'], 'Salary approved',
            `${emp}, your salary for ${label} (${money(after.netPayable)}) was approved.`, 'payroll', extra);
        } else if (p0 === 'APPROVED' && p1 === 'PENDING') {
          add('SALARY_REOPENED', ['STAFF'], 'Salary reopened',
            `${emp}, your salary for ${label} was reopened for changes.`, 'payroll', extra);
        }
      } else if (p1 === 'PENDING' && Number(before.netPayable) !== Number(after.netPayable)) {
        add('SALARY_MODIFIED', ['STAFF'], 'Salary updated',
          `${emp}, your salary for ${label} changed from ${money(before.netPayable)} to ${money(after.netPayable)}.`,
          'payroll', extra);
      }
      break;
    }
    case 'payroll_adjustments': {
      if (!created) break;
      const periodKey = after.periodKey || after.sourcePeriodKey;
      const reason = after.reason ? ` Reason: ${after.reason}` : '';
      const forPeriod = periodKey ? ` for ${periodLabel(periodKey)}` : '';
      add('SALARY_CORRECTION', ['STAFF'], 'Salary correction',
        `${emp}, a salary correction of ${signedMoney(after.amount)} was recorded${forPeriod}.${reason}`,
        'payroll', { periodKey });
      break;
    }
    case 'audit_logs': {
      if (!created || after.action !== 'BULK_ATTENDANCE_RANGE') break;
      // Audit logs carry no employeeName field; the app writes the employee name into `summary`.
      const body = after.employeeName
        ? `${after.employeeName}: ${after.summary || 'attendance was updated.'}`
        : (after.summary || 'Your attendance was updated.');
      add('ATTENDANCE_BULK_UPDATED', ['STAFF'], 'Attendance updated', body, 'attendance',
        { entityId: after.entityId, staffUid: null, staffEmployeeId: after.entityId });
      break;
    }
    default:
      break;
  }
  return events;
}

module.exports = { buildEvents, sanitizeKey, money, periodLabel };
