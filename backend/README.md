# BuQue 后端反编译重建工程（buque-src）

由发行包 `buque-0.1.8/backend/vuln-platform.jar`（Spring Boot fat jar，无 `.java`）反编译还原为可编译、可重新打包的工程。

## 技术栈与规模

- Java 17、Spring Boot 3.2.12（Web/Tomcat、Data JPA/Hibernate 6.4、Validation、Actuator、Flyway 9.22、PostgreSQL 驱动）
- 其他库：springdoc-openapi 2.6.0（Swagger UI）、Spring Security Crypto（BCrypt）、Lombok 注解（源码中保留 `@Generated` 方法）、Apache POI 5.2.5、PDFBox 2.0.31、commons-* 等
- 源码：`src/main/java/` 下 316 个 `.java` 文件（包名 `com.vuln.platform.*`，覆盖全部 445 个 class）
- 资源：`src/main/resources/` 下 127 个文件（`application.yml`、`application-test.yml`、`logback-spring.xml`、Flyway 迁移 `db/migration/V1`–`V124` 共 124 个 SQL，数据库共约 70 张业务表）

## 编译与重新打包

```bash
export JAVA_HOME=/path/to/jdk17   # 需要 JDK 17（javac、java）
./build.sh                       # 编译并基于原 JAR 重新打包
```

- 默认读取原 JAR：`../buque-0.1.8/backend/vuln-platform.jar`（也可通过环境变量 `ORIG_JAR` 指定）。
- 编译参数包含 `-proc:none -parameters`：
  - `-parameters` 必须保留，否则 Spring MVC 未显式命名的 `@RequestParam` 会报参数名不可用而返回 500。
  - `-proc:none` 关闭注解处理（Lombok 生成的代码已在反编译源码中以具体方法存在，重复处理会冲突）。
- 打包方式：保留原 JAR 的 Spring Boot loader、`BOOT-INF/lib` 全部依赖与 `META-INF` 等条目，替换 `BOOT-INF/classes/` 下全部 class，并用 `src/main/resources/` 叠加配置/SQL。输出为 `dist/vuln-platform.jar`。
- 依赖 JAR 从原 JAR 的 `BOOT-INF/lib` 自动提取到 `build/libs`，无需在线下载依赖。

## 部署运行

把生成的 `dist/vuln-platform.jar` 替换 `buque-0.1.8/backend/vuln-platform.jar`（保留备份），在装有 Docker 的主机执行 `docker compose up -d --build`；或直接运行：

```bash
export SPRING_PROFILES_ACTIVE=test SERVER_PORT=18080
export VULN_PG_HOST=127.0.0.1 VULN_PG_PORT=5432 VULN_PG_DB=vuln_mgmt VULN_PG_USER=vuln VULN_PG_PASSWORD=...
export VULN_UI_STATIC_DIR=/path/to/frontend-dist VULN_UI_URL=http://127.0.0.1:18080
export VULN_STORAGE_DIR=/path/to/uploads
java -jar dist/vuln-platform.jar
```

启动验证（已在本机实测）：`/actuator/health` 返回 `{"status":"UP"}`，`/api-docs`（209 个路径）、`/swagger-ui.html` 可用，登录接口 `/api/v1/auth/login` 正常。

## 接入新扫描工具（IAST / SCA 适配器）

1. **写适配器**：在 `src/main/java/com/vuln/platform/discovery/` 新增类，加 `@Component` 实现 `ToolAdapter`：
   - `adapterCode()`：唯一编码（如 `"my-iast"`），`AdapterRegistry` 会自动收集所有 `ToolAdapter` bean；
   - `supportedSourceType()`：默认 `"SAST"`，IAST 返回 `"IAST"`、SCA 返回 `"SCA"`；
   - `validateConnection(ToolInstance)`：用 `instance.getBaseUrl()` 与 `instance.getAuthConfig()`（jsonb Map，键名小写含 apikey/token/password/secret 的值会自动脱敏与保留旧值）做鉴权配置与连通性探测，失败抛 `ResponseStatusException`；
   - `pull(ToolInstance, List<Map<String,Object>> suppliedPayloads)`：返回 `new ToolAdapter.PullResult(payloads, cursor)`；每条 payload 至少包含 `"key"`（作 externalId 去重），并做字段扁平化；
   - 可选：`parseWebhook`（Webhook 推送，需验签可参考 `ContrastIastAdapter`）、`parseFile`（文件导入）、`listRemoteProjects`（远程项目列表）、`listCapabilities`。
   - 参考实现：`ContrastIastAdapter`（IAST 拉取/Webhook/HMAC 验签）、`TrivyScaAdapter`（SCA 报告解析）、`SarifAdapter`（SARIF）。
