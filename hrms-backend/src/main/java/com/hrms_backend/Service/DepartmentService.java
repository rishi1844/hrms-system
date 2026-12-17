package com.hrms_backend.Service;

import com.hrms_backend.DTO.DepartmentReq;
import com.hrms_backend.DTO.DepartmentRes;
import com.hrms_backend.Entity.Department;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.DepartmentRepo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class DepartmentService {

    private final DepartmentRepo departmentRepo;

    public DepartmentService(DepartmentRepo departmentRepo) {
        this.departmentRepo = departmentRepo;
    }

    // 1. Create Department
    public DepartmentRes createDepartment(DepartmentReq departmentReq) {

        String name = departmentReq.getName().trim();

        if (departmentRepo.existsByNameIgnoreCase(name)) {
            throw new ResourceConflictException(
                    "Department already exists"
            );
        }

        Department department = new Department();

        department.setName(name);
        department.setDescription(departmentReq.getDescription());
        department.setEnabled(true);

        Department savedDepartment = departmentRepo.save(department);

        return convertToResponse(savedDepartment);
    }

    // 2. Get All Departments with Pagination
    public Page<DepartmentRes> getDepartments(Pageable pageable) {

        Page<Department> departments = departmentRepo.findAll(pageable);

        return departments.map(this::convertToResponse);
    }

    // 3. Search Departments by Name
    public Page<DepartmentRes> getDepartmentsByName(
            String name,
            Pageable pageable
    ) {

        Page<Department> departments =
                departmentRepo.findByNameContainingIgnoreCase(
                        name.trim(),
                        pageable
                );

        return departments.map(this::convertToResponse);
    }

    // 4. Get Department By ID
    public DepartmentRes getDepartmentById(Long id) {

        Department department = departmentRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Department not found with ID: " + id
                        )
                );

        return convertToResponse(department);
    }

    // 5. Update Department
    public DepartmentRes updateDepartment(
            Long id,
            DepartmentReq departmentReq
    ) {

        Department department = departmentRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Department not found with ID: " + id
                        )
                );

        String name = departmentReq.getName().trim();

        if (departmentRepo.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResourceConflictException(
                    "Another department already has this name"
            );
        }

        department.setName(name);
        department.setDescription(departmentReq.getDescription());

        Department updatedDepartment = departmentRepo.save(department);

        return convertToResponse(updatedDepartment);
    }

    // 6. Deactivate Department
    public DepartmentRes deactivateDepartment(Long id) {

        Department department = departmentRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Department not found with ID: " + id
                        )
                );

        if (Boolean.FALSE.equals(department.getEnabled())) {
            throw new ResourceConflictException(
                    "Department is already deactivated"
            );
        }

        department.setEnabled(false);

        Department updatedDepartment = departmentRepo.save(department);

        return convertToResponse(updatedDepartment);
    }

    // 7. Reactivate Department
    public DepartmentRes reactivateDepartment(Long id) {

        Department department = departmentRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Department not found with ID: " + id
                        )
                );

        if (Boolean.TRUE.equals(department.getEnabled())) {
            throw new ResourceConflictException(
                    "Department is already active"
            );
        }

        department.setEnabled(true);

        Department updatedDepartment = departmentRepo.save(department);

        return convertToResponse(updatedDepartment);
    }

    // Entity to Response DTO conversion
    private DepartmentRes convertToResponse(Department department) {

        DepartmentRes response = new DepartmentRes();

        response.setId(department.getId());
        response.setName(department.getName());
        response.setDescription(department.getDescription());
        response.setEnabled(department.getEnabled());
        response.setCreatedAt(department.getCreatedAt());
        response.setUpdatedAt(department.getUpdatedAt());

        return response;
    }
}