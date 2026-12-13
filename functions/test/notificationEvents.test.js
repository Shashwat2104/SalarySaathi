'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { buildEvents, sanitizeKey, money, periodLabel } = require('../src/notificationEvents');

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

  none({ kind: 'advances', before: { ...emp, status: 'ACTIVE', amount: 1 }, after: { ...emp, status: 'ACTIVE', amount: 2 } });
});

test('attendance', () => {
  let e = one({ kind: 'attendance', before: null, after: { ...emp, approvalStatus: 'PENDING_APPROVAL', date: '2026-12-01' } });
  assert.strictEqual(e.type, 'ATTENDANCE_SUBMITTED');
  assert.deepStrictEqual(e.recipients, ['OWNER', 'MANAGERS']);
  assert.match(e.body, /2026-12-01/);
  assert.strictEqual(e.route, 'attendance');

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'REJECTED' }, after: { ...emp, approvalStatus: 'PENDING_APPROVAL', date: '2026-12-01' } });
  assert.strictEqual(e.type, 'ATTENDANCE_SUBMITTED');
  assert.strictEqual(e.dedupeKey, 'ATTENDANCE_SUBMITTED_d1_ev1');

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'PENDING_APPROVAL' }, after: { ...emp, approvalStatus: 'APPROVED' } });
  assert.strictEqual(e.type, 'ATTENDANCE_APPROVED');
  assert.deepStrictEqual(e.recipients, ['STAFF']);

  e = one({ kind: 'attendance', before: { ...emp, approvalStatus: 'PENDING_APPROVAL' }, after: { ...emp, approvalStatus: 'REJECTED' } });
  assert.strictEqual(e.type, 'ATTENDANCE_REJECTED');

  none({ kind: 'attendance', before: null, after: { ...emp, approvalStatus: 'APPROVED' } });
  none({ kind: 'attendance', before: { ...emp, approvalStatus: 'APPROVED' }, after: { ...emp, approvalStatus: 'APPROVED', status: 'ABSENT' } });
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
  for (const kind of ['expenses', 'advances', 'attendance', 'payroll_records', 'payroll_adjustments', 'audit_logs']) {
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
