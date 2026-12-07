// Fake analyzer that reads the request from stdin and returns a minimal valid result.
let input = '';
process.stdin.on('data', (chunk) => { input += chunk; });
process.stdin.on('end', () => {
  const request = JSON.parse(input);
  process.stdout.write(JSON.stringify({
    status: 'completed',
    filename: request.filename,
    issues: [],
    warnings: [],
    receivedSettings: request.settings,
  }));
});