2. **放行工具类型**：修改 `service/ToolInstanceService.java` 的 `isCatalogType(ToolType)`——当前硬编码仅允许 `SONARQUBE`、`DEPENDENCY_TRACK`，会过滤工具类型列表并拒绝创建其他实例；把新工具类型的 `code` 加进去。
3. **数据初始化**：在 `src/main/resources/db/migration/` 新建 `V125__my_tools.sql`（当前最大版本 V124）：
   - 向 `tool_type(code, name, adapter_code, source_type_id)` 插入新类型，关联 `source_type`（`IAST`/`SCA`）；
   - 可创建示例 `tool_instance`（`integration_method` 选 `API_PULL`/`WEBHOOK`/`FILE_IMPORT`，绑定 `cleansing_profile` 为 `IAST_DEFAULT`/`SCA_DEFAULT` 或新建 profile）；
   - 字段映射通过 `mapping_rule(profile_id, source_path, target_field, transform, required_flag, sort_order)` 配置；payload 中的字段映射到 `externalId`、`title`、`severityLevel`、`vendorVulnId`、`location`、`vulnType`、`cveId`、`componentName`、`affectedVersionRange`、`fixedVersion`、`description` 等（支持 `transform` 转换函数，如 `SEVERITY_UPPER`、`TO_LONG`）。
4. **前端**：工具页面对认证参数使用通用 JSON 文本域（`authConfig`），放开通用类型后无需改前端即可配置；拉取流程走 `POST /api/v1/sync/preview`（预览映射）和 `POST /api/v1/sync/pull`（入库并进入漏洞账）。

## 注意事项

- 反编译代码个别局部变量名/控制流结构经过还原（如标注、字符串拼接），已做过语法修复并在本机运行验证基本功能正常；若发现其他反编译边角差异，按异常栈对照修改即可。
- 平台自带“更新包”机制（`PlatformUpdateController`/`PlatformUpdateService`，HMAC 校验 + `apply-update.ps1`）会覆盖部署文件；二开部署后慎用该更新功能，避免覆盖你的改动。

---

## 本轮定制改动（去产品授权 + 自定义工具接入 + JS 清洗脚本）

### 1. 移除系统信息的产品授权模块
- 删除了 `SystemConfigController` 的 `POST /api/v1/system/branding/license` 与 `POST /api/v1/system/config/license` 接口。
- 删除了 `PermissionCatalog` 中 `system.config.license`（导入授权）按钮权限项。
- `SystemConfigService.toBranding` / `toAdminView` 不再返回 `license*` 字段（业务本身不依赖授权状态，`isLicenseValid` 仅旧代码保留）。
- Flyway `db/migration/V125__custom_api_tools_and_remove_license.sql` 清理 `role_menu` 中 `system.config.license` 权限并预置 `CUSTOM_API` 工具类型（`adapter_code = custom-api`）。
- 前端：`Login.vue` 与 `Config.vue` 均无产品授权模块，`Roles.vue` 忽略 `system.config.license`。

