package io.ddd4j.boot.sample.reactive;

import io.ddd4j.boot.sample.reactive.auth.ReactiveSessionContract;
import org.springframework.http.HttpHeaders;

class ReactiveShiroApplicationTest extends ReactiveSessionContract {
    ReactiveShiroApplicationTest() {
        super(ReactiveShiroApplication.class, HttpHeaders.AUTHORIZATION, "Bearer ");
    }
}
