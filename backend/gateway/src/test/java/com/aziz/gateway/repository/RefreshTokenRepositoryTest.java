package com.aziz.gateway.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import com.aziz.gateway.config.JwtProperties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class RefreshTokenRepositoryTest {
    private static final Duration TTL = Duration.ofDays(7);

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static LettuceConnectionFactory factory;

    StringRedisTemplate template;
    RefreshTokenRepository repository;

    @BeforeAll
    static void connect() {
        factory = new LettuceConnectionFactory(redis.getHost(), redis.getMappedPort(6379));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void disconnect() {
        factory.destroy();
    }

    @BeforeEach
    void setUp() {
        template = new StringRedisTemplate(factory);
        template.afterPropertiesSet();

        try (RedisConnection c = factory.getConnection()) {
            c.serverCommands().flushAll();
        }

        repository = new RefreshTokenRepository(template, new JwtProperties(
                "test-secret-test-secret-test-secret-1234",
                new JwtProperties.Token("access_token", Duration.ofMinutes(15), false),
                new JwtProperties.Token("refresh_token", TTL, false)));
    }

    @Test
    void save_storesTokenOwnerAndIndexesItByUser_withTtl() {
        repository.save(1L, "jti-1");

        assertThat(template.opsForValue().get("refresh:jti-1")).isEqualTo("1");
        assertThat(template.opsForSet().members("user-refresh:1")).containsExactly("jti-1");
        assertThat(template.getExpire("refresh:jti-1")).isBetween(1L, TTL.getSeconds());
        assertThat(template.getExpire("user-refresh:1")).isBetween(1L, TTL.getSeconds());
    }

    @Test
    void consume_returnsOwner_andRemovesTokenAndIndexEntry() {
        repository.save(1L, "jti-1");
        repository.save(1L, "jti-2");

        assertThat(repository.consume("jti-1")).contains(1L);

        assertThat(template.hasKey("refresh:jti-1")).isFalse();
        assertThat(template.opsForSet().members("user-refresh:1")).containsExactly("jti-2");
    }

    @Test
    void consume_isSingleUse() {
        repository.save(1L, "jti-1");

        assertThat(repository.consume("jti-1")).contains(1L);
        assertThat(repository.consume("jti-1")).isEmpty();
    }

    @Test
    void consume_unknownToken_returnsEmpty() {
        assertThat(repository.consume("does-not-exist")).isEmpty();
    }

    @Test
    void deleteAllForUser_removesEveryTokenOfThatUserOnly() {
        repository.save(1L, "a1");
        repository.save(1L, "a2");
        repository.save(2L, "b1");

        repository.deleteAllForUser(1L);

        assertThat(template.hasKey("refresh:a1")).isFalse();
        assertThat(template.hasKey("refresh:a2")).isFalse();
        assertThat(template.hasKey("user-refresh:1")).isFalse();
        assertThat(repository.consume("a1")).isEmpty();
        assertThat(template.hasKey("refresh:b1")).isTrue();
        assertThat(template.hasKey("user-refresh:2")).isTrue();
    }

    @Test
    void deleteAllForUser_withoutTokens_doesNotFail() {
        repository.deleteAllForUser(99L);

        assertThat(template.hasKey("user-refresh:99")).isFalse();
    }
}
