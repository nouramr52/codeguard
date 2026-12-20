package com.codeguard.analyzer;

import com.codeguard.util.AstUtils;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.UnaryExpr;
import java.util.List;

/**
 * Small helpers shared by the logic checkers: numbers, names and comparisons of constants.
 */
final class LogicSupport {

    private LogicSupport() {
    }

    static boolean isName(Expression expression, String name) {
        Expression inner = AstUtils.unwrap(expression);
        return inner.isNameExpr() && inner.asNameExpr().getNameAsString().equals(name);
    }

    static boolean isNumberLiteral(Expression expression) {
        Expression inner = AstUtils.unwrap(expression);
        if (inner.isUnaryExpr() && inner.asUnaryExpr().getOperator() == UnaryExpr.Operator.MINUS) {
            inner = inner.asUnaryExpr().getExpression();
        }
        return inner.isIntegerLiteralExpr() || inner.isLongLiteralExpr() || inner.isDoubleLiteralExpr();
    }

    static Double numberValue(Expression expression) {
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

    static boolean isZeroLiteral(Expression expression) {
        Double value = numberValue(expression);
        return value != null && value == 0.0;
    }

    static Boolean evaluateComparison(BinaryExpr binary) {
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

    static boolean evaluate(double left, BinaryExpr.Operator operator, double right) {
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

    static String format(double number) {
        boolean wholeAndSmall = number == Math.rint(number) && Math.abs(number) < 1e15;
        return wholeAndSmall ? String.valueOf(Math.round(number)) : String.valueOf(number);
    }

    /** Splits a chain of conditions joined with && into its parts. */
    static void collectAndOperands(Expression expression, List<Expression> parts) {
        Expression inner = AstUtils.unwrap(expression);
        if (inner.isBinaryExpr() && inner.asBinaryExpr().getOperator() == BinaryExpr.Operator.AND) {
            collectAndOperands(inner.asBinaryExpr().getLeft(), parts);
            collectAndOperands(inner.asBinaryExpr().getRight(), parts);
        } else {
            parts.add(inner);
        }
    }
}
