# 纯净源码多阶段构建：无需任何预编译的原版 JAR
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline || true
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# 安装 python3 供 Python 脚本适配器调用（脚本只用标准库）
RUN apk add --no-cache wget tzdata git openssh-client ca-certificates subversion nodejs python3 \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo Asia/Shanghai > /etc/timezone

# 前端构建产物目录（从源码仓库 frontend/dist 复制，或使用原版静态文件）
COPY --from=builder /build/target/vuln-platform.jar /app/app.jar

ENV SPRING_PROFILES_ACTIVE=test \
    TZ=Asia/Shanghai \
    VULN_STORAGE_DIR=/app/data/uploads \
    PYTHON_BIN=/usr/bin/python3 \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=12 \
    CMD wget -qO- http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
