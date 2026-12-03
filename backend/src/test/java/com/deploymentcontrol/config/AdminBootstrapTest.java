package com.deploymentcontrol.config;

import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminBootstrap bootstrap;

    private User savedUser() {
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void sinContrasenaNoCreaNingunAdmin() {
        ReflectionTestUtils.setField(bootstrap, "password", "");

        bootstrap.run(null);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void conContrasenaCreaElAdminConRolAdmin() {
        ReflectionTestUtils.setField(bootstrap, "password", "clave-de-prueba");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("clave-de-prueba")).thenReturn("hash");

        bootstrap.run(null);

        User admin = savedUser();
        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.getRole()).isEqualTo(User.ROLE_ADMIN);
        assertThat(admin.getPassword()).isEqualTo("hash");
    }

    @Test
    void siElUsuarioYaExisteLeReimponeRolYContrasena() {
        ReflectionTestUtils.setField(bootstrap, "password", "clave-de-prueba");
        User existing = User.builder().id(7L).username("admin").email("otro@example.com")
                .password("hash-viejo").role(User.ROLE_USER).build();
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(existing));
        when(passwordEncoder.encode("clave-de-prueba")).thenReturn("hash-nuevo");

        bootstrap.run(null);

        User admin = savedUser();
        assertThat(admin.getId()).isEqualTo(7L);
        assertThat(admin.getRole()).isEqualTo(User.ROLE_ADMIN);
        assertThat(admin.getPassword()).isEqualTo("hash-nuevo");
    }
}
