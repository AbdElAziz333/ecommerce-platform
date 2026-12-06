package com.aziz.order.repository;

import com.aziz.order.TestcontainersConfig;
import com.aziz.order.model.Cart;
import com.aziz.order.repository.CartRepository;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfig.class)
class CartRepositoryTest {

    @Autowired
    CartRepository repository;
    @Autowired
    TestEntityManager em;

    private Cart persist(Cart cart) {
        Cart saved = em.persistAndFlush(cart);
        em.clear();
        return saved;
    }

    @Test
    void findByUserId_loadsItemsEagerly() {
        Cart cart = Cart.forUser(1L);
        cart.addItem(10L, 2);
        cart.addItem(20L, 1);
        persist(cart);

        Cart found = repository.findByUserId(1L).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getItems())).isTrue();
        assertThat(found.getItems()).hasSize(2);
        assertThat(found.itemCount()).isEqualTo(3);
    }

    @Test
    void findByGuestId_loadsItemsEagerly() {
        Cart cart = Cart.forGuest("guest-1");
        cart.addItem(10L, 4);
        persist(cart);

        Cart found = repository.findByGuestId("guest-1").orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getItems())).isTrue();
        assertThat(found.getUserId()).isNull();
        assertThat(found.getItems()).singleElement().satisfies(i -> {
            assertThat(i.getVariantId()).isEqualTo(10L);
            assertThat(i.getQuantity()).isEqualTo(4);
        });
    }

    @Test
    void finders_returnEmpty_whenNoMatch() {
        persist(Cart.forUser(1L));

        assertThat(repository.findByUserId(2L)).isEmpty();
        assertThat(repository.findByGuestId("nope")).isEmpty();
    }

    @Test
    void findForUpdateByUserId_returnsCart() {
        persist(Cart.forUser(1L));

        assertThat(repository.findForUpdateByUserId(1L)).isPresent();
        assertThat(repository.findForUpdateByUserId(99L)).isEmpty();
    }

    @Test
    void itemsArePersistedAndOrphansRemoved() {
        Cart cart = Cart.forUser(1L);
        cart.addItem(10L, 1);
        cart.addItem(20L, 1);
        Long id = persist(cart).getId();

        Cart loaded = repository.findByUserId(1L).orElseThrow();
        loaded.removeItem(10L);
        repository.saveAndFlush(loaded);
        em.clear();

        assertThat(repository.findById(id).orElseThrow().getItems()).extracting("variantId").containsExactly(20L);
    }

    @Test
    void persistingAddsUpdatedAt_andTouchRefreshesIt() {
        Cart cart = Cart.forUser(1L);
        Instant before = cart.getUpdatedAt();
        cart.addItem(10L, 1);

        assertThat(cart.getUpdatedAt()).isAfterOrEqualTo(before);
        assertThat(persist(cart).getCreatedAt()).isNotNull();
    }

    @Test
    void cartWithNeitherUserNorGuest_violatesCheckConstraint() {
        Cart cart = Cart.forUser(1L);
        ReflectionTestUtils.setField(cart, "userId", null);

        assertThatThrownBy(() -> repository.saveAndFlush(cart)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deleteStaleGuestCarts_deletesOnlyOldGuestCarts_andTheirItems() {
        Instant old = Instant.now().minus(Duration.ofDays(31));

        Cart staleGuest = Cart.forGuest("stale");
        staleGuest.addItem(10L, 1);
        ReflectionTestUtils.setField(staleGuest, "updatedAt", old);

        Cart freshGuest = Cart.forGuest("fresh");
        freshGuest.addItem(10L, 1);

        Cart oldUserCart = Cart.forUser(1L);
        ReflectionTestUtils.setField(oldUserCart, "updatedAt", old);

        em.persist(staleGuest);
        em.persist(freshGuest);
        em.persist(oldUserCart);
        em.flush();
        em.clear();

        int deleted = repository.deleteStaleGuestCarts(Instant.now().minus(Duration.ofDays(30)));
        em.clear();

        assertThat(deleted).isEqualTo(1);
        assertThat(repository.findByGuestId("stale")).isEmpty();
        assertThat(repository.findByGuestId("fresh")).isPresent();
        assertThat(repository.findByUserId(1L)).isPresent();
        assertThat(em.getEntityManager().createQuery("select count(i) from CartItem i", Long.class).getSingleResult())
                .isEqualTo(1L);
    }

    @Test
    void deleteStaleGuestCarts_returnsZero_whenNothingStale() {
        persist(Cart.forGuest("fresh"));

        assertThat(repository.deleteStaleGuestCarts(Instant.now().minus(Duration.ofDays(30)))).isZero();
    }
}