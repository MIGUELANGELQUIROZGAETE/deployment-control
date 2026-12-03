package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.request.LoginRequest;
import com.deploymentcontrol.dto.request.RegisterRequest;
import com.deploymentcontrol.dto.response.ApiResponse;
import com.deploymentcontrol.dto.response.AuthResponse;
import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.mapper.UserMapper;
import com.deploymentcontrol.repository.UserRepository;
import com.deploymentcontrol.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Spy
    private UserMapper userMapper = new UserMapper();

    @InjectMocks
    private AuthServiceImpl authService;

    private static RegisterRequest registerRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("ana");
        request.setEmail("ana@example.com");
        request.setPassword("secreto123");
        return request;
    }

    @Test
    void loginDevuelveElTokenYElRolDelUsuario() {
        UserDetails details = org.springframework.security.core.userdetails.User
                .withUsername("ana").password("hash").authorities(User.ROLE_ADMIN).build();
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
        when(jwtTokenProvider.generateToken(details)).thenReturn("jwt-de-prueba");
        when(userRepository.findByUsername("ana")).thenReturn(Optional.of(
                User.builder().username("ana").email("ana@example.com").role(User.ROLE_ADMIN).build()));
        LoginRequest request = new LoginRequest();
        request.setUsername("ana");
        request.setPassword("secreto123");

        AuthResponse response = authService.login(request);

        assertThat(response.getToken()).isEqualTo("jwt-de-prueba");
        assertThat(response.getRole()).isEqualTo("ROLE_ADMIN");
    }

    @Test
    void registerCreaSiempreUnUsuarioConRolUserYContrasenaCifrada() {
        when(userRepository.existsByUsername("ana")).thenReturn(false);
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secreto123")).thenReturn("hash");

        ApiResponse<String> response = authService.register(registerRequest());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(User.ROLE_USER);
        assertThat(saved.getValue().getPassword()).isEqualTo("hash");
        assertThat(response.isSuccess()).isTrue();
    }

    @Test
    void registerRechazaUnUsernameExistente() {
        when(userRepository.existsByUsername("ana")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(registerRequest()))
                .hasMessageContaining("already exists");
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRechazaUnEmailExistente() {
        when(userRepository.existsByUsername("ana")).thenReturn(false);
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(registerRequest()))
                .hasMessageContaining("already exists");
        verify(userRepository, never()).save(any());
    }
}
