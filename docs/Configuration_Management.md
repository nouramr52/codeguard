# Configuration Management Plan — CodeGuard

This plan says what is kept under version control, how items are named, how a change is made and checked, and how
the application is built the same way every time. It follows the contents of lecture 8 (planning, change management,
version and release management, system building) and the continuous integration practice of lecture 10.

## 1. Scope

Everything in the repository is managed: source code, tests, build files, examples and documents. Generated files are
not managed; they can always be rebuilt from the managed items:

| Not managed (see `.gitignore`) | How it is rebuilt |
|---|---|
| `node_modules/` | `npm ci` in the root, `backend` and `frontend` folders |
| `java-analyzer/target/` (including `codeguard-analyzer.jar`) | `npm run build:analyzer` |
| `frontend/dist/` | `npm run build` |

## 2. Managed items and identifiers

| Item class | Location | Identifier | Example |
|---|---|---|---|
| Requirements | `docs/Software_Requirements.md` | `FR-nn`, `NFR-nn` | FR-12 |
| Detection rules | `backend/data/rules.js`, Java analyzers | `SYN-nn`, `VAR-nn`, `LOG-nn`, `QLT-nn`, `CMP-01` | LOG-07 |
| Source code | `java-analyzer/src/main`, `backend`, `frontend/src` | file path | `CompilerAnalyzer.java` |
| Test cases | `java-analyzer/src/test`, `backend/tests`, `frontend/src/tests` | `TC-<group>-<nn>` in the test name | TC-CMP-EXT-3 |
| Manual test items | `docs/Test_Plan.md` | `UI-nn` | UI-12 |
| Example files | `examples/` | file name | `MixedDefects.java` |
| Design, plan and result documents | `docs/` | file name | `Test_Results.md` |
| Build and dependency files | `pom.xml`, `package.json`, the three `package-lock.json`, `java-analyzer/.mvn/wrapper/`, `scripts/maven.js` | file path | `maven-wrapper.properties` |
| Automation | `.github/workflows/ci.yml` | file path | `ci.yml` |

Traceability between the items is kept in [Requirements_Traceability.md](Requirements_Traceability.md): rule, code,
tests and example for every checklist entry, and requirement to implementation to test for every FR and NFR.

## 3. Responsibility

The project owner makes, reviews and releases every change. Because there is no second reviewer, the automated tests
and the traceability matrix are the check: a change is accepted only when all suites pass (section 4, step 5) and the
documents that mention the changed item agree with the code (step 6).

## 4. Change control

Every change follows the same steps, whether it is a defect fix, a new rule or a document correction.

1. **Request.** Describe the problem or wish and give it a number in the change log (section 8): what is wrong, with
   evidence (a failing test, a request that shows the problem, or a finding of the inspection).
2. **Impact analysis.** Use the traceability matrix to list what the change touches: code, tests, requirements,
   examples, documents. A change to a rule touches its tests, its entry in `rules.js` and its row in the matrix.
