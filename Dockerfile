# 全栈纯净源码多阶段构建：前端 npm 构建 + 后端 Maven 构建 + 运行时（无需原版 vuln-platform.jar）
FROM node:20-alpine AS frontend-build
WORKDIR /fe
COPY frontend/package*.json ./
RUN npm install --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-17 AS backend-build
WORKDIR /be
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline || true
COPY backend/src ./src
RUN mvn -B clean package -DskipTests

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
