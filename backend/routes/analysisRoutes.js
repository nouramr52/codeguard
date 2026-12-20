// REST endpoints of CodeGuard:
//   GET  /api/health   - backend and analyzer status
//   GET  /api/rules    - supported detection rules
//   POST /api/analyze  - analyze Java source code

const express = require('express');
const { validateAnalysisRequest, getDefaultSettings } = require('../utils/validation');
const analyzerService = require('../services/analyzerService');
const { buildAnalysisResponse } = require('../services/scoreService');
const { categories, qualityFactors, rules } = require('../data/rules');

// Each analysis starts a Java process, so only a few may run at the same time
const MAX_PARALLEL_ANALYSES = 3;
let runningAnalyses = 0;

const router = express.Router();

router.get('/health', async (req, res) => {
  const analyzer = await analyzerService.checkAnalyzerHealth();
  res.json({ status: 'ok', analyzer });
});

router.get('/rules', (req, res) => {
  res.json({ categories, qualityFactors, rules, defaultSettings: getDefaultSettings() });
});

router.post('/analyze', async (req, res) => {
  const { errors, value } = validateAnalysisRequest(req.body);
  if (errors.length > 0) {
    return res.status(400).json({ error: 'VALIDATION_ERROR', message: errors.join(' '), details: errors });
  }
  if (runningAnalyses >= MAX_PARALLEL_ANALYSES) {
    return res.status(429).json({ error: 'TOO_MANY_REQUESTS', message: 'Too many analyses are running. Please try again in a moment.' });
  }

  runningAnalyses += 1;
  const startTime = Date.now();
  try {
    const rawResult = await analyzerService.runAnalyzer(value);
    if (rawResult.status === 'error') {
      return res.status(422).json({ error: 'ANALYSIS_ERROR', message: rawResult.errorMessage || 'The analysis failed.' });
    }
    return res.json(buildAnalysisResponse(rawResult, Date.now() - startTime));
  } catch (error) {
    if (error instanceof analyzerService.AnalyzerError) {
      return res.status(error.httpStatus).json({ error: error.code, message: error.message });
    }
    console.error('Unexpected analysis error:', error);
    return res.status(500).json({ error: 'INTERNAL_ERROR', message: 'An unexpected error occurred during the analysis.' });
  } finally {
    runningAnalyses -= 1;
  }
});

module.exports = router;
