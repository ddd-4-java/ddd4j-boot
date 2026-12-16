/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.entity;

import io.ddd4j.core.ddd.model.Entity;

/** 示例实体。 */
public class DemoEntity implements Entity<Long> {

    @Override
    public Long id() {
        return Long.valueOf(id);
    }

    private static final long serialVersionUID = 6189820231775242317L;

    /** 可转换为长整型的记录标识。 */
    private String id;

    /** 记录名称。 */
    private String name;

    /** 记录正文。 */
    private String text;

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

}
