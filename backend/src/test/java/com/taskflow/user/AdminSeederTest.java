package com.taskflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminSeederTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void createsAdminWhenConfiguredAndMissing() {
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Admin12345")).thenReturn("hashed");

        seeder(new AdminProperties("Admin@Example.com", "Admin12345", null, null)).run(null);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@example.com");
        assertThat(saved.getValue().getFirstName()).isEqualTo("System");
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        when(userRepository.existsByEmail("admin@example.com")).thenReturn(true);

        seeder(new AdminProperties("admin@example.com", "Admin12345", "A", "B")).run(null);

        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNothingWhenNotConfigured() {
        seeder(new AdminProperties("", "", null, null)).run(null);

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    private AdminSeeder seeder(AdminProperties properties) {
        return new AdminSeeder(properties, userRepository, passwordEncoder);
    }
}
