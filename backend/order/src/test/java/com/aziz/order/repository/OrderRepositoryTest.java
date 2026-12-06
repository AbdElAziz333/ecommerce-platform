package com.aziz.order.repository;

import com.aziz.order.JpaAuditingTestConfig;
import com.aziz.order.TestcontainersConfig;
import com.aziz.order.model.Order;
import com.aziz.order.util.enums.OrderStatus;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static com.aziz.order.TestData.order;
import static com.aziz.order.TestData.variant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfig.class, JpaAuditingTestConfig.class})
class OrderRepositoryTest {

    @Autowired
    OrderRepository repository;
    @Autowired
    TestEntityManager em;

    private Order persist(Order o) {
        Order saved = em.persistAndFlush(o);
        em.clear();
        return saved;
    }

    private Order newOrder(Long userId) {
        return order(userId, variant(10, "10.00", 5), variant(20, "5.50", 5));
    }

    @Test
    void save_persistsAllFields_includingItemsAndJsonOptions() {
        UUID id = persist(newOrder(1L)).getId();

        Order found = repository.findById(id).orElseThrow();

        assertThat(found.getId()).isNotNull();
        assertThat(found.getVersion()).isNotNull();
        assertThat(found.getOrderNumber()).startsWith("ORD-");
        assertThat(found.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(found.getShippingAddress().city().name()).isEqualTo("CAIRO");
        assertThat(found.getShippingAddress().streetLine()).isEqualTo("1 Nile St");
        assertThat(found.getSubtotal()).isEqualByComparingTo("31.00");
        assertThat(found.getTotalAmount()).isEqualByComparingTo("81.00");
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        assertThat(found.getItems()).hasSize(2);
        assertThat(found.getItems().get(0).getOptions()).containsEntry("color", "red");
    }

    @Test
    void findById_fetchesItemsViaEntityGraph() {
        UUID id = persist(newOrder(1L)).getId();

        Order found = repository.findById(id).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(found.getItems())).isTrue();
        assertThat(found.getItems()).hasSize(2);
    }

    @Test
    void findByIdAndUserId_returnsOnlyOwnersOrder() {
        UUID id = persist(newOrder(1L)).getId();

        Order mine = repository.findByIdAndUserId(id, 1L).orElseThrow();
        em.clear();

        assertThat(Hibernate.isInitialized(mine.getItems())).isTrue();
        assertThat(repository.findByIdAndUserId(id, 2L)).isEmpty();
        assertThat(repository.findByIdAndUserId(UUID.randomUUID(), 1L)).isEmpty();
    }

    @Test
    void findByUserId_filtersByUser_andPages() {
        for (int i = 0; i < 3; i++) em.persist(newOrder(1L));
        em.persist(newOrder(2L));
        em.flush();
        em.clear();

        Page<Order> first = repository.findByUserId(1L, PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "createdAt")));
        Page<Order> second = repository.findByUserId(1L, PageRequest.of(1, 2, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getContent()).hasSize(2);
        assertThat(second.getContent()).hasSize(1);
        assertThat(first.getContent()).allMatch(o -> o.getUserId().equals(1L));
    }

    @Test
    void findByUserId_sortsNewestFirst() {
        Order older = newOrder(1L);
        Order newer = newOrder(1L);
        em.persist(older);
        em.persist(newer);
        em.flush();
        em.getEntityManager().createQuery("update Order o set o.createdAt = :t where o.id = :id")
                .setParameter("t", Instant.now().minusSeconds(3600)).setParameter("id", older.getId()).executeUpdate();
        em.clear();

        Page<Order> page = repository.findByUserId(1L, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(page.getContent()).extracting(Order::getId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    void findByStatus_filtersByStatus() {
        Order pending = newOrder(1L);
        Order confirmed = newOrder(1L);
        confirmed.changeStatus(OrderStatus.CONFIRMED);
        em.persist(pending);
        em.persist(confirmed);
        em.flush();
        em.clear();

        Page<Order> page = repository.findByStatus(OrderStatus.CONFIRMED, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Order::getId).containsExactly(confirmed.getId());
        assertThat(repository.findByStatus(OrderStatus.SHIPPED, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void orderNumber_mustBeUnique() {
        Order a = newOrder(1L);
        Order b = newOrder(1L);
        ReflectionTestUtils.setField(b, "orderNumber", a.getOrderNumber());
        em.persistAndFlush(a);

        assertThatThrownBy(() -> repository.saveAndFlush(b)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void statusChange_isPersisted_andBumpsVersion() {
        Order saved = persist(newOrder(1L));
        Long v0 = saved.getVersion();

        Order loaded = repository.findById(saved.getId()).orElseThrow();
        loaded.changeStatus(OrderStatus.CONFIRMED);
        repository.saveAndFlush(loaded);
        em.clear();

        Order reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(reloaded.getVersion()).isGreaterThan(v0);
    }

    @Test
    void concurrentStatusChanges_failWithOptimisticLock() {
        UUID id = persist(newOrder(1L)).getId();

        Order first = repository.findById(id).orElseThrow();
        em.clear();
        Order second = repository.findById(id).orElseThrow();
        em.clear();

        first.changeStatus(OrderStatus.CONFIRMED);
        repository.saveAndFlush(first);
        em.clear();

        second.changeStatus(OrderStatus.CANCELLED);
        assertThatThrownBy(() -> repository.saveAndFlush(second))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void deletingOrder_deletesItems() {
        UUID id = persist(newOrder(1L)).getId();

        repository.deleteById(id);
        em.flush();

        assertThat(em.getEntityManager().createQuery("select count(i) from OrderItem i", Long.class).getSingleResult()).isZero();
    }
}