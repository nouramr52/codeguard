// Creates the Express application. server.js starts it; the tests import it directly.

const express = require('express');
const fs = require('fs');
const path = require('path');
const analysisRoutes = require('./routes/analysisRoutes');

const FRONTEND_BUILD = path.resolve(__dirname, '..', 'frontend', 'dist');

const app = express();
app.disable('x-powered-by');

// Request bodies larger than this are rejected before validation (413)
app.use(express.json({ limit: '512kb' }));

app.use('/api', analysisRoutes);

app.use('/api', (req, res) => {
  res.status(404).json({ error: 'NOT_FOUND', message: `Unknown API endpoint: ${req.method} ${req.originalUrl}` });
});

// After "npm run build" the backend also serves the React application
if (fs.existsSync(FRONTEND_BUILD)) {
  app.use(express.static(FRONTEND_BUILD));
  app.get('*', (req, res) => res.sendFile(path.join(FRONTEND_BUILD, 'index.html')));
}

// Turns invalid JSON and oversized bodies into clear error responses
app.use((error, req, res, next) => {
  if (error.type === 'entity.too.large') {
    return res.status(413).json({ error: 'PAYLOAD_TOO_LARGE', message: 'The request is too large. The maximum size is 512 KB.' });
  }
  if (error.type === 'entity.parse.failed') {
    return res.status(400).json({ error: 'INVALID_JSON', message: 'The request body is not valid JSON.' });
  }
  console.error('Unexpected server error:', error);
  return res.status(500).json({ error: 'INTERNAL_ERROR', message: 'An unexpected server error occurred.' });
});

module.exports = app;
