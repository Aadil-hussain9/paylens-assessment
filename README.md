# PayLens - Salary Management Assessment Submission

PayLens is an end-to-end salary management application built for the Incubyte assessment. It supports a single HR Manager persona managing current base salary for 10,000 employees and answering compensation questions through structured analytics.

## Product Scope Alignment
- Base salary only (no bonus/equity/allowances/CTC breakdown).
- Current salary only (no effective-dated salary history in MVP).
- Predefined analytics queries (no mandatory NLQ/LLM dependency).
- Single authorized HR Manager assumption (auth/RBAC explicitly out of scope).

See `docs/Requirements-MVP.md` for the one-page requirements.

## Architecture (High Level)
- Frontend: Angular standalone app (`payLens-FE`)
- Backend: Spring Boot modular monolith (`payLens-BE`)
- Database: PostgreSQL with Flyway migrations

Backend layering follows Controller -> Service -> Repository -> Domain.

## Key Features
1. Employee directory
- Server-side pagination, filtering, sorting
- Employee details view

2. Compensation update
- Update current base salary
- Optimistic locking for concurrent updates

3. Analytics
- Country salary min/max/average
- Average salary by job title in country
- Additional KPIs: payroll totals, median, distribution bands, grouped views

4. Optional assistant screen
- Deterministic rule-based salary Q&A over existing analytics data

## Screenshots (Frontend)
Add your final screenshots here before submission:
- `docs/screenshots/dashboard.png`
- `docs/screenshots/employees.png`
- `docs/screenshots/compensation.png`
- `docs/screenshots/analytics.png`
- `docs/screenshots/ask.png`

You can also embed them directly:

```markdown
![Dashboard](docs/screenshots/dashboard.png)
![Employees](docs/screenshots/employees.png)
![Compensation](docs/screenshots/compensation.png)
![Analytics](docs/screenshots/analytics.png)
![Ask PayLens](docs/screenshots/ask.png)
```

## Local Setup

### 1) Backend
```bash
cd payLens-BE
./gradlew bootRun
```

### 2) Frontend
```bash
cd payLens-FE
npm install
npm start
```

Frontend uses `proxy.conf.json` to route `/api` to backend in local development.

## Build and Test Verification

### Backend compile
```bash
cd payLens-BE
./gradlew compileJava compileTestJava
```

### Backend tests (Docker/Testcontainers)
```bash
cd payLens-BE
./gradlew test
```

If you use Colima, set:
```bash
export DOCKER_HOST="unix://$HOME/.colima/default/docker.sock"
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
export TESTCONTAINERS_RYUK_DISABLED=true
./gradlew test
```

### Frontend build
```bash
cd payLens-FE
npm run build
```

## Important Documents
- `docs/Requirements-MVP.md` - one-page requirements and scope
- `docs/AI-Workflow.md` - AI usage workflow and quality controls
- `payLens-BE/docs/api-contract.md` - backend API contract
- `payLens-BE/docs/architecture-decisions.md` - architecture decision log

## Submission Checklist
- [ ] Requirements document included
- [ ] Build passes (backend + frontend)
- [ ] Tests pass
- [ ] Seed data for 10,000 employees
- [ ] Screenshots added
- [ ] Incremental, meaningful commit history
