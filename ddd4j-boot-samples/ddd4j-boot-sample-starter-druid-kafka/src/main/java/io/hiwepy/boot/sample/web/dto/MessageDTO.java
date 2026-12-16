package io.hiwepy.boot.sample.web.dto;

import lombok.Data;
import lombok.experimental.Accessors;

/** 消息传输对象。 */
@Data
@Accessors(chain = true)
public class MessageDTO {

    private String topic;
    private String tag;
    private String key;
    private String body;

}
