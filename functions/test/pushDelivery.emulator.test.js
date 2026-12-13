'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { skip, getDb } = require('./emulator');
const { sendPush } = require('../src/pushDelivery');

function fakeMessaging(behavior = {}) {
  const calls = [];
  return {
    calls,
    async send(msg) {
      calls.push(msg);
      const b = behavior[msg.token];
      if (b === 'invalid') throw Object.assign(new Error('not registered'), { code: 'messaging/registration-token-not-registered' });
      if (b === 'transient') throw Object.assign(new Error('unavailable'), { code: 'messaging/server-unavailable' });
      return `projects/demo/messages/${calls.length}`;
    },
  };
}

let seq = 0;
async function setup(tokens) {
  const db = getDb();
  const uid = `pushUser${Date.now()}_${seq++}`;
  await db.doc(`users/${uid}/notifications/n1`).set({
    recipientUid: uid, ownerUid: 'owner1', companyId: 'c1', type: 'SALARY_PAID', title: 'Salary paid',
    body: 'Ravi, paid', route: 'payroll', entityId: 'pr1', periodKey: '2026-11', read: false,
    push: { status: 'PENDING', attempts: 0, sentTokens: [] },
  });
  for (const [i, t] of tokens.entries()) await db.doc(`users/${uid}/devices/dev${i}`).set({ token: t });
  return { db, uid, push: async () => (await db.doc(`users/${uid}/notifications/n1`).get()).get('push') };
}

test('sends to every device and marks SENT; idempotent afterwards', { skip }, async () => {
  const { db, uid, push } = await setup(['tokA', 'tokB']);
  const messaging = fakeMessaging();
  const res = await sendPush({ db, messaging, uid, notificationId: 'n1' });
  assert.strictEqual(res.status, 'SENT');
  assert.deepStrictEqual(messaging.calls.map((m) => m.token).sort(), ['tokA', 'tokB']);
  const m = messaging.calls[0];
  assert.deepStrictEqual(m.notification, { title: 'Salary paid', body: 'Ravi, paid' });
  assert.deepStrictEqual(m.android, { priority: 'high', notification: { channelId: 'salarysaathi_events' } });
  assert.deepStrictEqual(m.data, {
    notificationId: 'n1', type: 'SALARY_PAID', route: 'payroll', companyId: 'c1', ownerUid: 'owner1', entityId: 'pr1', periodKey: '2026-11',
  });
  for (const v of Object.values(m.data)) assert.strictEqual(typeof v, 'string');
  const p = await push();
  assert.strictEqual(p.status, 'SENT');
  assert.strictEqual(p.attempts, 1);
  assert.deepStrictEqual(p.sentTokens.sort(), ['tokA', 'tokB']);
  assert.ok(p.updatedAt);

  const again = await sendPush({ db, messaging, uid, notificationId: 'n1' });
  assert.strictEqual(again.skipped, true);
  assert.strictEqual(messaging.calls.length, 2);
});

test('invalid token removes the device doc', { skip }, async () => {
  const { db, uid, push } = await setup(['good', 'bad']);
  const messaging = fakeMessaging({ bad: 'invalid' });
  const res = await sendPush({ db, messaging, uid, notificationId: 'n1' });
  assert.strictEqual(res.status, 'SENT');
  assert.strictEqual(res.permanent, 1);
  assert.ok(!(await db.doc(`users/${uid}/devices/dev1`).get()).exists);
  assert.ok((await db.doc(`users/${uid}/devices/dev0`).get()).exists);
  assert.deepStrictEqual((await push()).sentTokens, ['good']);
});

test('only invalid tokens gives FAILED_PERMANENT', { skip }, async () => {
  const { db, uid, push } = await setup(['bad']);
  const res = await sendPush({ db, messaging: fakeMessaging({ bad: 'invalid' }), uid, notificationId: 'n1' });
  assert.strictEqual(res.status, 'FAILED_PERMANENT');
  assert.strictEqual((await push()).status, 'FAILED_PERMANENT');
});

test('transient error throws, records sentTokens, and retry skips already-sent tokens', { skip }, async () => {
  const { db, uid, push } = await setup(['tokA', 'tokB']);
  const behavior = { tokB: 'transient' };
  const messaging = fakeMessaging(behavior);
  await assert.rejects(sendPush({ db, messaging, uid, notificationId: 'n1' }), /Transient push failure/);
  let p = await push();
  assert.strictEqual(p.status, 'RETRYING');
  assert.strictEqual(p.attempts, 1);
  assert.deepStrictEqual(p.sentTokens, ['tokA']);
  assert.strictEqual(p.lastError, 'messaging/server-unavailable');

  delete behavior.tokB;
  messaging.calls.length = 0;
  const res = await sendPush({ db, messaging, uid, notificationId: 'n1' });
  assert.strictEqual(res.status, 'SENT');
  assert.deepStrictEqual(messaging.calls.map((m) => m.token), ['tokB']);
  p = await push();
  assert.strictEqual(p.attempts, 2);
  assert.deepStrictEqual(p.sentTokens.sort(), ['tokA', 'tokB']);
});

test('transient error at maxAttempts marks FAILED without throwing', { skip }, async () => {
  const { db, uid, push } = await setup(['tokA']);
  const res = await sendPush({ db, messaging: fakeMessaging({ tokA: 'transient' }), uid, notificationId: 'n1', maxAttempts: 1 });
  assert.strictEqual(res.status, 'FAILED');
  assert.strictEqual((await push()).status, 'FAILED');
});

test('no devices gives NO_DEVICES', { skip }, async () => {
  const { db, uid, push } = await setup([]);
  const messaging = fakeMessaging();
  const res = await sendPush({ db, messaging, uid, notificationId: 'n1' });
  assert.strictEqual(res.status, 'NO_DEVICES');
  assert.strictEqual(messaging.calls.length, 0);
  assert.strictEqual((await push()).status, 'NO_DEVICES');
});
