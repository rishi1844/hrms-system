package com.hrms_backend.Controller;
import com.hrms_backend.DTO.DepartmentReq;
import com.hrms_backend.DTO.DepartmentRes;
import com.hrms_backend.Service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    public ResponseEntity<DepartmentRes> createDepartment(@Valid @RequestBody DepartmentReq departmentReq){
        DepartmentRes deptRes = departmentService.createDepartment(departmentReq);

        return ResponseEntity.status(HttpStatus.CREATED).body(deptRes);
    }

    @GetMapping
    public ResponseEntity<Page<DepartmentRes>> getAllDepartments(
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable){

        return ResponseEntity.ok(departmentService.getDepartments(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DepartmentRes> getDepartment(@PathVariable Long id){
        return ResponseEntity.ok(departmentService.getDepartmentById(id));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<DepartmentRes>> searchDepartments(
            @RequestParam String name, @PageableDefault Pageable pageable){
        return ResponseEntity.ok(departmentService.getDepartmentsByName(name,pageable));
    }

    @PutMapping("{id}")
    public ResponseEntity<DepartmentRes> updateDepartment(@PathVariable Long id, @RequestBody DepartmentReq departmentReq){
        return ResponseEntity.ok(departmentService.updateDepartment(id, departmentReq));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<DepartmentRes> deactivateDepartment(@PathVariable Long id){
        return ResponseEntity.ok(departmentService.deactivateDepartment(id));
    }
}
