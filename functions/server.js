'use strict';

const { initFirebaseAdmin } = require('./src/firebaseAdmin');
const { createWebhookServer } = require('./src/webhookHandler');

const { db, auth, messaging, databaseId } = initFirebaseAdmin();
const port = Number(process.env.PORT) || 8080;
const server = createWebhookServer({ db, auth, messaging });

server.listen(port, '0.0.0.0', () => {
  console.log(JSON.stringify({
    level: 'info',
    message: 'SalarySaathi notification webhook listening',
    port,
    databaseId,
  }));
});

function shutdown(signal) {
  console.log(JSON.stringify({ level: 'info', message: `Received ${signal}; shutting down` }));
  server.close(() => process.exit(0));
}

process.on('SIGTERM', () => shutdown('SIGTERM'));
process.on('SIGINT', () => shutdown('SIGINT'));
