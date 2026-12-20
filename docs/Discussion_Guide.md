# Discussion Guide — CodeGuard

Questions the instructor is likely to ask, with short answers based on the actual implementation.
Each member should be able to answer the general questions and all questions about their own module.

---

## 1. General

**What does CodeGuard do?**
It analyzes one Java file without running it and reports defects from the 22 checklist entries of Task 2
(syntax, variables, logic, maintainability). Each finding has a severity, line/column, explanation,
suggestion and often an example fix. It also calculates a quality score and produces a report.

**What is static analysis? What is the difference to testing?**
Static analysis examines the source code without executing it. Testing (dynamic analysis) runs the
program with inputs. Static analysis finds problems early and on all paths, but it cannot know runtime
values, so some findings are only *potential*.

**Why did you use both the compiler and an AST?**
The compiler is the most reliable source for errors the language forbids (undefined variables, wrong
types, missing return, unreachable code). Many defects are legal Java though — unused variables,
`if (x = true)`, `while (true)` without exit, duplicate code, bad names. For those we walk the AST built by JavaParser.

**What is an AST?**
An Abstract Syntax Tree: a tree of the program's structure (class → method → statements → expressions)
without formatting details. Rules are implemented by visiting specific node types, e.g. every `ForStmt` or `BinaryExpr`.

**Is the submitted code executed? Is it safe?**
No. `CompilerAnalyzer` uses `JavacTask.analyze()`, which stops after type and flow analysis — no class
file is produced and nothing is loaded. Tests TC-ENG-13 and TC-INT-07 submit a class whose static
initializer calls `System.exit`; the analyzer still returns a normal result. The backend starts Java with
`spawn(..., { shell: false })`, a fixed JAR path, size limits and a 30-second timeout.

**Why a separate Java process instead of a Java web server?**
The brief forbids Spring Boot. A command-line JAR is simple, testable on its own, and communicates with
Express through JSON on standard input/output.

## 2. Syntax and compiler (Member 1)

**How do you find a missing semicolon?** javac reports the diagnostic `compiler.err.expected` with `';'`.
`SyntaxAnalyzer` maps it to SYN-01 and creates an example fix by adding `;` to the line.

**How do you know where a missing brace belongs?** javac only says "reached end of file". `DelimiterScanner`
counts braces outside strings and comments and uses indentation: the block whose closing brace is
missing is the one where a later line has smaller indentation than the opening line.

**Why are other checks skipped after a syntax error?** javac stops before type checking when the syntax is
invalid, and the AST may be incomplete. Results would be unreliable, so the analysis is marked *partial*,
the skipped checks are listed and the score is *provisional*.

**What is `-XDshould-stop.ifError=FLOW`?** A javac option that keeps flow analysis running even when type
errors exist. Without it, an undefined variable would hide an uninitialized variable or a missing return in the same file.

**What is CMP-01?** A supplementary rule for compiler errors that are not one of the 22 entries (e.g. calling a method that does not exist).

## 3. Variables (Member 2)

**Why one finding for VAR-01 and VAR-04?** "Unused variable" and "declared but never used" describe the same
situation. Reporting both would double the penalty, so there is one VAR-01 finding with `relatedRules: ["VAR-04"]`.

**Is `int x = 5; x = 7;` unused?** Yes — it is written but never read (TC-VAR-01-P2).

**What about a field with the same name in an inner class?** The scope resolver (`AstUtils.findLocalDeclaration`)
resolves each name to its declaration, so a use of the inner field does not count as a use of the local variable (TC-VAR-01-E1).

**How are undefined variables detected?** By the compiler (`compiler.err.cant.resolve`). If the unknown name
starts with an uppercase letter (like `StringUtils`) it is probably a missing library class, so CodeGuard shows a warning instead (TC-VAR-02-E2).

