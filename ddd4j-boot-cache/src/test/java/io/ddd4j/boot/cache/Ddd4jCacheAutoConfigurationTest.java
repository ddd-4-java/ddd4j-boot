package io.ddd4j.boot.cache;

import io.ddd4j.cache.CacheKit;
import io.ddd4j.cache.local.CaffeineCache;
import io.ddd4j.core.cache.Cache;
import io.ddd4j.core.cache.CacheConfig;
import io.ddd4j.core.cache.CasCache;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * {@link Ddd4jCacheAutoConfiguration} 契约测试。
 *
 * <p>覆盖默认配置、显式绑定、条件回退和用户缓存的所有权。
 */
class Ddd4jCacheAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jCacheAutoConfiguration.class));

    @Test
    void contextShouldSupportCacheRegistrationReadAndEviction() {
        String cacheName = "boot-cache-contract";
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            CacheKit.build(cacheName, 60);
            CacheKit.put(cacheName, "key", "value");
            assertThat(CacheKit.<String>get(cacheName, "key")).isEqualTo("value");
            CacheKit.invalidate(cacheName, "key");
            assertThat((Object) CacheKit.get(cacheName, "key")).isNull();
            CacheKit.unregister(cacheName);
        });
    }

    @Test
    void configuredDefaultShouldReachCacheKit() {
        CacheKit.LocalCacheType before = CacheKit.getDefaultType();
        try {
            CacheKit.setDefaultType(CacheKit.LocalCacheType.CAFFEINE);
            runner.withPropertyValues("ddd4j.cache.default-type=GUAVA").run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(CacheProperties.class).getDefaultType())
                        .isEqualTo(CacheKit.LocalCacheType.GUAVA);
                assertThat(CacheKit.getDefaultType()).isEqualTo(CacheKit.LocalCacheType.GUAVA);
            });
        } finally {
            CacheKit.setDefaultType(before);
        }
    }

    @Test
    void shouldRejectAndPreserveUserCacheWithoutCas() {
        String name = "boot-cache-non-cas";
        @SuppressWarnings("unchecked")
        Cache<String, Object> custom = mock(Cache.class);
        CacheKit.register(name, custom);
        try {
            assertThatThrownBy(() -> LocalCasCacheLease.acquire(name, 60L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(name);
            assertThat(CacheKit.getCache(name)).isSameAs(custom);
        } finally {
            CacheKit.unregister(name);
        }
    }

    @Test
    void disabledShouldNotSetTheGlobalDefault() {
        CacheKit.LocalCacheType before = CacheKit.getDefaultType();
        runner.withPropertyValues("ddd4j.enabled=false", "ddd4j.cache.default-type=GUAVA").run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(CacheProperties.class);
            assertThat(CacheKit.getDefaultType()).isSameAs(before);
        });
    }

    @Test
    void leaseMustNotOverwriteOrRemoveUserCaches() {
        String name = "boot-cache-ownership";
        Cache<String, Object> custom = CaffeineCache.create(CacheConfig.builder(name).build());
        CacheKit.register(name, custom);
        try (LocalCasCacheLease ignored = LocalCasCacheLease.acquire(name, 60L)) {
            assertThat(CacheKit.getCache(name)).isSameAs(custom);
        }
        try {
            assertThat(CacheKit.getCache(name)).isSameAs(custom);
            CacheKit.unregister(name);
            try (LocalCasCacheLease ignored = LocalCasCacheLease.acquire(name, 60L)) {
                CacheKit.register(name, custom);
            }
            assertThat(CacheKit.getCache(name)).isSameAs(custom);
        } finally {
            CacheKit.unregister(name);
        }
    }

    @Test
    void localLeaseRequiresCasEvenWhenOrdinaryCachesUseGuava() {
        String name = "boot-cache-cas";
        CacheKit.LocalCacheType before = CacheKit.getDefaultType();
        CacheKit.setDefaultType(CacheKit.LocalCacheType.GUAVA);
        try (LocalCasCacheLease ignored = LocalCasCacheLease.acquire(name, 60L)) {
            assertThat(CacheKit.getCache(name)).isInstanceOf(CasCache.class);
            assertThat(CacheKit.getDefaultType()).isEqualTo(CacheKit.LocalCacheType.GUAVA);
        } finally {
            CacheKit.setDefaultType(before);
        }
        assertThat(CacheKit.getCache(name)).isNull();
    }

    @Test
    void defaultAssemblyShouldBindCacheProperties() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(CacheProperties.class);
        });
    }

    @Test
    void shouldBackOffWhenCacheKitMissing() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader("io.ddd4j.cache.CacheKit"))
                .withConfiguration(AutoConfigurations.of(Ddd4jCacheAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(CacheProperties.class);
                });
    }
}
