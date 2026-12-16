/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.hiwepy.boot.sample.web.vo;

import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.multipart.MultipartFile;

/** 示例视图模型。 */
@Schema(description = "xxx数据传输对象")
public class DemoVo {

    @Schema(description = "xxID", requiredMode = Schema.RequiredMode.REQUIRED)
    private String id;
    @Schema(description = "xx名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "名称必填")
    private String name;
    @Schema(description = "xx描述", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "描述必填")
    private String text;
    @Schema(description = "文件")
    @NotNull
    private MultipartFile file;

    /** {@return 实体标识} */
    public String getId() {
        return id;
    }

    /**
     * 设置实体标识。
     * @param id 实体标识
     */
    public void setId(String id) {
        this.id = id;
    }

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

    /** {@return 上传文件} */
    public MultipartFile getFile() {
        return file;
    }

    /**
     * 设置上传文件。
     * @param file 上传文件
     */
    public void setFile(MultipartFile file) {
        this.file = file;
    }

}
