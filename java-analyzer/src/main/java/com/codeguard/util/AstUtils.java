package com.codeguard.util;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.TypePatternExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.BreakStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.LocalClassDeclarationStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Helper methods for walking the abstract syntax tree (AST).
 * The most important one is {@link #findLocalDeclaration}, which implements
 * Java's scope rules for local variables and parameters.
 */
public final class AstUtils {

    private AstUtils() {
    }

    /** Line where a node starts, or 0 when JavaParser has no position for it. */
    public static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(0);
    }

    /** Column of the first character of the node (1-based). */
    public static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(0);
    }

    /** Last line of the node. */
    public static int endLine(Node node) {
        return node.getEnd().map(position -> position.line).orElse(line(node));
    }

    /**
     * Finds the local variable, parameter or pattern variable that a name refers to.
     * It walks from the usage up through the enclosing blocks, exactly like the
     * compiler looks for a declaration that is visible at that point.
     *
     * <p>Example: in
     * <pre>
     * void pay(int amount) {          // 3. method parameters: "amount" found here
     *     int total = 0;              // 2. block statements before the use: "total" found here
     *     if (amount > 0) {
     *         total = total + amount; // 1. start here and walk up: if -> block -> method
     *     }
     * }
     * </pre>
     * Each step up asks "does this parent declare the name before the child?" The search stops at the
     * method, because names outside it are fields, not local variables.
     *
     * @return the declaring node (VariableDeclarator, Parameter or TypePatternExpr),
     *         or null when the name is a field or cannot be found locally
     */
    public static Node findLocalDeclaration(Node usage, String name) {
        Node child = usage;
        Optional<Node> parentOptional = usage.getParentNode();

        while (parentOptional.isPresent()) {
            Node parent = parentOptional.get();

            Node found = declarationInStatementScope(parent, child, name);
            if (found == null) found = declarationInExpressionScope(parent, child, name);
            if (found != null) return found;
            if (endsLocalScope(parent, name)) return null;

            child = parent;
            parentOptional = parent.getParentNode();
        }
        return null;
    }

    /** Scopes made by blocks, switches, loops and try statements. Returns null when this parent declares nothing. */
    private static Node declarationInStatementScope(Node parent, Node child, String name) {
        if (parent instanceof VariableDeclarationExpr) {
            // int a = 1, b = a;  -> "a" is visible inside the declaration of "b"
            return findInDeclarators(((VariableDeclarationExpr) parent).getVariables(), child, name);
        }
        if (parent instanceof BlockStmt) {
            return findInStatements(((BlockStmt) parent).getStatements(), child, name);
        }
        if (parent instanceof SwitchEntry) {
            return findInStatements(((SwitchEntry) parent).getStatements(), child, name);
        }
        if (parent instanceof SwitchStmt) {
            return findInEarlierSwitchEntries((SwitchStmt) parent, child, name);
        } else if (parent instanceof ForStmt) {
            return findInVariableExpressions(((ForStmt) parent).getInitialization(), name);
        } else if (parent instanceof ForEachStmt) {
            ForEachStmt forEach = (ForEachStmt) parent;
            if (child != forEach.getIterable()) {
                return findInDeclarators(forEach.getVariable().getVariables(), null, name);
            }
        } else if (parent instanceof TryStmt) {
            TryStmt tryStmt = (TryStmt) parent;
            if (child == tryStmt.getTryBlock()) {
                return findInVariableExpressions(tryStmt.getResources(), name);
            }
        }
        return null;
    }

    /** A switch block is one scope: declarations in earlier cases are still visible. */
    private static Node findInEarlierSwitchEntries(SwitchStmt switchStmt, Node child, String name) {
        for (SwitchEntry entry : switchStmt.getEntries()) {
            if (entry == child) break;
            Node found = findInStatements(entry.getStatements(), null, name);
            if (found != null) return found;
        }
        return null;
    }

    /** Scopes made by catch clauses, lambdas, pattern variables and method or constructor parameters. */
    private static Node declarationInExpressionScope(Node parent, Node child, String name) {
        if (parent instanceof CatchClause) {
            return parameterNamed(List.of(((CatchClause) parent).getParameter()), name);
        }
        if (parent instanceof LambdaExpr) {
            return parameterNamed(((LambdaExpr) parent).getParameters(), name);
        }
        if (parent instanceof IfStmt) {
            // if (obj instanceof String text) { ... text ... }
            IfStmt ifStmt = (IfStmt) parent;
            return child == ifStmt.getThenStmt() ? findPatternVariable(ifStmt.getCondition(), name) : null;
        }
        if (parent instanceof BinaryExpr) {
            // obj instanceof String text && text.isEmpty()
            BinaryExpr binary = (BinaryExpr) parent;
            boolean rightOfAnd = binary.getOperator() == BinaryExpr.Operator.AND && child == binary.getRight();
            return rightOfAnd ? findPatternVariable(binary.getLeft(), name) : null;
        }
        if (parent instanceof CallableDeclaration) {
            // Method or constructor parameters are the last local scope
            return parameterNamed(((CallableDeclaration<?>) parent).getParameters(), name);
        }
        return null;
    }

    /** True when the search must stop because the enclosing type or member hides everything outside it. */
    private static boolean endsLocalScope(Node parent, String name) {
        if (parent instanceof CallableDeclaration || parent instanceof InitializerDeclaration) {
            return !isInsideLocalOrAnonymousClass(parent);
        }
        if (parent instanceof TypeDeclaration) {
            // A field with the same name hides the outer local variable
            return declaresField((TypeDeclaration<?>) parent, name)
                    || !(parent.getParentNode().orElse(null) instanceof LocalClassDeclarationStmt);
        }
        return parent instanceof ObjectCreationExpr && anonymousClassDeclaresField((ObjectCreationExpr) parent, name);
    }

    private static boolean anonymousClassDeclaresField(ObjectCreationExpr creation, String name) {
        if (creation.getAnonymousClassBody().isEmpty()) return false;
        for (Node member : creation.getAnonymousClassBody().get()) {
            if (member instanceof FieldDeclaration
                    && findInDeclarators(((FieldDeclaration) member).getVariables(), null, name) != null) {
                return true;
            }
        }
        return false;
    }

    private static Node findInVariableExpressions(List<Expression> expressions, String name) {
        for (Expression expression : expressions) {
            if (expression instanceof VariableDeclarationExpr) {
                Node found = findInDeclarators(((VariableDeclarationExpr) expression).getVariables(), null, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static Node parameterNamed(List<Parameter> parameters, String name) {
        for (Parameter parameter : parameters) {
            if (parameter.getNameAsString().equals(name)) return parameter;
        }
        return null;
    }

    private static Node findInDeclarators(NodeList<VariableDeclarator> declarators, Node stopAt, String name) {
        for (VariableDeclarator declarator : declarators) {
            if (declarator == stopAt) break;
            if (declarator.getNameAsString().equals(name)) return declarator;
        }
        return null;
    }

    /** Looks for a declaration in the statements that come before {@code stopAt}. The last one wins. */
    private static Node findInStatements(NodeList<Statement> statements, Node stopAt, String name) {
        Node found = null;
        for (Statement statement : statements) {
            if (statement == stopAt) break;
            if (statement instanceof ExpressionStmt
                    && ((ExpressionStmt) statement).getExpression() instanceof VariableDeclarationExpr) {
                VariableDeclarationExpr declaration =
                        (VariableDeclarationExpr) ((ExpressionStmt) statement).getExpression();
                Node match = findInDeclarators(declaration.getVariables(), null, name);
                if (match != null) found = match;
            }
        }
        return found;
    }

    private static Node findPatternVariable(Expression condition, String name) {
        for (TypePatternExpr pattern : condition.findAll(TypePatternExpr.class)) {
            if (pattern.getNameAsString().equals(name)) return pattern;
        }
        return null;
    }

    private static boolean declaresField(TypeDeclaration<?> type, String name) {
        for (FieldDeclaration field : type.getFields()) {
            if (findInDeclarators(field.getVariables(), null, name) != null) return true;
        }
        return false;
    }

    private static boolean isInsideLocalOrAnonymousClass(Node node) {
        Node parent = node.getParentNode().orElse(null);
        if (parent instanceof ObjectCreationExpr) return true;
        return parent instanceof TypeDeclaration
                && parent.getParentNode().orElse(null) instanceof LocalClassDeclarationStmt;
    }

    /**
     * All name expressions inside {@code scope} that refer to the given declaration. Two variables can have
     * the same name in different blocks, so each use is checked with findLocalDeclaration.
     */
    public static List<NameExpr> findReferences(Node scope, Node declaration, String name) {
        List<NameExpr> references = new ArrayList<>();
        for (NameExpr nameExpr : scope.findAll(NameExpr.class)) {
            if (nameExpr.getNameAsString().equals(name)
                    && findLocalDeclaration(nameExpr, name) == declaration) {
                references.add(nameExpr);
            }
        }
        return references;
    }

    /**
     * True when the name is only written, for example {@code x = 5;}, {@code x++;} or {@code x += 2;}.
     * Such a statement changes the variable but never uses its value for anything else.
     */
    public static boolean isWriteOnly(NameExpr nameExpr) {
        Node parent = nameExpr.getParentNode().orElse(null);
        if (parent instanceof AssignExpr && ((AssignExpr) parent).getTarget() == nameExpr) {
            AssignExpr assign = (AssignExpr) parent;
            return assign.getOperator() == AssignExpr.Operator.ASSIGN
                    || assign.getParentNode().orElse(null) instanceof ExpressionStmt;
        }
        if (parent instanceof UnaryExpr && isIncrementOrDecrement((UnaryExpr) parent)) {
            return parent.getParentNode().orElse(null) instanceof ExpressionStmt;
        }
        return false;
    }

    /** True when the expression changes the variable (assignment, ++ or --). */
    public static boolean isModification(NameExpr nameExpr) {
        Node parent = nameExpr.getParentNode().orElse(null);
        if (parent instanceof AssignExpr) {
            return ((AssignExpr) parent).getTarget() == nameExpr;
        }
        return parent instanceof UnaryExpr && isIncrementOrDecrement((UnaryExpr) parent);
    }

    /** True for ++ and -- in prefix or postfix form. */
    public static boolean isIncrementOrDecrement(UnaryExpr unary) {
        UnaryExpr.Operator operator = unary.getOperator();
        return operator == UnaryExpr.Operator.PREFIX_INCREMENT
                || operator == UnaryExpr.Operator.POSTFIX_INCREMENT
                || operator == UnaryExpr.Operator.PREFIX_DECREMENT
                || operator == UnaryExpr.Operator.POSTFIX_DECREMENT;
    }

    /** True if any variable with this name is assigned, incremented or decremented inside the node. */
    public static boolean modifiesVariable(Node node, String name) {
        for (NameExpr nameExpr : node.findAll(NameExpr.class)) {
            if (nameExpr.getNameAsString().equals(name) && isModification(nameExpr)) return true;
        }
        // Changes through an array element: values[0] = 5;
        for (AssignExpr assign : node.findAll(AssignExpr.class)) {
            if (!(assign.getTarget() instanceof NameExpr) && containsName(assign.getTarget(), name)) return true;
        }
        return false;
    }

    /** True when the node contains a use of the given name. */
    public static boolean containsName(Node node, String name) {
        if (node instanceof NameExpr && ((NameExpr) node).getNameAsString().equals(name)) return true;
        for (NameExpr nameExpr : node.findAll(NameExpr.class)) {
            if (nameExpr.getNameAsString().equals(name)) return true;
        }
        return false;
    }

    /** The method, constructor or initializer that contains the node. */
    public static Optional<Node> enclosingBody(Node node) {
        Optional<Node> current = node.getParentNode();
        while (current.isPresent()) {
            Node candidate = current.get();
            if (candidate instanceof CallableDeclaration || candidate instanceof InitializerDeclaration) {
                return Optional.of(candidate);
            }
            current = candidate.getParentNode();
        }
        return Optional.empty();
    }

    /**
     * Checks whether a loop body contains a statement that can leave the loop:
     * a break that belongs to this loop, a labeled break, return, throw or System.exit().
     */
    public static boolean hasLoopExit(Statement loopBody) {
        for (BreakStmt breakStmt : loopBody.findAll(BreakStmt.class)) {
            if (breakStmt.getLabel().isPresent() || !isInsideNestedLoopOrSwitch(breakStmt, loopBody)) {
                return true;
            }
        }
        for (ReturnStmt returnStmt : loopBody.findAll(ReturnStmt.class)) {
            if (!isInsideLambdaOrClass(returnStmt, loopBody)) return true;
        }
        if (!loopBody.findAll(ThrowStmt.class).isEmpty()) return true;
        for (MethodCallExpr call : loopBody.findAll(MethodCallExpr.class)) {
            if (call.toString().startsWith("System.exit")) return true;
        }
        return false;
    }

    /** True if the break belongs to a loop or switch that is nested inside the analyzed loop body. */
    private static boolean isInsideNestedLoopOrSwitch(Node node, Node loopBody) {
        Optional<Node> current = node.getParentNode();
        while (current.isPresent() && current.get() != loopBody) {
            Node candidate = current.get();
            if (candidate instanceof WhileStmt || candidate instanceof DoStmt || candidate instanceof ForStmt
                    || candidate instanceof ForEachStmt || candidate instanceof SwitchStmt
                    || candidate instanceof com.github.javaparser.ast.expr.SwitchExpr) {
                return true;
            }
            current = candidate.getParentNode();
        }
        return false;
    }

    private static boolean isInsideLambdaOrClass(Node node, Node stopAt) {
        Optional<Node> current = node.getParentNode();
        while (current.isPresent() && current.get() != stopAt) {
            Node candidate = current.get();
            if (candidate instanceof LambdaExpr || candidate instanceof TypeDeclaration
                    || candidate instanceof ObjectCreationExpr) {
                return true;
            }
            current = candidate.getParentNode();
        }
        return false;
    }

    /** True for the statements that always transfer control: return, throw, break and continue. */
    public static boolean isJumpStatement(Statement statement) {
        return statement.isReturnStmt() || statement.isThrowStmt()
                || statement.isBreakStmt() || statement.isContinueStmt();
    }

    /** Removes surrounding parentheses: ((x)) becomes x. */
    public static Expression unwrap(Expression expression) {
        Expression current = expression;
        while (current.isEnclosedExpr()) {
            current = current.asEnclosedExpr().getInner();
        }
        return current;
    }
}