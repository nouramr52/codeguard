package com.codeguard.analyzer;

import com.codeguard.TestSupport;
import com.codeguard.model.AnalysisResult;
import com.codeguard.model.CompilerDiagnostic;
import com.codeguard.model.Issue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.inMethod;
import static com.codeguard.TestSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the way {@link CompilerAnalyzer} reacts when the Java compiler itself fails or reports
 * an error without a position (Category 1: Syntax and Compilation Defects).
 */
class CompilerFailureTest {

    // ----------------------------------------------------------------- positions

    @Test
    @DisplayName("TC-SYN-COMP-1: a missing compiler position (javac uses -1) becomes the start of the file")
    void missingPositionBecomesFileStart() {
        assertEquals(1, CompilerAnalyzer.positionOrFileStart(-1));
        assertEquals(1, CompilerAnalyzer.positionOrFileStart(0));
        assertEquals(1, CompilerAnalyzer.positionOrFileStart(1));
        assertEquals(42, CompilerAnalyzer.positionOrFileStart(42));
    }

    // ----------------------------------------------------------------- compiler crashes

    @Test
    @DisplayName("TC-SYN-COMP-2: a stack overflow inside the compiler is described as code that is nested too deeply")
    void stackOverflowMessage() {
        CompilerDiagnostic diagnostic = CompilerAnalyzer.failureDiagnostic(new StackOverflowError());
        assertEquals(1, diagnostic.getLine());
        assertEquals(1, diagnostic.getColumn());
        assertTrue(diagnostic.getShortMessage().contains("nested too deeply"), diagnostic.getShortMessage());
        assertFalse(CompilerAnalyzer.isSyntaxError(diagnostic.getCode()));

        // javac wraps the error in an IllegalStateException, so the cause chain must be checked too
        CompilerDiagnostic wrapped = CompilerAnalyzer.failureDiagnostic(new IllegalStateException(new StackOverflowError()));
        assertTrue(wrapped.getShortMessage().contains("nested too deeply"), wrapped.getShortMessage());
    }

    @Test
    @DisplayName("TC-SYN-COMP-3: any other compiler crash names the exception type and says the compiler checks were skipped")
    void otherFailureMessage() {
        CompilerDiagnostic diagnostic = CompilerAnalyzer.failureDiagnostic(new IllegalStateException("boom"));
        assertTrue(diagnostic.getShortMessage().contains("IllegalStateException"), diagnostic.getShortMessage());
        assertTrue(diagnostic.getShortMessage().contains("could not process"), diagnostic.getShortMessage());
        assertFalse(CompilerAnalyzer.isSyntaxError(diagnostic.getCode()));
    }

    @Test
    @DisplayName("TC-SYN-COMP-4: code that makes the compiler throw (a module declaration) gives a finding, not an engine error")
    void moduleDeclarationDoesNotBreakTheEngine() {
        AnalysisResult result = analyze("module m { }\n");
        assertNotEquals("error", result.getStatus(), TestSupport.describe(result));
        List<Issue> found = issues(result, "CMP-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(1, found.get(0).getLine());
        assertFalse(result.getCompilationSuccessful());
    }

    @Test
    @DisplayName("TC-SYN-COMP-5: extremely deep nesting makes the compiler overflow; the compile step reports it as one file-level finding")
    void deepNestingIsReportedByTheCompileStep() {
        String expression = "(".repeat(3000) + "1" + ")".repeat(3000);
        String source = "public class Main {\n    int value = " + expression + ";\n}\n";

        CompilerAnalyzer compiler = new CompilerAnalyzer();
        compiler.compile(source, "Main");
        assertEquals(1, compiler.getErrors().size(), compiler.getErrors().toString());
        assertFalse(compiler.getSyntaxErrors().size() > 0);

        List<Issue> found = compiler.mapSemanticErrors(source.split("\n"), new AnalysisResult());
        assertEquals(1, found.size());
        assertEquals("CMP-01", found.get(0).getRuleId());
        assertEquals(1, found.get(0).getLine());
        assertTrue(found.get(0).getDescription().contains("nested too deeply"), found.get(0).getDescription());
    }
}
