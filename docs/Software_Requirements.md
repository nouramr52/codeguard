# Software Requirements Specification — CodeGuard

**Project:** CodeGuard — Automated Java Code Quality Checker
**Course:** SWE314 — Software Quality Assurance and Evolution, Fall 2026–2027 (Dr. Wafaa Samy)
**Document version:** 1.0 (7 December 2026)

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
| FR-03 | The user can load built-in examples: clean code, syntax errors (4 files), variable defects, logic defects, maintainability problems, mixed defects and valid code that resembles defects. Loading an example replaces the editor content and the file name. *(Verified: manual, browser.)* |
| FR-04 | The user can edit the file name. A valid name matches `^[A-Za-z_$][A-Za-z0-9_$]*\.java$`, is at most 100 characters long, and its part before `.java` is not a reserved Java word (for example `class`, `int`, `null`). For an invalid name the Analyze button is disabled and a message explains why; the backend answers a request with such a name with HTTP 400 (TC-VAL-05, TC-VAL-05b, TC-VAL-09, TC-VAL-09b, TC-VAL-12, TC-VAL-13). |
| FR-05 | The user can clear the editor. Clearing empties the code, resets the file name to `Main.java` and removes the previous results and any notice. *(Verified: manual, browser.)* |
| FR-06 | The editor footer shows the number of lines (a final line break does not count as an extra line) and the number of characters of the current code. *(Verified: manual, browser.)* |
| FR-06a | Code that is longer than 200,000 characters, has more than 5,000 lines, or contains control characters (any character below U+0020 except tab, line feed, form feed and carriage return, or U+007F) is not analyzed: the page shows an alert that names the reason and disables the Analyze button and Ctrl+Enter, and the backend answers a request with such code with HTTP 400. Exactly 200,000 characters and exactly 5,000 lines are accepted (TC-VAL-04, TC-VAL-04b, TC-VAL-10, TC-VAL-10b, TC-VAL-11, TC-VAL-14). |

### 3.2 Analysis
| ID | Requirement |
|---|---|
| FR-07 | The user starts the analysis with the Analyze button or Ctrl+Enter; the button is disabled while an analysis is running or when the editor is empty. |
| FR-08 | The system detects all 22 checklist entries listed in section 4. |
| FR-09 | Each finding contains: id, rule id, related rules, title, category, severity (Critical/High/Medium/Low), confidence (Definite/Potential), line, column, end line (where available), description, why it matters, suggestion, optional example fix and source (Compiler / Static Analysis). |
| FR-10 | When the compiler and the AST analysis report the same problem on the same line, only one finding is shown. VAR-01 and VAR-04 are reported as one finding that covers both entries. |
| FR-11 | If the code has syntax errors, the system reports them as SYN-01 (missing semicolon or brace), SYN-02 (unclosed parenthesis, bracket, quotation mark, comment or text block) or SYN-03 (invalid declaration or statement), each with line and column. Only the first error on a line is reported and at most 15 syntax findings are shown; a later error that is probably a consequence of an earlier one is labeled Potential. The analysis status is `partial`, the skipped checks are listed and the score is marked provisional (TC-SYN-01-P1 to P5, TC-SYN-02-P1 to P6, TC-SYN-03-P1 to P5, TC-SYN-CAP-1, TC-SYN-INC-1). When no Java compiler is available, JavaParser's own messages are used instead and give the same three rules (TC-SYN-PARSER-1 to 4). |
| FR-11a | If the Java compiler itself fails on a file (for example on a module declaration or on code nested more than about 2,000 levels deep), the system reports one CMP-01 finding at line 1 that names the cause and carries on with the remaining checks instead of ending the analysis with an internal error. A compiler error without a position is shown at line 1, column 1 (TC-SYN-COMP-1 to TC-SYN-COMP-5). Code nested more than about 400 levels deep still fails earlier, in the first parsing step of the engine (known limitation, see section 6). |
| FR-12 | Code that depends on external libraries produces a warning instead of a false "undefined" defect. |
| FR-13 | The thresholds for nesting depth (default 3), method length (30 code lines), parameters (5) and duplicate block length (4 statements) can be changed in a settings dialog and are stored in the browser. |

