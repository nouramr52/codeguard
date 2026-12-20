# Software Requirements Specification — CodeGuard

**Project:** CodeGuard — Automated Java Code Quality Checker
**Course:** SWE314 — Software Quality Assurance and Evolution, Fall 2026–2027 (Dr. Wafaa Samy)
**Document version:** 1.1. Every requirement has a measurable criterion and names the tests or manual checks that verify it.

---

## 1. Introduction

### 1.1 Purpose
This document specifies the requirements of CodeGuard, a tool that automatically analyzes Java
source code and reports programming errors, potential defects and code quality problems. It is the
basis for the design ([System_Design.md](System_Design.md)), the tests ([Test_Plan.md](Test_Plan.md))
and the traceability matrix ([Requirements_Traceability.md](Requirements_Traceability.md)).

### 1.2 Scope
CodeGuard implements **Task 2 — Automated Code Quality Checker** of the SWE314 project specification.
It is a local web application: a React frontend, an Express REST API and a standalone Java analysis engine.
It performs **static analysis only** — the analyzed program is never executed.

### 1.3 Definitions
| Term | Meaning |
|---|---|
| Static analysis | Examining source code without running it |
| AST | Abstract Syntax Tree — a tree representation of the program structure, produced by JavaParser |
| Finding / defect / issue | One problem reported by CodeGuard |
| Definite | The finding is certain for the analyzed code |
| Potential | The finding depends on runtime values and needs human review |
| Provisional score | Score calculated when not all checks could run (for example after a syntax error) |

### 1.4 Users
| User | Goal |
|---|---|
| Student / developer | Check own Java code, understand each problem and how to fix it |
| Instructor / reviewer | See an overview of code quality and export a report |

## 2. Overall description

- **Input:** one Java source file (pasted, uploaded as `.java`, or a built-in example) and optional thresholds.
- **Processing:** the Java compiler (`javax.tools.JavaCompiler`) checks syntax, types and program flow;
  JavaParser builds an AST that rule classes inspect.
- **Output:** list of findings with severity, location, explanation and suggestion; quality score;
  charts; printable report; JSON export.
- **Environment:** Windows, macOS or Linux with JDK 17+ and Node.js 18+, running on `localhost`.
- **Constraints (from the project brief):** no Spring Boot, no database, no authentication, no Docker
  requirement, no Redux, no LLM APIs, no paid or external analysis services.

## 3. Functional requirements

### 3.1 Input and editor
| ID | Requirement |
|---|---|
| FR-01 | The user can type or paste Java code into a code editor with Java syntax highlighting and line numbers. The editor accepts code up to the input limits of FR-06a. *(Verified: manual, browser.)* |
| FR-02 | The user can upload a file whose name ends in exactly `.java`. A file with at most 200,000 characters and at most 5,000 lines is loaded into the editor together with its file name. Any other file is **not** loaded and a message names the reason: wrong file type, more than 200,000 characters, more than 5,000 lines, control characters, or unreadable file. The limits are the same ones the backend applies (TC-VAL-04, TC-VAL-04b, TC-VAL-11). *(Verified: manual, browser.)* |
| FR-03 | The built-in examples are the 10 files of the `examples/` folder: clean code, 4 syntax examples, variable defects, logic defects, maintainability problems, mixed defects and valid code that resembles defects. Choosing one replaces the editor content and the file name with the example's own. *(Verified: manual UI-02 and Test_Results.md section 3.)* |
| FR-04 | The user can edit the file name. A valid name matches `^[A-Za-z_$][A-Za-z0-9_$]*\.java$`, is at most 100 characters long, and its part before `.java` is not a reserved Java word (for example `class`, `int`, `null`). For an invalid name the Analyze button is disabled and a message explains why; the backend answers a request with such a name with HTTP 400 (TC-VAL-05, TC-VAL-05b, TC-VAL-09, TC-VAL-09b, TC-VAL-12, TC-VAL-13). |
| FR-05 | The user can clear the editor. Clearing empties the code, resets the file name to `Main.java` and removes the previous results and any notice. *(Verified: manual, browser.)* |
| FR-06 | The editor footer shows the number of lines (a final line break does not count as an extra line) and the number of characters of the current code. *(Verified: manual, browser.)* |
| FR-06a | Code that is longer than 200,000 characters, has more than 5,000 lines, or contains control characters (any character below U+0020 except tab, line feed, form feed and carriage return, or U+007F) is not analyzed: the page shows an alert that names the reason and disables the Analyze button and Ctrl+Enter, and the backend answers a request with such code with HTTP 400. Exactly 200,000 characters and exactly 5,000 lines are accepted (TC-VAL-04, TC-VAL-04b, TC-VAL-10, TC-VAL-10b, TC-VAL-11, TC-VAL-14). |

