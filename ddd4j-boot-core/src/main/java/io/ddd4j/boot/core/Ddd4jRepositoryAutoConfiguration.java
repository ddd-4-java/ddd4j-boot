package io.ddd4j.boot.core;

import lombok.extern.slf4j.Slf4j;
import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.cqrs.command.CommandExecutor;
import io.ddd4j.core.cqrs.command.DefaultCommandBus;
import io.ddd4j.core.ddd.model.AggregateRoot;
import io.ddd4j.core.ddd.repository.AbstractAggregateRepository;
import io.ddd4j.core.ddd.repository.Repository;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.scope.ScopedObject;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.ResolvableType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ddd4j Repository 与 CQRS 自动配置。
 *
 * <p>自动发现 Spring 容器中的 {@link Repository} Bean 并注册到 {@link RepositoryRegistry}，
 * 同时收集 {@link CommandExecutor} 构建 {@link CommandBus}。
 *
 * @author wandl
 * @since 3.4.x
 */
@AutoConfiguration(after = Ddd4jCoreAutoConfiguration.class)
@ConditionalOnProperty(prefix = "ddd4j", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnClass({RepositoryRegistry.class, CommandBus.class})
@Slf4j
public class Ddd4jRepositoryAutoConfiguration {

    /**
     * 显式无参构造器，供 Spring 以自动装配方式实例化本配置类。
     */
    public Ddd4jRepositoryAutoConfiguration() {
    }


    /**
     * Repository 自动注册器：扫描 Spring 容器中的 Repository Bean 并注册到 RepositoryRegistry。
     *
     * @return Repository 自动注册器
     */
    @Bean
    @ConditionalOnMissingBean
    public static Ddd4jRepositoryRegistrar ddd4jRepositoryRegistrar() {
        return new Ddd4jRepositoryRegistrar();
    }

    /**
     * CommandBus 自动装配：收集所有 CommandExecutor 并构建唯一的 CommandBus。
     *
     * @param commandExecutors Spring 容器中的命令执行器
     * @return 由命令执行器组成的 CommandBus
     */
    @Bean
    @ConditionalOnMissingBean(CommandBus.class)
    public CommandBus commandBus(List<CommandExecutor<?>> commandExecutors) {
        if (commandExecutors.isEmpty()) {
            log.warn("ddd4j CQRS: No CommandExecutor beans found. CommandBus will be empty.");
        }
        return new DefaultCommandBus(commandExecutors);
    }

    /**
     * Repository 自动注册器：BeanPostProcessor 方式扫描 Repository Bean。
     *
     * <p>当 Repository Bean 初始化完成后，自动检测其泛型参数中的 AggregateRoot 类型，
     * 并注册到 {@link RepositoryRegistry}。
     */
    @Slf4j
    public static class Ddd4jRepositoryRegistrar implements BeanPostProcessor, BeanFactoryAware, DisposableBean {

        /**
         * 显式无参构造器，供 Spring 实例化该 BeanPostProcessor。
         */
        public Ddd4jRepositoryRegistrar() {
        }

        private final Map<Class<?>, Repository> registeredRepositories = new ConcurrentHashMap<>();
        private final List<RepositoryBinding> bindings = new ArrayList<>();
        private BeanFactory beanFactory;

        @Override
        public void setBeanFactory(BeanFactory beanFactory) {
            this.beanFactory = beanFactory;
        }

        @Override
        public Object postProcessAfterInitialization(Object bean, String beanName) {
            if (bean instanceof Repository && !(bean instanceof ScopedObject)
                    && (!beanFactory.containsBean(beanName) || beanFactory.isSingleton(beanName))) {
                registerRepository(beanName, (Repository<?, ?>) bean);
            }
            return bean;
        }

        /**
         * 解析目标的实际类型，但登记 Spring 返回的代理，保留事务和切面。
         * 上游关系仓储自行决定作用域，仅接管已由该实例登记的全局键。
         */
        private synchronized void registerRepository(String beanName, Repository<?, ?> repository) {
            Class<?> targetType = AopProxyUtils.ultimateTargetClass(repository);
            Class<?> model = ResolvableType.forClass(targetType).as(Repository.class).getGeneric(0).resolve();
            if (Objects.isNull(model) || model == AggregateRoot.class || !AggregateRoot.class.isAssignableFrom(model)) {
                return;
            }
            boolean selfRegistering = AbstractAggregateRepository.class.isAssignableFrom(targetType);
            if (selfRegistering) {
                Class<?> query = ResolvableType.forClass(targetType).as(AbstractAggregateRepository.class)
                        .getGeneric(2).resolve();
                if (Objects.nonNull(query)) {
                    bind(query, repository, true);
                }
            }
            if (!registeredRepositories.containsKey(model) && bind(model, repository, selfRegistering)) {
                registeredRepositories.put(model, repository);
                log.info("ddd4j Repository: Registered {} for aggregate {}", beanName, model.getSimpleName());
            }
        }

        private boolean bind(Class<?> type, Repository<?, ?> repository, boolean selfRegistering) {
            RepositoryBinding binding = RepositoryBinding.acquire(type, repository, selfRegistering);
            if (Objects.isNull(binding)) {
                return false;
            }
            bindings.add(binding);
            return true;
        }

        @Override
        public synchronized void destroy() {
            bindings.forEach(RepositoryBinding::close);
            bindings.clear();
            registeredRepositories.clear();
        }

        /**
         * 获取已注册的仓储实例映射。
         *
         * @return 不可修改的已注册仓储映射
         */
        public Map<Class<?>, Repository> getRegisteredRepositories() {
            return Collections.unmodifiableMap(registeredRepositories);
        }
    }
}
