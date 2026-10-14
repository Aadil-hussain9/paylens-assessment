# Analytics Architecture

This document outlines the architecture for the Analytics Hub, focusing on how complex data visualizations are populated.

## Purpose
The Analytics Hub is a deep-dive reporting page showing salary distributions, compensation ranges (Min, Median, Max), and multi-dimensional aggregates (by country, department, role).

## Mapping Frontend to Backend

| Frontend Component | Backend Endpoint (in `AnalyticsController.java`) |
| --- | --- |
| `compensation-summary.component.ts` | `GET /api/analytics/summary` |
| `salary-distribution.component.ts` | `GET /api/analytics/salary-distribution` |
| `salary-range.component.ts` | `GET /api/analytics/salary-ranges` |
| `country-analysis.component.ts` | `GET /api/analytics/by-country` |
| `department-analysis.component.ts` | `GET /api/analytics/by-department` |

All these components are orchestrated by `analytics.component.ts` and fetch data using `analytics.service.ts`.

## How We Code & Why

### 1. Frontend: Dynamic Updating with Signals
**What we code:** We use Angular Signals in `analytics.component.ts` to store the active filters (e.g., country="USA").
**Why we use this:** When a filter is changed in the UI, the Signal updates, which automatically triggers all the child chart components to refetch their specific data slices. This provides a seamless, app-like experience without full page reloads.

### 2. Frontend: Chart.js Integration
**What we code:** We use `chart.js` and `ng2-charts` to render visual representations of the data (bar charts, pie charts).
**Why we use this:** Visual data is easier to digest than raw tables. We ensure the charts animate smoothly when new data arrives from the backend.

### 3. Backend: Granular Endpoints in `AnalyticsController.java`
**What we code:** Instead of one massive `/api/analytics` endpoint returning everything, we broke it down into granular endpoints (`/summary`, `/salary-distribution`, `/by-country`, etc.).
**Why we use this:** This allows the frontend to load components in parallel. If calculating the salary distribution takes 200ms but country stats take 10ms, the country stats will render instantly while the chart is still loading.

*Example:*
```java
@GetMapping("/by-department")
public List<DepartmentAnalyticsResponse> getByDepartment(
        @RequestParam(required = false) String country,
        @RequestParam(required = false) String department,
        @RequestParam(required = false) String role) {
    return analyticsService.getByDepartment(buildFilter(country, department, role, null));
}
```

### 4. Backend: Advanced PostgreSQL Functions
**What we code:** In the service/repository layer connected to these endpoints, we utilize SQL functions like `PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY salary)` and currency conversion joins.
**Why we use this:** Calculating medians and currency conversions in Java memory on 10,000 rows is slow and consumes massive amounts of RAM. Offloading this math to PostgreSQL ensures high performance.
