package com.codeguard.util;

import com.github.javaparser.JavaToken;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.HashSet;
import java.util.Set;

/**
 * Size and complexity measures of a method: lines of code, nesting depth and McCabe's cyclomatic complexity.
 * The maintainability rules and the complexity report use the same definitions.
 */
public final class CodeMetrics {

    /** The deepest control structure of a method and its depth (0 when the method has none). */
    public record Nesting(int depth, Node node) {
    }

    private CodeMetrics() {
    }

    /**
     * Cyclomatic complexity: 1 plus the number of decision points (if, loops, case labels, catch clauses,
     * conditional expressions, and the operators &amp;&amp; and ||) in the method.
     * Nested classes and their methods are measured on their own.
     */
    public static int cyclomaticComplexity(CallableDeclaration<?> callable) {
        int complexity = 1;
        for (Node node : callable.findAll(Node.class)) {
            if (isDecisionPoint(node) && belongsTo(node, callable)) {
                complexity++;
            }
        }
        return complexity;
    }

    private static boolean isDecisionPoint(Node node) {
        if (node instanceof BinaryExpr) {
            BinaryExpr.Operator operator = ((BinaryExpr) node).getOperator();
            return operator == BinaryExpr.Operator.AND || operator == BinaryExpr.Operator.OR;
        }
        if (node instanceof SwitchEntry) {
            return !((SwitchEntry) node).getLabels().isEmpty();   // "default" has no label
        }
        return node instanceof IfStmt || node instanceof ForStmt || node instanceof ForEachStmt
                || node instanceof WhileStmt || node instanceof DoStmt || node instanceof CatchClause
                || node instanceof ConditionalExpr;
    }

    /** The deepest nested control structure (if, loops, switch, try) in the method. */
    public static Nesting deepestNesting(CallableDeclaration<?> callable) {
        Node deepest = null;
        int maxDepth = 0;
        for (Node node : callable.findAll(Node.class)) {
            if (!isNestingStructure(node) || isElseIf(node) || !belongsTo(node, callable)) continue;
            int depth = nestingDepth(node);
            if (depth > maxDepth) {
                maxDepth = depth;
                deepest = node;
            }
        }
        return new Nesting(maxDepth, deepest);
    }

    /** The structure itself plus every enclosing structure up to the method counts as one level. */
    private static int nestingDepth(Node node) {
        int depth = 0;
        Node current = node;
        while (current != null && !(current instanceof CallableDeclaration)) {
            if (isNestingStructure(current) && !isElseIf(current)) depth++;
            current = current.getParentNode().orElse(null);
        }
        return depth;
    }

    private static boolean isNestingStructure(Node node) {
        return node instanceof IfStmt || node instanceof ForStmt || node instanceof ForEachStmt
                || node instanceof WhileStmt || node instanceof DoStmt || node instanceof SwitchStmt
                || node instanceof TryStmt;
    }

    /** "else if" continues the same decision, so it does not add a nesting level. */
    private static boolean isElseIf(Node node) {
        if (!(node instanceof IfStmt)) return false;
        Node parent = node.getParentNode().orElse(null);
        return parent instanceof IfStmt && ((IfStmt) parent).getElseStmt().map(e -> e == node).orElse(false);
    }

    /**
     * Counts the lines of a node that contain code. Blank lines and lines that contain only
     * comments are not counted, because every token is checked for being code.
     */
    public static int countCodeLines(Node node) {
        Set<Integer> codeLines = new HashSet<>();
        node.getTokenRange().ifPresent(tokens -> {
            for (JavaToken token : tokens) {
                if (!token.getCategory().isWhitespaceOrComment()) {
                    token.getRange().ifPresent(range -> codeLines.add(range.begin.line));
                }
            }
        });
        return codeLines.size();
    }

    private static boolean belongsTo(Node node, CallableDeclaration<?> callable) {
        return node.findAncestor(CallableDeclaration.class).orElse(null) == callable;
    }
}
