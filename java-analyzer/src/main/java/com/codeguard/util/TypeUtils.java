package com.codeguard.util;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.resolution.types.ResolvedType;

import java.util.Map;

/**
 * Finds the type of an expression. It first asks the JavaParser Symbol Solver and,
 * if that fails, falls back to simple rules for literals and local variables.
 */
public final class TypeUtils {

    /** Order of the numeric primitive types from narrowest to widest. */
    private static final Map<String, Integer> NUMERIC_RANK = Map.of(
            "byte", 1, "short", 2, "char", 2, "int", 3, "long", 4, "float", 5, "double", 6);

    private static final Map<String, String> UNBOXED = Map.of(
            "java.lang.Byte", "byte", "java.lang.Short", "short", "java.lang.Character", "char",
            "java.lang.Integer", "int", "java.lang.Long", "long", "java.lang.Float", "float",
            "java.lang.Double", "double", "java.lang.Boolean", "boolean");

    private static final Map<String, String> RANGES = Map.of(
            "byte", "-128 to 127",
            "short", "-32,768 to 32,767",
            "char", "0 to 65,535",
            "int", "-2,147,483,648 to 2,147,483,647",
            "long", "-9.2 x 10^18 to 9.2 x 10^18");

    private TypeUtils() {
    }

    /**
     * Returns a simple type name such as "int", "double" or "java.lang.String",
     * or null when the type cannot be determined.
     */
    public static String typeOf(Expression expression) {
        String type = resolveWithSymbolSolver(expression);
        if (type == null) {
            type = typeFromLiteralOrDeclaration(expression);
        }
        if (type != null && UNBOXED.containsKey(type)) {
            type = UNBOXED.get(type);
        }
        return type;
    }

    private static String resolveWithSymbolSolver(Expression expression) {
        try {
            ResolvedType resolved = expression.calculateResolvedType();
            if (resolved.isPrimitive()) {
                return resolved.asPrimitive().describe();
            }
            if (resolved.isReferenceType()) {
                return resolved.asReferenceType().getQualifiedName();
            }
            return resolved.describe();
        } catch (Exception | StackOverflowError e) {
            // The symbol solver cannot resolve everything (for example unknown classes)
            return null;
        }
    }

    private static String typeFromLiteralOrDeclaration(Expression expression) {
        Expression inner = AstUtils.unwrap(expression);
        if (inner.isIntegerLiteralExpr()) return "int";
        if (inner.isLongLiteralExpr()) return "long";
        if (inner.isCharLiteralExpr()) return "char";
        if (inner.isBooleanLiteralExpr()) return "boolean";
        if (inner.isStringLiteralExpr() || inner.isTextBlockLiteralExpr()) return "java.lang.String";
        if (inner.isDoubleLiteralExpr()) {
            String value = inner.asDoubleLiteralExpr().getValue().toLowerCase();
            return value.endsWith("f") ? "float" : "double";
        }
        if (inner.isNameExpr()) {
            NameExpr name = inner.asNameExpr();
            Node declaration = AstUtils.findLocalDeclaration(name, name.getNameAsString());
            Type declaredType = null;
            if (declaration instanceof VariableDeclarator) {
                declaredType = ((VariableDeclarator) declaration).getType();
            } else if (declaration instanceof Parameter) {
                declaredType = ((Parameter) declaration).getType();
            }
            if (declaredType != null && !declaredType.isVarType()) {
                String typeName = declaredType.asString();
                return typeName.equals("String") ? "java.lang.String" : typeName;
            }
        }
        return null;
    }

    public static boolean isNumericPrimitive(String type) {
        return type != null && NUMERIC_RANK.containsKey(type);
    }

    public static boolean isFloatingPoint(String type) {
        return "double".equals(type) || "float".equals(type);
    }

    public static boolean isIntegral(String type) {
        return isNumericPrimitive(type) && !isFloatingPoint(type);
    }

    /**
     * True when converting from {@code source} to {@code target} is a narrowing primitive
     * conversion (Java Language Specification 5.1.3), for example double to int.
     */
    public static boolean isNarrowing(String source, String target) {
        if (!isNumericPrimitive(source) || !isNumericPrimitive(target) || source.equals(target)) {
            return false;
        }
        // char is unsigned, so converting any other type to char may change the value
        if (target.equals("char")) {
            return true;
        }
        // char (0 to 65,535) does not fit into byte or short
        if (source.equals("char")) {
            return target.equals("byte") || target.equals("short");
        }
        return NUMERIC_RANK.get(target) < NUMERIC_RANK.get(source);
    }

    /** The range of values of a numeric type as text, for example "-2,147,483,648 to 2,147,483,647" for int. */
    public static String rangeOf(String type) {
        return RANGES.getOrDefault(type, "its valid range");
    }
}
