package com.codeguard.analyzer;

import com.codeguard.model.MethodMetric;
import com.codeguard.util.AstUtils;
import com.codeguard.util.CodeMetrics;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Measures every method and constructor of a file. The result is a report of the most complex methods;
 * it does not create findings, so the 22 rules of the checklist stay as they are.
 */
public class ComplexityAnalyzer {

    /** All methods and constructors, the most complex first (ties by line). */
    public List<MethodMetric> analyze(CompilationUnit unit) {
        List<MethodMetric> metrics = new ArrayList<>();
        for (CallableDeclaration<?> callable : unit.findAll(CallableDeclaration.class)) {
            metrics.add(measure(callable));
        }
        metrics.sort(Comparator.comparingInt(MethodMetric::getCyclomaticComplexity).reversed()
                .thenComparingInt(MethodMetric::getLine));
        return metrics;
    }

    private MethodMetric measure(CallableDeclaration<?> callable) {
        return new MethodMetric(
                displayName(callable),
                AstUtils.line(callable),
                CodeMetrics.cyclomaticComplexity(callable),
                CodeMetrics.countCodeLines(callable),
                CodeMetrics.deepestNesting(callable).depth());
    }

    private String displayName(CallableDeclaration<?> callable) {
        String owner = callable.findAncestor(TypeDeclaration.class).map(TypeDeclaration::getNameAsString).orElse("(anonymous)");
        return owner + "." + callable.getNameAsString();
    }
}
