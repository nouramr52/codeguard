// Functions that call the Express REST API. During development Vite forwards /api to port 5000.

async function readResponse(response) {
  let body = null;
  try {
    body = await response.json();
  } catch {
    // The response had no JSON body (for example when the backend is not running)
  }
  if (!response.ok) {
    const message = body && body.message
      ? body.message
      : `The server responded with status ${response.status}. Is the backend running on port 5000?`;
    throw new Error(message);
  }
  return body;
}

export async function analyzeCode(filename, sourceCode, settings) {
  let response;
  try {
    response = await fetch('/api/analyze', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ filename, sourceCode, settings }),
    });
  } catch {
    throw new Error('Cannot reach the CodeGuard backend. Start it with "npm run dev" and try again.');
  }
  return readResponse(response);
}

export async function fetchRules() {
  const response = await fetch('/api/rules');
  return readResponse(response);
}

export async function fetchHealth() {
  const response = await fetch('/api/health');
  return readResponse(response);
}
