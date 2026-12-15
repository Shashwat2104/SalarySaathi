'use strict';

// This job runs in a public CI log, so keep per-user lines (uid, notification id) out of it.
const logger = require('firebase-functions/logger');
logger.info = () => {};
logger.warn = () => {};
logger.error = (message, data) => console.error(message, (data && data.error) || '');

const { initFirebaseAdmin } = require('../src/firebaseAdmin');
const { runReminders } = require('../src/reminders');

async function main() {
  const { db, messaging, databaseId } = initFirebaseAdmin();
  const dryRun = process.env.REMINDERS_DRY_RUN === '1';
  const result = await runReminders({ db, messaging, dryRun });
  console.log(JSON.stringify({ level: 'info', job: 'reminders', databaseId, dryRun, ...result }));
  if (result.failed > 0) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.error(JSON.stringify({
    level: 'error',
    job: 'reminders',
    error: err && err.message ? err.message : String(err),
  }));
  process.exit(1);
});