### 3.2 Analysis
| ID | Requirement |
|---|---|
| FR-07 | The user starts the analysis with the Analyze button or Ctrl+Enter. Both are disabled while an analysis is running, when the code is empty or only blanks, when the file name is invalid (FR-04), and when the code breaks a limit of FR-06a. While running, the button reads "Analyzing...". A failed analysis shows the message of the server (TC-FE-05, TC-FE-06, TC-FE-07; manual UI-07). |
| FR-08 | The system detects all 22 checklist entries of section 4. Acceptance: for every rule, at least one positive test finds the defect with the rule ID, line and severity, and at least one negative test gives zero findings; at least one of the 10 examples triggers every rule (TC-ENG-05 to TC-ENG-08, Test_Results.md section 2.4). |
| FR-09 | Each finding contains the fields `id`, `ruleId`, `relatedRules`, `title`, `category`, `categoryKey`, `severity` (Critical, High, Medium or Low), `confidence` (Definite or Potential), `line`, `column`, `description`, `whyItMatters`, `suggestion` and `source` (Compiler or Static Analysis) and, added by the backend, `qualityFactor` (FR-26); `endLine`, `relatedLine` and `exampleFix` are present where they apply. Every finding has a non-empty description and suggestion (TC-ENG-09, TC-ENG-15, TC-API-03). |
| FR-10 | When the compiler and the AST analysis report the same rule on the same line, one finding remains, and an example fix of the removed one is kept. The backend also removes findings with the same rule, line, column and title. Finding IDs are numbered `issue-1`, `issue-2`, ... after sorting by line and column. VAR-01 and VAR-04 are one finding that lists VAR-04 in `relatedRules` (TC-ENG-10, TC-SCORE-10, TC-SCORE-11). |
| FR-11 | If the code has syntax errors, the system reports them as SYN-01 (missing semicolon or brace), SYN-02 (unclosed parenthesis, bracket, quotation mark, comment or text block) or SYN-03 (invalid declaration or statement), each with line and column. Only the first error on a line is reported and at most 15 syntax findings are shown; a later error that is probably a consequence of an earlier one is labeled Potential. The analysis status is `partial`, the skipped checks are listed and the score is marked provisional (TC-SYN-01-P1 to P5, TC-SYN-02-P1 to P6, TC-SYN-03-P1 to P5, TC-SYN-CAP-1, TC-SYN-INC-1). When no Java compiler is available, JavaParser's own messages are used instead and give the same three rules (TC-SYN-PARSER-1 to 4). |
| FR-11a | If the Java compiler itself fails on a file (for example on a module declaration), the system reports one CMP-01 finding at line 1 that names the cause and carries on with the remaining checks instead of ending the analysis with an internal error. A compiler error without a position is shown at line 1, column 1 (TC-SYN-COMP-1 to TC-SYN-COMP-5). Code nested so deeply that the parser runs out of stack space (about 3,100 levels with the 8 MB the server uses) is not an error either: the analysis is `partial`, the AST-based checks are skipped and listed, the score is provisional, and a warning says that the code is nested too deeply (TC-ENG-17, TC-ENG-18, TC-INT-08; see section 6). |
| FR-12 | Code that depends on a library CodeGuard does not have gives warnings instead of defects: a missing package, an unresolved class name, a method or constant that comes from a static import of a missing class (`import static x.Y.name;` and `import static x.Y.*;`), and the constants of an enum that is not available when they are used as case labels (`case ACTIVE:`) next to a missing type. Real errors in the same file are still reported (TC-VAR-02-E2, TC-CMP-EXT-1 to TC-CMP-EXT-10). |
| FR-13 | The thresholds are: nesting depth 1 to 10 (default 3), method length 5 to 500 code lines (default 30), parameters 1 to 20 (default 5) and duplicate block length 2 to 20 statements (default 4). They are changed in a settings dialog and stored in the browser. The dialog refuses a value outside its range and the backend answers a value outside its range or not a whole number with HTTP 400; damaged saved data is replaced value by value with the defaults; the limits of each range are accepted (TC-VAL-06 to TC-VAL-08, TC-FE-03, TC-QLT-04-E1, TC-QLT-05-E1, TC-QLT-06-E1, TC-INT-06; manual UI-12). |

