package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.ThrowStmt;
import java.util.List;
import java.util.Optional;

/**
 * LOG-02 dead code after a jump statement and LOG-05 methods that never return a value.
 */
class ControlFlowChecker {

    /** Statements after return, throw, break or continue in the same block can never run. */
    void checkStatementsAfterJump(NodeList<Statement> statements, List<Issue> issues) {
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

    /**
     * Simple AST check (the compiler performs the complete check): a method with a return
     * type whose body contains no return or throw statement at all can never return a value.
     */
    void checkMissingReturn(MethodDeclaration method, List<Issue> issues) {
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
}
