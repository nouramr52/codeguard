package com.codeguard;

import com.codeguard.analyzer.ComplexityAnalyzer;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.MethodMetric;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static com.codeguard.TestSupport.analyze;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** McCabe's cyclomatic complexity, nesting depth, code lines and the report of the most complex methods. */
class ComplexityAnalyzerTest {

    private static List<MethodMetric> measure(String members) {
        CompilationUnit unit = new JavaParser().parse("class Sample {\n" + members + "\n}\n").getResult().orElseThrow();
        return new ComplexityAnalyzer().analyze(unit);
    }

    private static int complexityOf(String body) {
        return measure("void run(int a, int b, boolean c) {\n" + body + "\n}").get(0).getCyclomaticComplexity();
    }

    @Test
    @DisplayName("TC-CPX-01: a method without decisions has complexity 1")
    void straightLine() {
        assertEquals(1, complexityOf("int x = a + b;"));
        assertEquals(1, complexityOf(""));
    }

    @Test
    @DisplayName("TC-CPX-02: if, else-if, loops, conditional expressions and catch clauses each add 1")
    void decisionStatements() {
        assertEquals(2, complexityOf("if (a > 0) { b++; }"));
        assertEquals(3, complexityOf("if (a > 0) { b++; } else if (b > 0) { a++; } else { a--; }"));
        assertEquals(2, complexityOf("for (int i = 0; i < a; i++) { b++; }"));
        assertEquals(2, complexityOf("for (int i : new int[] {1}) { b++; }"));
        assertEquals(2, complexityOf("while (a > 0) { a--; }"));
        assertEquals(2, complexityOf("do { a--; } while (a > 0);"));
        assertEquals(2, complexityOf("int x = c ? a : b;"));
        assertEquals(2, complexityOf("try { a++; } catch (RuntimeException e) { b++; }"));
    }

    @Test
    @DisplayName("TC-CPX-03: each case label adds 1, default adds nothing")
    void switchLabels() {
        assertEquals(4, complexityOf("switch (a) { case 1: b++; break; case 2: b--; break; case 3: break; default: a++; }"));
    }

    @Test
    @DisplayName("TC-CPX-04: each && and || adds 1")
    void booleanOperators() {
        assertEquals(4, complexityOf("if (a > 0 && b > 0 || c) { a++; }"));
        assertEquals(1, complexityOf("boolean x = a > 0 & b > 0;"));
    }

    @Test
    @DisplayName("TC-CPX-05: a lambda counts for the method, a method of an anonymous class is measured on its own")
    void nestedCode() {
        List<MethodMetric> metrics = measure("void run(int a) {\n"
                + "    Runnable r = () -> { if (a > 0) { a++; } };\n"
                + "    Object o = new Object() { public String toString() { if (a > 1) { return \"x\"; } return \"y\"; } };\n"
                + "}");
        MethodMetric run = metrics.stream().filter(m -> m.getName().equals("Sample.run")).findFirst().orElseThrow();
        assertEquals(2, run.getCyclomaticComplexity());
        assertEquals(2, metrics.stream().filter(m -> m.getName().endsWith("toString")).findFirst().orElseThrow().getCyclomaticComplexity());
    }

    @Test
    @DisplayName("TC-CPX-06: nesting depth, code lines, parameters and line are measured")
    void otherMeasures() {
        MethodMetric metric = measure("void run(int a, int b) {\n"
                + "    // a comment\n"
                + "\n"
                + "    if (a > 0) {\n"
                + "        for (int i = 0; i < b; i++) {\n"
                + "            a++;\n"
                + "        }\n"
                + "    }\n"
                + "}").get(0);
        assertEquals("Sample.run", metric.getName());
        assertEquals(2, metric.getLine());
        assertEquals(2, metric.getMaxNesting());

        assertEquals(7, metric.getCodeLines());
    }

    @Test
    @DisplayName("TC-CPX-07: constructors are measured, and the list starts with the most complex method")
    void orderAndConstructors() {
        List<MethodMetric> metrics = measure("Sample() { }\n"
                + "int simple() { return 1; }\n"
                + "int branchy(int a) { if (a > 0) { return 1; } else if (a < 0) { return -1; } return 0; }");
        assertEquals("Sample.branchy", metrics.get(0).getName());
        assertEquals(3, metrics.get(0).getCyclomaticComplexity());
        assertEquals(List.of("Sample.Sample", "Sample.branchy", "Sample.simple"),
                metrics.stream().map(MethodMetric::getName).sorted().collect(Collectors.toList()));
    }

    @Test
    @DisplayName("TC-CPX-08: the rating bands are Low up to 10, Moderate up to 20, High up to 50 and Very high above")
    void ratings() {
        assertEquals("Low", MethodMetric.ratingOf(10));
        assertEquals("Moderate", MethodMetric.ratingOf(11));
        assertEquals("Moderate", MethodMetric.ratingOf(20));
        assertEquals("High", MethodMetric.ratingOf(21));
        assertEquals("High", MethodMetric.ratingOf(50));
        assertEquals("Very high", MethodMetric.ratingOf(51));
    }

    @Test
    @DisplayName("TC-CPX-09: the engine reports the method count and only the 10 most complex methods")
    void engineReport() {
        StringBuilder members = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            members.append("    /** Method ").append(i).append(". @param a value */\n")
                    .append("    public void m").append(i).append("(int a) {\n");
            for (int k = 0; k < i; k++) {
                members.append("        if (a == ").append(k).append(") { a++; }\n");
            }
            members.append("    }\n");
        }
        AnalysisResult result = analyze(TestSupport.inClass(members.toString()));
        assertEquals(12, result.getMethodCount());
        assertEquals(10, result.getMethodMetrics().size());
        assertEquals("Test.m11", result.getMethodMetrics().get(0).getName());
        assertEquals(12, result.getMethodMetrics().get(0).getCyclomaticComplexity());
    }

    @Test
    @DisplayName("TC-CPX-10: without a syntax tree (syntax error) there are no method measures")
    void noMeasuresAfterSyntaxError() {
        AnalysisResult result = analyze(TestSupport.inMethod("        int x = 5"));   // the semicolon is missing
        assertEquals(0, result.getMethodCount());
        assertTrue(result.getMethodMetrics().isEmpty());
    }
}
