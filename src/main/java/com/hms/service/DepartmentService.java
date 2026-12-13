package com.hms.service;

import com.hms.dto.DepartmentDto;
import com.hms.entity.Department;
import com.hms.exception.BusinessValidationException;
import com.hms.exception.ResourceNotFoundException;
import com.hms.repository.DepartmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public List<Department> findAll() {
        return departmentRepository.findAllByOrderByNameAsc();
    }

    public Page<Department> searchPaged(String keyword, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : "";
        return departmentRepository.searchPaged(cleanKeyword, PageRequest.of(Math.max(0, page), size));
    }

    public Department findById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with ID: " + id));
    }

    @Transactional
    public Department create(DepartmentDto dto) {
        String cleanName = dto.getName().trim();
        if (departmentRepository.existsByNameIgnoreCase(cleanName)) {
            throw new BusinessValidationException("Department '" + cleanName + "' already exists.");
        }
        Department department = new Department(cleanName, dto.getDescription());
        return departmentRepository.save(department);
    }

    @Transactional
    public Department update(Long id, DepartmentDto dto) {
        Department existing = findById(id);
        String cleanName = dto.getName().trim();
        departmentRepository.findByNameIgnoreCase(cleanName).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new BusinessValidationException("Another department named '" + cleanName + "' already exists.");
            }
        });
        existing.setName(cleanName);
        existing.setDescription(dto.getDescription());
        return departmentRepository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        Department department = findById(id);
        if (!department.getDoctors().isEmpty()) {
            throw new BusinessValidationException("Cannot delete department because doctors are still assigned to it.");
        }
        departmentRepository.delete(department);
    }
}
