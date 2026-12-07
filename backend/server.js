// Starts the CodeGuard backend on http://localhost:5000 (or the PORT environment variable).

const app = require('./app');
const { ANALYZER_JAR, getJavaCommand } = require('./services/analyzerService');

const PORT = Number(process.env.PORT) || 5000;

app.listen(PORT, () => {
  console.log(`CodeGuard backend running on http://localhost:${PORT}`);
  console.log(`Java command: ${getJavaCommand()}`);
  console.log(`Analyzer JAR: ${ANALYZER_JAR}`);
});
