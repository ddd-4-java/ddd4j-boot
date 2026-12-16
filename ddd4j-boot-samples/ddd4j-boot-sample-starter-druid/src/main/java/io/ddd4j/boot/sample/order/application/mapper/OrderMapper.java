package io.ddd4j.boot.sample.order.application.mapper;

import io.ddd4j.boot.sample.order.application.command.CreateOrderCommand;
import io.ddd4j.boot.sample.order.application.dto.OrderDTO;
import io.ddd4j.boot.sample.order.domain.model.aggregate.Order;
import io.ddd4j.boot.sample.order.domain.model.entity.OrderItem;
import io.ddd4j.boot.sample.order.domain.model.vo.Address;
import io.ddd4j.boot.sample.order.domain.model.vo.Money;

import java.util.List;
import java.util.Objects;

/**
 * 订单对象映射器
 */
public interface OrderMapper {

    /** 订单映射器实例。 */
    OrderMapper INSTANCE = new OrderMapper() {
    };

    /**
     * 命令转领域对象
     *
     * @param command 用例命令
     * @param orderNo 订单号
     * @return 从持久化数据还原的领域对象
     */
    default Order toDomain(CreateOrderCommand command, String orderNo) {
        List<OrderItem> items = command.getItems().stream()
                .map(item -> new OrderItem(
                        item.getProductId(),
                        item.getProductName(),
                        item.getQuantity(),
                        new Money(item.getUnitPrice(), item.getCurrency() != null ? item.getCurrency() : "CNY")
                ))
                .collect(java.util.stream.Collectors.toList());

        // 转换地址
        CreateOrderCommand.AddressCommand addrCmd = command.getShippingAddress();
        Address address = new Address(
                addrCmd.getProvince(),
                addrCmd.getCity(),
                addrCmd.getDistrict(),
                addrCmd.getDetail(),
                addrCmd.getZipCode()
        );

        return Order.create(orderNo, command.getUserId(), address, items);
    }

    /**
     * 领域对象转DTO
     *
     * @param order 订单
     * @return 订单传输对象
     */
    default OrderDTO toDTO(Order order) {
        if (order == null) {
            return null;
        }
        OrderDTO dto = new OrderDTO();
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setStatus(order.getStatus());
        dto.setStatusDescription(order.getStatus() != null ? order.getStatus().getDescription() : null);
        dto.setTotalAmount(order.getTotalAmount() != null ? order.getTotalAmount().amount() : null);
        dto.setCurrency(order.getTotalAmount() != null ? order.getTotalAmount().currency() : null);
        dto.setShippingAddress(toAddressDTO(order.getShippingAddress()));
        dto.setRemark(order.getRemark());
        dto.setPaidTime(order.getPaidTime());
        dto.setShippedTime(order.getShippedTime());
        dto.setDeliveredTime(order.getDeliveredTime());
        dto.setCreatedAt(order.getCreateTime());
        dto.setUpdatedAt(order.getUpdateTime());
        if (order.getItems() != null) {
            dto.setItems(order.getItems().stream()
                    .map(this::toItemDTO)
                    .collect(java.util.stream.Collectors.toList()));
        }
        return dto;
    }

    /**
     * 地址转DTO
     *
     * @param address 地址
     * @return 地址传输对象
     */
    default OrderDTO.AddressDTO toAddressDTO(Address address) {
        if (address == null) {
            return null;
        }
        OrderDTO.AddressDTO dto = new OrderDTO.AddressDTO();
        dto.setProvince(address.province());
        dto.setCity(address.city());
        dto.setDistrict(address.district());
        dto.setDetail(address.detail());
        dto.setZipCode(address.zipCode());
        dto.setFullAddress(address.getFullAddress());
        return dto;
    }

    /**
     * 订单项转DTO
     *
     * @param item 订单明细
     * @return 明细传输对象
     */
    default OrderDTO.OrderItemDTO toItemDTO(OrderItem item) {
        if (item == null) {
            return null;
        }
        OrderDTO.OrderItemDTO dto = new OrderDTO.OrderItemDTO();
        dto.setId(item.getId());
        dto.setProductId(item.getProductId());
        dto.setProductName(item.getProductName());
        dto.setQuantity(item.getQuantity());
        dto.setUnitPrice(item.getUnitPrice() != null ? item.getUnitPrice().amount() : null);
        dto.setTotalPrice(item.getTotalPrice() != null ? item.getTotalPrice().amount() : null);
        dto.setCurrency(item.getUnitPrice() != null ? item.getUnitPrice().currency() : null);
        return dto;
    }

    /**
     * 订单列表转DTO列表
     *
     * @param orders 订单集合
     * @return 订单传输对象列表
     */
    default List<OrderDTO> toDTOList(List<Order> orders) {
        if (Objects.isNull(orders)) {
            return null;
        }
        return orders.stream().map(this::toDTO).collect(java.util.stream.Collectors.toList());
    }
}
