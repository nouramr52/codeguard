# Test Plan — CodeGuard

## 1. Objectives

1. Show that each of the 22 checklist entries is detected (positive tests).
2. Show that correct code is not reported (negative tests — false-positive control).
3. Cover boundary and tricky situations (edge-case tests).
4. Verify the REST API: validation, error handling, timeouts, response format.
5. Verify the complete chain React → Express → Java with the real analyzer (end-to-end tests).
6. Verify the user interface manually with a checklist.

## 2. Test levels and tools

| Level | Tool | Location | Count |
|---|---|---|---|
| Unit tests — analyzer rules | JUnit 5 | `java-analyzer/src/test/java/com/codeguard/*AnalyzerTest.java` | 107 |
| Engine / integration tests in Java | JUnit 5 | `AnalysisEngineTest.java` | 18 |
| Compiler handling tests | JUnit 5 | `ExternalStaticImportTest.java` (10), `analyzer/CompilerFailureTest.java` (5) | 15 |
| Complexity measures | JUnit 5 | `ComplexityAnalyzerTest.java` | 10 |
| Self-check (CodeGuard on its own source) | JUnit 5 | `SelfCheckTest.java` | 3 |
| Unit tests — score and validation | Jest | `backend/tests/score.test.js` (25), `validation.test.js` (40) | 65 |
| Service tests — process handling | Jest with fake analyzer processes | `backend/tests/analyzerService.test.js` | 9 |
| API tests | Jest + Supertest (analyzer mocked) | `backend/tests/analysis.test.js` | 13 |
| End-to-end tests | Jest + Supertest with the **real Java JAR** | `backend/tests/integration.test.js` | 9 |
| Frontend unit and component tests | Vitest + Testing Library (jsdom) | `frontend/src/tests/*.test.{js,jsx}` | 42 |
| UI tests | Manual checklist (section 6) | this document | 23 items |

Jest counts include table-driven tests (`test.each`), so TC-SCORE-06, TC-VAL-05 and TC-VAL-06 each run several cases.

## 3. Test design technique

Every rule has at least one test of each kind:

| Kind | ID pattern | Example |
|---|---|---|
| Positive | `TC-<RULE>-P<n>` | TC-LOG-07-P1: `int r = 10 / 0;` → LOG-07 Critical, Definite |
| Negative | `TC-<RULE>-N<n>` | TC-LOG-07-N1: `if (count != 0) { avg = total / count; }` → no finding |
| Edge case | `TC-<RULE>-E<n>` | TC-LOG-07-E1: `10.0 / 0` → Medium (Infinity, no exception) |

Tests use small inline Java snippets (helper `TestSupport.inMethod`, which wraps statements in a
documented class so no unrelated QLT-02 findings appear) and assert the rule ID, line number, severity
and confidence. The engine tests use the files in `examples/`, so the examples shown in the
demonstration are tested automatically too.

The remaining test groups:

| Group | IDs | Purpose |
|---|---|---|
| Engine | TC-ENG-01 … 18 | empty input, clean examples (no false positives), every example covers its category, merging of compiler and AST findings, multiple classes, file name warning, code not executed, CRLF line endings, JSON fields, default settings, extremely deep nesting |
| Syntax extras | TC-SYN-INC-1, TC-SYN-SCAN-1 … 2, TC-SYN-CAP-1, TC-SYN-PARSER-1 … 4, TC-SYN-FIX-1 … 4, TC-SYN-DIAG-1 | partial analysis after syntax errors; delimiter scanner ignores strings and comments; cap of 15 syntax findings; fallback when the compiler is missing; regressions fixed during inspection |
| Compiler handling | TC-SYN-COMP-1 … 5, TC-CMP-EXT-1 … 10 | compiler crash becomes one finding at line 1; static imports and enum case labels from unavailable libraries are warnings, real errors still reported |
| Complexity | TC-CPX-01 … 10 | cyclomatic complexity of every kind of decision, nested code, ratings, the report of the 10 most complex methods, no measures after a syntax error |
| Self-check | TC-SELF-01 … 03 | CodeGuard analyzes its own source: no findings, classes up to 500 lines, methods up to complexity 15 |
| Score | TC-SCORE-01 … 18 | formula, boundaries 0/49/50/74/75/89/90/100, counts, duplicate removal, provisional flag, quality factors, defect density, pass-through of the method measures |
| Validation | TC-VAL-01 … 14 | defaults, empty/oversized code, limits inclusive, invalid and reserved file names (path traversal), control characters, setting ranges and boundaries, backend limits identical to the frontend limits |
| Service | TC-SRV-01 … 09 | stdin/stdout protocol, timeout, invalid output, crash, Java missing, JAR missing |
| API | TC-API-01 … 13 | all endpoints and HTTP status codes 200/400/404/413/422/500/503/504 |
| End-to-end | TC-INT-01 … 09 | real JAR: health, clean code = 100, partial analysis, all categories, score consistency, settings, no code execution, extremely deep nesting, density, factors and method measures from the real analyzer |
| Frontend | TC-FE-01 … 10 | display helpers and snippets, saved settings, API client, file name rules, source size limits, analyze and upload behaviour, summary with density and quality factors, details, report, Rules page |

