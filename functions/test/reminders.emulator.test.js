'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { Timestamp } = require('firebase-admin/firestore');
const { skip, getDb, clearDb } = require('./emulator');
const { runReminders } = require('../src/reminders');

const HOUR = 3600 * 1000;

test('daily reminders', { skip }, async (t) => {
  await clearDb();
  const db = getDb();
  const now = new Date('2026-12-15T05:30:00Z'); // Tuesday 11:00 IST
  const ago = (h) => Timestamp.fromMillis(now.getTime() - h * HOUR);
  const sent = [];
  const messaging = { send: async (m) => { sent.push(m); return 'id'; } };
  const c1 = db.doc('users/o1/companies/c1');
  const notes = async (uid, type) => (await db.collection(`users/${uid}/notifications`).where('type', '==', type).get()).docs.map((d) => d.data());

  await c1.set({ name: 'Spark Co', managerUids: ['m1'], memberUids: ['m1', 's1', 's2', 's3', 's4'] });
  await db.doc('users/s1/devices/d1').set({ token: 'tok-s1' });
  const emp = (id, data) => c1.collection('employees').doc(id).set({ name: id, status: 'ACTIVE', ...data });
  await emp('e1', { staffUid: 's1', leavingDate: '2026-09-30', joiningDate: '2026-11-01' }); // came back, not marked -> reminded
  await emp('e2', { staffUid: 's2' }); // marked today
  await emp('e3', { staffUid: 's3' }); // weekly off on this weekday last week
  await emp('e4', { staffUid: 's4', joiningDate: '2026-12-20' }); // not joined yet
  await emp('e5', {}); // no app account
  await emp('e6', { staffUid: 's1', status: 'INACTIVE' });
  const att = (e, date, data) => c1.collection('attendance').doc(`${e}_${date}`).set({ employeeId: e, date, status: 'PRESENT', approvalStatus: 'APPROVED', ...data });
  await att('e2', '2026-12-15');
  await att('e3', '2026-12-08', { status: 'WEEKLY_OFF' });
  await att('e1', '2026-11-20');
  await att('e1', '2026-12-13', { approvalStatus: 'PENDING_APPROVAL', staffUid: 's1', updatedAt: ago(30) });
  await att('e2', '2026-12-14', { approvalStatus: 'PENDING_APPROVAL', staffUid: 's2', updatedAt: ago(5) }); // too new
  await c1.collection('expenses').doc('x1').set({ status: 'PENDING_MANAGER', staffUid: 'm1', updatedAt: ago(30) }); // the manager's own
  await c1.collection('expenses').doc('x3').set({ status: 'PENDING_MANAGER', staffUid: 's1', updatedAt: ago(30) });
  await c1.collection('expenses').doc('x2').set({ status: 'PENDING_OWNER', staffUid: 's1', updatedAt: ago(30) });
  await c1.collection('advances').doc('a1').set({ status: 'PENDING_OWNER', staffUid: 's1', updatedAt: ago(30) });
  await c1.collection('join_requests').doc('j1').set({ status: 'PENDING', createdAt: ago(30) });
  // Inactive company: no recent attendance, nothing pending.
  await db.doc('users/o2/companies/c2').set({ name: 'Idle Co', memberUids: ['s9'] });
  await db.doc('users/o2/companies/c2/employees/e9').set({ name: 'e9', status: 'ACTIVE', staffUid: 's9' });

  await t.test('dry run writes nothing', async () => {
    const res = await runReminders({ db, messaging, now, dryRun: true });
    assert.deepStrictEqual(res.events, { ATTENDANCE_REMINDER: 1, APPROVALS_PENDING: 2, PAYROLL_REMINDER: 1 });
    assert.strictEqual(res.created, 0);
    assert.strictEqual((await db.collectionGroup('notifications').get()).size, 0);
  });

  await t.test('a failing company does not stop the others', async () => {
    const failing = {
      collectionGroup: (n) => db.collectionGroup(n),
      collection: (p) => db.collection(p),
      doc: (p) => { if (p === 'users/o2/companies/c2') throw new Error('injected failure'); return db.doc(p); },
    };
    const res = await runReminders({ db: failing, messaging, now });
    assert.deepStrictEqual([res.companies, res.failed, res.created, res.pushesSent], [1, 1, 4, 1]);
    assert.strictEqual(sent[0].token, 'tok-s1');
    assert.strictEqual(sent[0].data.route, 'attendance');
    assert.strictEqual((await notes('s1', 'ATTENDANCE_REMINDER')).length, 1);
    assert.match((await notes('o1', 'APPROVALS_PENDING'))[0].body, /^6 items have .*Spark Co/);
    assert.match((await notes('m1', 'APPROVALS_PENDING'))[0].body, /^1 item has/);
    const [payroll] = await notes('o1', 'PAYROLL_REMINDER');
    assert.strictEqual(payroll.periodKey, '2026-11');
    assert.match(payroll.body, /November 2026/);
  });

  await t.test('re-run on the same day sends nothing twice', async () => {
    const res = await runReminders({ db, messaging, now });
    assert.deepStrictEqual([res.failed, res.created, res.duplicates, sent.length], [0, 0, 4, 1]);
  });

  await t.test('next day repeats daily reminders, payroll stays once per period', async () => {
    const res = await runReminders({ db, messaging, now: new Date('2026-12-16T05:30:00Z') });
    assert.strictEqual(res.duplicates, 1);
    assert.strictEqual((await notes('o1', 'PAYROLL_REMINDER')).length, 1);
    assert.strictEqual((await notes('s1', 'ATTENDANCE_REMINDER')).length, 2);
  });

  await t.test('no attendance reminder on Sunday or a holiday; no payroll reminder once generated', async () => {
    const period = c1.collection('payroll_periods').doc('2026-11');
    await period.set({ periodKey: '2026-11', totalEmployees: 1 }); // one slip is not the whole payroll
    const partial = await runReminders({ db, now, dryRun: true });
    assert.strictEqual(partial.events.PAYROLL_REMINDER, 1);
    await period.set({ periodKey: '2026-11', totalEmployees: 5 });
    await att('e2', '2026-12-17', { status: 'HOLIDAY' });
    for (const day of ['2026-12-20', '2026-12-17']) {
      const res = await runReminders({ db, now: new Date(`${day}T05:30:00Z`), dryRun: true });
      assert.deepStrictEqual(Object.keys(res.events), ['APPROVALS_PENDING']);
    }
  });
});
