package com.aziz.gateway.repository;

import com.aziz.gateway.TestcontainersConfig;
import com.aziz.gateway.config.JpaAuditingConfig;
import com.aziz.gateway.model.Address;
import com.aziz.gateway.model.User;
import com.aziz.gateway.util.enums.City;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfig.class, JpaAuditingConfig.class})
class AddressRepositoryTest {
    @Autowired AddressRepository repository;
    @Autowired TestEntityManager em;

    User alice;
    User bob;

    @BeforeEach
    void setUp() {
        alice = em.persist(User.register("Alice", "A", "alice@example.com", "hash", "01012345678"));
        bob = em.persist(User.register("Bob", "B", "bob@example.com", "hash", "01012345679"));
    }

    private Address save(User owner, String label, boolean def) {
        Address a = em.persistAndFlush(new Address(owner, label, "12 Nile St", City.CAIRO, "Cairo", "11511", def));
        sleep();
        return a;
    }

    private static void sleep() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Address reload(Address a) {
        em.flush();
        em.clear();
        return em.find(Address.class, a.getId());
    }

    @Test
    void findAll_ordersDefaultFirstThenOldest_andOnlyForGivenUser() {
        Address first = save(alice, "first", false);
        Address second = save(alice, "second", true);
        Address third = save(alice, "third", false);
        save(bob, "bobs", true);

        assertThat(repository.findAllByUserIdOrderByDefaultShippingDescCreatedAtAsc(alice.getId()))
                .extracting(Address::getId)
                .containsExactly(second.getId(), first.getId(), third.getId());
    }

    @Test
    void findByIdAndUserId_enforcesOwnership() {
        Address a = save(alice, "home", true);

        assertThat(repository.findByIdAndUserId(a.getId(), alice.getId())).isPresent();
        assertThat(repository.findByIdAndUserId(a.getId(), bob.getId())).isEmpty();
        assertThat(repository.findByIdAndUserId(-1L, alice.getId())).isEmpty();
    }

    @Test
    void findFirstByUserIdAndIdNot_returnsOldestOtherAddress() {
        Address first = save(alice, "first", true);
        Address second = save(alice, "second", false);
        save(alice, "third", false);
        save(bob, "bobs", false);

        assertThat(repository.findFirstByUserIdAndIdNotOrderByCreatedAtAsc(alice.getId(), first.getId()))
                .get().extracting(Address::getId).isEqualTo(second.getId());
    }

    @Test
    void findFirstByUserIdAndIdNot_whenOnlyOneAddress_isEmpty() {
        Address only = save(alice, "only", true);

        assertThat(repository.findFirstByUserIdAndIdNotOrderByCreatedAtAsc(alice.getId(), only.getId())).isEmpty();
    }

    @Test
    void countByUserId_countsOnlyOwnAddresses() {
        save(alice, "a1", true);
        save(alice, "a2", false);
        save(bob, "b1", true);

        assertThat(repository.countByUserId(alice.getId())).isEqualTo(2);
        assertThat(repository.countByUserId(bob.getId())).isEqualTo(1);
        assertThat(repository.countByUserId(-1L)).isZero();
    }

    @Test
    void clearDefaultShipping_unsetsDefaultsOnlyForThatUser() {
        Address a1 = save(alice, "a1", true);
        Address a2 = save(alice, "a2", false);
        Address b1 = save(bob, "b1", true);

        repository.clearDefaultShipping(alice.getId());

        assertThat(reload(a1).getDefaultShipping()).isFalse();
        assertThat(reload(a2).getDefaultShipping()).isFalse();
        assertThat(reload(b1).getDefaultShipping()).isTrue();
    }

    @Test
    void clearOtherDefaults_keepsTheGivenAddressUntouched() {
        Address keep = save(alice, "keep", true);
        Address other = save(alice, "other", true);
        Address bobs = save(bob, "bobs", true);

        repository.clearOtherDefaults(alice.getId(), keep.getId());

        assertThat(reload(keep).getDefaultShipping()).isTrue();
        assertThat(reload(other).getDefaultShipping()).isFalse();
        assertThat(reload(bobs).getDefaultShipping()).isTrue();
    }
}
