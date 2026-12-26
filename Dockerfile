# 全栈纯净源码多阶段构建：前端 npm 构建 + 后端 Maven 构建 + 运行时（无需任何原版预编译文件）
# 默认使用国内公共镜像加速（阿里云 Maven 镜像 / npmmirror）；海外或官方源网络可传 --build-arg 覆盖：
#   docker build --build-arg MAVEN_MIRROR_URL=https://repo.maven.apache.org/maven2 --build-arg NPM_REGISTRY=https://registry.npmjs.org .

ARG MAVEN_MIRROR_URL=https://maven.aliyun.com/repository/public
ARG NPM_REGISTRY=https://registry.npmmirror.com

FROM node:20-alpine AS frontend-build
ARG NPM_REGISTRY
WORKDIR /fe
RUN npm config set registry "$NPM_REGISTRY"
COPY frontend/package*.json ./
RUN npm install --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-17 AS backend-build
ARG MAVEN_MIRROR_URL
WORKDIR /be
RUN printf '<settings><mirrors><mirror><id>mirror</id><name>mirror</name><url>%s</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>\n' "$MAVEN_MIRROR_URL" > /tmp/mvn-settings.xml
COPY backend/pom.xml ./
RUN mvn -B -s /tmp/mvn-settings.xml -q dependency:go-offline || true
COPY backend/src ./src
RUN mvn -B -s /tmp/mvn-settings.xml clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN apk add --no-cache wget tzdata git openssh-client ca-certificates subversion nodejs python3 \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo Asia/Shanghai > /etc/timezone

COPY --from=backend-build /be/target/vuln-platform.jar /app/app.jar
COPY --from=frontend-build /fe/dist /app/frontend

ENV SPRING_PROFILES_ACTIVE=test \
    TZ=Asia/Shanghai \
    VULN_UI_STATIC_DIR=/app/frontend \
    VULN_STORAGE_DIR=/app/data/uploads \
    PYTHON_BIN=/usr/bin/python3 \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=12 \
    CMD wget -qO- http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
