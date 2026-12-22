# 应用服务的原生调用日志与失败响应

引入本线的 ddd4j-boot-bom 后添加以下依赖。宿主需要具备 3.0.x 的调用契约。

```xml
<dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-extension-catchlog</artifactId>
</dependency>
```

在 Spring 管理的应用服务公开方法或类上标注 `io.ddd4j.annotation.invocation.CatchAndLog`。从另一个 Bean 经代理调用。类内自调用不触发代理。可运行示例见 [CatalogNameLookup](../../ddd4j-boot-samples/ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/CatalogNameLookup.java)。

* 同步返回 `R<T>` 时，业务错误保留错误码，空码使用 FAIL，其他运行异常使用 SERVER_ERROR。业务异常的消息必须适合向客户端展示。
* 默认不转换认证、授权、幂等、取消、受检异常和不支持的返回类型。流式返回值原样传递，切面耗时只覆盖方法调用，不包含后续订阅。需要重试、消息重投或事务传播的场合，应将标记放在最外层同步边界，保留内部异常信号。
* 通过 `InvocationExceptionTranslator` 返回 Optional.empty() 可要求继续抛出。通过 `InvocationResponseHandler` 自定义映射。返回值必须与方法声明相容。
* `ddd4j.catchlog.enabled=false` 可关闭。请求和响应日志默认关闭，开启 log-request 和 log-response 也只输出方法与类型。log-duration、log-exception 默认开启，slow-threshold 默认 1s。异常栈只写服务端日志，请勿把凭据写入异常。
* 已有 COLA 使用方继续使用原来的类和 `ddd4j.cola.enabled`。旧模块仍在 Reactor 中编译、测试和审计，禁止随原生框架发布。迁移时显式替换注解、异常与响应类型，不对同一服务混用两种标记。旧响应中的字符串错误码和 success 字段需要在接口边界适配，不能直接把旧 JSON 契约换成 R。

## 本地回归

在仓库根执行，数据库用例需要 Docker。

```bash
./mvnw -pl :ddd4j-boot-extension-catchlog,:ddd4j-boot-extension-cola -am clean verify
./mvnw -pl :ddd4j-boot-sample-webmvc -am -Dtest=CatalogApplicationTest -Dsurefire.failIfNoSpecifiedTests=false test
```

旧扩展保留 Java 类型和真实代理。测试分别覆盖 MVC 异常映射与服务层回滚。只安装原生扩展的消费者不需要 Alibaba COLA。
