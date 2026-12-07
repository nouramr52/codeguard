import { ArrowRight } from 'lucide-react';

const team = [
  { role: 'Student 1', module: 'Syntax and compiler analysis', files: 'CompilerAnalyzer.java, SyntaxAnalyzer.java, DelimiterScanner.java' },
  { role: 'Student 2', module: 'Variable and data analysis', files: 'VariableAnalyzer.java, AstUtils.java, TypeUtils.java' },
  { role: 'Student 3', module: 'Logic and programming analysis', files: 'LogicAnalyzer.java' },
  { role: 'Student 4', module: 'Maintainability, scoring and reporting', files: 'MaintainabilityAnalyzer.java, scoreService.js, ReportView.jsx' },
  { role: 'Student 5', module: 'Frontend, backend and integration', files: 'React components, Express API, analyzerService.js' },
];

const stack = [
  ['Frontend', 'React 18, Vite, Tailwind CSS, Monaco Editor, Recharts, Lucide icons, React Router'],
  ['Backend', 'Node.js, Express (REST API), child_process to run the analyzer'],
  ['Analysis engine', 'Java 17, Java Compiler API (javax.tools), JavaParser with Symbol Solver, Gson, Maven'],
  ['Testing', 'JUnit 5 (analyzer), Jest and Supertest (backend), manual UI test checklist'],
];

function Box({ title, lines }) {
  return (
    <div className="flex-1 rounded-md border border-slate-300 bg-white p-3 text-center">
      <p className="text-sm font-semibold text-slate-900">{title}</p>
      {lines.map((line) => <p key={line} className="text-xs text-slate-500">{line}</p>)}
    </div>
  );
}

function Arrow({ label }) {
  return (
    <div className="flex flex-col items-center justify-center px-1 text-slate-400">
      <ArrowRight size={18} aria-hidden="true" />
      <span className="text-[10px] text-slate-500">{label}</span>
    </div>
  );
}

function Card({ title, children }) {
  return (
    <section className="rounded-lg border border-slate-200 bg-white p-5">
      <h2 className="mb-2 text-base font-semibold text-slate-900">{title}</h2>
      <div className="text-sm leading-relaxed text-slate-700">{children}</div>
    </section>
  );
}

function About() {
  return (
    <main className="mx-auto max-w-5xl space-y-4 px-4 py-6 sm:px-6">
      <div>
        <h1 className="text-xl font-semibold text-slate-900">About CodeGuard</h1>
        <p className="mt-1 text-sm text-slate-600">Automated Java code quality checker - SWE314 course project.</p>
      </div>

      <Card title="Project objective">
        CodeGuard analyzes Java source code automatically and reports programming errors, potential defects and code quality
        problems with their severity, location and a suggested solution. It covers the 22 checklist entries of Task 2 in the
        project specification: syntax and compilation defects, variable and data handling defects, logic and programming
        defects, and code quality and maintainability defects.
      </Card>

      <Card title="Course information">
        <dl className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-1">
          <dt className="text-slate-500">Course</dt><dd>SWE314 - Software Quality Assurance and Evolution</dd>
          <dt className="text-slate-500">Semester</dt><dd>Fall 2026-2027</dd>
          <dt className="text-slate-500">Instructor</dt><dd>Dr. Wafaa Samy</dd>
          <dt className="text-slate-500">Project</dt><dd>Task 2 - Automated Code Quality Checker</dd>
        </dl>
      </Card>

      <Card title="Static analysis approach">
        <p>
          CodeGuard uses <span className="font-medium">static analysis</span>: it examines the source code without running it.
          The analysis is hybrid:
        </p>
        <ul className="mt-2 list-disc space-y-1 pl-5">
          <li><span className="font-medium">Compiler-based analysis</span> - the real Java compiler (Java Compiler API) checks syntax, types and
            program flow, and its error messages are mapped to the checklist rules.</li>
          <li><span className="font-medium">AST-based analysis</span> - JavaParser converts the code into an abstract syntax tree, and
            rule classes walk through the tree to find unused variables, suspicious conditions, infinite loops, duplicate code and
            other problems the compiler accepts.</li>
        </ul>
        <p className="mt-2">When both approaches report the same problem on the same line, only one finding is kept.</p>
      </Card>

      <Card title="Architecture">
        <div className="flex flex-col gap-2 md:flex-row">
          <Box title="React frontend" lines={['Editor, results, report', 'port 5173']} />
          <Arrow label="HTTP / JSON" />
          <Box title="Express REST API" lines={['Validation, score', 'port 5000']} />
          <Arrow label="stdin / stdout" />
          <Box title="Java analysis engine" lines={['Command-line JAR', 'javac + JavaParser']} />
        </div>
        <p className="mt-3">
          The backend starts the analyzer JAR as a child process for each request (without a shell), writes the request as JSON to
          its standard input and reads the JSON result from its standard output. No database and no external services are used.
        </p>
      </Card>

      <Card title="Technology stack">
        <table className="w-full">
          <tbody>
            {stack.map(([layer, tools]) => (
              <tr key={layer} className="border-b border-slate-100 last:border-0">
                <th scope="row" className="w-40 py-1.5 text-left font-medium text-slate-500">{layer}</th>
                <td className="py-1.5">{tools}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      <Card title="Limitations">
        <ul className="list-disc space-y-1 pl-5">
          <li>Only single Java files are analyzed; external libraries are not loaded.</li>
          <li>Rules that need program state (division by zero, infinite loops, loop conditions) handle clearly defined local cases only.</li>
          <li>Defects that depend on user input or runtime data cannot be found by static analysis.</li>
          <li>The quality score is a custom educational metric, not an industry standard.</li>
        </ul>
      </Card>

      <Card title="Project team">
        <p className="mb-3 text-slate-600">Replace the placeholders with the real names and student IDs before submission.</p>
        <table className="w-full">
          <thead className="text-left text-xs uppercase tracking-wide text-slate-500">
            <tr><th className="py-1.5">Member</th><th>Student ID</th><th>Module</th><th className="hidden md:table-cell">Main files</th></tr>
          </thead>
          <tbody>
            {team.map((member) => (
              <tr key={member.role} className="border-t border-slate-100">
                <td className="py-1.5 text-slate-400">[{member.role} name]</td>
                <td className="text-slate-400">[ID]</td>
                <td>{member.module}</td>
                <td className="hidden font-mono text-xs text-slate-500 md:table-cell">{member.files}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      <Card title="Development note">
        This implementation was developed with the help of an AI coding assistant (Claude by Anthropic). The project team is
        responsible for reviewing, testing and being able to explain all of the code. Open-source libraries are listed in the README.
      </Card>
    </main>
  );
}

export default About;
