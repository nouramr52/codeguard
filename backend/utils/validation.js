// Validation of the POST /api/analyze request body.
// Everything the user sends is checked here before it reaches the Java analyzer.

const LIMITS = {
  maxSourceLength: 200000, // characters (about 200 KB)
  maxLines: 5000,
  maxFilenameLength: 100,
};

// Allowed ranges and default values for the maintainability thresholds
const SETTING_RULES = {
  maxNestingDepth: { min: 1, max: 10, defaultValue: 3 },
  maxMethodLines: { min: 5, max: 500, defaultValue: 30 },
  maxParameters: { min: 1, max: 20, defaultValue: 5 },
  minDuplicateStatements: { min: 2, max: 20, defaultValue: 4 },
};

// A Java file name: a valid class name followed by ".java" (no folders, no "..")
const FILENAME_PATTERN = /^[A-Za-z_$][A-Za-z0-9_$]*\.java$/;

function getDefaultSettings() {
  const settings = {};
  for (const [name, rule] of Object.entries(SETTING_RULES)) {
    settings[name] = rule.defaultValue;
  }
  return settings;
}

function validateFilename(filename, errors) {
  if (filename === undefined || filename === null || filename === '') {
    return 'Main.java';
  }
  if (typeof filename !== 'string') {
    errors.push('filename must be a string.');
    return null;
  }
  const trimmed = filename.trim();
  if (trimmed.length > LIMITS.maxFilenameLength) {
    errors.push(`filename must not be longer than ${LIMITS.maxFilenameLength} characters.`);
  } else if (trimmed.includes('/') || trimmed.includes('\\') || trimmed.includes('..')) {
    errors.push('filename must not contain folders or path separators.');
  } else if (!FILENAME_PATTERN.test(trimmed)) {
    errors.push('filename must be a valid Java file name such as Main.java.');
  }
  return trimmed;
}

function validateSourceCode(sourceCode, errors) {
  if (typeof sourceCode !== 'string') {
    errors.push('sourceCode is required and must be a string.');
    return null;
  }
  if (sourceCode.trim() === '') {
    errors.push('sourceCode must not be empty.');
  } else if (sourceCode.length > LIMITS.maxSourceLength) {
    errors.push(`sourceCode is too large (maximum ${LIMITS.maxSourceLength} characters).`);
  } else if (sourceCode.split('\n').length > LIMITS.maxLines) {
    errors.push(`sourceCode has too many lines (maximum ${LIMITS.maxLines}).`);
  }
  return sourceCode;
}

function validateSettings(settings, errors) {
  const result = getDefaultSettings();
  if (settings === undefined || settings === null) {
    return result;
  }
  if (typeof settings !== 'object' || Array.isArray(settings)) {
    errors.push('settings must be an object.');
    return result;
  }
  for (const [name, rule] of Object.entries(SETTING_RULES)) {
    const value = settings[name];
    if (value === undefined) continue;
    if (!Number.isInteger(value) || value < rule.min || value > rule.max) {
      errors.push(`settings.${name} must be a whole number between ${rule.min} and ${rule.max}.`);
    } else {
      result[name] = value;
    }
  }
  return result;
}

/**
 * Checks the request body and returns { errors, value }.
 * When errors is empty, value contains the cleaned filename, source code and settings.
 */
function validateAnalysisRequest(body) {
  const errors = [];
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    return { errors: ['The request body must be a JSON object.'], value: null };
  }
  const filename = validateFilename(body.filename, errors);
  const sourceCode = validateSourceCode(body.sourceCode, errors);
  const settings = validateSettings(body.settings, errors);
  return { errors, value: errors.length === 0 ? { filename, sourceCode, settings } : null };
}

module.exports = { validateAnalysisRequest, getDefaultSettings, LIMITS, SETTING_RULES };
