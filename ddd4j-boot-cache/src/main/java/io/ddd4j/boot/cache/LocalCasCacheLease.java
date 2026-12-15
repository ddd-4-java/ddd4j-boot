package io.ddd4j.boot.cache;

import io.ddd4j.cache.CacheKit;
import io.ddd4j.core.cache.Cache;
import io.ddd4j.core.cache.CasCache;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 让多个 Spring 容器共享同名 CAS 缓存。用户缓存仅借用，最后一个使用者关闭时只注销本组件创建的实例。
 */
public final class LocalCasCacheLease implements AutoCloseable {

    private static final Map<String, SharedCache> OWNED = new HashMap<>();

    private final String name;
    private SharedCache shared;

    private LocalCasCacheLease(String name, SharedCache shared) {
        this.name = name;
        this.shared = shared;
    }

    /**
     * 复用用户提供的 CAS 后端，缺省使用支持条件写入的本地 Caffeine。
     *
     * @param name 缓存名称
     * @param seconds 默认写后过期秒数
     * @return 关闭时释放本容器引用的租约
     */
    public static synchronized LocalCasCacheLease acquire(String name, long seconds) {
        Cache<String, Object> created = CacheKit.buildLocalIfAbsent(name, seconds, CacheKit.LocalCacheType.CAFFEINE);
        if (Objects.nonNull(created)) {
            OWNED.put(name, new SharedCache(created));
        }
        Cache<String, Object> current = Objects.nonNull(created) ? created : CacheKit.getCache(name);
        if (!(current instanceof CasCache)) {
            throw new IllegalStateException("Cache must support CAS: " + name);
        }
        SharedCache shared = OWNED.get(name);
        if (Objects.isNull(shared) || shared.instance != current) {
            return new LocalCasCacheLease(name, null);
        }
        shared.references++;
        return new LocalCasCacheLease(name, shared);
    }

    @Override
    public void close() {
        synchronized (LocalCasCacheLease.class) {
            if (Objects.nonNull(shared)) {
                if (--shared.references == 0) {
                    OWNED.remove(name, shared);
                    CacheKit.unregisterLocalIfOwned(name, shared.instance);
                }
                shared = null;
            }
        }
    }

    private static final class SharedCache {

        private final Cache<String, Object> instance;
        private int references;

        private SharedCache(Cache<String, Object> instance) {
            this.instance = instance;
        }
    }
}
