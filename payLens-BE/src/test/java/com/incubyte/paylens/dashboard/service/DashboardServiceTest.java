package com.incubyte.paylens.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.incubyte.paylens.dashboard.repository.DashboardRepository;
import com.incubyte.paylens.dashboard.web.dto.CompensationInsight;
import com.incubyte.paylens.dashboard.web.dto.CountryPayroll;
import com.incubyte.paylens.dashboard.web.dto.DashboardData;
import com.incubyte.paylens.dashboard.web.dto.DepartmentSalary;
import com.incubyte.paylens.dashboard.web.dto.KpiData;
import com.incubyte.paylens.dashboard.web.dto.SalaryBand;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private DashboardRepository dashboardRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void shouldComposeDashboardFromRepositoryAggregates() {
        KpiData kpis = new KpiData(2, new BigDecimal("300000.00"), new BigDecimal("150000.00"), 2);
        List<SalaryBand> bands = List.of(new SalaryBand("< $30K", 0, 30000L, 0));
        List<CountryPayroll> countries = List.of(new CountryPayroll("India", "INR", 1, new BigDecimal("100000.00")));
        List<DepartmentSalary> departments = List.of(department("Engineering", "150000.00"));

        when(dashboardRepository.getKpis()).thenReturn(kpis);
        when(dashboardRepository.getSalaryBands()).thenReturn(bands);
        when(dashboardRepository.getPayrollByCountry()).thenReturn(countries);
        when(dashboardRepository.getSalaryByDepartment()).thenReturn(departments);

        DashboardData data = dashboardService.getDashboardData();

        assertThat(data.kpis()).isEqualTo(kpis);
        assertThat(data.salaryDistribution()).isEqualTo(bands);
        assertThat(data.payrollByCountry()).isEqualTo(countries);
        assertThat(data.salaryByDepartment()).isEqualTo(departments);
        assertThat(data.insights()).isNotEmpty();
    }

    @Test
    void shouldFlagDepartmentWhoseAverageExceedsOrgAverageByFactor() {
        KpiData kpis = new KpiData(100, new BigDecimal("10000000.00"), new BigDecimal("100000.00"), 3);
        // 160k > 100k * 1.5 → flagged
        List<DepartmentSalary> departments = List.of(department("Engineering", "160000.00"), department("Support", "40000.00"));

        List<CompensationInsight> insights = dashboardService.generateInsights(kpis, departments, List.of());

        assertThat(insights).extracting(CompensationInsight::id).contains("variation-001");
        assertThat(insights).filteredOn(i -> i.id().equals("variation-001"))
                .first()
                .satisfies(i -> {
                    assertThat(i.title()).startsWith("Engineering");
                    assertThat(i.description()).contains("$160,000");
                    assertThat(i.category()).isEqualTo("variation");
                });
    }

    @Test
    void shouldNotFlagDepartmentAtExactlyTheThreshold() {
        KpiData kpis = new KpiData(100, new BigDecimal("10000000.00"), new BigDecimal("100000.00"), 3);
        List<DepartmentSalary> departments = List.of(department("Engineering", "150000.00"));

        List<CompensationInsight> insights = dashboardService.generateInsights(kpis, departments, List.of());

        assertThat(insights).extracting(CompensationInsight::id).doesNotContain("variation-001");
    }

    @Test
    void shouldFlagGeographyConcentrationAboveFortyPercent() {
        KpiData kpis = new KpiData(1000, new BigDecimal("1000000.00"), new BigDecimal("1000.00"), 2);
        List<CountryPayroll> countries = List.of(
                new CountryPayroll("India", "INR", 600, new BigDecimal("450000.00")), // 45 %
                new CountryPayroll("Japan", "JPY", 400, new BigDecimal("550000.00")));

        List<CompensationInsight> insights = dashboardService.generateInsights(kpis, List.of(), countries);

        assertThat(insights).filteredOn(i -> i.id().equals("geography-001"))
                .first()
                .satisfies(i -> {
                    assertThat(i.title()).isEqualTo("India payroll accounts for 45% of total compensation");
                    assertThat(i.description()).contains("600 of 1000 employees");
                    assertThat(i.category()).isEqualTo("geography");
                });
    }

    @Test
    void shouldReturnGeneralInsightWhenNothingIsAnomalous() {
        KpiData kpis = new KpiData(100, new BigDecimal("1000000.00"), new BigDecimal("10000.00"), 4);
        List<DepartmentSalary> departments = List.of(department("Finance", "12000.00"));
        List<CountryPayroll> countries = List.of(new CountryPayroll("Germany", "EUR", 25, new BigDecimal("250000.00")));

        List<CompensationInsight> insights = dashboardService.generateInsights(kpis, departments, countries);

        assertThat(insights).hasSize(1);
        assertThat(insights.get(0).id()).isEqualTo("general-001");
    }

    @Test
    void shouldHandleEmptyOrganisationWithoutDividingByZero() {
        KpiData kpis = new KpiData(0, BigDecimal.ZERO, BigDecimal.ZERO, 0);

        List<CompensationInsight> insights = dashboardService.generateInsights(kpis, List.of(), List.of());

        assertThat(insights).hasSize(1);
        assertThat(insights.get(0).id()).isEqualTo("general-001");
    }

    private static DepartmentSalary department(String name, String avg) {
        return new DepartmentSalary(name, new BigDecimal("1000.00"), new BigDecimal(avg), new BigDecimal("999999.00"), 10);
    }
}

