package io.ddd4j.boot.qlexpress.rule;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Boot 规则管理使用的可持久化规则定义。
 */
public class RuleDefinition implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 标识。 */
    private String id;
    /** 编码。 */
    private String code;
    /** 名称。 */
    private String name;
    /** 规则表达式。 */
    private String expression;
    /** 说明。 */
    private String description;
    /** 规则类型。 */
    private RuleType type;
    /** 启用标志。 */
    private Boolean enabled = true;
    /** 规则优先级。 */
    private Integer priority = 0;
    /** 创建时间。 */
    private LocalDateTime createdAt;
    /** 更新时间。 */
    private LocalDateTime updatedAt;

    /** 创建可逐项赋值的规则定义。 */
    public RuleDefinition() {
    }

    /**
     * 根据持久化字段还原规则定义。
     * @param id 标识
     * @param code 编码
     * @param name 名称
     * @param expression 规则表达式
     * @param description 说明
     * @param type 规则类型
     * @param enabled 启用标志
     * @param priority 规则优先级
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     */
    public RuleDefinition(String id, String code, String name, String expression, String description,
                          RuleType type, Boolean enabled, Integer priority,
                          LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.expression = expression;
        this.description = description;
        this.type = type;
        this.enabled = enabled;
        this.priority = priority;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /** {@return 标识} */
    public String getId() {
        return id;
    }

    /**
     * 设置标识。
     * @param id 标识
     */
    public void setId(String id) {
        this.id = id;
    }

    /** {@return 编码} */
    public String getCode() {
        return code;
    }

    /**
     * 设置编码。
     * @param code 编码
     */
    public void setCode(String code) {
        this.code = code;
    }

    /** {@return 名称} */
    public String getName() {
        return name;
    }

    /**
     * 设置名称。
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return 规则表达式} */
    public String getExpression() {
        return expression;
    }

    /**
     * 设置规则表达式。
     * @param expression 规则表达式
     */
    public void setExpression(String expression) {
        this.expression = expression;
    }

    /** {@return 说明} */
    public String getDescription() {
        return description;
    }

    /**
     * 设置说明。
     * @param description 说明
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /** {@return 规则类型} */
    public RuleType getType() {
        return type;
    }

    /**
     * 设置规则类型。
     * @param type 规则类型
     */
    public void setType(RuleType type) {
        this.type = type;
    }

    /** {@return 启用标志} */
    public Boolean getEnabled() {
        return enabled;
    }

    /**
     * 设置启用标志。
     * @param enabled 启用标志
     */
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    /** {@return 规则优先级} */
    public Integer getPriority() {
        return priority;
    }

    /**
     * 设置规则优先级。
     * @param priority 规则优先级
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    /** {@return 创建时间} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间。
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** {@return 更新时间} */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间。
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /** {@return 用于组装规则定义的新构建器} */
    public static Builder builder() {
        return new Builder();
    }

    /** 按字段构建规则定义。 */
    public static class Builder {
        private String id;
        private String code;
        private String name;
        private String expression;
        private String description;
        private RuleType type;
        private Boolean enabled = true;
        private Integer priority = 0;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 标识
         */
        public Builder id(String value) {
            id = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 编码
         */
        public Builder code(String value) {
            code = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 名称
         */
        public Builder name(String value) {
            name = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 规则表达式
         */
        public Builder expression(String value) {
            expression = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 说明
         */
        public Builder description(String value) {
            description = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 规则类型
         */
        public Builder type(RuleType value) {
            type = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 启用标志
         */
        public Builder enabled(Boolean value) {
            enabled = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 规则优先级
         */
        public Builder priority(Integer value) {
            priority = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 创建时间
         */
        public Builder createdAt(LocalDateTime value) {
            createdAt = value;
            return this;
        }

        /**
         * {@return 当前构建器，可继续设置其他规则属性}
         * @param value 更新时间
         */
        public Builder updatedAt(LocalDateTime value) {
            updatedAt = value;
            return this;
        }

        /** {@return 由当前字段构建的规则定义} */
        public RuleDefinition build() {
            return new RuleDefinition(id, code, name, expression, description, type, enabled, priority, createdAt, updatedAt);
        }
    }

    /** {@return 仅在启用标志为真时返回真} */
    public boolean isAvailable() {
        return Boolean.TRUE.equals(enabled);
    }
}
