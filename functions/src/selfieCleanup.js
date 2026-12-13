'use strict';

const { FieldValue, Timestamp } = require('firebase-admin/firestore');
const logger = require('firebase-functions/logger');

const JOB_PATH = 'system_jobs/attendance_selfie_cleanup';
const DAY_MS = 24 * 3600 * 1000;

function millis(v) {
  if (!v) return null;
  if (typeof v.toMillis === 'function') return v.toMillis();
  if (v instanceof Date) return v.getTime();
  return null;
}

function hasSelfie(data) {
  return typeof data.selfieBase64 === 'string' && data.selfieBase64.length > 0;
}

/**
 * Removes attendance selfies older than the retention window. Never deletes the attendance doc.
 * Updates go through db.doc(path) so a test can inject a failing wrapper.
 */
async function runSelfieCleanup({ db, now = new Date(), retentionMs = 7 * DAY_MS, pageSize = 300 }) {
  const cutoff = Timestamp.fromMillis(now.getTime() - retentionMs);
  const cutoffMs = cutoff.toMillis();
  const stats = { deleted: 0, failed: 0, skippedRecent: 0 };

  const clear = async (snap) => {
    try {
      await db.doc(snap.ref.path).update({
        selfieBase64: FieldValue.delete(),
        selfieCapturedAt: FieldValue.delete(),
        selfieDeletedAt: FieldValue.serverTimestamp(),
      });
      stats.deleted++;
      return true;
    } catch (err) {
      stats.failed++;
      logger.error('Selfie cleanup failed for doc; will retry next run', { path: snap.ref.path, error: String(err) });
      return false;
    }
  };

  // Pass A: docs with a retention clock. Cleared docs leave the query; failed ones are retried next run.
  let last = null;
  for (;;) {
    let q = db.collectionGroup('attendance').where('selfieCapturedAt', '<', cutoff)
      .orderBy('selfieCapturedAt').limit(pageSize);
    if (last) q = q.startAfter(last);
    const page = await q.get();
    for (const snap of page.docs) await clear(snap);
    if (page.size < pageSize) break;
    last = page.docs[page.docs.length - 1];
  }

  // Pass B: legacy docs without selfieCapturedAt, scanned by createdAt from a persisted cursor.
  const jobRef = db.doc(JOB_PATH);
  const jobSnap = await jobRef.get();
  const startCursor = jobSnap.exists ? jobSnap.get('legacyCursor') || null : null;
  let committed = startCursor; // every doc with createdAt <= committed is done
  let pendingTs = null; // createdAt of the newest finished doc, not yet safe to commit (ties)
  let blocked = false;
  last = null;
  for (;;) {
    let q = db.collectionGroup('attendance').where('createdAt', '<', cutoff).orderBy('createdAt').limit(pageSize);
    if (last) q = q.startAfter(last);
    else if (startCursor) q = q.startAfter(startCursor);
    const page = await q.get();
    for (const snap of page.docs) {
      const data = snap.data();
      const ts = data.createdAt;
      if (!blocked && pendingTs && millis(ts) > millis(pendingTs)) committed = pendingTs;
      let done = true;
      if (hasSelfie(data) && !data.selfieCapturedAt) {
        const updatedMs = millis(data.updatedAt);
        if (updatedMs !== null && updatedMs >= cutoffMs) {
          stats.skippedRecent++;
          done = false;
        } else {
          done = await clear(snap);
        }
      }
      if (!done) blocked = true; // keep cleaning later docs, but freeze the cursor before this one
      else if (!blocked) pendingTs = ts;
    }
    if (page.size < pageSize) break;
    last = page.docs[page.docs.length - 1];
  }
  if (!blocked && pendingTs) committed = pendingTs;

  await jobRef.set({
    legacyCursor: committed || null,
    lastRunAt: FieldValue.serverTimestamp(),
    deleted: stats.deleted,
    failed: stats.failed,
    skippedRecent: stats.skippedRecent,
  }, { merge: true });

  logger.info('Selfie cleanup finished', { ...stats, cutoff: cutoff.toDate().toISOString() });
  return { ...stats, legacyCursor: committed || null };
}

module.exports = { runSelfieCleanup, JOB_PATH };
