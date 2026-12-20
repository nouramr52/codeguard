package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.codeguard.util.AstUtils;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import java.util.List;
import java.util.Optional;

/**
 * LOG-03: empty if and else branches and a semicolon directly after an if condition.
 */
class EmptyBranchChecker {

    void checkEmptyBranches(IfStmt ifStmt, List<Issue> issues) {
        Statement thenStmt = ifStmt.getThenStmt();
        String condition = ifStmt.getCondition().toString();

        if (thenStmt.isEmptyStmt()) {
            issues.add(semicolonAfterIfIssue(ifStmt, condition));
        } else if (isEmptyBlock(thenStmt)) {
            issues.add(emptyIfBranchIssue(ifStmt, thenStmt, condition));
        }

        Optional<Statement> elseStmt = ifStmt.getElseStmt();
        if (elseStmt.isPresent() && isEmptyBlock(elseStmt.get())) {
            boolean hasComment = hasComments(elseStmt.get());
            issues.add(new Issue("LOG-03", "Empty else branch", Issue.LOW, hasComment ? Issue.POTENTIAL : Issue.DEFINITE,
                    AstUtils.line(elseStmt.get()), AstUtils.column(elseStmt.get()))
                    .description("The else branch of 'if (" + condition + ")' is empty and has no effect.")
                    .suggestion("Remove the empty else block, or add the missing code for the opposite case."));
        }
    }

    /** if (x > 0);  <- the semicolon ends the if, so the next block always runs */
    private Issue semicolonAfterIfIssue(IfStmt ifStmt, String condition) {
        return new Issue("LOG-03", "Semicolon after if condition", Issue.MEDIUM, Issue.DEFINITE,
                AstUtils.line(ifStmt), AstUtils.column(ifStmt))
                .description("The ';' directly after 'if (" + condition + ")' is an empty statement, "
                        + "so the if does nothing and the following code always runs.")
                .suggestion("Remove the semicolon after the condition.")
                .exampleFix("if (" + condition + ") {\n    // statements that depend on the condition\n}");
    }

    private Issue emptyIfBranchIssue(IfStmt ifStmt, Statement thenStmt, String condition) {
        boolean hasComment = hasComments(thenStmt);
        Issue issue = new Issue("LOG-03", "Empty if branch", hasComment ? Issue.LOW : Issue.MEDIUM,
                hasComment ? Issue.POTENTIAL : Issue.DEFINITE, AstUtils.line(ifStmt), AstUtils.column(ifStmt))
                .endLine(AstUtils.endLine(thenStmt))
                .description("The if branch for 'if (" + condition + ")' is empty"
                        + (hasComment ? " (it only contains a comment)" : "")
                        + ", so the condition is checked but nothing happens when it is true.");
        if (ifStmt.getElseStmt().isPresent()) {
            issue.suggestion("Invert the condition and keep only the else code.")
                    .exampleFix("if (!(" + condition + ")) {\n    // move the else statements here\n}");
        } else {
            issue.suggestion("Implement the intended operation, or remove the unnecessary if statement.");
        }
        return issue;
    }

    private boolean isEmptyBlock(Statement statement) {
        return statement.isBlockStmt() && statement.asBlockStmt().getStatements().isEmpty();
    }

    private boolean hasComments(Statement statement) {
        return !statement.getAllContainedComments().isEmpty() || !statement.getOrphanComments().isEmpty();
    }
}
