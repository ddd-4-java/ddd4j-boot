/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.repository;

import io.ddd4j.boot.sample.entity.User;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/** 用户仓储。 */
public interface UserRepository extends ReactiveCrudRepository<User, String> {  // 1

    /**
     * {@return 匹配指定用户名的用户}
     * @param username 用户名
     */
    Mono<User> findByUsername(String username);     // 2

    /**
     * {@return 按用户名删除的记录数}
     * @param username 用户名
     */
    Mono<Long> deleteByUsername(String username);

}
