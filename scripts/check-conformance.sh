#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Copyright (c) 2026 sander

# 项目接入规范自检。用法: bash check-conformance.sh [项目根目录]
# 退出码: 0 全部通过; 1 存在失败项
set -uo pipefail

ROOT="${1:-.}"
cd "$ROOT" || { echo "目录不存在: $ROOT"; exit 1; }

pass=0; fail=0
ok()   { printf 'PASS  %s\n' "$1"; pass=$((pass+1)); }
bad()  { printf 'FAIL  %s\n' "$1"; fail=$((fail+1)); }
has()  { [[ -e "$1" ]]; }

MANIFEST="ci/project.yaml"

# 1. 清单
if has "$MANIFEST"; then
  ok "存在 $MANIFEST"
  grep -qE '^spec_version:[[:space:]]*1[[:space:]]*$' "$MANIFEST" \
    && ok "spec_version=1" || bad "spec_version 必须为 1"
  APP="$(sed -n 's/^app:[[:space:]]*//p' "$MANIFEST" | head -1 | tr -d '\r')"
  [[ "$APP" =~ ^[a-z0-9-]+$ ]] && ok "app 合法: $APP" || bad "app 缺失或非法"
  TYPE="$(sed -n 's/^type:[[:space:]]*//p' "$MANIFEST" | head -1 | tr -d '\r')"
  [[ "$TYPE" =~ ^(java|vue|static)$ ]] && ok "type 合法: $TYPE" || bad "type 必须为 java|vue|static"
  PORT="$(sed -n 's/^port:[[:space:]]*//p' "$MANIFEST" | head -1 | tr -d '\r')"
  [[ "$PORT" =~ ^[0-9]+$ ]] && ok "port 合法: $PORT" || bad "port 缺失或非数字"
  grep -qE '^health:[[:space:]]*.*healthz[[:space:]]*$' "$MANIFEST" \
    && ok "health 指向 healthz" || bad "health 必须指向 healthz 路径"
else
  bad "缺少 $MANIFEST"
  TYPE=""
fi

# 2. 通用文件
for f in Dockerfile .dockerignore Jenkinsfile docs/ci/PROJECT-SPEC.md; do
  has "$f" && ok "存在 $f" || bad "缺少 $f"
done

# 3. Dockerfile
if has Dockerfile; then
  grep -qE '^FROM[[:space:]].*[[:space:]]AS[[:space:]]+test' Dockerfile \
    && ok "Dockerfile 含 test 阶段" || bad "Dockerfile 缺少 test 阶段"
  grep -qE '^USER[[:space:]]' Dockerfile \
    && ok "Dockerfile 设置非 root 用户" || bad "Dockerfile 缺少 USER"
  grep -qE '^EXPOSE[[:space:]]' Dockerfile \
    && ok "Dockerfile 声明 EXPOSE" || bad "Dockerfile 缺少 EXPOSE"
  grep -qE '^FROM[[:space:]].*:latest' Dockerfile \
    && bad "Dockerfile 使用了 latest 标签" || ok "Dockerfile 无 latest 标签"
  grep -qE '^ARG[[:space:]]+BASE=' Dockerfile \
    && ok "Dockerfile 使用 ARG BASE" || bad "Dockerfile 缺少 ARG BASE"
fi

# 4. .dockerignore
if has .dockerignore; then
  for e in '.git' 'target' 'node_modules' 'dist'; do
    grep -qxF "$e" .dockerignore && ok ".dockerignore 排除 $e" || bad ".dockerignore 未排除 $e"
  done
fi

# 5. Jenkinsfile 阶段
if has Jenkinsfile; then
  for s in Test Image Push 'Deploy pre' 'Deploy stable' 'Approve pro' 'Deploy pro'; do
    grep -qF "stage('$s')" Jenkinsfile && ok "Jenkinsfile 阶段 $s" || bad "Jenkinsfile 缺少阶段 $s"
  done
  grep -qE 'Dockerfile|docker build' Jenkinsfile && ok "Jenkinsfile 使用 docker build" \
    || bad "Jenkinsfile 未调用 docker build"
fi

# 6. 环境配置
if [[ "$TYPE" == "java" ]]; then
  has src/main/resources/application-pre.yml && ok "存在 application-pre.yml" \
    || bad "缺少 application-pre.yml"
  if has src/main/resources/application-pro.yml || has src/main/resources/application-prod.yml; then
    ok "存在生产 profile 配置"
  else
    bad "缺少 application-pro.yml 或 application-prod.yml"
  fi
fi

PROD_YML=""
has src/main/resources/application-prod.yml && PROD_YML=src/main/resources/application-prod.yml
has src/main/resources/application-pro.yml && PROD_YML=src/main/resources/application-pro.yml
if [[ -n "$PROD_YML" ]]; then
  if grep -qiE 'mock|sandbox' "$PROD_YML"; then
    bad "$PROD_YML 含 mock/sandbox"
  else
    ok "$PROD_YML 无 mock/sandbox"
  fi
fi

# 7. 健康检查实现
if [[ "$TYPE" == "vue" || "$TYPE" == "static" ]]; then
  has nginx.conf.template && grep -q '/healthz' nginx.conf.template \
    && ok "nginx 模板含 /healthz" || bad "nginx.conf.template 缺少 /healthz"
else
  if grep -rq --include='*.java' --include='*.yml' --include='*.yaml' '/healthz' src 2>/dev/null; then
    ok "代码中存在 /healthz"
  else
    bad "未找到 /healthz 实现"
  fi
fi

# 8. 副作用守卫
SIDE="$(sed -n 's/^side_effects:[[:space:]]*//p' "$MANIFEST" 2>/dev/null | head -1 | tr -d '\r')"
if [[ -n "$SIDE" && "$SIDE" != "[]" ]]; then
  find . -name 'SideEffectGuard.java' -not -path './target/*' | grep -q . \
    && ok "存在 SideEffectGuard" || bad "声明了 side_effects 但缺少 SideEffectGuard"
else
  ok "side_effects 为空，跳过守卫检查"
fi

# 9. 明文口令（仅检查配置文件）
SECRETS="$(grep -rInE --include='*.yml' --include='*.yaml' --include='*.properties' \
  '^[[:space:]]*(password|secret|token)[[:space:]]*:[[:space:]]*[^$[:space:]]' \
  src 2>/dev/null | grep -v '\${' | grep -v '^[^:]*:[0-9]*:[[:space:]]*#' || true)"
[[ -z "$SECRETS" ]] && ok "配置文件无明文口令" || bad "配置文件疑似明文口令: $SECRETS"

echo
echo "结果: PASS=$pass FAIL=$fail"
[[ "$fail" -eq 0 ]] || exit 1