### 3.3 Results
| ID | Requirement |
|---|---|
| FR-14 | The system calculates `Quality Score = max(0, 100 − (C×15 + H×8 + M×4 + L×1))` and classifies it as Excellent (90–100), Good (75–89), Needs Improvement (50–74) or Poor (0–49). |
| FR-15 | The summary shows the score, number of findings per severity and per category, a severity chart, compilation status, AST analysis status and duration. |
| FR-16 | The issues table can be filtered by severity and category, searched by text, and sorted by severity or line. |
| FR-17 | Selecting a finding highlights the line in the editor and shows a details panel with the problematic code, explanation, suggestion and a copyable example fix. |
| FR-18 | When code, file name or settings change after an analysis, the results are marked as outdated. |
| FR-19 | The user can open a report preview, print it / save it as PDF, and download the results as JSON. |
| FR-20 | A Rules page lists all 22 checklist entries with detection method, example, correction and limitations, filterable by category. |
| FR-21 | An About page describes the objective, course, analysis approach, architecture, technology stack, limitations and team. |

### 3.4 REST API
| ID | Requirement |
|---|---|
| FR-22 | `POST /api/analyze` validates the input and returns the analysis result as JSON. |
| FR-23 | `GET /api/rules` returns all rule descriptions; `GET /api/health` reports whether Java and the analyzer are available. |
| FR-24 | Errors are returned with a clear message and a fitting HTTP status (400, 413, 422, 429, 503, 504, 500). |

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

Individual findings may use a different severity than the default when the situation is more or less
serious (for example LOG-07 with a floating-point divisor is Medium because Java returns Infinity
instead of throwing an exception). CMP-01 is a supplementary rule for compiler errors that do not
belong to any checklist entry (for example calling an undefined method); it is not counted as one of the 22 entries.

## 5. Non-functional requirements

| ID | Category | Requirement |
|---|---|---|
| NFR-01 | Security | Submitted code is never executed. It is read by the Java compiler in memory (the `analyze()` phase only, so no class files are produced or run); the temporary working folder is deleted after every analysis. *(Verified: inspection of `CompilerAnalyzer.compile` and `runCompiler`.)* |
| NFR-02 | Security | The analyzer is started with `child_process.spawn` and `shell: false`; the JAR path is fixed and never taken from user input. |
| NFR-03 | Security | File names with folders, path separators, `..` or a reserved Java word as class name are rejected with HTTP 400; only names that match the pattern of FR-04 are accepted (TC-VAL-05, TC-VAL-09). |
| NFR-04 | Security | Input limits: request body 512 KB, source 200,000 characters / 5,000 lines, file name 100 characters; at most 3 parallel analyses. |
| NFR-05 | Reliability | The analyzer process is stopped after 30 seconds; output larger than 5 MB is rejected; invalid analyzer output gives a clear error. |
| NFR-06 | Performance | A typical file (≤ 100 lines) is analyzed in about 1 second, including JVM start. |
| NFR-07 | Privacy | No data leaves the computer; no external services, no database, no tracking. |
| NFR-08 | Usability | Every finding explains the problem, why it matters and how to fix it; uncertain findings are labeled Potential. |
| NFR-09 | Portability | Runs on Windows, macOS and Linux with JDK 17+ and Node.js 18+; the Maven Wrapper removes the need to install Maven. |
| NFR-10 | Maintainability | Each rule category is implemented in its own analyzer class; every rule has positive, negative and edge-case tests. |
| NFR-11 | Accuracy | Valid code that resembles defects (examples/SafePatterns.java) and clean code (examples/CleanCode.java) produce zero findings. |
| NFR-12 | Responsiveness | The interface works on desktop (two columns) and small screens (one column). |

## 6. Assumptions and limitations

- One file per analysis; imports from the Java standard library are resolved, third-party libraries are not.
- Rules that depend on program state (LOG-04, LOG-06, LOG-07, part of VAR-03) handle clearly defined local
  cases. Values coming from method parameters, user input or other methods are not tracked.
- After a syntax error, type and flow checks are skipped (the compiler stops before them).
- Expressions nested more than about 400 levels deep (for example 400 nested parentheses) overflow the stack of
  the JavaParser used for the AST and end the analysis with an internal error.
- The thresholds of QLT-04, QLT-05, QLT-06 and QLT-01 are project design decisions; the specification does not define them.
- The quality score is a custom educational metric and not an industry standard.
