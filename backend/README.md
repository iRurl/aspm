# 后端 Maven 源码工程（纯净版，无需原版 JAR）

这是由反编译还原并二次开发后的标准 **Maven（pom.xml）源码工程**，所有依赖（Spring Boot 3.2.12、PostgreSQL 驱动、Flyway、POI、PDFBox、springdoc、Rhino JS 引擎等）均在 `pom.xml` 中声明了精确版本，构建时直接从公共 Maven 仓库下载，**不需要任何预编译的原版 `vuln-platform.jar` 或本地 lib 目录**。

## 本地构建

环境要求：JDK 17 + Maven 3.9+

```bash
mvn clean package -DskipTests
# 产物：target/vuln-platform.jar（Spring Boot 可执行 fat jar）
```

若所在网络访问 Maven Central（`repo.maven.apache.org`）较慢或出现 TLS 中断，可在命令中指定公共镜像 settings（例如阿里云公共仓库 `https://maven.aliyun.com/repository/public`）：

```xml
<!-- settings.xml -->
<settings>
  <mirrors>
    <mirror>
      <id>aliyun-public</id>
      <url>https://maven.aliyun.com/repository/public</url>
      <mirrorOf>central</mirrorOf>
    </mirror>
  </mirrors>
</settings>
```
使用方式：`mvn -s settings.xml clean package -DskipTests`。

> 编译参数说明：`pom.xml` 中 `maven-compiler-plugin` 已配置 `<parameters>true</parameters>`（Spring MVC 参数名解析必需，不可去掉）与 `<proc>none</proc>`（反编译源码中 Lombok 生成的方法已展开，避免注解处理冲突）。

## 运行

```bash
export SPRING_PROFILES_ACTIVE=test SERVER_PORT=8080
export VULN_PG_HOST=127.0.0.1 VULN_PG_PORT=5432 VULN_PG_DB=vuln_mgmt VULN_PG_USER=vuln VULN_PG_PASSWORD=...
export VULN_UI_STATIC_DIR=/path/to/frontend/dist VULN_UI_URL=http://127.0.0.1:8080
export VULN_STORAGE_DIR=/path/to/uploads PYTHON_BIN=python3
java -jar target/vuln-platform.jar
```
数据库首次启动会自动执行 Flyway 迁移（`src/main/resources/db/migration/V1`–`V126`）。

## Docker 构建

- 仓库根目录提供了全栈多阶段构建 `Dockerfile`（前端 npm 构建 + 后端 Maven 构建 + 含 python3 运行时），可在仓库根目录直接执行：`docker build -t buque:custom .`，无需原版 JAR。
- 若已有构建好的 JAR 只想打运行时镜像，可用 `deploy/Dockerfile`。

## 代码说明

- `src/main/java/com/vuln/platform/`：完整 Spring Boot 源码（控制器、服务、领域实体、JPA 仓库、认证鉴权、工具适配器、Python 脚本适配器与执行器、清洗与脚本引擎等）。反编译还原的局部变量名为工具命名，已修复全部反编译语法问题并实测可编译运行。
- 二开重点代码：
  - `discovery/CustomApiAdapter.java`：自定义 REST API 拉取适配器（`custom-api`）
  - `discovery/PythonScriptAdapter.java` 与 `util/PythonScriptExecutor.java`：Python 脚本适配器（`python-script`）与子进程执行器
  - `web/AdapterScriptController.java`、`config/AdapterScriptInitializer.java`：Python 脚本库 CRUD、在线调试接口与内置默安 IAST 模板
  - `util/JsScriptRunner.java`、`service/CleansingService.java`、`service/CleansingProfileService.java`：Rhino JS 字段/列表清洗脚本
  - `service/ToolInstanceService.java`、`web/ToolSyncController.java`：放开的工具类型白名单与工具类型 CRUD