### 3.3 Results
| ID | Requirement |
|---|---|
| FR-14 | `Quality Score = max(0, 100 − (C×15 + H×8 + M×4 + L×1))`, where C, H, M and L are the numbers of Critical, High, Medium and Low findings after duplicate removal. The level is Excellent for 90 to 100, Good for 75 to 89, Needs Improvement for 50 to 74 and Poor for 0 to 49. The boundary values 0, 49, 50, 74, 75, 89, 90 and 100 are tested. The score is marked provisional when the analysis is partial or the compiler is missing (TC-SCORE-01 to TC-SCORE-06, TC-SCORE-12, TC-INT-05). |
| FR-15 | The summary shows the score, the level, the number of findings per severity (4 values), per category (4 values) and per quality factor (4 values), a severity chart with all four labels, the compilation status, the AST analysis status, the defect density (FR-25) and the duration. After a change of code, file name or settings it is greyed out (TC-SCORE-07, TC-SCORE-08, TC-FE-08; manual UI-08, UI-09, UI-21). |
| FR-16 | The issues table can be filtered by severity and by category (combined), searched by text, and sorted by severity or by line (ascending). *(Verified: manual UI-10: on the mixed example the Medium filter gave 4 rows, adding Logic gave 3, the search "division" gave 1, and sorting by line gave 18, 19, 38, 41, 41, 42, 55, 57.)* |
| FR-17 | Selecting a finding highlights its line in the editor and opens a details panel with the location, confidence, the problematic code (at most 6 lines, TC-FE-02), the explanation, the suggestion and, if there is one, an example fix that can be copied. *(Verified: manual UI-11.)* |
| FR-18 | When the code, the file name or the settings differ from the analyzed version, a banner says so, the summary is greyed out and the editor markers are removed. *(Verified: manual UI-13.)* |
| FR-19 | The report preview shows the overview (with the defect density), the severity, category and quality factor distributions, the findings, the most complex methods (FR-27) and the limitations, and closes with Escape. The user can print it or save it as PDF, and download a JSON file named `codeguard-report-<Class>.json` that contains the settings, the analysis and the source code. *(Verified: manual UI-14, UI-15 and UI-22, TC-FE-09; printing was not verified by automation.)* |
| FR-20 | The Rules page lists 23 entries (the 22 checklist entries and CMP-01) with detection method, quality factor, example, correction and limitations, explains the four quality factors, and can be filtered by category. *(Verified: manual UI-16 and UI-23; TC-API-02 and TC-FE-10.)* |
| FR-21 | The About page shows the objective, course, analysis approach, architecture, technology stack, limitations and team. *(Verified: manual UI-17.)* |
| FR-25 | Defect density (lecture 3, error density). The result has `metrics` with `linesOfCode` (the lines of the file), `defectsPerKloc` (findings per 1,000 lines) and `weightedDefectsPerKloc` (the penalty points of the score formula of FR-14 per 1,000 lines), both rounded to one decimal. Code without lines gives `null`. The summary and the report show them. Example: 8 findings with penalty 27 in 59 lines give 135.6 and 457.6 (TC-SCORE-15, TC-SCORE-16, TC-INT-09, TC-FE-08; manual UI-21, UI-22). Small files give large values; the number is meant for comparing files of similar size. |
| FR-26 | Quality factors (lecture 4, McCall). Every rule is assigned to one of four factors with the wording of the lecture: Correctness (the program fulfills its specification), Reliability (the program does not fail), Maintainability (the effort to find and fix a fault) and Testability (the ease of testing). Every finding carries its `qualityFactor`, the result has `factorCounts` (the four counts add up to the number of findings), and `GET /api/rules` lists the factors. The assignment of rules to factors is a design decision of this project (TC-SCORE-13, TC-SCORE-14, TC-API-02, TC-INT-09, TC-FE-08 to TC-FE-10; manual UI-21 to UI-23). |
| FR-27 | Complexity report (lecture 9, decision complexity). For every method and constructor the analyzer measures McCabe's cyclomatic complexity (1 plus the number of if, loops, case labels, catch clauses, conditional expressions, `&&` and `||`), the deepest nesting and the code lines. The result lists the 10 most complex methods and the number of all methods, with a rating: Low up to 10, Moderate 11 to 20, High 21 to 50, Very high above 50. This is information, not a finding, so the 22 rules and the score do not change. Without a syntax tree (syntax errors) the list is empty and the report says so (TC-CPX-01 to TC-CPX-10, TC-SCORE-17, TC-SCORE-18, TC-INT-09, TC-FE-09; manual UI-22). |

