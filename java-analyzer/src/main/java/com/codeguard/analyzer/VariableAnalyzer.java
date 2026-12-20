package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.codeguard.util.TypeUtils;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.CastExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.TryStmt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * AST-based checks for variables and data handling:
 * VAR-01/VAR-04 unused variables (one shared check), VAR-03 uninitialized variables
 * (simple straight-line cases) and VAR-06 unsafe explicit casts.
 *
 * VAR-02 (undefined variables), VAR-05 (incorrect types) and implicit narrowing are
 * reported by the Java compiler in {@link CompilerAnalyzer}.
 */
public class VariableAnalyzer {

    /** Runs the variable rules (unused, uninitialized and unsafe cast) on the syntax tree of one file. */
    public List<Issue> analyze(CompilationUnit unit) {
        List<Issue> issues = new ArrayList<>();
        for (VariableDeclarator variable : unit.findAll(VariableDeclarator.class)) {
            if (isLocalVariable(variable)) {
                checkUnusedVariable(variable, issues);
                checkUninitializedVariable(variable, issues);
            }
        }
        for (CastExpr cast : unit.findAll(CastExpr.class)) {
            checkUnsafeCast(cast, issues);
        }
        return issues;
    }

    /** Local variables are declared inside methods; fields are declared directly in a class. */
    private boolean isLocalVariable(VariableDeclarator variable) {
        return variable.getParentNode().orElse(null) instanceof VariableDeclarationExpr;
    }

    // ---------------------------------------------------------------- VAR-01 / VAR-04

    /**
     * VAR-01 "unused variables" and VAR-04 "variable declared but never used" describe the
     * same problem, so one check produces a single finding that covers both requirements.
     */
    private void checkUnusedVariable(VariableDeclarator variable, List<Issue> issues) {
        String name = variable.getNameAsString();
        if (isNormallyUnused(variable, name)) return;
        Optional<Node> scope = AstUtils.enclosingBody(variable);
        if (scope.isEmpty()) return;

        // Every place in the method where this variable's name is used
        List<NameExpr> references = AstUtils.findReferences(scope.get(), variable, name);

        // If any use READS the value, the variable is used. Writes like "x = 7;" or "x++;" do not count.
        for (NameExpr reference : references) {
            if (!AstUtils.isWriteOnly(reference)) {
                return;
            }
        }
        issues.add(unusedVariableIssue(variable, name, references));
    }

    /** For-each variables, try-with-resources variables and "ignored" names are expected to stay unused. */
    private boolean isNormallyUnused(VariableDeclarator variable, String name) {
        Node declarationExpr = variable.getParentNode().get();
        Node holder = declarationExpr.getParentNode().orElse(null);
        return holder instanceof ForEachStmt || holder instanceof TryStmt
                || name.equals("_") || name.startsWith("ignored");
    }

    private Issue unusedVariableIssue(VariableDeclarator variable, String name, List<NameExpr> references) {
        String description = references.isEmpty()
                ? "The local variable '" + name + "' is declared on line " + AstUtils.line(variable)
                        + " but never used."
                : "The local variable '" + name + "' is assigned a value, but that value is never read.";
        String suggestion = "Remove the variable '" + name + "' if it is not needed, or use it where it was intended.";
        String exampleFix = null;
        if (variable.getInitializer().isPresent() && variable.getInitializer().get() instanceof MethodCallExpr) {
            // Removing the variable must keep the method call, because the call may have side effects
            suggestion = "The method call may still be needed, so keep the call and remove only the unused variable.";
            exampleFix = variable.getInitializer().get() + ";";
        }

        return new Issue("VAR-01", "Unused variable '" + name + "'", Issue.LOW, Issue.DEFINITE,
                AstUtils.line(variable), AstUtils.column(variable))
                .alsoCovers("VAR-04")
                .description(description)
                .suggestion(suggestion)
                .exampleFix(exampleFix);
    }

    // ---------------------------------------------------------------- VAR-03

    /**
     * Simple straight-line check for "int number; System.out.println(number);".
     * Statements after the declaration in the same block are inspected in order.
     * The check stops (no finding) as soon as the variable may be assigned, for example
     * inside an if or a loop, because then the compiler's flow analysis is needed.
     */
    private void checkUninitializedVariable(VariableDeclarator variable, List<Issue> issues) {
        if (variable.getInitializer().isPresent()) return; // "int x = 5;" already has a value

        // In the tree, "int x;" is: VariableDeclarator (x) -> VariableDeclarationExpr -> ExpressionStmt -> BlockStmt
        Node declarationExpr = variable.getParentNode().orElse(null);
        Node declarationStatement = declarationExpr == null ? null : declarationExpr.getParentNode().orElse(null);
        if (!(declarationStatement instanceof ExpressionStmt)) return;
        if (!(declarationStatement.getParentNode().orElse(null) instanceof BlockStmt)) return;

        BlockStmt block = (BlockStmt) declarationStatement.getParentNode().get();
        String name = variable.getNameAsString();
        List<Statement> statements = block.getStatements();
        int start = statements.indexOf(declarationStatement);

        // Look at the statements after the declaration, one by one, in the same block
        for (int i = start + 1; i < statements.size(); i++) {
            Statement statement = statements.get(i);
            if (isSimpleAssignmentWithoutRead(statement, variable, name)) return; // "x = 3;" gives it a value: fine
            if (AstUtils.modifiesVariable(statement, name)) return;               // may get a value here: stop

            List<NameExpr> reads = AstUtils.findReferences(statement, variable, name);
            if (!reads.isEmpty()) {
                // The first read happens before any value was assigned
                NameExpr reference = reads.get(0);
                issues.add(new Issue("VAR-03", "Uninitialized variable '" + name + "'", Issue.HIGH, Issue.DEFINITE,
                        AstUtils.line(reference), AstUtils.column(reference))
                        .description("'" + name + "' is declared on line " + AstUtils.line(variable)
                                + " without a value and is read on line " + AstUtils.line(reference)
                                + " before anything is assigned to it.")
                        .suggestion("Give '" + name + "' an initial value when it is declared.")
                        .exampleFix(variable.getType() + " " + name + " = " + defaultValueFor(variable.getType().asString()) + ";"));
                return;
            }
        }
    }

