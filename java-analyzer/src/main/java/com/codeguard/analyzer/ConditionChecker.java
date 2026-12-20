package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.codeguard.util.TypeUtils;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.stmt.IfStmt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

import static com.codeguard.analyzer.LogicSupport.isNumberLiteral;
import static com.codeguard.analyzer.LogicSupport.numberValue;
import static com.codeguard.analyzer.LogicSupport.evaluateComparison;
import static com.codeguard.analyzer.LogicSupport.format;
import static com.codeguard.analyzer.LogicSupport.collectAndOperands;

/**
 * LOG-01: incorrect conditional expressions (assignment as condition, constant and contradictory
 * conditions, self comparison, strings compared with ==).
 */
class ConditionChecker {

    void checkCondition(Expression condition, String statementKind, List<Issue> issues) {
        Expression inner = AstUtils.unwrap(condition);

        Issue issue = assignmentAsCondition(inner, statementKind);
        if (issue == null) issue = constantComparison(inner);
        if (issue == null) issue = contradictoryCondition(inner);
        if (issue != null) issues.add(issue);
    }

    /** Assignment used as a condition: if (isReady = true) */
    private Issue assignmentAsCondition(Expression inner, String statementKind) {
        if (!inner.isAssignExpr() || inner.asAssignExpr().getOperator() != AssignExpr.Operator.ASSIGN) {
            return null;
        }
        AssignExpr assign = inner.asAssignExpr();
        boolean literalValue = assign.getValue().isBooleanLiteralExpr();
        String target = assign.getTarget().toString();
        String fixed = literalValue
                ? (assign.getValue().asBooleanLiteralExpr().getValue() ? target : "!" + target)
                : target + " == " + assign.getValue();
        return new Issue("LOG-01", "Assignment used as a condition",
                literalValue ? Issue.HIGH : Issue.MEDIUM, literalValue ? Issue.DEFINITE : Issue.POTENTIAL,
                AstUtils.line(inner), AstUtils.column(inner))
                .description("The " + statementKind + " condition '" + inner + "' assigns a value instead of comparing. "
                        + (literalValue ? "It always evaluates to " + assign.getValue()
                        + " and also overwrites '" + target + "'." : "The comparison operator == was probably intended."))
                .suggestion("Use == to compare values. For boolean variables, use the variable directly.")
                .exampleFix(statementKind.equals("if") ? "if (" + fixed + ") {" : fixed);
    }

    /** Comparison of two constant numbers: if (5 > 3) */
    private Issue constantComparison(Expression inner) {
        if (!inner.isBinaryExpr() || !isNumberLiteral(inner.asBinaryExpr().getLeft())
                || !isNumberLiteral(inner.asBinaryExpr().getRight())) {
            return null;
        }
        Boolean value = evaluateComparison(inner.asBinaryExpr());
        if (value == null) {
            return null;
        }
        return new Issue("LOG-01", "Condition is always " + value, Issue.MEDIUM, Issue.DEFINITE,
                AstUtils.line(inner), AstUtils.column(inner))
                .description("The condition '" + inner + "' compares two constants, so it is always " + value + ".")
                .suggestion("Compare a variable instead of two constant values, or remove the condition.");
    }

    /** Contradictory range: x > 10 && x < 5 */
    private Issue contradictoryCondition(Expression inner) {
        String contradiction = findContradiction(inner);
        if (contradiction == null) {
            return null;
        }
        return new Issue("LOG-01", "Contradictory condition", Issue.MEDIUM, Issue.DEFINITE,
                AstUtils.line(inner), AstUtils.column(inner))
                .description("The condition '" + inner + "' can never be true: " + contradiction + ".")
                .suggestion("Check the comparison operators. You probably meant || (or) instead of && (and), "
                        + "or the limits are reversed.");
    }

    /** if (true) is reported as a constant condition; if (false) means the branch is dead code. */
    void checkConstantIfCondition(IfStmt ifStmt, List<Issue> issues) {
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
    /** Operators for which "x op x" is always true, always false or just x. */
    private static final Set<BinaryExpr.Operator> SELF_COMPARABLE = EnumSet.of(
            BinaryExpr.Operator.EQUALS, BinaryExpr.Operator.NOT_EQUALS, BinaryExpr.Operator.LESS,
            BinaryExpr.Operator.GREATER, BinaryExpr.Operator.LESS_EQUALS, BinaryExpr.Operator.GREATER_EQUALS,
            BinaryExpr.Operator.AND, BinaryExpr.Operator.OR);

    void checkSelfComparison(BinaryExpr binary, List<Issue> issues) {
        BinaryExpr.Operator operator = binary.getOperator();
        boolean comparison = SELF_COMPARABLE.contains(operator);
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
    void checkStringReferenceComparison(BinaryExpr binary, List<Issue> issues) {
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
            Comparison comparison = readComparison(AstUtils.unwrap(part));
            if (comparison == null) continue;

            double[] range = ranges.computeIfAbsent(comparison.variable(),
                    key -> new double[]{Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY});
            boolean[] isStrict = strict.computeIfAbsent(comparison.variable(), key -> new boolean[]{false, false});
            String contradiction = narrowRange(comparison, range, isStrict);
            if (contradiction != null) return contradiction;
        }
        return null;
    }

    /** A comparison of a variable with a number, written so that the variable is on the left. */
    private record Comparison(String variable, double number, BinaryExpr.Operator operator) {
    }

    /** Reads "x > 5" or "5 < x". Returns null for anything else. */
    private Comparison readComparison(Expression inner) {
        if (!inner.isBinaryExpr()) return null;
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
            return null;
        }
        if (number == null || operator == null) return null;
        return new Comparison(variable, number, operator);
    }

    /** Narrows the allowed range of the variable. Returns an explanation when no value is left, otherwise null. */
    private String narrowRange(Comparison comparison, double[] range, boolean[] isStrict) {
        double number = comparison.number();
        BinaryExpr.Operator operator = comparison.operator();
        switch (operator) {
            case GREATER: case GREATER_EQUALS:
                if (number >= range[0]) { range[0] = number; isStrict[0] = operator == BinaryExpr.Operator.GREATER; }
                break;
            case LESS: case LESS_EQUALS:
                if (number <= range[1]) { range[1] = number; isStrict[1] = operator == BinaryExpr.Operator.LESS; }
                break;
            case EQUALS:
                if (number < range[0] || number > range[1]) {
                    return comparison.variable() + " cannot be equal to " + format(number)
                            + " and satisfy the other comparisons";
                }
                range[0] = number;
                range[1] = number;
                break;
            default:
                break;
        }
        boolean empty = range[0] > range[1] || (range[0] == range[1] && (isStrict[0] || isStrict[1]));
        return empty ? "no value of " + comparison.variable() + " satisfies all comparisons at the same time" : null;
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
}