### 2. 自定义工具类型与工具实例
- `ToolInstanceService.isCatalogType` 放开为所有非空 `tool_type`（不再硬编码 SonarQube / Dependency-Track），`ToolSyncController` 的 `/api/v1/tool-types` 返回全部工具类型。
- 新增工具类型接口（需权限 `discovery.tools.edit`）：
  - `POST /api/v1/tool-types`：`{ code, name, adapterCode(默认 custom-api), sourceTypeId }`
  - `PUT /api/v1/tool-types/{id}`：更新 `name / adapterCode / sourceTypeId`
  - `DELETE /api/v1/tool-types/{id}`：若仍被工具实例引用则拒绝并返回提示。
- 工具实例沿用 `POST / PUT / DELETE /api/v1/tool-instances`（`integrationMethod` 支持 `API_PULL`、`WEBHOOK`、`FILE_IMPORT`、`CICD`）。

### 3. 自定义 API 拉取适配器 `CustomApiAdapter`（adapterCode = `custom-api`）
配置存放在工具实例的 `authConfig`（JSON 对象）中，`Tools.vue` 为 `custom-api` 提供结构化表单直接维护：

| 配置键 | 说明 |
| --- | --- |
| `url` / `apiUrl` | 接口地址；相对路径时以 `baseUrl` 拼接 |
| `method` | `GET`（默认）或 `POST` 等 |
| `authType` | `NONE` / `BEARER`（`token`）/ `BASIC`（`username`、`password`）/ `API_KEY`（`apiKey`、`apiKeyHeader` 默认 `X-API-Key`、`apiKeyIn` = `header` 或 `query`） |
| `headers` / `params` | 自定义请求头与查询参数对象 |
| `body` | 非 GET 请求体字符串模板，支持 `{{page}}`、`{{size}}`、`{{pageSize}}`、`{{limit}}`、`{{offset}}` |
| `recordsPath`（别名 `listPath`、`dataPath`） | 响应 JSON 中记录数组路径，如 `data.list`，支持 `items[0].list` 索引写法；留空自动识别常见字段（`data`、`results`、`items`、`records`、`list`、`rows`） |
| `pageEnabled` | 是否循环分页拉取；`pageType` = `page` 或 `offset`，`pageParam`/`sizeParam`/`offsetParam`/`limitParam`、`pageSize`（默认 100）、`startPage`（默认 1）、`maxPages`（默认 10，上限 100）、`totalPath`（可选总条数路径，拉够即停） |
| `payloadMapping` | 可选字段重命名 `{原字段名: 目标字段名}`，发生在列表脚本之后 |
| `script` | 列表级 JS 清洗加工脚本（见下节） |
| `scriptTimeoutMs` | 脚本超时毫秒数，默认 10000（10 秒） |

适配器返回的每条 payload 会自动补齐 `key`（若缺则依次取 `externalId`、`id`、`uuid`、`bugId`、`vulnId` 或对整行 JSON 的 MD5）、`message`、`severity` 常见别名，从而可以直接绑定内置清洗模板 `IAST_DEFAULT` 或 `SCA_DEFAULT`；也可绑定自定义清洗配置。

### 4. 基于 Rhino 的 JS 脚本清洗加工（`JsScriptRunner`）
- 额外依赖 `lib/rhino-1.7.15.1.jar` 已由 `build.sh` 打入 `BOOT-INF/lib` 并登记进 `classpath.idx`（嵌套 jar 以 STORED 方式存储）。
- **安全与稳定性**：脚本运行关闭 Java 类访问（`ClassShutter` 全部拒绝）、限制解释器栈深度（500）、在独立守护线程池执行并按超时中断（默认 10 秒）。
- **列表加工脚本**（`CustomApiAdapter` 中 `authConfig.script`）：
  - 可用变量：`items`（JS 数组）、`config`（当前 `authConfig`）。
  - 三种写法都支持：① 定义 `function transform(items) { ... return items; }`；② 写顶层 `return ...`；③ 直接对 `items` 重新赋值（如 `items = items.filter(...).map(...)`）。
