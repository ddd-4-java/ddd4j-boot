/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.hiwepy.boot.sample.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;


/** 新增示例的输入数据。 */
@Schema(description = "xxx数据传输对象")

public class DemoNewDTO {

    @Schema(description = "xx名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "名称必填")
    private String name;

    @Schema(description = "xx描述", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "描述必填")
    private String text;

    /** {@return 名称} */
    public String getName() {
        return name;
    }

    /**
     * 设置名称。
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return 文本内容} */
    public String getText() {
        return text;
    }

    /**
     * 设置文本内容。
     * @param text 文本内容
     */
    public void setText(String text) {
        this.text = text;
    }

}
