package com.codeguard.analyzer;

import com.codeguard.model.AnalysisResult;
import com.codeguard.model.CompilerDiagnostic;
import com.codeguard.model.Issue;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Runs the real Java compiler (javax.tools.JavaCompiler) on the submitted code and
 * collects its error messages. The code is only analyzed: no .class files are generated
 * and the program is never executed.
 *
 * Syntax errors are handed to {@link SyntaxAnalyzer}; this class maps the remaining
 * (semantic) compiler errors to the checklist rules.
 */
public class CompilerAnalyzer {

    /** javac error codes that are produced while reading (parsing) the source text. */
    private static final Set<String> SYNTAX_ERROR_CODES = Set.of(
            "compiler.err.premature.eof", "compiler.err.not.stmt", "compiler.err.else.without.if",
            "compiler.err.orphaned", "compiler.err.catch.without.try", "compiler.err.finally.without.try",
            "compiler.err.try.without.catch.finally.or.resource.decls", "compiler.err.invalid.meth.decl.ret.type.req",
            "compiler.err.variable.not.allowed", "compiler.err.dot.class.expected", "compiler.err.illegal.char",
            "compiler.err.illegal.esc.char", "compiler.err.malformed.fp.lit", "compiler.err.int.number.too.large",
            "compiler.err.empty.char.lit", "compiler.err.illegal.line.end.in.char.lit",
            "compiler.err.repeated.modifier", "compiler.err.varargs.must.be.last", "compiler.err.this.as.identifier",
            "compiler.err.illegal.unicode.esc", "compiler.err.invalid.hex.number", "compiler.err.invalid.binary.number");

    private static final Pattern CONVERSION = Pattern.compile("incompatible types: (.+) cannot be converted to (.+)");
    private static final Pattern UNINITIALIZED = Pattern.compile("variable (\\w+) might not have been initialized");

    /** javac reports this when "import static" names a class it cannot find (usually an external library). */
    private static final String STATIC_IMPORT_UNAVAILABLE = "compiler.err.static.imp.only.classes.and.interfaces";
    private static final Pattern STATIC_IMPORT = Pattern.compile("import\\s+static\\s+[\\w.]*\\.(\\w+|\\*)\\s*;");

    private final List<CompilerDiagnostic> errors = new ArrayList<>();
    private final Set<String> unavailableStaticMembers = new HashSet<>();
    private boolean unavailableStaticWildcard;
    private boolean externalTypeSeen;
    private boolean compilerAvailable = true;

