package io.ddd4j.boot.core;

import io.ddd4j.core.context.BaseContext;
import io.ddd4j.core.cqrs.query.Query;
import io.ddd4j.core.ddd.repository.Repository;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import org.springframework.aop.framework.AopProxyUtils;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 管理 JVM 全局仓储键。单次保存旧值不能处理多个 Spring 容器乱序关闭，
 * 因此同一个键按容器注册顺序保留仍存活的绑定，外部替换优先。
 */
final class RepositoryBinding implements AutoCloseable {

    private static final Map<Class<?>, Deque<RepositoryBinding>> ACTIVE = new HashMap<>();

    private final Class<?> type;
    private final Repository<?, ?> repository;
    private final Repository<?, ?> original;

    private RepositoryBinding(Class<?> type, Repository<?, ?> repository, Repository<?, ?> original) {
        this.type = type;
        this.repository = repository;
        this.original = original;
    }

    static synchronized RepositoryBinding acquire(Class<?> type, Repository<?, ?> repository, boolean selfRegistering) {
        Repository<?, ?> current = current(type);
        if (selfRegistering && !ownsTarget(repository, current)) {
            return null;
        }
        Deque<RepositoryBinding> owners = ACTIVE.computeIfAbsent(type, key -> new ArrayDeque<>());
        if (!owners.isEmpty() && !selfRegistering && owners.getLast().repository != current) {
            // 外部已重新绑定，不再恢复被其替换的旧容器。
            owners.clear();
        }
        Repository<?, ?> original = selfRegistering ? null : current;
        RepositoryBinding binding = new RepositoryBinding(type, repository,
                owners.isEmpty() ? original : owners.getFirst().original);
        binding.install(repository);
        owners.addLast(binding);
        return binding;
    }

    private static boolean ownsTarget(Object bean, Repository<?, ?> current) {
        while (Objects.nonNull(bean)) {
            if (bean == current) {
                return true;
            }
            bean = AopProxyUtils.getSingletonTarget(bean);
        }
        return false;
    }

    private static Repository<?, ?> current(Class<?> type) {
        return BaseContext.get(RepositoryRegistry.key(type), Repository.class).orElse(null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void install(Repository<?, ?> value) {
        if (Query.class.isAssignableFrom(type)) {
            // register(model, query, instance) 还会改写默认聚合键，这里只切换当前查询的代理。
            BaseContext.inject(RepositoryRegistry.key(type), Repository.class, value);
        } else {
            RepositoryRegistry.register((Class) type, value);
        }
    }

    @Override
    public void close() {
        synchronized (RepositoryBinding.class) {
            Deque<RepositoryBinding> owners = ACTIVE.get(type);
            if (Objects.isNull(owners)) {
                return;
            }
            boolean latest = owners.peekLast() == this;
            if (!owners.remove(this)) {
                return;
            }
            if (owners.isEmpty()) {
                ACTIVE.remove(type);
            }
            if (!latest || current(type) != repository) {
                return;
            }
            Repository<?, ?> restore = owners.isEmpty() ? original : owners.getLast().repository;
            if (Objects.nonNull(restore)) {
                install(restore);
            } else if (Query.class.isAssignableFrom(type)) {
                RepositoryRegistry.unregisterQuery(type);
            } else {
                RepositoryRegistry.unregister(type);
            }
        }
    }
}
