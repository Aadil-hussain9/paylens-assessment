package com.incubyte.paylens.dashboard.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.incubyte.paylens.common.GlobalExceptionHandler;
import com.incubyte.paylens.dashboard.service.DashboardService;
import com.incubyte.paylens.dashboard.web.dto.CompensationInsight;
import com.incubyte.paylens.dashboard.web.dto.CountryPayroll;
import com.incubyte.paylens.dashboard.web.dto.DashboardData;
import com.incubyte.paylens.dashboard.web.dto.DepartmentSalary;
import com.incubyte.paylens.dashboard.web.dto.KpiData;
import com.incubyte.paylens.dashboard.web.dto.SalaryBand;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private DashboardService dashboardService;

    @InjectMocks
    private DashboardController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldExposeDashboardContract() throws Exception {
        DashboardData data = new DashboardData(
                new KpiData(10000, new BigDecimal("850000000.00"), new BigDecimal("85000.00"), 8),
                List.of(new SalaryBand("< $30K", 0, 30000L, 1200)),
                List.of(new CountryPayroll("India", "INR", 1250, new BigDecimal("50000000.00"))),
                List.of(new DepartmentSalary("Engineering", new BigDecimal("40000.00"), new BigDecimal("120000.00"), new BigDecimal("300000.00"), 3000)),
                List.of(new CompensationInsight("general-001", "ok", "ok", "low", "variation")));
        when(dashboardService.getDashboardData()).thenReturn(data);

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.totalEmployees").value(10000))
                .andExpect(jsonPath("$.kpis.totalAnnualPayroll").value(850000000.00))
                .andExpect(jsonPath("$.kpis.countries").value(8))
                .andExpect(jsonPath("$.salaryDistribution[0].label").value("< $30K"))
                .andExpect(jsonPath("$.payrollByCountry[0].country").value("India"))
                .andExpect(jsonPath("$.salaryByDepartment[0].department").value("Engineering"))
                .andExpect(jsonPath("$.insights[0].id").value("general-001"));
    }
}

