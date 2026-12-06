package com.aziz.gateway.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aziz.gateway.TestcontainersConfig;
import com.aziz.gateway.config.JpaAuditingConfig;
import com.aziz.gateway.model.User;
import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfig.class, JpaAuditingConfig.class})
class UserRepositoryTest {
    @Autowired
    UserRepository repository;

    private User newUser(String email) {
        return User.register("John", "Doe", email, "hash", "01012345678");
    }

    @Test
    void save_persistsUserWithDefaultsAndAuditTimestamps() {
        User saved = repository.saveAndFlush(newUser("john@example.com"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(saved.getPreferredLanguage()).isEqualTo(Language.ARABIC);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    void findByEmail_returnsMatchingUser() {
        repository.saveAndFlush(newUser("john@example.com"));

        assertThat(repository.findByEmail("john@example.com")).isPresent()
                .get().extracting(User::getFirstName).isEqualTo("John");
        assertThat(repository.findByEmail("other@example.com")).isEmpty();
    }

    @Test
    void existsByEmail_reflectsPersistedUsers() {
        repository.saveAndFlush(newUser("john@example.com"));

        assertThat(repository.existsByEmail("john@example.com")).isTrue();
        assertThat(repository.existsByEmail("other@example.com")).isFalse();
    }

    @Test
    void save_duplicateEmail_violatesUniqueConstraint() {
        repository.saveAndFlush(newUser("john@example.com"));

        assertThatThrownBy(() -> repository.saveAndFlush(newUser("john@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void makeAdmin_persistsRole() {
        User u = repository.saveAndFlush(newUser("admin@example.com"));
        u.makeAdmin();
        repository.saveAndFlush(u);

        assertThat(repository.findByEmail("admin@example.com")).get().extracting(User::isAdmin).isEqualTo(true);
    }
}
