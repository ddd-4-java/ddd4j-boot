#!/usr/bin/env python3
"""从已打包的示例验证 HTTP 契约。只连接本脚本启动的本机服务。"""
import http.client
import json
import os
import re
import secrets
import signal
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from urllib.parse import urlencode

HERE = Path(__file__).resolve().parent
CASES = (("mybatis", "local"), ("jpa", "shiro"), ("mybatisplus", "satoken"), ("r2dbc", "local"))
INTERRUPTED = 0


def request_stop(signum, frame):
    # 不在创建子进程或回收容器的途中抛异常。
    global INTERRUPTED
    INTERRUPTED = signum


def check_running(process):
    if INTERRUPTED:
        raise RuntimeError("已中断")
    if process.poll() is not None:
        raise RuntimeError(f"启动脚本提前退出（{process.returncode}），请单独运行 run-catalog.sh 检查")


def wait_for_port(process, log):
    # 由服务端申请空闲端口，避免在探测和启动之间误连其他服务。
    deadline = time.monotonic() + 150
    while time.monotonic() < deadline:
        check_running(process)
        output = log.read_bytes()
        match = re.search(rb"(?:Tomcat|Netty) started on port(?:\(s\))?[: ]+(\d+)", output)
        if match and b"Started " in output and b"CatalogApplication in " in output:
            return int(match.group(1))
        time.sleep(0.25)
    raise RuntimeError("等待示例启动超时，请检查 Docker 和 MySQL 8.4 镜像")


def stop(process, run_id):
    if process.poll() is not None:
        return
    process.terminate()  # 让 run-catalog.sh 的 EXIT 回收 Java 进程、容器和临时卷。
    try:
        process.wait(timeout=60)
    except subprocess.TimeoutExpired:
        os.killpg(process.pid, signal.SIGKILL)
        process.wait()
        # Docker 容器不在本地进程组中。放弃 shell 后只停止这次启动的临时数据库。
        selector = "label=io.ddd4j.boot.catalog=" + run_id
        ids = subprocess.check_output(
            ["docker", "ps", "-q", "--no-trunc", "--filter", selector],
            text=True, timeout=30).splitlines()
        if ids:
            if len(ids) != 1 or not re.fullmatch(r"[0-9a-f]{64}", ids[0]):
                raise RuntimeError("清理超时，无法唯一确定临时容器") from None
            subprocess.run(["docker", "stop", "--time", "10", ids[0]],
                           check=True, timeout=40, stdout=subprocess.DEVNULL)
        raise RuntimeError("启动脚本清理超时，已检查本次临时容器") from None


def check_fields(data, **expected):
    for name, value in expected.items():
        # MVC 可能将 Long 类型的金额编码为字符串。
        if not isinstance(data, dict) or str(data.get(name)) != str(value):
            raise RuntimeError(f"{name} 未返回预期值 {value}")


