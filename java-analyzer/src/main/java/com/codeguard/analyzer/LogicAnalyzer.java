package com.codeguard.analyzer;

import com.codeguard.model.Issue;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayList;
import java.util.List;

/**
 * AST-based checks for logic and programming defects (LOG-01 to LOG-07).
 * Every check handles a clearly defined set of simple cases; findings that depend on
 * runtime values are labeled "Potential". Each group of rules is implemented by its own
 * checker class; this class only walks the syntax tree and hands each node to the right checker.
 */
public class LogicAnalyzer {

    private final ConditionChecker conditions = new ConditionChecker();
    private final ControlFlowChecker controlFlow = new ControlFlowChecker();
    private final EmptyBranchChecker emptyBranches = new EmptyBranchChecker();
    private final InfiniteLoopChecker infiniteLoops = new InfiniteLoopChecker();
    private final ForLoopChecker forLoops = new ForLoopChecker();
    private final DivisionChecker division = new DivisionChecker();

    /** Runs all logic checks on the syntax tree of one file. */
    public List<Issue> analyze(CompilationUnit unit) {
        List<Issue> issues = new ArrayList<>();

        for (IfStmt ifStmt : unit.findAll(IfStmt.class)) {
            conditions.checkCondition(ifStmt.getCondition(), "if", issues);
            conditions.checkConstantIfCondition(ifStmt, issues);
            emptyBranches.checkEmptyBranches(ifStmt, issues);
        }
        for (WhileStmt whileStmt : unit.findAll(WhileStmt.class)) {
            conditions.checkCondition(whileStmt.getCondition(), "while", issues);
            infiniteLoops.checkInfiniteLoop(whileStmt, whileStmt.getCondition(), whileStmt.getBody(), new NodeList<>(), issues);
        }
        for (DoStmt doStmt : unit.findAll(DoStmt.class)) {
            conditions.checkCondition(doStmt.getCondition(), "do-while", issues);
            infiniteLoops.checkInfiniteLoop(doStmt, doStmt.getCondition(), doStmt.getBody(), new NodeList<>(), issues);
        }
        for (ForStmt forStmt : unit.findAll(ForStmt.class)) {
            forStmt.getCompare().ifPresent(compare -> conditions.checkCondition(compare, "for", issues));
            forLoops.checkForLoop(forStmt, issues);
        }
        for (ConditionalExpr ternary : unit.findAll(ConditionalExpr.class)) {
            conditions.checkCondition(ternary.getCondition(), "conditional (?:)", issues);
        }
        analyzeExpressionsAndStatements(unit, issues);
        return issues;
    }

    /** Operators, assignments, statements after a jump and missing returns. */
    private void analyzeExpressionsAndStatements(CompilationUnit unit, List<Issue> issues) {
        for (BinaryExpr binary : unit.findAll(BinaryExpr.class)) {
            conditions.checkSelfComparison(binary, issues);
            conditions.checkStringReferenceComparison(binary, issues);
            division.checkDivisionByZero(binary, binary.getRight(), binary.getOperator() == BinaryExpr.Operator.DIVIDE
                    || binary.getOperator() == BinaryExpr.Operator.REMAINDER, issues);
        }
        for (AssignExpr assign : unit.findAll(AssignExpr.class)) {
            division.checkDivisionByZero(assign, assign.getValue(), assign.getOperator() == AssignExpr.Operator.DIVIDE
                    || assign.getOperator() == AssignExpr.Operator.REMAINDER, issues);
        }
        for (BlockStmt block : unit.findAll(BlockStmt.class)) {
            controlFlow.checkStatementsAfterJump(block.getStatements(), issues);
        }
        for (SwitchEntry entry : unit.findAll(SwitchEntry.class)) {
            controlFlow.checkStatementsAfterJump(entry.getStatements(), issues);
        }
        for (MethodDeclaration method : unit.findAll(MethodDeclaration.class)) {
            controlFlow.checkMissingReturn(method, issues);
        }
    }
}
