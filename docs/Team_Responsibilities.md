# Team Responsibilities — CodeGuard

> **Fill in before submission.** The names, student IDs and the final split below are placeholders.
> This document proposes a division of the code into five modules of similar size so that every member
> owns one part, can explain it in the discussion, and presents it in the video. Adjust it to reflect
> what each member actually did — do not submit contributions that did not happen.

## 1. Team members

| # | Name | Student ID | Module |
|---|---|---|---|
| 1 | [Student 1 name] | [ID] | Syntax and compiler analysis |
| 2 | [Student 2 name] | [ID] | Variable and data handling analysis |
| 3 | [Student 3 name] | [ID] | Logic and programming analysis |
| 4 | [Student 4 name] | [ID] | Maintainability analysis, quality score and report |
| 5 | [Student 5 name] | [ID] | Frontend, backend API and integration |

The same placeholders appear on the About page (`frontend/src/pages/About.jsx`) — update both.

## 2. Module ownership

### Member 1 — Syntax and compiler analysis (SYN-01, SYN-02, SYN-03, CMP-01)
- `java-analyzer/.../analyzer/CompilerAnalyzer.java` — in-memory compilation with the Java Compiler API, mapping of compiler diagnostics to rules
- `java-analyzer/.../analyzer/SyntaxAnalyzer.java` — syntax error mapping, follow-up error handling, example fixes
- `java-analyzer/.../util/DelimiterScanner.java` — brace and parenthesis counting outside strings and comments
- `java-analyzer/.../model/CompilerDiagnostic.java`
- Tests: `SyntaxAnalyzerTest.java` (14 tests)
- Examples: `SyntaxMissingSemicolon.java`, `SyntaxMissingBrace.java`, `SyntaxUnclosedString.java`, `SyntaxInvalidDeclaration.java`
- Must be able to explain: why `JavacTask.analyze()` never runs the code; why AST checks are skipped after a syntax error; `-XDshould-stop.ifError=FLOW`.

### Member 2 — Variable and data handling (VAR-01 … VAR-06)
- `java-analyzer/.../analyzer/VariableAnalyzer.java`
- `java-analyzer/.../util/AstUtils.java` (scope resolution, references), `TypeUtils.java` (types, narrowing)
- VAR mappings inside `CompilerAnalyzer.mapSemanticErrors` (together with Member 1)
- Tests: `VariableAnalyzerTest.java` (21 tests)
- Example: `VariableDefects.java`
- Must be able to explain: why VAR-01 and VAR-04 produce one finding; shadowing; why an unknown `PascalCase` name is a warning.

### Member 3 — Logic and programming (LOG-01 … LOG-07)
- `java-analyzer/.../analyzer/LogicAnalyzer.java`
- Tests: `LogicAnalyzerTest.java` (33 tests)
- Example: `LogicDefects.java`
- Must be able to explain: Definite vs. Potential; how loop exits are found (`AstUtils.hasLoopExit`); zero-state tracking for division by zero; limits of static analysis (halting problem).

### Member 4 — Maintainability, score and report (QLT-01 … QLT-06)
- `java-analyzer/.../analyzer/MaintainabilityAnalyzer.java`
- `backend/services/scoreService.js` — score formula, levels, counts, duplicate removal
- `frontend/src/components/ReportView.jsx`, `AnalysisSummary.jsx`, `SeverityChart.jsx`
- Tests: `MaintainabilityAnalyzerTest.java` (18 tests), `backend/tests/score.test.js`
- Example: `MaintainabilityIssues.java`
- Must be able to explain: how duplicates are normalized; how nesting is counted (else-if not counted); the score formula and why it is provisional after syntax errors.

### Member 5 — Frontend, backend and integration
- `backend/` — `app.js`, `server.js`, `routes/analysisRoutes.js`, `services/analyzerService.js`, `utils/validation.js`, `data/rules.js`
- `frontend/` — `App.jsx`, `pages/*`, `CodeEditor.jsx`, `IssuesTable.jsx`, `IssueDetails.jsx`, `SettingsDialog.jsx`, `services/analysisApi.js`
- `java-analyzer/.../Main.java`, `AnalysisEngine.java` (merging) — together with Members 1–4
- Root `package.json`, `scripts/maven.js`
- Tests: `validation.test.js`, `analyzerService.test.js`, `analysis.test.js`, `integration.test.js`, `AnalysisEngineTest.java`
- Must be able to explain: the request flow from button click to JSON response; `spawn` with `shell: false`; security limits; HTTP status codes.

## 3. Shared work (all members)

| Task | Suggested owner | Contributors |
|---|---|---|
| Software requirements | Member 5 | all |
| System design and UML diagrams | Member 1 | all |
| Test plan, manual UI checklist, test results | Member 4 | all |
| Traceability matrix | Member 2 | all |
| PowerPoint presentation | Member 3 | all |
| Video recording and editing | Member 5 | all speak in the video |

## 4. Presentation and video segments

See [Demo_Script.md](Demo_Script.md): each member presents their own module in the video.
