package io.ddd4j.boot.sample.demo.domain.repository;

import io.ddd4j.boot.sample.demo.domain.model.entity.DemoEntity;

import java.util.List;
import java.util.Optional;

/**
 * Demo仓储接口（领域层）
 */
public interface DemoRepository {

    /**
     * 保存Demo
     *
     * @param entity 持久化对象
     * @return 保存后的对象
     */
    DemoEntity save(DemoEntity entity);

    /**
     * 根据ID查询Demo
     *
     * @param id 实体标识
     * @return 按标识查到的对象，未找到时为空
     */
    Optional<DemoEntity> findById(Long id);

    /**
     * 查询所有Demo
     *
     * @return 全部符合条件的记录
     */
    List<DemoEntity> findAll();

    /**
     * 删除Demo
     *
     * @param id 实体标识
     */
    void delete(Long id);
}

