package com.incubyte.paylens.employee.repository;

import com.incubyte.paylens.employee.domain.Employee;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Spring Data repository for the {@link Employee} aggregate.
 *
 * <p>List queries are built from {@link EmployeeSpecifications} and executed with a
 * {@link org.springframework.data.domain.Pageable} so that filtering, sorting and
 * pagination always happen in the database, never in Java memory.
 */
public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {
}

