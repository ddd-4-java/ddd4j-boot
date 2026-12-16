/**
 * <p>订单服务的同步 HTTP 客户端。调用方通过
 * {@link io.ddd4j.boot.sample.client.order.api.OrderServiceClient} 提交请求并接收订单数据。</p>
 *
 * <h2>请求与响应</h2>
 * <p>创建订单时提交用户、地址和商品明细。分页查询可按用户、订单状态、创建时间和金额筛选。
 * 客户端使用独立的请求和响应对象，调用方无需引入订单聚合或仓储实现。</p>
 *
 * <h2>服务连接</h2>
 * <p>通过 {@code order.service} 配置服务地址和超时时间，具体配置见
 * {@link io.ddd4j.boot.sample.client.order.config.OrderClientProperties}。</p>
 *
 * @author DDD4J
 * @since 1.0.0
 */
package io.ddd4j.boot.sample.client.order;

