package io.ddd4j.boot.sample.reactive;

import io.ddd4j.boot.sample.reactive.auth.ReactiveSessionContract;

class ReactiveSaTokenApplicationTest extends ReactiveSessionContract {
    ReactiveSaTokenApplicationTest() {
        super(ReactiveSaTokenApplication.class, "satoken", "");
    }
}
