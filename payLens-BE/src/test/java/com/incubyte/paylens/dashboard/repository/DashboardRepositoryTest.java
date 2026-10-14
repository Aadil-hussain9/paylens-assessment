package com.incubyte.paylens.dashboard.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.incubyte.paylens.dashboard.web.dto.CountryPayroll;
import com.incubyte.paylens.dashboard.web.dto.DepartmentSalary;
import com.incubyte.paylens.dashboard.web.dto.KpiData;
import com.incubyte.paylens.dashboard.web.dto.SalaryBand;
import com.incubyte.paylens.employee.domain.Employee;
import com.incubyte.paylens.employee.domain.EmploymentStatus;
import com.incubyte.paylens.employee.repository.EmployeeRepository;

/**
 * Runs against the Testcontainers PostgreSQL instance so the real {@code fx_rate}
 * seed (Flyway V2) is used. Seeded rates: USD=1.0, INR=83.0, JPY=149.0.
 */
@SpringBootTest
class DashboardRepositoryTest {

    @Autowired
    private DashboardRepository dashboardRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @BeforeEach
    void setUp() {
        employeeRepository.deleteAll();
    }

    @Test
    void kpisShouldBeNormalisedToUsdNotSummedAcrossCurrencies() {
        employeeRepository.save(employee("EMP-1", "United States", "Engineering", "1000.00", "USD"));
        employeeRepository.save(employee("EMP-2", "India", "Engineering", "83000.00", "INR")); // == 1000 USD

        KpiData kpis = dashboardRepository.getKpis();

        assertThat(kpis.totalEmployees()).isEqualTo(2);
        assertThat(kpis.countries()).isEqualTo(2);
        // Naive SUM(current_salary) would give 84,000 — the normalised answer is 2,000.
        assertThat(kpis.totalAnnualPayroll()).isEqualByComparingTo("2000.00");
        assertThat(kpis.averageSalary()).isEqualByComparingTo("1000.00");
    }

    @Test
    void payrollByCountryShouldReportUsdAndBeOrderedByPayrollDesc() {
        employeeRepository.save(employee("EMP-1", "United States", "Sales", "5000.00", "USD"));
        employeeRepository.save(employee("EMP-2", "India", "Sales", "83000.00", "INR")); // 1000 USD

        List<CountryPayroll> payroll = dashboardRepository.getPayrollByCountry();

        assertThat(payroll).extracting(CountryPayroll::country).containsExactly("United States", "India");
        assertThat(payroll.get(0).totalPayroll()).isEqualByComparingTo("5000.00");
        assertThat(payroll.get(1).totalPayroll()).isEqualByComparingTo("1000.00");
        assertThat(payroll.get(1).countryCode()).isEqualTo("INR");
    }

    @Test
    void salaryByDepartmentShouldComputeMinAvgMaxInUsd() {
        employeeRepository.save(employee("EMP-1", "United States", "Finance", "1000.00", "USD"));
        employeeRepository.save(employee("EMP-2", "United States", "Finance", "3000.00", "USD"));

        List<DepartmentSalary> departments = dashboardRepository.getSalaryByDepartment();

        assertThat(departments).hasSize(1);
        DepartmentSalary finance = departments.get(0);
        assertThat(finance.department()).isEqualTo("Finance");
        assertThat(finance.minSalary()).isEqualByComparingTo("1000.00");
        assertThat(finance.avgSalary()).isEqualByComparingTo("2000.00");
        assertThat(finance.maxSalary()).isEqualByComparingTo("3000.00");
        assertThat(finance.employeeCount()).isEqualTo(2);
    }

    @Test
    void salaryBandsShouldBucketOnUsdValue() {
        employeeRepository.save(employee("EMP-1", "United States", "Engineering", "25000.00", "USD"));   // < 30K
        employeeRepository.save(employee("EMP-2", "India", "Engineering", "8300000.00", "INR"));        // 100,000 USD → 90K-120K
        employeeRepository.save(employee("EMP-3", "United States", "Engineering", "130000.00", "USD")); // 120K+

        List<SalaryBand> bands = dashboardRepository.getSalaryBands();

        assertThat(bands).hasSize(6);
        assertThat(bandCount(bands, "< $30K")).isEqualTo(1);
        assertThat(bandCount(bands, "$90K-$120K")).isEqualTo(1);
        assertThat(bandCount(bands, "$120K+")).isEqualTo(1);
        assertThat(bandCount(bands, "$30K-$50K")).isZero();
    }

    @Test
    void shouldReturnZeroKpisForEmptyOrganisation() {
        KpiData kpis = dashboardRepository.getKpis();

        assertThat(kpis.totalEmployees()).isZero();
        assertThat(kpis.totalAnnualPayroll()).isEqualByComparingTo("0");
        assertThat(kpis.averageSalary()).isEqualByComparingTo("0");
    }

    private static long bandCount(List<SalaryBand> bands, String label) {
        return bands.stream().filter(b -> b.label().equals(label)).findFirst().orElseThrow().employeeCount();
    }

    private static Employee employee(String number, String country, String department, String salary, String currency) {
        return new Employee(number, "First", "Last", "Software Engineer", department, country,
                EmploymentStatus.ACTIVE, new BigDecimal(salary), currency);
    }
}

