# Requirements Traceability Matrix — CodeGuard

Every checklist entry of Task 2 is linked to the code that implements it, the automated tests that
verify it, and the example file that demonstrates it. Test IDs are the IDs in the `@DisplayName`
(JUnit) or test name (Jest) of the real test files. Status refers to the latest test run
documented in [Test_Results.md](Test_Results.md).

Test files:
`java-analyzer/src/test/java/com/codeguard/{SyntaxAnalyzerTest, VariableAnalyzerTest, LogicAnalyzerTest, MaintainabilityAnalyzerTest, AnalysisEngineTest, ExternalStaticImportTest, ComplexityAnalyzerTest, SelfCheckTest}.java`,
`java-analyzer/src/test/java/com/codeguard/analyzer/CompilerFailureTest.java`,
`backend/tests/{score, validation, analyzerService, analysis, integration}.test.js`,
`frontend/src/tests/{issueUtils, settings, analysisApi}.test.js`, `frontend/src/tests/{Analyzer, results, rules}.test.jsx`.

## 1. Detection rules (22 checklist entries)

| Rule | Checklist entry | Implementation | Unit tests (JUnit) | End-to-end tests | Example file | Status |
|---|---|---|---|---|---|---|
| SYN-01 | Missing semicolons or brackets | `SyntaxAnalyzer.mapExpectedToken`, `mapExpectedDelimiter`, `missingBraceIssue`; `DelimiterScanner` | TC-SYN-01-P1 … P5, N1, E1, E2; TC-SYN-INC-1; TC-SYN-SCAN-1, 2; TC-SYN-PARSER-1 … 4 | TC-ENG-04, TC-INT-03 | SyntaxMissingSemicolon.java, SyntaxMissingBrace.java | Pass |
| SYN-02 | Unclosed parentheses, brackets or quotation marks | `SyntaxAnalyzer.mapLiteralError` (unclosed string / char / comment / text block), `mapIllegalStart`, `mapExpectedDelimiter` (`')' expected`) | TC-SYN-02-P1 … P6, N1, E1; TC-SYN-FIX-1 … 4 | TC-ENG-04 | SyntaxUnclosedString.java | Pass |
| SYN-03 | Invalid variable or function declarations | `SyntaxAnalyzer.mapStatementError`, `mapStructureError` (`not.stmt`, `invalid.meth.decl.ret.type.req`, `<identifier> expected`); `CompilerAnalyzer.mapSemanticErrors` (`already.defined`) | TC-SYN-03-P1, P2, P3, N1 | TC-ENG-04 | SyntaxInvalidDeclaration.java | Pass |
| VAR-01 | Unused variables | `VariableAnalyzer.checkUnusedVariable` (finding covers VAR-04) | TC-VAR-01-P1, P2, N1, E1, E2, E3 | TC-ENG-05, TC-ENG-11, TC-INT-04 | VariableDefects.java, MixedDefects.java | Pass |
| VAR-02 | Undefined variables | `CompilerAnalyzer.mapSemanticErrors` (`cant.resolve` → variable) | TC-VAR-02-P1, N1, E1, E2 | TC-ENG-05 | VariableDefects.java | Pass |
| VAR-03 | Uninitialized variables (where detectable) | `CompilerAnalyzer` (`var.might.not.have.been.initialized`); fallback `VariableAnalyzer.checkUninitializedVariable` | TC-VAR-03-P1, N1, E1, E2 | TC-ENG-05, TC-ENG-10 | VariableDefects.java | Pass |
| VAR-04 | Variable declared but never used | Same finding as VAR-01 (`relatedRules` contains VAR-04) | TC-VAR-01-P1 (asserts VAR-04 is covered) | TC-ENG-05 | VariableDefects.java | Pass |
| VAR-05 | Incorrect variable types | `CompilerAnalyzer.mapSemanticErrors` (`prob.found.req`, `incomparable.types`, `operator.cant.be.applied`) | TC-VAR-05-P1, N1, E1 | TC-ENG-05 | VariableDefects.java | Pass |
| VAR-06 | Unsafe type conversions | `CompilerAnalyzer` (possible lossy conversion); `VariableAnalyzer.checkUnsafeCast` (explicit narrowing casts) | TC-VAR-06-P1, P2, N1, E1 | TC-ENG-05 | VariableDefects.java, MixedDefects.java | Pass |
| LOG-01 | Incorrect conditional expressions | `LogicAnalyzer.checkCondition`, `checkConstantIfCondition`, `checkSelfComparison`, `checkStringReferenceComparison`, `findContradiction` | TC-LOG-01-P1, P2, P3, P4, N1, E1 | TC-ENG-06 | LogicDefects.java, MixedDefects.java | Pass |
| LOG-02 | Dead code | `CompilerAnalyzer` (`unreachable.stmt`); `LogicAnalyzer.checkStatementsAfterJump`, `checkConstantIfCondition` (`if (false)`) | TC-LOG-02-P1, P2, N1, E1 | TC-ENG-06, TC-ENG-10 | LogicDefects.java | Pass |
| LOG-03 | Empty conditional branches | `LogicAnalyzer.checkEmptyBranches` | TC-LOG-03-P1, P2, N1, E1 | TC-ENG-06 | LogicDefects.java, MixedDefects.java | Pass |
| LOG-04 | Infinite loops (static) | `LogicAnalyzer.checkInfiniteLoop`, `AstUtils.hasLoopExit` | TC-LOG-04-P1, P2, N1, E1, E2 | TC-ENG-06 | LogicDefects.java | Pass |
| LOG-05 | Missing return statements | `CompilerAnalyzer` (`missing.ret.stmt`); fallback `LogicAnalyzer.checkMissingReturn` | TC-LOG-05-P1, P2, N1 | TC-ENG-06 | LogicDefects.java | Pass |
| LOG-06 | Incorrect loop conditions | `LogicAnalyzer.checkForLoop` (wrong direction, never executes, skips exit value, off-by-one `<= length`) | TC-LOG-06-P1, P2, P3, N1, E1 | TC-ENG-06 | LogicDefects.java, MixedDefects.java | Pass |
| LOG-07 | Possible division by zero | `LogicAnalyzer.checkDivisionByZero`, `zeroStateAt`, `isGuarded` | TC-LOG-07-P1, P2, P3, N1, E1, E2 | TC-ENG-06, TC-ENG-15 | LogicDefects.java, MixedDefects.java | Pass |
| QLT-01 | Duplicate code blocks | `MaintainabilityAnalyzer.checkDuplicateCode` | TC-QLT-01-P1, N1, E1 | TC-ENG-07 | MaintainabilityIssues.java | Pass |
| QLT-02 | Missing or insufficient documentation | `MaintainabilityAnalyzer.checkDocumentation`, `checkJavadoc` | TC-QLT-02-P1, N1, E1 | TC-ENG-07 | MaintainabilityIssues.java, MixedDefects.java | Pass |
| QLT-03 | Poor naming conventions | `MaintainabilityAnalyzer.checkNaming` | TC-QLT-03-P1, N1, E1 | TC-ENG-07, TC-ENG-11 | MaintainabilityIssues.java, MixedDefects.java | Pass |
| QLT-04 | Excessive nested conditions | `MaintainabilityAnalyzer.checkNesting`, `nestingDepth` | TC-QLT-04-P1, N1, E1 | TC-ENG-07, TC-INT-06 | MaintainabilityIssues.java | Pass |
| QLT-05 | Functions that are too long | `MaintainabilityAnalyzer.checkMethodLength`, `countCodeLines` | TC-QLT-05-P1, N1, E1 | TC-ENG-07 | MaintainabilityIssues.java | Pass |
| QLT-06 | Too many function parameters | `MaintainabilityAnalyzer.checkParameterCount` | TC-QLT-06-P1, N1, E1 | TC-ENG-07 | MaintainabilityIssues.java | Pass |

