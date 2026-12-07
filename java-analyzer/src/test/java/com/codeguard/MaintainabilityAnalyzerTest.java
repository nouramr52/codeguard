package com.codeguard;

import com.codeguard.model.AnalysisResult;
import com.codeguard.model.AnalysisSettings;
import com.codeguard.model.Issue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.codeguard.TestSupport.analyze;
import static com.codeguard.TestSupport.inClass;
import static com.codeguard.TestSupport.inMethod;
import static com.codeguard.TestSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for Category 4: Code Quality and Maintainability Defects (Student 4).
 */
class MaintainabilityAnalyzerTest {

    private static final String REPEATED_BLOCK =
            "        int total = 0;\n"
                    + "        total += input;\n"
                    + "        total *= 2;\n"
                    + "        System.out.println(\"Total: \" + total);\n";

    // ----------------------------------------------------------------- QLT-01

    @Test
    @DisplayName("TC-QLT-01-P1: identical statement sequences in two methods")
    void duplicateBlocks() {
        AnalysisResult result = analyze(inClass(
                "    /** A. @param input v */\n    public void first(int input) {\n" + REPEATED_BLOCK + "    }\n"
                        + "    /** B. @param input v */\n    public void second(int input) {\n" + REPEATED_BLOCK + "    }"));
        List<Issue> found = issues(result, "QLT-01");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(12, found.get(0).getLine());
        assertEquals(5, found.get(0).getRelatedLine());
        assertTrue(found.get(0).getSuggestion().contains("method"));
    }

