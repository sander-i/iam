#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 sander

# IAM 一键部署脚本（Ubuntu）
# 用法: sudo ./deploy.sh [install|start|stop|restart|status|uninstall|help] [选项]
set -Eeuo pipefail
export LC_ALL=C

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd -- "$SCRIPT_DIR/../../.." && pwd)"

APP_NAME="iam"
JAR_NAME="iam-server.jar"
DEFAULT_JAR_PATTERN="$PROJECT_ROOT/core/target/iam-core-*.jar"
DEFAULT_APP_DIR="/opt/iam"
DEFAULT_CONFIG_DIR="/etc/iam"
DEFAULT_LOG_DIR="/var/log/iam"
DEFAULT_USER="iamapp"
DEFAULT_SERVICE="iam"
DEFAULT_PORT="6577"
DEFAULT_PROFILE="pre"

ACTION="install"
if (($#)) && [[ "$1" != -* ]]; then ACTION="$1"; shift; fi

BUILD=0
NO_START=0
PURGE=0
AUTO_YES=0
FORCE_CONFIG=0
JAR=""
APP_DIR="$DEFAULT_APP_DIR"
CONFIG_DIR="$DEFAULT_CONFIG_DIR"
LOG_DIR="$DEFAULT_LOG_DIR"
SERVICE_USER="$DEFAULT_USER"
SERVICE_NAME="$DEFAULT_SERVICE"
PORT="$DEFAULT_PORT"
PORT_SET=0
PROFILE="$DEFAULT_PROFILE"
JAVA_HOME_VALUE=""
JVM_OPTS="-Xms512m -Xmx2048m -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
EXTRA_JVM_OPTS=""
EXTRA_APP_OPTS=""
DB_INIT=0
DB_NAME="iam"
DB_USER="iam"
DB_PASS=""
DB_BACKUP_DIR="/var/backup"
DATASOURCE_URL=""
DATASOURCE_USER=""
DATASOURCE_PASS=""
HOSTS_MAP=""
DB_CHECK=1
MQ_OPTS=""

usage() {
  cat <<USAGE
AM 一键部署脚本（Ubuntu）

用法:
  sudo ./deploy.sh <action> [options]

actions:
  install       安装/升级并启动（默认）
  start         启动 systemd 服务
  stop          停止 systemd 服务
  restart       重启 systemd 服务
  status        查看服务与端口状态
  uninstall     卸载服务（默认保留配置、日志和备份）
  help          显示帮助

options:
  --jar PATH            指定 JAR；不指定时自动查找 core/target/iam-core-*.jar
  --build               调用 Maven 构建后再部署
  --port PORT           服务端口，默认 ${DEFAULT_PORT}
  --profile PROFILE     Spring profile，默认 ${DEFAULT_PROFILE}
  --java-home PATH      JDK 17 安装目录；默认读取 JAVA_HOME 或 java 命令
  --jvm-opts STRING     JVM 参数
  --jvm-opt STRING      追加一条 JVM 参数（可重复）
  --app-opt STRING      追加一条 Spring Boot 启动参数（可重复，如 --spring.datasource.url=...）
  --db-init             备份后建库/建用户/导入 schema 与种子数据（会删除旧表）
  --db-name NAME        数据库名，默认 iam
  --db-user NAME        数据库账号，默认 iam
  --db-pass PASS        数据库口令（无默认值，必填；或用 DB_PASS 环境变量）
  --db-backup-dir DIR   备份目录，默认 /var/backup
  --datasource-url URL  显式指定 JDBC URL（默认按 --db-* 拼接）
  --datasource-user NAME 显式指定连接账号
  --datasource-pass PASS 显式指定连接口令
  --hosts-map HOST=IP   为 JVM 生成本地 hosts 覆盖（可重复/逗号分隔），如 sso.example.com=127.0.0.1
  --no-db-check         跳过启动前的 MySQL 端口连通性检查
  --app-dir PATH        应用目录，默认 ${DEFAULT_APP_DIR}
  --config-dir PATH     配置目录，默认 ${DEFAULT_CONFIG_DIR}
  --log-dir PATH        日志目录，默认 ${DEFAULT_LOG_DIR}
  --user NAME           运行用户，默认 ${DEFAULT_USER}
  --service-name NAME   systemd 服务名，默认 ${DEFAULT_SERVICE}
  --force-config        覆盖已有 iam.conf（会先备份）
  --no-start            安装后不启动
  --purge               卸载时同时删除配置、日志、用户
  --yes                 卸载时跳过确认

示例:
  sudo ./deploy.sh install --build
  sudo ./deploy.sh install --jar ./iam-core-0.0.1-d01.jar --port 6577
  sudo ./deploy.sh status
  sudo ./deploy.sh uninstall --purge --yes
USAGE
}

fail() { echo "错误: $*" >&2; exit 1; }
info() { echo "==> $*"; }

# 带值选项统一校验：缺少参数值时给出明确错误，避免 shift 2 触发 set -e 静默中止
need_value() {
  [[ -n "${2:-}" ]] || fail "选项 $1 缺少参数值"
  # --jvm-opts/--jvm-opt/--app-opt 的值可能以 - 开头（如 -Xms512m、--spring.x=1），放行
  case "$1" in --jvm-opts|--jvm-opt|--app-opt) return 0 ;; esac
  case "${2:-}" in
    --*|-y|-h) fail "选项 $1 缺少参数值（${2} 是另一个选项）" ;;
  esac
}

