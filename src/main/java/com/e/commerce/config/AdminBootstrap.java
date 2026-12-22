package com.e.commerce.config;

import com.e.commerce.dto.request.UserRequest;
import com.e.commerce.entity.User;
import com.e.commerce.enums.Role;
import com.e.commerce.repository.UserRepository;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

/**
 * Cria o primeiro ADMIN a partir de ADMIN_EMAIL e ADMIN_PASSWORD, somente quando
 * não existe nenhum. Uma conta existente nunca é promovida nem alterada.
 */
@Component
@Slf4j
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final String email;
    private final String password;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Validator validator,
            @Value("${ADMIN_EMAIL:}") String email,
            @Value("${ADMIN_PASSWORD:}") String password
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            if (!email.isBlank() || !password.isBlank()) {
                log.warn("ADMIN nao criado: defina ADMIN_EMAIL e ADMIN_PASSWORD juntos");
            }
            return;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (userRepository.findByEmail(email).isPresent()) {
            log.warn("ADMIN nao criado: ADMIN_EMAIL ja pertence a uma conta comum, que nao foi alterada. "
                    + "Use outro email");
            return;
        }

        var violations = validator.validate(new UserRequest("Administrador", email, password, null));
        if (!violations.isEmpty()) {
            String problems = violations.stream()
                    .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; "));
            throw new IllegalStateException("ADMIN_EMAIL ou ADMIN_PASSWORD invalido. " + problems);
        }

        User admin = new User();
        admin.setName("Administrador");
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
        log.info("Primeiro ADMIN criado");
    }
}
