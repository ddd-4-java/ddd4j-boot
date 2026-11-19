# Sa-Token 认证授权接入指南

## 能力概览

- 集成组件：`ddd4j-boot-auth/ddd4j-boot-auth-satoken`
- 自动配置注册：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `SaTokenEnhanceAutoConfiguration`
- 扩展工具：`StpKit` 提供扩展载荷读取与类型转换、`SaTempKit` 提供临时授权码能力

## 快速接入

引入 `io.ddd4j.boot:ddd4j-boot-auth-satoken`，并通过 `ddd4j-boot-bom` 管理版本。
应用负责校验凭据，成功后使用 `SubjectKit.getSubject().login(AuthRequest)` 创建会话。
注册业务的 `SubjectDataProvider` Bean 后，原生 Sa-Token 角色和权限注解共用该数据。
应用可以提供自己的 `StpInterface` Bean 接管原生检查。

```yaml
ddd4j:
  auth:
    satoken:
      enabled: true
      annotation-interceptor-enabled: true
      token-namespace: orders
      login-type: customer
      token-ttl-seconds: 1800
      active-timeout-seconds: 600
      authentication-mode: jwt-simple
      jwt-secret-key: ${ORDERS_JWT_SECRET}
      jwt-issuer: orders
      jwt-audience: orders-web
sa-token:
  token-prefix: Bearer
  is-read-cookie: false
```

客户端使用 `orders-token: Bearer <token>` 提交凭证。JWT Simple 的密钥至少为 32 个 UTF-8 字节。
`enabled` 默认为关闭。启用时，Ddd4j 命名空间、TTL 和模式覆盖对应的原生配置，
`sa-token.*` 继续管理请求取值、Cookie 和其他原生选项。应用提供 `StpLogic` Bean 时由该实例接管。

`annotation-interceptor-enabled` 默认为关闭。开启后 Servlet 应用使用内置注解拦截器。
已经通过 `WebMvcConfigurer` 手工注册 Sa-Token 拦截器的应用可保持默认值。

需要 Redis 持久化时可引入 `cn.dev33:sa-token-redis-jackson` 并设置 `spring.data.redis.*`，
也可由应用提供 `SaTokenDao`。RedisTemplate 更新值并保留 TTL 的路径要求 Redis 6.0 或更高版本。

## 载荷读取示例

```java
String userId = StpKit.getUserIdAsString();
Long orgId = StpKit.getOrgIdAsLong();
String roleId = StpKit.getRoleIdAsString();
```

## 临时授权码（一次性 Token）

- 校验逻辑由上游 `ddd4j-auth-satoken` 的 `SaTempKit` 提供
- 典型使用：签发临时码用于敏感操作确认，后端校验通过后立即失效

## HTTP 鉴权响应

- 未登录、凭证失效及无有效会话的刷新返回 HTTP 401。
- 已登录但角色或权限不足返回 HTTP 403。
- 响应继续使用 `R` 格式。应用可用自己的 `SaTokenExceptionHandler` Bean 接管。

## 最佳实践

- 所有鉴权受保护的接口统一走 Sa-Token 拦截；在业务层通过 `StpUtil`/`StpKit` 读取上下文信息
- 对 JWT 载荷的扩展键使用 `SaConstants` 约定字段，避免语义不一致
- 对管理端/移动端区分 `deviceType`，用于风控与日志聚合