while (($#)); do
  case "$1" in
    --jar) need_value "$1" "${2:-}"; JAR="$2"; shift 2 ;;
    --build) BUILD=1; shift ;;
    --port) need_value "$1" "${2:-}"; PORT="$2"; PORT_SET=1; shift 2 ;;
    --profile) need_value "$1" "${2:-}"; PROFILE="$2"; shift 2 ;;
    --java-home) need_value "$1" "${2:-}"; JAVA_HOME_VALUE="$2"; shift 2 ;;
    --jvm-opts) need_value "$1" "${2:-}"; JVM_OPTS="$2"; shift 2 ;;
    --jvm-opt) need_value "$1" "${2:-}"; EXTRA_JVM_OPTS+=" $2"; shift 2 ;;
    --app-opt) need_value "$1" "${2:-}"; EXTRA_APP_OPTS+=" $2"; shift 2 ;;
    --db-init) DB_INIT=1; shift ;;
    --db-name) need_value "$1" "${2:-}"; DB_NAME="$2"; shift 2 ;;
    --db-user) need_value "$1" "${2:-}"; DB_USER="$2"; shift 2 ;;
    --db-pass) need_value "$1" "${2:-}"; DB_PASS="$2"; shift 2 ;;
    --db-backup-dir) need_value "$1" "${2:-}"; DB_BACKUP_DIR="$2"; shift 2 ;;
    --datasource-url) need_value "$1" "${2:-}"; DATASOURCE_URL="$2"; shift 2 ;;
    --datasource-user) need_value "$1" "${2:-}"; DATASOURCE_USER="$2"; shift 2 ;;
    --datasource-pass) need_value "$1" "${2:-}"; DATASOURCE_PASS="$2"; shift 2 ;;
    --hosts-map) need_value "$1" "${2:-}"; HOSTS_MAP+="${HOSTS_MAP:+,}$2"; shift 2 ;;
    --no-db-check) DB_CHECK=0; shift ;;
    --app-dir) need_value "$1" "${2:-}"; APP_DIR="$2"; shift 2 ;;
    --config-dir) need_value "$1" "${2:-}"; CONFIG_DIR="$2"; shift 2 ;;
    --log-dir) need_value "$1" "${2:-}"; LOG_DIR="$2"; shift 2 ;;
    --user) need_value "$1" "${2:-}"; SERVICE_USER="$2"; shift 2 ;;
    --service-name) need_value "$1" "${2:-}"; SERVICE_NAME="$2"; shift 2 ;;
    --force-config) FORCE_CONFIG=1; shift ;;
    --no-start) NO_START=1; shift ;;
    --purge) PURGE=1; shift ;;
    --yes|-y) AUTO_YES=1; shift ;;
    -h|--help) usage; exit 0 ;;
    *) fail "未知参数: $1（使用 --help 查看帮助）" ;;
  esac
done

# systemd 服务名会拼进 /etc/systemd/system/${SERVICE_NAME}.service；
# 含 / 或 .. 时可穿越到任意路径，未安装状态下 rm -f 也能删掉任意文件
validate_service_name() {
  [[ "$SERVICE_NAME" =~ ^[A-Za-z0-9][A-Za-z0-9_.@:-]*$ ]] \
    || fail "服务名非法: $SERVICE_NAME（只允许字母、数字与 _ . @ : -，且不能以符号开头）"
}
validate_service_name

