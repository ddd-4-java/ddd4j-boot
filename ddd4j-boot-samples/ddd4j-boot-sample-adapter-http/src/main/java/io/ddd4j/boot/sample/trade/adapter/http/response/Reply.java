package io.ddd4j.boot.sample.trade.adapter.http.response;

import tools.jackson.databind.JsonNode;
import lombok.Value;

/**
 * 框架适配层传输的 HTTP 状态码与 JSON。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class Reply {
    /**
     * HTTP 响应状态码。
     */
    private int status;
    /**
     * 待返回的 JSON 响应正文。
     */
    private JsonNode payload;

    /**
     * 获取序列化后的响应正文。
     *
     * @return 响应 JSON 正文
     */
    public String getBody() {
        return payload.toString();
    }

    /**
     * 将 HTTP 状态码与 JSON 正文组合为框架适配层的响应。
     *
     * @param status 返回给调用方的 HTTP 状态码
     * @param payload 待序列化的 JSON 正文
     */
    public Reply(final int status, final JsonNode payload) {
        this.status = status;
        this.payload = payload;
    }
}
