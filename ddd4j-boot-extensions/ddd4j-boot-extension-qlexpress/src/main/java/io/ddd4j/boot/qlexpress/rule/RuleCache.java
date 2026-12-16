package io.ddd4j.boot.qlexpress.rule;

/**
 * 规则缓存 SPI。
 */
public interface RuleCache {

    /**
     * {@return 按业务编码缓存的规则，未命中时返回 {@code null}}
     * @param code 规则业务编码
     */
    RuleDefinition get(String code);

    /**
     * 按业务编码缓存规则定义。
     * @param code 规则业务编码
     * @param rule 规则定义
     */
    void put(String code, RuleDefinition rule);

    /**
     * 移除指定业务编码的规则缓存。
     * @param code 规则业务编码
     */
    void evict(String code);

    /** 清空规则缓存。 */
    void clear();
}
