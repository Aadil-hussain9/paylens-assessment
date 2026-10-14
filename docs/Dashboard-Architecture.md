# Dashboard Architecture

This document explains the architecture and coding conventions used for the Dashboard feature, mapping the frontend logic to the backend controller.

## Purpose
The Dashboard provides users with a high-level overview of the company's metrics (total employees, payroll, average salary, etc.) immediately upon logging in. It's designed to be fast and visually engaging.

## Mapping Frontend to Backend

| Frontend Component/Service | Backend Controller/Service | Endpoint |
| --- | --- | --- |
| `dashboard.component.ts` | `DashboardController.java` | `GET /api/dashboard` |
| `dashboard.service.ts` | `DashboardService.java` | |

## How We Code & Why

### 1. Frontend: `dashboard.service.ts`
**What we code:** We define an Angular service using `HttpClient` to fetch data.
**Why we use this:** Angular's `HttpClient` returns RxJS Observables, which allows our components to easily subscribe to data streams, handle loading states, and automatically unsubscribe when the component is destroyed.

*Example:*
```typescript
@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly apiUrl = `${environment.apiUrl}/dashboard`;

  constructor(private http: HttpClient) {}

  getDashboardData(): Observable<DashboardData> {
    return this.http.get<DashboardData>(this.apiUrl);
  }
}
```

### 2. Frontend: `dashboard.component.ts` (Angular 19)
**What we code:** We use Angular Standalone Components and Signals to manage the state of the dashboard data. 
**Why we use this:** Standalone components reduce boilerplate (no `NgModule`). Signals provide a reactive way to update the UI efficiently without relying on Zone.js for complex change detection.

### 3. Backend: `DashboardController.java`
**What we code:** A standard Spring `@RestController` that maps to `/api/dashboard`. It catches exceptions and returns appropriate `ResponseEntity` objects.
**Why we use this:** To keep the controller layer thin. The controller delegates the actual data gathering to the `DashboardService`.

*Example:*
```java
@GetMapping
public ResponseEntity<?> getDashboardData() {
    try {
        return ResponseEntity.ok(dashboardService.getDashboardData());
    } catch (Exception e) {
        // Handle error gracefully
        return ResponseEntity.internalServerError().body(e.getMessage());
    }
}
```

### 4. Backend: Data Aggregation
**Why we use this:** Instead of returning raw employee rows and making the browser do the math (which would crash the browser for 10,000+ employees), we use optimized SQL `GROUP BY` and `SUM` operations in the database, returning only the final numbers.
