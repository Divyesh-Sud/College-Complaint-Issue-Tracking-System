package com.college.complainttracker.service;

import com.college.complainttracker.model.Department;
import com.college.complainttracker.repository.DepartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public List<Department> findAll() {
        return departmentRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<Department> findActive() {
        return departmentRepository.findByActiveTrueOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Department findById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Department not found."));
    }

    @Transactional(readOnly = true)
    public Department findActiveById(Long id) {
        if (id == null) {
            throw new IllegalStateException("Select a department.");
        }
        return departmentRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new IllegalStateException("Select an available department."));
    }

    public Department create(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Enter a department name.");
        }
        String cleanName = name.trim().replaceAll("\s+", " ");
        if (cleanName.length() > 100) {
            throw new IllegalStateException("Department names must be 100 characters or fewer.");
        }
        if (departmentRepository.existsByNameIgnoreCase(cleanName)) {
            throw new IllegalStateException("That department already exists.");
        }

        Department department = new Department(cleanName);
        department.setActive(true);
        return departmentRepository.save(department);
    }

    public Department setActive(Long id, boolean active) {
        Department department = findById(id);
        department.setActive(active);
        return departmentRepository.save(department);
    }
}
