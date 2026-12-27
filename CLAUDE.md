# DeustoMurder — Engineering Instructions

## Repository Intelligence

This repository uses Graphify as a structural knowledge
graph for code navigation and dependency analysis.

Before complex tasks:

1. Consult graphify-out/GRAPH_REPORT.md when relevant.
2. Use targeted Graphify queries to locate dependencies.
3. Identify affected classes and methods.
4. Verify relationships against the source code.
5. Evaluate the impact of proposed modifications.

Available commands:

- py -m graphify explain "ClassName"
- py -m graphify path "ClassA" "ClassB"
- py -m graphify query "search terms"
- py -m graphify update .

## Token Efficiency

- Never load the entire graph.json into context.
- Avoid redundant repository scans.
- Read source files selectively.
- Avoid unnecessary context duplication.
- Skip Graphify for trivial modifications.
- Refresh the graph after structural changes.

## Engineering Standards

- Follow SOLID, DRY and KISS principles.
- Preserve existing game mechanics.
- Maintain client-server compatibility.
- Respect Swing EDT threading requirements.
- Avoid unnecessary abstractions.
- Minimize memory allocations in rendering loops.
- Preserve existing visual design and animations.
- Avoid unrelated modifications.

## Quality Assurance

- Verify compilation after modifications.
- Run relevant automated tests.
- Check for regressions.
- Never claim unverified improvements.
- Document changes and unresolved issues.
- Never commit or push without authorization.