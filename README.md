# CodeGuard — Automated Java Code Quality Checker

CodeGuard is a web application that analyzes Java source code **without running it** and reports
programming errors, potential defects and code quality problems. Every finding has a severity, a
location (line and column), an explanation and a suggested fix. The tool covers all **22 checklist
entries** of Task 2 of the SWE314 project specification.

| | |
|---|---|
| Course | SWE314 — Software Quality Assurance and Evolution |
| Semester | Fall 2026–2027 |
| Instructor | Dr. Wafaa Samy |
| Team | 5 students (names and IDs: see [docs/Team_Responsibilities.md](docs/Team_Responsibilities.md)) |

---

## 1. Features

- Monaco code editor (the editor of VS Code) with Java syntax highlighting, line numbers and inline markers
- Paste code, upload a `.java` file, or load one of 10 built-in examples
- Hybrid static analysis: the real Java compiler (Java Compiler API) **and** an abstract syntax tree (JavaParser)
- 22 detection rules in 4 categories, with Definite / Potential confidence labels
- Quality score (0–100) with a severity chart and category breakdown
- Defect density (findings per 1,000 lines, also weighted by severity) and findings per McCall quality factor
  (correctness, reliability, maintainability, testability)
- Cyclomatic complexity, nesting and code lines of the most complex methods (in the report, not counted as defects)
- Issues table with severity and category filters, search and sorting
- Details panel with the problematic code, explanation, suggestion and a copyable example fix
- Configurable thresholds (nesting depth, method length, parameters, duplicate block length)
- Printable report (Save as PDF from the browser's print dialog) and JSON export
- Rules page documenting every rule and its limitations; About page with architecture and team

## 2. What CodeGuard looks for

The 22 checklist entries of the project specification, in four categories, plus CMP-01 for compiler errors that belong to no
entry (for example calling a method that does not exist). "Detected by" says whether the Java compiler, the syntax tree
(AST) or both find it. The Rules page of the application shows an example, the correction and the limitations of every rule.

| Rule | Finds | Detected by | Default severity | Quality factor |
|---|---|---|---|---|
| SYN-01 | Missing semicolons or brackets | Compiler | High | Correctness |
| SYN-02 | Unclosed parentheses, brackets or quotation marks | Compiler | High | Correctness |
| SYN-03 | Invalid variable or function declarations | Compiler | High | Correctness |
| CMP-01 | Other compilation errors (supplementary) | Compiler | High | Correctness |
| VAR-01 | Unused variables | AST | Low | Maintainability |
| VAR-02 | Undefined variables | Compiler | High | Correctness |
| VAR-03 | Uninitialized variables | Compiler + AST | High | Reliability |
| VAR-04 | Variable declared but never used | AST | Low | Maintainability |
| VAR-05 | Incorrect variable types | Compiler | High | Correctness |
| VAR-06 | Unsafe type conversions | Compiler + AST | Medium | Reliability |
| LOG-01 | Incorrect conditional expressions | AST | Medium | Correctness |
| LOG-02 | Dead code | Compiler + AST | High | Maintainability |
| LOG-03 | Empty conditional branches | AST | Medium | Correctness |
| LOG-04 | Infinite loops | AST | High | Reliability |
| LOG-05 | Missing return statements | Compiler + AST | High | Correctness |
| LOG-06 | Incorrect loop conditions | AST | High | Correctness |
| LOG-07 | Possible division by zero | AST | Critical | Reliability |
| QLT-01 | Duplicate code blocks | AST | Low | Maintainability |
| QLT-02 | Missing or insufficient comments and documentation | AST | Low | Maintainability |
| QLT-03 | Poor naming conventions | AST | Low | Maintainability |
| QLT-04 | Excessive nested conditions | AST | Low | Testability |
| QLT-05 | Functions that are too long | AST | Low | Maintainability |
| QLT-06 | Too many function parameters | AST | Low | Maintainability |

Findings that depend on runtime values are labeled *Potential*; the others are *Definite*. A finding can use a different
severity than the default when the situation is more or less serious.

## 3. Architecture

```
React frontend (Vite, port 5173)
        │  HTTP / JSON  (POST /api/analyze)
        ▼
Express REST API (Node.js, port 5000)  ── validation, score, defect density, quality factors, duplicate removal
        │  child_process.spawn (no shell), JSON on stdin / stdout
        ▼
Java analysis engine (java-analyzer/target/codeguard-analyzer.jar)
        ├── CompilerAnalyzer      (javax.tools.JavaCompiler)
        ├── SyntaxAnalyzer        (with DelimiterScanner)
        ├── VariableAnalyzer, MaintainabilityAnalyzer     (JavaParser AST)
        ├── LogicAnalyzer         (hands each node to six checkers: conditions, control flow,
        │                          empty branches, infinite loops, for loops, division)
        ├── ComplexityAnalyzer    (cyclomatic complexity, nesting and code lines per method; report only)
        └── AnalysisEngine        merges the results
```

How one analysis runs: the backend checks the request, starts the JAR and sends it the code on standard input. The engine
parses the code, lets the compiler check syntax, types and flow, runs the AST checks, merges duplicate findings and
returns JSON. The backend adds the score, the defect density and the counts per quality factor. The frontend shows the
result. Nothing is stored and nothing leaves the computer.

The detailed design (class, use case, sequence and data-flow diagrams) is in
[docs/System_Design.md](docs/System_Design.md).

## 4. Prerequisites

| Software | Version | Check with |
|---|---|---|
| Java JDK | **17 or newer** (a full JDK, not only a JRE — the compiler API is needed) | `java -version` and `javac -version` |
| Node.js | 18 or newer (tested with 22.16.0) | `node -v` |
| npm | comes with Node.js (tested with 10.9.2) | `npm -v` |

Maven does **not** need to be installed: the project contains the Maven Wrapper (`mvnw` / `mvnw.cmd`),
which downloads Maven 3.9.14 automatically the first time (internet access needed once).
An internet connection is also needed once for `npm install`. After that the application runs fully offline.

`JAVA_HOME` must point to the JDK folder (for example `C:\Program Files\Java\jdk-17`), or `java` must be on the `PATH`.

## 5. Installation and start (Windows, macOS, Linux)

Run these commands in the `CodeGuard` folder:

```powershell
npm install
```

```powershell
npm run setup
```

```powershell
npm run dev
```

Then open **http://localhost:5173** in a browser.

- `npm install` installs the root helper (`concurrently`).
- `npm run setup` installs the backend and frontend packages and builds the Java analyzer JAR with Maven.
- `npm run dev` starts the Express backend (port 5000) and the Vite frontend (port 5173) together. Stop both with `Ctrl+C`.

### Using the application

1. Open http://localhost:5173 (or http://localhost:5000 after `npm run build` and `npm start`).
2. Paste Java code into the editor, upload a `.java` file, or choose one of the 10 examples under "Load Example...".
3. Select **Analyze Code** (or press Ctrl+Enter). The summary shows the score, the number of findings per severity,
   category and quality factor, the defect density and the status of the analysis.
4. Select a row of the defect table to see the explanation, the suggested fix and a corrected example. The editor jumps to the line.
5. **Settings** changes the thresholds of the maintainability rules. **View and Export Report** opens a printable report
   (with the most complex methods) and a JSON download.

### All scripts

| Command | What it does |
|---|---|
| `npm run setup` | Install backend + frontend dependencies and build the analyzer JAR |
| `npm run build:analyzer` | Rebuild only the Java analyzer (`java-analyzer/target/codeguard-analyzer.jar`) |
| `npm run dev` | Start backend and frontend for development |
| `npm run build` | Production build of the frontend into `frontend/dist` |
| `npm start` | Start only the backend; it also serves `frontend/dist` if it exists (open http://localhost:5000) |
| `npm run test:java` | Run the JUnit 5 tests of the analyzer |
| `npm run test:backend` | Run the Jest + Supertest tests of the backend (includes end-to-end tests with the real JAR) |
| `npm run test:frontend` | Run the Vitest tests of the React application |
| `npm test` | Run all automated tests (Java, backend and frontend) |

### Running the analyzer on its own

```powershell
java -jar java-analyzer/target/codeguard-analyzer.jar examples/LogicDefects.java
```

prints the JSON result for one file. Without an argument the JAR reads a JSON request
(`{"filename": "...", "sourceCode": "...", "settings": {...}}`) from standard input.

## 6. REST API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/health` | Backend status, whether Java and the analyzer JAR are available |
| `GET` | `/api/rules` | The 4 categories, 23 rule descriptions (22 checklist entries + supplementary CMP-01) and default settings |
| `POST` | `/api/analyze` | Analyze one Java file |

Request body of `POST /api/analyze`:

```json
{
  "filename": "Main.java",
  "sourceCode": "public class Main { ... }",
  "settings": { "maxNestingDepth": 3, "maxMethodLines": 30, "maxParameters": 5, "minDuplicateStatements": 4 }
}
```

The result contains, besides the findings and the score, `metrics` (`linesOfCode`, `defectsPerKloc`,
`weightedDefectsPerKloc`), `factorCounts` (findings per quality factor), `methodCount` and `methodMetrics` (the 10 most
complex methods). For `MixedDefects.java` (59 lines, 8 findings) a real run gives:

```json
"metrics": { "linesOfCode": 59, "defectsPerKloc": 135.6, "weightedDefectsPerKloc": 457.6 },
"factorCounts": { "Correctness": 3, "Reliability": 2, "Maintainability": 3, "Testability": 0 }
```

Error responses: `400` invalid input, `404` unknown endpoint, `413` request too large, `422` analyzer could not analyze the input,
`429` too many parallel analyses, `502` invalid analyzer output, `503` Java or analyzer JAR missing, `504` timeout (30 s),
`500` internal error.

Limits: 200,000 characters, 5,000 lines (a final line break is not counted as a line), no control characters except
tab and line breaks, file name `Name.java` of at most 100 characters (no folders, no `..`, not a reserved Java word such as `class`).

## 7. Quality score

```
Quality Score = max(0, 100 − (Critical × 15 + High × 8 + Medium × 4 + Low × 1))
```

| Score | Level |
|---|---|
| 90–100 | Excellent |
| 75–89 | Good |
| 50–74 | Needs Improvement |
| 0–49 | Poor |

If the code has syntax errors, the AST-based checks cannot run; the score is then marked **provisional**.
The score is a custom educational metric defined by this project, **not an industry standard**.

### Other measures in the result

These are information about the code; they do not change the score.

- **Defect density:** findings per 1,000 lines (`defectsPerKloc`) and the penalty points of the formula above per
  1,000 lines (`weightedDefectsPerKloc`). A very small file gives a large number, so compare files of similar size.
- **Quality factors:** every rule is assigned to one of four McCall factors (see the rules table): *Correctness*,
  *Reliability*, *Maintainability* or *Testability*. The result counts the findings per factor.
- **Complexity:** McCabe's cyclomatic complexity of every method (1 plus the number of `if`, loops, `case` labels,
  `catch` clauses, `?:`, `&&` and `||`), rated Low (up to 10), Moderate (11 to 20), High (21 to 50) or Very high.
  The 10 most complex methods are listed in the report.

## 8. Project structure

```
CodeGuard/
├── package.json             root scripts (setup, dev, test, build)
├── scripts/maven.js         runs the Maven Wrapper on Windows / macOS / Linux
├── .github/workflows/ci.yml build and test on every push and pull request (Linux and Windows)
├── examples/                10 example Java files used by the UI and the tests
├── java-analyzer/           Java 17 analysis engine (Maven project)
│   ├── pom.xml, mvnw, mvnw.cmd, .mvn/wrapper/
│   └── src/main/java/com/codeguard/
│       ├── Main.java                   command-line entry point (JSON in, JSON out)
│       ├── analyzer/                   AnalysisEngine, Compiler/Syntax/Variable/Maintainability/ComplexityAnalyzer,
│       │                               LogicAnalyzer with its six checkers and LogicSupport
│       ├── model/                      Issue, AnalysisRequest, AnalysisResult, AnalysisSettings, CompilerDiagnostic, MethodMetric
│       └── util/                       AstUtils, TypeUtils, DelimiterScanner, CodeMetrics
│   └── src/test/java/com/codeguard/    JUnit 5 tests (153 test cases)
├── backend/                 Express REST API
│   ├── server.js, app.js
│   ├── routes/analysisRoutes.js
│   ├── services/analyzerService.js, scoreService.js
│   ├── utils/validation.js
│   ├── data/rules.js
│   └── tests/               Jest + Supertest tests (96 test cases)
├── frontend/                React + Vite + Tailwind application
│   └── src/ (pages, components, services, utils, data, tests: 42 Vitest test cases)
└── docs/                    requirements, design, tests, presentation and demo material
```

## 9. Documentation

| File | Content |
|---|---|
| [docs/Software_Requirements.md](docs/Software_Requirements.md) | Functional and non-functional requirements |
| [docs/System_Design.md](docs/System_Design.md) | Architecture, UML class / use case / sequence diagrams, data flow |
| [docs/Requirements_Traceability.md](docs/Requirements_Traceability.md) | Checklist entry → implementation → test cases |
| [docs/Test_Plan.md](docs/Test_Plan.md) | Test strategy and manual UI checklist |
| [docs/Test_Results.md](docs/Test_Results.md) | Actual results of the test runs |
| [docs/Configuration_Management.md](docs/Configuration_Management.md) | Managed items, change control, versions and releases, build steps, change log |
| [docs/Team_Responsibilities.md](docs/Team_Responsibilities.md) | Module ownership for the five team members |
| [docs/Discussion_Guide.md](docs/Discussion_Guide.md) | Likely discussion questions and answers |
| [docs/Demo_Script.md](docs/Demo_Script.md) | 5–8 minute video script for five speakers |
| [docs/Presentation_Outline.md](docs/Presentation_Outline.md) | Slide-by-slide PowerPoint outline |

## 10. Troubleshooting

| Problem | Solution |
|---|---|
| Red banner "Java was not found by the backend" | Install JDK 17+, set `JAVA_HOME` (or add `java` to `PATH`), then restart `npm run dev`. |
| Banner "The Java analyzer has not been built" / HTTP 503 | Run `npm run build:analyzer`. |
| `npm run build:analyzer` fails with "JAVA_HOME not found" | Set `JAVA_HOME` to the JDK folder. In PowerShell for the current window: `$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"` |
| "Cannot reach the CodeGuard backend" | The backend is not running or port 5000 is used by another program. Restart `npm run dev`; on Windows check with `netstat -ano | findstr :5000`. |
| Port 5173 is already in use | Vite then picks the next free port and prints it — open that address. |
| "The analysis took longer than 30 seconds" | Very large input. Split the file, or set `ANALYZER_TIMEOUT_MS` before starting the backend. |
| Warning "External libraries are not available" | CodeGuard analyzes one file without third-party libraries; such imports are reported as warnings, not defects. |
| Tests in `integration.test.js` are skipped | The JAR is missing; run `npm run build:analyzer` first. |

## 11. Known limitations

- One Java file per analysis; third-party libraries are not loaded.
- Static analysis only: defects that depend on runtime input are not found.
- LOG-04, LOG-06 and LOG-07 detect clearly defined local patterns only (documented on the Rules page);
  values that depend on runtime data are reported as *Potential* or not at all.
- After a syntax error, javac stops before type checking, so variable/logic/quality checks are skipped
  and the score is provisional.
- Code nested more than about 3,100 levels deep (with the 8 MB stack the server uses) cannot be turned into a syntax
  tree; the analysis is partial and says so.
- Calls into a library that is not available are not checked, including methods taken from a static import of it.
- The defect density of a very small file is large (one finding in 7 lines is 142.9 per KLOC); compare files of similar size.
- Verified on Windows 10 only. The Java and backend tests do not depend on the platform, but macOS and Linux were not run.
- The quality score is an educational metric, not an industry standard.

## 12. A run of the finished project

Output of `npm run build:analyzer`, `npm start` and a few requests against it (JDK 17, Windows 10):

```
GET /api/health
{"status":"ok","analyzer":{"available":true,"jarFound":true,"javaAvailable":true,
 "javaVersion":"openjdk version \"17.0.21.1\" 2026-11-17"}}

SyntaxMissingSemicolon.java   partial    score 92*  1 finding   SYN-01 line 4   Missing semicolon
MixedDefects.java             completed  score 73   8 findings  0 critical, 1 high, 4 medium, 3 low
CleanCode.java with a JUnit static import   completed, no compiler defect, 2 warnings
20,000 nested parentheses     HTTP 200, partial analysis, warning "nested too deeply"
class.java as file name       HTTP 400
                              (* provisional score: the AST checks could not run)
```

The ten example files give these results (details in [docs/Test_Results.md](docs/Test_Results.md)):

| Example | Status | Findings | Score |
|---|---|---|---|
| CleanCode, SafePatterns | completed | 0 | 100 |
| SyntaxMissingSemicolon, SyntaxMissingBrace | partial | 1 each | 92 (provisional) |
| SyntaxUnclosedString, SyntaxInvalidDeclaration | partial | 2 each | 84 (provisional) |
| VariableDefects | completed | 6 | 67 |
| LogicDefects | completed | 13 | 12 |
| MaintainabilityIssues | completed | 16 | 84 |
| MixedDefects | completed | 8 | 73 |

Each analysis takes 1.5 to 2.1 seconds, most of it the start of the Java virtual machine.

## 13. What changed since the first version

The first version (the initial commit) already detected all 22 checklist entries. This version keeps that
behaviour and fixes the problems that showed up when the tool was run on real input, on its own source code
and on a fresh clone. Same machine, same examples, same commands, before and after:

| | First version | Now |
|---|---|---|
| Automated tests | 166 (102 Java, 64 backend) | 291 (153 Java, 96 backend, 42 frontend) |
| Frontend tests | none | 42 (Vitest) |
| Java coverage (lines / branches) | 81.5 % / 61.5 % | 90.1 % / 72.7 % |
| CodeGuard run on its own main source | 51 findings: 17 methods over 30 lines, 5 deep nesting, 2 unsafe casts, 27 documentation and parameter notes | 1 finding: the six-argument constructor of `Issue`, a documented exception. A test (`SelfCheckTest`) fails if the code gets worse |
| Largest class / most complex method of CodeGuard | `LogicAnalyzer`, 1,042 lines / complexity 18 | 467 lines / complexity 15; `LogicAnalyzer` is split into six checkers |
| What a result contains | findings, score, counts per severity and category | also defects per KLOC, findings per McCall quality factor, and the 10 most complex methods |
| JUnit test files analyzed by CodeGuard | 85 false compiler defects (High) from static imports of JUnit | 0 defects; the missing library is reported as a warning |
| Build on a fresh clone | `mvnw` could not start (`.mvn/wrapper/` was not in the repository) | works |
| Compiler crash (`module m { }`) | HTTP 422 with a raw Java exception | one CMP-01 finding at line 1 |
| About 3,200 nested parentheses or more | HTTP 422 `java.lang.StackOverflowError` | partial analysis with a warning, HTTP 200 |
| File name `class.java`, null character in the code | accepted | rejected (HTTP 400, and the page blocks them first) |
| Size limits | frontend counted 204,800 bytes, backend 200,000 characters, 5,000-line limit off by one | same limits on both sides; a test fails if they drift apart |
| Examples: findings and scores | unchanged | unchanged (all 10 give the same results) |

What was done, in the order it was done:

1. **Baseline.** Ran every suite and measured coverage with JaCoCo before changing anything.
2. **Inspection.** Went through the 80 tracked files, ran CodeGuard on its own Java files, and sent 18 odd requests to the
   API (oversized bodies, bad JSON, reserved names, control characters, deep nesting, a module declaration,
   missing libraries, parallel requests). Nine defects were confirmed.
3. **Fixes.**
   - Syntax rules: `'{' expected` is reported as a missing opening brace, not a closing one; the JavaParser fallback
     classifies messages by found and expected token; compiler crashes and missing positions give a readable finding.
   - Input rules: reserved class names, control characters, matching limits in frontend and backend.
   - Static imports from libraries that are not available are warnings, like other missing imports.
   - Extremely deep nesting no longer ends the analysis with an error.
   - 17 methods longer than 30 lines were split and two unsafe casts removed. The analyzer's output on 33 Java
     files was compared before and after each step and never changed.
   - Lecture 9 applied to CodeGuard itself: `LogicAnalyzer` (1,042 lines) is now a dispatcher over six checker classes,
     the three most complex methods were simplified, long parameter lists shortened, missing Javadoc added.
     `SelfCheckTest` runs CodeGuard on its own source and fails on any finding, on a class over 500 lines or on a
     method above complexity 15.
   - Case labels of an enum from another file or an unavailable library were reported as undefined variables; they are
     warnings now (found by running CodeGuard on its own classes).
   - Lectures 3, 4 and 9 added to the product: defects per KLOC (error density, also weighted by severity), a McCall
     quality factor for every rule with the counts per factor, and a report of the most complex methods
     (cyclomatic complexity, nesting, code lines). These are information in the result and the report; the 22 rules and
     the score formula did not change.
   - Configuration management plan and a CI pipeline file (`docs/Configuration_Management.md`, `.github/workflows/ci.yml`).
   - The Maven wrapper properties file was added.
4. **Tests.** 125 new tests: 51 in Java (21 for syntax rules, 10 for static imports and enum labels, 10 for complexity
   measures, 5 for compiler failures, 3 self-checks, 2 for deep nesting), 32 in the backend (24 for validation, 6 for score,
   factors and density, 2 integration tests) and 42 in the frontend.
5. **Documents.** Requirements are rewritten with measurable criteria and test IDs; test plan, traceability matrix and
   test results match the current numbers.
6. **Manual UI checks.** The 23 checks of [docs/Test_Plan.md](docs/Test_Plan.md) were run in a browser against the built
   application; the three new ones for density, quality factors and complexity pass. Printing a report to PDF cannot be
   checked by automation.

## 14. Third-party libraries

All libraries are open source and installed through Maven or npm. No paid service and no external
analysis API is used; no data leaves the computer.

| Library | Version | Licence | Used for |
|---|---|---|---|
| JavaParser + Symbol Solver | 3.26.4 | Apache 2.0 / LGPL | Parsing Java into an AST, resolving types |
| Gson | 2.11.0 | Apache 2.0 | JSON input/output of the analyzer |
| JUnit Jupiter | 5.10.3 | EPL 2.0 | Analyzer tests |
| Express | 4.22.3 | MIT | REST API |
| Jest / Supertest | 29.7.0 / 7.3.2 | MIT | Backend and API tests |
| Vitest, jsdom, Testing Library | 4.1.12, 29.1.1, 16.3.3 | MIT | Frontend tests |
| React / React DOM | 18.3.1 | MIT | User interface |
| React Router | 7.18.7 | MIT | Pages |
| Monaco Editor (+ @monaco-editor/react) | 0.52.2 (4.7.0) | MIT | Code editor |
| Recharts | 2.15.4 | MIT | Severity chart |
| Lucide React | 1.88.0 | ISC | Icons |
| Tailwind CSS | 4.1.18 | MIT | Styling |
| Vite | 6.4.6 | MIT | Frontend build tool |
| concurrently | 9.2.5 | MIT | Starting backend and frontend together |

The Java Compiler API (`javax.tools`) is part of the JDK.

## 15. AI assistance disclosure

This implementation was developed with the help of an AI coding assistant (Claude, by Anthropic),
which generated large parts of the code, tests and documentation based on the project specification.
The project team is responsible for reviewing, running and understanding all of the code and must be
able to explain every module during the discussion. The team should adapt this statement to the
course's rules on AI use before submission.
