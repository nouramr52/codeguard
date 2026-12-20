# Test Results — CodeGuard

All numbers in this document come from real test runs of the current code: the automated tests (section 2), the
example results (section 3) and the manual UI checks (section 4), which were run in the browser pane against the built
application. Re-run the tests before submission and update this file if the code changes.

## 1. Test environment

| Item | Value |
|---|---|
| Operating system | Windows 10 Pro (10.0.19045) |
| Java | Eclipse Temurin 17.0.21.1 (`openjdk version "17.0.21.1" 2026-11-17`); analyzer compiled with `--release 17` |
| Maven | 3.9.14 through the Maven Wrapper (`.mvn/wrapper/maven-wrapper.properties`) |
| Node.js / npm | 22.16.0 / 10.9.2 |
| Browser for UI tests | Chromium-based browser pane of the development environment |

Not tested: macOS, Linux, JDK 21 or newer. An earlier run on the same machine used OpenJDK 27 (102 + 64 tests, all passing).

## 2. Automated tests — summary

| Suite | Command | Tests | Passed | Failed | Skipped |
|---|---|---|---|---|---|
| JUnit 5 (analyzer) | `npm run test:java` | 153 | 153 | 0 | 0 |
| Jest + Supertest (backend, incl. end-to-end) | `npm run test:backend` | 96 | 96 | 0 | 0 |
| Vitest + Testing Library (frontend) | `npm run test:frontend` | 42 | 42 | 0 | 0 |
| **Total** | `npm test` | **291** | **291** | **0** | **0** |

`npm run build:analyzer` (Maven package) — BUILD SUCCESS.
`npm run build` (Vite production build) — succeeded in 28 s.

Java coverage measured with JaCoCo 0.8.12 (run from the command line, not part of the build):
lines 1,862 of 2,067 (90.1 %), branches 1,348 of 1,854 (72.7 %). Backend and frontend coverage is not measured.

### 2.1 JUnit output (excerpt of `npm run test:java`)

```
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.AnalysisEngineTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.ExternalStaticImportTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.ComplexityAnalyzerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.SelfCheckTest
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.LogicAnalyzerTest
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.MaintainabilityAnalyzerTest
[INFO] Tests run: 35, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.SyntaxAnalyzerTest
[INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.VariableAnalyzerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.analyzer.CompilerFailureTest
[INFO] Tests run: 153, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### 2.2 Jest output (excerpt of `npm run test:backend`)

```
PASS tests/integration.test.js (9.225 s)
PASS tests/analyzerService.test.js
PASS tests/analysis.test.js
PASS tests/validation.test.js
PASS tests/score.test.js
Test Suites: 5 passed, 5 total
Tests:       96 passed, 96 total
```

| File | Tests | Passed |
|---|---|---|
| `integration.test.js` (real Java JAR, end-to-end) | 9 | 9 |
| `analyzerService.test.js` | 9 | 9 |
| `analysis.test.js` (API, analyzer mocked) | 13 | 13 |
| `score.test.js` | 25 | 25 |
| `validation.test.js` | 40 | 40 |

### 2.3 Vitest output (excerpt of `npm run test:frontend`)

```
 Test Files  6 passed (6)
      Tests  42 passed (42)
