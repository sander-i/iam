ARG BASE=docker.1ms.run/library

FROM ${BASE}/maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
# 私域 CA 根证书不入库：构建时以 BuildKit secret 挂载。
# 不传该 secret 也能构建，只是无法解析内网仓库。
RUN --mount=type=secret,id=internal_ca,target=/tmp/internal-ca.crt \
    if [ -s /tmp/internal-ca.crt ]; then \
      cp /tmp/internal-ca.crt /usr/local/share/ca-certificates/internal-ca.crt \
      && update-ca-certificates \
      && keytool -importcert -noprompt -trustcacerts -alias internal-ca \
           -file /usr/local/share/ca-certificates/internal-ca.crt \
           -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit; \
    fi
# 依赖解析凭据通过 BuildKit secret 注入，避免写进镜像层
# 多模块：go-offline 需要全部子模块 pom
COPY pom.xml ./
COPY core/pom.xml ./core/pom.xml
COPY common/pom.xml ./common/pom.xml
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    --mount=type=cache,target=/root/.m2/repository \
    mvn -B -U -q dependency:go-offline
COPY . .
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    --mount=type=cache,target=/root/.m2/repository \
    mvn -B -q -DskipTests package

FROM build AS test
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    --mount=type=cache,target=/root/.m2/repository \
    --mount=type=secret,id=envfile,target=/run/secrets/envfile \
    while IFS= read -r line; do case "$line" in ''|'#'*) continue ;; esac; export "$line"; done < /run/secrets/envfile; \
    export JAVA_TOOL_OPTIONS="$(printf '%s' "${JAVA_TOOL_OPTIONS:-}" | sed -e 's#-javaagent:[^ ]*##g' -e 's/  */ /g' -e 's/^ //' -e 's/ $//')"; \
    mvn -B test

FROM ${BASE}/eclipse-temurin:17-jre-alpine
RUN --mount=type=cache,target=/var/cache/apk \
    sed -i 's#dl-cdn.alpinelinux.org#mirrors.aliyun.com#g' /etc/apk/repositories \
 && apk add curl tzdata \
 && addgroup -S app && adduser -S -G app app \
 && mkdir -p /app/logs && chown -R app:app /app
ENV TZ=Asia/Shanghai
WORKDIR /app
COPY --from=build /src/core/target/iam-core-*.jar /app/app.jar
USER app
EXPOSE 6577
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
