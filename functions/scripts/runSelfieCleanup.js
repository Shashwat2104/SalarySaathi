'use strict';

const { initFirebaseAdmin } = require('../src/firebaseAdmin');
const { runSelfieCleanup } = require('../src/selfieCleanup');

async function main() {
  const { db, databaseId } = initFirebaseAdmin();
  const retentionDays = Number(process.env.SELFIE_RETENTION_DAYS) || 7;
  const result = await runSelfieCleanup({
    db,
    retentionMs: retentionDays * 24 * 3600 * 1000,
  });
  console.log(JSON.stringify({
    level: 'info',
    job: 'attendance_selfie_cleanup',
    databaseId,
    retentionDays,
    ...result,
  }));
  if (result.failed > 0) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(JSON.stringify({
    level: 'error',
    job: 'attendance_selfie_cleanup',
    error: err && err.message ? err.message : String(err),
  }));
  process.exit(1);
});
