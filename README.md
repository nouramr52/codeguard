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
- Issues table with severity and category filters, search and sorting
- Details panel with the problematic code, explanation, suggestion and a copyable example fix
- Configurable thresholds (nesting depth, method length, parameters, duplicate block length)
- Printable report (Save as PDF from the browser's print dialog) and JSON export
- Rules page documenting every rule and its limitations; About page with architecture and team

## 2. Architecture

```
React frontend (Vite, port 5173)
        │  HTTP / JSON  (POST /api/analyze)
        ▼
Express REST API (Node.js, port 5000)  ── validation, score, duplicate removal
        │  child_process.spawn (no shell), JSON on stdin / stdout
        ▼
Java analysis engine (java-analyzer/target/codeguard-analyzer.jar)
        ├── CompilerAnalyzer  (javax.tools.JavaCompiler)
        ├── SyntaxAnalyzer
        ├── VariableAnalyzer, LogicAnalyzer, MaintainabilityAnalyzer  (JavaParser AST)
        └── AnalysisEngine merges the results
```

The detailed design (class, use case, sequence and data-flow diagrams) is in
[docs/System_Design.md](docs/System_Design.md).

## 3. Prerequisites

| Software | Version | Check with |
|---|---|---|
| Java JDK | **17 or newer** (a full JDK, not only a JRE — the compiler API is needed) | `java -version` and `javac -version` |
| Node.js | 18 or newer (tested with 22.15.0) | `node -v` |
| npm | comes with Node.js (tested with 10.9.2) | `npm -v` |

Maven does **not** need to be installed: the project contains the Maven Wrapper (`mvnw` / `mvnw.cmd`),
which downloads Maven 3.9.9 automatically the first time (internet access needed once).
An internet connection is also needed once for `npm install`. After that the application runs fully offline.

`JAVA_HOME` must point to the JDK folder (for example `C:\Program Files\Java\jdk-17`), or `java` must be on the `PATH`.

## 4. Installation and start (Windows, macOS, Linux)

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
| `npm test` | Run all automated tests |

### Running the analyzer on its own

```powershell
java -jar java-analyzer/target/codeguard-analyzer.jar examples/LogicDefects.java
```

prints the JSON result for one file. Without an argument the JAR reads a JSON request
(`{"filename": "...", "sourceCode": "...", "settings": {...}}`) from standard input.

## 5. REST API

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

Error responses: `400` invalid input, `413` request too large, `422` analyzer could not analyze the input,
`429` too many parallel analyses, `503` Java or analyzer JAR missing, `504` timeout (30 s), `500` internal error.

Limits: 200,000 characters, 5,000 lines, file name pattern `Name.java` (no folders, no `..`).

## 6. Quality score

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

## 7. Project structure

```
CodeGuard/
├── package.json             root scripts (setup, dev, test, build)
├── scripts/maven.js         runs the Maven Wrapper on Windows / macOS / Linux
├── examples/                10 example Java files used by the UI and the tests
├── java-analyzer/           Java 17 analysis engine (Maven project)
│   ├── pom.xml, mvnw, mvnw.cmd
│   └── src/main/java/com/codeguard/
│       ├── Main.java                   command-line entry point (JSON in, JSON out)
│       ├── analyzer/                   AnalysisEngine + 5 analyzers
│       ├── model/                      Issue, AnalysisRequest, AnalysisResult, AnalysisSettings, CompilerDiagnostic
│       └── util/                       AstUtils, TypeUtils, DelimiterScanner
│   └── src/test/java/com/codeguard/    JUnit 5 tests (102 test cases)
├── backend/                 Express REST API
│   ├── server.js, app.js
│   ├── routes/analysisRoutes.js
│   ├── services/analyzerService.js, scoreService.js
│   ├── utils/validation.js
│   ├── data/rules.js
│   └── tests/               Jest + Supertest tests (64 test cases)
├── frontend/                React + Vite + Tailwind application
│   └── src/ (pages, components, services, utils, data)
└── docs/                    requirements, design, tests, presentation and demo material
```

## 8. Documentation

| File | Content |
|---|---|
| [docs/Software_Requirements.md](docs/Software_Requirements.md) | Functional and non-functional requirements |
| [docs/System_Design.md](docs/System_Design.md) | Architecture, UML class / use case / sequence diagrams, data flow |
| [docs/Requirements_Traceability.md](docs/Requirements_Traceability.md) | Checklist entry → implementation → test cases |
| [docs/Test_Plan.md](docs/Test_Plan.md) | Test strategy and manual UI checklist |
| [docs/Test_Results.md](docs/Test_Results.md) | Actual results of the test runs |
| [docs/Team_Responsibilities.md](docs/Team_Responsibilities.md) | Module ownership for the five team members |
| [docs/Discussion_Guide.md](docs/Discussion_Guide.md) | Likely discussion questions and answers |
| [docs/Demo_Script.md](docs/Demo_Script.md) | 5–8 minute video script for five speakers |
| [docs/Presentation_Outline.md](docs/Presentation_Outline.md) | Slide-by-slide PowerPoint outline |

## 9. Troubleshooting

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

## 10. Known limitations

- One Java file per analysis; third-party libraries are not loaded.
- Static analysis only: defects that depend on runtime input are not found.
- LOG-04, LOG-06 and LOG-07 detect clearly defined local patterns only (documented on the Rules page);
  values that depend on runtime data are reported as *Potential* or not at all.
- After a syntax error, javac stops before type checking, so variable/logic/quality checks are skipped
  and the score is provisional.
- The quality score is an educational metric, not an industry standard.

## 11. Third-party libraries

All libraries are open source and installed through Maven or npm. No paid service and no external
analysis API is used; no data leaves the computer.

| Library | Version | Licence | Used for |
|---|---|---|---|
| JavaParser + Symbol Solver | 3.26.4 | Apache 2.0 / LGPL | Parsing Java into an AST, resolving types |
| Gson | 2.11.0 | Apache 2.0 | JSON input/output of the analyzer |
| JUnit Jupiter | 5.10.3 | EPL 2.0 | Analyzer tests |
| Express | 4.22.3 | MIT | REST API |
| Jest / Supertest | 29.7.0 / 7.3.2 | MIT | Backend and API tests |
| React / React DOM | 18.3.1 | MIT | User interface |
| React Router | 7.18.7 | MIT | Pages |
| Monaco Editor (+ @monaco-editor/react) | 0.52.2 (4.7.0) | MIT | Code editor |
| Recharts | 2.15.4 | MIT | Severity chart |
| Lucide React | 1.88.0 | ISC | Icons |
| Tailwind CSS | 4.1.18 | MIT | Styling |
| Vite | 6.4.6 | MIT | Frontend build tool |
| concurrently | 9.2.5 | MIT | Starting backend and frontend together |

The Java Compiler API (`javax.tools`) is part of the JDK.

## 12. AI assistance disclosure

This implementation was developed with the help of an AI coding assistant (Claude, by Anthropic),
which generated large parts of the code, tests and documentation based on the project specification.
The project team is responsible for reviewing, running and understanding all of the code and must be
able to explain every module during the discussion. The team should adapt this statement to the
course's rules on AI use before submission.
