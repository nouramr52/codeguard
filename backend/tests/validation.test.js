const fs = require('fs');
const path = require('path');
const {
  validateAnalysisRequest, getDefaultSettings, LIMITS, FILENAME_PATTERN, RESERVED_CLASS_NAMES, CONTROL_CHARACTERS,
} = require('../utils/validation');

const validBody = () => ({ filename: 'Main.java', sourceCode: 'public class Main {}', settings: getDefaultSettings() });

describe('validateAnalysisRequest', () => {
  test('TC-VAL-01: valid request passes and keeps values', () => {
    const { errors, value } = validateAnalysisRequest(validBody());
    expect(errors).toEqual([]);
    expect(value.filename).toBe('Main.java');
    expect(value.settings.maxNestingDepth).toBe(3);
  });

  test('TC-VAL-02: missing filename defaults to Main.java and missing settings use defaults', () => {
    const { errors, value } = validateAnalysisRequest({ sourceCode: 'class A {}' });
    expect(errors).toEqual([]);
    expect(value.filename).toBe('Main.java');
    expect(value.settings).toEqual({ maxNestingDepth: 3, maxMethodLines: 30, maxParameters: 5, minDuplicateStatements: 4 });
  });

  test('TC-VAL-03: missing or empty source code is rejected', () => {
    expect(validateAnalysisRequest({ filename: 'Main.java' }).errors[0]).toMatch(/sourceCode is required/);
    expect(validateAnalysisRequest({ sourceCode: '   \n ' }).errors[0]).toMatch(/must not be empty/);
    expect(validateAnalysisRequest({ sourceCode: 42 }).errors[0]).toMatch(/must be a string/);
  });

  test('TC-VAL-04: oversized source code is rejected', () => {
    const tooLong = 'a'.repeat(LIMITS.maxSourceLength + 1);
    expect(validateAnalysisRequest({ sourceCode: tooLong }).errors[0]).toMatch(/too large/);
    const tooManyLines = 'x;\n'.repeat(LIMITS.maxLines + 1);
    expect(validateAnalysisRequest({ sourceCode: tooManyLines }).errors[0]).toMatch(/too many lines/);
  });

  test('TC-VAL-04b: limits are inclusive and a final line break is not an extra line', () => {
    expect(validateAnalysisRequest({ sourceCode: 'a'.repeat(LIMITS.maxSourceLength) }).errors).toEqual([]);
    expect(validateAnalysisRequest({ sourceCode: 'x;\n'.repeat(LIMITS.maxLines) }).errors).toEqual([]);
    expect(validateAnalysisRequest({ sourceCode: 'x;\r\n'.repeat(LIMITS.maxLines) }).errors).toEqual([]);
    expect(validateAnalysisRequest({ sourceCode: 'x;\n'.repeat(LIMITS.maxLines) + 'x;' }).errors[0]).toMatch(/too many lines/);
  });

  test.each([
    ['../secret.java', /folders or path separators/],
    ['C:\\Windows\\evil.java', /folders or path separators/],
    ['src/Main.java', /folders or path separators/],
    ['Main.txt', /valid Java file name/],
    ['1Main.java', /valid Java file name/],
    ['Main .java', /valid Java file name/],
  ])('TC-VAL-05: invalid filename %s is rejected', (filename, message) => {
    const { errors } = validateAnalysisRequest({ ...validBody(), filename });
    expect(errors[0]).toMatch(message);
  });

  test('TC-VAL-05b: the file name length limit is inclusive', () => {
    const longest = `${'A'.repeat(LIMITS.maxFilenameLength - '.java'.length)}.java`;
    expect(longest).toHaveLength(LIMITS.maxFilenameLength);
    expect(validateAnalysisRequest({ ...validBody(), filename: longest }).errors).toEqual([]);
    const tooLong = `A${longest}`;
    expect(validateAnalysisRequest({ ...validBody(), filename: tooLong }).errors[0]).toMatch(/longer than/);
  });

  test.each(['class.java', 'int.java', 'null.java', 'true.java', '_.java', 'var.java', 'record.java'])(
    'TC-VAL-09: reserved Java word %s cannot be a file name',
    (filename) => {
      const { errors } = validateAnalysisRequest({ ...validBody(), filename });
      expect(errors[0]).toMatch(/reserved Java word/);
    },
  );

  test.each(['Class.java', 'Main.java', 'records.java', 'Null.java', 'a_b.java', '$Name.java'])(
    'TC-VAL-09b: %s is a valid file name (only exact reserved words are rejected)',
    (filename) => {
      expect(validateAnalysisRequest({ ...validBody(), filename }).errors).toEqual([]);
    },
  );

  test.each([['null character', '\u0000'], ['start-of-heading control', '\u0001'], ['vertical tab', '\u000B'], ['DEL', '\u007F']])(
    'TC-VAL-10: source code with a %s is rejected',
    (name, character) => {
      const { errors } = validateAnalysisRequest({ ...validBody(), sourceCode: `class A {}${character}` });
      expect(errors[0]).toMatch(/control characters/);
    },
  );

  test('TC-VAL-10b: tab, line feed, carriage return and form feed are valid in source code', () => {
    const sourceCode = 'class A {\t}\r\n\f\n';
    expect(validateAnalysisRequest({ ...validBody(), sourceCode }).errors).toEqual([]);
  });

  test.each([
    [{ maxNestingDepth: 0 }],
    [{ maxMethodLines: 1000 }],
    [{ maxParameters: 2.5 }],
    [{ minDuplicateStatements: '4' }],
  ])('TC-VAL-06: invalid setting %o is rejected', (settings) => {
    const { errors } = validateAnalysisRequest({ ...validBody(), settings });
    expect(errors).toHaveLength(1);
    expect(errors[0]).toMatch(/must be a whole number/);
  });

  test('TC-VAL-07: settings must be an object and body must be an object', () => {
    expect(validateAnalysisRequest({ ...validBody(), settings: [1, 2] }).errors[0]).toMatch(/settings must be an object/);
    expect(validateAnalysisRequest(null).errors[0]).toMatch(/JSON object/);
    expect(validateAnalysisRequest([]).errors[0]).toMatch(/JSON object/);
  });

  test('TC-VAL-08: boundary values of settings are accepted', () => {
    const { errors, value } = validateAnalysisRequest({
      ...validBody(),
      settings: { maxNestingDepth: 1, maxMethodLines: 500, maxParameters: 20, minDuplicateStatements: 2 },
    });
    expect(errors).toEqual([]);
    expect(value.settings.maxMethodLines).toBe(500);
  });
});

