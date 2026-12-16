package io.ddd4j.boot.qlexpress.rule;

import io.ddd4j.extension.qlexpress.QLExpressEngine;
import io.ddd4j.extension.qlexpress.model.QLExpressExecutionResult;
import io.ddd4j.extension.qlexpress.model.QLExpressValidationResult;
import io.ddd4j.kit.lang.StrKit;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Boot 层规则 CRUD、缓存协调、执行和事件发布服务。
 */
public class RuleService {

    private final RuleRepository repository;
    private final RuleCache cache;
    private final QLExpressEngine engine;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 为规则读写和执行绑定仓储、缓存、引擎与变更通知。
     * @param repository 规则持久化仓储
     * @param cache 存放规则定义的缓存
     * @param engine 表达式校验与执行引擎
     * @param eventPublisher 规则变更事件发布器
     */
    public RuleService(RuleRepository repository, RuleCache cache, QLExpressEngine engine,
                       ApplicationEventPublisher eventPublisher) {
        this.repository = Objects.requireNonNull(repository, "repository 不能为空");
        this.cache = Objects.requireNonNull(cache, "cache 不能为空");
        this.engine = Objects.requireNonNull(engine, "engine 不能为空");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher 不能为空");
    }

    /**
     * @param rule 规则定义
     * @return 已验证表达式并分配标识的规则
     */
    public RuleDefinition create(RuleDefinition rule) {
        RuleDefinition checked = requireValidRule(rule);
        if (repository.findByCode(checked.getCode()).isPresent()) {
            throw new IllegalArgumentException("规则编码已存在: " + checked.getCode());
        }
        LocalDateTime now = LocalDateTime.now();
        if (!StrKit.hasText(checked.getId())) {
            checked.setId(UUID.randomUUID().toString());
        }
        checked.setCreatedAt(now);
        checked.setUpdatedAt(now);
        RuleDefinition saved = repository.save(checked);
        cache.put(saved.getCode(), saved);
        publish(saved, RuleChangedEvent.Operation.CREATED);
        return saved;
    }

    /**
     * @param id 规则标识
     * @param changes 待更新的规则内容
     * @return 更新后的规则，原业务编码保持不变
     */
    public RuleDefinition update(String id, RuleDefinition changes) {
        requireText(id, "id");
        RuleDefinition existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("规则不存在: " + id));
        RuleDefinition checked = Objects.requireNonNull(changes, "changes 不能为空");
        if (StrKit.hasText(checked.getCode()) && !Objects.equals(existing.getCode(), checked.getCode())) {
            throw new IllegalArgumentException("规则编码不允许修改: " + existing.getCode());
        }
        checked.setCode(existing.getCode());
        requireValidRule(checked);
        existing.setName(checked.getName());
        existing.setExpression(checked.getExpression());
        existing.setDescription(checked.getDescription());
        existing.setType(checked.getType());
        existing.setEnabled(Objects.nonNull(checked.getEnabled()) ? checked.getEnabled() : existing.getEnabled());
        existing.setPriority(Objects.nonNull(checked.getPriority()) ? checked.getPriority() : existing.getPriority());
        existing.setUpdatedAt(LocalDateTime.now());
        RuleDefinition saved = repository.save(existing);
        cache.put(saved.getCode(), saved);
        publish(saved, RuleChangedEvent.Operation.UPDATED);
        return saved;
    }

    /**
     * 删除规则、清除对应缓存并发布删除事件。
     * @param id 规则标识
     */
    public void delete(String id) {
        requireText(id, "id");
        RuleDefinition existing = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("规则不存在: " + id));
        repository.deleteById(id);
        cache.evict(existing.getCode());
        publish(existing, RuleChangedEvent.Operation.DELETED);
    }

    /**
     * @param id 规则标识
     * @return 启用后重新写入缓存的规则
     */
    public RuleDefinition enable(String id) {
        return changeAvailability(id, true, RuleChangedEvent.Operation.ENABLED);
    }

    /**
     * @param id 规则标识
     * @return 停用并移出缓存后的规则
     */
    public RuleDefinition disable(String id) {
        return changeAvailability(id, false, RuleChangedEvent.Operation.DISABLED);
    }

    /**
     * @param id 规则标识
     * @return 对应标识的规则，未找到时为空
     */
    public Optional<RuleDefinition> findById(String id) {
        if (!StrKit.hasText(id)) {
            return Optional.empty();
        }
        return repository.findById(id);
    }

    /**
     * @param code 规则业务编码
     * @return 缓存或仓储中的规则，未找到时为空
     */
    public Optional<RuleDefinition> findByCode(String code) {
        requireText(code, "code");
        RuleDefinition cached = cache.get(code);
        if (Objects.nonNull(cached)) {
            return Optional.of(cached);
        }
        Optional<RuleDefinition> rule = repository.findByCode(code);
        rule.ifPresent(value -> cache.put(code, value));
        return rule;
    }

    /** @return 按优先级从高到低排列的规则列表 */
    public List<RuleDefinition> findAll() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(
                        rule -> Objects.nonNull(rule.getPriority()) ? rule.getPriority() : 0,
                        Comparator.reverseOrder()))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * @param code 规则业务编码
     * @param context 表达式求值上下文
     * @return 安全求值结果，规则不存在或已停用时返回失败信息
     */
    public QLExpressExecutionResult<Object> execute(String code, Map<String, Object> context) {
        Optional<RuleDefinition> rule = findByCode(code);
        if (!rule.isPresent()) {
            return QLExpressExecutionResult.failure("RULE_NOT_FOUND", "规则不存在: " + code, 0L);
        }
        if (!rule.get().isAvailable()) {
            return QLExpressExecutionResult.failure("RULE_DISABLED", "规则已禁用: " + code, 0L);
        }
        return engine.executeSafely(rule.get().getExpression(), context);
    }

    /** 清空规则缓存，保留仓储中的规则定义。 */
    public void clearCache() {
        cache.clear();
    }

    private RuleDefinition changeAvailability(String id, boolean enabled,
                                              RuleChangedEvent.Operation operation) {
        requireText(id, "id");
        RuleDefinition rule = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("规则不存在: " + id));
        rule.setEnabled(enabled);
        rule.setUpdatedAt(LocalDateTime.now());
        RuleDefinition saved = repository.save(rule);
        if (enabled) {
            cache.put(saved.getCode(), saved);
        } else {
            cache.evict(saved.getCode());
        }
        publish(saved, operation);
        return saved;
    }

    private RuleDefinition requireValidRule(RuleDefinition rule) {
        RuleDefinition checked = Objects.requireNonNull(rule, "rule 不能为空");
        requireText(checked.getCode(), "rule.code");
        requireText(checked.getName(), "rule.name");
        requireText(checked.getExpression(), "rule.expression");
        Objects.requireNonNull(checked.getType(), "rule.type 不能为空");
        QLExpressValidationResult validation = engine.validate(checked.getExpression());
        if (!validation.valid()) {
            throw new IllegalArgumentException("规则表达式无效: " + validation.message());
        }
        return checked;
    }

    private void publish(RuleDefinition rule, RuleChangedEvent.Operation operation) {
        eventPublisher.publishEvent(RuleChangedEvent.of(rule, operation));
    }

    private static void requireText(String value, String field) {
        if (!StrKit.hasText(value)) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
    }
}
