package com.codeguard.analyzer;

import com.codeguard.model.AnalysisRequest;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.Issue;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs the complete hybrid analysis:
 * 1. compiler-based analysis (javac) for syntax, type and flow errors,
 * 2. AST-based analysis (JavaParser) for the variable, logic and maintainability rules,
 * 3. merging of both result lists without duplicates.
 */
public class AnalysisEngine {

    /** How many of the most complex methods the result lists. */
    private static final int REPORTED_METHODS = 10;

    private static final Pattern PUBLIC_TYPE =
            Pattern.compile("public\\s+(?:(?:final|abstract|sealed|strictfp)\\s+)*(?:class|interface|enum|record)\\s+(\\w+)");
    private static final Pattern ANY_TYPE =
            Pattern.compile("(?:class|interface|enum|record)\\s+(\\w+)");

    /** Runs the complete analysis of one request: parsing, compiler checks, AST checks and merging of the findings. */
    public AnalysisResult analyze(AnalysisRequest request) {
        long start = System.currentTimeMillis();
        String source = request.getSourceCode().replace("\r\n", "\n");
        String filename = request.getFilename();

        if (source.isBlank()) {
            AnalysisResult empty = AnalysisResult.error("No source code was provided.");
            empty.setFilename(filename);
            return empty;
        }

        AnalysisResult result = new AnalysisResult();
        result.setFilename(filename);
        String[] lines = source.split("\n", -1);
        result.setTotalLines(source.endsWith("\n") ? lines.length - 1 : lines.length);

        // Step 1: parse the code into an AST (this does not need the compiler)
        ParseResult<CompilationUnit> parsed = parse(source);
        boolean parserOverflowed = parsed == null;
        CompilationUnit unit = !parserOverflowed && parsed.isSuccessful() ? parsed.getResult().orElse(null) : null;

        String className = findClassName(unit, source, filename);
        result.setAnalyzedClassName(className);
        checkFilename(filename, className, unit, source, result);

        List<Issue> compilerIssues = new ArrayList<>();

        // Step 2: compiler-based analysis
        boolean hasSyntaxErrors = runCompilerChecks(new SourceFile(source, lines, className), parsed, result, compilerIssues);

        // Step 3: AST-based analysis
        List<Issue> astIssues = runAstChecks(unit, parserOverflowed, request, result);

        result.setIssues(mergeAndNumber(compilerIssues, astIssues));
        result.setStatus(result.isAstAnalysisCompleted() && !hasSyntaxErrors ? "completed" : "partial");
        result.setAnalyzerDurationMs(System.currentTimeMillis() - start);
        return result;
    }

    /** The submitted code: its text, its lines and the name of its public class. */
    private record SourceFile(String text, String[] lines, String className) {
    }

    /** Compiles the code and maps its errors to issues. Returns true when the code has syntax errors. */
    private boolean runCompilerChecks(SourceFile file, ParseResult<CompilationUnit> parsed, AnalysisResult result,
                                      List<Issue> compilerIssues) {
        CompilerAnalyzer compiler = new CompilerAnalyzer();
        compiler.compile(file.text(), file.className());
        SyntaxAnalyzer syntaxAnalyzer = new SyntaxAnalyzer();

        if (!compiler.isCompilerAvailable()) {
            result.setCompilerAvailable(false);
            result.setCompilationSuccessful(null);
            result.addWarning("The Java compiler is not available (the analyzer must run on a JDK, not a JRE). "
                    + "Compiler-based checks were skipped; only AST-based checks were performed.");
            boolean hasParserProblems = parsed == null || !parsed.isSuccessful();
            if (parsed != null && hasParserProblems) {
                compilerIssues.addAll(syntaxAnalyzer.analyzeParserProblems(parsed.getProblems()));
            }
            return hasParserProblems;
        }

        List<Issue> syntaxIssues = syntaxAnalyzer.analyze(file.text(), file.lines(), compiler.getSyntaxErrors());
        boolean hasSyntaxErrors = !syntaxIssues.isEmpty();
        compilerIssues.addAll(syntaxIssues);
        if (hasSyntaxErrors) {
            // After a syntax error the compiler's later checks are unreliable
            result.addWarning("Type and flow checks were skipped because the code contains syntax errors. "
                    + "Fix the syntax errors and analyze the code again for a complete result.");
        } else {
            compilerIssues.addAll(compiler.mapSemanticErrors(file.lines(), result));
        }
        result.setCompilationSuccessful(compiler.getErrors().isEmpty());
        return hasSyntaxErrors;
    }

