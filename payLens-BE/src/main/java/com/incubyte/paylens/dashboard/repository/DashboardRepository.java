package com.incubyte.paylens.dashboard.repository;

import com.incubyte.paylens.dashboard.web.dto.CountryPayroll;
import com.incubyte.paylens.dashboard.web.dto.DepartmentSalary;
import com.incubyte.paylens.dashboard.web.dto.KpiData;
import com.incubyte.paylens.dashboard.web.dto.SalaryBand;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Read-only aggregate queries backing the HR dashboard.
 *
 * <p>Every monetary figure is normalised to USD inside PostgreSQL via
 * {@code employee.current_salary / fx_rate.rate_to_usd} so that totals across
 * INR, JPY, GBP… are comparable. Raw native-currency salaries are never summed.
 */
@Repository
public class DashboardRepository {

    /** Salary expressed in the USD reporting currency. */
    private static final String USD_SALARY = "(e.current_salary / fx.rate_to_usd)";

    private static final String FROM_EMPLOYEE_WITH_FX = """
            FROM employee e
            JOIN fx_rate fx ON fx.currency = e.currency
            """;

    private final JdbcClient jdbcClient;

    public DashboardRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public KpiData getKpis() {
        return jdbcClient.sql("""
                SELECT
                    COUNT(*)                                        AS totalEmployees,
                    COALESCE(SUM(%1$s), 0)::numeric(19,2)           AS totalAnnualPayroll,
                    COALESCE(AVG(%1$s), 0)::numeric(19,2)           AS averageSalary,
                    COUNT(DISTINCT e.country)                       AS countries
                """.formatted(USD_SALARY) + FROM_EMPLOYEE_WITH_FX)
                .query((rs, rowNum) -> new KpiData(
                        rs.getLong("totalEmployees"),
                        rs.getBigDecimal("totalAnnualPayroll"),
                        rs.getBigDecimal("averageSalary"),
                        rs.getLong("countries")
                ))
                .single();
    }

    public List<CountryPayroll> getPayrollByCountry() {
        return jdbcClient.sql("""
                SELECT
                    e.country                                       AS country,
                    e.currency                                      AS countryCode,
                    COUNT(*)                                        AS employeeCount,
                    COALESCE(SUM(%1$s), 0)::numeric(19,2)           AS totalPayroll
                """.formatted(USD_SALARY) + FROM_EMPLOYEE_WITH_FX + """
                GROUP BY e.country, e.currency
                ORDER BY totalPayroll DESC
                """)
                .query((rs, rowNum) -> new CountryPayroll(
                        rs.getString("country"),
                        rs.getString("countryCode"),
                        rs.getLong("employeeCount"),
                        rs.getBigDecimal("totalPayroll")
                ))
                .list();
    }

    public List<DepartmentSalary> getSalaryByDepartment() {
        return jdbcClient.sql("""
                SELECT
                    e.department                                    AS department,
                    COALESCE(MIN(%1$s), 0)::numeric(19,2)           AS minSalary,
                    COALESCE(AVG(%1$s), 0)::numeric(19,2)           AS avgSalary,
                    COALESCE(MAX(%1$s), 0)::numeric(19,2)           AS maxSalary,
                    COUNT(*)                                        AS employeeCount
                """.formatted(USD_SALARY) + FROM_EMPLOYEE_WITH_FX + """
                GROUP BY e.department
                ORDER BY avgSalary DESC
                """)
                .query((rs, rowNum) -> new DepartmentSalary(
                        rs.getString("department"),
                        rs.getBigDecimal("minSalary"),
                        rs.getBigDecimal("avgSalary"),
                        rs.getBigDecimal("maxSalary"),
                        rs.getLong("employeeCount")
                ))
                .list();
    }

    /**
     * Headcount per USD salary band, computed in one pass with conditional aggregation.
     */
    public List<SalaryBand> getSalaryBands() {
        return jdbcClient.sql("""
                SELECT
                    COUNT(CASE WHEN %1$s <  30000                      THEN 1 END) AS b1,
                    COUNT(CASE WHEN %1$s >= 30000  AND %1$s < 50000    THEN 1 END) AS b2,
                    COUNT(CASE WHEN %1$s >= 50000  AND %1$s < 70000    THEN 1 END) AS b3,
                    COUNT(CASE WHEN %1$s >= 70000  AND %1$s < 90000    THEN 1 END) AS b4,
                    COUNT(CASE WHEN %1$s >= 90000  AND %1$s < 120000   THEN 1 END) AS b5,
                    COUNT(CASE WHEN %1$s >= 120000                     THEN 1 END) AS b6
                """.formatted(USD_SALARY) + FROM_EMPLOYEE_WITH_FX)
                .query((rs, rowNum) -> List.of(
                        new SalaryBand("< $30K", 0, 30000L, rs.getLong("b1")),
                        new SalaryBand("$30K-$50K", 30000, 50000L, rs.getLong("b2")),
                        new SalaryBand("$50K-$70K", 50000, 70000L, rs.getLong("b3")),
                        new SalaryBand("$70K-$90K", 70000, 90000L, rs.getLong("b4")),
                        new SalaryBand("$90K-$120K", 90000, 120000L, rs.getLong("b5")),
                        new SalaryBand("$120K+", 120000, null, rs.getLong("b6"))
                ))
                .single();
    }
}