```

| File | Tests | Passed |
|---|---|---|
| `issueUtils.test.js` (TC-FE-01, 02) | 7 | 7 |
| `settings.test.js` (TC-FE-03) | 5 | 5 |
| `analysisApi.test.js` (TC-FE-04) | 4 | 4 |
| `Analyzer.test.jsx` (TC-FE-05 … 07: file name rules, size limits, upload) | 18 | 18 |
| `results.test.jsx` (TC-FE-08, 09: density, quality factors, report, details) | 7 | 7 |
| `rules.test.jsx` (TC-FE-10: quality factors on the Rules page) | 1 | 1 |

The Monaco editor is replaced by a text area in these tests, because it needs a real browser.

### 2.4 Tests per rule

| Rule | Positive | Negative | Edge | Result |
|---|---|---|---|---|
| SYN-01 | 2 | 1 | 1 (+2 extra) | Pass |
| SYN-02 | 2 | 1 | 1 | Pass |
| SYN-03 | 3 | 1 | – | Pass |
| VAR-01 / VAR-04 | 2 | 1 | 3 | Pass |
| VAR-02 | 1 | 1 | 2 | Pass |
| VAR-03 | 1 | 1 | 2 | Pass |
| VAR-05 | 1 | 1 | 1 | Pass |
| VAR-06 | 2 | 1 | 1 | Pass |
| LOG-01 | 4 | 1 | 1 | Pass |
| LOG-02 | 2 | 1 | 1 | Pass |
| LOG-03 | 2 | 1 | 1 | Pass |
| LOG-04 | 2 | 1 | 2 | Pass |
| LOG-05 | 2 | 1 | – | Pass |
| LOG-06 | 3 | 1 | 1 | Pass |
| LOG-07 | 3 | 1 | 2 | Pass |
| QLT-01 … QLT-06 | 1 each | 1 each | 1 each | Pass |

The table shows the counts of the first version of the tests. Since then, more tests were added for SYN-01 to SYN-03 (TC-SYN-01-P3 … TC-SYN-03-P5,
TC-SYN-PARSER-1 … 4, TC-SYN-FIX-1 … 4), for compiler failures (TC-SYN-COMP-1 … 5) and for external static imports (TC-CMP-EXT-1 … 7).

SYN-03 and LOG-05 have no separate "E" test; their tricky cases are covered by TC-SYN-03-N1 (constructors have no
return type and are valid) and TC-LOG-05-P2 (return missing on only one path).

### 2.5 Fresh copy of the repository

The steps of the pipeline in `.github/workflows/ci.yml` were run in a new folder that contained only the files of the
repository (no `node_modules`, no `target`, no `dist`): `npm ci` in the root, `backend` and `frontend`,
`npm run build:analyzer`, `npm test`, `npm run build`, and `npm audit --omit=dev` for `backend` and `frontend`.
Result: all steps succeeded; 153 + 96 + 42 tests passed; both audits report 0 vulnerabilities. The pipeline itself
has not run on GitHub (Linux was not tested).

## 3. Results for the example files

Analyzed through the real backend services and Java analyzer with default settings
(\* = provisional score because the analysis is partial).

| Example | Status | Findings | C / H / M / L | Score | Level | Rules found | Time |
|---|---|---|---|---|---|---|---|
| CleanCode.java | completed | 0 | 0/0/0/0 | 100 | Excellent | – | 2053 ms |
| SafePatterns.java | completed | 0 | 0/0/0/0 | 100 | Excellent | – (no false positives) | 1789 ms |
| SyntaxMissingSemicolon.java | partial | 1 | 0/1/0/0 | 92\* | Excellent | SYN-01 | 1558 ms |
| SyntaxMissingBrace.java | partial | 1 | 0/1/0/0 | 92\* | Excellent | SYN-01 | 1627 ms |
| SyntaxUnclosedString.java | partial | 2 | 0/2/0/0 | 84\* | Good | SYN-02 | 1528 ms |
| SyntaxInvalidDeclaration.java | partial | 2 | 0/2/0/0 | 84\* | Good | SYN-03 | 1597 ms |
| VariableDefects.java | completed | 6 | 0/3/2/1 | 67 | Needs Improvement | VAR-01 … VAR-06 | 2011 ms |
| LogicDefects.java | completed | 13 | 2/5/4/2 | 12 | Poor | LOG-01 … LOG-07, VAR-01 | 1943 ms |
| MaintainabilityIssues.java | completed | 16 | 0/0/0/16 | 84 | Good | QLT-01 … QLT-06 | 1865 ms |
| MixedDefects.java | completed | 8 | 0/1/4/3 | 73 | Needs Improvement | VAR-01, VAR-06, LOG-01, LOG-03, LOG-06, LOG-07, QLT-02, QLT-03 | 2028 ms |

All 22 checklist entries are detected by at least one example. Times include the start of the Java virtual machine.

## 4. Manual UI tests

Performed with the built application (`npm run build`, then `npm start`) in the browser pane. Some steps were driven by
browser automation; the method is noted where it differs from a normal user action.

| ID | Result | Notes |
|---|---|---|
| UI-01 | Pass | Clean example shown with highlighting; line/character counter |
| UI-02 | Pass | All 10 examples loaded and analyzed in the UI; file name, score and counts match section 3; editor markers shown for the syntax examples |
| UI-03 | Pass | File injected into the hidden file input (browser automation cannot use the OS file dialog) |
| UI-04 | Pass | `.txt` file and `Upper.JAVA` (capital letters) → "Only .java files can be uploaded."; a file of 200,010 characters → "The file was not loaded. The code is longer than 200,000 characters."; a file with a null character → "The file was not loaded. The code contains control characters ..."; the editor stayed unchanged each time |
| UI-05 | Pass | `../evil.txt` → explanation shown, Analyze disabled; `class.java` → "\"class\" is a reserved Java word and cannot be a class name...", Analyze disabled |
| UI-06 | Pass | Editor empty, "0 lines", file name back to `Main.java`, results and notices cleared, Analyze disabled |
| UI-07 | Pass | Ctrl+Enter started the analysis; button showed "Analyzing..." and was disabled |
| UI-08 | Pass | Mixed example: score 73, Needs Improvement, 0/1/4/3, chart, compilation successful, 2.03 s; summary with the quality factor counts and the defect density (re-checked with the metrics, see UI-21) |
| UI-09 | Pass | Missing brace: SYN-01, Compilation Failed, AST analysis Not possible, Partial analysis, "Provisional - analysis incomplete" |
| UI-10 | Pass | Medium filter → 4 rows; + Logic → 3 rows; sort by line ascending; search "division" → 1 row |
| UI-11 | Pass | LOG-07 finding: line 38 highlighted in the editor; details show location, confidence, code, explanation, suggestion; "Copy suggested code" copied the corrected example and showed "Copied" (clipboard call intercepted in the test) |
| UI-12 | Pass | 0 → "Must be between 1 and 10." and Save disabled; 1 → stored in localStorage, new QLT-04 finding at line 34; Reset to Defaults restored 3/30/5/4 |
| UI-13 | Pass | Outdated banner, greyed summary, editor markers removed |
| UI-14 | Pass | Report with overview, severity, category and quality factor tables, defects, most complex methods and limitations rendered; Escape closes the report (after fix, see section 5) |
| UI-15 | Pass (JSON) / Not verified (print) | JSON `codeguard-report-MixedDefects.json` contained settings, analysis (score 73, 8 findings) and source (1,417 characters). The download itself was intercepted so that nothing was saved. The print dialog cannot be inspected by automation — check manually before the demo |
| UI-16 | Pass | 23 entries (22 + CMP-01); Variables filter shows VAR-01 … VAR-06 only; each rule shows its quality factor (re-checked, see UI-23) |
| UI-17 | Pass | Sections: objective, course, approach, architecture, technology stack, limitations, team, development note; team placeholders |
| UI-18 | Pass | 375 px: one column, no horizontal scrolling (after fix, see section 5) |
| UI-19 | Pass | Backend stopped → "Cannot reach the CodeGuard backend. Start it with "npm run dev" and try again." |
| UI-20 | Pass | Backend started with `JAVA_HOME` unset and no Java on `PATH` → banner "Java was not found by the backend…" |
| UI-21 | Pass | Mixed example: "By quality factor" Correctness 3, Reliability 2, Maintainability 3, Testability 0 (adds up to the 8 defects); "Defect density" 135.6 per KLOC (weighted 457.6); details of LOG-06 show "Quality factor: Correctness" |
| UI-22 | Pass | Report of the mixed example: defect density in the overview, section 4 "Quality factor distribution", section 6 lists the 4 methods with complexity (largest 3), rating, code lines and nesting. Report of "Missing semicolon": "Methods were not measured because the code could not be converted into a syntax tree." |
| UI-23 | Pass | All 23 rules show their quality factor (for example SYN-01 Correctness, LOG-07 Reliability, QLT-04 Testability); the block "Quality factors" explains the four factors |

Production mode (`npm run build` then `npm start`): `GET /`, `GET /rules` and `GET /about` return the application, no banner is shown
when Java and the analyzer are available, and all 10 examples were analyzed through it.

## 5. Defects found during testing and fixed

| # | Found by | Problem | Fix |
|---|---|---|---|
| 1 | JUnit | Variables named `unused…` were exempt from VAR-01 | Exemption removed |
| 2 | JUnit | `while (i < 10)` with `println(i)` not reported as infinite loop | Primitive variables passed to methods can no longer be modified there |
| 3 | JUnit | LOG-06 "loop never executes" unreachable because of check order | Checks reordered |
| 4 | JUnit | Wrong nesting depth for some structures | Nesting counted from ancestors |
| 5 | JUnit | Javadoc fix template added `@return` for `void` methods | Template built from real parameters and return type |
| 6 | JUnit | External class `StringUtils` reported as undefined variable | Unknown PascalCase names become a warning |
| 7 | Integration test | Stale analyzer JAR missed VAR-01 | Clean rebuild; integration tests detect this situation |
| 8 | Manual UI | Editor said 60 lines, summary 59 (final line break) | Editor counts like the analyzer |
| 9 | Manual UI | Escape did not close the report (Monaco keeps the key event) | Capture-phase key listener in report and settings dialog |
| 10 | Manual UI | Severity chart hid "Critical" and "Medium" labels | All axis labels forced |
| 11 | Manual UI | Navigation bar overflowed at 375 px | Icon-only navigation on small screens |
| 12 | `npm test` | `scripts/maven.js` could not start `mvnw.cmd` on Windows | Full, quoted path of the wrapper |
| 13 | `npm audit` | Advisories in express 4.21.2 (qs), vite 6.4.1, react-router-dom 6, concurrently 9.2.1 (shell-quote) | Upgraded to express 4.22.3, vite 6.4.6, react-router-dom 7.18.7, concurrently 9.2.5 |
| 14 | Inspection (CodeGuard run on its own tests) | A static import from a library that is not available (for example JUnit) gave two High findings (85 on the project's own test files) | Treated like other external dependencies: a warning, not a defect (TC-CMP-EXT-1 … 7) |
| 15 | API probe | A compiler crash (`module m { }`) returned a raw Java exception text with HTTP 422 | One CMP-01 finding at line 1 with a readable message (TC-SYN-COMP-1 … 5) |
| 16 | API probe | `class.java` was accepted as a file name | Reserved Java words rejected in backend and frontend (TC-VAL-09, TC-FE-05) |
| 17 | API probe | A null character in the source was accepted | Control characters rejected (TC-VAL-10, TC-FE-06) |
| 18 | Inspection | Frontend limits differed from the backend (204,800 bytes against 200,000 characters; 5,000-line off-by-one; no file name length check) | Same limits everywhere; TC-VAL-11 … 14 fail if the two sides drift apart |
| 19 | Inspection | 17 methods were longer than 30 lines (for example `mapSyntaxError`); two unsafe narrowing casts | Methods split, casts replaced; output on 33 Java files compared before and after (0 differences) |
| 20 | Fresh-clone check | `java-analyzer/.mvn/wrapper/` was missing, so the Maven wrapper could not start | `maven-wrapper.properties` added |
| 21 | API probe | Code nested more than about 3,100 levels ended the analysis with HTTP 422 and the raw text "Internal analyzer error: java.lang.StackOverflowError" | The engine catches the overflow of the parser: partial analysis with a "nested too deeply" warning (TC-ENG-17, TC-INT-08) |
| 22 | Own source scan | Case labels of an enum that comes from another file or an unavailable library (`case ACTIVE:`) were reported as undefined variables | Warnings, not defects, when a missing type is present; a misspelled label of an enum in the same file is still reported (TC-CMP-EXT-8 … 10) |
| 23 | Self-check | CodeGuard analyzed on its own source: 26 findings, a 1,042-line class, 3 methods above complexity 15 | Classes split by rule group, methods simplified, parameter lists shortened, Javadoc added; `SelfCheckTest` now enforces it (TC-SELF-01 … 03) |

## 6. Open points

- Print / Save as PDF should be checked manually once before the demonstration.
- UI-01 to UI-07, UI-09 to UI-13, UI-15 and UI-17 to UI-20 were run before the metrics were added. The metrics changed only the summary, the details panel, the report and the Rules page, so these results were not repeated except where the table says "re-checked".
- `npm audit`: backend 0 vulnerabilities in the production dependencies (`--omit=dev`); with the development dependencies it reports 18 moderate ones, all from one advisory in `glob` (versions up to 14.0.5, a path-pattern bypass) that reaches the tests through Jest 29.7.0. `npm audit fix --force` would only offer Jest 25, an older release, so nothing was changed. Frontend: 0 vulnerabilities.
- Code that uses a library CodeGuard does not have is analyzed without that library; calls into it are not checked.
- Only Windows 10 was used for testing.
