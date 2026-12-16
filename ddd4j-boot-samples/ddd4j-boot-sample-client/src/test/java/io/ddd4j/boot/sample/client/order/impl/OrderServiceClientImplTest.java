package io.ddd4j.boot.sample.client.order.impl;

import io.ddd4j.boot.sample.client.order.dto.response.OrderResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OrderServiceClientImplTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final OrderServiceClientImpl client = new OrderServiceClientImpl(builder.build(), "https://orders.test");

    @ParameterizedTest
    @ValueSource(ints = {0, 200})
    void readsOrderForBothSuccessCodes(int code) {
        String body = "{\"code\":" + code + ",\"data\":{\"id\":42,\"orderNo\":\"ORD-42\"}}";
        server.expect(requestTo("https://orders.test/api/orders/42"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        OrderResponse order = client.getOrderById(42L);

        assertThat(order.getId()).isEqualTo(42L);
        assertThat(order.getOrderNo()).isEqualTo("ORD-42");
        server.verify();
    }

    @Test
    void retainsCustomErrorCodeAndMessage() {
        server.expect(requestTo("https://orders.test/api/orders/42"))
                .andRespond(withSuccess("{\"code\":\"ORDER_MISSING\",\"msg\":\"订单不存在\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getOrderById(42L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("ORDER_MISSING")
                .hasMessageContaining("订单不存在");
        server.verify();
    }

    @Test
    void rejectsEmptyResponse() {
        server.expect(requestTo("https://orders.test/api/orders/42")).andRespond(withSuccess());

        assertThatThrownBy(() -> client.getOrderById(42L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("响应为空");
        server.verify();
    }
}
