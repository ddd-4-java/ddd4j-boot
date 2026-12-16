package io.ddd4j.boot.sample.app.order.mapper;

import io.ddd4j.boot.sample.app.order.command.CreateOrderCommand;
import io.ddd4j.boot.sample.app.order.dto.OrderDTO;
import io.ddd4j.boot.sample.domain.order.model.aggregate.Order;
import io.ddd4j.boot.sample.domain.order.model.vo.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderMapperTest {

    @Test
    void generatedImplementationKeepsItsPublicConstructorAndListContract() throws ReflectiveOperationException {
        Class<?> implementation = OrderMapper.INSTANCE.getClass();
        assertThat(implementation.getName()).isEqualTo(OrderMapper.class.getName() + "Impl");
        OrderMapper mapper = (OrderMapper) implementation.getConstructor().newInstance();
        assertThat(mapper.toDTOList(null)).isNull();
        assertThat(mapper.toDTOList(Collections.emptyList())).isEmpty();
    }

    @Test
    void mapsPaidOrderWithAddressAndItemTotals() {
        CreateOrderCommand.OrderItemCommand item = new CreateOrderCommand.OrderItemCommand();
        item.setProductId("SKU-42");
        item.setProductName("示例商品");
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("19.90"));
        CreateOrderCommand.AddressCommand address = new CreateOrderCommand.AddressCommand();
        address.setProvince("浙江省");
        address.setCity("杭州市");
        address.setDistrict("西湖区");
        address.setDetail("示例路 1 号");
        CreateOrderCommand command = new CreateOrderCommand();
        command.setUserId(7L);
        command.setShippingAddress(address);
        command.setItems(Collections.singletonList(item));

        Order order = OrderMapper.INSTANCE.toDomain(command, "ORD-42");
        order.setId(42L);
        order.pay("CARD");
        List<OrderDTO> results = OrderMapper.INSTANCE.toDTOList(Collections.singletonList(order));

        assertThat(results).hasSize(1);
        OrderDTO result = results.get(0);
        assertThat(result.getId()).isEqualTo(42L);
        assertThat(result.getOrderNo()).isEqualTo("ORD-42");
        assertThat(result.getUserId()).isEqualTo(7L);
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(result.getTotalAmount()).isEqualByComparingTo("39.80");
        assertThat(result.getCurrency()).isEqualTo("CNY");
        assertThat(result.getShippingAddress().getFullAddress()).isEqualTo("浙江省杭州市西湖区示例路 1 号");
        assertThat(result.getItems()).hasSize(1);
        assertThat(result.getItems().get(0).getProductId()).isEqualTo("SKU-42");
        assertThat(result.getItems().get(0).getTotalPrice()).isEqualByComparingTo("39.80");
    }
}
