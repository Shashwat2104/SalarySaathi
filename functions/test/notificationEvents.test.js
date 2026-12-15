'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { buildEvents, sanitizeKey, money, periodLabel, dateLabel } = require('../src/notificationEvents');

const base = { ownerUid: 'owner1', companyId: 'c1', docId: 'd1', eventId: 'ev1' };
const emp = { employeeName: 'Ravi Kumar', staffUid: 'staff1' };
const one = (args) => {
  const evs = buildEvents({ ...base, ...args });
  assert.strictEqual(evs.length, 1, `expected 1 event, got ${JSON.stringify(evs)}`);
  return evs[0];
};
const none = (args) => assert.deepStrictEqual(buildEvents({ ...base, ...args }), []);

test('money and period formatting', () => {
  assert.strictEqual(money(10000), '₹10,000');
  assert.strictEqual(money(150000.456), '₹1,50,000.46');
  assert.strictEqual(periodLabel('2026-11'), 'November 2026');
  assert.strictEqual(dateLabel('2026-12-15'), '15 Dec 2026');
  assert.strictEqual(dateLabel('2026-01-05'), '5 Jan 2026');
  assert.strictEqual(dateLabel('bad'), 'bad');
});

test('expenses', () => {
  let e = one({ kind: 'expenses', before: null, after: { ...emp, status: 'PENDING_MANAGER', amount: 10000 } });
  assert.strictEqual(e.type, 'EXPENSE_SUBMITTED');
  assert.deepStrictEqual(e.recipients, ['OWNER', 'MANAGERS']);
  assert.strictEqual(e.route, 'expenses');
  assert.match(e.body, /Ravi Kumar/);
  assert.match(e.body, /₹10,000/);
  assert.strictEqual(e.dedupeKey, 'EXPENSE_SUBMITTED_d1');

  e = one({ kind: 'expenses', before: { ...emp, status: 'PENDING_MANAGER' }, after: { ...emp, status: 'PENDING_OWNER', amount: 5 } });
  assert.strictEqual(e.type, 'EXPENSE_FORWARDED');
  assert.deepStrictEqual(e.recipients, ['OWNER']);
  assert.strictEqual(e.dedupeKey, 'EXPENSE_FORWARDED_d1_ev1');

  for (const from of ['PENDING_MANAGER', 'PENDING_OWNER']) {
    e = one({ kind: 'expenses', before: { ...emp, status: from }, after: { ...emp, status: 'APPROVED', amount: 5 } });
    assert.strictEqual(e.type, 'EXPENSE_APPROVED');
    assert.deepStrictEqual(e.recipients, ['STAFF']);
    assert.strictEqual(e.staffUid, 'staff1');
  }

  e = one({ kind: 'expenses', before: { ...emp, status: 'PENDING_OWNER' }, after: { ...emp, status: 'REJECTED', amount: 5, rejectionReason: 'No bill' } });
  assert.strictEqual(e.type, 'EXPENSE_REJECTED');
  assert.match(e.body, /No bill/);

  none({ kind: 'expenses', before: null, after: { ...emp, status: 'APPROVED' } });
  none({ kind: 'expenses', before: { ...emp, status: 'PENDING_OWNER', amount: 1 }, after: { ...emp, status: 'PENDING_OWNER', amount: 2 } });
});

