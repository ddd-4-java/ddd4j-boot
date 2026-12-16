package io.ddd4j.boot.qlexpress.rule;

import java.util.List;
import java.util.Optional;

/**
 * 规则持久化 SPI。业务系统可以用 JPA、MyBatis 或远程配置中心替换默认实现。
 */
public interface RuleRepository {

    /**
     * @param rule 规则定义
     * @return 持久化后的规则定义
     */
    RuleDefinition save(RuleDefinition rule);

    /**
     * @param id 规则标识
     * @return 对应标识的规则，未找到时为空
     */
    Optional<RuleDefinition> findById(String id);

    /**
     * @param code 规则业务编码
     * @return 对应业务编码的规则，未找到时为空
     */
    Optional<RuleDefinition> findByCode(String code);

    /** @return 当前仓储中的所有规则 */
    List<RuleDefinition> findAll();

    /**
     * 按标识删除规则。
     * @param id 规则标识
     */
    void deleteById(String id);
}
