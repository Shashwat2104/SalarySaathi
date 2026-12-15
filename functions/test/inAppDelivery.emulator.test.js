'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { skip, getDb, clearDb } = require('./emulator');
const { buildEvents } = require('../src/notificationEvents');
const { deliverInApp } = require('../src/inAppDelivery');

test('deliverInApp writes per-recipient docs, excludes actor, suppresses duplicates', { skip }, async () => {
  await clearDb();
  const db = getDb();
  await db.doc('users/owner1/companies/c1').set({ name: 'Acme Pvt Ltd', managerUids: ['m1', 'm2', '', 'owner1'], memberUids: ['m1', 'm2'] });

  const events = buildEvents({
    kind: 'expenses', ownerUid: 'owner1', companyId: 'c1', docId: 'exp1', eventId: 'e1', before: null,
    after: { status: 'PENDING_MANAGER', amount: 1200, employeeName: 'Ravi', staffUid: 'm1' },
  });
  const first = await deliverInApp({ db, ownerUid: 'owner1', companyId: 'c1', events, actorUid: 'm1' });
  assert.deepStrictEqual(first, { created: 2, duplicates: 0, notMember: 0 });

  const ownerDoc = await db.doc('users/owner1/notifications/EXPENSE_SUBMITTED_exp1').get();
  assert.ok(ownerDoc.exists);
  const d = ownerDoc.data();
  assert.strictEqual(d.recipientUid, 'owner1');
  assert.strictEqual(d.companyName, 'Acme Pvt Ltd');
  assert.strictEqual(d.type, 'EXPENSE_SUBMITTED');
  assert.strictEqual(d.route, 'expenses');
  assert.strictEqual(d.entityId, 'exp1');
  assert.strictEqual(d.read, false);
  assert.ok(d.createdAt);
  assert.ok(!('periodKey' in d));
  assert.ok(!('staffUid' in d));
  assert.deepStrictEqual(d.push, { status: 'PENDING', attempts: 0, sentTokens: [] });
  assert.ok((await db.doc('users/m2/notifications/EXPENSE_SUBMITTED_exp1').get()).exists);
  assert.ok(!(await db.doc('users/m1/notifications/EXPENSE_SUBMITTED_exp1').get()).exists, 'actor excluded');

  const second = await deliverInApp({ db, ownerUid: 'owner1', companyId: 'c1', events, actorUid: 'm1' });
  assert.deepStrictEqual(second, { created: 0, duplicates: 2, notMember: 0 });
});

test('deliverInApp resolves STAFF via employees doc for bulk attendance audit logs', { skip }, async () => {
  const db = getDb();
  await db.doc('users/owner2/companies/c2').set({ name: 'Beta', managerUids: [], memberUids: ['staff9'] });
  await db.doc('users/owner2/companies/c2/employees/emp9').set({ name: 'Ravi', staffUid: 'staff9' });
  const events = buildEvents({
    kind: 'audit_logs', ownerUid: 'owner2', companyId: 'c2', docId: 'log1', eventId: 'e1', before: null,
    after: { action: 'BULK_ATTENDANCE_RANGE', entityId: 'emp9', summary: 'Owner set Ravi attendance' },
  });
  const res = await deliverInApp({ db, ownerUid: 'owner2', companyId: 'c2', events, actorUid: 'owner2' });
  assert.deepStrictEqual(res, { created: 1, duplicates: 0, notMember: 0 });
  const doc = await db.doc('users/staff9/notifications/ATTENDANCE_BULK_UPDATED_log1').get();
  assert.strictEqual(doc.get('type'), 'ATTENDANCE_BULK_UPDATED');
  assert.strictEqual(doc.get('entityId'), 'emp9');
});