P = positive test (defect must be found), N = negative test (correct code must not be reported),
E = edge case. False-positive protection for all rules together: TC-ENG-02 (CleanCode.java) and
TC-ENG-03 (SafePatterns.java) must produce zero findings.

## 2. Functional requirements

| Req. | Description (short) | Implementation | Verification |
|---|---|---|---|
| FR-01 | Code editor | `CodeEditor.jsx` (Monaco) | Manual UI-01 |
| FR-02 | Upload `.java` | `Analyzer.jsx` `handleUpload` | TC-FE-07; Manual UI-03, UI-04 |
| FR-03 | Built-in examples | `frontend/src/data/examples.js`, `examples/` | Manual UI-02; TC-ENG-02..08 |
| FR-04 | File name validation | `Analyzer.jsx`, `validation.js` | TC-VAL-05, 05b, 09, 09b, 12, 13, TC-API-05, TC-FE-05; Manual UI-05 |
| FR-05 | Clear editor and results | `Analyzer.jsx` | Manual UI-06 |
| FR-06 | Line / character counter | `Analyzer.jsx` | Manual UI-01 |
| FR-07 | Analyze button / Ctrl+Enter, disabled states | `Analyzer.jsx`, `CodeEditor.jsx` | Manual UI-06, UI-07 |
| FR-08 | 22 rules | Java analyzers | Section 1 above |
| FR-09 | Finding fields | `Issue.java` | TC-ENG-09, TC-ENG-15, TC-API-03 |
| FR-10 | No duplicate findings | `AnalysisEngine.mergeAndNumber`, `scoreService.removeDuplicateIssues` | TC-ENG-10, TC-SCORE-10, TC-SCORE-11 |
| FR-11 | Partial analysis after syntax errors | `AnalysisEngine` | TC-SYN-INC-1, TC-INT-03, TC-SCORE-12; Manual UI-09 |
| FR-12 | External libraries → warning (also for static imports) | `CompilerAnalyzer.mapSemanticErrors`, `collectUnavailableStaticImports` | TC-VAR-02-E2, TC-CMP-EXT-1 … 10 |
| FR-13 | Configurable thresholds | `SettingsDialog.jsx`, `settings.js`, `AnalysisSettings` | TC-QLT-01-E1, TC-QLT-04-E1, TC-QLT-05-E1, TC-QLT-06-E1, TC-VAL-06, TC-VAL-08, TC-INT-06; Manual UI-12 |
| FR-14 | Score formula and levels | `scoreService.js` | TC-SCORE-01..06, TC-INT-05 |
| FR-15 | Summary | `AnalysisSummary.jsx`, `SeverityChart.jsx` | TC-SCORE-07, 08, TC-FE-08; Manual UI-08, UI-09, UI-21 |
| FR-16 | Filter, search, sort | `IssuesTable.jsx` | Manual UI-10 |
| FR-17 | Line highlight and details | `CodeEditor.jsx`, `IssueDetails.jsx` | Manual UI-11 |
| FR-18 | Outdated results | `Analyzer.jsx` (`isOutdated`) | Manual UI-13 |
| FR-19 | Report, print, JSON | `ReportView.jsx` | TC-FE-09; Manual UI-14, UI-15, UI-22 |
| FR-20 | Rules page | `Rules.jsx`, `data/rules.js`, `GET /api/rules` | TC-API-02, TC-FE-10; Manual UI-16, UI-23 |
| FR-21 | About page | `About.jsx` | Manual UI-17 |
| FR-25 | Defect density per KLOC | `scoreService.calculateDefectDensity`, `AnalysisSummary.jsx`, `ReportView.jsx` | TC-SCORE-15, 16, TC-INT-09, TC-FE-08; Manual UI-21, UI-22 |
| FR-26 | McCall quality factor per rule | `data/rules.js`, `scoreService.countByQualityFactor`, `AnalysisSummary.jsx`, `IssueDetails.jsx`, `Rules.jsx` | TC-SCORE-13, 14, TC-API-02, TC-INT-09, TC-FE-08 … 10; Manual UI-21 … 23 |
| FR-27 | Complexity report per method | `ComplexityAnalyzer`, `CodeMetrics`, `MethodMetric`, `scoreService.cleanMethodMetrics`, `ReportView.jsx` | TC-CPX-01 … 10, TC-SCORE-17, 18, TC-INT-09, TC-FE-09; Manual UI-22 |
| FR-22 | `POST /api/analyze` | `analysisRoutes.js` | TC-API-03..12, TC-INT-02..07 |
| FR-23 | `GET /api/rules`, `GET /api/health` | `analysisRoutes.js` | TC-API-01, TC-API-02, TC-INT-01 |
| FR-24 | Error statuses | `analysisRoutes.js`, `app.js`, `analyzerService.js` | TC-API-04..13, TC-SRV-02..09 |

