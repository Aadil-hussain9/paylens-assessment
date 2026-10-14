# Design Patterns Deep Dive for `payLens-BE`

This guide maps core design patterns to your backend codebase in a simple, practical way.

---

## 1) Creational Patterns

## 1.1 Singleton

- **What it is**: Ensure one shared instance of a class.
- **Used in project?**: **Yes (via Spring container)**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/employee/service/EmployeeService.java`
  - `src/main/java/com/incubyte/paylens/employee/service/CompensationService.java`
  - `src/main/java/com/incubyte/paylens/dashboard/service/DashboardService.java`
  - `src/main/java/com/incubyte/paylens/assistant/service/AssistantService.java`
- **Evidence**:
  - Classes annotated with `@Service` are singleton beans by default in Spring.
- **Why this helps**:
  - Reuses one service instance; lower memory use; consistent shared behavior.
- **Without it**:
  - You could create many service objects unnecessarily and make lifecycle/state management harder.

## 1.2 Builder

- **What it is**: Build complex objects step by step with readable construction.
- **Used in project?**: **Not explicitly**.
- **Current situation**:
  - Many DTO/response objects are created with long constructors, for example in:
    - `src/main/java/com/incubyte/paylens/assistant/service/AssistantService.java`
    - `src/main/java/com/incubyte/paylens/employee/service/EmployeeService.java`
- **Where you could use it**:
  - `AssistantResponse` and `AssistantContext` creation in `AssistantService`.
- **Why you may want it**:
  - Cleaner object creation when there are many optional fields.
- **Without it**:
  - Constructor calls become long and error-prone (field order mistakes, harder readability).

## 1.3 Factory Method

- **What it is**: A method decides which concrete object to create.
- **Used in project?**: **Partially (simple static factory style), not as a full OO factory hierarchy**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/employee/repository/EmployeeSpecifications.java`
  - Methods like `hasSearchText`, `hasCountry`, `hasDepartment`, `hasJobTitle` produce `Specification<Employee>` objects.
- **Why this helps**:
  - Encapsulates query predicate creation in one place.
- **Without it**:
  - Predicate construction logic gets duplicated in service/repository layers.
- **Stronger usage opportunity**:
  - Create row-mapper factory methods in `src/main/java/com/incubyte/paylens/analytics/repository/AnalyticsQueryRepository.java` to reduce repeated mapping lambdas.

## 1.4 Abstract Factory

- **What it is**: Create families of related objects without specifying concrete classes.
- **Used in project?**: **No**.
- **Where it could fit**:
  - A response family factory for analytics/dashboard/assistant responses, especially if API versions grow (`v1`, `v2`) or output channels differ (REST vs export).
- **Without it**:
  - Version-specific object creation spreads across services; harder to evolve APIs consistently.

---

## 2) Structural Patterns

## 2.1 Adapter (Adaptor)

- **What it is**: Convert one interface to another expected by a client/framework.
- **Used in project?**: **Yes**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/config/WebConfig.java`
- **Evidence**:
  - `WebConfig` implements `WebMvcConfigurer` and adapts project CORS config to Spring MVC hooks.
- **Why this helps**:
  - Your custom config plugs cleanly into Spring's expected extension interface.
- **Without it**:
  - CORS setup would be scattered or harder to integrate with framework lifecycle.

## 2.2 Decorator

- **What it is**: Wrap an object to add behavior dynamically without changing original class.
- **Used in project?**: **Not explicitly**.
- **Where it could fit**:
  - Add metrics/audit wrappers around services like `CompensationService` or analytics queries.
- **Without it**:
  - Cross-cutting logic (logging/metrics/audit) leaks into business methods and causes code repetition.

## 2.3 Proxy

- **What it is**: Stand-in object controlling access to a real object.
- **Used in project?**: **Yes (framework-generated)**.
- **Where**:
  - `@Transactional` methods, for example:
    - `src/main/java/com/incubyte/paylens/employee/service/CompensationService.java`
    - `src/main/java/com/incubyte/paylens/employee/service/EmployeeService.java`
- **Evidence**:
  - Spring AOP creates proxies around transactional beans.
- **Why this helps**:
  - Transaction boundaries are applied automatically.
- **Without it**:
  - You would manage transactions manually, increasing bugs and boilerplate.

## 2.4 Facade

- **What it is**: One simplified entry point over multiple subsystems.
- **Used in project?**: **Partially**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/dashboard/service/DashboardService.java` acts like a mini-facade over dashboard repository calls.
- **Why this helps**:
  - Controller/client gets one method (`getDashboardData`) instead of many independent calls.