### 3.4 REST API
| ID | Requirement |
|---|---|
| FR-22 | `POST /api/analyze` accepts `filename`, `sourceCode` and `settings`, validates them (FR-04, FR-06a, FR-13) and returns the result with the fields of FR-09 and FR-14 as JSON (HTTP 200). A missing file name becomes `Main.java` (TC-API-03 to TC-API-06, TC-VAL-01 to TC-VAL-03, TC-INT-02 to TC-INT-04). |
| FR-23 | `GET /api/rules` returns 23 rules in 4 categories (each with its quality factor), the four quality factors with their definitions, and the default settings. `GET /api/health` returns whether the Java analyzer JAR exists and whether Java can be started, with the Java version (TC-API-01, TC-API-02, TC-INT-01). |
| FR-24 | Every error has a JSON body with `error` and a readable `message`, and one status: 400 invalid input or invalid JSON, 404 unknown API endpoint, 413 request body over 512 KB, 422 the analysis returned an error, 429 more than 3 analyses at the same time, 502 invalid or too large analyzer output, 503 Java or the analyzer JAR is missing, 504 timeout, 500 anything else, without internal details (TC-API-04 to TC-API-13, TC-SRV-01 to TC-SRV-09). |

## 4. Detection requirements (Task 2 checklist)

