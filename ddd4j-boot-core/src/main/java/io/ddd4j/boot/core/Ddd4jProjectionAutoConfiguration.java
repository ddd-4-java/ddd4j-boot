package io.ddd4j.boot.core;

import io.ddd4j.core.cqrs.readmodel.EventChunkReader;
import io.ddd4j.core.cqrs.readmodel.NoopProjectionMetrics;
import io.ddd4j.core.cqrs.readmodel.ProjectionCommitter;
import io.ddd4j.core.cqrs.readmodel.ProjectionMetrics;
import io.ddd4j.core.cqrs.readmodel.ProjectionRunner;
import io.ddd4j.core.cqrs.readmodel.ProjectionService;
import io.ddd4j.spring.projection.SpringProjectionCommitter;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Spring/JPA durable 投影自动配置，默认关闭且不提供非事务降级路径。
 */
@AutoConfiguration(after = Ddd4jRepositoryAutoConfiguration.class, afterName = {
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration"})
@ConditionalOnClass(value = {ProjectionRunner.class, SpringProjectionCommitter.class},
        name = {"io.ddd4j.data.event.store.jpa.JpaProjectionCommitter", "jakarta.persistence.EntityManagerFactory",
                "org.springframework.orm.jpa.SharedEntityManagerCreator"})
@ConditionalOnProperty(prefix = "ddd4j.projection.durable", name = "enabled", havingValue = "true")
public class Ddd4jProjectionAutoConfiguration {

    /**
     * 供 Spring 在装配条件成立时创建持久化投影配置。
     */
    public Ddd4jProjectionAutoConfiguration() {
    }

    /**
     * 创建使用真实 Spring 事务的条件提交器。
     *
     * @param entityManagerFactory 投影 JPA 工厂
     * @param transactionManager   投影 Spring 事务管理器
     * @return 条件投影提交器
     */
    @Bean
    @ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(ProjectionCommitter.class)
    @ConditionalOnBean({EntityManagerFactory.class, PlatformTransactionManager.class})
    public ProjectionCommitter springProjectionCommitter(EntityManagerFactory entityManagerFactory,
                                                         PlatformTransactionManager transactionManager) {
        return new SpringProjectionCommitter(entityManagerFactory, transactionManager);
    }

    /**
     * 创建持久投影执行器。缺少 JPA 事务或读取端口时不装配。
     *
     * @param projectionService   投影位置服务
     * @param eventChunkReader    事件块读取器
     * @param metrics             可选投影指标
     * @param projectionCommitter 条件提交器
     * @return 使用条件提交的投影 Runner
     */
    @Bean
    @ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(ProjectionRunner.class)
    @ConditionalOnBean({EntityManagerFactory.class, PlatformTransactionManager.class,
            ProjectionService.class, EventChunkReader.class})
    public ProjectionRunner<?> projectionRunner(ProjectionService projectionService,
                                                EventChunkReader<?> eventChunkReader,
                                                ObjectProvider<ProjectionMetrics> metrics,
                                                ProjectionCommitter projectionCommitter) {
        return new ProjectionRunner<>(projectionService, eventChunkReader,
                metrics.getIfAvailable(() -> NoopProjectionMetrics.INSTANCE), projectionCommitter);
    }
}
