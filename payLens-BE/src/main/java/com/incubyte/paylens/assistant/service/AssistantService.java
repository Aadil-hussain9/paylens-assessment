package com.incubyte.paylens.assistant.service;

import com.incubyte.paylens.assistant.repository.AssistantAggregateResult;
import com.incubyte.paylens.assistant.repository.AssistantQueryRepository;
import com.incubyte.paylens.assistant.web.dto.AssistantContext;
import com.incubyte.paylens.assistant.web.dto.AssistantQueryRequest;
import com.incubyte.paylens.assistant.web.dto.AssistantResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * "Ask PayLens" — a small, deterministic, <em>rule-based</em> question answering layer
 * over the existing analytics SQL. There is no LLM, embedding or external call.
 *
 * <p>Pipeline: normalise question → extract entities (department, country) → detect
 * intent by keyword → run one aggregate query → render a sentence + context.
 *
 * <p>The vocabulary below mirrors {@code EmployeeSeedRunner} so that every example
 * question shown in the UI resolves to real data. Aliases (e.g. "hr" → "People",
 * "usa" → "United States") map common phrasings to canonical values.
 */
@Service
@Transactional(readOnly = true)
public class AssistantService {

    static final String STATUS_SUCCESS = "success";
    static final String STATUS_UNSUPPORTED = "unsupported";
    static final String REPORTING_CURRENCY = "USD";
    static final String ANALYTICS_LINK = "/analytics";

    /** phrase (lower-case) → canonical department name as stored in {@code employee.department}. */
    static final Map<String, String> DEPARTMENT_ALIASES = aliases(
            "engineering", "Engineering",
            "product", "Product",
            "finance", "Finance",
            "people", "People",
            "hr", "People",
            "human resources", "People",
            "sales", "Sales",
            "operations", "Operations",
            "ops", "Operations",
            "support", "Support",
            "customer support", "Support");

    /** phrase (lower-case) → canonical country name as stored in {@code employee.country}. */
    static final Map<String, String> COUNTRY_ALIASES = aliases(
            "united states", "United States",
            "usa", "United States",
            "us", "United States",
            "america", "United States",
            "united kingdom", "United Kingdom",
            "uk", "United Kingdom",
            "britain", "United Kingdom",
            "india", "India",
            "germany", "Germany",
            "canada", "Canada",
            "australia", "Australia",
            "singapore", "Singapore",
            "japan", "Japan");

    private static final List<String> DESTRUCTIVE_KEYWORDS = List.of("delete", "drop", "update", "remove", "truncate");

    private final AssistantQueryRepository repository;
    private final Clock clock;

    @Autowired
    public AssistantService(AssistantQueryRepository repository) {
        this(repository, Clock.systemUTC());
    }

    /** Test seam: inject a fixed {@link Clock} for deterministic timestamps. */
    AssistantService(AssistantQueryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public AssistantResponse handleQuery(AssistantQueryRequest request) {
        String question = request.question() == null ? "" : request.question().toLowerCase(Locale.ROOT).trim();

        if (question.isEmpty()) {
            return unsupported("Please ask a question about salaries, for example 'What is the average salary in India?'.");
        }
        if (containsAny(question, DESTRUCTIVE_KEYWORDS)) {
            return unsupported("I support compensation analysis, not destructive operations. I cannot modify or delete employee data.");
        }

        String department = resolveEntity(question, DEPARTMENT_ALIASES);
        String country = resolveEntity(question, COUNTRY_ALIASES);

        if (question.contains("highest payroll")) {
            String highestDept = repository.getHighestPayrollDepartment();
            return success("The department with the highest total payroll is " + highestDept + ".",
                    context(0, null, null, "Highest Payroll Department"));
        }

        AssistantAggregateResult agg = repository.getAggregates(department, country);
        String scope = describeScope(department, country);

        if (question.contains("outlier")) {
            long outliers = repository.getOutliersCount(department, country, agg.p75Salary());
            return success("There are %d potential salary outliers%s, earning above the 75th percentile (%s)."
                            .formatted(outliers, scope, money(agg.p75Salary())),
                    context(agg.employeeCount(), department, country, "Salary Outliers (>75th percentile)"));
        }
        if (question.contains("median")) {
            return success("The median salary%s is %s.".formatted(scope, money(agg.medianSalary())),
                    context(agg.employeeCount(), department, country, "Median Salary"));
        }
        if (question.contains("average") || question.contains("mean")) {
            return success("The average salary%s is %s.".formatted(scope, money(agg.averageSalary())),
                    context(agg.employeeCount(), department, country, "Average Salary"));
        }
        if (question.contains("payroll") || question.contains("sum")) {
            return success("The total payroll%s is %s.".formatted(scope, money(agg.totalPayroll())),
                    context(agg.employeeCount(), department, country, "Total Payroll"));
        }
        if (question.contains("how many") || question.contains("count") || question.contains("headcount")) {
            return success("There are %,d employees%s.".formatted(agg.employeeCount(), scope),
                    context(agg.employeeCount(), department, country, "Employee Count"));
        }

        return unsupported("I can help with averages, medians, total payroll, headcount and salary outliers. "
                + "Try rephrasing, e.g. 'What is the average Engineering salary in India?'.");
    }

    // ---------------------------------------------------------------- helpers

    /** Longest-match-first entity resolution so "customer support" wins over "support". */
    static String resolveEntity(String question, Map<String, String> aliases) {
        String best = null;
        int bestLength = -1;
        for (Map.Entry<String, String> entry : aliases.entrySet()) {
            String phrase = entry.getKey();
            if (containsWord(question, phrase) && phrase.length() > bestLength) {
                best = entry.getValue();
                bestLength = phrase.length();
            }
        }
        return best;
    }

    /** Whole-word match so that "us" does not match inside "status" or "bonus". */
    private static boolean containsWord(String text, String phrase) {
        int idx = text.indexOf(phrase);
        while (idx >= 0) {
            boolean startOk = idx == 0 || !Character.isLetterOrDigit(text.charAt(idx - 1));
            int end = idx + phrase.length();
            boolean endOk = end == text.length() || !Character.isLetterOrDigit(text.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            idx = text.indexOf(phrase, idx + 1);
        }
        return false;
    }

    private static boolean containsAny(String text, List<String> keywords) {
        return keywords.stream().anyMatch(k -> containsWord(text, k));
    }

    /** " in Engineering (India)" / " in India" / "" */
    private static String describeScope(String department, String country) {
        if (department != null && country != null) {
            return " in " + department + " (" + country + ")";
        }
        if (department != null) {
            return " in " + department;
        }
        if (country != null) {
            return " in " + country;
        }
        return "";
    }

    private static String money(BigDecimal value) {
        return "$" + String.format(Locale.US, "%,.0f", value == null ? BigDecimal.ZERO : value);
    }

    private AssistantContext context(long employees, String department, String country, String metric) {
        return new AssistantContext(employees, department, country, metric, REPORTING_CURRENCY, Instant.now(clock).toString());
    }

    private static AssistantResponse success(String answer, AssistantContext context) {
        return new AssistantResponse(answer, context, ANALYTICS_LINK, STATUS_SUCCESS, null);
    }

    private static AssistantResponse unsupported(String message) {
        return new AssistantResponse(message, null, null, STATUS_UNSUPPORTED, null);
    }

    private static Map<String, String> aliases(String... kv) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put(kv[i], kv[i + 1]);
        }
        return Map.copyOf(map);
    }
}