require_root() {
  [[ "$(id -u)" == "0" ]] || fail "必须使用 root 运行（sudo ./deploy.sh ...）"
}

check_system() {
  command -v systemctl >/dev/null 2>&1 || fail "未找到 systemctl，此脚本仅支持 systemd 系统"
  [[ "$PORT" =~ ^[0-9]+$ ]] || fail "端口必须是数字: $PORT"
  ((10#$PORT >= 1 && 10#$PORT <= 65535)) || fail "端口超出范围: $PORT"
}

detect_java_home() {
  local p
  if [[ -n "$JAVA_HOME_VALUE" ]]; then
    [[ -x "$JAVA_HOME_VALUE/bin/java" ]] || fail "JAVA_HOME 无效: $JAVA_HOME_VALUE"
    # 显式指定也要校验：只装了 JDK 8 的机器上 sudo 会继承调用者的 JAVA_HOME
    ensure_java17
    return
  fi
  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    JAVA_HOME_VALUE="$JAVA_HOME"
    # sudo 继承的 JAVA_HOME 可能是 JDK 8，跳过校验会把 ExecStart 写成 JDK 8 并启动失败
    ensure_java17
    return
  fi
  command -v java >/dev/null 2>&1 || fail "未找到 java，请安装 JDK 17 或使用 --java-home"
  p="$(readlink -f "$(command -v java)")"
  JAVA_HOME_VALUE="$(dirname -- "$(dirname -- "$p")")"
  [[ -x "$JAVA_HOME_VALUE/bin/java" ]] || fail "无法推导 JAVA_HOME，请使用 --java-home 指定"
  ensure_java17
}

# Spring Boot 3 需要 JDK 17+；服务器上常把 JAVA_HOME 指向 JDK 8，直接启动会 UnsupportedClassVersionError。
# 显式 --java-home 指到低版本时也自动改选 17/21，并在日志中说明。
ensure_java17() {
  local major candidate
  major="$(java_major "$JAVA_HOME_VALUE")"
  if [[ -n "$major" && "$major" -ge 17 ]]; then
    return
  fi
  for candidate in /usr/lib/jvm/java-21-openjdk-* /usr/lib/jvm/java-17-openjdk-* \
                   /usr/lib/jvm/corretto-17* /usr/lib/jvm/jdk-17*; do
    [[ -x "$candidate/bin/java" ]] || continue
    major="$(java_major "$candidate")"
    if [[ -n "$major" && "$major" -ge 17 ]]; then
      info "JAVA_HOME 指向 Java ${major:-?}（要求 17+），改用 $candidate"
      JAVA_HOME_VALUE="$candidate"
      return
    fi
  done
  fail "需要 JDK 17+，当前 JAVA_HOME=$JAVA_HOME_VALUE（Java ${major:-unknown}），且未找到其它 JDK 17/21"
}

java_major() {
  local v
  v="$("$1/bin/java" -version 2>&1 | sed -n 's/.*version "\([^"]*\)".*/\1/p' | head -n1)"
  case "$v" in
    1.*) v="${v#1.}"; v="${v%%.*}" ;;
    *) v="${v%%.*}" ;;
  esac
  printf '%s\n' "$v"
}

find_jar() {
  local f
  f="$(ls -1t $DEFAULT_JAR_PATTERN 2>/dev/null | grep -v '\.original$' | head -n1 || true)"
  [[ -n "$f" ]] || return 1
  printf '%s\n' "$f"
}

build_jar() {
  local mvn_cmd
  if [[ -f "$PROJECT_ROOT/mvnw" ]]; then
    mvn_cmd=(bash "$PROJECT_ROOT/mvnw")
  elif command -v mvn >/dev/null 2>&1; then
    mvn_cmd=(mvn)
  else
    fail "未找到 Maven，无法构建；请直接使用 --jar 指定已构建的 JAR"
  fi
  info "构建 $APP_NAME（mvn -DskipTests package）"
  (cd "$PROJECT_ROOT" && "${mvn_cmd[@]}" -DskipTests package)
}

resolve_jar() {
  if [[ -n "$JAR" ]]; then
    [[ -f "$JAR" ]] || fail "JAR 不存在: $JAR"
    JAR="$(cd "$(dirname -- "$JAR")" && pwd)/$(basename -- "$JAR")"
    return
  fi
  if [[ "$BUILD" -eq 1 ]]; then
    build_jar
    JAR="$(find_jar)" || fail "构建完成但未找到 JAR: $DEFAULT_JAR_PATTERN"
    return
  fi
  if JAR="$(find_jar)"; then return; fi
  info "未找到已有 JAR，尝试自动构建"
  build_jar
  JAR="$(find_jar)" || fail "构建完成但未找到 JAR: $DEFAULT_JAR_PATTERN"
}

check_jar() {
  local magic
  magic="$(od -An -tx1 -N2 "$JAR" | tr -d ' \n')"
  [[ "$magic" == "504b" ]] || fail "文件不是合法 JAR/ZIP: $JAR"
}

# ---------------------------------------------------------------- 数据库与运行参数

mysql_root() { mysql --protocol=socket -uroot "$@"; }

datasource_url() {
  if [[ -n "$DATASOURCE_URL" ]]; then
    printf '%s\n' "$DATASOURCE_URL"
  else
    printf 'jdbc:mysql://127.0.0.1:3306/%s?characterEncoding=UTF-8&useSSL=false&useUnicode=true&serverTimezone=UTC&allowPublicKeyRetrieval=true\n' "$DB_NAME"
  fi
}

datasource_user() { printf '%s\n' "${DATASOURCE_USER:-$DB_USER}"; }
datasource_pass() { printf '%s\n' "${DATASOURCE_PASS:-$DB_PASS}"; }

check_mysql_port() {
  [[ "$DB_CHECK" -eq 0 ]] && return 0
  case "$(datasource_url)" in
    *127.0.0.1*|*localhost*) ;;
    *) return 0 ;;
  esac
  if (exec 3<>"/dev/tcp/127.0.0.1/3306") 2>/dev/null; then
    exec 3>&-
    return 0
  fi
  fail "MySQL 3306 不可达；请先启动数据库，或加 --no-db-check 跳过检查"
}

