#!/usr/bin/env bash
# 只启动本次演示自己的临时 MySQL。宿主、数据卷和网络监听均随脚本退出清理。
set -euo pipefail

samples=$(cd "$(dirname "$0")" && pwd)
adapter=${1:-mybatis}
scenario=${2:-local}
usage() {
  echo "用法 $0 {jpa|mybatis|mybatisplus|r2dbc} [local|cqrs|shiro|satoken]" >&2
  exit 2
}
[[ $# -le 2 ]] || usage
case "$adapter" in
  r2dbc) module=ddd4j-boot-sample-webflux ;;
  jpa|mybatis|mybatisplus) module=ddd4j-boot-sample-webmvc ;;
  *) usage ;;
esac
auth=local
case "$scenario" in
  local) ;;
  cqrs) module+=-cqrs ;;
  shiro|satoken)
    : "${CATALOG_READER_PASSWORD:?请设置只读账号口令}"
    : "${CATALOG_WRITER_PASSWORD:?请设置写入账号口令}"
    auth=$scenario
    module+="-$scenario"
    ;;
  *) usage ;;
esac
jar="$samples/$module/target/$module-exec.jar"
if [[ ! -r $jar ]]; then
  echo "请先执行 CATALOG.md 中的 Maven package 命令，缺少 $jar" >&2
  exit 1
fi

scratch=$(mktemp -d "${TMPDIR:-/tmp}/ddd4j-catalog.XXXXXXXX")
container=
app=
cleanup() {
  if [[ -n $app ]] && kill -0 "$app" 2>/dev/null; then
    kill "$app" 2>/dev/null || true
    wait "$app" || true
  fi
  if [[ -n $container ]]; then
    docker rm -fv "$container" >/dev/null 2>&1 || true
  fi
  rm -f "$scratch/common.jar" "$scratch/catalog.sql"
  rmdir "$scratch" || true
}
trap cleanup EXIT
trap 'exit 130' INT TERM
# unzip -p 的通配符会拼接多个匹配文件，必须先确认只有一个本地 SQL 包。
if ! common_entry=$(unzip -Z1 "$jar" | awk '
  /^BOOT-INF\/lib\/ddd4j-sample-/ { legacy = 1 }
  /^BOOT-INF\/lib\/ddd4j-boot-sample-infrastructure-common-[[:alnum:]_.+-]+\.jar$/ { entry = $0; count++ }
  END { if (legacy || count != 1) exit 1; print entry }
'); then
  echo "商品示例必须只包含一个本地 infrastructure-common 构件，且不能混入旧的底座示例" >&2
  exit 1
fi
unzip -p "$jar" "$common_entry" >"$scratch/common.jar"
unzip -p "$scratch/common.jar" 'db/catalog-trade/V1_0_0__catalog_trade.sql' >"$scratch/catalog.sql"
printf '\n' >>"$scratch/catalog.sql"
unzip -p "$scratch/common.jar" 'db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql' >>"$scratch/catalog.sql"
export MYSQL_DATABASE=catalog MYSQL_USER=catalog
MYSQL_ROOT_PASSWORD=$(openssl rand -hex 24)
MYSQL_PASSWORD=$(openssl rand -hex 24)
export MYSQL_ROOT_PASSWORD MYSQL_PASSWORD
# 本次演示只使用临时数据库，限制数据目录大小并减少 Docker 虚拟磁盘写入。
container=$(docker run --rm -d --label "io.ddd4j.boot.catalog=${CATALOG_RUN_ID:-manual}" --tmpfs /var/lib/mysql:rw,nosuid,size=512m -p 127.0.0.1::3306 \
  -e MYSQL_DATABASE -e MYSQL_USER -e MYSQL_PASSWORD -e MYSQL_ROOT_PASSWORD \
  -v "$scratch/catalog.sql:/docker-entrypoint-initdb.d/catalog.sql:ro" mysql:8.4)
unset MYSQL_ROOT_PASSWORD
port=$(docker port "$container" 3306/tcp | sed -n 's/^127\.0\.0\.1://p')
[[ -n $port ]] || exit 1
ready=false
for ((i=0; i<90; i++)); do
  if docker exec "$container" sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -h127.0.0.1 -u"$MYSQL_USER" "$MYSQL_DATABASE" -e "SELECT payment_key_hash FROM trade_order LIMIT 1"' >/dev/null 2>&1; then
    ready=true
    break
  fi
  sleep 1
done
if [[ $ready != true ]]; then
  echo "临时 MySQL 未能完成四表初始化" >&2
  exit 1
fi
export CATALOG_DB_USER=$MYSQL_USER CATALOG_DB_PASSWORD=$MYSQL_PASSWORD
export CATALOG_JDBC_URL="jdbc:mysql://127.0.0.1:$port/catalog?serverTimezone=UTC"
export CATALOG_R2DBC_URL="r2dbc:mysql://127.0.0.1:$port/catalog"
unset MYSQL_PASSWORD SPRING_APPLICATION_JSON
export SPRING_DATASOURCE_URL=$CATALOG_JDBC_URL SPRING_R2DBC_URL=$CATALOG_R2DBC_URL
export SPRING_DATASOURCE_USERNAME=$CATALOG_DB_USER SPRING_DATASOURCE_PASSWORD=$CATALOG_DB_PASSWORD
export SPRING_R2DBC_USERNAME=$CATALOG_DB_USER SPRING_R2DBC_PASSWORD=$CATALOG_DB_PASSWORD
java -jar "$jar" --spring.config.location=classpath:/application.properties \
  --server.address=127.0.0.1 --catalog.persistence="$adapter" --catalog.auth="$auth" &
app=$!
wait "$app"
app=
