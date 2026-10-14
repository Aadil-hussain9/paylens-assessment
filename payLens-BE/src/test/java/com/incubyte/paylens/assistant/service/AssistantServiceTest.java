package com.incubyte.paylens.assistant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.incubyte.paylens.assistant.repository.AssistantAggregateResult;
import com.incubyte.paylens.assistant.repository.AssistantQueryRepository;
import com.incubyte.paylens.assistant.web.dto.AssistantQueryRequest;
import com.incubyte.paylens.assistant.web.dto.AssistantResponse;

@ExtendWith(MockitoExtension.class)
class AssistantServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-01-15T10:00:00Z");

    private static final AssistantAggregateResult AGGREGATES = new AssistantAggregateResult(
            120,
            new BigDecimal("12000000.00"),
            new BigDecimal("100000.00"),
            new BigDecimal("95000.00"),
            new BigDecimal("130000.00"));

    @Mock
    private AssistantQueryRepository repository;

    private AssistantService service;

    @BeforeEach
    void setUp() {
        service = new AssistantService(repository, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    // ------------------------------------------------------------ intents

    @Test
    void shouldAnswerAverageSalaryScopedToDepartmentAndCountry() {
        when(repository.getAggregates("Engineering", "India")).thenReturn(AGGREGATES);

        AssistantResponse response = ask("What is the average engineering salary in India?");

        assertThat(response.status()).isEqualTo(AssistantService.STATUS_SUCCESS);
        assertThat(response.answer()).isEqualTo("The average salary in Engineering (India) is $100,000.");
        assertThat(response.relatedAnalyticsLink()).isEqualTo("/analytics");
        assertThat(response.context().department()).isEqualTo("Engineering");
        assertThat(response.context().country()).isEqualTo("India");
        assertThat(response.context().metric()).isEqualTo("Average Salary");
        assertThat(response.context().employeesAnalyzed()).isEqualTo(120);
        assertThat(response.context().reportingCurrency()).isEqualTo("USD");
        assertThat(response.context().timestamp()).isEqualTo(FIXED_NOW.toString());
    }

    @Test
    void shouldAnswerMedianBeforeAverageWhenBothKeywordsPresent() {
        when(repository.getAggregates(isNull(), isNull())).thenReturn(AGGREGATES);

        AssistantResponse response = ask("Give me the median, not the average salary");

        assertThat(response.answer()).isEqualTo("The median salary is $95,000.");
        assertThat(response.context().metric()).isEqualTo("Median Salary");
    }

    @Test
    void shouldAnswerTotalPayrollForDepartmentUsingAlias() {
        when(repository.getAggregates("People", "Canada")).thenReturn(AGGREGATES);

        AssistantResponse response = ask("What is the total payroll for HR in Canada?");

        assertThat(response.answer()).isEqualTo("The total payroll in People (Canada) is $12,000,000.");
        assertThat(response.context().department()).isEqualTo("People");
    }

    @Test
    void shouldAnswerHeadcount() {
        when(repository.getAggregates("Operations", null)).thenReturn(AGGREGATES);

        AssistantResponse response = ask("How many employees are in Operations?");

        assertThat(response.answer()).isEqualTo("There are 120 employees in Operations.");
        assertThat(response.context().metric()).isEqualTo("Employee Count");
    }

    @Test
    void shouldAnswerOutliersUsingP75Threshold() {
        when(repository.getAggregates("Sales", null)).thenReturn(AGGREGATES);
        when(repository.getOutliersCount("Sales", null, new BigDecimal("130000.00"))).thenReturn(7L);

        AssistantResponse response = ask("Are there any salary outliers in Sales?");

        assertThat(response.answer())
                .isEqualTo("There are 7 potential salary outliers in Sales, earning above the 75th percentile ($130,000).");
        assertThat(response.context().metric()).isEqualTo("Salary Outliers (>75th percentile)");
    }

    @Test
    void shouldAnswerHighestPayrollDepartmentWithoutAggregatesQuery() {
        when(repository.getHighestPayrollDepartment()).thenReturn("Engineering");

        AssistantResponse response = ask("Which department has the highest payroll?");

        assertThat(response.answer()).isEqualTo("The department with the highest total payroll is Engineering.");
        verify(repository, never()).getAggregates(any(), any());
    }

    // ------------------------------------------------------------ guard rails

    @ParameterizedTest
    @CsvSource({
            "'Delete all employees in Sales'",
            "'drop table employee'",
            "'Please update John''s salary to 1'",
    })
    void shouldRefuseDestructiveRequestsWithoutTouchingTheDatabase(String question) {
        AssistantResponse response = ask(question);

        assertThat(response.status()).isEqualTo(AssistantService.STATUS_UNSUPPORTED);
        assertThat(response.answer()).contains("not destructive operations");
        verifyNoInteractions(repository);
    }

    @Test
    void shouldReturnUnsupportedForBlankQuestion() {
        AssistantResponse response = ask("   ");

        assertThat(response.status()).isEqualTo(AssistantService.STATUS_UNSUPPORTED);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldReturnUnsupportedWithGuidanceWhenIntentIsUnknown() {
        when(repository.getAggregates(isNull(), isNull())).thenReturn(AGGREGATES);

        AssistantResponse response = ask("Tell me a joke");

        assertThat(response.status()).isEqualTo(AssistantService.STATUS_UNSUPPORTED);
        assertThat(response.answer()).contains("averages, medians, total payroll");
        assertThat(response.context()).isNull();
    }

    // ------------------------------------------------------------ entity resolution

    @ParameterizedTest
    @CsvSource({
            "'average salary in the usa',            United States",
            "'average salary in the US',             United States",
            "'average salary in the uk',             United Kingdom",
            "'average salary in Singapore',          Singapore",
            "'average salary in japan',              Japan",
    })
    void shouldResolveCountryAliasesToCanonicalNames(String question, String expectedCountry) {
        when(repository.getAggregates(isNull(), eq(expectedCountry))).thenReturn(AGGREGATES);

        AssistantResponse response = ask(question);

        assertThat(response.context().country()).isEqualTo(expectedCountry);
    }

    @Test
    void shouldNotMatchCountryAliasInsideAnotherWord() {
        // "status" contains "us" — must not resolve to United States
        when(repository.getAggregates(isNull(), isNull())).thenReturn(AGGREGATES);

        AssistantResponse response = ask("average salary by employment status");

        assertThat(response.context().country()).isNull();
    }

    @Test
    void shouldPreferLongestMatchingDepartmentPhrase() {
        when(repository.getAggregates("Support", null)).thenReturn(AGGREGATES);

        AssistantResponse response = ask("average salary in customer support");

        assertThat(response.context().department()).isEqualTo("Support");
    }

    @Test
    void entityVocabularyShouldMatchSeedData() {
        assertThat(AssistantService.DEPARTMENT_ALIASES.values())
                .containsOnly("Engineering", "Product", "Finance", "People", "Sales", "Operations", "Support");
        assertThat(AssistantService.COUNTRY_ALIASES.values())
                .containsOnly("India", "United States", "United Kingdom", "Germany", "Canada", "Australia", "Singapore", "Japan");
    }

    private AssistantResponse ask(String question) {
        return service.handleQuery(new AssistantQueryRequest(question));
    }
}

