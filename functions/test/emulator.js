'use strict';

// Shared setup for emulator tests. Not a test file itself.
const { initializeApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { DB_ID } = require('../src/config');

const PROJECT_ID = 'demo-salarysaathi';
const HOST = process.env.FIRESTORE_EMULATOR_HOST;
const skip = HOST ? false : 'FIRESTORE_EMULATOR_HOST is not set';

let db = null;
function getDb() {
  if (!db) db = getFirestore(initializeApp({ projectId: PROJECT_ID }), DB_ID);
  return db;
}

async function clearDb() {
  const res = await fetch(`http://${HOST}/emulator/v1/projects/${PROJECT_ID}/databases/${DB_ID}/documents`, { method: 'DELETE' });
  if (!res.ok) throw new Error(`Emulator clear failed: ${res.status}`);
}

module.exports = { skip, getDb, clearDb };