    /** True for "x = 3;": the variable gets a value and its old value is not read (unlike "x = x + 1;"). */
    private boolean isSimpleAssignmentWithoutRead(Statement statement, VariableDeclarator variable, String name) {
        if (!statement.isExpressionStmt()) return false;
        Expression expression = statement.asExpressionStmt().getExpression();
        if (!(expression instanceof AssignExpr)) return false;
        AssignExpr assign = (AssignExpr) expression;
        return assign.getOperator() == AssignExpr.Operator.ASSIGN
                && assign.getTarget().isNameExpr()
                && assign.getTarget().asNameExpr().getNameAsString().equals(name)
                && AstUtils.findReferences(assign.getValue(), variable, name).isEmpty();
    }

    private static String defaultValueFor(String type) {
        switch (type) {
            case "boolean": return "false";
            case "char": return "' '";
            case "double": return "0.0";
            case "float": return "0.0f";
            case "long": return "0L";
            case "int": case "short": case "byte": return "0";
            case "String": return "\"\"";
            default: return "null";
        }
    }

    // ---------------------------------------------------------------- VAR-06

    /**
     * Reports explicit casts that convert a wider numeric type to a narrower one,
     * such as (int) price where price is a double. Safe casts are ignored:
     * widening casts, casts of constants that fit, object casts and explicit rounding.
     */
    private void checkUnsafeCast(CastExpr cast, List<Issue> issues) {
        if (!cast.getType().isPrimitiveType()) return; // object casts such as (String) obj are not checked here

        // Example: (int) price  ->  target = "int", operand = price, source = "double"
        String target = cast.getType().asString();
        Expression operand = AstUtils.unwrap(cast.getExpression());
        String source = TypeUtils.typeOf(operand);

        // Safe cases are skipped
        if (!TypeUtils.isNarrowing(source, target)) return;  // int -> long can never lose data
        if (isConstantThatFits(operand, target)) return;      // (byte) 100 fits into a byte
        boolean smallTarget = target.equals("byte") || target.equals("short") || target.equals("char");
        if (isExplicitRounding(operand) && !smallTarget) return; // (int) Math.round(x) shows rounding is intended

        issues.add(unsafeCastIssue(cast, operand, source, target));
    }

    /** Builds the VAR-06 finding. The explanation depends on what can go wrong with this kind of conversion. */
    private Issue unsafeCastIssue(CastExpr cast, Expression operand, String source, String target) {
        String risk;
        String exampleFix = null;
        if (TypeUtils.isFloatingPoint(source) && TypeUtils.isIntegral(target)) {
            // double -> int: decimals are lost
            risk = "The fractional part is cut off (for example 19.99 becomes 19, not 20), "
                    + "and values outside the " + target + " range (" + TypeUtils.rangeOf(target) + ") overflow.";
            exampleFix = "(" + target + ") Math.round(" + operand + ")  // rounds to the nearest whole number";
        } else if (source.equals("double") && target.equals("float")) {
            // double -> float: fewer digits
            risk = "A float has fewer significant digits than a double, so precision may be lost.";
        } else {
            // long -> int and similar: big values wrap around
            risk = "Values outside the " + target + " range (" + TypeUtils.rangeOf(target)
                    + ") silently overflow and wrap around to a different number.";
            if (source.equals("long") && target.equals("int")) {
                exampleFix = "Math.toIntExact(" + operand + ")  // throws an exception instead of overflowing";
            }
        }

        return new Issue("VAR-06", "Unsafe narrowing conversion (" + source + " to " + target + ")",
                Issue.MEDIUM, Issue.POTENTIAL, AstUtils.line(cast), AstUtils.column(cast))
                .description("The cast " + cast + " converts a " + source + " value to " + target + ". " + risk)
                .suggestion("Make sure the value always fits, round it explicitly, or keep the wider type " + source + ".")
                .exampleFix(exampleFix);
    }

    private boolean isConstantThatFits(Expression operand, String target) {
        if (operand.isCharLiteralExpr()) return true;
        if (!operand.isIntegerLiteralExpr()) return false;
        try {
            long value = operand.asIntegerLiteralExpr().asNumber().longValue();
            switch (target) {
                case "byte": return value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE;
                case "short": return value >= Short.MIN_VALUE && value <= Short.MAX_VALUE;
                case "char": return value >= 0 && value <= Character.MAX_VALUE;
                default: return true;
            }
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** (int) Math.round(x), Math.floor and Math.ceil show that rounding is intended. */
    private boolean isExplicitRounding(Expression operand) {
        if (!operand.isMethodCallExpr()) return false;
        String call = operand.asMethodCallExpr().getNameAsString();
        String scope = operand.asMethodCallExpr().getScope().map(Object::toString).orElse("");
        return scope.equals("Math") && (call.equals("round") || call.equals("floor") || call.equals("ceil"));
    }
}