3. **Test first, where possible.** Write the failing test for a defect before the fix.
4. **Implementation.** Change the code. A change that only restructures code must not change the analyzer's output; this
   is checked by analyzing a fixed set of Java files (the examples and the project's own sources) before and after and
   comparing the results.
5. **Verification.** `npm test` runs the Java, backend and frontend tests. `npm run build` builds the frontend.
   The same steps run automatically in the pipeline (section 6).
6. **Documents.** Update every document that names the changed item: requirements, test plan, test results,
   traceability matrix, README. The counts in these documents must equal the output of `npm test`.
7. **Record.** Finish the change log entry with the tests that cover it.
8. **Release** (section 5) when a set of changes is complete.

## 5. Version and release management

- **Version number.** `MAJOR.MINOR.PATCH`. It is set in `pom.xml` and in the three `package.json` files, which always
  carry the same value. A fix raises PATCH, a new rule or feature raises MINOR, a change of the API or of the result
  format raises MAJOR. The current files say `1.0.0`.
- **Baseline.** The first commit (`605f7c1`, "Initial commit") is the baseline. Later changes are described relative to it
  in section 8 and in the README.
- **Branches.** `master` is the released line. A larger piece of work gets its own branch (for example
  `m1-syntax-input`) and is merged after the verification of section 4 passes.
- **Tags.** A release is marked with a tag `vMAJOR.MINOR.PATCH` on the commit that was verified. There are no tags yet.
- **Line endings.** The repository stores text files with LF; Git converts them on Windows (`core.autocrlf`). Generated
  lock files stay as the package tools write them.
- **Dependencies.** Versions are fixed in `package.json` and `pom.xml`; the lock files are committed so that every
  build installs the same packages.
- **Release checklist.**
  1. All tests pass and the frontend builds (`npm test`, `npm run build`).
  2. `Test_Results.md` was updated from that run, and the README and other documents show the same counts.
  3. The manual UI checks of [Test_Plan.md](Test_Plan.md) were run on the built application.
  4. `npm audit --omit=dev` reports no vulnerabilities in `backend` and `frontend`.
  5. The version number is raised, the change log is complete, the commit is tagged.

## 6. System building

A new copy of the repository is turned into a running system with these commands (Java 17 or newer and Node.js 18 or
newer are required; Maven is downloaded by the wrapper):

| Step | Command |
|---|---|
| Install dependencies | `npm ci`, `npm ci --prefix backend`, `npm ci --prefix frontend` |
| Build the analyzer | `npm run build:analyzer` |
| Test | `npm test` |
| Build the frontend | `npm run build` |
| Start | `npm start` (backend serves the built frontend on port 5000) or `npm run dev` |

**Continuous integration.** [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) runs the install, build, test and
audit steps above on every push to `master` and on every pull request, on Linux and on Windows. A failed step marks the
change as not accepted. The pipeline runs only when the repository is hosted on GitHub; the same commands can be run by
hand at any time.

## 7. Configuration audit

Before a release the owner checks that the managed items agree with each other:

- every test ID named in a document exists in a test file;
- the test counts in the README and in `docs/` equal the output of `npm test`;
- every rule in `rules.js` appears in the analyzers and in the traceability matrix;
- the version numbers in `pom.xml` and the `package.json` files are equal.

## 8. Change log

Changes since the baseline. Each entry names the items it touched and the tests that cover it.

| No. | Change | Items touched | Covered by |
|---|---|---|---|
| CH-01 | Static imports from libraries that are not available give warnings, not compiler defects | `CompilerAnalyzer`, FR-12 | TC-CMP-EXT-1 … 7 |
| CH-02 | A crash of the Java compiler, or an error without a position, gives one finding at line 1 | `CompilerAnalyzer`, FR-11a | TC-SYN-COMP-1 … 5 |
| CH-03 | `'{' expected` is a missing opening brace; the parser fallback classifies messages by token | `SyntaxAnalyzer`, FR-11 | TC-SYN-01-P5, TC-SYN-PARSER-1 … 4 |
| CH-04 | Reserved class names and control characters are rejected; frontend and backend limits are identical | `validation.js`, `Analyzer.jsx`, FR-02, FR-04, FR-06a | TC-VAL-04b … 14, TC-FE-05 … 07 |
| CH-05 | Code nested too deeply for the parser gives a partial analysis with a warning | `AnalysisEngine`, FR-11a | TC-ENG-17, TC-ENG-18, TC-INT-08 |
| CH-06 | 17 methods longer than 30 lines were split and two unsafe casts removed; output unchanged | five analyzers, `AstUtils`, `DelimiterScanner` | output of 33 Java files compared before and after; all existing tests |
| CH-07 | Maven Wrapper properties file added so that a fresh copy builds | `java-analyzer/.mvn/wrapper/` | build in a fresh copy of the repository |
| CH-08 | Frontend test setup (Vitest) and 34 tests | `frontend/package.json`, `vite.config.js`, `frontend/src/tests/` | TC-FE-01 … 07 |
| CH-09 | Requirements rewritten with measurable criteria; test plan, results, traceability and README updated | `docs/`, `README.md` | configuration audit (section 7) |
| CH-10 | Configuration management plan and CI pipeline added | this document, `.github/workflows/ci.yml` | the same commands run in a fresh copy |
| CH-11 | Case labels of an enum from another file or an unavailable library are warnings, not undefined variables | `CompilerAnalyzer`, FR-12 | TC-CMP-EXT-8 … 10 |
| CH-12 | Lecture 9 applied to CodeGuard: `LogicAnalyzer` split into six checkers, complex methods and long parameter lists reduced, Javadoc added, self-check test | `java-analyzer/src/main`, `SelfCheckTest`, NFR-10, NFR-14 | TC-SELF-01 … 03; output of 33 Java files unchanged |
| CH-13 | Lectures 3, 4 and 9 in the product: defects per KLOC, McCall quality factor per rule, complexity report per method | `ComplexityAnalyzer`, `CodeMetrics`, `scoreService.js`, `rules.js`, frontend summary, details, report and Rules page, FR-25 … 27 | TC-CPX-01 … 10, TC-SCORE-13 … 18, TC-INT-09, TC-FE-08 … 10 |

## 9. Open points

- Nothing is tagged yet and the version numbers still say `1.0.0`; both are done when the changes above are committed.
- The pipeline file has not run on GitHub. Its commands were run in a fresh copy of the repository (see `Test_Results.md`).
- The mode of `java-analyzer/mvnw` in Git is `100644` (not executable); the pipeline sets it on Linux. Setting the
  executable bit in Git removes the need for that step.
