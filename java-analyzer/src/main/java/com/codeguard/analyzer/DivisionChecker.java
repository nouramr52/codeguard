package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.codeguard.util.TypeUtils;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.codeguard.analyzer.LogicSupport.isName;
import static com.codeguard.analyzer.LogicSupport.isNumberLiteral;
import static com.codeguard.analyzer.LogicSupport.isZeroLiteral;
import static com.codeguard.analyzer.LogicSupport.collectAndOperands;

/**
 * LOG-07: division or remainder by zero (literal zero, or a variable known to be zero).
 */
class DivisionChecker {

    void checkDivisionByZero(Node operation, Expression denominator, boolean isDivision, List<Issue> issues) {
        if (!isDivision) return;
        Expression divisor = AstUtils.unwrap(denominator);
        String numeratorType = operation instanceof BinaryExpr
                ? TypeUtils.typeOf(((BinaryExpr) operation).getLeft())
                : TypeUtils.typeOf(((AssignExpr) operation).getTarget());
        String divisorType = TypeUtils.typeOf(divisor);
        boolean floating = TypeUtils.isFloatingPoint(numeratorType) || TypeUtils.isFloatingPoint(divisorType);

        // Case 1: the divisor is the literal 0
        if (isZeroLiteral(divisor)) {
            issues.add(divisionIssue(floating, true, "the literal 0", operation, null));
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
            issues.add(divisionIssue(floating, true, "'" + name + "', which is 0 at this point", operation, name));
        } else if (state == ZeroState.MAYBE_ZERO && !floating) {
            issues.add(divisionIssue(false, false,
                    "'" + name + "', which starts at 0 and is only changed conditionally (for example inside a loop)",
                    operation, name));
        }
    }

    private Issue divisionIssue(boolean floating, boolean definite, String divisorText, Node operation,
                                String variableName) {
        int line = AstUtils.line(operation);
        int column = AstUtils.column(operation);
        Statement statement = operation.findAncestor(Statement.class).orElse(null);
        String exampleFix = null;
        if (variableName != null && statement != null) {
            exampleFix = "if (" + variableName + " != 0) {\n    " + statement.toString().replace("\n", "\n    ") + "\n}";
        }
        if (floating) {
            return new Issue("LOG-07", "Floating-point division by zero", Issue.MEDIUM, Issue.DEFINITE, line, column)
                    .description("'" + operation + "' divides by " + divisorText + ". With double or float values this does "
                            + "not throw an exception but produces Infinity or NaN, which silently spreads into later calculations.")
                    .suggestion("Check that the divisor is not zero before dividing and handle the zero case explicitly.")
                    .exampleFix(exampleFix);
        }
        return new Issue("LOG-07", definite ? "Division by zero" : "Possible division by zero",
                definite ? Issue.CRITICAL : Issue.MEDIUM, definite ? Issue.DEFINITE : Issue.POTENTIAL, line, column)
                .description("'" + operation + "' divides by " + divisorText + ". Integer division by zero throws an "
                        + "ArithmeticException and stops the program" + (definite ? "." : " if the value is still 0 here."))
                .suggestion(variableName != null
                        ? "Check that '" + variableName + "' is not 0 before dividing."
                        : "Use a non-zero divisor.")
                .exampleFix(exampleFix);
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
            if (node instanceof MethodDeclaration) break;
            if (guardsDivision(node, child, name)) return true;
            child = node;
            parent = node.getParentNode();
        }
        return false;
    }

    /** True when {@code node} (the parent of {@code child}) only runs the division if the divisor is not zero. */
    private boolean guardsDivision(Node node, Node child, String name) {
        if (node instanceof IfStmt) {
            return ifGuards((IfStmt) node, child, name);
        }
        if (node instanceof ConditionalExpr) {
            return ternaryGuards((ConditionalExpr) node, child, name);
        }
        if (node instanceof BinaryExpr && ((BinaryExpr) node).getOperator() == BinaryExpr.Operator.AND) {
            return child == ((BinaryExpr) node).getRight() && checksNotZero(((BinaryExpr) node).getLeft(), name);
        }
        if (node instanceof WhileStmt) {
            return child == ((WhileStmt) node).getBody() && checksNotZero(((WhileStmt) node).getCondition(), name);
        }
        if (node instanceof BlockStmt) {
            return earlierStatementExits((BlockStmt) node, child, name);
        }
        return false;
    }

    private boolean ifGuards(IfStmt ifStmt, Node child, String name) {
        if (child == ifStmt.getThenStmt() && checksNotZero(ifStmt.getCondition(), name)) return true;
        return ifStmt.getElseStmt().isPresent() && child == ifStmt.getElseStmt().get()
                && checksIsZero(ifStmt.getCondition(), name);
    }

    private boolean ternaryGuards(ConditionalExpr ternary, Node child, String name) {
        if (child == ternary.getThenExpr() && checksNotZero(ternary.getCondition(), name)) return true;
        return child == ternary.getElseExpr() && checksIsZero(ternary.getCondition(), name);
    }

    /** An earlier statement "if (d == 0) { return; }" protects the rest of the block. */
    private boolean earlierStatementExits(BlockStmt block, Node child, String name) {
        for (Statement statement : block.getStatements()) {
            if (statement == child) break;
            if (statement.isIfStmt() && checksIsZero(statement.asIfStmt().getCondition(), name)
                    && alwaysExits(statement.asIfStmt().getThenStmt())) {
                return true;
            }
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
}
