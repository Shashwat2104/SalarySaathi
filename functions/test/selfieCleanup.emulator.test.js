'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { Timestamp } = require('firebase-admin/firestore');
const { skip, getDb, clearDb } = require('./emulator');
const { runSelfieCleanup, JOB_PATH } = require('../src/selfieCleanup');

const DAY = 24 * 3600 * 1000;
const ATT = 'users/o1/companies/c1/attendance';

test('selfie retention cleanup', { skip }, async (t) => {
  await clearDb();
  const db = getDb();
  const now = new Date('2026-12-13T00:00:00Z');
  const ago = (d) => Timestamp.fromMillis(now.getTime() - d * DAY);
  const get = async (id) => (await db.doc(`${ATT}/${id}`).get()).data();

  await db.doc(`${ATT}/old8`).set({ employeeName: 'Ravi', date: '2026-12-05', status: 'PRESENT', selfieBase64: 'AAAA', selfieCapturedAt: ago(8), createdAt: ago(8), updatedAt: ago(8) });
  await db.doc(`${ATT}/new6`).set({ employeeName: 'Ravi', selfieBase64: 'BBBB', selfieCapturedAt: ago(6), createdAt: ago(6), updatedAt: ago(6) });
  await db.doc(`${ATT}/noSelfie`).set({ employeeName: 'Ravi', createdAt: ago(11), updatedAt: ago(11) });
  await db.doc(`${ATT}/legacyOld`).set({ employeeName: 'Ravi', selfieBase64: 'CCCC', createdAt: ago(10), updatedAt: ago(9) });
  await db.doc(`${ATT}/legacyRecent`).set({ employeeName: 'Ravi', selfieBase64: 'DDDD', createdAt: ago(9), updatedAt: ago(1) });
  await db.doc('users/o1/companies/c1/employees/e1').set({ name: 'Ravi', selfieBase64: 'EEEE', createdAt: ago(30) });

  await t.test('first run clears expired selfies only', async () => {
    const res = await runSelfieCleanup({ db, now, pageSize: 2 });
    assert.strictEqual(res.deleted, 2);
    assert.strictEqual(res.failed, 0);
    assert.strictEqual(res.skippedRecent, 1);
    // Cursor stops before legacyRecent, so it is retried later.
    assert.strictEqual(res.legacyCursor.toMillis(), ago(10).toMillis());

    const old8 = await get('old8');
    assert.ok(!('selfieBase64' in old8));
    assert.ok(!('selfieCapturedAt' in old8));
    assert.ok(old8.selfieDeletedAt instanceof Timestamp);
    assert.strictEqual(old8.status, 'PRESENT');
    assert.strictEqual(old8.date, '2026-12-05');
    assert.strictEqual(old8.employeeName, 'Ravi');

    assert.strictEqual((await get('new6')).selfieBase64, 'BBBB');
    assert.deepStrictEqual(await get('noSelfie'), { employeeName: 'Ravi', createdAt: ago(11), updatedAt: ago(11) });
    assert.ok(!('selfieBase64' in (await get('legacyOld'))));
    assert.strictEqual((await get('legacyRecent')).selfieBase64, 'DDDD');
    assert.strictEqual((await db.doc('users/o1/companies/c1/employees/e1').get()).get('selfieBase64'), 'EEEE');

    const job = (await db.doc(JOB_PATH).get()).data();
    assert.strictEqual(job.deleted, 2);
    assert.strictEqual(job.skippedRecent, 1);
    assert.ok(job.lastRunAt);
  });

  await t.test('re-run deletes nothing and does not throw', async () => {
    const res = await runSelfieCleanup({ db, now });
    assert.strictEqual(res.deleted, 0);
    assert.strictEqual(res.failed, 0);
  });

  await t.test('per-doc failure is reported, doc keeps selfie, next run deletes it', async () => {
    await db.doc(`${ATT}/flaky`).set({ employeeName: 'Ravi', selfieBase64: 'FFFF', selfieCapturedAt: ago(8), createdAt: ago(8) });
    const failing = {
      collectionGroup: (n) => db.collectionGroup(n),
      doc: (p) => (p.endsWith('/flaky') ? { update: async () => { throw new Error('injected failure'); } } : db.doc(p)),
    };
    const bad = await runSelfieCleanup({ db: failing, now });
    assert.strictEqual(bad.failed, 1);
    assert.strictEqual(bad.deleted, 0);
    assert.strictEqual((await get('flaky')).selfieBase64, 'FFFF');

    const good = await runSelfieCleanup({ db, now });
    assert.strictEqual(good.failed, 0);
    assert.strictEqual(good.deleted, 1);
    assert.ok(!('selfieBase64' in (await get('flaky'))));
  });

  await t.test('skipped legacy doc is cleared once it ages past the cutoff', async () => {
    const later = new Date(now.getTime() + 8 * DAY);
    const res = await runSelfieCleanup({ db, now: later });
    assert.strictEqual(res.deleted, 2); // legacyRecent (legacy pass) + new6 (pass A)
    assert.strictEqual(res.skippedRecent, 0);
    assert.ok(!('selfieBase64' in (await get('legacyRecent'))));
    assert.ok(res.legacyCursor.toMillis() > ago(9).toMillis());
  });
});
