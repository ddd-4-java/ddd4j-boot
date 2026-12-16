package io.ddd4j.boot.sample.order.domain.repository;

import io.ddd4j.boot.sample.order.domain.model.aggregate.Order;

import java.util.List;
import java.util.Optional;

/**
 * 订单仓储接口（领域层）
 */
public interface OrderRepository {

    /**
     * 保存订单
     *
     * @param order 订单
     * @return 保存后的对象
     */
    Order save(Order order);

    /**
     * 根据ID查询订单
     *
     * @param id 实体标识
     * @return 按标识查到的对象，未找到时为空
     */
    Optional<Order> findById(Long id);

    /**
     * 根据订单号查询订单
     *
     * @param orderNo 订单号
     * @return 按订单号查到的订单，未找到时为空
     */
    Optional<Order> findByOrderNo(String orderNo);

    /**
     * 根据用户ID查询订单列表
     *
     * @param userId 用户标识
     * @return 该用户的订单列表
     */
    List<Order> findByUserId(Long userId);

    /**
     * 根据查询条件查询订单列表（分页）
     *
     * @param query 查询条件
     * @return 满足查询条件的订单列表
     */
    List<Order> findByQuery(OrderQuery query);

    /**
     * 根据查询条件统计订单数量
     *
     * @param query 查询条件
     * @return 符合条件的订单总数
     */
    long countByQuery(OrderQuery query);

    /**
     * 删除订单
     *
     * @param id 实体标识
     */
    void delete(Long id);
}