    @Test
    @DisplayName("TC-QLT-01-N1: a repeated single print statement is trivial and ignored")
    void trivialRepetition() {
        AnalysisResult result = analyze(inMethod("        System.out.println(input);\n        System.out.println(input);\n"
                + "        input++;\n        System.out.println(input);\n        System.out.println(input);"));
        assertTrue(issues(result, "QLT-01").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-01-E1: formatting and comment differences are ignored; threshold is configurable")
    void formattingIgnoredAndThresholdConfigurable() {
        String twice = inClass(
                "    /** A. @param input v */\n    public void first(int input) {\n" + REPEATED_BLOCK + "    }\n"
                        + "    /** B. @param input v */\n    public void second(int input) {\n"
                        + "        int total=0; // start\n        total+=input;\n        total *=2;\n"
                        + "        System.out.println(\"Total: \"+total);\n    }");
        assertEquals(1, issues(analyze(twice), "QLT-01").size());
        AnalysisSettings strict = new AnalysisSettings(3, 30, 5, 5);
        assertTrue(issues(analyze(twice, strict), "QLT-01").isEmpty(), "4 statements are below a minimum of 5");
    }

    // ----------------------------------------------------------------- QLT-02

    @Test
    @DisplayName("TC-QLT-02-P1: public class and public method without Javadoc")
    void missingDocumentation() {
        AnalysisResult result = analyze("public class Test {\n    public int twice(int value) {\n        return value * 2;\n    }\n}\n");
        List<Issue> found = issues(result, "QLT-02");
        assertEquals(2, found.size(), TestSupport.describe(result));
        assertEquals(Issue.LOW, found.get(0).getSeverity());
        assertTrue(found.get(1).getExampleFix().contains("@param value"));
        assertTrue(found.get(1).getExampleFix().contains("@return"));
    }

    @Test
    @DisplayName("TC-QLT-02-N1: documented code, private methods, getters and overrides are not reported")
    void documentedCode() {
        AnalysisResult result = analyze(inClass("    private int size;\n"
                + "    /** Returns the size. @return size */\n    public int computeSize() {\n        return helper();\n    }\n"
                + "    private int helper() {\n        return size;\n    }\n"
                + "    public int getSize() {\n        return size;\n    }\n"
                + "    @Override\n    public String toString() {\n        return \"Test\";\n    }"));
        assertTrue(issues(result, "QLT-02").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-02-E1: Javadoc without a description is insufficient")
    void emptyJavadoc() {
        AnalysisResult result = analyze(inClass("    /**\n     * @param value v\n     */\n"
                + "    public void use(int value) {\n        System.out.println(value);\n    }"));
        List<Issue> found = issues(result, "QLT-02");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("Insufficient documentation", found.get(0).getTitle());
    }

    // ----------------------------------------------------------------- QLT-03

    @Test
    @DisplayName("TC-QLT-03-P1: class, field and method names that break conventions")
    void poorNaming() {
        AnalysisResult result = analyze("/** Info. */\nclass student_information {\n    int StudentAge;\n"
                + "    static final int maxValue = 3;\n    void CALCULATE_TOTAL() {\n    }\n}\n");
        List<Issue> found = issues(result, "QLT-03");
        assertEquals(4, found.size(), TestSupport.describe(result));
        assertEquals("StudentInformation", found.get(0).getExampleFix());
        assertEquals("studentAge", found.get(1).getExampleFix());
        assertEquals("MAX_VALUE", found.get(2).getExampleFix());
        assertEquals("calculateTotal", found.get(3).getExampleFix());
    }

    @Test
    @DisplayName("TC-QLT-03-N1: clean names, loop counters, constructors and overrides are accepted")
    void cleanNaming() {
        AnalysisResult result = analyze(inClass("    private static final int MAX_SIZE = 10;\n    private int itemCount;\n"
                + "    /** Creates it. */\n    public Test() {\n        itemCount = 0;\n    }\n"
                + "    /** Loops. */\n    public void loop() {\n        for (int i = 0; i < MAX_SIZE; i++) {\n"
                + "            for (int j = 0; j < i; j++) {\n                itemCount += j;\n            }\n        }\n    }\n"
                + "    @Override\n    public boolean equals(Object other) {\n        return this == other;\n    }\n"
                + "    @Override\n    public int hashCode() {\n        return itemCount;\n    }"));
        assertTrue(issues(result, "QLT-03").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-03-E1: local variables and parameters must be camelCase")
    void localNaming() {
        AnalysisResult result = analyze(inMethod("        int Total_Value = input;\n        System.out.println(Total_Value);"));
        List<Issue> found = issues(result, "QLT-03");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals("totalValue", found.get(0).getExampleFix());
    }

    // ----------------------------------------------------------------- QLT-04

    @Test
    @DisplayName("TC-QLT-04-P1: four nested if statements exceed the default depth of 3")
    void deepNesting() {
        AnalysisResult result = analyze(inMethod("        if (input > 0) {\n            if (input > 1) {\n"
                + "                if (input > 2) {\n                    if (input > 3) {\n"
                + "                        System.out.println(input);\n                    }\n                }\n            }\n        }"));
        List<Issue> found = issues(result, "QLT-04");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertEquals(8, found.get(0).getLine());
        assertTrue(found.get(0).getDescription().contains("4 levels"));
    }

    @Test
    @DisplayName("TC-QLT-04-N1: else-if chains do not increase the nesting depth")
    void elseIfChain() {
        AnalysisResult result = analyze(inMethod("        if (input == 1) {\n            input++;\n        } else if (input == 2) {\n"
                + "            input++;\n        } else if (input == 3) {\n            input++;\n        } else if (input == 4) {\n"
                + "            input++;\n        } else {\n            input--;\n        }"));
        assertTrue(issues(result, "QLT-04").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-04-E1: loops count as nesting levels and the limit is configurable")
    void loopsCountAndConfigurable() {
        String source = inMethod("        for (int i = 0; i < input; i++) {\n            while (input > i) {\n"
                + "                input--;\n            }\n        }");
        assertTrue(issues(analyze(source), "QLT-04").isEmpty());
        AnalysisSettings strict = new AnalysisSettings(1, 30, 5, 4);
        assertEquals(1, issues(analyze(source, strict), "QLT-04").size());
    }

    // ----------------------------------------------------------------- QLT-05

    @Test
    @DisplayName("TC-QLT-05-P1: method longer than 30 code lines")
    void longMethod() {
        StringBuilder body = new StringBuilder("        int value = input;\n");
        for (int i = 0; i < 30; i++) {
            body.append("        value = value + ").append(i).append(";\n");
        }
        body.append("        System.out.println(value);");
        AnalysisResult result = analyze(inMethod(body.toString()));
        List<Issue> found = issues(result, "QLT-05");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertTrue(found.get(0).getDescription().contains("34 lines"), found.get(0).getDescription());
    }

    @Test
    @DisplayName("TC-QLT-05-N1: blank lines and comment-only lines are not counted")
    void commentsNotCounted() {
        StringBuilder body = new StringBuilder("        int value = input;\n");
        for (int i = 0; i < 20; i++) {
            body.append("        // explanation line ").append(i).append("\n\n");
        }
        body.append("        System.out.println(value);");
        AnalysisResult result = analyze(inMethod(body.toString()));
        assertTrue(issues(result, "QLT-05").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-05-E1: the maximum method length is configurable")
    void configurableLength() {
        String source = inMethod("        int a = input;\n        int b = a + 1;\n        System.out.println(a + b);");
        assertTrue(issues(analyze(source), "QLT-05").isEmpty());
        AnalysisSettings strict = new AnalysisSettings(3, 4, 5, 4);
        List<Issue> found = issues(analyze(source, strict), "QLT-05");
        assertEquals(1, found.size());
        assertTrue(found.get(0).getDescription().contains("5 lines"));
    }

    // ----------------------------------------------------------------- QLT-06

    @Test
    @DisplayName("TC-QLT-06-P1: method with six parameters")
    void tooManyParameters() {
        AnalysisResult result = analyze(inClass("    /** Registers. */\n    public void registerStudent(String name, int age, "
                + "String address, String phone, String email, String department) {\n"
                + "        System.out.println(name + age + address + phone + email + department);\n    }"));
        List<Issue> found = issues(result, "QLT-06");
        assertEquals(1, found.size(), TestSupport.describe(result));
        assertTrue(found.get(0).getDescription().contains("6 parameters"));
    }

    @Test
    @DisplayName("TC-QLT-06-N1: five parameters are within the default limit")
    void fiveParameters() {
        AnalysisResult result = analyze(inClass("    /** Adds. @param a a @param b b @param c c @param d d @param e e @return sum */\n"
                + "    public int add(int a, int b, int c, int d, int e) {\n        return a + b + c + d + e;\n    }"));
        assertTrue(issues(result, "QLT-06").isEmpty(), TestSupport.describe(result));
    }

    @Test
    @DisplayName("TC-QLT-06-E1: constructors are checked and the limit is configurable")
    void constructorsAndConfigurableLimit() {
        String source = inClass("    private final int sum;\n    /** Creates. */\n    public Test(int a, int b, int c) {\n"
                + "        sum = a + b + c;\n    }\n    /** @return sum */\n    public int total() {\n        return sum;\n    }");
        assertTrue(issues(analyze(source), "QLT-06").isEmpty());
        AnalysisSettings strict = new AnalysisSettings(3, 30, 2, 4);
        assertEquals(1, issues(analyze(source, strict), "QLT-06").size());
    }
}
