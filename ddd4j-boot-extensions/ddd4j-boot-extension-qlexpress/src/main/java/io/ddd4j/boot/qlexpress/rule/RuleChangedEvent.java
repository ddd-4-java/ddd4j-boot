package io.ddd4j.boot.qlexpress.rule;

import java.time.LocalDateTime;

/**
 * 规则变更应用事件。
 */
public final class RuleChangedEvent {

    private final String ruleId;
    private final String ruleCode;
    private final Operation operation;
    private final LocalDateTime occurredAt;

    /**
     * 记录发生变更的规则及操作时间。
     * @param ruleId 规则标识
     * @param ruleCode 规则业务编码
     * @param operation 本次规则变更类型
     * @param occurredAt 变更发生时间
     */
    public RuleChangedEvent(String ruleId, String ruleCode, Operation operation, LocalDateTime occurredAt) {
        this.ruleId = ruleId;
        this.ruleCode = ruleCode;
        this.operation = operation;
        this.occurredAt = occurredAt;
    }

    /** @return 规则标识 */
    public String ruleId() {
        return ruleId;
    }

    /** @return 规则业务编码 */
    public String ruleCode() {
        return ruleCode;
    }

    /** @return 变更类型 */
    public Operation operation() {
        return operation;
    }

    /** @return 事件时间 */
    public LocalDateTime occurredAt() {
        return occurredAt;
    }

    /** 规则生命周期中的变更类型。 */
    public enum Operation {
        /** 规则已创建。 */
        CREATED,
        /** 规则内容已更新。 */
        UPDATED,
        /** 规则已删除。 */
        DELETED,
        /** 规则已启用。 */
        ENABLED,
        /** 规则已停用。 */
        DISABLED
    }

    /**
     * @param rule 规则定义
     * @param operation 本次规则变更类型
     * @return 包含当前规则标识与操作的变更事件
     */
    public static RuleChangedEvent of(RuleDefinition rule, Operation operation) {
        return new RuleChangedEvent(rule.getId(), rule.getCode(), operation, LocalDateTime.now());
    }
}
