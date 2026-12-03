package com.deploymentcontrol.config;

import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Crea o corrige el usuario "admin" al arrancar, solo si existe APP_BOOTSTRAP_ADMIN_PASSWORD.
 * Sin esa variable no hay ningún admin: el código no trae credenciales por defecto.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrap implements ApplicationRunner {

    static final String ADMIN_USERNAME = "admin";
    private static final String ADMIN_EMAIL = "admin@example.com";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap-admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(password)) {
            return;
        }
        // Si "admin" ya existía (p. ej. lo registró un tercero antes), se le reimpone la contraseña y el rol.
        User admin = userRepository.findByUsername(ADMIN_USERNAME)
                .orElseGet(() -> User.builder().username(ADMIN_USERNAME).email(ADMIN_EMAIL).build());
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(User.ROLE_ADMIN);
        userRepository.save(admin);
        log.info("Bootstrap admin: user '{}' is ready", ADMIN_USERNAME);
    }
}
