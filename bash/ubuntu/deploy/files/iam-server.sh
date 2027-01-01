#!/bin/bash
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 sander

# 加载全局配置
CONFIG_FILE="/etc/iam/iam.conf"
[ -f "$CONFIG_FILE" ] || { echo "配置缺失: $CONFIG_FILE"; exit 1; }
source "$CONFIG_FILE"

# 计算衍生路径
PID_FILE="${APP_DIR}/pid.txt"
LOG_FILE="${LOG_DIR}/${SERVICE_NAME}.log"
JAVA_EXEC="${JAVA_HOME}/bin/java"

# 切换到应用目录
cd "$APP_DIR" || {
    echo "应用目录不可达: $APP_DIR"
    exit 1
}

# 确保日志目录存在
mkdir -p "$LOG_DIR" && chown "$RUN_USER" "$LOG_DIR"

# 校验 PID 对应进程确实是本部署的 JVM，防止 root 下误杀被复用的 PID
is_our_app_pid() {
    local pid="$1"
    [ -r "/proc/${pid}/cmdline" ] || return 1
    tr '\0' ' ' < "/proc/${pid}/cmdline" 2>/dev/null | grep -q 'iam-server\.jar'
}

start() {
    # 已在运行时直接返回，避免重复拉起 JVM 实例
    if [ -f "$PID_FILE" ]; then
        local running_pid
        running_pid=$(tr -d '\0' < "$PID_FILE")
        if [ -n "$running_pid" ] && kill -0 "$running_pid" 2>/dev/null && is_our_app_pid "$running_pid"; then
            echo "应用已在运行 (PID: $running_pid)"
            return 0
        fi
        # 进程已退出或 PID 不属于本部署，清掉残留文件后正常启动
        rm -f "$PID_FILE"
    fi

    [ -x "$JAVA_EXEC" ] || { echo "Java不可执行: $JAVA_EXEC"; return 1; }
    [ -f iam-server.jar ] || { echo "应用包不存在: $(pwd)/iam-server.jar"; return 1; }

    nohup sudo -u "$RUN_USER" "$JAVA_EXEC" $JVM_OPTS -jar iam-server.jar >> "$LOG_FILE" 2>&1 &
    local sudo_pid=$!
    # $! 是 sudo 包装进程（可能再 fork 出监控进程），需回退查找真实 JVM 进程号
    local java_pid="" i
    for i in $(seq 1 5); do
        java_pid=$(pgrep -n -u "$RUN_USER" -f 'iam-server\.jar' 2>/dev/null || true)
        [ -n "$java_pid" ] && break
        sleep 1
    done
    echo "${java_pid:-$sudo_pid}" > "$PID_FILE"
    echo "应用已启动 (PID: $(cat "$PID_FILE"))"
    return 0
}

stop() {
    # 检查PID文件是否存在
    if [ ! -f "$PID_FILE" ]; then
        echo "应用未运行（无PID文件）"
        return 1
    fi

    # 读取PID并验证
    local pid
    pid=$(tr -d '\0' < "$PID_FILE")
    if [ -z "$pid" ]; then
        echo "PID文件为空"
        rm -f "$PID_FILE"
        return 1
    fi
    case "$pid" in
        ''|*[!0-9]*)
            echo "PID文件内容非法: $pid"
            rm -f "$PID_FILE"
            return 1
            ;;
    esac
    if ! kill -0 "$pid" 2>/dev/null; then
        echo "进程 $pid 不存在，清理残留PID文件"
        rm -f "$PID_FILE"
        return 1
    fi
    if ! is_our_app_pid "$pid"; then
        echo "PID $pid 不属于本部署，清理残留PID文件"
        rm -f "$PID_FILE"
        return 1
    fi

    # 停止进程
    echo "正在停止应用 (PID: $pid)..."
    if ! kill "$pid" 2>/dev/null; then
        echo "停止进程 $pid 失败"
        return 1
    fi
    # 等待进程真正退出，超时后强制结束
    local i
    for i in $(seq 1 30); do
        kill -0 "$pid" 2>/dev/null || break
        sleep 1
    done
    if kill -0 "$pid" 2>/dev/null; then
        echo "进程 $pid 未在30秒内退出，强制结束"
        kill -9 "$pid" 2>/dev/null
        sleep 1
        if kill -0 "$pid" 2>/dev/null; then
            echo "强制结束进程 $pid 失败"
            return 1
        fi
    fi
    rm -f "$PID_FILE"
    echo "应用已停止"
}

case "$1" in
    start)
        start
        exit $?
        ;;
    stop)
        stop
        exit $?
        ;;
    restart)
        stop || true
        sleep 5  # 等待进程完全退出
        start
        exit $?
        ;;
    status)
        if [ -f "$PID_FILE" ] && [ -s "$PID_FILE" ]; then
            # shellcheck disable=SC2168
            local pid
            pid=$(cat "$PID_FILE")
            if kill -0 "$pid" > /dev/null 2>&1; then
                echo "应用正在运行 (PID: $pid)"
            else
                echo "应用未运行（残留PID文件）"
            fi
        else
            echo "应用未运行"
        fi
        ;;
    *)
        echo "使用方法: $0 {start|stop|restart|status}"
        exit 1
esac

exit 0