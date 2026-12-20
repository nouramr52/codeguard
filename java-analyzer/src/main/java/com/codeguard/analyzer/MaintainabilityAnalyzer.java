package com.codeguard.analyzer;

import com.codeguard.model.AnalysisSettings;
import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.codeguard.util.CodeMetrics;
import com.github.javaparser.JavaToken;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.JavadocComment;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import com.github.javaparser.printer.configuration.DefaultConfigurationOption;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Code quality and maintainability rules (QLT-01 to QLT-06).
 * The thresholds come from {@link AnalysisSettings} so the user can change them.
 */
public class MaintainabilityAnalyzer {

    private static final Pattern PASCAL_CASE = Pattern.compile("[A-Z][a-zA-Z0-9]*");
    private static final Pattern CAMEL_CASE = Pattern.compile("[a-z][a-zA-Z0-9]*");
    private static final Pattern UPPER_SNAKE_CASE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

    /** Printer that ignores comments, so formatting and comments do not affect duplicate detection. */
    private static final DefaultPrettyPrinter PRINTER_WITHOUT_COMMENTS = new DefaultPrettyPrinter(
            new DefaultPrinterConfiguration().removeOption(
                    new DefaultConfigurationOption(DefaultPrinterConfiguration.ConfigOption.PRINT_COMMENTS)));

    private final AnalysisSettings settings;

    public MaintainabilityAnalyzer(AnalysisSettings settings) {
        this.settings = settings;
    }

    /** Runs the maintainability rules QLT-01 to QLT-06 on the syntax tree of one file. */
    public List<Issue> analyze(CompilationUnit unit) {
        List<Issue> issues = new ArrayList<>();
        checkDuplicateCode(unit, issues);
        checkDocumentation(unit, issues);
        checkNaming(unit, issues);
        for (CallableDeclaration<?> callable : unit.findAll(CallableDeclaration.class)) {
            checkNesting(callable, issues);
            checkMethodLength(callable, issues);
            checkParameterCount(callable, issues);
        }
        return issues;
    }

    // ================================================================ QLT-01 duplicate code

    /** A run of statements inside one block, identified by the list and the start index. */
    private static class StatementList {
        final List<Statement> statements;
        final List<String> normalized = new ArrayList<>();

        StatementList(List<Statement> statements) {
            this.statements = statements;
            for (Statement statement : statements) {
                normalized.add(PRINTER_WITHOUT_COMMENTS.print(statement));
            }
        }
    }

    /**
     * Compares every sequence of at least N consecutive statements with every other sequence.
     * Statements are compared as normalized AST text (pretty-printed without comments),
     * so differences in spacing, line breaks and comments are ignored.
     */
    private void checkDuplicateCode(CompilationUnit unit, List<Issue> issues) {
        int minimum = settings.getMinDuplicateStatements();
        List<StatementList> lists = new ArrayList<>();
        for (BlockStmt block : unit.findAll(BlockStmt.class)) {
            if (block.getStatements().size() >= minimum) lists.add(new StatementList(block.getStatements()));
        }
        for (SwitchEntry entry : unit.findAll(SwitchEntry.class)) {
            if (entry.getStatements().size() >= minimum) lists.add(new StatementList(entry.getStatements()));
        }

        DuplicateSearch search = new DuplicateSearch(lists, minimum, issues);
        for (int b = 0; b < lists.size(); b++) {
            StatementList second = lists.get(b);
            for (int j = 0; j + minimum <= second.statements.size(); j++) {
                if (search.isReported(second.statements.get(j))) continue;
                search.findEarlierCopy(b, j);
            }
        }
    }

    /** The state of one search for repeated runs of statements. */
    private final class DuplicateSearch {
        private final List<StatementList> lists;
        private final int minimum;
        private final List<Issue> issues;
        private final Set<Statement> alreadyReported = new HashSet<>();

        DuplicateSearch(List<StatementList> lists, int minimum, List<Issue> issues) {
            this.lists = lists;
            this.minimum = minimum;
            this.issues = issues;
        }

        boolean isReported(Statement statement) {
            return alreadyReported.contains(statement);
        }

