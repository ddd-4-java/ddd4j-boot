# 用户分层示例

从 `UserController` 的注册和改名接口开始，沿着 `User`、`UserQuery` 和 `UserRepositoryImpl` 查看 MyBatis-Plus 如何保存和重新加载用户。领域对象按请求创建，Spring 装配控制器、仓储与 Mapper。

## 用内存库验证

在仓库根目录执行以下命令。测试使用 H2 的 MySQL 兼容模式，以应用默认配置启动非 Web 上下文，在独立内存库执行示例建表脚本，无需设置数据库凭据。

```sh
./mvnw -pl :ddd4j-boot-sample-layered -am clean verify
```

`UserRepositoryImplTest` 直接调用控制器，覆盖注册、按手机号查询、改名、禁用、重新读取与更新不存在的用户。此测试不启动 HTTP 端口，真实 MySQL 的驱动行为与 SQL 兼容性需要单独验证。

## 本地运行

1. 使用独立的 MySQL 测试库，表结构见 `src/main/resources/db/V1_0__sample_user.sql`。示例要求已有 `sample_user` 表。
2. 在本地运行环境配置 `SPRING_DATASOURCE_URL` 指向该测试库，使用 `SAMPLE_LAYERED_DB_USERNAME` 和 `SAMPLE_LAYERED_DB_PASSWORD` 提供访问凭据。请通过本机的安全配置注入，避免把凭据写进项目或命令历史。
3. 运行 `io.ddd4j.boot.sample.layered.SampleLayeredApplication`。默认端口为 8080。下列请求会向测试库新增用户，重复注册请换用不同的测试手机号。

```sh
curl -i -X POST http://localhost:8080/api/users \
  -H 'Content-Type: application/json' \
  -d '{"phone":"test-001","nickname":"初始昵称"}'
curl -i http://localhost:8080/api/users/phone/test-001
```

用返回的用户 ID 调用 `POST /api/users/{id}/rename` 并提供 JSON 请求体 `{"nickname":"更新昵称"}`，再调用 `POST /api/users/{id}/disable`。按手机号重新查询，确认昵称更新且 `status` 为 0。