def verify(process, port, adapter, auth, env):
    session = {}

    def call(path, status, body=None, *, tenant="shop-a", key=None, form=None):
        check_running(process)
        headers = {"X-Tenant-Id": tenant, **session}
        if key:
            headers["Idempotency-Key"] = key
        if form is not None:
            headers["Content-Type"] = "application/x-www-form-urlencoded"
            body = urlencode(form)
        elif body is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(body)
        method = "GET" if body is None else "POST"
        client = http.client.HTTPConnection("127.0.0.1", port, timeout=20)
        try:
            client.request(method, path, body, headers)
            response = client.getresponse()
            content = response.read()
        finally:
            client.close()
        if response.status != status:
            raise RuntimeError(f"{method} {path} 预期 HTTP {status}，实际 {response.status}")
        if status >= 400 or not content:
            return None
        payload = json.loads(content)
        if adapter == "r2dbc":
            return payload
        check_fields(payload, code=200)
        return payload.get("data")

    def login(username, password):
        session.clear()
        result = call("/auth/login", 200, form={"username": username, "password": password})
        token = result.get("token") if isinstance(result, dict) else None
        if not isinstance(token, str) or not token.strip():
            raise RuntimeError("登录响应缺少令牌")
        if auth == "shiro":
            session["Authorization"] = "Bearer " + token
        else:
            session["satoken"] = token
        check_fields(call("/auth/me", 200), loginId=username, tenantId="shop-a")

    goods_path = "/api/goods/LUNCH"
    goods = {"spuName": "Lunch", "skuCode": "S1", "skuName": "Weekday", "salePriceCent": 1250, "shopId": 7}
    if auth != "local":
        call(goods_path, 401)
        login("alice", env["CATALOG_READER_PASSWORD"])
        call(goods_path, 403, goods)
        login("writer", env["CATALOG_WRITER_PASSWORD"])

    call(goods_path, 201, goods)
    order = "/api/orders/T001"
    items = {"shopId": 7, "items": [{"skuCode": "S1", "quantity": 2}]}
    check_fields(call(order, 201, items), grossAmountCent=2500, orderState="AWAITING_PAYMENT")
    call(order, 404 if auth == "local" else 403, tenant="shop-b")

    payment = order + "/payment"
    amount = {"paidAmountCent": 2500}
    key = "checkout-T001"
    call(payment, 400, amount)
    for _ in range(2):
        check_fields(call(payment, 200, amount, key=key), paidAmountCent=2500, fulfillmentState="PENDING")
    call(payment, 409, {"paidAmountCent": 2501}, key=key)
    call(payment, 409, amount, key="another-checkout")
    check_fields(call(order + "/fulfill", 200, {}), fulfillmentState="FULFILLED")
    check_fields(call(payment, 200, amount, key=key), fulfillmentState="PENDING")
    check_fields(call(order, 200), fulfillmentState="FULFILLED")

    if adapter == "mybatis":
        view = "/orders/catalog/orders/P001"
        project = "/orders/catalog/projections/orders/P001"
        call(view, 201, items)
        call(view, 404)
        call(project, 404, {}, tenant="shop-b")
        call(project, 200, {})
        check_fields(call(view, 200), grossAmountCent=2500)
        call(view, 404, tenant="shop-b")
    if auth != "local":
        call("/auth/logout", 200, {})
        call(goods_path, 401)


def run(adapter, auth):
    # 不继承宿主的 Spring 配置、外部数据源、Java 参数或账号。
    env = {k: v for k, v in os.environ.items()
           if k in ("PATH", "HOME", "JAVA_HOME", "LANG", "XDG_RUNTIME_DIR") or k.startswith("DOCKER_")}
    env.update(SERVER_PORT="0", CATALOG_READER_PASSWORD=secrets.token_hex(24),
               CATALOG_WRITER_PASSWORD=secrets.token_hex(24))
    with tempfile.TemporaryDirectory() as work:
        env.update(TMPDIR=work, CATALOG_RUN_ID=secrets.token_hex(16))
        log = Path(work) / "application.log"
        with log.open("wb") as output:
            process = subprocess.Popen(["bash", str(HERE / "run-catalog.sh"), adapter, auth],
                                       cwd=work, env=env, start_new_session=True,
                                       stdout=output, stderr=subprocess.STDOUT)
            try:
                verify(process, wait_for_port(process, log), adapter, auth, env)
                check_running(process)
            finally:
                stop(process, env["CATALOG_RUN_ID"])


def main():
    for sig in (signal.SIGINT, signal.SIGTERM, signal.SIGHUP):
        signal.signal(sig, request_stop)
    for module in ("ddd4j-boot-sample-catalog", "ddd4j-boot-sample-catalog-webflux"):
        if not (HERE / module / "target" / (module + ".jar")).is_file():
            print(f"缺少 {module}.jar，请先完成 Maven package", file=sys.stderr)
            return 1
    for adapter, auth in CASES:
        try:
            run(adapter, auth)
        except RuntimeError as failure:
            print(f"FAIL {adapter}/{auth} {failure}", file=sys.stderr)
            return 128 + INTERRUPTED if INTERRUPTED else 1
        except (OSError, http.client.HTTPException, ValueError, subprocess.SubprocessError) as failure:
            # 请求头和响应内容可能含凭据，只报告异常类型。
            print(f"FAIL {adapter}/{auth} {type(failure).__name__}", file=sys.stderr)
            return 1
        if INTERRUPTED:
            return 128 + INTERRUPTED
        print(f"PASS {adapter}/{auth}", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
