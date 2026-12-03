package com.deploymentcontrol.security;

import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserDetailsServiceImpl service;

    @Test
    void lasAuthoritiesSalenDelRolGuardadoEnLaBase() {
        when(userRepository.findByUsername("root")).thenReturn(Optional.of(
                User.builder().username("root").password("hash").role(User.ROLE_ADMIN).build()));

        UserDetails details = service.loadUserByUsername("root");

        assertThat(details.getUsername()).isEqualTo("root");
        assertThat(details.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
    }

    @Test
    void unUsuarioSinRolExplicitoEsUser() {
        when(userRepository.findByUsername("ana")).thenReturn(Optional.of(
                User.builder().username("ana").password("hash").build()));

        assertThat(service.loadUserByUsername("ana").getAuthorities())
                .extracting(Object::toString).containsExactly("ROLE_USER");
    }

    @Test
    void lanzaExcepcionSiElUsuarioNoExiste() {
        when(userRepository.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nadie"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
