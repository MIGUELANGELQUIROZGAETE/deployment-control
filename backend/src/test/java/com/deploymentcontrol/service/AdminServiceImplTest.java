package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.response.UserResponse;
import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.mapper.UserMapper;
import com.deploymentcontrol.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Spy
    private UserMapper userMapper = new UserMapper();

    @InjectMocks
    private AdminServiceImpl adminService;

    private static User user(long id, String username, String role) {
        return User.builder().id(id).username(username).email(username + "@example.com")
                .password("hash-que-no-debe-salir").role(role).build();
    }

    @Test
    void findAllUsersDevuelveIdUsernameYRolSinDatosSensibles() {
        when(userRepository.findAll()).thenReturn(List.of(
                user(1, "ana", User.ROLE_USER), user(2, "root", User.ROLE_ADMIN)));

        List<UserResponse> result = adminService.findAllUsers();

        assertThat(result).extracting(UserResponse::getId, UserResponse::getUsername, UserResponse::getRole)
                .containsExactly(
                        tuple(1L, "ana", "ROLE_USER"),
                        tuple(2L, "root", "ROLE_ADMIN"));
    }

    @Test
    void promoteToAdminCambiaElRolYLoGuarda() {
        User ana = user(1, "ana", User.ROLE_USER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(userRepository.save(ana)).thenReturn(ana);

        UserResponse response = adminService.promoteToAdmin(1L);

        assertThat(response.getRole()).isEqualTo("ROLE_ADMIN");
        assertThat(ana.getRole()).isEqualTo(User.ROLE_ADMIN);
        verify(userRepository).save(ana);
    }

    @Test
    void promoteToAdminLanzaExcepcionSiNoExiste() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.promoteToAdmin(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("99");
        verify(userRepository, never()).save(any());
    }
}
