'use strict';

const { initializeApp, getApps, cert, applicationDefault } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { DB_ID } = require('./config');

/**
 * Parses FIREBASE_SERVICE_ACCOUNT_JSON from either raw JSON or base64-encoded JSON.
 * Works on Firebase's free Spark plan without enabling Blaze billing.
 */
function parseServiceAccountFromEnv(raw) {
  if (!raw || typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const jsonText = trimmed.startsWith('{')
    ? trimmed
    : Buffer.from(trimmed, 'base64').toString('utf8');
  const parsed = JSON.parse(jsonText);
  if (!parsed || typeof parsed !== 'object' || !parsed.project_id || !parsed.private_key || !parsed.client_email) {
    throw new Error('FIREBASE_SERVICE_ACCOUNT_JSON is missing required service account fields');
  }
  if (typeof parsed.private_key === 'string') {
    parsed.private_key = parsed.private_key.replace(/\\n/g, '\n');
  }
  return parsed;
}

function initFirebaseAdmin() {
  const app = getApps().length > 0
    ? getApps()[0]
    : (() => {
        const serviceAccount = parseServiceAccountFromEnv(process.env.FIREBASE_SERVICE_ACCOUNT_JSON);
        if (serviceAccount) {
          return initializeApp({
            credential: cert(serviceAccount),
            projectId: serviceAccount.project_id,
          });
        }
        if (process.env.FIRESTORE_EMULATOR_HOST) {
          return initializeApp({
            projectId: process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT_ID || 'demo-salarysaathi',
          });
        }
        if (process.env.VERCEL) {
          throw new Error('FIREBASE_SERVICE_ACCOUNT_JSON environment variable is not configured');
        }
        return initializeApp({
          credential: applicationDefault(),
          projectId: process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT_ID,
        });
      })();

  const databaseId = process.env.FIRESTORE_DATABASE_ID || DB_ID;
  return {
    app,
    db: getFirestore(app, databaseId),
    auth: getAuth(app),
    messaging: getMessaging(app),
    databaseId,
  };
}

module.exports = { initFirebaseAdmin, parseServiceAccountFromEnv };