| Rule | Category | Checklist entry | Default severity |
|---|---|---|---|
| SYN-01 | Syntax and Compilation | Missing semicolons or brackets | High |
| SYN-02 | Syntax and Compilation | Unclosed parentheses, brackets or quotation marks | High |
| SYN-03 | Syntax and Compilation | Invalid variable or function declarations | High |
| VAR-01 | Variables and Data Handling | Unused variables | Low |
| VAR-02 | Variables and Data Handling | Undefined variables | High |
| VAR-03 | Variables and Data Handling | Uninitialized variables (where detectable) | High |
| VAR-04 | Variables and Data Handling | Variable declared but never used | Low |
| VAR-05 | Variables and Data Handling | Incorrect variable types | High |
| VAR-06 | Variables and Data Handling | Unsafe type conversions | Medium |
| LOG-01 | Logic and Programming | Incorrect conditional expressions | Medium |
| LOG-02 | Logic and Programming | Dead code | High |
| LOG-03 | Logic and Programming | Empty conditional branches | Medium |
| LOG-04 | Logic and Programming | Infinite loops detectable through static analysis | High |
| LOG-05 | Logic and Programming | Missing return statements | High |
| LOG-06 | Logic and Programming | Incorrect loop conditions | High |
| LOG-07 | Logic and Programming | Possible division by zero | Critical |
| QLT-01 | Code Quality and Maintainability | Duplicate code blocks | Low |
| QLT-02 | Code Quality and Maintainability | Missing or insufficient comments and documentation | Low |
| QLT-03 | Code Quality and Maintainability | Poor naming conventions | Low |
| QLT-04 | Code Quality and Maintainability | Excessive nested conditions | Low |
| QLT-05 | Code Quality and Maintainability | Functions that are too long | Low |
| QLT-06 | Code Quality and Maintainability | Too many function parameters | Low |

The default severities in this table are those of `backend/data/rules.js` (checked). A rule is accepted when its
positive tests find the defect with this rule ID and a severity, and its negative tests produce no finding (FR-08).

Individual findings may use a different severity than the default when the situation is more or less
serious (for example LOG-07 with a floating-point divisor is Medium because Java returns Infinity
instead of throwing an exception). CMP-01 is a supplementary rule for compiler errors that do not
belong to any checklist entry (for example calling an undefined method); it is not counted as one of the 22 entries.

## 5. Non-functional requirements

