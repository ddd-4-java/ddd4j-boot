/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.repository;

import io.ddd4j.boot.sample.entity.MyEvent;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import org.springframework.data.mongodb.repository.Tailable;
import reactor.core.publisher.Flux;

/**
 * https://blog.51cto.com/liukang/2090198
 */
public interface MyEventRepository extends ReactiveMongoRepository<MyEvent, Long> { // 1

    /** {@return 按条件查询得到的事件流} */
    @Tailable
        // 1
    Flux<MyEvent> findBy(); // 2

}
