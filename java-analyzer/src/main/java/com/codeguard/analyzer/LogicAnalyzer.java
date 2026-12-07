package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.codeguard.util.TypeUtils;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.ArrayAccessExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * AST-based checks for logic and programming defects (LOG-01 to LOG-07).
 * Every check handles a clearly defined set of simple cases; findings that depend on
 * runtime values are labeled "Potential".
 */
public class LogicAnalyzer {

    public List<Issue> analyze(CompilationUnit unit) {
        List<Issue> issues = new ArrayList<>();

        for (IfStmt ifStmt : unit.findAll(IfStmt.class)) {
            checkCondition(ifStmt.getCondition(), "if", issues);
            checkConstantIfCondition(ifStmt, issues);
            checkEmptyBranches(ifStmt, issues);
        }
        for (WhileStmt whileStmt : unit.findAll(WhileStmt.class)) {
            checkCondition(whileStmt.getCondition(), "while", issues);
            checkInfiniteLoop(whileStmt, whileStmt.getCondition(), whileStmt.getBody(), new NodeList<>(), issues);
        }
        for (DoStmt doStmt : unit.findAll(DoStmt.class)) {
            checkCondition(doStmt.getCondition(), "do-while", issues);
            checkInfiniteLoop(doStmt, doStmt.getCondition(), doStmt.getBody(), new NodeList<>(), issues);
        }
        for (ForStmt forStmt : unit.findAll(ForStmt.class)) {
            forStmt.getCompare().ifPresent(compare -> checkCondition(compare, "for", issues));
            checkForLoop(forStmt, issues);
        }
        for (ConditionalExpr ternary : unit.findAll(ConditionalExpr.class)) {
            checkCondition(ternary.getCondition(), "conditional (?:)", issues);
        }
        for (BinaryExpr binary : unit.findAll(BinaryExpr.class)) {
            checkSelfComparison(binary, issues);
            checkStringReferenceComparison(binary, issues);
            checkDivisionByZero(binary, binary.getRight(), binary.getOperator() == BinaryExpr.Operator.DIVIDE
                    || binary.getOperator() == BinaryExpr.Operator.REMAINDER, issues);
        }
        for (AssignExpr assign : unit.findAll(AssignExpr.class)) {
            checkDivisionByZero(assign, assign.getValue(), assign.getOperator() == AssignExpr.Operator.DIVIDE
                    || assign.getOperator() == AssignExpr.Operator.REMAINDER, issues);
        }
        for (BlockStmt block : unit.findAll(BlockStmt.class)) {
            checkStatementsAfterJump(block.getStatements(), issues);
        }
        for (SwitchEntry entry : unit.findAll(SwitchEntry.class)) {
            checkStatementsAfterJump(entry.getStatements(), issues);
        }
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            checkMissingReturn(method, issues);
        }
        return issues;
    }

    // ================================================================ LOG-01 conditions

    private void checkCondition(Expression condition, String statementKind, List<Issue> issues) {
        Expression inner = AstUtils.unwrap(condition);

        // 1. Assignment used as a condition: if (isReady = true)
        if (inner.isAssignExpr() && inner.asAssignExpr().getOperator() == AssignExpr.Operator.ASSIGN) {
            AssignExpr assign = inner.asAssignExpr();
            boolean literalValue = assign.getValue().isBooleanLiteralExpr();
            String target = assign.getTarget().toString();
            String fixed = literalValue
                    ? (assign.getValue().asBooleanLiteralExpr().getValue() ? target : "!" + target)
                    : target + " == " + assign.getValue();
            issues.add(new Issue("LOG-01", "Assignment used as a condition",
                    literalValue ? Issue.HIGH : Issue.MEDIUM, literalValue ? Issue.DEFINITE : Issue.POTENTIAL,
                    AstUtils.line(inner), AstUtils.column(inner))
                    .description("The " + statementKind + " condition '" + inner + "' assigns a value instead of comparing. "
                            + (literalValue ? "It always evaluates to " + assign.getValue()
                            + " and also overwrites '" + target + "'." : "The comparison operator == was probably intended."))
                    .suggestion("Use == to compare values. For boolean variables, use the variable directly.")
                    .exampleFix(statementKind.equals("if") ? "if (" + fixed + ") {" : fixed));
            return;
        }

        // 2. Comparison of two constant numbers: if (5 > 3)
        if (inner.isBinaryExpr() && isNumberLiteral(inner.asBinaryExpr().getLeft())
                && isNumberLiteral(inner.asBinaryExpr().getRight())) {
            Boolean value = evaluateComparison(inner.asBinaryExpr());
            if (value != null) {
                issues.add(new Issue("LOG-01", "Condition is always " + value, Issue.MEDIUM, Issue.DEFINITE,
                        AstUtils.line(inner), AstUtils.column(inner))
                        .description("The condition '" + inner + "' compares two constants, so it is always " + value + ".")
                        .suggestion("Compare a variable instead of two constant values, or remove the condition."));
                return;
            }
        }

        // 3. Contradictory range: x > 10 && x < 5
        String contradiction = findContradiction(inner);
        if (contradiction != null) {
            issues.add(new Issue("LOG-01", "Contradictory condition", Issue.MEDIUM, Issue.DEFINITE,
                    AstUtils.line(inner), AstUtils.column(inner))
                    .description("The condition '" + inner + "' can never be true: " + contradiction + ".")
                    .suggestion("Check the comparison operators. You probably meant || (or) instead of && (and), "
                            + "or the limits are reversed."));
        }
    }

    /** if (true) is reported as a constant condition; if (false) means the branch is dead code. */
    private void checkConstantIfCondition(IfStmt ifStmt, List<Issue> issues) {
        Expression condition = AstUtils.unwrap(ifStmt.getCondition());
        if (!condition.isBooleanLiteralExpr()) return;
        boolean value = condition.asBooleanLiteralExpr().getValue();
        int line = AstUtils.line(ifStmt);

        if (value) {
            issues.add(new Issue("LOG-01", "Condition is always true", Issue.LOW, Issue.POTENTIAL, line, AstUtils.column(ifStmt))
                    .description("The if condition is the constant true, so the if statement has no effect"
                            + (ifStmt.getElseStmt().isPresent() ? " and its else branch can never run." : "."))
                    .suggestion("Remove the if statement, or replace true with the condition that was intended."));
        } else {
            issues.add(new Issue("LOG-02", "Dead code: branch never executes", Issue.MEDIUM, Issue.DEFINITE,
                    line, AstUtils.column(ifStmt))
                    .alsoCovers("LOG-01")
                    .endLine(AstUtils.endLine(ifStmt.getThenStmt()))
                    .description("The condition is the constant false, so the code inside this if block "
                            + "(lines " + line + "-" + AstUtils.endLine(ifStmt.getThenStmt()) + ") can never run.")
                    .suggestion("Remove the dead block, or replace false with the condition that was intended."));
        }
    }

    /** Reports a == a, x != x, total <= total and similar comparisons of an expression with itself. */
    private void checkSelfComparison(BinaryExpr binary, List<Issue> issues) {
        BinaryExpr.Operator operator = binary.getOperator();
        boolean comparison = operator == BinaryExpr.Operator.EQUALS || operator == BinaryExpr.Operator.NOT_EQUALS
                || operator == BinaryExpr.Operator.LESS || operator == BinaryExpr.Operator.GREATER
                || operator == BinaryExpr.Operator.LESS_EQUALS || operator == BinaryExpr.Operator.GREATER_EQUALS
                || operator == BinaryExpr.Operator.AND || operator == BinaryExpr.Operator.OR;
        if (!comparison || !binary.getLeft().equals(binary.getRight())) return;
        if (isNumberLiteral(binary.getLeft()) || binary.getLeft().isBooleanLiteralExpr()) return;
        // A method call could return a different value each time, so it is not compared with itself
        if (!binary.getLeft().findAll(MethodCallExpr.class).isEmpty()) return;

        boolean alwaysTrue = operator == BinaryExpr.Operator.EQUALS || operator == BinaryExpr.Operator.LESS_EQUALS
                || operator == BinaryExpr.Operator.GREATER_EQUALS;
        String result = (operator == BinaryExpr.Operator.AND || operator == BinaryExpr.Operator.OR)
                ? "the same as just '" + binary.getLeft() + "'"
                : "always " + alwaysTrue + (TypeUtils.isFloatingPoint(TypeUtils.typeOf(binary.getLeft()))
                ? " (except for the special NaN value)" : "");
        issues.add(new Issue("LOG-01", "Expression compared with itself", Issue.MEDIUM, Issue.POTENTIAL,
                AstUtils.line(binary), AstUtils.column(binary))
                .description("'" + binary + "' compares an expression with itself, so the result is " + result
                        + ". A different variable was probably intended.")
                .suggestion("Check which two values should be compared and replace one side of the expression."));
    }

    /** Reports name == "text": == compares object references, not the characters of the strings. */
    private void checkStringReferenceComparison(BinaryExpr binary, List<Issue> issues) {
        if (binary.getOperator() != BinaryExpr.Operator.EQUALS && binary.getOperator() != BinaryExpr.Operator.NOT_EQUALS) return;
        Expression left = binary.getLeft();
        Expression right = binary.getRight();
        if (left.isNullLiteralExpr() || right.isNullLiteralExpr()) return;
        boolean leftString = left.isStringLiteralExpr() || "java.lang.String".equals(TypeUtils.typeOf(left));
        boolean rightString = right.isStringLiteralExpr() || "java.lang.String".equals(TypeUtils.typeOf(right));
        if (!leftString || !rightString) return;

        String negation = binary.getOperator() == BinaryExpr.Operator.NOT_EQUALS ? "!" : "";
        String fixed = right.isStringLiteralExpr()
                ? negation + right + ".equals(" + left + ")"
                : negation + left + ".equals(" + right + ")";
        issues.add(new Issue("LOG-01", "Strings compared with " + binary.getOperator().asString(), Issue.MEDIUM, Issue.POTENTIAL,
                AstUtils.line(binary), AstUtils.column(binary))
                .description("'" + binary + "' compares String references, not their text. Two strings with the same "
                        + "characters can be different objects, so the result may be wrong.")
                .suggestion("Compare the text with equals().")
                .exampleFix(fixed));
    }

    /**
     * Looks for "x > 10 && x < 5": comparisons of the same variable with numbers that
     * cannot all be true at the same time. Returns a short explanation or null.
     */
    private String findContradiction(Expression condition) {
        List<Expression> parts = new ArrayList<>();
        collectAndOperands(condition, parts);
        if (parts.size() < 2) return null;

        // For every variable keep the allowed range [lower, upper]
        Map<String, double[]> ranges = new HashMap<>();
        Map<String, boolean[]> strict = new HashMap<>();
        for (Expression part : parts) {
            Expression inner = AstUtils.unwrap(part);
            if (!inner.isBinaryExpr()) continue;
            BinaryExpr comparison = inner.asBinaryExpr();
            String variable;
            Double number;
            BinaryExpr.Operator operator = comparison.getOperator();
            if (comparison.getLeft().isNameExpr() && isNumberLiteral(comparison.getRight())) {
                variable = comparison.getLeft().toString();
                number = numberValue(comparison.getRight());
            } else if (comparison.getRight().isNameExpr() && isNumberLiteral(comparison.getLeft())) {
                variable = comparison.getRight().toString();
                number = numberValue(comparison.getLeft());
                operator = mirror(operator);
            } else {
                continue;
            }
            if (number == null || operator == null) continue;

            double[] range = ranges.computeIfAbsent(variable, key -> new double[]{Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY});
            boolean[] isStrict = strict.computeIfAbsent(variable, key -> new boolean[]{false, false});
            switch (operator) {
                case GREATER: case GREATER_EQUALS:
                    if (number >= range[0]) { range[0] = number; isStrict[0] = operator == BinaryExpr.Operator.GREATER; }
                    break;
                case LESS: case LESS_EQUALS:
                    if (number <= range[1]) { range[1] = number; isStrict[1] = operator == BinaryExpr.Operator.LESS; }
                    break;
                case EQUALS:
                    if (number < range[0] || number > range[1]) {
                        return variable + " cannot be equal to " + format(number) + " and satisfy the other comparisons";
                    }
                    range[0] = number;
                    range[1] = number;
                    break;
                default:
                    break;
            }
            boolean empty = range[0] > range[1] || (range[0] == range[1] && (isStrict[0] || isStrict[1]));
            if (empty) {
                return "no value of " + variable + " satisfies all comparisons at the same time";
            }
        }
        return null;
    }

    private void collectAndOperands(Expression expression, List<Expression> parts) {
        Expression inner = AstUtils.unwrap(expression);
        if (inner.isBinaryExpr() && inner.asBinaryExpr().getOperator() == BinaryExpr.Operator.AND) {
            collectAndOperands(inner.asBinaryExpr().getLeft(), parts);
            collectAndOperands(inner.asBinaryExpr().getRight(), parts);
        } else {
            parts.add(inner);
        }
    }

    /** 5 < x is the same as x > 5. */
    private BinaryExpr.Operator mirror(BinaryExpr.Operator operator) {
        switch (operator) {
            case LESS: return BinaryExpr.Operator.GREATER;
            case GREATER: return BinaryExpr.Operator.LESS;
            case LESS_EQUALS: return BinaryExpr.Operator.GREATER_EQUALS;
            case GREATER_EQUALS: return BinaryExpr.Operator.LESS_EQUALS;
            case EQUALS: return BinaryExpr.Operator.EQUALS;
            default: return null;
        }
    }

    // ================================================================ LOG-02 dead code

    /** Statements after return, throw, break or continue in the same block can never run. */
    private void checkStatementsAfterJump(NodeList<Statement> statements, List<Issue> issues) {
        for (int i = 0; i < statements.size() - 1; i++) {
            Statement jump = statements.get(i);
            if (!AstUtils.isJumpStatement(jump)) continue;
            Statement unreachable = statements.get(i + 1);
            Statement last = statements.get(statements.size() - 1);
            String keyword = jump.isReturnStmt() ? "return" : jump.isThrowStmt() ? "throw"
                    : jump.isBreakStmt() ? "break" : "continue";
            issues.add(new Issue("LOG-02", "Unreachable statement", Issue.HIGH, Issue.DEFINITE,
                    AstUtils.line(unreachable), AstUtils.column(unreachable))
                    .endLine(AstUtils.endLine(last))
                    .description("The code starting on line " + AstUtils.line(unreachable) + " can never run because the "
                            + keyword + " statement on line " + AstUtils.line(jump) + " always leaves the block first.")
                    .suggestion("Remove the unreachable code or move it before the " + keyword + " statement."));
            return;
        }
    }

    // ================================================================ LOG-03 empty branches

    private void checkEmptyBranches(IfStmt ifStmt, List<Issue> issues) {
        Statement thenStmt = ifStmt.getThenStmt();
        String condition = ifStmt.getCondition().toString();

        if (thenStmt.isEmptyStmt()) {
            // if (x > 0);  <- the semicolon ends the if, so the next block always runs
            issues.add(new Issue("LOG-03", "Semicolon after if condition", Issue.MEDIUM, Issue.DEFINITE,
                    AstUtils.line(ifStmt), AstUtils.column(ifStmt))
                    .description("The ';' directly after 'if (" + condition + ")' is an empty statement, "
                            + "so the if does nothing and the following code always runs.")
                    .suggestion("Remove the semicolon after the condition.")
                    .exampleFix("if (" + condition + ") {\n    // statements that depend on the condition\n}"));
        } else if (isEmptyBlock(thenStmt)) {
            boolean hasComment = hasComments(thenStmt);
            Issue issue = new Issue("LOG-03", "Empty if branch", hasComment ? Issue.LOW : Issue.MEDIUM,
                    hasComment ? Issue.POTENTIAL : Issue.DEFINITE, AstUtils.line(ifStmt), AstUtils.column(ifStmt))
                    .endLine(AstUtils.endLine(thenStmt))
                    .description("The if branch for 'if (" + condition + ")' is empty"
                            + (hasComment ? " (it only contains a comment)" : "")
                            + ", so the condition is checked but nothing happens when it is true.");
            if (ifStmt.getElseStmt().isPresent()) {
                issue.suggestion("Invert the condition and keep only the else code.")
                        .exampleFix("if (!(" + condition + ")) {\n    // move the else statements here\n}");
            } else {
                issue.suggestion("Implement the intended operation, or remove the unnecessary if statement.");
            }
            issues.add(issue);
        }

        Optional<Statement> elseStmt = ifStmt.getElseStmt();
        if (elseStmt.isPresent() && isEmptyBlock(elseStmt.get())) {
            boolean hasComment = hasComments(elseStmt.get());
            issues.add(new Issue("LOG-03", "Empty else branch", Issue.LOW, hasComment ? Issue.POTENTIAL : Issue.DEFINITE,
                    AstUtils.line(elseStmt.get()), AstUtils.column(elseStmt.get()))
                    .description("The else branch of 'if (" + condition + ")' is empty and has no effect.")
                    .suggestion("Remove the empty else block, or add the missing code for the opposite case."));
        }
    }

    private boolean isEmptyBlock(Statement statement) {
        return statement.isBlockStmt() && statement.asBlockStmt().getStatements().isEmpty();
    }

    private boolean hasComments(Statement statement) {
        return !statement.getAllContainedComments().isEmpty() || !statement.getOrphanComments().isEmpty();
    }

    // ================================================================ LOG-04 infinite loops

    /**
     * Two cases are checked:
     * 1. The condition is the constant true and the body has no break, return, throw or System.exit().
     * 2. The condition uses only local variables that the loop never changes.
     */
    private void checkInfiniteLoop(Statement loop, Expression condition, Statement body,
                                   NodeList<Expression> updates, List<Issue> issues) {
        if (AstUtils.hasLoopExit(body)) return;
        Expression inner = AstUtils.unwrap(condition);
        String loopName = loop.isForStmt() ? "for" : loop.isDoStmt() ? "do-while" : "while";

        if (inner.isBooleanLiteralExpr() && inner.asBooleanLiteralExpr().getValue()) {
            boolean callsOtherMethods = callsMethodsThatMayThrow(body);
            issues.add(new Issue("LOG-04", callsOtherMethods ? "Potential infinite loop" : "Infinite loop",
                    callsOtherMethods ? Issue.MEDIUM : Issue.HIGH, callsOtherMethods ? Issue.POTENTIAL : Issue.DEFINITE,
                    AstUtils.line(loop), AstUtils.column(loop))
                    .endLine(AstUtils.endLine(loop))
                    .description("The " + loopName + " loop condition is always true and the loop body contains no break, "
                            + "return, throw or System.exit()."
                            + (callsOtherMethods ? " It can only stop if a called method throws an exception." : ""))
                    .suggestion("Add an exit condition, for example a break statement when the work is done.")
                    .exampleFix(loopName.equals("for") ? null
                            : "while (true) {\n    // ...\n    if (/* work is finished */) {\n        break;\n    }\n}"));
            return;
        }

        Set<String> variables = conditionVariables(inner);
        if (variables == null || variables.isEmpty()) return;
        for (String variable : variables) {
            Node declaration = findDeclarationFor(inner, variable);
            if (declaration == null) return;                        // a field may be changed elsewhere
            if (AstUtils.modifiesVariable(body, variable)) return;
            if (AstUtils.modifiesVariable(condition, variable)) return;
            for (Expression update : updates) {
                if (AstUtils.modifiesVariable(update, variable)) return;
            }
            // A method can change the state of an object it receives, but never a primitive local variable
            if (!isPrimitive(declaration) && isPassedToMethod(body, variable)) return;
        }

        String names = String.join(", ", variables);
        issues.add(new Issue("LOG-04", "Infinite loop: condition never changes", Issue.HIGH, Issue.DEFINITE,
                AstUtils.line(loop), AstUtils.column(loop))
                .alsoCovers("LOG-06")
                .endLine(AstUtils.endLine(loop))
                .description("The loop condition '" + condition + "' depends only on " + names
                        + ", which the loop body never changes. Once the loop starts, it can never stop.")
                .suggestion("Update " + names + " inside the loop so that the condition eventually becomes false.")
                .exampleFix(variables.size() == 1 ? names + "++;  // or the update that moves towards the exit condition" : null));
    }

    /** Returns the variables used in a simple condition, or null if it contains calls or field access. */
    private Set<String> conditionVariables(Expression condition) {
        if (!condition.findAll(MethodCallExpr.class).isEmpty()
                || !condition.findAll(ObjectCreationExpr.class).isEmpty()) {
            return null;
        }
        for (FieldAccessExpr field : condition.findAll(FieldAccessExpr.class)) {
            if (!field.getNameAsString().equals("length")) return null;
        }
        Set<String> names = new LinkedHashSet<>();
        for (NameExpr name : condition.findAll(NameExpr.class)) {
            names.add(name.getNameAsString());
        }
        if (condition.isNameExpr()) names.add(condition.asNameExpr().getNameAsString());
        return names;
    }

    private Node findDeclarationFor(Expression condition, String variable) {
        if (condition.isNameExpr()) return AstUtils.findLocalDeclaration(condition, variable);
        for (NameExpr name : condition.findAll(NameExpr.class)) {
            if (name.getNameAsString().equals(variable)) return AstUtils.findLocalDeclaration(name, variable);
        }
        return null;
    }

    private boolean isPrimitive(Node declaration) {
        if (declaration instanceof VariableDeclarator) {
            return ((VariableDeclarator) declaration).getType().isPrimitiveType();
        }
        if (declaration instanceof com.github.javaparser.ast.body.Parameter) {
            return ((com.github.javaparser.ast.body.Parameter) declaration).getType().isPrimitiveType();
        }
        return false;
    }

    private boolean isPassedToMethod(Statement body, String variable) {
        for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
            if (call.getScope().map(scope -> AstUtils.containsName(scope, variable)).orElse(false)) return true;
            for (Expression argument : call.getArguments()) {
                if (AstUtils.containsName(argument, variable)) return true;
            }
        }
        return false;
    }

    /** Printing and Math methods do not throw in normal use, so they are not treated as possible exits. */
    private boolean callsMethodsThatMayThrow(Statement body) {
        for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
            String scope = call.getScope().map(Object::toString).orElse("");
            if (!scope.equals("System.out") && !scope.equals("System.err") && !scope.equals("Math")) {
                return true;
            }
        }
        return false;
    }

    // ================================================================ LOG-06 for loops

    private void checkForLoop(ForStmt forStmt, List<Issue> issues) {
        Optional<Expression> compareOptional = forStmt.getCompare();
        if (compareOptional.isEmpty()) {
            // for (;;) behaves like while (true)
            checkInfiniteLoop(forStmt, new com.github.javaparser.ast.expr.BooleanLiteralExpr(true),
                    forStmt.getBody(), forStmt.getUpdate(), issues);
            return;
        }
        Expression compare = AstUtils.unwrap(compareOptional.get());
        if (forStmt.getUpdate().isEmpty()) {
            // A for loop without an update part is checked like a while loop
            checkInfiniteLoop(forStmt, compare, forStmt.getBody(), forStmt.getUpdate(), issues);
            return;
        }
        Integer step = null;
        String counter = null;
        if (compare.isBinaryExpr() && compare.asBinaryExpr().getLeft().isNameExpr() && forStmt.getUpdate().size() == 1) {
            counter = compare.asBinaryExpr().getLeft().asNameExpr().getNameAsString();
            step = stepOf(forStmt.getUpdate().get(0), counter);
        }
        if (step == null) {
            // for (int i = 0; j < 10; i++): the update may not change the condition at all
            checkInfiniteLoop(forStmt, compare, forStmt.getBody(), forStmt.getUpdate(), issues);
            return;
        }
        if (step == 0) return;

        BinaryExpr comparison = compare.asBinaryExpr();
        if (AstUtils.modifiesVariable(forStmt.getBody(), counter)) return;   // the body controls the counter itself

        BinaryExpr.Operator operator = comparison.getOperator();
        boolean exitIsPossible = AstUtils.hasLoopExit(forStmt.getBody());
        int line = AstUtils.line(forStmt);
        int column = AstUtils.column(forStmt);
        String update = forStmt.getUpdate().get(0).toString();

        Integer start = initialValue(forStmt, counter);
        Double limit = numberValue(comparison.getRight());

        // 1. The condition is false from the start: for (int i = 0; i > 10; i++)
        if (start != null && limit != null && operator != BinaryExpr.Operator.NOT_EQUALS
                && !evaluate(start, operator, limit)) {
            issues.add(new Issue("LOG-06", "Loop body never executes", Issue.MEDIUM, Issue.DEFINITE, line, column)
                    .description("The counter starts at " + start + ", so the condition '" + comparison
                            + "' is already false before the first iteration. The loop body never runs.")
                    .suggestion("Check the start value and the comparison operator (for example use < instead of >)."));
            return;
        }

        // 2. The counter moves away from the limit: for (int i = 0; i < 10; i--)
        boolean countsDownTowardsUpperLimit = (operator == BinaryExpr.Operator.LESS || operator == BinaryExpr.Operator.LESS_EQUALS) && step < 0;
        boolean countsUpTowardsLowerLimit = (operator == BinaryExpr.Operator.GREATER || operator == BinaryExpr.Operator.GREATER_EQUALS) && step > 0;
        if (countsDownTowardsUpperLimit || countsUpTowardsLowerLimit) {
            String correctUpdate = step < 0 ? counter + "++" : counter + "--";
            issues.add(new Issue("LOG-06", "Loop counter moves in the wrong direction", Issue.HIGH,
                    exitIsPossible ? Issue.POTENTIAL : Issue.DEFINITE, line, column)
                    .alsoCovers("LOG-04")
                    .description("The condition '" + comparison + "' needs " + counter + " to "
                            + (step < 0 ? "increase" : "decrease") + ", but the update '" + update + "' "
                            + (step < 0 ? "decreases" : "increases") + " it. The loop runs until the integer overflows "
                            + "(billions of iterations), which in practice behaves like an infinite loop.")
                    .suggestion("Change the update to " + correctUpdate + " or reverse the comparison operator.")
                    .exampleFix(rebuildForHeader(forStmt, comparison.toString(), correctUpdate)));
            return;
        }

        // 3. With != the counter can jump over the limit: for (int i = 0; i != 10; i += 3)
        if (operator == BinaryExpr.Operator.NOT_EQUALS && start != null && limit != null) {
            double distance = limit - start;
            if (Math.signum(distance) != Math.signum(step) || distance % step != 0) {
                issues.add(new Issue("LOG-06", "Loop counter skips the exit value", Issue.HIGH, Issue.DEFINITE, line, column)
                        .alsoCovers("LOG-04")
                        .description("Starting at " + start + " with update '" + update + "', the counter never becomes exactly "
                                + format(limit) + ", so the condition '" + comparison + "' stays true.")
                        .suggestion("Use < or > instead of != so the loop stops even if the counter jumps over the limit.")
                        .exampleFix(rebuildForHeader(forStmt, counter + (step > 0 ? " < " : " > ") + comparison.getRight(), update)));
            }
            return;
        }

        // 4. Off-by-one with arrays: for (int i = 0; i <= values.length; i++) { values[i] ... }
        if (operator == BinaryExpr.Operator.LESS_EQUALS && step > 0 && comparison.getRight().isFieldAccessExpr()
                && comparison.getRight().asFieldAccessExpr().getNameAsString().equals("length")) {
            String array = comparison.getRight().asFieldAccessExpr().getScope().toString();
            boolean indexesArray = false;
            for (ArrayAccessExpr access : forStmt.getBody().findAll(ArrayAccessExpr.class)) {
                if (access.getName().toString().equals(array) && access.getIndex().toString().equals(counter)) {
                    indexesArray = true;
                }
            }
            if (indexesArray) {
                issues.add(new Issue("LOG-06", "Off-by-one loop condition", Issue.HIGH,
                        exitIsPossible ? Issue.POTENTIAL : Issue.DEFINITE, line, column)
                        .description("The condition '" + comparison + "' lets " + counter + " reach " + array
                                + ".length, but the last valid index is " + array + ".length - 1. Accessing "
                                + array + "[" + counter + "] in the last iteration throws ArrayIndexOutOfBoundsException.")
                        .suggestion("Use < instead of <= when looping over array indexes.")
                        .exampleFix(rebuildForHeader(forStmt, counter + " < " + comparison.getRight(), update)));
            }
        }
    }

    /** Returns +1 for i++, -1 for i--, k for i += k and -k for i -= k; null if not a simple update. */
    private Integer stepOf(Expression update, String counter) {
        if (update.isUnaryExpr()) {
            UnaryExpr unary = update.asUnaryExpr();
            if (!unary.getExpression().toString().equals(counter)) return null;
            switch (unary.getOperator()) {
                case POSTFIX_INCREMENT: case PREFIX_INCREMENT: return 1;
                case POSTFIX_DECREMENT: case PREFIX_DECREMENT: return -1;
                default: return null;
            }
        }
        if (update.isAssignExpr()) {
            AssignExpr assign = update.asAssignExpr();
            if (!assign.getTarget().toString().equals(counter)) return null;
            Double value = numberValue(assign.getValue());
            if (value != null && assign.getOperator() == AssignExpr.Operator.PLUS) return value.intValue();
            if (value != null && assign.getOperator() == AssignExpr.Operator.MINUS) return -value.intValue();
            // i = i + 2 or i = i - 2
            if (assign.getOperator() == AssignExpr.Operator.ASSIGN && assign.getValue().isBinaryExpr()) {
                BinaryExpr binary = assign.getValue().asBinaryExpr();
                Double amount = numberValue(binary.getRight());
                if (binary.getLeft().toString().equals(counter) && amount != null) {
                    if (binary.getOperator() == BinaryExpr.Operator.PLUS) return amount.intValue();
                    if (binary.getOperator() == BinaryExpr.Operator.MINUS) return -amount.intValue();
                }
            }
        }
        return null;
    }

    /** The start value of the counter if it is declared in the loop with an integer literal. */
    private Integer initialValue(ForStmt forStmt, String counter) {
        for (Expression init : forStmt.getInitialization()) {
            if (init.isVariableDeclarationExpr()) {
                for (VariableDeclarator variable : init.asVariableDeclarationExpr().getVariables()) {
                    if (variable.getNameAsString().equals(counter) && variable.getInitializer().isPresent()) {
                        Double value = numberValue(variable.getInitializer().get());
                        return value == null ? null : value.intValue();
                    }
                }
            }
        }
        return null;
    }

    private String rebuildForHeader(ForStmt forStmt, String condition, String update) {
        String init = forStmt.getInitialization().toString().replaceAll("^\\[|\\]$", "");
        return "for (" + init + "; " + condition + "; " + update + ") {";
    }

    // ================================================================ LOG-05 missing return

    /**
     * Simple AST check (the compiler performs the complete check): a method with a return
     * type whose body contains no return or throw statement at all can never return a value.
     */
    private void checkMissingReturn(MethodDeclaration method, List<Issue> issues) {
        if (method.getType().isVoidType() || method.getBody().isEmpty()) return;
        BlockStmt body = method.getBody().get();
        for (ReturnStmt returnStmt : body.findAll(ReturnStmt.class)) {
            if (isDirectlyInMethod(returnStmt, method)) return;
        }
        if (!body.findAll(ThrowStmt.class).isEmpty()) return;
        // A method that ends in an endless loop does not need a return statement
        if (!body.getStatements().isEmpty()) {
            Statement last = body.getStatements().getLast().get();
            if (last.isWhileStmt() || last.isForStmt() || last.isDoStmt()) return;
        }

        String type = method.getType().asString();
        int line = AstUtils.endLine(method);
        issues.add(new Issue("LOG-05", "Missing return statement", Issue.HIGH, Issue.DEFINITE, line, 1)
                .description("The method '" + method.getNameAsString() + "' declares the return type " + type
                        + " but its body contains no return statement.")
                .suggestion("Return a value of type " + type + " at the end of the method, or change the return type to void.")
                .exampleFix("return " + defaultReturnValue(type) + ";  // return the value the method computes"));
    }

    private boolean isDirectlyInMethod(Node node, MethodDeclaration method) {
        Optional<Node> current = node.getParentNode();
        while (current.isPresent() && current.get() != method) {
            if (current.get() instanceof LambdaExpr || current.get() instanceof ObjectCreationExpr) return false;
            current = current.get().getParentNode();
        }
        return true;
    }

    private static String defaultReturnValue(String type) {
        switch (type) {
            case "boolean": return "false";
            case "int": case "long": case "short": case "byte": return "0";
            case "double": case "float": return "0.0";
            default: return "null";
        }
    }

    // ================================================================ LOG-07 division by zero

    private void checkDivisionByZero(Node operation, Expression denominator, boolean isDivision, List<Issue> issues) {
        if (!isDivision) return;
        Expression divisor = AstUtils.unwrap(denominator);
        String numeratorType = operation instanceof BinaryExpr
                ? TypeUtils.typeOf(((BinaryExpr) operation).getLeft())
                : TypeUtils.typeOf(((AssignExpr) operation).getTarget());
        String divisorType = TypeUtils.typeOf(divisor);
        boolean floating = TypeUtils.isFloatingPoint(numeratorType) || TypeUtils.isFloatingPoint(divisorType);
        int line = AstUtils.line(operation);
        int column = AstUtils.column(operation);

        // Case 1: the divisor is the literal 0
        if (isZeroLiteral(divisor)) {
            addDivisionIssue(issues, floating, true, line, column, "the literal 0", operation, null);
            return;
        }
        if (!divisor.isNameExpr()) return;

        // Case 2: the divisor is a local variable whose value is known to be 0
        String name = divisor.asNameExpr().getNameAsString();
        Node declaration = AstUtils.findLocalDeclaration(divisor, name);
        if (!(declaration instanceof VariableDeclarator)) return;       // parameters and fields are unknown
        if (isGuarded(divisor, name)) return;

        ZeroState state = zeroStateAt((VariableDeclarator) declaration, operation);
        if (state == ZeroState.ZERO) {
            addDivisionIssue(issues, floating, true, line, column, "'" + name + "', which is 0 at this point", operation, name);
        } else if (state == ZeroState.MAYBE_ZERO && !floating) {
            addDivisionIssue(issues, false, false, line, column,
                    "'" + name + "', which starts at 0 and is only changed conditionally (for example inside a loop)",
                    operation, name);
        }
    }

    private void addDivisionIssue(List<Issue> issues, boolean floating, boolean definite, int line, int column,
                                  String divisorText, Node operation, String variableName) {
        Statement statement = operation.findAncestor(Statement.class).orElse(null);
        String exampleFix = null;
        if (variableName != null && statement != null) {
            exampleFix = "if (" + variableName + " != 0) {\n    " + statement.toString().replace("\n", "\n    ") + "\n}";
        }
        if (floating) {
            issues.add(new Issue("LOG-07", "Floating-point division by zero", Issue.MEDIUM, Issue.DEFINITE, line, column)
                    .description("'" + operation + "' divides by " + divisorText + ". With double or float values this does "
                            + "not throw an exception but produces Infinity or NaN, which silently spreads into later calculations.")
                    .suggestion("Check that the divisor is not zero before dividing and handle the zero case explicitly.")
                    .exampleFix(exampleFix));
            return;
        }
        issues.add(new Issue("LOG-07", definite ? "Division by zero" : "Possible division by zero",
                definite ? Issue.CRITICAL : Issue.MEDIUM, definite ? Issue.DEFINITE : Issue.POTENTIAL, line, column)
                .description("'" + operation + "' divides by " + divisorText + ". Integer division by zero throws an "
                        + "ArithmeticException and stops the program" + (definite ? "." : " if the value is still 0 here."))
                .suggestion(variableName != null
                        ? "Check that '" + variableName + "' is not 0 before dividing."
                        : "Use a non-zero divisor.")
                .exampleFix(exampleFix));
    }

    private enum ZeroState { ZERO, MAYBE_ZERO, NOT_ZERO_OR_UNKNOWN }

    /**
     * Follows the statements of the declaring block from the declaration to the division.
     * Simple assignments update the known value; any other change makes the value uncertain.
     */
    private ZeroState zeroStateAt(VariableDeclarator variable, Node operation) {
        Optional<Expression> initializer = variable.getInitializer();
        Node declarationStatement = variable.getParentNode().flatMap(Node::getParentNode).orElse(null);
        Node block = declarationStatement == null ? null : declarationStatement.getParentNode().orElse(null);
        if (!(block instanceof BlockStmt)) return ZeroState.NOT_ZERO_OR_UNKNOWN;

        String name = variable.getNameAsString();
        boolean known = initializer.isPresent() && isNumberLiteral(AstUtils.unwrap(initializer.get()));
        boolean zero = known && isZeroLiteral(AstUtils.unwrap(initializer.get()));
        boolean changedConditionally = false;

        List<Statement> statements = ((BlockStmt) block).getStatements();
        for (int i = statements.indexOf(declarationStatement) + 1; i < statements.size(); i++) {
            Statement statement = statements.get(i);
            boolean containsDivision = statement == operation || statement.isAncestorOf(operation);
            Expression assignedValue = simpleAssignedValue(statement, name);

            if (containsDivision) {
                // Changes made inside the same statement (for example a loop) happen before the division
                if (AstUtils.modifiesVariable(statement, name)) changedConditionally = true;
                break;
            }
            if (assignedValue != null) {
                known = isNumberLiteral(assignedValue);
                zero = known && isZeroLiteral(assignedValue);
                changedConditionally = false;
            } else if (AstUtils.modifiesVariable(statement, name)) {
                changedConditionally = true;
            }
        }
        if (zero && !changedConditionally) return ZeroState.ZERO;
        if (zero) return ZeroState.MAYBE_ZERO;
        return ZeroState.NOT_ZERO_OR_UNKNOWN;
    }

    /** For "name = value;" returns the value, otherwise null. */
    private Expression simpleAssignedValue(Statement statement, String name) {
        if (!statement.isExpressionStmt() || !statement.asExpressionStmt().getExpression().isAssignExpr()) return null;
        AssignExpr assign = statement.asExpressionStmt().getExpression().asAssignExpr();
        if (assign.getOperator() != AssignExpr.Operator.ASSIGN || !assign.getTarget().toString().equals(name)) return null;
        return AstUtils.unwrap(assign.getValue());
    }

    /**
     * Recognizes common guards: if (d != 0) { ... }, d != 0 ? a / d : 0,
     * d != 0 && a / d > 1, and an earlier "if (d == 0) return;" in the same block.
     */
    private boolean isGuarded(Expression divisor, String name) {
        Node child = divisor;
        Optional<Node> parent = divisor.getParentNode();
        while (parent.isPresent()) {
            Node node = parent.get();
            if (node instanceof IfStmt) {
                IfStmt ifStmt = (IfStmt) node;
                if (child == ifStmt.getThenStmt() && checksNotZero(ifStmt.getCondition(), name)) return true;
                if (ifStmt.getElseStmt().isPresent() && child == ifStmt.getElseStmt().get()
                        && checksIsZero(ifStmt.getCondition(), name)) return true;
            } else if (node instanceof ConditionalExpr) {
                ConditionalExpr ternary = (ConditionalExpr) node;
                if (child == ternary.getThenExpr() && checksNotZero(ternary.getCondition(), name)) return true;
                if (child == ternary.getElseExpr() && checksIsZero(ternary.getCondition(), name)) return true;
            } else if (node instanceof BinaryExpr && ((BinaryExpr) node).getOperator() == BinaryExpr.Operator.AND) {
                if (child == ((BinaryExpr) node).getRight() && checksNotZero(((BinaryExpr) node).getLeft(), name)) return true;
            } else if (node instanceof WhileStmt) {
                if (child == ((WhileStmt) node).getBody() && checksNotZero(((WhileStmt) node).getCondition(), name)) return true;
            } else if (node instanceof BlockStmt) {
                // An earlier statement "if (d == 0) { return; }" protects the rest of the block
                for (Statement statement : ((BlockStmt) node).getStatements()) {
                    if (statement == child) break;
                    if (statement.isIfStmt() && checksIsZero(statement.asIfStmt().getCondition(), name)
                            && alwaysExits(statement.asIfStmt().getThenStmt())) {
                        return true;
                    }
                }
            } else if (node instanceof MethodDeclaration) {
                break;
            }
            child = node;
            parent = node.getParentNode();
        }
        return false;
    }

    private boolean alwaysExits(Statement statement) {
        if (AstUtils.isJumpStatement(statement)) return true;
        if (statement.isBlockStmt() && statement.asBlockStmt().getStatements().isNonEmpty()) {
            return AstUtils.isJumpStatement(statement.asBlockStmt().getStatements().getLast().get());
        }
        return false;
    }

    /** True for d != 0, d > 0, 0 != d, 0 < d (also inside a larger && condition). */
    private boolean checksNotZero(Expression condition, String name) {
        List<Expression> parts = new ArrayList<>();
        collectAndOperands(condition, parts);
        for (Expression part : parts) {
            if (!part.isBinaryExpr()) continue;
            BinaryExpr binary = part.asBinaryExpr();
            BinaryExpr.Operator operator = binary.getOperator();
            if (isName(binary.getLeft(), name) && isZeroLiteral(binary.getRight())
                    && (operator == BinaryExpr.Operator.NOT_EQUALS || operator == BinaryExpr.Operator.GREATER
                    || operator == BinaryExpr.Operator.LESS)) return true;
            if (isZeroLiteral(binary.getLeft()) && isName(binary.getRight(), name)
                    && (operator == BinaryExpr.Operator.NOT_EQUALS || operator == BinaryExpr.Operator.LESS
                    || operator == BinaryExpr.Operator.GREATER)) return true;
        }
        return false;
    }

    /** True for d == 0 or 0 == d (also inside a larger || condition). */
    private boolean checksIsZero(Expression condition, String name) {
        Expression inner = AstUtils.unwrap(condition);
        if (inner.isBinaryExpr() && inner.asBinaryExpr().getOperator() == BinaryExpr.Operator.OR) {
            return checksIsZero(inner.asBinaryExpr().getLeft(), name) || checksIsZero(inner.asBinaryExpr().getRight(), name);
        }
        if (!inner.isBinaryExpr() || inner.asBinaryExpr().getOperator() != BinaryExpr.Operator.EQUALS) return false;
        BinaryExpr binary = inner.asBinaryExpr();
        return isName(binary.getLeft(), name) && isZeroLiteral(binary.getRight())
                || isZeroLiteral(binary.getLeft()) && isName(binary.getRight(), name);
    }

    // ================================================================ small helpers

    private static boolean isName(Expression expression, String name) {
        Expression inner = AstUtils.unwrap(expression);
        return inner.isNameExpr() && inner.asNameExpr().getNameAsString().equals(name);
    }

    private static boolean isNumberLiteral(Expression expression) {
        Expression inner = AstUtils.unwrap(expression);
        if (inner.isUnaryExpr() && inner.asUnaryExpr().getOperator() == UnaryExpr.Operator.MINUS) {
            inner = inner.asUnaryExpr().getExpression();
        }
        return inner.isIntegerLiteralExpr() || inner.isLongLiteralExpr() || inner.isDoubleLiteralExpr();
    }

    private static Double numberValue(Expression expression) {
        Expression inner = AstUtils.unwrap(expression);
        double sign = 1;
        if (inner.isUnaryExpr() && inner.asUnaryExpr().getOperator() == UnaryExpr.Operator.MINUS) {
            sign = -1;
            inner = inner.asUnaryExpr().getExpression();
        }
        try {
            if (inner.isIntegerLiteralExpr()) return sign * inner.asIntegerLiteralExpr().asNumber().doubleValue();
            if (inner.isLongLiteralExpr()) return sign * inner.asLongLiteralExpr().asNumber().doubleValue();
            if (inner.isDoubleLiteralExpr()) return sign * inner.asDoubleLiteralExpr().asDouble();
        } catch (NumberFormatException e) {
            return null;
        }
        return null;
    }

    private static boolean isZeroLiteral(Expression expression) {
        Double value = numberValue(expression);
        return value != null && value == 0.0;
    }

    private static Boolean evaluateComparison(BinaryExpr binary) {
        Double left = numberValue(binary.getLeft());
        Double right = numberValue(binary.getRight());
        if (left == null || right == null) return null;
        switch (binary.getOperator()) {
            case LESS: case LESS_EQUALS: case GREATER: case GREATER_EQUALS: case EQUALS: case NOT_EQUALS:
                return evaluate(left, binary.getOperator(), right);
            default:
                return null;
        }
    }

    private static boolean evaluate(double left, BinaryExpr.Operator operator, double right) {
        switch (operator) {
            case LESS: return left < right;
            case LESS_EQUALS: return left <= right;
            case GREATER: return left > right;
            case GREATER_EQUALS: return left >= right;
            case EQUALS: return left == right;
            case NOT_EQUALS: return left != right;
            default: return true;
        }
    }

    private static String format(double number) {
        return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
    }
}