    /** Runs the variable, logic and maintainability analyzers, or records which checks were skipped. */
    private List<Issue> runAstChecks(CompilationUnit unit, boolean parserOverflowed, AnalysisRequest request,
                                     AnalysisResult result) {
        List<Issue> astIssues = new ArrayList<>();
        if (unit != null) {
            astIssues.addAll(new VariableAnalyzer().analyze(unit));
            astIssues.addAll(new LogicAnalyzer().analyze(unit));
            astIssues.addAll(new MaintainabilityAnalyzer(request.getSettings()).analyze(unit));
            result.setMethodMetrics(new ComplexityAnalyzer().analyze(unit), REPORTED_METHODS);
            result.setAstAnalysisCompleted(true);
        } else {
            result.setAstAnalysisCompleted(false);
            result.getSkippedChecks().addAll(List.of(
                    "VAR-01", "VAR-04", "VAR-06", "LOG-01", "LOG-03", "LOG-04", "LOG-06", "LOG-07",
                    "QLT-01", "QLT-02", "QLT-03", "QLT-04", "QLT-05", "QLT-06"));
            String reason = parserOverflowed
                    ? "because it is nested too deeply (thousands of levels of parentheses or blocks)"
                    : "because of syntax errors";
            result.addWarning("The code could not be converted into an abstract syntax tree " + reason + ", "
                    + "so the AST-based checks (unused variables, logic and maintainability rules) were not performed. "
                    + "The quality score is provisional.");
        }
        return astIssues;
    }

    /** Parses the code. Returns null when the parser runs out of stack space on extremely deeply nested code. */
    private ParseResult<CompilationUnit> parse(String source) {
        try {
            return createParser().parse(source);
        } catch (StackOverflowError e) {
            System.err.println("The parser stopped on deeply nested code: " + e);
            return null;
        }
    }

    private JavaParser createParser() {
        // The symbol solver lets JavaParser find the types of expressions (for example int or double)
        ParserConfiguration configuration = new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17)
                .setSymbolResolver(new JavaSymbolSolver(new ReflectionTypeSolver()));
        return new JavaParser(configuration);
    }

    /** The compiler needs the public class name as the file name (public class Main -> Main.java). */
    private String findClassName(CompilationUnit unit, String source, String filename) {
        if (unit != null) {
            for (TypeDeclaration<?> type : unit.getTypes()) {
                if (type.isPublic()) return type.getNameAsString();
            }
        }
        Matcher publicType = PUBLIC_TYPE.matcher(source);
        if (publicType.find()) return publicType.group(1);

        String fromFilename = filename.endsWith(".java") ? filename.substring(0, filename.length() - 5) : filename;
        if (fromFilename.matches("[A-Za-z_$][A-Za-z0-9_$]*")) return fromFilename;
        Matcher anyType = ANY_TYPE.matcher(source);
        return anyType.find() ? anyType.group(1) : "Main";
    }

    private void checkFilename(String filename, String className, CompilationUnit unit, String source,
                               AnalysisResult result) {
        boolean hasPublicType = PUBLIC_TYPE.matcher(source).find();
        if (hasPublicType && !filename.equals(className + ".java")) {
            result.addWarning("The file is named '" + filename + "' but declares the public type '" + className
                    + "'. Java requires the file to be named '" + className + ".java'; CodeGuard analyzed it under that name.");
        }
        if (unit != null) {
            long publicTypes = unit.getTypes().stream().filter(TypeDeclaration::isPublic).count();
            if (publicTypes > 1) {
                result.addWarning("The file declares more than one public top-level type. Java allows only one per file.");
            }
        }
    }

    /**
     * Combines compiler and AST findings. When both report the same rule on the same line,
     * only the first finding is kept (compiler findings are added first), but a corrected-code
     * example from the AST finding is copied over if the compiler finding has none.
     */
    static List<Issue> mergeAndNumber(List<Issue> compilerIssues, List<Issue> astIssues) {
        Map<String, Issue> unique = new LinkedHashMap<>();
        List<Issue> all = new ArrayList<>(compilerIssues);
        all.addAll(astIssues);
        for (Issue issue : all) {
            String key = issue.getRuleId() + "@" + issue.getLine();
            Issue existing = unique.get(key);
            if (existing == null) {
                unique.put(key, issue);
            } else if (existing.getExampleFix() == null && issue.getExampleFix() != null) {
                existing.exampleFix(issue.getExampleFix());
            }
        }
        List<Issue> merged = new ArrayList<>(unique.values());
        merged.sort(Comparator.comparingInt(Issue::getLine).thenComparingInt(Issue::getColumn));
        for (int i = 0; i < merged.size(); i++) {
            merged.get(i).setId("issue-" + (i + 1));
        }
        return merged;
    }
}
