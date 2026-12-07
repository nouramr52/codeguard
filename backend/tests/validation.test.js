const { validateAnalysisRequest, getDefaultSettings, LIMITS } = require('../utils/validation');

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
