# Employee Directory Architecture

This document explains the architecture and coding conventions for the Employee Directory feature.

## Purpose
The Employee Directory handles displaying, filtering, searching, and paginating thousands of employee records. It also manages viewing specific employee details and updating their compensation.

## Mapping Frontend to Backend

| Frontend Feature | Backend Controller / Action | Endpoint |
| --- | --- | --- |
| `employee-table.component.ts` | `EmployeeController` -> `listEmployees` | `GET /api/employees` |
| `employee-detail.component.ts` | `EmployeeController` -> `getEmployeeById`| `GET /api/employees/{id}` |
| `update-salary-modal.component` | `EmployeeController` -> `updateEmployeeCompensation`| `PATCH /api/employees/{id}/compensation`|
| `employee.service.ts` | `EmployeeService.java` / `CompensationService.java`| |

## How We Code & Why

### 1. Frontend: Data Transformation in `employee.service.ts`
**What we code:** When fetching employees, the frontend maps data from the backend to fit the UI. We also convert frontend 1-indexed pagination to backend 0-indexed pagination.
**Why we use this:** It creates a loose coupling. If the backend changes its data shape (e.g., using `ACTIVE` instead of `Active`, or `firstName` instead of `name`), we handle the translation in the service, keeping our UI components clean and unaware of backend quirks.

*Example:*
```typescript
// Mapping frontend filters to backend enums and 0-indexed pages
let params = new HttpParams()
  .set('page', (query.page - 1).toString())
  .set('pageSize', query.pageSize.toString());

if (query.employmentStatus) {
  let backendStatus = query.employmentStatus === 'Active' ? 'ACTIVE' : 'TERMINATED';
  params = params.set('employmentStatus', backendStatus);
}
```

### 2. Frontend: Debounced Filtering (RxJS)
**What we code:** In `employee-table.component.ts`, we listen to filter changes (like typing a name) and use RxJS `debounceTime`.
**Why we use this:** To prevent sending an HTTP request for every single keystroke. We wait until the user pauses typing for a few hundred milliseconds before querying the backend.

### 3. Backend: `EmployeeController.java` & Server-Side Pagination
**What we code:** We accept pagination (`page`, `pageSize`) and filter params directly in the `@GetMapping`. We use a DTO (`EmployeeSearchCriteria`) to pass these to the service.
**Why we use this:** Server-Side pagination is essential for performance. Instead of sending 10,000 records to the Angular app (which would freeze the browser), PostgreSQL uses `OFFSET` and `LIMIT` to only return the exact 20 rows needed for the current page.

*Example:*
```java
@GetMapping
public PageResponse<EmployeeSummaryResponse> listEmployees(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "25") int pageSize,
        @RequestParam(required = false) String search, /* other filters... */) {
    
    validatePageSize(pageSize);
    EmployeeSearchCriteria criteria = new EmployeeSearchCriteria(page, pageSize, search /*...*/);
    return employeeService.listEmployees(criteria);
}
```

### 4. Backend: Validation
**What we code:** Manual validation (`validatePageSize()`) and Bean Validation (`@Valid` on PATCH requests).
**Why we use this:** To ensure the system cannot be abused (e.g., someone requesting `pageSize = 1000000` to crash the server).
