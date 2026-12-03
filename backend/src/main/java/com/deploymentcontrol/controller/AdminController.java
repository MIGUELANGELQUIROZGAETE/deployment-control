package com.deploymentcontrol.controller;

import com.deploymentcontrol.dto.response.ApiResponse;
import com.deploymentcontrol.dto.response.UserResponse;
import com.deploymentcontrol.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// El acceso solo para ADMIN se exige en SecurityConfig (/api/admin/**).
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> findAll() {
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", adminService.findAllUsers()));
    }

    @PostMapping("/{id}/promote")
    public ResponseEntity<ApiResponse<UserResponse>> promote(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("User promoted to ADMIN", adminService.promoteToAdmin(id)));
    }
}