- **字段级清洗脚本**（映射规则 `transform = "SCRIPT"`，`transformConfig = { "script": "..." }`）：
  - 可用变量：`value`（源路径值）、`row` / `payload`（整条原始记录）。
  - 写 `return ...` 或不写 return 取最后一条表达式值；源路径留空或填 `.` 均可（留空后端自动记为 `.`）。
  - 在 `CleansingProfileService` 中已把 `SCRIPT` 加入 `TRANSFORMS` 白名单，并在 `/api/v1/cleansing-profiles/meta` 的 `transforms` 返回中提供「自定义 JS 脚本」选项；内置清洗模板不再隐藏，可直接查看/复制使用。

---

## Python 脚本适配器模块（第二轮新增）

### 模块组成
- 脚本执行器 `util/PythonScriptExecutor.java`：通过子进程调用 `python3`（可用环境变量 `PYTHON_BIN` 指定解释器；容器内需要安装 `python3`，见 `deploy/Dockerfile`）。自动将用户脚本与统一入口包装执行，捕获用户 `print` 输出作为调试日志返回；stdout 解析 `__BUQUE_PY_RESULT__` 标记后的 JSON 结果，结果输出上限 16MB，默认超时 60 秒（可配 `pythonTimeoutMs`）。每次执行使用独立临时目录并在结束后自动清理。
- Python 适配器 `discovery/PythonScriptAdapter.java`（`adapterCode = "python-script"`）：
  - 脚本来源优先级：`authConfig.script`（内联代码）→ `authConfig.scriptId`（脚本库 ID）→ `authConfig.scriptCode`（按编码引用）。
  - 传给 Python 的 `config` 字典包含实例的 `baseUrl`（作为默认值，可被 authConfig 内同名字段覆盖）以及整个 `authConfig` 全部参数。
  - 支持实例的「测试连接」（调用 Python 的 `test_connection(config)` 或执行 `pull` 探测）以及 `/sync/preview`、`/sync/pull` 拉取入库。
- 脚本库接口 `web/AdapterScriptController.java`（`/api/v1/adapter-scripts`）：
  - `GET`（列表）、`GET /{id}`（详情）、`POST`（创建）、`PUT /{id}`（更新）、`DELETE /{id}`（删除，权限 `discovery.tools.edit`）
  - `POST /test`：body `{ "content": "python代码", "baseUrl": "...", "config": {...}, "timeoutMs": 90000 }`，返回 `{ ok, totalCount, items(前50条), logs(print日志) }`，供在线调试。
- 数据库迁移 `V126__python_adapter_scripts.sql`：建 `adapter_script` 表并预置 `PYTHON_SCRIPT`（Python 脚本适配器）工具类型。
- 内置模板（`config/AdapterScriptInitializer.java` 启动时按 code 幂等初始化）：`moan-iast`（默安 IAST 模板，支持账号密码登录取 token 或直接用 token，按 `pageParam`/`sizeParam` 分页，`recordsPath` 提取列表，自动将中文/英文严重级别映射为 CRITICAL/HIGH/MEDIUM/LOW）与 `python-http-generic`。

### Python 脚本协议（人工编写规范）
推荐写法（定义函数）：
```python
def pull(config):
    # config 是 dict，读取 baseUrl、token、username、password 等参数
    # 内部可任意使用 urllib.request 等标准库发 HTTP 请求、做清洗转换，也可 print() 调试
    return [ {"key": "ID1", "message": "标题", "severity": "HIGH", "rule": "CWE-89", "component": "https://..."} ]

def test_connection(config):   # 可选，供「测试连接」调用
    return True
```
也支持线性写法：直接在顶层使用注入的 `config`（dict）与 `action`（`"pull"` 或 `"validate"`）编写逻辑，将拉取结果赋给 `items` 变量。

### 部署依赖 Python3
本机验证通过系统 `python3` 直接运行（`PYTHON_BIN=python3`）。Docker 部署时使用更新后的 `deploy/Dockerfile`（在原版基础上 `apk add ... python3` 并设置 `PYTHON_BIN=/usr/bin/python3`），模板脚本仅使用 Python 标准库，无需 pip 安装任何第三方包。若默安 IAST 接口需 HTTPS 自签证书，可设置 `authConfig.verifySsl = false`。
