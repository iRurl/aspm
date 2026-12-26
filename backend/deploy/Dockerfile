FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# 相比原版新增 python3（供 Python 脚本适配器执行脚本；脚本均基于标准库 urllib，无需额外 pip 包）
RUN apk add --no-cache wget tzdata git openssh-client ca-certificates subversion nodejs python3 \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo Asia/Shanghai > /etc/timezone

COPY backend/vuln-platform.jar /app/app.jar
COPY frontend /app/frontend

ENV SPRING_PROFILES_ACTIVE=test \
    TZ=Asia/Shanghai \
    VULN_UI_STATIC_DIR=/app/frontend \
    VULN_UI_URL=http://127.0.0.1:8080 \
    VULN_STORAGE_DIR=/app/data/uploads \
    PYTHON_BIN=/usr/bin/python3 \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=12 \
    CMD wget -qO- http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