## 3. Non-functional requirements

| Req. | Description (short) | Verification |
|---|---|---|
| NFR-01 | Code never executed | TC-ENG-13, TC-INT-07 |
| NFR-02 | No shell, fixed JAR path | Code review of `analyzerService.js`; TC-SRV-04 |
| NFR-03 | Path traversal rejected | TC-VAL-05, TC-API-05 |
| NFR-04 | Input limits | TC-VAL-04, 04b, 10, 10b, 11, 14, TC-API-07, TC-FE-06 |
| NFR-05 | Timeout, output checks | TC-SRV-05, TC-SRV-06, TC-SRV-07, TC-API-09 |
| NFR-06 | At most 3 s per file of up to 100 lines | Measured durations in Test_Results.md (1.5–2.1 s per example) |
| NFR-07 | No external services | Code review; Monaco is bundled locally (no CDN) |
| NFR-08 | Explanations for every finding | TC-ENG-09 |
| NFR-09 | Cross-platform, Maven Wrapper | `scripts/maven.js`; tested on Windows 10 only (see Test_Results.md) |
| NFR-10 | Pos/neg/edge tests per rule; one class per rule category | Section 1 above; `LogicAnalyzer` and its six checkers |
| NFR-11 | No false positives on valid examples | TC-ENG-02, TC-ENG-03, TC-INT-02 |
| NFR-12 | Responsive layout | Manual UI-18 |
| NFR-13 | Fresh copy builds and passes all tests | `.github/workflows/ci.yml`, `Configuration_Management.md`; fresh-copy run in Test_Results.md |
| NFR-14 | CodeGuard passes its own checks | TC-SELF-01 … 03 |