**What is an unsafe conversion?** A narrowing conversion that can lose data: `(int) 3.9` loses the fraction,
`(int) someLong` may overflow. Explicit casts are found in the AST; implicit ones (`int x = 3.5;`) by the compiler.
Constants that fit and `Math.round` results are not reported.

## 4. Logic (Member 3)

**Give an example of an incorrect conditional expression.** `if (isReady = true)` (assignment instead of comparison),
`x > 10 && x < 5` (contradiction), `name == "admin"` (reference comparison of strings), `x == x`.

**How do you detect infinite loops? Isn't that impossible?** In general it is undecidable (halting problem).
CodeGuard only reports clear cases: a constant-true condition with no `break`, `return`, `throw` or
`System.exit` in the body (Definite), or a condition whose variables are never changed in the loop.
If the body calls methods that could throw, it is only *Potential*.

**How is division by zero detected?** Literal zero divisors (`x / 0`) are Definite and Critical for integers.
For a local variable, the analyzer tracks whether it is zero or may be zero at the division and whether the
division is guarded (`if (d != 0)`, ternary, early return). Floating-point division gives Infinity instead of an
exception, so it is Medium.

**What is an incorrect loop condition?** For example `for (int i = 0; i < n; i--)` (wrong direction),
`for (int i = 10; i < 5; i++)` (never runs), `i != 10` with step 3 (skips the exit), `i <= arr.length` with `arr[i]` (off-by-one).

## 5. Maintainability and score (Member 4)

**How are duplicates found?** Statements are printed without comments and formatting (normalized), then
sequences of at least 4 identical consecutive statements (configurable) are searched in all blocks.

**Where do the thresholds come from?** The specification does not define them. We chose common values
(nesting 3, 30 lines, 5 parameters, 4 statements) and made them configurable.

**Explain the score.** `max(0, 100 − (C×15 + H×8 + M×4 + L×1))`, levels 90/75/50. It is a custom educational
metric, not an industry standard, and is marked provisional if checks were skipped.

**Why can code with a syntax error get "Excellent"?** Only the syntax finding could be counted — that is exactly
why the score is labeled provisional: the other checks did not run.

## 6. Frontend, backend and integration (Member 5)

**Describe the flow of one analysis.** React `analyzeCode()` → `POST /api/analyze` → `validation.js` →
`analyzerService.runAnalyzer()` spawns `java -jar codeguard-analyzer.jar` and writes JSON to stdin →
`Main` → `AnalysisEngine` → JSON on stdout → `scoreService.buildAnalysisResponse()` → JSON to React →
summary, table, editor markers.

**What happens if Java is missing / the JAR is not built / the analysis hangs?** 503 with a clear message;
the health check shows a banner. A hanging process is killed after 30 s and the API returns 504.

**How do you prevent path traversal?** The file name must match `Name.java`; `/`, `\` and `..` are rejected;
and the file name is never used as a file path (the code is compiled in memory).

**Why not Redux?** The state is small (workspace, settings, analysis result) and is lifted to `App.jsx`; Redux is not allowed anyway.

## 7. Testing

**How many tests?** 153 JUnit tests, 96 Jest tests and 42 Vitest tests, all passing (see Test_Results.md), plus a manual UI checklist of 23 items.

**How did you avoid false positives?** Every rule has negative tests, and two example files with valid code
(`CleanCode.java`, `SafePatterns.java`) must produce zero findings.

**What is an end-to-end test here?** `integration.test.js` sends real requests through Express to the real Java JAR.

## 8. Limitations — be honest

- One file; no third-party libraries.
- Runtime-dependent defects (user input, values from other methods) are not found.
- Heuristic rules (LOG-04, LOG-06, LOG-07, naming) cover documented cases only.
- The score is not a standard metric.
- Tested on Windows 10 only.

## 9. AI assistance

Be ready to say how the AI assistant was used (it generated large parts of the code, tests and documents from
the specification), and show that you understand and verified the code. The instructor may ask any member to
explain any line of their module.
