package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.response.UserResponse;

import java.util.List;

public interface AdminService {
    List<UserResponse> findAllUsers();
    UserResponse promoteToAdmin(Long id);
}
