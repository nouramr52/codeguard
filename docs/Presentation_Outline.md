# PowerPoint Presentation Outline — CodeGuard

19 slides, about 12–15 minutes. The PowerPoint file itself still has to be created by the team; this outline
gives the content, the visuals to use and who presents. All numbers come from
[Test_Results.md](Test_Results.md) — update them if the tests are run again.

| # | Slide | Content | Visual | Presenter |
|---|---|---|---|---|
| 1 | Title | CodeGuard — Automated Java Code Quality Checker; SWE314, Fall 2026–2027; Dr. Wafaa Samy; team names and IDs | Logo (shield icon), screenshot of the Analyze page | 5 |
| 2 | Team and roles | Five members and their modules | Table from Team_Responsibilities.md | 5 |
| 3 | Problem and objective | Manual code review is slow and inconsistent; goal: find defects automatically, explain them and suggest fixes | Short before/after example | 5 |
| 4 | Task 2 requirements | 22 checklist entries in 4 categories; deliverables | Four category boxes with rule IDs | 5 |
| 5 | Static analysis | Definition; static vs. dynamic analysis; compiler + AST (hybrid); what an AST is | Small code snippet and its AST tree | 1 |
| 6 | System architecture | React → Express → Java JAR; JSON over HTTP and stdin/stdout | Architecture diagram (System_Design.md §1) | 5 |
| 7 | Technology stack | React, Vite, Tailwind, Monaco, Recharts; Node/Express; Java 17, Compiler API, JavaParser, Gson, Maven; JUnit, Jest, Supertest | Logos or table | 5 |
| 8 | Analysis pipeline | Parse → compile in memory → syntax mapping or semantic mapping + AST analyzers → merge → score | Sequence diagram (System_Design.md §5) | 1 |
| 9 | UML class diagram | `AnalysisEngine` and five analyzers, models, utilities | Class diagram (System_Design.md §3) | 1 |
| 10 | Syntax and compilation (SYN-01–03) | Compiler diagnostics mapped to rules; brace scanner; partial analysis and provisional score | Screenshot: missing brace example | 1 |
| 11 | Variables and data (VAR-01–06) | Unused / undefined / uninitialized / wrong type / unsafe conversion; VAR-01 + VAR-04 as one finding | Screenshot: variable example with VAR-06 details | 2 |
| 12 | Logic and programming (LOG-01–07) | Conditions, dead code, empty branches, infinite loops, missing return, loop conditions, division by zero; Definite vs. Potential | Screenshot: logic example sorted by severity | 3 |
| 13 | Code quality (QLT-01–06) | Duplicates, documentation, naming, nesting, length, parameters; configurable thresholds | Screenshot: settings dialog + QLT findings | 4 |
| 14 | Quality score and report | Formula, levels, provisional score, disclaimer; printable report and JSON export | Score ring screenshot, report screenshot | 4 |
| 15 | User interface | Editor, summary, issues table with filters, details panel, Rules and About pages | 3 screenshots | 5 |
| 16 | Security | No code execution, no shell, fixed JAR path, input limits, timeout, path traversal protection | Table from System_Design.md §8 | 5 |
| 17 | Testing strategy | Positive / negative / edge tests per rule; unit, API, end-to-end, manual UI checklist; false-positive control | Test pyramid | 4 |
| 18 | Test results | 153 JUnit + 96 Jest + 42 Vitest = 291 automated tests, all passing; 23 manual UI checks; defects found and fixed during testing | Results table, example results table | 4 |
| 19 | Limitations, future work and conclusion | Single file, no external libraries, heuristic rules, educational score; future: multi-file projects, more rules, IDE plugin; summary; questions | Bullet list | all |

## Speaker notes — key messages

- **Slide 5:** "We do not run the code. The compiler tells us what Java forbids; the AST lets us find what Java allows but is still wrong."
- **Slide 10:** "After a syntax error the compiler stops before type checking, so we skip the other checks instead of guessing — and say so."
- **Slide 12:** "Detecting every infinite loop is impossible in general. We detect clear cases and mark uncertain ones as Potential."
- **Slide 14:** "The score is our own educational metric, not an industry standard."
- **Slide 18:** "Clean code and valid code that only looks suspicious produce zero findings — that is how we control false positives."

## Disclosure

Add one line on the final slide or in the notes: "Developed with the help of an AI coding assistant; the team reviewed,
tested and can explain all code." Adapt it to the course's rules on AI use.
