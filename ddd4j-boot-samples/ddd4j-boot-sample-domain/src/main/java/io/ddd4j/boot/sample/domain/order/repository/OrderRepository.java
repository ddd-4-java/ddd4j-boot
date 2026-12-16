package io.ddd4j.boot.sample.domain.order.repository;

import io.ddd4j.boot.sample.domain.order.model.aggregate.Order;

import java.util.List;
import java.util.Optional;

/**
 * 订单仓储接口（领域层）
 */
public interface OrderRepository {

    /**
     * 保存订单
     *
     * @param order 订单聚合
     * @return 保存后的订单
     */
    Order save(Order order);

    /**
     * 根据ID查询订单
     *
     * @param id 订单标识
     * @return 对应的订单，不存在时为空
     */
    Optional<Order> findById(Long id);

    /**
     * 根据订单号查询订单
     *
     * @param orderNo 订单号
     * @return 订单号对应的订单，不存在时为空
     */
    Optional<Order> findByOrderNo(String orderNo);

    /**
     * 根据用户ID查询订单列表
     *
     * @param userId 下单用户标识
     * @return 指定用户的订单列表
     */
    List<Order> findByUserId(Long userId);

    /**
     * 根据查询条件查询订单列表（分页）
     *
     * @param query 订单查询条件
     * @return 符合条件的订单列表
     */
    List<Order> findByQuery(OrderQuery query);

    /**
     * 根据查询条件统计订单数量
     *
     * @param query 订单查询条件
     * @return 符合条件的订单总数
     */
    long countByQuery(OrderQuery query);

    /**
     * 删除订单
     *
     * @param id 订单标识
     */
    void delete(Long id);
}

