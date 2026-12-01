package com.college.complainttracker.repository;

import com.college.complainttracker.model.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    List<Department> findAllByOrderByNameAsc();
    List<Department> findByActiveTrueOrderByNameAsc();
    Optional<Department> findByIdAndActiveTrue(Long id);
    boolean existsByNameIgnoreCase(String name);
}
