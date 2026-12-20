# Demo Video Script — CodeGuard (about 7 minutes, 5 speakers)

## Before recording

1. Run `npm run dev` and open http://localhost:5173. Wait until no banner is shown (Java found, JAR built).
2. Open Settings → **Reset to Defaults** → Save, so the thresholds are 3 / 30 / 5 / 4.
3. Close other applications and notifications. Browser zoom 100–110 %, window at least 1366 px wide.
4. Do one test run of every step below — the first analysis after starting takes slightly longer.
5. Record the screen with audio, for example with OBS Studio (free) or the Windows Xbox Game Bar (`Win + G`)
   or PowerPoint → Insert → Screen Recording. Each speaker can record their part separately; join the clips in a video editor (e.g. Clipchamp on Windows).
6. Export as MP4 (1080p). Check that the code in the editor is readable in the video.

Speaker labels below are the module owners from [Team_Responsibilities.md](Team_Responsibilities.md).
Replace "[Name]" with the real names.

---

## Part 1 — Introduction and overview (Speaker 5, ~1:15)

**Screen:** About page, then the Analyze page.

> "Hello, we are team [..] from SWE314. Our project is CodeGuard, an automated Java code quality checker
> for Task 2. It analyzes Java code without running it — this is static analysis — and reports defects from
> the 22 checklist entries in four categories, each with a severity, line number, explanation and suggested fix."

- Show the architecture diagram on the About page: "React frontend, Express REST API, and a Java analysis engine
  that uses the real Java compiler and JavaParser. The backend starts the Java analyzer as a separate process and
  exchanges JSON with it."
- Go to **Analyze**: "The editor is the Monaco editor. We can paste code, upload a `.java` file, or load an example."

## Part 2 — Syntax and compilation defects (Speaker 1, ~1:15)

**Screen:** Load Example → *Missing closing brace* → Analyze.

> "When code has a syntax error, the Java compiler reports it. We map the compiler's messages to our rules.
> Here a closing brace is missing — SYN-01. CodeGuard points to line 9, where the `if` block is not closed, using brace counting and indentation."

- Click **View details**: show explanation and suggested fix.
- Point to the summary: "Compilation failed, the AST analysis was not possible, so the result is partial and the score is marked **provisional**."
- Load *Unclosed string and parenthesis* → Analyze: "Two SYN-02 findings: an unclosed string literal and an unclosed parenthesis."

## Part 3 — Variables and data handling (Speaker 2, ~1:15)

**Screen:** Load Example → *Variable and type defects* → Analyze.

> "This file compiles with errors that the compiler and our AST analysis find together."

- Filter **Category → Variables and Data**. Walk through: unused variable (VAR-01, which also covers VAR-04 — one finding, not two),
  undefined variable (VAR-02), uninitialized variable (VAR-03), String assigned to int (VAR-05), and the unsafe cast from double to int (VAR-06).
- Click VAR-06 → show the suggestion `Math.round` and **Copy suggested code**.

## Part 4 — Logic and programming defects (Speaker 3, ~1:30)

**Screen:** Load Example → *Logic errors* → Analyze.

> "Logic defects are legal Java, so the compiler accepts most of them. We find them by walking the abstract syntax tree."

- Sort by **severity**: "Division by zero is Critical." Open LOG-07: literal `/ 0` is *Definite*.
- Show LOG-01 `if (isReady = true)`, LOG-04 `while (i < 10)` where `i` never changes, LOG-06 counter moving in the wrong direction, LOG-02 unreachable statement after `return`.
- Explain **Definite vs. Potential**: "Some findings depend on runtime values. For example, a counter that may still be zero after a loop is labeled Potential — a human should review it."
- Mention honestly: "Detecting all infinite loops is impossible in general; we detect clear cases and document the limits on the Rules page."

## Part 5 — Maintainability, score and report (Speaker 4, ~1:30)

**Screen:** Load Example → *Maintainability problems* → Analyze.

> "The last category is code quality: duplicate code, missing documentation, naming conventions, deep nesting, long methods and too many parameters."

- Click the QLT-01 finding — the editor highlights the duplicated block.
- Open **Settings**, change *Maximum method length* to 10, save: "The results are now marked outdated." Analyze again: one more QLT-05 finding (line 34). Then Reset to Defaults and save.
- Explain the score (click *How is this calculated?*): "100 minus 15 per Critical, 8 per High, 4 per Medium, 1 per Low. It is our own educational metric, not an industry standard."
- Load *Mixed defects* → Analyze → **View and Export Report** → show the sections, **Download JSON**, **Print / Save as PDF**.

## Part 6 — Testing and conclusion (Speaker 5 or all, ~0:45)

**Screen:** Rules page, then a terminal with `npm test` output (pre-recorded) or the Test_Results document.

> "Every rule has positive, negative and edge-case tests: 153 JUnit tests for the analyzer, 96 Jest tests for the
> backend, including end-to-end tests with the real Java analyzer, and 42 Vitest tests for the interface. Clean code and valid code that only looks suspicious
> produce zero findings. The Rules page documents every rule and its limitations."

> "Thank you for watching."

---

## Timing check

| Part | Speaker | Target |
|---|---|---|
| 1 Introduction | 5 | 1:15 |
| 2 Syntax | 1 | 1:15 |
| 3 Variables | 2 | 1:15 |
| 4 Logic | 3 | 1:30 |
| 5 Maintainability, score, report | 4 | 1:30 |
| 6 Testing, conclusion | 5 / all | 0:45 |
| **Total** | | **7:30** |

If the video gets longer than 8 minutes, shorten Part 4 (show three logic findings instead of five) and Part 5 (skip the settings change).