db_backup() {
  local dir stamp
  stamp="$(date +%Y%m%d%H%M%S)"
  dir="${DB_BACKUP_DIR}/${APP_NAME}-db-${stamp}"
  command -v mysqldump >/dev/null 2>&1 || return 0
  if mysql_root -N -e "SELECT 1 FROM information_schema.schemata WHERE schema_name='${DB_NAME}'" 2>/dev/null | grep -q 1; then
    mkdir -p "$dir"
    mysqldump --single-transaction -r "${dir}/${DB_NAME}.sql" "$DB_NAME"
    chmod -R 0600 "$dir"
    info "已备份 ${DB_NAME} -> ${dir}/${DB_NAME}.sql"
  fi
}

# 项目自带的 schema/种子脚本位置（仓库内 db 目录）
db_sql_file() {
  local f
  f="$PROJECT_ROOT/db/$1"
  [[ -f "$f" ]] && { printf '%s\n' "$f"; return 0; }
  return 1
}

# 仓库内置 schema 固定写死库名；--db-name 非默认时在导入前重写 USE/CREATE/DROP 行
import_sql() {
  local f="$1" def="$2"
  [[ -f "$f" ]] || return 1
  if [[ "$DB_NAME" == "$def" ]]; then
    mysql_root < "$f"
    return
  fi
  sed -e "s/^USE \`\?${def}\`\?;/USE \`${DB_NAME}\`;/" \
      -e "s/^CREATE DATABASE IF NOT EXISTS \`\?${def}\`\?/CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\`/" \
      -e "s/^DROP DATABASE IF EXISTS \`\?${def}\`\?/DROP DATABASE IF EXISTS \`${DB_NAME}\`/" \
      -e "s/^CREATE DATABASE \`\?${def}\`\?/CREATE DATABASE \`${DB_NAME}\`/" \
      "$f" | mysql_root
}

