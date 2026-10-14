# PayLens MVP Requirements (One Page)

## Goal
Build a production-style salary management application for a single HR Manager to manage and analyze base salary data for 10,000 employees across multiple countries.

## Primary User
- HR Manager (single persona, full visibility)

## Problem
Salary operations are currently managed in spreadsheets, making updates, filtering, and cross-country analysis slow and error-prone.

## In Scope (MVP)
1. Employee salary management
- Store employee profile data and current base salary.
- List employees with server-side pagination, filtering, and sorting.
- View employee details.
- Update current base salary (optimistic locking to avoid lost updates).

2. Analytics to answer pay questions (predefined, structured)
- Minimum, maximum, and average salary in a country.
- Average salary for a job title in a country.
- Additional insights: headcount, total payroll, median salary, salary bands, and grouped analytics (country, department, role).

3. Data model and scale assumptions
- 10,000 seeded employees.
- Country, department, role/title, employment status, current base salary, and native currency.
- Deterministic synthetic seed generation for reproducibility.

4. Performance requirements for 10,000 records
- Database-side aggregation queries.
- Server-side pagination/filtering/sorting for list endpoints.
- Relevant indexing and relational constraints.

5. Frontend
- Dashboard, employee directory, compensation update, analytics views.
- Optional assistant page can remain rule-based and deterministic.

## Explicitly Out of Scope (MVP)
- Bonuses, equity, allowances, CTC breakdown.
- Effective-dated salary history and revision timeline.
- Authentication, SSO, and RBAC (single trusted HR user assumption).
- Live FX feeds and external AI integrations.

## Currency Assumption
- Source of truth remains employee native currency.
- For cross-country analytics, backend normalizes to USD using static seeded FX rates.
- Static FX ensures deterministic tests and reproducible demo behavior.

## Quality and Engineering Expectations
- Clean layered backend architecture: Controller -> Service -> Repository -> Domain.
- Meaningful automated tests (unit + repository + integration).
- Clear API contracts and maintainable code.
- Incremental, understandable commit history.

## Acceptance Criteria
- System can run end-to-end with seeded data.
- HR can browse employees and update current base salary safely.
- HR can get required salary insights through predefined analytics in UI.
- Build/test flow is documented and reproducible.

