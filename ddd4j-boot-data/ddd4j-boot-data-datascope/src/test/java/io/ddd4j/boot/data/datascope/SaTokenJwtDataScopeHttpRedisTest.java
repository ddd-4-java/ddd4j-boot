package io.ddd4j.boot.data.datascope;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {
        "ddd4j.auth.satoken.authentication-mode=jwt-simple",
        "ddd4j.auth.satoken.jwt-secret-key=local-data-scope-test-signing-secret-over-32-bytes",
        "ddd4j.auth.satoken.jwt-issuer=orders",
        "ddd4j.auth.satoken.jwt-audience=shop"
})
class SaTokenJwtDataScopeHttpRedisTest extends SaTokenDataScopeHttpRedisTest {
}