db_init() {
  command -v mysql >/dev/null 2>&1 || fail "未找到 mysql 客户端，无法初始化数据库"
  db_backup
  info "创建数据库与账号: ${DB_NAME} / ${DB_USER}"
  mysql_root <<SQL
CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` DEFAULT CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS '${DB_USER}'@'%' IDENTIFIED BY '${DB_PASS}';
GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'%';
FLUSH PRIVILEGES;
SQL
  local schema seed part
  schema="$(db_sql_file schema.sql)" || fail "未找到 db/schema.sql"
  info "导入 schema: $schema"
  import_sql "$schema" iam
  if seed="$(db_sql_file init-data.sql)"; then
    info "导入种子数据: $seed"
    import_sql "$seed" iam
  fi
  if part="$(db_sql_file partition.sql)"; then
    info "创建日志分区: $part"
    import_sql "$part" iam || info "分区脚本执行失败（可忽略，不影响启动）"
  fi
}

write_hosts_override() {
  local file="${CONFIG_DIR}/hosts" pair host ip
  [[ -n "$HOSTS_MAP" ]] || return 0
  {
    printf '127.0.0.1 localhost\n'
    printf '127.0.1.1 %s\n' "$(hostname)"
    IFS=',' read -ra pairs <<< "$HOSTS_MAP"
    for pair in "${pairs[@]}"; do
      host="${pair%%=*}"
      ip="${pair#*=}"
      [[ -n "$host" && -n "$ip" && "$host" != "$pair" ]] || continue
      printf '%s %s\n' "$ip" "$host"
    done
  } > "$file"
  chown root:"$SERVICE_USER" "$file"
  chmod 0640 "$file"
  info "已写入 $file（仅本 JVM 生效）"
}

backup_existing() {
  local stamp backup
  stamp="$(date +%Y%m%d%H%M%S)"
  backup="/var/backup/${APP_NAME}_${stamp}"
  if [[ -d "$APP_DIR" || -d "$CONFIG_DIR" || -f "/etc/systemd/system/${SERVICE_NAME}.service" ]]; then
    info "备份现有部署到 $backup"
    mkdir -p "$backup"
    if [[ -d "$APP_DIR" ]]; then cp -a "$APP_DIR" "$backup/app"; fi
    if [[ -d "$CONFIG_DIR" ]]; then cp -a "$CONFIG_DIR" "$backup/config"; fi
    if [[ -f "/etc/systemd/system/${SERVICE_NAME}.service" ]]; then cp -a "/etc/systemd/system/${SERVICE_NAME}.service" "$backup/"; fi
  fi
}

write_config() {
  local conf="$CONFIG_DIR/${APP_NAME}.conf"
  if [[ -f "$conf" && "$FORCE_CONFIG" -eq 0 ]]; then
    info "保留已有配置: $conf（如需更新端口/profile 请加 --force-config）"
    return
  fi
  cat > "$conf" <<CONF
# ${APP_NAME} 服务配置（由 deploy.sh 生成）
JAVA_HOME="${JAVA_HOME_VALUE}"
JVM_OPTS="${JVM_OPTS} -Dnacos.client.snapshot.path=${APP_DIR}/nacos/config$([[ -n "$HOSTS_MAP" ]] && printf ' -Djdk.net.hosts.file=%s/hosts' "$CONFIG_DIR")${EXTRA_JVM_OPTS}"
APP_OPTS="--spring.profiles.active=${PROFILE} --server.port=${PORT} --spring.datasource.url=$(datasource_url) --spring.datasource.username=$(datasource_user) --spring.datasource.password=$(datasource_pass)${MQ_OPTS}${EXTRA_APP_OPTS}"
APP_DIR="${APP_DIR}"
LOG_DIR="${LOG_DIR}"
RUN_USER="${SERVICE_USER}"
SERVICE_NAME="${SERVICE_NAME}"
CONF
  chmod 0640 "$conf"
}

write_unit() {
  local unit="/etc/systemd/system/${SERVICE_NAME}.service"
  cat > "$unit" <<UNIT
[Unit]
Description=${APP_NAME} service (${SERVICE_NAME})
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=${SERVICE_USER}
Group=${SERVICE_USER}
WorkingDirectory=${APP_DIR}
EnvironmentFile=${CONFIG_DIR}/${APP_NAME}.conf
ExecStart=${JAVA_HOME_VALUE}/bin/java \$JVM_OPTS -jar ${APP_DIR}/${JAR_NAME} \$APP_OPTS
Restart=on-failure
RestartSec=5
TimeoutStartSec=300
LimitNOFILE=65536
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=full
ProtectHome=false
ReadWritePaths=${APP_DIR} ${LOG_DIR}
StandardOutput=journal
StandardError=journal
SyslogIdentifier=${SERVICE_NAME}

[Install]
WantedBy=multi-user.target
UNIT
  chmod 0644 "$unit"
}

wait_for_port() {
  local i
  for i in $(seq 1 60); do
    if (exec 3<>"/dev/tcp/127.0.0.1/${PORT}") 2>/dev/null; then
      exec 3>&-
      return 0
    fi
    sleep 1
  done
  return 1
}

do_install() {
  require_root
  # 未显式传 --port 时沿用已安装配置里的端口，否则重复部署会等待默认端口并误判失败
  load_installed_port
  check_system
  detect_java_home
  resolve_jar
  check_jar
  check_mysql_port

  # 任何数据库/域名参数都意味着要重写配置，否则旧 conf 会静默吞掉新参数
  if [[ "$DB_INIT" -eq 1 || -n "$DATASOURCE_URL" || -n "$DATASOURCE_USER" ]]; then
    FORCE_CONFIG=1
  fi
  [[ -n "$HOSTS_MAP" ]] && FORCE_CONFIG=1

  if ! getent passwd "$SERVICE_USER" >/dev/null 2>&1; then
    info "创建运行用户: $SERVICE_USER"
    useradd --system --shell /usr/sbin/nologin --home-dir "$APP_DIR" --no-create-home "$SERVICE_USER"
  fi

  install -d -m 0750 -o "$SERVICE_USER" -g "$SERVICE_USER" "$APP_DIR" "$LOG_DIR" "$APP_DIR/nacos/config"
  install -d -m 0750 -o root -g "$SERVICE_USER" "$CONFIG_DIR"

  write_hosts_override

  if [[ "$DB_INIT" -eq 1 ]]; then
    db_init
    FORCE_CONFIG=1
  fi

  # 未安装 RabbitMQ 时关闭监听容器，避免启动后每 5 秒重连刷日志
  MQ_OPTS=""
  if ! (exec 3<>"/dev/tcp/127.0.0.1/5672") 2>/dev/null; then
    MQ_OPTS=" --spring.rabbitmq.listener.simple.auto-startup=false --spring.rabbitmq.listener.direct.auto-startup=false"
    info "未检测到 RabbitMQ(5672)，已关闭 AMQP 监听容器（事件流不可用）"
  fi

  if systemctl is-active --quiet "${SERVICE_NAME}.service" 2>/dev/null; then
    info "停止现有服务"
    systemctl stop "${SERVICE_NAME}.service"
  fi
  backup_existing

  info "部署 JAR: $JAR"
  install -m 0550 -o "$SERVICE_USER" -g "$SERVICE_USER" "$JAR" "$APP_DIR/$JAR_NAME"
  write_config
  write_unit

  systemctl daemon-reload
  systemctl enable "${SERVICE_NAME}.service" >/dev/null

  if [[ "$NO_START" -eq 0 ]]; then
    info "启动服务"
    systemctl restart "${SERVICE_NAME}.service"
    if ! wait_for_port; then
      systemctl status "${SERVICE_NAME}.service" --no-pager || true
      journalctl -u "${SERVICE_NAME}.service" -n 80 --no-pager || true
      fail "服务已提交但端口 ${PORT} 在 60 秒内未监听"
    fi
  fi
  info "安装完成: ${SERVICE_NAME} -> ${APP_DIR}, 端口 ${PORT}"
}

load_installed_port() {
  local conf p
  [[ "$PORT_SET" -eq 1 ]] && return 0
  conf="$CONFIG_DIR/${APP_NAME}.conf"
  [[ -f "$conf" ]] || return 0
  p="$(sed -n 's/^APP_OPTS=.*--server\.port=\([0-9][0-9]*\).*/\1/p' "$conf" | head -n 1)"
  [[ -n "$p" ]] && PORT="$p"
}

do_start() {
  require_root
  load_installed_port
  systemctl start "${SERVICE_NAME}.service"
  wait_for_port || fail "端口 ${PORT} 未监听，请查看 journalctl -u ${SERVICE_NAME} -n 100"
  info "已启动: ${SERVICE_NAME} (${PORT})"
}

do_stop() {
  require_root
  systemctl stop "${SERVICE_NAME}.service" 2>/dev/null || true
  info "已停止: ${SERVICE_NAME}"
}

do_restart() {
  require_root
  load_installed_port
  systemctl restart "${SERVICE_NAME}.service"
  wait_for_port || fail "端口 ${PORT} 未监听，请查看 journalctl -u ${SERVICE_NAME} -n 100"
  info "已重启: ${SERVICE_NAME} (${PORT})"
}

do_status() {
  load_installed_port
  systemctl status "${SERVICE_NAME}.service" --no-pager || true
  if (exec 3<>"/dev/tcp/127.0.0.1/${PORT}") 2>/dev/null; then
    exec 3>&-
    echo "端口 ${PORT}: 监听中"
  else
    echo "端口 ${PORT}: 未监听"
  fi
}

do_uninstall() {
  require_root
  # 所有校验先于确认和任何破坏性动作，否则删到一半才发现路径/用户非法会留下半卸载系统
  local -a purge_paths=()
  if [[ "$PURGE" -eq 1 ]]; then
    local d real
    for d in "$APP_DIR" "$CONFIG_DIR" "$LOG_DIR"; do
      [[ -n "$d" ]] || fail "待删除路径为空，已中止"
      [[ "$d" == /* ]] || fail "待删除路径必须是绝对路径: $d"
      # 规范化后再校验，避免 /opt/iam/.. 或重复斜杠绕过系统目录检查
      real="$(realpath -m -- "$d")"
      # Linux 下开头的 // 与 / 等价，需折叠后再比对，否则 //etc 会跳过下面的检查
      while [[ "$real" == //* ]]; do real="/${real#//}"; done
      case "$real" in
        /|/bin|/boot|/dev|/etc|/home|/lib|/lib64|/media|/mnt|/opt|/proc|/root|/run|/sbin|/srv|/sys|/tmp|/usr|/usr/local|/var|/var/lib|/var/log)
          fail "拒绝删除系统关键目录: $real" ;;
      esac
      [[ "${#real}" -ge 4 ]] || fail "拒绝删除不安全的路径: $real"
      purge_paths+=("$real")
    done
    [[ "$SERVICE_USER" != "root" ]] || fail "拒绝删除 root 用户"
  fi

  if [[ "$AUTO_YES" -eq 0 ]]; then
    read -r -p "确认卸载 ${SERVICE_NAME}？[y/N] " answer
    [[ "$answer" =~ ^[Yy]$ ]] || { echo "已取消"; exit 0; }
  fi
  systemctl stop "${SERVICE_NAME}.service" 2>/dev/null || true
  systemctl disable "${SERVICE_NAME}.service" 2>/dev/null || true
  rm -f "/etc/systemd/system/${SERVICE_NAME}.service"
  systemctl daemon-reload
  systemctl reset-failed "${SERVICE_NAME}.service" 2>/dev/null || true

  if [[ "$PURGE" -eq 1 ]]; then
    info "删除应用、配置、日志和用户"
    rm -rf "${purge_paths[@]}"
    # 只删本脚本创建的账号：useradd --system 时 home 就是 APP_DIR，nobody/postgres 等系统账号 home 不匹配
    local pw home
    pw="$(getent passwd "$SERVICE_USER" 2>/dev/null || true)"
    home="$(printf '%s' "$pw" | cut -d: -f6)"
    if [[ -z "$pw" ]]; then
      : # 账号不存在，无需删除
    elif [[ "$home" != "$APP_DIR" ]]; then
      info "跳过删除用户 ${SERVICE_USER}（home=${home:-未知}，不是本脚本用 ${APP_DIR} 创建的），如需删除请手动 userdel"
    elif userdel "$SERVICE_USER" 2>/dev/null; then
      info "已删除用户: $SERVICE_USER"
    else
      info "警告: 用户 ${SERVICE_USER} 删除失败（可能有进程占用），请手动执行 userdel ${SERVICE_USER}"
    fi
  else
    info "删除程序文件，保留配置/日志: $CONFIG_DIR $LOG_DIR"
    rm -f "$APP_DIR/$JAR_NAME"
  fi
  info "卸载完成"
}

case "$ACTION" in
  install) do_install ;;
  start) do_start ;;
  stop) do_stop ;;
  restart) do_restart ;;
  status) do_status ;;
  uninstall) do_uninstall ;;
  help|-h|--help) usage ;;
  *) fail "未知动作: $ACTION（使用 --help 查看帮助）" ;;
esac
