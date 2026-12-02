package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.request.LoginRequest;
import com.deploymentcontrol.dto.request.RegisterRequest;
import com.deploymentcontrol.dto.response.AuthResponse;
import com.deploymentcontrol.dto.response.ApiResponse;

public interface AuthService {
    AuthResponse login(LoginRequest request);
    ApiResponse<String> register(RegisterRequest request);
}
