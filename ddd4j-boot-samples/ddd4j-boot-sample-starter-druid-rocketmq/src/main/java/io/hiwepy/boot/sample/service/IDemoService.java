package io.hiwepy.boot.sample.service;

import com.baomidou.mybatisplus.spring.service.IService;
import io.hiwepy.boot.sample.entity.DemoEntity;

/**
 * <p>
 * Demo示例表 服务类
 * </p>
 *
 * @author wandl
 * @since 2023-08-06
 */
public interface IDemoService extends IService<DemoEntity> {

    /**
     * 执行示例数据保存操作。
     * @param txId 事务标识
     * @param demo 示例对象
     */
    void doSave(String txId, DemoEntity demo);

}
