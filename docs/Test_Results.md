# Test Results — CodeGuard

All numbers in this document come from real test runs on **7 December 2026**. Re-run the tests before
submission and update this file if the code changes.

## 1. Test environment

| Item | Value |
|---|---|
| Operating system | Windows 10 Pro (10.0.19045) |
| Java | OpenJDK 27 (`openjdk version "27" 2026-09-15`); analyzer compiled with `--release 17` |
| Maven | 3.9.9 through the Maven Wrapper |
| Node.js / npm | 22.15.0 / 10.9.2 |
| Browser for UI tests | Chromium-based browser pane of the development environment |

Not tested: macOS, Linux, JDK 17/21 (the code targets Java 17 and uses only standard APIs, but this was not run).

## 2. Automated tests — summary

| Suite | Command | Tests | Passed | Failed | Skipped |
|---|---|---|---|---|---|
| JUnit 5 (analyzer) | `npm run test:java` | 102 | 102 | 0 | 0 |
| Jest + Supertest (backend, incl. end-to-end) | `npm run test:backend` | 64 | 64 | 0 | 0 |
| **Total** | `npm test` | **166** | **166** | **0** | **0** |

`npm run build:analyzer` (Maven package) — BUILD SUCCESS.
`npm run build` (Vite production build) — succeeded in 16 s.

### 2.1 JUnit output (excerpt of `npm run test:java`)

```
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.AnalysisEngineTest
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.LogicAnalyzerTest
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.MaintainabilityAnalyzerTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.SyntaxAnalyzerTest
[INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0 -- in com.codeguard.VariableAnalyzerTest
[INFO] Tests run: 102, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  6.498 s
```

### 2.2 Jest output (excerpt of `npm run test:backend`)

```
PASS tests/integration.test.js (9.225 s)
PASS tests/analyzerService.test.js
PASS tests/analysis.test.js
PASS tests/validation.test.js
PASS tests/score.test.js
Test Suites: 5 passed, 5 total
Tests:       64 passed, 64 total
Time:        10.74 s
```

| File | Tests | Passed |
|---|---|---|
| `integration.test.js` (real Java JAR, end-to-end) | 7 | 7 |
| `analyzerService.test.js` | 9 | 9 |
| `analysis.test.js` (API, analyzer mocked) | 13 | 13 |
| `score.test.js` | 19 | 19 |
| `validation.test.js` | 16 | 16 |

### 2.3 Tests per rule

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

SYN-03 and LOG-05 have no separate "E" test; their tricky cases are covered by TC-SYN-03-N1 (constructors have no
return type and are valid) and TC-LOG-05-P2 (return missing on only one path).

## 3. Results for the example files

Analyzed through the real backend services and Java analyzer with default settings
(\* = provisional score because the analysis is partial).

| Example | Status | Findings | C / H / M / L | Score | Level | Rules found | Time |
|---|---|---|---|---|---|---|---|
| CleanCode.java | completed | 0 | 0/0/0/0 | 100 | Excellent | – | 927 ms |
| SafePatterns.java | completed | 0 | 0/0/0/0 | 100 | Excellent | – (no false positives) | 858 ms |
| SyntaxMissingSemicolon.java | partial | 1 | 0/1/0/0 | 92\* | Excellent | SYN-01 | 790 ms |
| SyntaxMissingBrace.java | partial | 1 | 0/1/0/0 | 92\* | Excellent | SYN-01 | 782 ms |
| SyntaxUnclosedString.java | partial | 2 | 0/2/0/0 | 84\* | Good | SYN-02 | 768 ms |
| SyntaxInvalidDeclaration.java | partial | 2 | 0/2/0/0 | 84\* | Good | SYN-03 | 805 ms |
| VariableDefects.java | completed | 6 | 0/3/2/1 | 67 | Needs Improvement | VAR-01 … VAR-06 | 851 ms |
| LogicDefects.java | completed | 13 | 2/5/4/2 | 12 | Poor | LOG-01 … LOG-07, VAR-01 | 879 ms |
| MaintainabilityIssues.java | completed | 16 | 0/0/0/16 | 84 | Good | QLT-01 … QLT-06 | 890 ms |
| MixedDefects.java | completed | 8 | 0/1/4/3 | 73 | Needs Improvement | VAR-01, VAR-06, LOG-01, LOG-03, LOG-06, LOG-07, QLT-02, QLT-03 | 907 ms |

All 22 checklist entries are detected by at least one example. Times include the start of the Java virtual machine.

## 4. Manual UI tests

Performed on 7 December 2026 with `npm run dev` in the browser pane. Some steps were driven by
browser automation; the method is noted where it differs from a normal user action.

| ID | Result | Notes |
|---|---|---|
| UI-01 | Pass | Clean example shown with highlighting; line/character counter |
| UI-02 | Pass (partly) | Clean, Mixed, Missing brace and Logic examples loaded and analyzed in the UI; all 10 examples verified through the API (section 3) |
| UI-03 | Pass | File injected into the hidden file input (browser automation cannot use the OS file dialog) |
| UI-04 | Pass | `.txt` file → "Only .java files can be uploaded." |
| UI-05 | Pass | `../evil.txt` → explanation shown, Analyze disabled |
| UI-06 | Pass | Editor empty, "0 lines", Analyze disabled |
| UI-07 | Pass | Ctrl+Enter started the analysis; button showed "Analyzing..." and was disabled |
| UI-08 | Pass | Mixed example: score 73, Needs Improvement, 0/1/4/3, chart, compilation successful, 0.93 s |
| UI-09 | Pass | Missing brace: SYN-01, Compilation Failed, AST analysis Not possible, Partial analysis, "Provisional - analysis incomplete" |
| UI-10 | Pass | Medium filter → 4 rows; + Logic → 3 rows; sort by line ascending; search "division" → 1 row |
| UI-11 | Pass | Line 42 highlighted in the editor; details shown; "Copy suggested code" copied the Javadoc template and showed "Copied" (clipboard call intercepted in the test) |
| UI-12 | Pass | 0 → "Must be between 1 and 10." and Save disabled; 1 → stored in localStorage, new QLT-04 finding at line 34; Reset to Defaults restored 3/30/5/4 |
| UI-13 | Pass | Outdated banner, greyed summary, editor markers removed |
| UI-14 | Pass | Report sections rendered; Escape closes the report (after fix, see section 5) |
| UI-15 | Pass (JSON) / Not verified (print) | JSON `codeguard-report-MixedDefects.json` contained settings, analysis (score 73, 8 findings) and source. The print dialog cannot be inspected by automation — check manually before the demo |
| UI-16 | Pass | 23 entries (22 + CMP-01); Variables filter shows VAR-01 … VAR-06 only |
| UI-17 | Pass | All sections present; team placeholders |
| UI-18 | Pass | 375 px: one column, no horizontal scrolling (after fix, see section 5) |
| UI-19 | Pass | Backend stopped → "Cannot reach the CodeGuard backend. Start it with "npm run dev" and try again." |
| UI-20 | Pass | Backend started without JAVA_HOME → banner "Java was not found by the backend…" |

Production mode (`npm run build` then `npm start`): `GET /`, `GET /rules` return the application,
`/api/health` reports the analyzer available, and `POST /api/analyze` returned a LOG-07 Critical finding for `10 / 0`.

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

## 6. Open points

- Print / Save as PDF should be checked manually once before the demonstration.
- `npm audit` reports advisories in development-only dependencies of Jest; the production dependencies have none.
- Only Windows 10 was used for testing.
