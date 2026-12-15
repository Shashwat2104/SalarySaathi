'use strict';

const { FieldValue } = require('firebase-admin/firestore');

const ALREADY_EXISTS = 6; // gRPC status code

/**
 * Writes one in-app notification per recipient. Doc id = dedupeKey, written with create(),
 * so a retried trigger cannot create a second copy.
 */
async function deliverInApp({ db, ownerUid, companyId, events, actorUid, onCreated, onDuplicate }) {
  const counts = { created: 0, duplicates: 0, notMember: 0 };
  if (!events || events.length === 0) return counts;

  const companyRef = db.doc(`users/${ownerUid}/companies/${companyId}`);
  const companySnap = await companyRef.get();
  const company = companySnap.exists ? companySnap.data() : {};
  const companyName = company.name || '';
  const managerUids = Array.isArray(company.managerUids) ? company.managerUids : [];
  // Only the owner and current members of this business may receive its notifications.
  const memberUids = new Set(Array.isArray(company.memberUids) ? company.memberUids : []);

  for (const ev of events) {
    let staffUid = ev.staffUid;
    if (!staffUid && ev.staffEmployeeId) {
      const emp = await companyRef.collection('employees').doc(ev.staffEmployeeId).get();
      staffUid = emp.exists ? emp.get('staffUid') : null;
    }
    const uids = new Set();
    for (const r of ev.recipients) {
      if (r === 'OWNER') uids.add(ownerUid);
      else if (r === 'MANAGERS') managerUids.forEach((u) => uids.add(u));
      else if (r === 'STAFF') uids.add(staffUid);
      else if (r === 'REQUESTER') uids.add(ev.requesterUid);
    }
    // A join requester or removed member is not in memberUids; only these events may reach them.
    const requesterOk = (uid) => /^(JOIN_REQUEST_|MEMBER_REMOVED$)/.test(ev.type) && uid === ev.requesterUid;
    for (const uid of uids) {
      if (typeof uid !== 'string' || !uid.trim() || (uid === actorUid && !ev.allowActor) || uid === ev.excludeUid) continue;
      if (uid !== ownerUid && !memberUids.has(uid) && !requesterOk(uid)) {
        counts.notMember++;
        continue;
      }
      const doc = {
        recipientUid: uid,
        ownerUid,
        companyId,
        companyName,
        type: ev.type,
        title: ev.title,
        body: ev.body.replaceAll('{company}', companyName || 'the business'),
        route: ev.route,
        entityId: ev.entityId,
        read: false,
        createdAt: FieldValue.serverTimestamp(),
        push: { status: 'PENDING', attempts: 0, sentTokens: [] },
      };
      if (ev.periodKey) doc.periodKey = ev.periodKey;
      try {
        await db.doc(`users/${uid}/notifications/${ev.dedupeKey}`).create(doc);
        counts.created++;
        if (typeof onCreated === 'function') {
          onCreated({ uid, notificationId: ev.dedupeKey });
        }
      } catch (err) {
        if (err.code !== ALREADY_EXISTS) throw err;
        counts.duplicates++;
        if (typeof onDuplicate === 'function') {
          onDuplicate({ uid, notificationId: ev.dedupeKey });
        }
      }
    }
  }
  return counts;
}

module.exports = { deliverInApp };
