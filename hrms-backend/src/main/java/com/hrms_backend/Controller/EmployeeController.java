package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmpReq;
import com.hrms_backend.DTO.EmpRes;
import com.hrms_backend.DTO.EmployeeLifecycleDto.History;
import com.hrms_backend.DTO.EmployeeLifecycleDto.Resignation;
import com.hrms_backend.Service.EmployeeService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/hr/employee")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public ResponseEntity<Page<EmpRes>> getAllEmployees(@PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(employeeService.getAllEmployees(pageable));
    }

    @PostMapping
    public ResponseEntity<EmpRes> createEmployee(@Valid @RequestBody EmpReq empReq, Principal principal) {
        EmpRes empres = employeeService.createEmployee(empReq, principal.getName());

        return ResponseEntity.status(HttpStatus.CREATED).body(empres);
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmpRes> getEmployeeById(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getEmployeeById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EmpRes> updateEmployee(@PathVariable Long id, @Valid @RequestBody EmpReq empReq,
                                                 Principal principal) {
        return ResponseEntity.ok(employeeService.updateEmployee(id, empReq, principal.getName()));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<EmpRes> deactivateEmployee(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(employeeService.deactivateEmployee(id, principal.getName()));
    }

    @PatchMapping("/{id}/reactivate")
    public ResponseEntity<EmpRes> reactivateEmployee(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(employeeService.activateEmployee(id, principal.getName()));
    }

    @PutMapping("/{id}/resignation")
    public EmpRes recordResignation(@PathVariable Long id, @Valid @RequestBody Resignation request, Principal principal) {
        return employeeService.recordResignation(id, request, principal.getName());
    }

    @DeleteMapping("/{id}/resignation")
    public EmpRes withdrawResignation(@PathVariable Long id, Principal principal) {
        return employeeService.withdrawResignation(id, principal.getName());
    }

    @PostMapping("/{id}/exit")
    public EmpRes completeExit(@PathVariable Long id, Principal principal) {
        return employeeService.completeExit(id, principal.getName());
    }

    @GetMapping("/{id}/employment-history")
    public PagedModel<History> employmentHistory(@PathVariable Long id, @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(employeeService.getEmploymentHistory(id, pageable));
    }

    @GetMapping("/department")
    public ResponseEntity<Page<EmpRes>> findEmployeesByDepartment(
            @RequestParam String name,
            @PageableDefault(
                    size = 10,
                    sort = "id",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        Page<EmpRes> employees =
                employeeService.findEmployeesByDepartment(name, pageable);

        return ResponseEntity.ok(employees);
    }

    @GetMapping("/search")
    public ResponseEntity<Page<EmpRes>> findEmployeeByNameOrEmail(@RequestParam String name, @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<EmpRes> employee = employeeService.searchEmployee(name, pageable);
        return ResponseEntity.ok(employee);
    }


    @GetMapping("/{managerId}/team")
    public ResponseEntity<Page<EmpRes>> getManagerTeam(@PathVariable Long managerId,
                                                       @PageableDefault(size = 10, sort = "Id", direction = Sort.Direction.DESC) Pageable page){
        return ResponseEntity.ok(employeeService.getManagerTeam(managerId, page));
    }

}
