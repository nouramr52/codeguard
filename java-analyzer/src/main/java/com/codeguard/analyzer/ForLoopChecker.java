package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.ArrayAccessExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.ForStmt;
import java.util.List;

import static com.codeguard.analyzer.LogicSupport.numberValue;
import static com.codeguard.analyzer.LogicSupport.evaluate;
import static com.codeguard.analyzer.LogicSupport.format;

/**
 * LOG-06: incorrect for loop conditions (never runs, wrong direction, skipped exit value, off by one).
 */
class ForLoopChecker {

    private final InfiniteLoopChecker infiniteLoops = new InfiniteLoopChecker();

    void checkForLoop(ForStmt forStmt, List<Issue> issues) {
        NodeList<Expression> updates = forStmt.getUpdate();
        if (forStmt.getCompare().isEmpty()) {
            // for (;;) behaves like while (true)
            infiniteLoops.checkInfiniteLoop(forStmt, new com.github.javaparser.ast.expr.BooleanLiteralExpr(true),
                    forStmt.getBody(), updates, issues);
            return;
        }
        Expression compare = AstUtils.unwrap(forStmt.getCompare().get());
        String counter = counterOf(compare, updates);
        Integer step = counter == null ? null : stepOf(updates.get(0), counter);
        if (step == null) {
            // No update part, or "for (int i = 0; j < 10; i++)": the update may not change the condition at all.
            // Such a loop is checked like a while loop.
            infiniteLoops.checkInfiniteLoop(forStmt, compare, forStmt.getBody(), updates, issues);
            return;
        }
        if (step == 0) return;
        if (AstUtils.modifiesVariable(forStmt.getBody(), counter)) return;   // the body controls the counter itself

        ForLoopFacts facts = new ForLoopFacts(forStmt, compare.asBinaryExpr(), counter, step);
        Issue issue = loopNeverRuns(facts);
        if (issue == null) issue = counterMovesAway(facts);
        if (issue == null && facts.comparesWithNotEquals()) {
            issue = counterSkipsExit(facts);   // with != no other check applies
        } else if (issue == null) {
            issue = offByOneOnArray(facts);
        }
        if (issue != null) issues.add(issue);
    }

    /** What the LOG-06 checks need to know about a counting for loop such as for (int i = 0; i < n; i++). */
    private final class ForLoopFacts {
        final ForStmt loop;
        final BinaryExpr comparison;
        final String counter;
        final int step;
        final BinaryExpr.Operator operator;
        final Integer start;
        final Double limit;
        final String update;

        ForLoopFacts(ForStmt loop, BinaryExpr comparison, String counter, int step) {
            this.loop = loop;
            this.comparison = comparison;
            this.counter = counter;
            this.step = step;
            this.operator = comparison.getOperator();
            this.start = initialValue(loop, counter);
            this.limit = numberValue(comparison.getRight());
            this.update = loop.getUpdate().get(0).toString();
        }

        boolean comparesWithNotEquals() {
            return operator == BinaryExpr.Operator.NOT_EQUALS && start != null && limit != null;
        }

        boolean exitIsPossible() {
            return AstUtils.hasLoopExit(loop.getBody());
        }

        Issue newIssue(String title, String severity, String confidence) {
            return new Issue("LOG-06", title, severity, confidence, AstUtils.line(loop), AstUtils.column(loop));
        }
    }

    /** The counter of "counter < limit" when the loop has exactly one update; otherwise null. */
    private String counterOf(Expression compare, NodeList<Expression> updates) {
        if (compare.isBinaryExpr() && compare.asBinaryExpr().getLeft().isNameExpr() && updates.size() == 1) {
            return compare.asBinaryExpr().getLeft().asNameExpr().getNameAsString();
        }
        return null;
    }

    /** The condition is false from the start: for (int i = 0; i > 10; i++) */
    private Issue loopNeverRuns(ForLoopFacts f) {
        if (f.start == null || f.limit == null || f.operator == BinaryExpr.Operator.NOT_EQUALS
                || evaluate(f.start, f.operator, f.limit)) {
            return null;
        }
        return f.newIssue("Loop body never executes", Issue.MEDIUM, Issue.DEFINITE)
                .description("The counter starts at " + f.start + ", so the condition '" + f.comparison
                        + "' is already false before the first iteration. The loop body never runs.")
                .suggestion("Check the start value and the comparison operator (for example use < instead of >).");
    }

    /** The counter moves away from the limit: for (int i = 0; i < 10; i--) */
    private Issue counterMovesAway(ForLoopFacts f) {
        boolean countsDownTowardsUpperLimit = (f.operator == BinaryExpr.Operator.LESS
                || f.operator == BinaryExpr.Operator.LESS_EQUALS) && f.step < 0;
        boolean countsUpTowardsLowerLimit = (f.operator == BinaryExpr.Operator.GREATER
                || f.operator == BinaryExpr.Operator.GREATER_EQUALS) && f.step > 0;
        if (!countsDownTowardsUpperLimit && !countsUpTowardsLowerLimit) {
            return null;
        }
        String correctUpdate = f.step < 0 ? f.counter + "++" : f.counter + "--";
        return f.newIssue("Loop counter moves in the wrong direction", Issue.HIGH,
                f.exitIsPossible() ? Issue.POTENTIAL : Issue.DEFINITE)
                .alsoCovers("LOG-04")
                .description("The condition '" + f.comparison + "' needs " + f.counter + " to "
                        + (f.step < 0 ? "increase" : "decrease") + ", but the update '" + f.update + "' "
                        + (f.step < 0 ? "decreases" : "increases") + " it. The loop runs until the integer overflows "
                        + "(billions of iterations), which in practice behaves like an infinite loop.")
                .suggestion("Change the update to " + correctUpdate + " or reverse the comparison operator.")
                .exampleFix(rebuildForHeader(f.loop, f.comparison.toString(), correctUpdate));
    }

