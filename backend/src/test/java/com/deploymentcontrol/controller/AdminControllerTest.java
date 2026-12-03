package com.deploymentcontrol.controller;

import com.deploymentcontrol.config.SecurityConfig;
import com.deploymentcontrol.dto.response.UserResponse;
import com.deploymentcontrol.security.JwtTokenProvider;
import com.deploymentcontrol.security.UserDetailsServiceImpl;
import com.deploymentcontrol.service.AdminService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import(SecurityConfig.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminService adminService;

    // Dependencias del filtro JWT y de SecurityConfig
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void listarSinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Authentication is required. Log in and try again."));

        verifyNoInteractions(adminService);
    }

    @Test
    void listarConRolUserDevuelve403() throws Exception {
        mockMvc.perform(get("/api/admin/users").with(user("ana").roles("USER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this action."));

        verifyNoInteractions(adminService);
    }

    @Test
    void listarConRolAdminDevuelve200() throws Exception {
        when(adminService.findAllUsers()).thenReturn(List.of(
                UserResponse.builder().id(1L).username("ana").role("ROLE_USER").build()));

        mockMvc.perform(get("/api/admin/users").with(user("root").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].username").value("ana"))
                .andExpect(jsonPath("$.data[0].role").value("ROLE_USER"))
                .andExpect(jsonPath("$.data[0].password").doesNotExist());
    }

    @Test
    void promoverSinTokenDevuelve401() throws Exception {
        mockMvc.perform(post("/api/admin/users/1/promote"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(adminService);
    }

    @Test
    void promoverConRolUserDevuelve403() throws Exception {
        mockMvc.perform(post("/api/admin/users/1/promote").with(user("ana").roles("USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminService);
    }

    @Test
    void promoverConRolAdminDevuelve200() throws Exception {
        when(adminService.promoteToAdmin(1L)).thenReturn(
                UserResponse.builder().id(1L).username("ana").role("ROLE_ADMIN").build());

        mockMvc.perform(post("/api/admin/users/1/promote").with(user("root").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("ROLE_ADMIN"));
    }

    @Test
    void promoverUsuarioInexistenteDevuelve404() throws Exception {
        when(adminService.promoteToAdmin(99L)).thenThrow(new EntityNotFoundException("User not found with id: 99"));

        mockMvc.perform(post("/api/admin/users/99/promote").with(user("root").roles("ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("User not found with id: 99"));
    }
}