// The browser repeats the input rules of validation.js (so users get an answer before a request is sent).
// A rule that exists in only one place is a defect waiting to happen, so this test compares both copies.
describe('frontend and backend input rules stay identical', () => {
  const analyzerSource = fs.readFileSync(
    path.join(__dirname, '..', '..', 'frontend', 'src', 'pages', 'Analyzer.jsx'),
    'utf8',
  );
  const find = (pattern, name) => {
    const match = pattern.exec(analyzerSource);
    if (!match) throw new Error(`${name} was not found in Analyzer.jsx; update this test if it was renamed.`);
    return match;
  };
  const numberConstant = (name) => Number(find(new RegExp(`const ${name} = (\\d+);`), name)[1]);
  const regexConstant = (name) => {
    const match = find(new RegExp(`const ${name} = /(.*)/([a-z]*);`), name);
    return new RegExp(match[1], match[2]);
  };

  test('TC-VAL-11: size limits are the same in Analyzer.jsx and validation.js', () => {
    expect(numberConstant('MAX_SOURCE_LENGTH')).toBe(LIMITS.maxSourceLength);
    expect(numberConstant('MAX_LINES')).toBe(LIMITS.maxLines);
    expect(numberConstant('MAX_FILENAME_LENGTH')).toBe(LIMITS.maxFilenameLength);
    // A UTF-8 character needs at most 4 bytes, so a file above this size can never fit the character limit
    find(/const MAX_UPLOAD_BYTES = MAX_SOURCE_LENGTH \* 4;/, 'MAX_UPLOAD_BYTES');
  });

  test('TC-VAL-12: the file name pattern is the same in Analyzer.jsx and validation.js', () => {
    const frontend = regexConstant('FILENAME_PATTERN');
    expect(frontend.source).toBe(FILENAME_PATTERN.source);
    expect(frontend.flags).toBe(FILENAME_PATTERN.flags);
  });

  test('TC-VAL-13: reserved class names are the same in Analyzer.jsx and validation.js', () => {
    const block = find(/const RESERVED_CLASS_NAMES = new Set\(\[([\s\S]*?)\]\);/, 'RESERVED_CLASS_NAMES')[1];
    const frontend = [...block.matchAll(/'([^']+)'/g)].map((m) => m[1]);
    expect(frontend.length).toBeGreaterThan(50);
    expect(new Set(frontend).size).toBe(frontend.length); // no duplicates
    expect([...frontend].sort()).toEqual([...RESERVED_CLASS_NAMES].sort());
  });

  test('TC-VAL-14: the control character pattern is the same in Analyzer.jsx and validation.js', () => {
    const frontend = regexConstant('CONTROL_CHARACTERS');
    expect(frontend.source).toBe(CONTROL_CHARACTERS.source);
    expect(frontend.flags).toBe(CONTROL_CHARACTERS.flags);
  });
});
