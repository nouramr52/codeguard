// Built-in examples. The Java files live in the shared /examples folder, so the
// same files are used by the user interface, the JUnit tests and the API tests.
// "?raw" tells Vite to import the file content as a string.
import cleanCode from '../../../examples/CleanCode.java?raw';
import safePatterns from '../../../examples/SafePatterns.java?raw';
import missingSemicolon from '../../../examples/SyntaxMissingSemicolon.java?raw';
import missingBrace from '../../../examples/SyntaxMissingBrace.java?raw';
import unclosedString from '../../../examples/SyntaxUnclosedString.java?raw';
import invalidDeclaration from '../../../examples/SyntaxInvalidDeclaration.java?raw';
import variableDefects from '../../../examples/VariableDefects.java?raw';
import logicDefects from '../../../examples/LogicDefects.java?raw';
import maintainabilityIssues from '../../../examples/MaintainabilityIssues.java?raw';
import mixedDefects from '../../../examples/MixedDefects.java?raw';

export const examples = [
  { id: 'clean', group: 'Valid code', label: 'Clean Java code', filename: 'CleanCode.java', code: cleanCode },
  { id: 'safe', group: 'Valid code', label: 'Valid code that resembles defects', filename: 'SafePatterns.java', code: safePatterns },
  { id: 'syn-semicolon', group: 'Syntax errors', label: 'Missing semicolon', filename: 'SyntaxMissingSemicolon.java', code: missingSemicolon },
  { id: 'syn-brace', group: 'Syntax errors', label: 'Missing closing brace', filename: 'SyntaxMissingBrace.java', code: missingBrace },
  { id: 'syn-string', group: 'Syntax errors', label: 'Unclosed string and parenthesis', filename: 'SyntaxUnclosedString.java', code: unclosedString },
  { id: 'syn-declaration', group: 'Syntax errors', label: 'Invalid declarations', filename: 'SyntaxInvalidDeclaration.java', code: invalidDeclaration },
  { id: 'variables', group: 'Defect categories', label: 'Variable and type defects', filename: 'VariableDefects.java', code: variableDefects },
  { id: 'logic', group: 'Defect categories', label: 'Logic errors', filename: 'LogicDefects.java', code: logicDefects },
  { id: 'maintainability', group: 'Defect categories', label: 'Maintainability problems', filename: 'MaintainabilityIssues.java', code: maintainabilityIssues },
  { id: 'mixed', group: 'Defect categories', label: 'Mixed defects (library system)', filename: 'MixedDefects.java', code: mixedDefects },
];
