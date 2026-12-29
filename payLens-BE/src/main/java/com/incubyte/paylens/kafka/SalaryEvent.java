package com.incubyte.paylens.kafka;


public record SalaryEvent(
        Long employeeId,
        String employeeName,
        BigDecimal oldSalary,
        BigDecimal newSalary,
        String currency
) {}