/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.mapper;

import io.ddd4j.boot.sample.entity.DemoEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 示例实体映射接口。 */
@Mapper
public interface DemoMapper extends BaseMapper<DemoEntity> {


}
