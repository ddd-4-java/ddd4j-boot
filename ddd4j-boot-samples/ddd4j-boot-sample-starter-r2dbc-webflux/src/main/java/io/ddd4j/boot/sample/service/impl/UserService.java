/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.boot.sample.service.impl;

import io.ddd4j.boot.sample.entity.User;
import io.ddd4j.boot.sample.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** 用户服务。 */
@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    /**
     * 保存或更新。 如果传入的user没有id属性，由于username是unique的，在重复的情况下有可能报错，
     * 这时找到以保存的user记录用传入的user更新它。
     *
     * @param user 用户
     * @return 保存后的对象
     */
    public Mono<User> save(User user) {
        return userRepository.save(user).onErrorResume(e -> // 1
                userRepository.findByUsername(user.getUsername()) // 2
                        .flatMap(originalUser -> { // 4
                            user.setId(originalUser.getId());
                            return userRepository.save(user); // 3
                        }));
    }

    /**
     * {@return 按用户名删除的记录数}
     * @param username 用户名
     */
    public Mono<Long> deleteByUsername(String username) {
        return userRepository.deleteByUsername(username);
    }

    /**
     * {@return 匹配指定用户名的用户}
     * @param username 用户名
     */
    public Mono<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    /** {@return 全部符合条件的记录} */
    public Flux<User> findAll() {
        return userRepository.findAll();
    }
}