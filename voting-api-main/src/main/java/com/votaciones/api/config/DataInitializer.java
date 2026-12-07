package com.votaciones.api.config;

import com.votaciones.api.model.User;
import com.votaciones.api.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        createAdminIfMissing("Administrador General", "admin@votaciones.com", "admin123");
        createAdminIfMissing("Segundo Administrador", "admin2@votaciones.com", "admin123");
    }

    private void createAdminIfMissing(String name, String email, String rawPassword) {
        if (!userRepository.existsByEmail(email)) {
            User admin = new User(
                    name,
                    email,
                    passwordEncoder.encode(rawPassword),
                    "ADMIN",
                    null);
            userRepository.save(admin);
        }
    }
}