| ID | Category | Requirement |
|---|---|---|
| NFR-01 | Security | Submitted code is never executed. It is read by the Java compiler in memory (the `analyze()` phase only, so no class files are produced or run), and the temporary working folder is deleted after every analysis. A program with `System.exit(3)` in a static block is analyzed without the analyzer stopping (TC-ENG-13, TC-INT-07). *(Folder deletion: verified by inspection of `CompilerAnalyzer.compile`, no automated test.)* |
| NFR-02 | Security | The analyzer is started with `child_process.spawn` and `shell: false`; the JAR path is fixed and never taken from user input. *(Verified: inspection of `analyzerService.js`, no automated test.)* |
| NFR-03 | Security | File names with folders, path separators, `..` or a reserved Java word as class name are rejected with HTTP 400; only names that match the pattern of FR-04 are accepted (TC-VAL-05, TC-VAL-09). |
| NFR-04 | Security | Input limits: request body 512 KB, source 200,000 characters and 5,000 lines, file name 100 characters; at most 3 analyses at the same time, a fourth gets HTTP 429. 5 parallel requests gave 3 times 200 and 2 times 429 (TC-VAL-04, TC-VAL-04b, TC-VAL-05b, TC-VAL-11, TC-API-07). |
| NFR-05 | Reliability | The analyzer process is stopped after 30 seconds (adjustable with `ANALYZER_TIMEOUT_MS`) and the user gets HTTP 504; analyzer output over 5 MB, output that is not JSON and JSON of the wrong shape give HTTP 502 with a message; a process that stops without output reports the first line of its error (TC-SRV-02 to TC-SRV-07, TC-API-09). |
| NFR-06 | Performance | A file of at most 100 lines is analyzed in at most 3 seconds, including the start of the Java virtual machine. Measured through the backend (Windows 10, JDK 17): 1.5 to 2.1 seconds for each of the 10 examples (largest: 84 lines), see Test_Results.md section 3; an earlier measurement with JDK 27 gave 0.8 to 0.9 seconds. Not covered by an automated test. |
| NFR-07 | Privacy | No data leaves the computer: the backend and the analyzer make no network requests (inspection: the only URL in the backend source is the `localhost` message of `server.js`), and there is no database and no tracking. |
| NFR-08 | Usability | Every finding has a description and a suggestion (FR-09); findings that depend on runtime values are labeled Potential; the Rules page documents the limitations of each rule (TC-ENG-09; manual UI-16). |
| NFR-09 | Portability | The code needs JDK 17 or newer and Node.js 18 or newer (tested with Node.js 22), and the Maven Wrapper (`java-analyzer/.mvn/wrapper/maven-wrapper.properties`) downloads Maven on first use. **Verified only on Windows 10** (JDK 17 and JDK 27); macOS and Linux were not tested. |
| NFR-10 | Maintainability | Each rule category is implemented in its own analyzer class (`SyntaxAnalyzer` with `CompilerAnalyzer`, `VariableAnalyzer`, `LogicAnalyzer`, `MaintainabilityAnalyzer`), and the logic rules are split further into one checker class per rule group (`ConditionChecker`, `ControlFlowChecker`, `EmptyBranchChecker`, `InfiniteLoopChecker`, `ForLoopChecker`, `DivisionChecker`). Every rule has at least one positive and one negative test, and an edge-case test except SYN-03 and LOG-05 (Test_Results.md section 2.4). |
| NFR-11 | Accuracy | `examples/CleanCode.java` and `examples/SafePatterns.java` give zero findings (TC-ENG-02, TC-ENG-03, TC-INT-02). A test file that uses JUnit gives no compiler defects (TC-CMP-EXT-1 to TC-CMP-EXT-3). |
| NFR-12 | Responsiveness | The interface uses two columns on desktop and one column at a width of 375 px, without horizontal scrolling. *(Verified: manual UI-18: at 375 px the page had no horizontal scrolling and the navigation showed icons only.)* |
| NFR-13 | Reproducibility | A fresh copy of the repository installs, builds and passes all automated tests with the commands of [Configuration_Management.md](Configuration_Management.md) section 6 (`npm ci` three times, `npm run build:analyzer`, `npm test`, `npm run build`). The lock files and the Maven Wrapper properties are part of the repository, and `.github/workflows/ci.yml` runs the same commands on Linux and Windows. *(Verified: run in a fresh copy, see Test_Results.md; the pipeline itself has not run on GitHub.)* |
| NFR-14 | Maintainability (own code) | CodeGuard passes its own checks (lecture 9: single responsibility, small methods, few nested and compound conditions). `SelfCheckTest` analyzes every file of `java-analyzer/src/main` and fails when it finds: any finding of the 22 rules (the one exception is the six-argument constructor of `Issue`, which carries the fixed attributes of a finding), a class with more than 500 lines, or a method with a cyclomatic complexity above 15. Today: 4,194 lines, 1 exception, largest class 467 lines, highest complexity 15 (TC-SELF-01 to TC-SELF-03). |

## 6. Assumptions and limitations

- One file per analysis; imports from the Java standard library are resolved, third-party libraries are not.
- Rules that depend on program state (LOG-04, LOG-06, LOG-07, part of VAR-03) handle clearly defined local
  cases. Values coming from method parameters, user input or other methods are not tracked.
- After a syntax error, type and flow checks are skipped (the compiler stops before them).
- Expressions nested more than about 3,100 levels deep (for example 3,200 nested parentheses) overflow the stack of
  the JavaParser used for the AST. The analysis then continues without the AST-based checks (status `partial`, warning
  "nested too deeply"). The limit depends on the stack size: with the 8 MB the server uses, 3,093 levels worked and 3,187
  failed; with 512 KB it is about 200. Normal programs are nowhere near this depth. Whether the Java compiler also gives up at
  extreme depths (20,000 levels and more) varies from run to run; both outcomes are partial results.
- Findings from the use of a library CodeGuard does not have are not reported; the file is analyzed as if the library only
  returned unknown values (FR-12).
- The thresholds of QLT-04, QLT-05, QLT-06 and QLT-01 are project design decisions; the specification does not define them.
- The quality score is a custom educational metric and not an industry standard.