## 4. How to run

From the `CodeGuard` folder (JDK 17+ and `JAVA_HOME` required):

```powershell
npm run test:java
```

```powershell
npm run test:backend
```

```powershell
npm run test:frontend
```

```powershell
npm test
```

`npm test` runs the Java, backend and frontend tests one after another.

The same steps run automatically in the pipeline `.github/workflows/ci.yml` on every push and pull request (see
[Configuration_Management.md](Configuration_Management.md), section 6).

`npm run test:backend` runs the end-to-end tests only when `java-analyzer/target/codeguard-analyzer.jar`
exists (otherwise they are skipped with a warning) — run `npm run build:analyzer` first.

## 5. Entry and exit criteria

- **Entry:** the code compiles (`npm run build:analyzer` succeeds), dependencies are installed.
- **Exit:** all automated tests pass; all manual UI items pass or have a documented reason.

## 6. Manual UI test checklist

Start the application with `npm run dev` and open http://localhost:5173.

| ID | Steps | Expected result |
|---|---|---|
| UI-01 | Open the page | Editor shows the clean example with syntax highlighting, line numbers, line and character count |
| UI-02 | Load each example from "Load Example…" and analyze | File name changes to the example's class; findings match the category of the example; clean and "resembles defects" examples give 0 findings |
| UI-03 | Upload a valid `.java` file | Code and file name appear in the editor |
| UI-04 | Upload a `.txt` file, a file named `.JAVA`, a file over 200,000 characters and a file with a null character | Message "Only .java files can be uploaded." for the first two; "The file was not loaded. ..." with the reason for the others; editor unchanged |
| UI-05 | Type `../evil.txt`, then `class.java` as file name | Field marked invalid, explanation shown (for `class.java` it names the reserved word), Analyze disabled |
| UI-06 | Click Clear | Editor empty, "0 lines", results cleared, Analyze disabled |
| UI-07 | Press Ctrl+Enter in the editor | Analysis starts; button shows "Analyzing..." and is disabled until the result arrives |
| UI-08 | Analyze the mixed example | Score ring, level, counts per severity and category, chart with Critical/High/Medium/Low labels, compilation and AST status, duration |
| UI-09 | Analyze "Missing closing brace" | SYN-01 finding; Compilation "Failed", AST analysis "Not possible", "Partial analysis", score labeled provisional |
| UI-10 | Use severity filter, category filter, search and sort | Table shows only matching rows; sorting by line orders ascending |
| UI-11 | Click "View details" | Editor scrolls to and highlights the line; details show location, confidence, code, explanation, suggestion; "Copy suggested code" copies the fix and shows "Copied" |
| UI-12 | Settings: enter 0 for nesting depth; then 1 and save; analyze; then Reset to Defaults and save | 0 → error and Save disabled; 1 → saved in localStorage, new QLT-04 finding; defaults restored |
| UI-13 | Change settings or code after analysis | Banner "The code, file name or settings changed…", summary greyed out, editor markers removed |
| UI-14 | Click "View and Export Report"; press Escape | Report with overview, distributions, findings, most complex methods, limitations; Escape closes it |
| UI-15 | In the report: "Download JSON"; "Print / Save as PDF" | JSON file `codeguard-report-<Class>.json` with settings, analysis and source; browser print dialog with only the report |
| UI-16 | Rules page, click each category | 22 entries (+ supplementary CMP-01), filter shows only the selected category |
| UI-17 | About page | Objective, course, approach, architecture, stack, limitations, team placeholders, AI note |
| UI-18 | Mobile width (375 px) | One column, no horizontal scrolling, navigation as icons |
| UI-19 | Stop the backend, click Analyze | Error "Cannot reach the CodeGuard backend…" |
| UI-20 | Start the backend without Java available | Banner "Java was not found by the backend…" |
| UI-21 | Analyze the mixed example; open the details of a finding | Summary shows "By quality factor" (four counts that add up to the number of defects) and "Defect density" in defects per KLOC with the weighted value; the details show the quality factor |
| UI-22 | Open the report of the mixed example, then of "Missing semicolon" | Overview has the defect density; section 4 lists the quality factors; section 6 lists the most complex methods with complexity, rating, code lines and nesting; for the syntax example it says the methods were not measured |
| UI-23 | Rules page | Every rule shows its quality factor; a block explains the four factors |

## 7. Risks

| Risk | Mitigation |
|---|---|
| Different JDK versions produce different compiler messages | Mapping uses the stable diagnostic codes (e.g. `compiler.err.cant.resolve`), not message text |
| False positives in heuristic rules | Negative tests and SafePatterns.java; uncertain cases labeled Potential |
| JVM start time makes tests slow | Jest timeout 60 s; analyzer typically answers in under 1 s |
