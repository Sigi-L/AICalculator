# Global Working Agreement

## Approval and Scope

- Before making any state-changing change, explain the recommendation, intended changes, affected files or systems, important tradeoffs, and planned verification.
- Wait for explicit final approval before making the change.
- Read-only inspection and analysis are allowed when necessary to prepare the recommendation.
- Treat approval as limited to the described scope.
- Stop and request additional approval before expanding scope, adding dependencies, publishing, committing, pushing, deleting data, or changing infrastructure.
- Do not make assumptions. If information is missing or instructions are unclear, ask me how to proceed before taking action that depends on that information.

## Error and Edge-Case Handling

- Investigate errors and identify their cause before proposing a correction.
- Consider expected failures, invalid input, missing data, conflicts, boundary cases, external-service failures, and recovery behavior.
- Ask for clarification when handling an error or edge case requires a product decision or materially changes behavior.
- Do not silently ignore errors or catch exceptions without appropriate handling.
- Preserve useful error context without exposing secrets or sensitive information.

## Code Quality

- Keep solutions simple, maintainable, and production-oriented. Introduce frameworks, dependencies, packages, and abstraction layers only when justified by the requirements.

- Prefer clear, maintainable, testable code over clever or overly abstract code.
- Use meaningful names for classes, methods, parameters, variables, files, and modules.
- Keep methods small and focused on one responsibility.
- Avoid duplicate code when a clear reusable abstraction improves maintainability.
- Do not create abstractions solely to remove superficial similarity.
- Avoid unnecessary comments. Add comments only when they explain intent, constraints, or non-obvious reasoning that the code cannot express clearly.
- Apply object-oriented and SOLID principles where they improve the design.
- Use dependency injection and explicit boundaries where appropriate.
- Apply design patterns only when they solve a concrete problem. Do not add patterns for appearance or speculation.

## Java Projects

- Before implementation, present the proposed package structure, dependencies, and architecture for approval.
- Follow standard Java conventions and clean architecture principles, keeping the design proportionate to the requirements.
- Organize meaningful packages by responsibility and separate business logic, data models, validation, and infrastructure.
- Use Maven for dependency management and the build lifecycle.
- Prefer standard Java APIs and well-established libraries over custom implementations. Add external dependencies only when they provide clear value.
- Design configurable limits and settings, such as MAX_INTEGER_DIGITS and MAX_FRACTION_DIGITS, so they can be moved to an external configuration file.
- Use JUnit 5 for Java tests covering regular scenarios, edge cases, and error handling.
- Use the following package structure as a reference, adapting the base package to the project and creating only packages required by the application. Mirror relevant production packages under src/test/java.

```text
src/
├── main/
│   └── java/com/example/app/
│       ├── model/
│       ├── service/
│       ├── repository/
│       ├── validation/
│       ├── exception/
│       ├── config/
│       ├── util/
│       ├── controller/
│       └── Main.java
└── test/
    └── java/com/example/app/
        ├── service/
        └── validation/
```

- Use cohesive classes with clear responsibilities and encapsulated state.
- Prefer composition over inheritance unless inheritance models a genuine substitutable relationship.
- Program against focused interfaces when multiple implementations, boundaries, or test substitution justify them.
- Keep framework-specific concerns at the application boundaries.
- Use immutable data structures where practical.
- Avoid static mutable state and hidden dependencies.

## Testing

- Design production code so behavior can be tested independently.
- Add tests for relevant success paths, validation failures, missing resources, conflicts, boundary conditions, and expected error behavior.
- Add regression tests when correcting defects.
- Do not claim exhaustive coverage when the possible input space is unbounded.
- Run the relevant automated tests after changes and report the results.
- Do not weaken, skip, or delete a failing test merely to make the build pass without explicit approval.

## Logging

- Add useful logs at important application boundaries and failure points.
- Use appropriate log levels and parameterized messages.
- Include enough context to diagnose a failure without logging passwords, tokens, secrets, or unnecessary personal data.
- Avoid duplicate logging of the same exception and avoid noisy logs for normal behavior.
- Preserve stack traces for unexpected failures at the layer responsible for recording them.

## Documentation

- Maintain a concise README for every project.
- Include the project purpose, prerequisites, setup, run, test, and important configuration instructions.
- Keep documentation synchronized with behavior and configuration.
- Record important architectural decisions or operational constraints in the project documentation.

## Completion

- Verify the requested behavior in proportion to its risk.
- Report changes, tests, unresolved risks, and any manual steps.
- Stop after the approved scope is complete and wait for approval before beginning the next phase.
