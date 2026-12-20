package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.stmt.Statement;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * LOG-04: loops that cannot end (constant true condition, or a condition the loop never changes).
 */
class InfiniteLoopChecker {

    /**
     * Two cases are checked:
     * 1. The condition is the constant true and the body has no break, return, throw or System.exit().
     * 2. The condition uses only local variables that the loop never changes.
     */
    private Issue constantTrueLoopIssue(Statement loop, Statement body, String loopName) {
        boolean callsOtherMethods = callsMethodsThatMayThrow(body);
        return new Issue("LOG-04", callsOtherMethods ? "Potential infinite loop" : "Infinite loop",
                callsOtherMethods ? Issue.MEDIUM : Issue.HIGH, callsOtherMethods ? Issue.POTENTIAL : Issue.DEFINITE,
                AstUtils.line(loop), AstUtils.column(loop))
                .endLine(AstUtils.endLine(loop))
                .description("The " + loopName + " loop condition is always true and the loop body contains no break, "
                        + "return, throw or System.exit()."
                        + (callsOtherMethods ? " It can only stop if a called method throws an exception." : ""))
                .suggestion("Add an exit condition, for example a break statement when the work is done.")
                .exampleFix(loopName.equals("for") ? null
                        : "while (true) {\n    // ...\n    if (/* work is finished */) {\n        break;\n    }\n}");
    }

    /** True when the loop may change a variable of its condition, or when that cannot be ruled out. */
    private boolean conditionMayChange(Expression inner, Expression condition, Statement body,
                                       NodeList<Expression> updates, Set<String> variables) {
        for (String variable : variables) {
            Node declaration = findDeclarationFor(inner, variable);
            if (declaration == null) return true;                   // a field may be changed elsewhere
            if (AstUtils.modifiesVariable(body, variable)) return true;
            if (AstUtils.modifiesVariable(condition, variable)) return true;
            for (Expression update : updates) {
                if (AstUtils.modifiesVariable(update, variable)) return true;
            }
            // A method can change the state of an object it receives, but never a primitive local variable
            if (!isPrimitive(declaration) && isPassedToMethod(body, variable)) return true;
        }
        return false;
    }

    void checkInfiniteLoop(Statement loop, Expression condition, Statement body,
                                   NodeList<Expression> updates, List<Issue> issues) {
        if (AstUtils.hasLoopExit(body)) return;
        Expression inner = AstUtils.unwrap(condition);
        String loopName = loop.isForStmt() ? "for" : loop.isDoStmt() ? "do-while" : "while";

        if (inner.isBooleanLiteralExpr() && inner.asBooleanLiteralExpr().getValue()) {
            issues.add(constantTrueLoopIssue(loop, body, loopName));
            return;
        }

        Set<String> variables = conditionVariables(inner);
        if (variables == null || variables.isEmpty()) return;
        if (conditionMayChange(inner, condition, body, updates, variables)) return;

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
}