test('advances', () => {
  let e = one({ kind: 'advances', before: null, after: { ...emp, status: 'PENDING_OWNER', requestedAmount: 5000, amount: 5000 } });
  assert.strictEqual(e.type, 'ADVANCE_REQUESTED');
  assert.deepStrictEqual(e.recipients, ['OWNER']);
  assert.strictEqual(e.route, 'advances');

  e = one({ kind: 'advances', before: null, after: { ...emp, status: 'ACTIVE', amount: 3000 } });
  assert.strictEqual(e.type, 'ADVANCE_RECORDED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);

  e = one({ kind: 'advances', before: { ...emp, status: 'PENDING_OWNER' }, after: { ...emp, status: 'ACTIVE', amount: 4000, requestedAmount: 5000 } });
  assert.strictEqual(e.type, 'ADVANCE_APPROVED');
  assert.match(e.body, /₹4,000/);
  assert.match(e.body, /requested ₹5,000/);
  e = one({ kind: 'advances', before: { ...emp, status: 'PENDING_OWNER' }, after: { ...emp, status: 'ACTIVE', amount: 5000, requestedAmount: 5000 } });
  assert.doesNotMatch(e.body, /requested/);

  e = one({ kind: 'advances', before: { ...emp, status: 'PENDING_OWNER' }, after: { ...emp, status: 'REJECTED', requestedAmount: 5000 } });
  assert.strictEqual(e.type, 'ADVANCE_REJECTED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);
  assert.doesNotMatch(e.body, /Reason/);
  e = one({ kind: 'advances', before: { ...emp, status: 'PENDING_OWNER' }, after: { ...emp, status: 'REJECTED', requestedAmount: 5000, rejectionReason: 'Too high' } });
  assert.strictEqual(e.body, 'Ravi Kumar, your advance request of ₹5,000 was rejected. Reason: Too high');

  none({ kind: 'advances', before: { ...emp, status: 'ACTIVE', amount: 1 }, after: { ...emp, status: 'ACTIVE', amount: 2 } });
});

test('attendance', () => {
  let e = one({ kind: 'attendance', before: null, after: { ...emp, approvalStatus: 'PENDING_APPROVAL', date: '2026-12-01' } });
  assert.strictEqual(e.type, 'ATTENDANCE_SUBMITTED');
  assert.deepStrictEqual(e.recipients, ['OWNER', 'MANAGERS']);
  assert.match(e.body, /1 Dec 2026/);
  assert.strictEqual(e.route, 'attendance');

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'REJECTED' }, after: { ...emp, approvalStatus: 'PENDING_APPROVAL', date: '2026-12-01' } });
  assert.strictEqual(e.type, 'ATTENDANCE_SUBMITTED');
  assert.strictEqual(e.dedupeKey, 'ATTENDANCE_SUBMITTED_d1_ev1');

  // PENDING_APPROVAL -> APPROVED gives only ATTENDANCE_APPROVED, even when status also changes.
  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'PENDING_APPROVAL', status: 'PRESENT' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'HALF_DAY' } });
  assert.strictEqual(e.type, 'ATTENDANCE_APPROVED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'PENDING_APPROVAL' }, after: { ...emp, approvalStatus: 'REJECTED', date: '2026-12-01' } });
  assert.strictEqual(e.type, 'ATTENDANCE_REJECTED');
  assert.strictEqual(e.body, 'Ravi Kumar, your attendance for 1 Dec 2026 was rejected.');
  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'PENDING_APPROVAL' }, after: { ...emp, approvalStatus: 'REJECTED', date: '2026-12-01', rejectionReason: 'Not at site' } });
  assert.strictEqual(e.body, 'Ravi Kumar, your attendance for 1 Dec 2026 was rejected. Reason: Not at site');

  // Owner/manager marks attendance directly.
  e = one({ kind: 'attendance', before: null, after: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', date: '2026-12-15' } });
  assert.strictEqual(e.type, 'ATTENDANCE_MARKED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);
  assert.strictEqual(e.staffUid, 'staff1');
  assert.strictEqual(e.route, 'attendance');
  assert.strictEqual(e.body, 'Ravi Kumar, your attendance for 15 Dec 2026 was marked Present.');
  assert.strictEqual(e.dedupeKey, 'ATTENDANCE_MARKED_d1');

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'UNPAID_LEAVE', date: '2026-12-15' } });
  assert.strictEqual(e.type, 'ATTENDANCE_MARKED');
  assert.strictEqual(e.body, 'Ravi Kumar, your attendance for 15 Dec 2026 was marked Unpaid leave.');
  assert.strictEqual(e.dedupeKey, 'ATTENDANCE_MARKED_d1_ev1');

  // Owner overrides a rejected record.
  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'REJECTED', status: 'PRESENT' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'WEEKLY_OFF', date: '2026-12-15' } });
  assert.strictEqual(e.type, 'ATTENDANCE_MARKED');
  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'REJECTED', status: 'PRESENT' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', date: '2026-12-15' } });
  assert.strictEqual(e.body, 'Ravi Kumar, your attendance for 15 Dec 2026 was marked Present.');

  // Range entry: the audit log event covers it, so no per-day events.
  none({ kind: 'attendance', before: null, after: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', rangeAuditId: 'log1' } });
  none({ kind: 'attendance', before: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', rangeAuditId: 'log1' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'ABSENT', rangeAuditId: 'log2' } });
  none({ kind: 'attendance', before: { ...emp, approvalStatus: 'REJECTED', status: 'PRESENT' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'ABSENT', rangeAuditId: 'log2' } });
  // A later single edit of a range-entered record still notifies.
  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', rangeAuditId: 'log1' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'ABSENT', rangeAuditId: 'log1' } });
  assert.strictEqual(e.type, 'ATTENDANCE_MARKED');

  const marked = { ...emp, approvalStatus: 'APPROVED', status: 'PRESENT', date: '2026-12-15' };
  none({ kind: 'attendance', before: marked, after: { ...marked, notes: 'Late', overtimeHours: 2 } });
  none({ kind: 'attendance', before: { ...emp, approvalStatus: 'APPROVED' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'ABSENT' } }); // partial before (webhook)
});

test('payroll_records', () => {
  const rec = { ...emp, periodKey: '2026-11', netPayable: 25000, paymentStatus: 'PENDING' };
  let e = one({ kind: 'payroll_records', before: null, after: rec });
  assert.strictEqual(e.type, 'SALARY_GENERATED');
  assert.strictEqual(e.periodKey, '2026-11');
  assert.match(e.body, /November 2026/);
  assert.match(e.body, /₹25,000/);
  assert.strictEqual(e.route, 'payroll');

  e = one({ kind: 'payroll_records', before: rec, after: { ...rec, paymentStatus: 'APPROVED' } });
  assert.strictEqual(e.type, 'SALARY_APPROVED');
  assert.strictEqual(e.periodKey, '2026-11');

  e = one({ kind: 'payroll_records', before: { ...rec, paymentStatus: 'APPROVED' }, after: rec });
  assert.strictEqual(e.type, 'SALARY_REOPENED');

  e = one({ kind: 'payroll_records', before: { ...rec, paymentStatus: 'APPROVED' }, after: { ...rec, paymentStatus: 'REVERSED', adjustmentReason: 'Wrong days' } });
  assert.strictEqual(e.type, 'SALARY_REVERSED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);
  assert.strictEqual(e.route, 'payroll');
  assert.strictEqual(e.periodKey, '2026-11');
  assert.strictEqual(e.body, 'Ravi Kumar, your salary for November 2026 was reversed. Reason: Wrong days');

  e = one({ kind: 'payroll_records', before: { ...rec, paymentStatus: 'APPROVED' }, after: { ...rec, paymentStatus: 'PAID', paymentDate: '2026-12-05' } });
  assert.strictEqual(e.type, 'SALARY_PAID');
  assert.match(e.body, /₹25,000/);
  assert.match(e.body, /2026-12-05/);

  e = one({ kind: 'payroll_records', before: rec, after: { ...rec, netPayable: 26000 } });
  assert.strictEqual(e.type, 'SALARY_MODIFIED');
  assert.match(e.body, /₹25,000 to ₹26,000/);

  none({ kind: 'payroll_records', before: rec, after: { ...rec } });
  none({ kind: 'payroll_records', before: { ...rec, paymentStatus: 'APPROVED' }, after: { ...rec, paymentStatus: 'APPROVED', netPayable: 1 } });
});

test('payroll_adjustments', () => {
  const e = one({ kind: 'payroll_adjustments', before: null, after: { ...emp, amount: -1500, reason: 'Overpaid', sourcePeriodKey: '2026-10' } });
  assert.strictEqual(e.type, 'SALARY_CORRECTION');
  assert.deepStrictEqual(e.recipients, ['STAFF']);
  assert.match(e.body, /-₹1,500/);
  assert.match(e.body, /Overpaid/);
  assert.strictEqual(e.periodKey, '2026-10');
  assert.strictEqual(e.route, 'payroll');
});

test('join_requests', () => {
  const req = { requesterUid: 'req1', requesterName: 'Asha', assignedRole: 'STAFF', status: 'PENDING' };
  let e = one({ kind: 'join_requests', docId: 'req1', before: null, after: req });
  assert.strictEqual(e.type, 'JOIN_REQUEST_SUBMITTED');
  assert.deepStrictEqual(e.recipients, ['OWNER']);
  assert.strictEqual(e.route, 'staff');
  assert.strictEqual(e.body, 'Asha asked to join {company} as staff.');
  assert.strictEqual(e.requesterUid, 'req1');
  // Resubmit deletes and re-creates the same doc id, so the key must change per event.
  assert.strictEqual(e.dedupeKey, 'JOIN_REQUEST_SUBMITTED_req1_ev1');
  // Delete + re-create on the same day reuses the key, so the owner gets one notice per day.
  const t1 = one({ kind: 'join_requests', docId: 'req1', before: null, after: req, eventId: 'a', eventTime: '2026-12-15T08:00:00Z' });
  const t2 = one({ kind: 'join_requests', docId: 'req1', before: null, after: req, eventId: 'b', eventTime: '2026-12-15T20:00:00Z' });
  const t3 = one({ kind: 'join_requests', docId: 'req1', before: null, after: req, eventId: 'c', eventTime: '2026-12-16T08:00:00Z' });
  assert.strictEqual(t1.dedupeKey, 'JOIN_REQUEST_SUBMITTED_req1_2026-12-15');
  assert.strictEqual(t2.dedupeKey, t1.dedupeKey);
  assert.notStrictEqual(t3.dedupeKey, t1.dedupeKey);

  e = one({ kind: 'join_requests', docId: 'req1', before: { ...req, status: 'REJECTED' }, after: req });
  assert.strictEqual(e.type, 'JOIN_REQUEST_SUBMITTED');

  e = one({ kind: 'join_requests', docId: 'req1', before: req, after: { ...req, status: 'APPROVED', assignedRole: 'MANAGER' } });
  assert.strictEqual(e.type, 'JOIN_REQUEST_APPROVED');
  assert.deepStrictEqual(e.recipients, ['REQUESTER']);
  assert.strictEqual(e.route, 'home');
  assert.strictEqual(e.body, 'You joined {company} as manager.');
  assert.strictEqual(e.staffUid, null);

  e = one({ kind: 'join_requests', docId: 'req1', before: req, after: { ...req, status: 'REJECTED' } });
  assert.strictEqual(e.type, 'JOIN_REQUEST_REJECTED');
  assert.deepStrictEqual(e.recipients, ['REQUESTER']);
  assert.strictEqual(e.body, 'Your request to join {company} was declined.');

  none({ kind: 'join_requests', docId: 'req1', before: req, after: { ...req, note: 'hi' } });
  none({ kind: 'join_requests', docId: 'req1', before: req, after: null }); // cancelled
});

test('audit_logs', () => {
  const e = one({ kind: 'audit_logs', before: null, after: { action: 'BULK_ATTENDANCE_RANGE', entityId: 'emp9', summary: 'Owner set Ravi Kumar attendance 2026-12-01 to 2026-12-05' } });
  assert.strictEqual(e.type, 'ATTENDANCE_BULK_UPDATED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);
  assert.strictEqual(e.staffEmployeeId, 'emp9');
  assert.strictEqual(e.entityId, 'emp9');
  assert.match(e.body, /Ravi Kumar/);
  assert.strictEqual(e.route, 'attendance');
  none({ kind: 'audit_logs', before: null, after: { action: 'OTHER', entityId: 'emp9' } });
});

test('deletes produce no events', () => {
  for (const kind of ['expenses', 'advances', 'attendance', 'payroll_records', 'payroll_adjustments', 'audit_logs', 'join_requests']) {
    none({ kind, before: { ...emp, status: 'PENDING_MANAGER' }, after: null });
  }
});

test('dedupe keys are stable for the same eventId and differ across eventIds', () => {
  const args = { kind: 'expenses', before: { ...emp, status: 'PENDING_MANAGER' }, after: { ...emp, status: 'PENDING_OWNER' } };
  const a = buildEvents({ ...base, ...args })[0].dedupeKey;
  const b = buildEvents({ ...base, ...args })[0].dedupeKey;
  const c = buildEvents({ ...base, ...args, eventId: 'ev2' })[0].dedupeKey;
  assert.strictEqual(a, b);
  assert.notStrictEqual(a, c);
});

test('sanitizeKey', () => {
  assert.strictEqual(sanitizeKey('A/b c.d_e-f'), 'A_b_c_d_e-f');
  const long = sanitizeKey('X'.repeat(300));
  assert.strictEqual(long.length, 140);
  assert.match(long, /^[A-Za-z0-9_-]+$/);
  assert.notStrictEqual(long, sanitizeKey('X'.repeat(299) + 'Y'));
});
