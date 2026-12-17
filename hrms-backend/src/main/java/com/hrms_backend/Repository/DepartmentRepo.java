package com.hrms_backend.Repository;

import com.hrms_backend.Entity.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DepartmentRepo extends JpaRepository<Department, Long> {

    interface EmployeeCount {
        Long getDepartmentId();
        String getDepartmentName();
        long getTotal();
    }

    @Query("""
            select d.id as departmentId, d.name as departmentName, count(e.id) as total
            from Department d left join d.employees e
            group by d.id, d.name
            order by d.name, d.id
            """)
    List<EmployeeCount> countEmployeesByDepartment();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    Page<Department> findByNameContainingIgnoreCase(
            String name,
            Pageable pageable
    );
}
