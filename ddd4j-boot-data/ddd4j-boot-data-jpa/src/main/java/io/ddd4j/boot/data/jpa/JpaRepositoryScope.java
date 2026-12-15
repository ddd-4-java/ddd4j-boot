package io.ddd4j.boot.data.jpa;

import io.ddd4j.data.jpa.repository.impl.BaseRepositoryImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;
import java.util.function.Function;

/**
 * 用 Spring 当前事务的实体管理器构造租户仓储。每次调用独立绑定，禁止跨线程或缓存仓储实例。
 */
public final class JpaRepositoryScope {

    private final EntityManagerFactory factory;

    /**
     * 绑定宿主选择的持久化单元。
     *
     * @param factory 当前事务使用的实体管理器工厂
     */
    public JpaRepositoryScope(EntityManagerFactory factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /**
     * 在已有的 Spring JPA 事务中执行同步领域操作。提交、回滚和资源释放由 Spring 负责。
     *
     * @param <R> 事务内创建的仓储类型
     * @param <T> 业务回调结果类型
     * @param type 业务仓储实现类，需具有无参构造器
     * @param tenantId 可信认证主体的租户标识
     * @param action 只在本次调用中访问仓储的业务逻辑
     * @return 业务结果
     */
    public <R extends BaseRepositoryImpl<?, ?, ?, ?>, T> T withRepository(
            Class<R> type, String tenantId, Function<R, T> action) {
        Objects.requireNonNull(action, "action");
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("A Spring JPA transaction is required");
        }
        EntityManager manager = EntityManagerFactoryUtils.getTransactionalEntityManager(factory);
        if (Objects.isNull(manager) || !manager.isJoinedToTransaction()) {
            throw new IllegalStateException("EntityManager is not joined to the current transaction");
        }
        R repository = BaseRepositoryImpl.bind(type, manager, tenantId);
        return repository.withRepository(() -> action.apply(repository));
    }
}
