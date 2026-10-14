package com.incubyte.paylens.dashboard.service;

import com.incubyte.paylens.dashboard.repository.DashboardRepository;
import com.incubyte.paylens.dashboard.web.dto.CompensationInsight;
import com.incubyte.paylens.dashboard.web.dto.CountryPayroll;
import com.incubyte.paylens.dashboard.web.dto.DashboardData;
import com.incubyte.paylens.dashboard.web.dto.DepartmentSalary;
import com.incubyte.paylens.dashboard.web.dto.KpiData;
import com.incubyte.paylens.dashboard.web.dto.SalaryBand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Assembles the HR dashboard: KPI cards, salary bands, per-country payroll,
 * per-department salary and a handful of rule-based "insights".
 *
 * <p>All aggregation happens in {@link DashboardRepository}; this class only
 * composes the result and derives insights from the already-aggregated numbers.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    /** A department whose average exceeds the org average by this factor is flagged. */
    static final BigDecimal DEPARTMENT_VARIATION_FACTOR = new BigDecimal("1.5");

    /** A country holding more than this share (%) of total payroll is flagged. */
    static final BigDecimal GEOGRAPHY_CONCENTRATION_PERCENT = new BigDecimal("40");

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final DashboardRepository dashboardRepository;

    public DashboardService(DashboardRepository dashboardRepository) {
        this.dashboardRepository = dashboardRepository;
    }

    public DashboardData getDashboardData() {
        KpiData kpis = dashboardRepository.getKpis();
        List<CountryPayroll> payrollByCountry = dashboardRepository.getPayrollByCountry();
        List<DepartmentSalary> salaryByDepartment = dashboardRepository.getSalaryByDepartment();
        List<SalaryBand> salaryDistribution = dashboardRepository.getSalaryBands();

        List<CompensationInsight> insights = generateInsights(kpis, salaryByDepartment, payrollByCountry);

        return new DashboardData(kpis, salaryDistribution, payrollByCountry, salaryByDepartment, insights);
    }

    List<CompensationInsight> generateInsights(KpiData kpis,
                                               List<DepartmentSalary> departmentSalaries,
                                               List<CountryPayroll> countryPayrolls) {
        List<CompensationInsight> insights = new ArrayList<>();

        departmentVariationInsight(kpis, departmentSalaries).ifPresent(insights::add);
        geographyConcentrationInsight(kpis, countryPayrolls).ifPresent(insights::add);

        if (insights.isEmpty()) {
            insights.add(new CompensationInsight(
                    "general-001",
                    "Compensation aligns with expected variance",
                    "No significant anomalies detected in department or geography compensation distributions.",
                    "low",
                    "variation"));
        }
        return insights;
    }

    private Optional<CompensationInsight> departmentVariationInsight(KpiData kpis,
                                                                               List<DepartmentSalary> departmentSalaries) {
        if (kpis.averageSalary() == null || departmentSalaries.isEmpty()) {
            return Optional.empty();
        }
        // Repository orders by avgSalary DESC, so the first row is the highest-paid department.
        DepartmentSalary top = departmentSalaries.get(0);
        BigDecimal threshold = kpis.averageSalary().multiply(DEPARTMENT_VARIATION_FACTOR);
        if (top.avgSalary() == null || top.avgSalary().compareTo(threshold) <= 0) {
            return Optional.empty();
        }
        return Optional.of(new CompensationInsight(
                "variation-001",
                top.department() + " department has significantly higher average salary",
                "%s averages $%,d, which is notably above the company average. This is expected for specialised roles but worth monitoring."
                        .formatted(top.department(), top.avgSalary().setScale(0, RoundingMode.HALF_UP).longValue()),
                "medium",
                "variation"));
    }

    private Optional<CompensationInsight> geographyConcentrationInsight(KpiData kpis,
                                                                                  List<CountryPayroll> countryPayrolls) {
        if (countryPayrolls.isEmpty()
                || kpis.totalAnnualPayroll() == null
                || kpis.totalAnnualPayroll().signum() == 0) {
            return Optional.empty();
        }
        CountryPayroll top = countryPayrolls.get(0);
        BigDecimal share = top.totalPayroll()
                .multiply(ONE_HUNDRED)
                .divide(kpis.totalAnnualPayroll(), 2, RoundingMode.HALF_UP);
        if (share.compareTo(GEOGRAPHY_CONCENTRATION_PERCENT) <= 0) {
            return Optional.empty();
        }
        return Optional.of(new CompensationInsight(
                "geography-001",
                "%s payroll accounts for %s%% of total compensation"
                        .formatted(top.country(), share.setScale(0, RoundingMode.HALF_UP).toPlainString()),
                "%s represents %d of %d employees and a large share of total annual payroll. Monitor concentration risk."
                        .formatted(top.country(), top.employeeCount(), kpis.totalEmployees()),
                "low",
                "geography"));
    }
}