    /** With != the counter can jump over the limit: for (int i = 0; i != 10; i += 3) */
    private Issue counterSkipsExit(ForLoopFacts f) {
        double distance = f.limit - f.start;
        if (Math.signum(distance) == Math.signum(f.step) && distance % f.step == 0) {
            return null;
        }
        return f.newIssue("Loop counter skips the exit value", Issue.HIGH, Issue.DEFINITE)
                .alsoCovers("LOG-04")
                .description("Starting at " + f.start + " with update '" + f.update + "', the counter never becomes exactly "
                        + format(f.limit) + ", so the condition '" + f.comparison + "' stays true.")
                .suggestion("Use < or > instead of != so the loop stops even if the counter jumps over the limit.")
                .exampleFix(rebuildForHeader(f.loop,
                        f.counter + (f.step > 0 ? " < " : " > ") + f.comparison.getRight(), f.update));
    }

    /** Off-by-one with arrays: for (int i = 0; i <= values.length; i++) { values[i] ... } */
    private Issue offByOneOnArray(ForLoopFacts f) {
        Expression right = f.comparison.getRight();
        if (f.operator != BinaryExpr.Operator.LESS_EQUALS || f.step <= 0 || !right.isFieldAccessExpr()
                || !right.asFieldAccessExpr().getNameAsString().equals("length")) {
            return null;
        }
        String array = right.asFieldAccessExpr().getScope().toString();
        boolean indexesArray = f.loop.getBody().findAll(ArrayAccessExpr.class).stream()
                .anyMatch(access -> access.getName().toString().equals(array)
                        && access.getIndex().toString().equals(f.counter));
        if (!indexesArray) {
            return null;
        }
        return f.newIssue("Off-by-one loop condition", Issue.HIGH, f.exitIsPossible() ? Issue.POTENTIAL : Issue.DEFINITE)
                .description("The condition '" + f.comparison + "' lets " + f.counter + " reach " + array
                        + ".length, but the last valid index is " + array + ".length - 1. Accessing "
                        + array + "[" + f.counter + "] in the last iteration throws ArrayIndexOutOfBoundsException.")
                .suggestion("Use < instead of <= when looping over array indexes.")
                .exampleFix(rebuildForHeader(f.loop, f.counter + " < " + right, f.update));
    }

    /** Returns +1 for i++, -1 for i--, k for i += k and -k for i -= k; null if not a simple update. */
    private Integer stepOf(Expression update, String counter) {
        if (update.isUnaryExpr()) {
            return unaryStep(update.asUnaryExpr(), counter);
        }
        if (update.isAssignExpr()) {
            return assignmentStep(update.asAssignExpr(), counter);
        }
        return null;
    }

    private Integer unaryStep(UnaryExpr unary, String counter) {
        if (!unary.getExpression().toString().equals(counter)) return null;
        switch (unary.getOperator()) {
            case POSTFIX_INCREMENT: case PREFIX_INCREMENT: return 1;
            case POSTFIX_DECREMENT: case PREFIX_DECREMENT: return -1;
            default: return null;
        }
    }

    private Integer assignmentStep(AssignExpr assign, String counter) {
        if (!assign.getTarget().toString().equals(counter)) return null;
        Double value = numberValue(assign.getValue());
        if (value != null && assign.getOperator() == AssignExpr.Operator.PLUS) return value.intValue();
        if (value != null && assign.getOperator() == AssignExpr.Operator.MINUS) return -value.intValue();
        // i = i + 2 or i = i - 2
        if (assign.getOperator() == AssignExpr.Operator.ASSIGN && assign.getValue().isBinaryExpr()) {
            return selfAssignmentStep(assign.getValue().asBinaryExpr(), counter);
        }
        return null;
    }

    private Integer selfAssignmentStep(BinaryExpr binary, String counter) {
        Double amount = numberValue(binary.getRight());
        if (!binary.getLeft().toString().equals(counter) || amount == null) return null;
        if (binary.getOperator() == BinaryExpr.Operator.PLUS) return amount.intValue();
        if (binary.getOperator() == BinaryExpr.Operator.MINUS) return -amount.intValue();
        return null;
    }

    /** The start value of the counter if it is declared in the loop with an integer literal. */
    private Integer initialValue(ForStmt forStmt, String counter) {
        for (Expression init : forStmt.getInitialization()) {
            if (!init.isVariableDeclarationExpr()) continue;
            for (VariableDeclarator variable : init.asVariableDeclarationExpr().getVariables()) {
                if (variable.getNameAsString().equals(counter) && variable.getInitializer().isPresent()) {
                    Double value = numberValue(variable.getInitializer().get());
                    return value == null ? null : value.intValue();
                }
            }
        }
        return null;
    }

    private String rebuildForHeader(ForStmt forStmt, String condition, String update) {
        String init = forStmt.getInitialization().toString().replaceAll("^\\[|\\]$", "");
        return "for (" + init + "; " + condition + "; " + update + ") {";
    }
}