    /**
     * Compiles the source code in memory. The file is given the name of its public class
     * because Java requires "public class Main" to be stored in "Main.java".
     */
    public void compile(String sourceCode, String className) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            // This happens when the analyzer runs on a JRE instead of a JDK
            compilerAvailable = false;
            return;
        }

        Path workspace = null;
        try {
            // An empty, private folder is used as the class path, so no user libraries are loaded
            workspace = Files.createTempDirectory("codeguard-");
            List<String> options = new ArrayList<>(List.of(
                    "-proc:none",                       // no annotation processing
                    "-implicit:none",
                    "-Xlint:none",                      // warnings are not needed
                    "-Xmaxerrs", "100",
                    "-classpath", workspace.toString(),
                    "-sourcepath", workspace.toString(),
                    "-d", workspace.toString(),
                    "--release", "17",
                    // Keep running flow analysis (uninitialized variables, missing returns,
                    // unreachable code) even when an earlier type error was found
                    "-XDshould-stop.ifError=FLOW"));

            runCompiler(compiler, options, sourceCode, className);
        } catch (IOException e) {
            System.err.println("Could not create a temporary compiler workspace: " + e.getMessage());
            compilerAvailable = false;
        } finally {
            deleteFolder(workspace);
        }
    }

    private void runCompiler(JavaCompiler compiler, List<String> options, String sourceCode, String className) {
        DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
        JavaFileObject sourceFile = inMemorySource(sourceCode, className);

        // Whatever javac prints about its own failures is collected here instead of flooding the error output
        StringWriter compilerOutput = new StringWriter();
        JavaCompiler.CompilationTask task = compiler.getTask(compilerOutput, null, collector, options, null, List.of(sourceFile));
        try {
            if (task instanceof com.sun.source.util.JavacTask) {
                // analyze() parses and checks the code without writing any .class files
                ((com.sun.source.util.JavacTask) task).analyze();
            } else {
                task.call();
            }
        } catch (IOException e) {
            System.err.println("Compiler analysis failed: " + e.getMessage());
        } catch (RuntimeException | StackOverflowError e) {
            // The compiler itself crashed, for example on 3,000 nested parentheses or on a module declaration.
            // This is reported as one file-level finding; the rest of the analysis still runs.
            System.err.println("The Java compiler stopped with " + e);
            errors.add(failureDiagnostic(e));
        }

        collectErrors(collector);
    }

    private static JavaFileObject inMemorySource(String sourceCode, String className) {
        return new SimpleJavaFileObject(URI.create("string:///" + className + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return sourceCode;
            }
        };
    }

    /** Keeps only the errors (not the warnings) and sorts them by position. */
    private void collectErrors(DiagnosticCollector<JavaFileObject> collector) {
        for (Diagnostic<? extends JavaFileObject> diagnostic : collector.getDiagnostics()) {
            if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                errors.add(new CompilerDiagnostic(diagnostic.getCode(), diagnostic.getMessage(Locale.ENGLISH),
                        positionOrFileStart(diagnostic.getLineNumber()), positionOrFileStart(diagnostic.getColumnNumber())));
            }
        }
        errors.sort(Comparator.comparingInt(CompilerDiagnostic::getLine).thenComparingInt(CompilerDiagnostic::getColumn));
    }

    /** javac uses Diagnostic.NOPOS (-1) for an error without a position; such an error belongs to the file as a whole. */
    static int positionOrFileStart(long position) {
        return position < 1 ? 1 : Math.toIntExact(Math.min(position, Integer.MAX_VALUE));
    }

    /** Describes a crash of the compiler itself as a file-level error, so it can be shown like any other finding. */
    static CompilerDiagnostic failureDiagnostic(Throwable failure) {
        String message = isStackOverflow(failure)
                ? "The code is nested too deeply for the Java compiler to process it"
                : "The Java compiler could not process this code and stopped with an internal error ("
                        + failure.getClass().getSimpleName() + "). Compiler-based checks were skipped for this file";
        return new CompilerDiagnostic("codeguard.compiler.failure", message, 1, 1);
    }

    /** javac usually wraps a StackOverflowError in an IllegalStateException, so the whole cause chain is checked. */
    private static boolean isStackOverflow(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof StackOverflowError) return true;
            if (cause.getCause() == cause) break;
        }
        return false;
    }

    public static boolean isSyntaxError(String code) {
        return SYNTAX_ERROR_CODES.contains(code)
                || code.startsWith("compiler.err.expected")
                || code.startsWith("compiler.err.unclosed")
                || code.startsWith("compiler.err.illegal.start.of");
    }

    public boolean isCompilerAvailable() {
        return compilerAvailable;
    }

    public List<CompilerDiagnostic> getErrors() {
        return errors;
    }

    public List<CompilerDiagnostic> getSyntaxErrors() {
        return errors.stream().filter(error -> isSyntaxError(error.getCode())).toList();
    }

    public List<CompilerDiagnostic> getSemanticErrors() {
        return errors.stream().filter(error -> !isSyntaxError(error.getCode())).toList();
    }

    /**
     * Converts semantic compiler errors (undefined symbols, type errors, flow errors)
     * into issues. Missing external classes are reported as warnings instead of defects.
     */
    public List<Issue> mapSemanticErrors(String[] sourceLines, AnalysisResult result) {
        List<Issue> issues = new ArrayList<>();
        collectExternalReferences(sourceLines);
        for (CompilerDiagnostic error : getSemanticErrors()) {
            Issue issue = mapSemanticError(error, sourceLines, result);
            if (issue != null) {
                issues.add(issue.fromCompiler());
            }
        }
        return issues;
    }

    private Issue mapSemanticError(CompilerDiagnostic error, String[] sourceLines, AnalysisResult result) {
        String code = error.getCode();
        String message = error.getShortMessage();
        int line = error.getLine();
        int column = error.getColumn();

        if (code.startsWith("compiler.err.cant.resolve")) {
            return mapUnresolvedSymbol(error, result, sourceLines);
        }
        if (code.equals("compiler.err.doesnt.exist")) {
            result.addWarning("Line " + line + ": " + message + ". External libraries are not available to CodeGuard, "
                    + "so code that depends on them could not be fully checked. This is not counted as a defect.");
            return null;
        }
        if (code.equals(STATIC_IMPORT_UNAVAILABLE)) {
            result.addWarning("Line " + line + ": the class of this static import is not available. External libraries "
                    + "are not available to CodeGuard, so code that uses the imported members could not be fully checked. "
                    + "This is not counted as a defect.");
            return null;
        }
        if (code.equals("compiler.err.prob.found.req")) {
            return mapIncompatibleTypes(error, sourceLines);
        }
        if (code.equals("compiler.err.incomparable.types") || code.startsWith("compiler.err.operator.cant.be.applied")) {
            return new Issue("VAR-05", "Incompatible operand types", Issue.HIGH, Issue.DEFINITE, line, column)
                    .description("The compiler reports: " + message + ".")
                    .suggestion("Make sure both operands have compatible types, or convert one of them explicitly "
                            + "(for example with Integer.parseInt or String.valueOf).");
        }
        return mapFlowOrScopeError(error);
    }

    /** Uninitialized variables, missing returns, unreachable code and duplicate names; anything else is CMP-01. */
    private Issue mapFlowOrScopeError(CompilerDiagnostic error) {
        switch (error.getCode()) {
            case "compiler.err.var.might.not.have.been.initialized":
            case "compiler.err.var.not.initialized.in.default.constructor":
                return uninitializedVariableIssue(error);
            case "compiler.err.missing.ret.stmt":
                return missingReturnIssue(error);
            case "compiler.err.unreachable.stmt":
                return unreachableStatementIssue(error);
            case "compiler.err.already.defined":
                return duplicateDeclarationIssue(error);
            default:
                return genericCompilerIssue(error);
        }
    }

    private Issue uninitializedVariableIssue(CompilerDiagnostic error) {
        Matcher matcher = UNINITIALIZED.matcher(error.getShortMessage());
        String name = matcher.find() ? matcher.group(1) : "the variable";
        int line = error.getLine();
        return new Issue("VAR-03", "Uninitialized variable '" + name + "'", Issue.HIGH, Issue.DEFINITE, line, error.getColumn())
                .description("The value of '" + name + "' is read on line " + line
                        + " before it has been given a value on every possible path.")
                .suggestion("Assign an initial value when declaring '" + name
                        + "', or make sure every branch assigns it before it is used.");
    }

    private Issue missingReturnIssue(CompilerDiagnostic error) {
        return new Issue("LOG-05", "Missing return statement", Issue.HIGH, Issue.DEFINITE, error.getLine(), error.getColumn())
                .description("The method ending on line " + error.getLine()
                        + " declares a return type but can reach its end without returning a value.")
                .suggestion("Add a return statement that returns a value of the declared type on every path, "
                        + "or change the return type to void if no value is needed.");
    }

    private Issue unreachableStatementIssue(CompilerDiagnostic error) {
        return new Issue("LOG-02", "Unreachable statement", Issue.HIGH, Issue.DEFINITE, error.getLine(), error.getColumn())
                .description("The statement on line " + error.getLine() + " can never be executed because the code before it "
                        + "always leaves the block (return, throw, break, continue or an endless loop).")
                .suggestion("Remove the unreachable statement or move it before the statement that exits the block.");
    }

    private Issue duplicateDeclarationIssue(CompilerDiagnostic error) {
        return new Issue("SYN-03", "Duplicate declaration", Issue.HIGH, Issue.DEFINITE, error.getLine(), error.getColumn())
                .description("The compiler reports: " + error.getShortMessage()
                        + ". A name can only be declared once in the same scope.")
                .suggestion("Rename one of the declarations or reuse the existing variable instead of declaring it again.");
    }

    private Issue genericCompilerIssue(CompilerDiagnostic error) {
        return new Issue("CMP-01", "Compilation error", Issue.HIGH, Issue.DEFINITE, error.getLine(), error.getColumn())
                .description("The compiler reports: " + error.getShortMessage() + ".")
                .suggestion("Fix this compilation error; the program cannot run until the whole file compiles.");
    }

    /**
     * Runs before the errors are mapped, and remembers what comes from libraries CodeGuard does not have:
     * - unavailableStaticMembers: names from "import static org.lib.Tools.check;"  (here: "check")
     * - unavailableStaticWildcard: true after "import static org.lib.Tools.*;"     (any name may come from it)
     * - externalTypeSeen: true when some class or package could not be found
     * Later, an unknown name that matches one of these becomes a warning instead of a defect.
     */
    private void collectExternalReferences(String[] sourceLines) {
        unavailableStaticMembers.clear();
        unavailableStaticWildcard = false;
        externalTypeSeen = false;
        for (CompilerDiagnostic error : getSemanticErrors()) {
            if (isMissingType(error)) externalTypeSeen = true;
            // "import static x.Y.member;" gives the first code, "import static x.Y.*;" reports a missing package
            if (!error.getCode().equals(STATIC_IMPORT_UNAVAILABLE) && !error.getCode().equals("compiler.err.doesnt.exist")) continue;
            int line = error.getLine();
            if (line < 1 || line > sourceLines.length) continue;
            Matcher matcher = STATIC_IMPORT.matcher(sourceLines[line - 1]);
            if (!matcher.find()) continue;
            if (matcher.group(1).equals("*")) {
                unavailableStaticWildcard = true;
            } else {
                unavailableStaticMembers.add(matcher.group(1));
            }
        }
    }

    /** A package or class that the compiler cannot find, usually from an external library or another file. */
    private static boolean isMissingType(CompilerDiagnostic error) {
        if (error.getCode().equals("compiler.err.doesnt.exist") || error.getCode().equals(STATIC_IMPORT_UNAVAILABLE)) {
            return true;
        }
        if (!error.getCode().startsWith("compiler.err.cant.resolve")) return false;
        String kind = symbolOf(error).kind();
        return kind.equals("class") || kind.equals("package");
    }

    /**
     * True for an enum constant written as a case label, for example "case ACTIVE:" or "case A, B ->".
     * The pattern means: the word "case", then optionally other labels followed by commas, then this name.
     */
    private static boolean isCaseLabel(String[] sourceLines, int line, String name) {
        if (line < 1 || line > sourceLines.length) return false;
        return Pattern.compile("\\bcase\\s+(?:[\\w$.]+\\s*,\\s*)*" + Pattern.quote(name) + "\\b").matcher(sourceLines[line - 1]).find();
    }

    private boolean isUnavailableStaticMember(String symbolName) {
        return unavailableStaticWildcard || unavailableStaticMembers.contains(memberName(symbolName));
    }

    /** "assertEquals(int,int)" becomes "assertEquals". */
    private static String memberName(String symbolName) {
        int parenthesis = symbolName.indexOf('(');
        return parenthesis < 0 ? symbolName : symbolName.substring(0, parenthesis);
    }

    /** What the compiler could not find: its kind ("variable", "method", "class" or "package") and its name. */
    private record Symbol(String kind, String name) {
    }

    /**
     * Reads the symbol from the compiler message. javac writes it on its own line, for example:
     * <pre>
     *   cannot find symbol
     *     symbol:   variable total
     * </pre>
     * which gives kind "variable" and name "total".
     */
    private static Symbol symbolOf(CompilerDiagnostic error) {
        String kind = "";
        String name = "";
        for (String detail : error.getMessage().split("\n")) {
            String trimmed = detail.trim();
            if (trimmed.startsWith("symbol:")) {
                String[] parts = trimmed.substring("symbol:".length()).trim().split("\\s+", 2);
                kind = parts[0];
                name = parts.length > 1 ? parts[1] : "";
            }
        }
        return new Symbol(kind, name);
    }

    private static Issue undefinedVariableIssue(String name, int line, int column) {
        return new Issue("VAR-02", "Undefined variable '" + name + "'", Issue.HIGH, Issue.DEFINITE, line, column)
                .description("'" + name + "' is used on line " + line
                        + ", but no variable with this name is declared in the current scope.")
                .suggestion("Declare '" + name + "' before using it, or check the spelling. "
                        + "A variable declared inside a block { } is not visible outside that block.")
                .exampleFix("int " + name + " = 0; // declare it before the first use");
    }

    /**
     * A warning text when the unresolved name comes from something CodeGuard does not have: a method or constant of a
     * static import of an unavailable library, or the constant of an enum in a case label. Otherwise null.
     */
    private String externalDependencyWarning(String kind, String name, int line, String[] sourceLines) {
        if ((kind.equals("method") || kind.equals("variable")) && isUnavailableStaticMember(name)) {
            return "Line " + line + ": '" + memberName(name) + "' comes from a static import of a library that is "
                    + "not available to CodeGuard, so it could not be checked. This is not counted as a defect.";
        }
        if (kind.equals("variable") && externalTypeSeen && isCaseLabel(sourceLines, line, name)) {
            return "Line " + line + ": '" + name + "' is a case label of a switch on a type that is not available to "
                    + "CodeGuard (probably an enum from a library or another file), so it could not be checked. "
                    + "This is not counted as a defect.";
        }
        return null;
    }

    /**
     * "cannot find symbol" errors. The decision is made in four steps:
     * 1. the name comes from a library CodeGuard does not have  -> warning, not a defect
     * 2. an unknown variable                                    -> VAR-02 (undefined variable)
     * 3. an unknown class or package                            -> warning, probably an external library
     * 4. anything else, for example an unknown method           -> CMP-01
     */
    private Issue mapUnresolvedSymbol(CompilerDiagnostic error, AnalysisResult result, String[] sourceLines) {
        Symbol symbol = symbolOf(error);
        String kind = symbol.kind();
        String name = symbol.name();
        int line = error.getLine();

        // Step 1
        String externalWarning = externalDependencyWarning(kind, name, line, sourceLines);
        if (externalWarning != null) {
            result.addWarning(externalWarning);
            return null;
        }

        // "StringUtils.isEmpty(x)" with a missing library is reported as "variable StringUtils".
        // PascalCase names are class names by convention, so treat them as an unresolved type.
        if (kind.equals("variable") && name.matches("[A-Z][a-z0-9]+[A-Za-z0-9]*")) {
            kind = "class";
        }
        // Step 2
        if (kind.equals("variable")) {
            return undefinedVariableIssue(name, line, error.getColumn());
        }
        // Step 3
        if (kind.equals("class") || kind.equals("package")) {
            result.addWarning("Line " + line + ": unresolved type '" + name + "'. It is not declared in this file or in the "
                    + "standard Java library, so it may come from an external dependency. CodeGuard does not load external "
                    + "libraries, so this is not counted as a defect (check the spelling if it should exist).");
            return null;
        }
        // Step 4
        String title = kind.equals("method") ? "Undefined method" : "Unresolved symbol";
        return new Issue("CMP-01", title, Issue.HIGH, Issue.DEFINITE, line, error.getColumn())
                .description("The compiler cannot find the " + (kind.isEmpty() ? "symbol" : kind) + " '" + name + "'.")
                .suggestion("Check the spelling and parameter types, or declare the missing " + (kind.isEmpty() ? "symbol" : kind) + ".");
    }

    private Issue mapIncompatibleTypes(CompilerDiagnostic error, String[] sourceLines) {
        String message = error.getShortMessage();
        int line = error.getLine();

        if (message.contains("possible lossy conversion")) {
            return new Issue("VAR-06", "Unsafe implicit narrowing conversion", Issue.HIGH, Issue.DEFINITE, line, error.getColumn())
                    .description("The compiler reports: " + message
                            + ". Java does not narrow numeric values automatically because data could be lost.")
                    .suggestion("Change the variable to a wider type, or use an explicit conversion that states how the value "
                            + "should be rounded (for example Math.round) if losing precision is acceptable.");
        }

        Matcher matcher = CONVERSION.matcher(message);
        String found = matcher.find() ? simplifyType(matcher.group(1)) : null;
        String required = found != null ? simplifyType(matcher.group(2)) : null;
        String suggestion;
        if ("String".equals(found) && isNumericType(required)) {
            suggestion = "Use a numeric value instead of text, or convert the text explicitly, for example "
                    + ("int".equals(required) ? "Integer.parseInt(text)" : "Double.parseDouble(text)") + ".";
        } else if (isNumericType(found) && "String".equals(required)) {
            suggestion = "Convert the number to text explicitly with String.valueOf(value).";
        } else {
            suggestion = "Use a value of the declared type, or change the variable's type to match the value.";
        }

        String description = found != null
                ? "A value of type " + found + " is used where a value of type " + required + " is required."
                : "The compiler reports: " + message + ".";
        String lineText = line > 0 && line <= sourceLines.length ? sourceLines[line - 1].trim() : "";
        return new Issue("VAR-05", "Incompatible types", Issue.HIGH, Issue.DEFINITE, line, error.getColumn())
                .description(description + (lineText.isEmpty() ? "" : " Code: " + lineText))
                .suggestion(suggestion);
    }

    private static String simplifyType(String type) {
        return type.trim().replace("java.lang.", "");
    }

    private static boolean isNumericType(String type) {
        return type != null && Set.of("int", "long", "double", "float", "short", "byte").contains(type);
    }

    private static void deleteFolder(Path folder) {
        if (folder == null) return;
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            System.err.println("Could not delete temporary folder " + folder + ": " + e.getMessage());
        }
    }
}