test('deliverInApp stores periodKey for payroll events', { skip }, async () => {
  const db = getDb();
  await db.doc('users/owner3/companies/c3').set({ name: 'Gamma', managerUids: [], memberUids: ['staff3'] });
  const events = buildEvents({
    kind: 'payroll_records', ownerUid: 'owner3', companyId: 'c3', docId: 'pr1', eventId: 'e1', before: null,
    after: { periodKey: '2026-11', netPayable: 30000, employeeName: 'Asha', staffUid: 'staff3', paymentStatus: 'PENDING' },
  });
  await deliverInApp({ db, ownerUid: 'owner3', companyId: 'c3', events, actorUid: undefined });
  const doc = await db.doc('users/staff3/notifications/SALARY_GENERATED_pr1').get();
  assert.strictEqual(doc.get('periodKey'), '2026-11');
});

test('deliverInApp never notifies a user outside the business', { skip }, async () => {
  const db = getDb();
  await db.doc('users/owner4/companies/c4').set({ name: 'Delta', managerUids: ['ex_manager'], memberUids: [] });
  const events = buildEvents({
    kind: 'expenses', ownerUid: 'owner4', companyId: 'c4', docId: 'exp4', eventId: 'e1', before: null,
    after: { status: 'PENDING_MANAGER', amount: 10, employeeName: 'X', staffUid: 'stranger' },
  });
  const res = await deliverInApp({ db, ownerUid: 'owner4', companyId: 'c4', events, actorUid: 'stranger' });
  assert.deepStrictEqual(res, { created: 1, duplicates: 0, notMember: 1 });
  assert.ok((await db.doc('users/owner4/notifications/EXPENSE_SUBMITTED_exp4').get()).exists);
  assert.ok(!(await db.doc('users/ex_manager/notifications/EXPENSE_SUBMITTED_exp4').get()).exists);
});

test('deliverInApp lets a join requester through the member filter only for JOIN_REQUEST_* events', { skip }, async () => {
  const db = getDb();
  await db.doc('users/owner5/companies/c5').set({ name: 'Epsilon', managerUids: [], memberUids: [] });
  const req = { requesterUid: 'req5', requesterName: 'Asha', assignedRole: 'STAFF', status: 'PENDING' };

  const submitted = buildEvents({ kind: 'join_requests', ownerUid: 'owner5', companyId: 'c5', docId: 'req5', eventId: 'e1', before: null, after: req });
  assert.deepStrictEqual(await deliverInApp({ db, ownerUid: 'owner5', companyId: 'c5', events: submitted, actorUid: 'req5' }),
    { created: 1, duplicates: 0, notMember: 0 });
  const ownerDoc = await db.doc('users/owner5/notifications/JOIN_REQUEST_SUBMITTED_req5_c5_e1').get();
  assert.strictEqual(ownerDoc.get('body'), 'Asha asked to join Epsilon as staff.');
  assert.strictEqual(ownerDoc.get('route'), 'staff');
  assert.ok(!('requesterUid' in ownerDoc.data()));

  const rejected = buildEvents({ kind: 'join_requests', ownerUid: 'owner5', companyId: 'c5', docId: 'req5', eventId: 'e2', before: req, after: { ...req, status: 'REJECTED' } });
  assert.deepStrictEqual(await deliverInApp({ db, ownerUid: 'owner5', companyId: 'c5', events: rejected, actorUid: 'owner5' }),
    { created: 1, duplicates: 0, notMember: 0 });
  const reqDoc = await db.doc('users/req5/notifications/JOIN_REQUEST_REJECTED_req5_e2').get();
  assert.strictEqual(reqDoc.get('body'), 'Your request to join Epsilon was declined.');
  assert.strictEqual(reqDoc.get('route'), 'home');

  // A non-join event that carries a requesterUid hint must still be blocked for a non-member.
  const forged = [{ ...rejected[0], type: 'EXPENSE_APPROVED', recipients: ['REQUESTER', 'STAFF'], staffUid: 'req5', dedupeKey: 'FORGED_1' }];
  assert.deepStrictEqual(await deliverInApp({ db, ownerUid: 'owner5', companyId: 'c5', events: forged, actorUid: 'owner5' }),
    { created: 0, duplicates: 0, notMember: 1 });
  assert.ok(!(await db.doc('users/req5/notifications/FORGED_1').get()).exists);
});