- **Without it**:
  - Callers coordinate low-level calls and coupling increases.
- **Where to strengthen**:
  - Introduce a dedicated `CompensationAnalyticsFacade` that orchestrates employee, FX, analytics, and assistant-related read models.

---

## 3) Behavioral Patterns

## 3.1 Strategy

- **What it is**: Define interchangeable algorithms/behaviors and select at runtime.
- **Used in project?**: **Yes**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/employee/repository/EmployeeSpecifications.java`
  - Composed in `src/main/java/com/incubyte/paylens/employee/service/EmployeeService.java` (`buildSpecification` + `combine`).
- **Why this helps**:
  - Each filter criterion is a pluggable strategy; you can compose filters dynamically.
- **Without it**:
  - Massive `if/else` query-building in service/repository with duplication and poor testability.

## 3.2 Observer (Observor)

- **What it is**: One-to-many notification when state changes.
- **Used in project?**: **Not explicitly**.
- **Where it should be used**:
  - After salary updates in `src/main/java/com/incubyte/paylens/employee/service/CompensationService.java`.
- **How**:
  - Publish a domain event (for example `CompensationUpdatedEvent`) and consume via listeners for audit logs, notifications, or cache refresh.
- **Without it**:
  - Tight coupling: update flow directly calls every downstream concern, making changes risky.

## 3.3 Chain of Responsibility

- **What it is**: Pass a request through a chain of handlers until one handles it.
- **Used in project?**: **Not explicitly in business code**.
- **Where it should be used**:
  - `src/main/java/com/incubyte/paylens/assistant/service/AssistantService.java` currently has a long keyword-based `if` chain in `handleQuery`.
- **Why it fits**:
  - Each query intent (average, median, outlier, count, etc.) can be its own handler.
- **Without it**:
  - Monolithic method grows over time, difficult to extend and test safely.

## 3.4 Template Method (Template)

- **What it is**: Define algorithm skeleton in base logic and vary specific steps.
- **Used in project?**: **Yes (via Spring template classes and repeated response template)**.
- **Where**:
  - `src/main/java/com/incubyte/paylens/analytics/repository/AnalyticsQueryRepository.java` using `NamedParameterJdbcTemplate` (Spring template-style API).
  - `src/main/java/com/incubyte/paylens/common/GlobalExceptionHandler.java` with common `build(...)` flow reused by different exception handlers.
- **Why this helps**:
  - Shared execution skeleton, consistent error/query handling, lower duplication.
- **Without it**:
  - Repeated boilerplate across handlers/repository methods and inconsistent behavior.

---

## Quick Learning Path (Recommended Order)

1. Start with **Strategy** (`EmployeeSpecifications`) to understand runtime behavior switching.
2. Then **Facade** (`DashboardService`) to see API simplification.
3. Then **Proxy + Singleton** (Spring `@Service`, `@Transactional`) to learn framework-managed patterns.
4. Then refactor `AssistantService` into **Chain of Responsibility** as a practical exercise.
5. Finally add **Observer** after compensation updates for decoupled side effects.

---

## One Practical Refactor Exercise

Pick `AssistantService.handleQuery` and split each intent into classes like:
- `AverageSalaryQueryHandler`
- `MedianSalaryQueryHandler`
- `OutlierQueryHandler`
- `EmployeeCountQueryHandler`
- `FallbackQueryHandler`

That one refactor will teach you:
- Chain of Responsibility
- Open/Closed Principle
- Better unit-testing boundaries

If you want, I can generate this refactor step-by-step in your codebase next.

