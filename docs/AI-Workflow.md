# AI Workflow and Review Notes

## Tools Used
- IDE assistant for scaffolding, refactoring, and test generation.
- Terminal-based verification for compile/build/test loops.

## How AI Was Used Responsibly
1. Generate-first, verify-always
- AI was used to generate drafts of code and tests.
- Every generated change was validated by compilation and test runs.

2. Constraint-driven prompts
- Prompts explicitly included assessment scope constraints (base salary only, no auth, deterministic seed data).
- This reduced off-scope code and unnecessary complexity.

3. Human review checkpoints
- Manual review for domain correctness, SQL logic, and API behavior.
- Manual checks for naming consistency and code readability.

4. Corrections after AI output
- Removed generated/off-scope code paths that introduced regressions.
- Reworked money calculations to avoid floating point semantics in business logic.
- Added deterministic tests around analytics and assistant behavior.

## Example Prompt Patterns
- "Refactor this service to use BigDecimal-safe monetary logic and add unit tests for threshold edges."
- "Write repository tests that assert USD-normalized aggregate output for mixed-currency records."
- "Generate a concise README section aligned to the assessment scope and explicit non-goals."

## Trade-offs
- Kept assistant deterministic and rule-based rather than introducing external LLM integration.
- Prioritized correctness, testability, and clarity over feature breadth.