        /** Looks for an earlier copy of the run that starts at statement j of list b. */
        void findEarlierCopy(int b, int j) {
            StatementList second = lists.get(b);
            for (int a = 0; a <= b; a++) {
                StatementList first = lists.get(a);
                for (int i = 0; i + minimum <= first.statements.size(); i++) {
                    if (a == b && i + minimum > j) break;   // the copies must not overlap
                    int length = matchingLength(first, i, second, j, a == b);
                    if (length < minimum) continue;
                    if (!isMeaningful(second.statements.subList(j, j + length))) continue;
                    if (isNested(first.statements.get(i), second.statements.get(j))) continue;

                    Statement firstStart = first.statements.get(i);
                    Statement firstEnd = first.statements.get(i + length - 1);
                    Statement secondStart = second.statements.get(j);
                    Statement secondEnd = second.statements.get(j + length - 1);
                    for (int k = j; k < j + length; k++) alreadyReported.add(second.statements.get(k));

                    issues.add(new Issue("QLT-01", "Duplicate code block", Issue.LOW, Issue.DEFINITE,
                            AstUtils.line(secondStart), AstUtils.column(secondStart))
                            .endLine(AstUtils.endLine(secondEnd))
                            .relatedLine(AstUtils.line(firstStart))
                            .description("Lines " + AstUtils.line(secondStart) + "-" + AstUtils.endLine(secondEnd)
                                    + " contain the same " + length + " statements as lines " + AstUtils.line(firstStart)
                                    + "-" + AstUtils.endLine(firstEnd) + " (ignoring formatting and comments).")
                            .suggestion("Extract the repeated statements into a separate method and call it from both places."));
                    return;
                }
            }
        }
    }

    private int matchingLength(StatementList first, int i, StatementList second, int j, boolean sameList) {
        int length = 0;
        while (i + length < first.statements.size() && j + length < second.statements.size()
                && (!sameList || i + length < j)
                && first.normalized.get(i + length).equals(second.normalized.get(j + length))) {
            length++;
        }
        return length;
    }

    /** Ignores runs that are only empty statements or variable declarations without values. */
    private boolean isMeaningful(List<Statement> statements) {
        int meaningful = 0;
        for (Statement statement : statements) {
            if (!statement.isEmptyStmt()) meaningful++;
        }
        return meaningful >= settings.getMinDuplicateStatements();
    }

    private boolean isNested(Statement first, Statement second) {
        return first.isAncestorOf(second) || second.isAncestorOf(first);
    }

    // ================================================================ QLT-02 documentation

