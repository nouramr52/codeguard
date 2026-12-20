# System Design — CodeGuard

This document describes the architecture and the main design decisions. All classes, files and
methods named here exist in the source code. The diagrams use Mermaid syntax (they render on GitHub,
in VS Code with a Mermaid extension, or at https://mermaid.live).

---

## 1. Architecture overview

CodeGuard is a three-tier local application.

| Tier | Technology | Responsibility | Location |
|---|---|---|---|
| Presentation | React 18, Vite, Tailwind CSS, Monaco Editor, Recharts | Editor, results, filters, report, settings, Rules and About pages | `frontend/` |
| Application | Node.js, Express | REST API, input validation, running the analyzer, score calculation, duplicate removal | `backend/` |
| Analysis | Java 17, Java Compiler API, JavaParser, Gson | Compiling in memory, AST analysis, mapping problems to the 22 rules | `java-analyzer/` |

```mermaid
flowchart LR
    U([User]) --> FE
    subgraph FE[React frontend :5173]
        ED[CodeEditor - Monaco]
        SUM[AnalysisSummary + SeverityChart]
        TAB[IssuesTable + IssueDetails]
        REP[ReportView]
    end
    FE -- "HTTP JSON /api/*" --> BE
    subgraph BE[Express backend :5000]
        RT[analysisRoutes.js]
        VAL[validation.js]
        SRV[analyzerService.js]
        SC[scoreService.js]
    end
    SRV -- "spawn java -jar, shell:false\nJSON on stdin / stdout" --> JA
    subgraph JA[Java analyzer JAR]
        MAIN[Main] --> ENG[AnalysisEngine]
        ENG --> CA[CompilerAnalyzer]
        ENG --> SA[SyntaxAnalyzer]
        ENG --> VA[VariableAnalyzer]
        ENG --> LA[LogicAnalyzer]
        LA --> LC[six checkers: conditions, control flow,\nempty branches, infinite loops,\nfor loops, division]
        ENG --> MA[MaintainabilityAnalyzer]
        ENG --> CX[ComplexityAnalyzer]
    end
```

### Why this design
- **Separate Java process:** Java has the official compiler API and the best Java parser (JavaParser).
  Running it as a command-line JAR keeps the analyzer independent of the web server, easy to test on
  its own (`java -jar codeguard-analyzer.jar File.java`), and avoids a Java web framework (Spring Boot is not allowed).
- **JSON over standard input/output:** no temporary files with user-controlled names, no network port
  for the analyzer, and no shell — the source code can never become a command.
- **Hybrid analysis:** the compiler is the most reliable source for syntax, type and flow errors
  (undefined variables, missing return, unreachable code). The AST is needed for everything the
  compiler accepts but is still a defect (unused variables, `if (x = true)`, infinite loops, duplicate code, naming).
- **Score in the backend:** the analyzer only reports facts; the educational score formula is
  presentation logic and can be changed without rebuilding the JAR.

## 2. Analysis pipeline

1. `Main` reads the JSON request from standard input and calls `AnalysisEngine.analyze()`.
2. `AnalysisEngine` normalizes line endings, parses the code with JavaParser (language level Java 17,
   Symbol Solver with the JDK's reflection type solver) and finds the public class name.
3. `CompilerAnalyzer.compile()` compiles the code **in memory** with `JavacTask.analyze()` — it stops
   after attribution and flow analysis, so no class file is written and nothing is executed. Options:
   `-proc:none -implicit:none -Xlint:none --release 17 -XDshould-stop.ifError=FLOW` (the last option makes javac
   still run flow analysis when type errors exist, so uninitialized variables and missing returns are found together with them).
4. If there are syntax errors, `SyntaxAnalyzer` maps them to SYN-01/02/03 (using `DelimiterScanner` to
   find unclosed braces), the AST checks are skipped and the result status is `partial`.
5. Otherwise `CompilerAnalyzer.mapSemanticErrors()` maps compiler errors to VAR-02, VAR-03, VAR-05,
   VAR-06, LOG-02, LOG-05, SYN-03 or CMP-01, and the three AST analyzers run.
6. `AnalysisEngine.mergeAndNumber()` merges compiler and AST findings: if both report the same rule on
   the same line, the compiler finding is kept (it is definite) and the AST example fix is copied to it.
7. The result is printed as JSON. The backend removes any remaining duplicates, counts severities and
   categories, and calculates the score.

### Rule-to-class mapping

| Class | Rules |
|---|---|
| `CompilerAnalyzer` | VAR-02, VAR-03, VAR-05, VAR-06 (implicit), LOG-02 (unreachable), LOG-05 (flow), SYN-03 (duplicate declaration), CMP-01 |
| `SyntaxAnalyzer` + `DelimiterScanner` | SYN-01, SYN-02, SYN-03 |
| `VariableAnalyzer` | VAR-01 / VAR-04 (one finding covering both), VAR-03 (fallback), VAR-06 (explicit casts) |
| `LogicAnalyzer` (dispatches to the checkers below) | LOG-01 to LOG-07 |
| `ConditionChecker` | LOG-01 |
| `ControlFlowChecker` | LOG-02 (dead code), LOG-05 (missing return) |
| `EmptyBranchChecker` | LOG-03 |
| `InfiniteLoopChecker` | LOG-04 |
| `ForLoopChecker` | LOG-06 |
| `DivisionChecker` | LOG-07 |
| `MaintainabilityAnalyzer` | QLT-01 to QLT-06 |
| `ComplexityAnalyzer` + `CodeMetrics` | no rule: cyclomatic complexity, nesting depth and code lines per method (report only) |

Each checker has one responsibility (lecture 9); `LogicAnalyzer` only walks the syntax tree and hands each node to the right
checker. `LogicSupport` holds the small helpers the checkers share. `SelfCheckTest` keeps the classes below 500 lines
and the methods at or below a cyclomatic complexity of 15.

## 3. UML class diagram (Java analyzer)

Only the main public methods and the private check methods that implement rules are shown.

```mermaid
classDiagram
    direction TB
    class Main {
        +main(String[] args)$
    }
    class AnalysisEngine {
        +analyze(AnalysisRequest request) AnalysisResult
        ~mergeAndNumber(List~Issue~ compilerIssues, List~Issue~ astIssues)$ List~Issue~
        -createParser() JavaParser
        -findClassName(...) String
        -checkFilename(...) void
    }
    class CompilerAnalyzer {
        +compile(String sourceCode, String className) void
        +isSyntaxError(String code)$ boolean
        +isCompilerAvailable() boolean
        +getSyntaxErrors() List~CompilerDiagnostic~
        +getSemanticErrors() List~CompilerDiagnostic~
        +mapSemanticErrors(String[] lines, AnalysisResult result) List~Issue~
    }
    class SyntaxAnalyzer {
        +analyze(String source, String[] lines, List~CompilerDiagnostic~ errors) List~Issue~
        +analyzeParserProblems(List~Problem~ problems) List~Issue~
        -mapSyntaxError(...) Issue
        -missingBraceIssue(...) Issue
    }
    class VariableAnalyzer {
        +analyze(CompilationUnit unit) List~Issue~
        -checkUnusedVariable(...) void
        -checkUninitializedVariable(...) void
        -checkUnsafeCast(...) void
    }
    class LogicAnalyzer {
        +analyze(CompilationUnit unit) List~Issue~
    }
    class ConditionChecker {
        ~checkCondition(...) void
        ~checkSelfComparison(...) void
    }
    class ControlFlowChecker {
        ~checkStatementsAfterJump(...) void
        ~checkMissingReturn(...) void
    }
    class EmptyBranchChecker {
        ~checkEmptyBranches(...) void
    }
    class InfiniteLoopChecker {
        ~checkInfiniteLoop(...) void
    }
    class ForLoopChecker {
        ~checkForLoop(...) void
    }
    class DivisionChecker {
        ~checkDivisionByZero(...) void
    }
    class ComplexityAnalyzer {
        +analyze(CompilationUnit unit) List~MethodMetric~
    }
    class MethodMetric {
        +getCyclomaticComplexity() int
        +getRating() String
    }
    class MaintainabilityAnalyzer {
        +MaintainabilityAnalyzer(AnalysisSettings settings)
        +analyze(CompilationUnit unit) List~Issue~
        -checkDuplicateCode(...) void
        -checkDocumentation(...) void
        -checkNaming(...) void
        -checkNesting(...) void
        -checkMethodLength(...) void
        -checkParameterCount(...) void
    }
    class AnalysisRequest {
        -String filename
        -String sourceCode
        -AnalysisSettings settings
        +getSettings() AnalysisSettings
    }
    class AnalysisSettings {
        -int maxNestingDepth
        -int maxMethodLines
        -int maxParameters
        -int minDuplicateStatements
        +applyDefaults() void
    }
    class AnalysisResult {
        -String status
        -Boolean compilationSuccessful
        -boolean astAnalysisCompleted
        -List~Issue~ issues
        -List~String~ warnings
        -List~String~ skippedChecks
        +error(String message)$ AnalysisResult
        +addWarning(String warning) void
    }
    class Issue {
        -String id
        -String ruleId
        -List~String~ relatedRules
        -String title
        -String category
        -String severity
        -String confidence
        -int line
        -int column
        -Integer endLine
        -String description
        -String whyItMatters
        -String suggestion
        -String exampleFix
        -String source
    }
    class CompilerDiagnostic {
        -String code
        -String message
        -int line
        -int column
        +getShortMessage() String
    }
    class AstUtils {
        +findLocalDeclaration(Node usage, String name)$ Node
        +findReferences(Node scope, Node decl, String name)$ List~NameExpr~
        +hasLoopExit(Statement body)$ boolean
        +modifiesVariable(Node node, String name)$ boolean
    }
    class TypeUtils {
        +typeOf(Expression e)$ String
        +isNarrowing(String source, String target)$ boolean
        +rangeOf(String type)$ String
    }
    class DelimiterScanner {
        +DelimiterScanner(String source)
        +missingClosingBraces() int
        +missingClosingParentheses() int
        +getSuspiciousBraceLine() int
    }

    Main ..> AnalysisEngine : uses
    Main ..> AnalysisRequest : reads JSON
    AnalysisEngine --> CompilerAnalyzer
    AnalysisEngine --> SyntaxAnalyzer
    AnalysisEngine --> VariableAnalyzer
    AnalysisEngine --> LogicAnalyzer
    AnalysisEngine --> MaintainabilityAnalyzer
    AnalysisEngine --> ComplexityAnalyzer
    ComplexityAnalyzer ..> MethodMetric : creates
    LogicAnalyzer --> ConditionChecker
    LogicAnalyzer --> ControlFlowChecker
    LogicAnalyzer --> EmptyBranchChecker
    LogicAnalyzer --> InfiniteLoopChecker
    LogicAnalyzer --> ForLoopChecker
    LogicAnalyzer --> DivisionChecker
    ForLoopChecker --> InfiniteLoopChecker
    AnalysisEngine ..> AnalysisResult : creates
    AnalysisRequest o-- AnalysisSettings
    AnalysisResult o-- "0..*" Issue
    CompilerAnalyzer o-- "0..*" CompilerDiagnostic
    SyntaxAnalyzer ..> DelimiterScanner
    VariableAnalyzer ..> AstUtils
    VariableAnalyzer ..> TypeUtils
    ConditionChecker ..> AstUtils
    DivisionChecker ..> AstUtils
    MaintainabilityAnalyzer ..> AnalysisSettings
    CompilerAnalyzer ..> Issue : creates
    SyntaxAnalyzer ..> Issue : creates
    VariableAnalyzer ..> Issue : creates
    ConditionChecker ..> Issue : creates
    DivisionChecker ..> Issue : creates
    MaintainabilityAnalyzer ..> Issue : creates
```

### Backend modules (Node.js, CommonJS)

| File | Exports |
|---|---|
| `server.js` | starts the app on `PORT` (default 5000) |
| `app.js` | Express app: JSON body limit 512 KB, `/api` routes, error handler (413, 400), serves `frontend/dist` if present |
| `routes/analysisRoutes.js` | `GET /health`, `GET /rules`, `POST /analyze` |
| `utils/validation.js` | `validateAnalysisRequest`, `getDefaultSettings`, `LIMITS`, `SETTING_RULES` |
| `services/analyzerService.js` | `runAnalyzer`, `parseAnalyzerOutput`, `checkAnalyzerHealth`, `getJavaCommand`, `AnalyzerError`, `ANALYZER_JAR` |
| `services/scoreService.js` | `calculateQualityScore`, `classifyScore`, `countBySeverity`, `countByCategory`, `removeDuplicateIssues`, `buildAnalysisResponse` |
| `data/rules.js` | `categories`, `rules` (22 checklist entries + CMP-01) |

### Frontend components (React)

| File | Responsibility |
|---|---|
| `App.jsx` | Router, settings state (localStorage), workspace and analysis state shared between pages |
| `pages/Analyzer.jsx` | Main workspace: toolbar, editor, summary, issues table, details, report button |
| `pages/Rules.jsx`, `pages/About.jsx` | Rule documentation; project information |
| `components/CodeEditor.jsx` | Monaco editor, markers, line highlighting, Ctrl+Enter |
| `components/AnalysisSummary.jsx`, `SeverityChart.jsx` | Score ring, counts, category bars, Recharts bar chart |
| `components/IssuesTable.jsx`, `IssueDetails.jsx`, `SeverityBadge.jsx` | Findings table, filters, details panel |
| `components/SettingsDialog.jsx` | Threshold settings with validation |
| `components/ReportView.jsx` | Printable report and JSON download |
| `services/analysisApi.js` | `analyzeCode`, `fetchRules`, `fetchHealth` |

## 4. Use case diagram

Mermaid has no native use case diagram; the flowchart below uses the same notation (actor and use cases).

```mermaid
flowchart LR
    Student([Student / Developer])
    Reviewer([Instructor / Reviewer])
    subgraph CodeGuard
        UC1((Enter or paste code))
        UC2((Upload .java file))
        UC3((Load example))
        UC4((Analyze code))
        UC5((View summary and score))
        UC6((Filter, search and sort findings))
        UC7((View finding details and fix))
        UC8((Configure thresholds))
        UC9((Print / export report))
        UC10((Browse rules))
        UC11((Read project information))
    end
    Student --> UC1
    Student --> UC2
    Student --> UC3
    Student --> UC4
    Student --> UC6
    Student --> UC7
    Student --> UC8
    Student --> UC10
    Reviewer --> UC3
    Reviewer --> UC4
    Reviewer --> UC5
    Reviewer --> UC9
    Reviewer --> UC11
    UC4 -. include .-> UC5
    UC7 -. extend .-> UC6
```

## 5. Sequence diagram — analyzing code

```mermaid
sequenceDiagram
    actor User
    participant UI as Analyzer.jsx
    participant API as analysisApi.js
    participant R as analysisRoutes.js
    participant V as validation.js
    participant S as analyzerService.js
    participant J as Java analyzer (Main)
    participant E as AnalysisEngine
    participant SC as scoreService.js

    User->>UI: click "Analyze Code"
    UI->>API: analyzeCode(filename, sourceCode, settings)
    API->>R: POST /api/analyze (JSON)
    R->>V: validateAnalysisRequest(body)
    alt invalid input
        V-->>R: errors
        R-->>API: 400 VALIDATION_ERROR
        API-->>UI: error message shown
    else valid
        V-->>R: cleaned value
        R->>S: runAnalyzer(request)
        S->>J: spawn java -jar (shell:false), write JSON to stdin
        J->>E: analyze(request)
        E->>E: parse (JavaParser), compile in memory (javac)
        E->>E: run analyzers, merge findings
        E-->>J: AnalysisResult
        J-->>S: JSON on stdout
        S->>S: parseAnalyzerOutput()
        S-->>R: raw result
        R->>SC: buildAnalysisResponse(result, duration)
        SC-->>R: deduplicated findings, counts, score
        R-->>API: 200 JSON
        API-->>UI: result
        UI-->>User: score, chart, table, editor markers
    end
    Note over S,J: Timeout after 30 s gives 504.<br/>Missing Java or JAR gives 503.
```

## 6. Data flow diagram

```mermaid
flowchart TD
    A[Java source code + file name + settings] -->|browser| B[Frontend validation:<br/>file name pattern, not empty]
    B -->|POST /api/analyze| C[Backend validation:<br/>size, lines, file name, setting ranges]
    C -->|JSON on stdin| D[AnalysisEngine]
    D --> E[JavaParser AST]
    D --> F[javac in-memory diagnostics]
    F -->|syntax errors| G[SyntaxAnalyzer]
    F -->|semantic errors| H[CompilerAnalyzer mapping]
    E --> I[Variable / Logic / Maintainability analyzers]
    G --> J[Merge findings]
    H --> J
    I --> J
    J -->|JSON on stdout| K[scoreService:<br/>remove duplicates, count, score]
    K -->|HTTP JSON| L[Frontend state]
    L --> M[Summary + chart]
    L --> N[Issues table + details]
    L --> O[Editor markers]
    L --> P[Report: print / JSON download]
```

## 7. Data model — one finding (JSON)

```json
{
  "id": "issue-1",
  "ruleId": "LOG-06",
  "relatedRules": ["LOG-04"],
  "title": "Loop counter moves in the wrong direction",
  "category": "Logic and Programming",
  "categoryKey": "logic",
  "severity": "High",
  "confidence": "Definite",
  "line": 42,
  "column": 9,
  "endLine": 44,
  "description": "The condition 'i <= books.size()' needs i to increase, but the update 'i--' decreases it. ...",
  "whyItMatters": "...",
  "suggestion": "...",
  "exampleFix": "for (int i = 0; i < books.size(); i++) {",
  "source": "Static Analysis"
}
```

## 8. Security design

| Threat | Countermeasure | Where |
|---|---|---|
| Command injection | `spawn(java, [...fixed args], { shell: false })`; user input is only written to stdin | `analyzerService.js` |
| Path traversal | File names must match `^[A-Za-z_$][A-Za-z0-9_$]*\.java$`; `/`, `\` and `..` rejected; the file name is never used as a path | `validation.js` |
| Running malicious code | The code is only compiled with `JavacTask.analyze()`; no class file is generated or loaded (verified by TC-ENG-13 / TC-INT-07 with `System.exit` in a static block) | `CompilerAnalyzer.java` |
| Denial of service | 512 KB body limit, 200,000 characters, 5,000 lines, 30 s timeout, 5 MB output limit, max. 3 parallel analyses, JVM `-Xmx512m` | backend |
| Information leakage | Internal errors return a generic 500 message; stack traces stay in the server log; `x-powered-by` disabled | `analysisRoutes.js`, `app.js` |

## 9. Design decisions on detection

- **Definite vs. Potential:** a finding is Definite when the code proves it (literal `/ 0`, `while (true)` without
  any exit, compiler error). It is Potential when it depends on runtime values (a counter that *may* still be
  zero, `==` between strings that might be interned).
- **One finding per problem:** VAR-01 and VAR-04 describe the same situation; CodeGuard reports one VAR-01
  finding with `relatedRules: ["VAR-04"]`. Compiler and AST findings for the same rule and line are merged.
- **Syntax errors first:** after a syntax error, javac does not perform type checking, so the other checks
  would give unreliable results; they are skipped and listed in `skippedChecks`, and the score is provisional.
- **Thresholds:** nesting depth 3, method length 30 code lines, 5 parameters and 4 duplicate statements are
  project decisions (the specification gives no values) and can be changed in the settings dialog.
