/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.hiwepy.boot.sample.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.hiwepy.boot.sample.entity.DemoEntity;
import org.apache.ibatis.annotations.Mapper;

/** 示例实体映射接口。 */
@Mapper
public interface DemoMapper extends BaseMapper<DemoEntity> {


}