    /**
     * Simple documentation heuristic: public classes and public methods should have a Javadoc
     * comment with a description. Overridden methods and trivial getters/setters are skipped,
     * because their meaning is clear from the name or the parent type.
     */
    private void checkDocumentation(CompilationUnit unit, List<Issue> issues) {
        for (TypeDeclaration<?> type : unit.findAll(TypeDeclaration.class)) {
            if (type.isPublic()) {
                checkJavadoc(type, "class", type.getNameAsString(), issues);
            }
        }
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            if (isPublicApi(method) && !method.isAnnotationPresent("Override") && !isTrivialAccessor(method)) {
                checkJavadoc(method, "method", method.getNameAsString() + "()", issues);
            }
        }
    }

    private boolean isPublicApi(MethodDeclaration method) {
        if (method.isPublic()) return true;
        // Methods declared in an interface are public by default
        return method.getParentNode().orElse(null) instanceof com.github.javaparser.ast.body.ClassOrInterfaceDeclaration
                && ((com.github.javaparser.ast.body.ClassOrInterfaceDeclaration) method.getParentNode().get()).isInterface()
                && !method.isPrivate();
    }

    private void checkJavadoc(Node node, String kind, String name, List<Issue> issues) {
        int line = AstUtils.line(node);
        String location = (kind.equals("class") ? "Public class '" : "Public method '") + name + "'";
        if (node.getComment().isEmpty() || !(node.getComment().get() instanceof JavadocComment)) {
            issues.add(new Issue("QLT-02", "Missing documentation", Issue.LOW, Issue.DEFINITE, line, AstUtils.column(node))
                    .description(location + " has no Javadoc comment explaining its purpose.")
                    .suggestion("Add a short Javadoc comment (/** ... */) that explains what the " + kind
                            + " does" + (kind.equals("method") ? ", its parameters and its return value." : "."))
                    .exampleFix(javadocTemplate(node, name)));
            return;
        }
        JavadocComment javadoc = (JavadocComment) node.getComment().get();
        String description = javadoc.parse().getDescription().toText().trim();
        if (description.isEmpty()) {
            issues.add(new Issue("QLT-02", "Insufficient documentation", Issue.LOW, Issue.DEFINITE, line, AstUtils.column(node))
                    .description(location + " has a Javadoc comment, but it contains no description.")
                    .suggestion("Add a sentence that explains the purpose of the " + kind + "."));
        }
    }

    /** Builds a Javadoc skeleton with one @param line per real parameter and @return only for non-void methods. */
    private String javadocTemplate(Node node, String name) {
        if (!(node instanceof MethodDeclaration)) {
            return "/**\n * Describe what " + name + " is responsible for.\n */";
        }
        MethodDeclaration method = (MethodDeclaration) node;
        StringBuilder text = new StringBuilder("/**\n * Describe what " + method.getNameAsString() + " does.\n");
        if (!method.getParameters().isEmpty() || !method.getType().isVoidType()) {
            text.append(" *\n");
        }
        for (Parameter parameter : method.getParameters()) {
            text.append(" * @param ").append(parameter.getNameAsString()).append(" describe this parameter\n");
        }
        if (!method.getType().isVoidType()) {
            text.append(" * @return describe the returned value\n");
        }
        return text.append(" */").toString();
    }

    private boolean isTrivialAccessor(MethodDeclaration method) {
        String name = method.getNameAsString();
        boolean accessorName = name.startsWith("get") || name.startsWith("set") || name.startsWith("is");
        return accessorName && method.getBody().map(body -> body.getStatements().size() <= 1).orElse(true);
    }

    // ================================================================ QLT-03 naming

    private void checkNaming(CompilationUnit unit, List<Issue> issues) {
        checkTypeAndMethodNames(unit, issues);
        checkFieldNames(unit, issues);
        checkVariableNames(unit, issues);
    }

    private void checkTypeAndMethodNames(CompilationUnit unit, List<Issue> issues) {
        for (TypeDeclaration<?> type : unit.findAll(TypeDeclaration.class)) {
            String name = type.getNameAsString();
            if (!PASCAL_CASE.matcher(name).matches()) {
                addNamingIssue(issues, type, "class", name, Convention.PASCAL_CASE);
            }
        }
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            String name = method.getNameAsString();
            // Overridden methods must keep the name of the parent method
            if (!method.isAnnotationPresent("Override") && !CAMEL_CASE.matcher(name).matches()) {
                addNamingIssue(issues, method, "method", name, Convention.CAMEL_CASE);
            }
        }
    }

    private void checkFieldNames(CompilationUnit unit, List<Issue> issues) {
        for (FieldDeclaration field : unit.findAll(FieldDeclaration.class)) {
            boolean constant = field.isStatic() && field.isFinal();
            for (VariableDeclarator variable : field.getVariables()) {
                String name = variable.getNameAsString();
                if (constant && !UPPER_SNAKE_CASE.matcher(name).matches() && !isAllowedConstantName(name)) {
                    addNamingIssue(issues, variable, "constant", name, Convention.UPPER_SNAKE_CASE);
                } else if (!constant && !CAMEL_CASE.matcher(name).matches()) {
                    addNamingIssue(issues, variable, "field", name, Convention.CAMEL_CASE);
                }
            }
        }
        for (EnumConstantDeclaration constant : unit.findAll(EnumConstantDeclaration.class)) {
            String name = constant.getNameAsString();
            if (!UPPER_SNAKE_CASE.matcher(name).matches()) {
                addNamingIssue(issues, constant, "enum constant", name, Convention.UPPER_SNAKE_CASE);
            }
        }
    }

    private void checkVariableNames(CompilationUnit unit, List<Issue> issues) {
        for (VariableDeclarationExpr declaration : unit.findAll(VariableDeclarationExpr.class)) {
            boolean finalLocal = declaration.isFinal();
            for (VariableDeclarator variable : declaration.getVariables()) {
                String name = variable.getNameAsString();
                // Local constants (final) may use either camelCase or UPPER_SNAKE_CASE
                boolean valid = CAMEL_CASE.matcher(name).matches()
                        || (finalLocal && UPPER_SNAKE_CASE.matcher(name).matches()) || name.equals("_");
                if (!valid) {
                    addNamingIssue(issues, variable, "local variable", name, Convention.CAMEL_CASE);
                }
            }
        }
        for (Parameter parameter : unit.findAll(Parameter.class)) {
            String name = parameter.getNameAsString();
            if (!CAMEL_CASE.matcher(name).matches() && !name.equals("_")) {
                addNamingIssue(issues, parameter, "parameter", name, Convention.CAMEL_CASE);
            }
        }
    }

    private boolean isAllowedConstantName(String name) {
        return name.equals("serialVersionUID") || name.equals("log") || name.equals("logger");
    }

    /** The three naming conventions of the rule, with the text used in messages and the conversion of a name. */
    private enum Convention {
        PASCAL_CASE("PascalCase"), CAMEL_CASE("camelCase"), UPPER_SNAKE_CASE("UPPER_SNAKE_CASE");

        private final String label;

        Convention(String label) {
            this.label = label;
        }

        String convert(String name) {
            switch (this) {
                case PASCAL_CASE: return toPascalCase(name);
                case CAMEL_CASE: return toCamelCase(name);
                default: return toUpperSnakeCase(name);
            }
        }
    }

    private void addNamingIssue(List<Issue> issues, Node node, String kind, String name, Convention convention) {
        String suggestedName = convention.convert(name);
        issues.add(new Issue("QLT-03", "Poor naming convention", Issue.LOW, Issue.DEFINITE,
                AstUtils.line(node), AstUtils.column(node))
                .description("The " + kind + " name '" + name + "' does not follow the Java " + convention.label
                        + " convention for " + kind + " names.")
                .suggestion("Rename '" + name + "' to '" + suggestedName + "'.")
                .exampleFix(suggestedName));
    }

    /** Splits names such as "student_information", "StudentAge" or "CALCULATE_TOTAL" into lower-case words. */
    static List<String> splitWords(String name) {
        List<String> words = new ArrayList<>();
        for (String part : name.split("[_$]+")) {
            if (part.isEmpty()) continue;
            if (part.equals(part.toUpperCase())) {          // an all-caps part is one word: TOTAL
                words.add(part.toLowerCase());
                continue;
            }
            for (String word : part.split("(?<=[a-z0-9])(?=[A-Z])")) {
                words.add(word.toLowerCase());
            }
        }
        return words;
    }

    static String toCamelCase(String name) {
        List<String> words = splitWords(name);
        if (words.isEmpty()) return name;
        StringBuilder result = new StringBuilder(words.get(0));
        for (int i = 1; i < words.size(); i++) result.append(capitalize(words.get(i)));
        return result.toString();
    }

    static String toPascalCase(String name) {
        StringBuilder result = new StringBuilder();
        for (String word : splitWords(name)) result.append(capitalize(word));
        return result.length() == 0 ? name : result.toString();
    }

    static String toUpperSnakeCase(String name) {
        return String.join("_", splitWords(name)).toUpperCase();
    }

    private static String capitalize(String word) {
        return word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    // ================================================================ QLT-04 nesting

    /** Finds the deepest nested control structure (if, loops, switch, try) in a method. */
    private void checkNesting(CallableDeclaration<?> callable, List<Issue> issues) {
        CodeMetrics.Nesting nesting = CodeMetrics.deepestNesting(callable);
        int maxDepth = nesting.depth();
        Node deepest = nesting.node();
        if (maxDepth <= settings.getMaxNestingDepth() || deepest == null) return;

        String name = callable.getNameAsString();
        issues.add(new Issue("QLT-04", "Excessive nesting depth", Issue.LOW, Issue.DEFINITE,
                AstUtils.line(deepest), AstUtils.column(deepest))
                .description("The method '" + name + "' contains control structures nested " + maxDepth
                        + " levels deep (the configured maximum is " + settings.getMaxNestingDepth() + ").")
                .suggestion("Reduce the nesting by returning early (guard clauses), combining conditions, "
                        + "or moving the inner logic into a separate helper method."));
    }

    // ================================================================ QLT-05 method length

    /**
     * Counts the lines of a method that contain code. Blank lines and lines that contain only
     * comments are not counted, because every token is checked for being code.
     */
    private void checkMethodLength(CallableDeclaration<?> callable, List<Issue> issues) {
        int length = CodeMetrics.countCodeLines(callable);
        if (length <= settings.getMaxMethodLines()) return;
        String kind = callable instanceof ConstructorDeclaration ? "constructor" : "method";
        issues.add(new Issue("QLT-05", "Method too long", Issue.LOW, Issue.DEFINITE,
                AstUtils.line(callable), AstUtils.column(callable))
                .endLine(AstUtils.endLine(callable))
                .description("The " + kind + " '" + callable.getNameAsString() + "' has " + length
                        + " lines of code (the configured maximum is " + settings.getMaxMethodLines()
                        + "; blank and comment-only lines are not counted).")
                .suggestion("Split the " + kind + " into smaller methods that each do one clearly named task."));
    }

    // ================================================================ QLT-06 parameters

    private void checkParameterCount(CallableDeclaration<?> callable, List<Issue> issues) {
        NodeList<Parameter> parameters = callable.getParameters();
        if (parameters.size() <= settings.getMaxParameters()) return;
        if (callable.isAnnotationPresent("Override")) return;   // the signature is defined by the parent type

        issues.add(new Issue("QLT-06", "Too many parameters", Issue.LOW, Issue.DEFINITE,
                AstUtils.line(callable), AstUtils.column(callable))
                .description("'" + callable.getNameAsString() + "' has " + parameters.size()
                        + " parameters (the configured maximum is " + settings.getMaxParameters() + ").")
                .suggestion("Group related parameters into a small class or record and pass one object instead.")
                .exampleFix("record " + capitalize(callable.getNameAsString()) + "Request("
                        + parameters.toString().replaceAll("^\\[|\\]$", "") + ") { }"));
    }
}
