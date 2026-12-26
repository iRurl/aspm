# BuQue（补阙）API 接口使用手册

> 适用版本：补阙 0.1.8（二开定制版，基于 `buque` 分支源码）
> 本文档接口清单直接从后端 Controller 源码/字节码注解提取生成，共覆盖 **34 个控制器、287 个 REST 接口**，包含本次二开新增的自定义工具接入、Python 脚本适配器与脚本库、自定义清洗脚本等全部接口。

---

## 1. 概述与在线文档

- **服务默认地址**：`http://<服务器IP>:8080`（端口由 `.env` 的 `HTTP_PORT` 决定）
- **REST API 统一前缀**：`/api/v1`（本文档表格中的路径均已包含完整前缀）
- **在线 Swagger UI**：`http://<服务器IP>:8080/swagger-ui.html`（支持在线调试接口）
- **OpenAPI JSON 描述文件**：`http://<服务器IP>:8080/api-docs`（可直接导入 Apifox / Postman / Apipost 生成接口集合）

Swagger / OpenAPI 文档入口与登录接口免登录即可访问；调用业务接口需先登录获取会话 Token。

---

## 2. 认证方式与调用规范

### 2.1 登录获取 Token

平台采用**服务端会话 Token（非 JWT）**认证：

1. 调用 `POST /api/v1/auth/login` 提交账号密码，成功后返回 `token`。
2. 之后请求业务接口时在 HTTP Header 中携带：
   ```
   Authorization: Bearer <登录返回的token>
   ```

**登录请求示例：**
```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "Admin@2026"
}
```

**登录成功响应示例（字段说明）：**
```json
{
  "token": "5f3c9a2b8d1e4f6a9c0b2d4e6f8a0b1c",
  "username": "admin",
  "displayName": "系统管理员",
  "userId": 1,
  "mustChangePassword": false,
  "defaultPasswordHint": "Vuln@2026",
  "sessionIdleTimeoutMinutes": 30,
  "sessionMaxLifetimeMinutes": 480,
  "sessionCreatedAt": "2026-12-26T10:00:00Z",
  "sessionLastAccessAt": "2026-12-26T10:00:00Z",
  "sessionExpiresAt": "2026-12-26T10:30:00Z"
}
```
（`defaultPasswordHint` 仅为初始默认密码提示文案，不代表当前密码；退出登录调用 `POST /api/v1/auth/logout` 返回 `{"ok": true}` 并注销会话。）

### 2.2 会话安全与验证码规则

- **空闲超时**：默认 **30 分钟**无操作会话失效（环境变量 `VULN_SESSION_IDLE_MINUTES` 可配）。
- **最长存活**：默认 **480 分钟（8 小时）**强制过期（环境变量 `VULN_SESSION_MAX_MINUTES` 可配）。
- **登录失败与验证码**：默认连续失败 **1 次**后需要图形验证码；连续失败 **5 次**锁定账号/IP **10 分钟**（分别由 `VULN_LOGIN_CAPTCHA_AFTER`、`VULN_LOGIN_LOCK_AFTER`、`VULN_LOGIN_LOCK_MINUTES` 控制）。
  - 先调 `GET /api/v1/auth/captcha?username=admin` 获取验证码，响应字段包括：
    - `captchaId`：验证码会话 ID；`imageBase64`：完整 Data URI（`data:image/png;base64,...`，可直接赋给 `<img src>`）。
    - `required`：当前是否必须输入验证码；`locked`：是否已锁定；`lockSecondsRemaining`：剩余锁定秒数。
  - 登录时在请求体追加 `"captchaId": "...", "captchaCode": "图片中的字符"`。
  - 账号锁定时登录接口返回 **HTTP 429**，响应体含 `captchaRequired: true`、`locked: true`。
- **强制改密限制**：当账号 `mustChangePassword = true`（例如初始默认密码未改、密码过期或被管理员重置）时，调用业务接口会返回 **HTTP 403**（提示需先修改密码）。此时仅允许访问：
  - `GET /api/v1/auth/me`
  - `POST /api/v1/auth/change-password`（传 `oldPassword` 和 `newPassword`）
  - `POST /api/v1/auth/logout`
  - `GET /api/v1/system/password-policy`
  - 首次初始化写入的 `Admin@2026` 已关闭 `mustChangePassword`，不会遇到此限制。

### 2.3 免登录白名单路径

以下路径经过登录拦截器时无需携带会话 Token（业务接口自身的 API Key 校验见对应说明；所有 `OPTIONS` 预检请求也会被拦截器直接放行）：

| 路径前缀 / 路径 | 说明 |
| --- | --- |
| `/api/v1/auth/login`、`/api/v1/auth/captcha` | 登录与验证码 |
| `/api/v1/system/branding`（含 `/branding/logo`） | 系统名称、Logo 等品牌信息（不含任何授权信息） |
| `/api/v1/open/webhook/{toolInstanceCode}` | 工具 Webhook 回调（鉴权由适配器验签逻辑决定） |
| `/api/v1/open/vulnerabilities/batch`、`/api/v1/open/gate/check` | 开放推送接口（拦截器放行，但若未携带登录态则方法内强制校验实例 `apiKey`） |
| `/swagger-ui.html`、`/swagger-ui/**`、`/api-docs`、`/v3/api-docs`、`/actuator/**` | 接口文档与健康检查 |

### 2.4 权限控制（RBAC）

- 接口权限通过角色绑定的**权限码**（`perm`）控制，例如 `vuln.list`、`system.users.create`、`discovery.tools.edit`。
- 超级管理员角色（`PLATFORM_ADMIN`）拥有全部权限；普通角色需在「系统管理 → 角色权限」中勾选对应菜单和按钮权限。
- 部分接口同时做**数据范围校验**（仅能查看/操作授权范围内的项目资产、应用系统、系统模块）。
- 下表「所需权限」列列出满足其一即可的权限码（后端 `requireAny` 语义，满足任一即可通过）；为空表示「登录即可调用」。个别接口在方法内还有额外细分判断，以实际返回为准。

---

## 3. 通用请求与响应规范

### 3.1 分页参数与分页响应

列表查询接口通常支持分页 Query 参数：
- `page`：页码，**从 0 开始**（第 1 页传 `0`）。
- `size`：每页条数（常见默认 `20`）。
- 排序或其它筛选参数见各接口参数列（带 `?` 表示可选参数）。

分页响应（Spring Data `Page` 结构）示例：
```json
{
  "content": [ { "...": "..." } ],
  "totalElements": 125,
  "totalPages": 7,
  "size": 20,
  "number": 0,
  "first": true,
  "last": false,
  "empty": false
}
```
你的代码取列表数据请读 `content`，总数读 `totalElements`。**注意部分接口返回纯数组**（如 `/tool-types`、`/source-types`、`/adapter-scripts`、`/system/users`），具体以 Swagger 响应 Schema 或接口返回为准。

### 3.2 时间与错误格式

- **时间格式**：JSON 中时间统一为 ISO-8601 字符串（含时区偏移，如 `"2026-12-26T10:30:00+08:00"`）。
- **统一业务错误格式**：平台通过 `ApiExceptionHandler`（`@RestControllerAdvice`）统一处理异常，返回 JSON 包含 HTTP 状态码与中文错误说明：
  ```json
  {
    "status": 400,
    "message": "具体错误原因说明"
  }
  ```
  其中登录失败/锁定异常（`LoginDeniedException`）还会额外返回 `captchaRequired`（布尔，是否需要验证码）和 `locked`（布尔，是否已锁定）两个字段：
  ```json
  { "status": 400, "message": "请输入验证码", "captchaRequired": true, "locked": false }
  ```

- **常见 HTTP 状态码**：
  - `400 Bad Request`：参数缺失/格式错误、`@Valid` 校验失败、Python/JS 脚本运行或超时错误、外键数据仍被引用无法删除、上游参数不合法等
  - `401 Unauthorized`：未登录、Token 已过期/注销、开放接口 `X-Api-Key` 缺失或不匹配
  - `403 Forbidden`：当前角色无对应权限码、无资产数据范围权限，或 `mustChangePassword=true` 未改密访问受限接口
  - `404 Not Found`：资源不存在、实例编码不存在，或接口已移除（如产品授权接口已删除）
  - `409 Conflict`：唯一编码重复冲突（如工具类型 `code` 已存在）、内置 `SONAR_DEFAULT` 清洗配置删除或解绑保护
  - `429 Too Many Requests`：登录失败次数过多导致账号/IP 被临时锁定（响应含 `locked: true`）
  - `502 Bad Gateway`：`custom-api` 等适配器请求第三方上游接口失败（`message` 中含上游请求错误原因）

### 3.3 文件上传与下载

- **上传 Excel / 导入报告 / 附件**：请求类型 `multipart/form-data`，文件字段名通常为 `file`（如 `curl -F "file=@xxx.xlsx"`）。
- **下载模板 / 导出报告 / 下载附件**：响应为二进制流（`application/octet-stream` 或 Excel/PDF MIME），代码中需按字节流保存为文件，不要按 JSON 解析。

---

## 4. 快速上手示例

### 4.1 curl 调用示例

```bash
BASE="http://127.0.0.1:8080/api/v1"

# 1. 登录获取 Token（提取 token 字段）
TOKEN=$(curl -s -X POST "$BASE/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@2026"}' | sed -n 's/.*"token"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')

echo "Token=$TOKEN"

# 2. 查询漏洞列表（第 1 页，每页 10 条）
curl -s "$BASE/vulnerabilities?page=0&size=10" -H "Authorization: Bearer $TOKEN"

# 3. 获取当前用户信息
curl -s "$BASE/auth/me" -H "Authorization: Bearer $TOKEN"
```

### 4.2 Python 客户端封装示例（可直接复用）

```python
import requests

class BuQueClient:
    def __init__(self, base_url="http://127.0.0.1:8080", username="admin", password="Admin@2026"):
        self.base = base_url.rstrip("/") + "/api/v1"
        self.username = username
        self.password = password
        self.token = None
        self.session = requests.Session()
        self.login()

    def login(self):
        r = self.session.post(self.base + "/auth/login",
                              json={"username": self.username, "password": self.password}, timeout=15)
        r.raise_for_status()
        self.token = r.json()["token"]

    def request(self, method, path, **kwargs):
        if not self.token:
            self.login()
        headers = kwargs.pop("headers", {})
        headers["Authorization"] = f"Bearer {self.token}"
        r = self.session.request(method, self.base + path, headers=headers, timeout=120, **kwargs)
        if r.status_code == 401:
            self.login()
            headers["Authorization"] = f"Bearer {self.token}"
            r = self.session.request(method, self.base + path, headers=headers, timeout=120, **kwargs)
        r.raise_for_status()
        return r.json() if r.content else {}

    def list_vulnerabilities(self, page=0, size=20, **filters):
        params = {"page": page, "size": size, **filters}
        return self.request("GET", "/vulnerabilities", params=params)

if __name__ == "__main__":
    cli = BuQueClient("http://127.0.0.1:8080", "admin", "Admin@2026")
    page = cli.list_vulnerabilities(page=0, size=10, keyword="SQL")
    print("总条数:", page.get("totalElements"))
    for item in page.get("content", []):
        print(item.get("id"), item.get("title"), item.get("severityLevel"))
```

---

## 5. 二开新增与扩展接口详解（重点）

### 5.1 自定义工具类型 CRUD

不再受系统内置类型限制，可通过接口任意创建工具类型：

| 接口 | 说明 |
| --- | --- |
| `GET /api/v1/tool-types` | 查询全部工具类型（含自定义类型，按 ID 排序） |
| `POST /api/v1/tool-types` | 新建工具类型，权限 `discovery.tools.edit` |
| `PUT /api/v1/tool-types/{id}` | 更新工具类型名称、适配器或来源类型，权限 `discovery.tools.edit` |
| `DELETE /api/v1/tool-types/{id}` | 删除工具类型（若仍被工具实例引用会返回 400/409 提示先删除实例） |

**新建自定义工具类型请求体：**
```json
{
  "code": "MY_MOAN_IAST",
  "name": "默安 IAST 平台",
  "adapterCode": "python-script",
  "sourceTypeId": 2
}
```
- `adapterCode` 可选值（不传或留空时后端默认填 `custom-api`）：
  - `custom-api`：通用 REST API 拉取适配器（无需写代码，配置参数即可拉取）
  - `python-script`：Python 脚本适配器（编写 Python 代码对接任意工具）
  - 内置：`sonarqube`、`dependency-track`、`contrast-iast`、`trivy-sca`、`sarif` 等
- `sourceTypeId` 为来源类型 ID（可通过 `GET /api/v1/source-types` 查询，`SAST`/`IAST`/`SCA` 等），也可为 `null`。

### 5.2 自定义 REST API 拉取（`custom-api` 适配器）

无需编码即可对接返回 JSON 的第三方平台接口。

1. **创建工具实例**：`POST /api/v1/tool-instances`（权限 `discovery.tools.edit` 或 `discovery.sync.run`）
```json
{
  "code": "custom-iast-01",
  "name": "自定义 IAST 接口实例",
  "toolTypeId": 9,
  "baseUrl": "https://iast.example.com",
  "cleansingProfileId": 5,
  "integrationMethod": "API_PULL",
  "status": "ACTIVE",
  "authConfig": {
    "url": "/api/v1/vulns",
    "method": "GET",
    "authType": "BEARER",
    "token": "your-third-party-token",
    "headers": {"X-Team": "security"},
    "params": {"projectId": "1001"},
    "recordsPath": "data.list",
    "pageEnabled": true,
    "pageType": "page",
    "pageParam": "page",
    "sizeParam": "size",
    "pageSize": 100,
    "startPage": 1,
    "maxPages": 20,
    "script": "items = items.map(it => ({ key: String(it.id), message: it.title, severity: it.level, component: it.url }));"
  }
}
```

2. **`authConfig` 配置参数说明（`custom-api`）**

| 字段 | 类型 / 默认值 | 说明 |
| --- | --- | --- |
| `url`（或 `apiUrl`） | 字符串 | 接口路径；相对路径会自动拼到实例 `baseUrl` 后，也可填完整 http(s) URL |
| `method` | `GET`（默认） | HTTP 方法（`GET` / `POST` 等） |
| `authType` | `NONE` | `NONE` / `BEARER`（配合 `token` 拼 `Authorization: Bearer`）/ `BASIC`（配合 `username`、`password`）/ `API_KEY` |
| `apiKey` | 字符串 | `authType=API_KEY` 时的密钥值 |
| `apiKeyHeader`、`apiKeyIn` | `apiKeyIn=header`（默认） | `apiKeyIn` 为 `header`（默认）时 Header 名取 `apiKeyHeader`（默认 `X-API-Key`）；为 `query` 时拼到 URL 查询参数，参数名取 `apiKeyHeader`（默认 `api_key`） |
| `headers`、`params` | 对象 | 自定义请求头与查询参数 |
| `body`（或 `bodyTemplate`） | 字符串 | 非 GET 请求体模板，支持占位符 `{page}`、`{size}`、`{pageSize}`、`{limit}`、`{offset}`（其中 `size`/`pageSize`/`limit` 均为每页条数） |
| `recordsPath`（别名 `listPath`/`dataPath`） | 字符串 | 响应中记录数组路径，如 `data.list`；留空自动查找 `data`/`results`/`items`/`list` 等常见字段 |
| `pageEnabled`（别名 `pagination`） | `false` | 是否循环分页拉取 |
| `pageType` | `page` | `page`（页码分页，参数 `pageParam`/`sizeParam`）或 `offset`（偏移量分页，参数 `offsetParam` 默认 `offset`、`limitParam` 默认取 `limitParam` 或 `limit`） |
| `pageParam`/`sizeParam`/`pageSize`/`startPage`/`maxPages` | `page`/`size`/`100`/`1`/`10` | 页码与大小参数名、每页条数、起始页与最大页数保护上限（`maxPages` 限制在 1~100 之间） |
| `totalPath` | 可选 | 响应中总条数路径（如 `data.total`），拉够总条数自动停止 |
| `script` | 可选 | 列表级 JS 清洗脚本（Rhino 引擎执行，见 5.4 节说明） |
| `payloadMapping` | 对象 | 可选字段重命名（脚本处理后执行） |

**编辑注意**：`authConfig` 中键名含 `token`/`password`/`apikey`/`secret` 的值在接口返回时会脱敏为 `******`；修改保存时若传回 `******` 或空字符串，后端会自动保留原值，不会覆盖成空。

3. **测试、预览与执行拉取**

| 接口 | 请求体 / 参数 | 说明 |
| --- | --- | --- |
| `POST /api/v1/tool-instances/{id}/test-connection` | 无 Body | 连通性测试（`custom-api` 会请求接口验证连通；`python-script` 调用脚本连接测试） |
| `POST /api/v1/sync/preview?limit=10` | JSON：`{"toolInstanceCode": "custom-iast-01", "defaultProjectAssetId": 1, "defaultAppSystemId": 2, "defaultAppSubsystemId": 3}` | 预览拉取与字段映射结果，**不写入漏洞库** |
| `POST /api/v1/sync/pull` | 同上（可加 `"taskName": "我的同步任务"`） | 正式拉取并清洗入库，返回 `inserted`、`updated`、`skipped`、`scanTaskId` 等统计 |
| `POST /api/v1/sync/import-file?toolInstanceCode=xxx` | multipart 文件 `file`（其它可选参数见第 6 节接口表） | 导入文件（需适配器支持 `parseFile`，如 SARIF / Trivy） |
| `POST /api/v1/open/webhook/{toolInstanceCode}` | 原始请求体字节（通常为 JSON） | Webhook 推送（免登录，由适配器 `parseWebhook` 处理；可通过 Header `X-Default-Project-Id`、`X-Default-App-System-Id`、`X-Default-App-Subsystem-Id` 指定默认归属资产 ID） |

> 拉取/入库响应统一为 `SyncPullResponseDto`，字段说明见 5.5 节末尾的「`SyncPullResponseDto` 响应字段表」。
> `custom-api` 与 `python-script` 对返回单条记录还内置了字段兜底归一：`key` 缺失时自动取 `externalId`/`id`/`uuid`/`bugId`/`vulnId`；`message` 缺失时取 `title`/`name`/`vulnName`；`severity` 缺失时取 `level`/`severityLevel`/`riskLevel`。两者也都支持可选 `payloadMapping`（`{"脚本输出字段": "目标字段"}`）做字段重命名。

### 5.3 Python 脚本适配器与脚本库（`python-script` 与 `/adapter-scripts`）

支持编写 Python 代码对接任意第三方安全工具（如默安 IAST 等），平台容器已内置 `python3`（Docker 运行时需安装 python3，本仓库 Dockerfile 已安装）。

#### 脚本编写协议

**方式 A：函数式（推荐）**
```python
def pull(config):
    # config 是 dict：包含 baseUrl（实例地址）以及 authConfig 中的所有键值
    # 使用 Python 标准库 urllib.request 请求第三方接口并加工返回 dict 列表
    return [
        {
            "key": "MOAN-001",          # 外部唯一编号（去重主键，必填）
            "message": "SQL注入漏洞",    # 漏洞标题
            "severity": "HIGH",         # CRITICAL / HIGH / MEDIUM / LOW
            "rule": "CWE-89",           # 规则编号
            "component": "https://...", # 位置
            "type": "VULNERABILITY",
            "sourceTypeCode": "IAST"
        }
    ]

def test_connection(config):           # 可选：供「测试连接」调用，返回 True 表示连通
    return True
```

**方式 B：线性脚本（不定义函数）**
直接在顶层使用注入的全局变量 `config`（dict）和 `action`（`"pull"` 或 `"validate"`），把结果赋给 `items` 变量即可。

**其它约定**：
- 脚本中 `print(...)` 输出不会混入结果数据，会自动收集到测试接口的 `logs` 字段返回，方便调试。
- 结果也可返回 `{"items": [...], "cursor": "..."}` 结构。
- 执行默认超时 60 秒，可在实例 `authConfig.pythonTimeoutMs` 配置（毫秒，上限 600000 毫秒即 10 分钟）。
- 线性脚本的结果变量名支持 `items` 或 `result`；`action` 变量值为 `"pull"`（拉取）或 `"validate"`（连通性测试）。

#### 脚本库接口 `/api/v1/adapter-scripts`

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| GET | `/api/v1/adapter-scripts` | 查询脚本库全部脚本（内置模板排前） | 登录且有工具查看权限 |
| GET | `/api/v1/adapter-scripts/{id}` | 查询单个脚本详情（含代码） | 同上 |
| POST | `/api/v1/adapter-scripts` | 新建脚本（`code` 唯一） | `discovery.tools.edit` |
| PUT | `/api/v1/adapter-scripts/{id}` | 更新脚本名称、描述、代码 | `discovery.tools.edit` |
| DELETE | `/api/v1/adapter-scripts/{id}` | 删除脚本 | `discovery.tools.edit` |
| POST | `/api/v1/adapter-scripts/test` | **在线测试运行脚本（不写入平台漏洞库）** | `discovery.tools.edit` 或 `discovery.sync.run` |

**新建脚本请求体：**
```json
{
  "code": "moan-iast-prod",
  "name": "默安 IAST 生产环境拉取",
  "language": "python",
  "description": "对接生产默安 IAST 平台",
  "content": "def pull(config):\n    return []\n"
}
```

**在线测试脚本 `/api/v1/adapter-scripts/test`**
```json
// 请求体
{
  "content": "def pull(config):\n    print('拉取中', config.get('baseUrl'))\n    return [{'key':'1','message':'test','severity':'HIGH'}]\n",
  "baseUrl": "https://iast.example.com",
  "config": {"token": "abc123"},
  "timeoutMs": 90000
}

// 响应示例
{
  "ok": true,
  "totalCount": 1,
  "items": [{"key": "1", "message": "test", "severity": "HIGH"}],
  "logs": "拉取中 https://iast.example.com"
}
```
接口说明：若不传 `content` 而传 `scriptId`，则测试脚本库中已有的脚本；`items` 最多返回前 50 条预览，`totalCount` 为全部条数。脚本语法/运行错误会以 HTTP 400 返回，错误信息在 `message` 字段中包含 Python 异常栈尾部。

#### 使用 Python 脚本创建工具实例

在工具实例 `authConfig` 中三选一指定脚本（优先级从高到低）：
- `{"script": "def pull(config): ..."}`：直接内联 Python 代码（优先级最高）
- `{"scriptId": 3}`：引用脚本库 ID 为 3 的脚本（脚本库更新后实例自动使用新代码）
- `{"scriptCode": "moan-iast"}`：按脚本库 `code` 编码引用脚本

其它键（如 `token`、`listPath`）原样作为 `config` 字典传给 Python 脚本。

### 5.4 JS 脚本清洗（`custom-api` 列表脚本与清洗规则 `SCRIPT`）

平台内置 Rhino JS 引擎，提供两层脚本加工能力：

1. **列表加工脚本（拉取阶段）**：即 `custom-api` 的 `authConfig.script`，处理整个拉取数组：
   - 变量：`items`（JS 数组）、`config`（authConfig 对象）
   - 支持三种写法：① 定义 `function transform(items) { ... return items; }`；② 顶层 `return ...`；③ 直接对 `items` 重新赋值。
   - 安全约束：禁止访问 Java 类（沙箱拦截），默认超时 10 秒（可用 `scriptTimeoutMs` 配置）。

2. **字段级清洗脚本（映射阶段）**：在清洗配置的映射规则中设置 `"transform": "SCRIPT"`，`transformConfig` 为 JSON 对象 `{"script": "..."}`（`code` 键也可作为脚本内容别名）：
   - 变量：`value`（源路径取到的原值）、`row`（或别名 `payload`，整条原始 JSON 对象）
   - 写法：包含 `return` 时按函数返回结果；不写 `return` 则取最后一条表达式的值。超时固定 10 秒。
   - 注意：当 `sourcePath` 取不到值时非 SCRIPT 规则会按必填规则跳过/报错，而 `SCRIPT` 规则即使源值为空也会执行（便于在脚本里基于整条 `row` 计算值）。
   - `sourcePath` 可填具体字段路径或 `.`（代表整条原始记录）。
   - `targetField` 为平台字段（`externalId`、`title`、`severityLevel`、`vendorVulnId`、`location`、`cveId`、`componentName`、`affectedVersionRange`、`fixedVersion`、`description`、`remediation` 等，或扩展字段键名），通过 `GET /api/v1/cleansing-profiles/meta` 可获取全部可选目标字段与转换类型列表。

**更新清洗规则的接口**：`PUT /api/v1/cleansing-profiles/{id}/rules`，Body 为规则数组（整体替换）：
```json
[
  { "sourcePath": "key", "targetField": "externalId", "transform": "", "requiredFlag": true, "sortOrder": 10 },
  { "sourcePath": "message", "targetField": "title", "transform": "SCRIPT", "transformConfig": { "script": "return String(value).trim().toUpperCase();" }, "requiredFlag": true, "sortOrder": 20 },
  { "sourcePath": "severity", "targetField": "severityLevel", "transform": "SEVERITY_UPPER", "requiredFlag": true, "sortOrder": 30 }
]
```

### 5.5 开放接口（外部系统 / CI/CD 主动推送漏洞）

开放接口供外部流水线或第三方平台**主动推送**数据，无需登录会话 Token，但需要 **API Key** 认证：
- 在目标工具实例的 `authConfig` 中预先配置 `"apiKey": "你的密钥"`（或 `openApiKey`）。
- 请求时通过 Header `X-Api-Key: 你的密钥` 或 `Authorization: Bearer 你的密钥` 携带。

#### （1）批量推送标准漏洞数据
`POST /api/v1/open/vulnerabilities/batch`（请求类型 `application/json`）

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `toolInstanceCode` | 是 | 平台工具实例编码（该实例关联来源类型/清洗属性） |
| `taskName` | 否 | 批次任务名称（不填自动生成） |
| `defaultProjectAssetId` | 否 | 默认归属项目资产 ID |
| `defaultAppSystemId` | 否 | 默认归属应用系统 ID |
| `defaultAppSubsystemId` | 否 | 默认归属系统模块 ID |
| `items` | 是 | 漏洞数组（`@NotEmpty` 非空），元素字段见下表 |
| `pipeline`、`sourceType` | 否 | DTO 预留可选字段（`Map` / `String`），当前批量入库接口主流程以 `toolInstanceCode` 与 `items` 为准 |

`items` 元素（`NormalizedFindingDto`）常用字段：
- `title`（标题）、`severityLevel`（`CRITICAL`/`HIGH`/`MEDIUM`/`LOW`）、`externalId`（外部唯一 ID）、`vendorVulnId`（厂商编号/CVE 规则编号）、`cveId`、`location`（文件/URL 位置）、`vulnType`（漏洞类型）、`description`、`impact`、`remediation`、`cweId`、`cvssScore`、`componentName`、`affectedVersionRange`、`fixedVersion`、`sourceTypeCode`（IAST/SCA 等）、`projectAssetId`/`appSystemId`/`appSubsystemId`（单条指定归属，优先级高于默认归属）

**curl 调用示例：**
```bash
curl -X POST "http://127.0.0.1:8080/api/v1/open/vulnerabilities/batch" \
  -H "Content-Type: application/json" \
  -H "X-Api-Key: 你的实例APIKey" \
  -d '{
    "toolInstanceCode": "custom-iast-01",
    "taskName": "CI流水线安全扫描推送",
    "defaultProjectAssetId": 1,
    "items": [
      {
        "externalId": "ci-2026-0001",
        "title": "SQL注入漏洞示例",
        "severityLevel": "HIGH",
        "location": "http://app/api/order?id=1",
        "cveId": "",
        "remediation": "使用参数化查询"
      }
    ]
  }'
```
响应为同步拉取/入库结果 `SyncPullResponseDto`，完整字段如下：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `scanTaskId` | Long | 本次生成的扫描/检测任务 ID |
| `syncJobId` | Long | 同步任务记录 ID（同步模式返回） |
| `rawUpserted` | int | 原始发现写入/更新条数 |
| `inserted` / `updated` | int | 新增漏洞条数 / 更新已有漏洞条数 |
| `skipped` / `rejected` | int | 被跳过规则过滤条数 / 因必填字段或映射失败被拒绝条数 |
| `autoClosed` | int | 本次自动关闭的漏洞条数 |
| `gateResult` | String | 门禁结果：`PASS`（通过）/ `FAIL`（不通过）；未配置或未触发门禁评估时可能为 `null` |
| `gateReason` | String | 门禁结论原因说明（如命中的策略原因） |
| `asyncAccepted` | Boolean | 是否已转为异步受理（如带代码仓库地址触发 Sonar 编排任务时立即返回受理） |
| `status` / `message` | String | 任务状态 / 附加说明消息 |

#### （2）门禁校验接口
`POST /api/v1/open/gate/check`（Header 同样需 `X-Api-Key`，或携带有效登录 Token）
```json
{ "toolInstanceCode": "custom-iast-01" }
```
用于校验调用方是否持有指定实例的正确 API Key，成功返回 `{"decision": "pass", "message": "...", "toolInstanceCode": "..."}`（注意此处 `decision` 固定为小写 `"pass"`，仅表示密钥校验通过，**真实门禁放行结论请以推送接口返回的 `gateResult`（`PASS`/`FAIL`）或检测任务详情为准**）。

---

## 6. 全量接口清单（按模块分组）

说明：
- 路径列均为完整 API 路径（已含 `/api/v1` 前缀）；参数名后带 `?` 表示可选（`required=false`）或带 `defaultValue` 默认值。
- 「主要参数」列分别列出路径变量（`路径:`）、Query 查询参数（`参数:`）、multipart 文件表单字段（`表单/文件:`）、自定义请求头（`Header:`）与 JSON 请求体类型（`JSON Body:`）。`Map<String, Object>` 类型请求体的具体业务键名可结合第 5 节说明或在线 Swagger 查看。
- 「所需权限」列直接提取自 Controller 方法内 `requireAny(...)` 权限校验，多个权限码为「满足其一即可」语义；标注「登录即可」的接口由登录拦截器校验会话，部分接口在方法内部还会调用 `dataScopeService` 检查资产数据范围，或服务层内做更细粒度校验。
- `POST /api/v1/open/...` 两个开放接口支持二选一：携带已登录的会话 Token，或携带实例配置的 `X-Api-Key`。
- 在线 Swagger UI 地址：`http://<服务器IP>:<端口>/swagger-ui.html`；OpenAPI JSON：`/api-docs`。

### 一、认证与系统基础

#### 认证与会话（`AuthController`）

用户登录、退出、验证码、获取当前登录用户信息与修改密码。登录接口无需认证。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/auth/login` | 用户登录获取 Token | JSON Body：`AuthController.LoginRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/auth/captcha` | 获取登录图形验证码 | 参数: `username?` | 登录即可 |
| POST | `/api/v1/auth/logout` | 退出登录 | — | 登录即可 |
| POST | `/api/v1/auth/change-password` | 修改登录密码 | JSON Body：`AuthController.ChangePasswordRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/auth/me` | 查询当前登录用户信息 | — | 登录即可 |

#### 用户偏好设置（`UserPrefController`）

当前登录用户的个性化偏好（如漏洞列表自定义列配置）读写。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/me/prefs/{key:.+}` | 查询详情 | 路径: `key` | 登录即可 |
| PUT | `/api/v1/me/prefs/{key:.+}` | 保存用户偏好 | 路径: `key`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/me/prefs/{key:.+}` | 删除 | 路径: `key` | 登录即可 |

#### 用户、角色与组织架构（`SystemController`）

用户维护、角色与菜单权限、组织架构部门、菜单权限目录与当前用户菜单。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/org-units` | 查询组织部门列表 | — | 登录即可 |
| GET | `/api/v1/system/users` | 查询用户列表 | — | 登录即可 |
| GET | `/api/v1/system/roles` | 查询角色列表 | — | 登录即可 |
| GET | `/api/v1/system/roles/{id}` | 查询角色详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/system/roles` | 新建角色 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.roles.create |
| PUT | `/api/v1/system/roles/{id}` | 更新角色信息 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.roles.edit |
| DELETE | `/api/v1/system/roles/{id}` | 删除角色 | 路径: `id` | system.roles.delete |
| PUT | `/api/v1/system/roles/{id}/config` | 保存角色权限配置 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.roles.config |
| GET | `/api/v1/system/menu-catalog` | 查询菜单权限目录 | — | 登录即可 |
| GET | `/api/v1/system/me` | 查询当前登录用户信息 | — | 登录即可 |
| POST | `/api/v1/system/org-units` | 新建组织部门 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.org.create |
| PUT | `/api/v1/system/org-units/{id}` | 更新组织部门 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.org.edit |
| DELETE | `/api/v1/system/org-units/{id}` | 删除组织部门 | 路径: `id` | system.org.delete |
| POST | `/api/v1/system/users` | 新建用户 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.users.create |
| PUT | `/api/v1/system/users/{id}` | 更新用户账号 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.users.resetPassword |

#### 系统配置与来源类型（`SystemConfigController`）

系统品牌信息（产品名称/版本/简介/Logo）、漏洞字段目录配置、去重/防跳过规则、自动关闭规则、门禁策略、密码策略、来源类型（漏洞类型）目录、监管匹配规则等。已移除产品授权接口。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/branding` | 查询品牌信息 | — | 登录即可 |
| GET | `/api/v1/system/branding/logo` | 下载品牌 Logo | — | 登录即可 |
| GET | `/api/v1/system/config` | 查询配置 | — | 登录即可 |
| PUT | `/api/v1/system/config` | 更新配置 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.config.editProduct |
| POST | `/api/v1/system/config/logo` | 上传品牌 Logo | 表单/文件: `file`（multipart/form-data） | system.config.uploadLogo |
| GET | `/api/v1/system/ingest-skip-rules` | 查询入库跳过规则 | — | 登录即可 |
| GET | `/api/v1/system/ingest-skip-rules/primary` | 查询主去重规则 | — | 登录即可 |
| PUT | `/api/v1/system/ingest-skip-rules/primary` | 更新主去重规则 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.vuln-config.dedupRule<br>system.config.dedupRule |
| GET | `/api/v1/system/vuln-auto-close-rule` | 查询自动关闭规则 | — | 登录即可 |
| PUT | `/api/v1/system/vuln-auto-close-rule` | 更新自动关闭规则 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.vuln-config.dedupRule<br>system.config.dedupRule |
| GET | `/api/v1/system/regulatory-match-rule` | 查询监管匹配规则 | — | 登录即可 |
| PUT | `/api/v1/system/regulatory-match-rule` | 更新监管匹配规则 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.vuln-config.dedupRule<br>system.config.dedupRule |
| GET | `/api/v1/system/source-types` | 查询来源类型目录 | — | system.vuln-config<br>system.vuln-config.dedupRule<br>system.config.dedupRule |
| PUT | `/api/v1/system/source-types` | 保存来源类型目录 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.vuln-config.dedupRule<br>system.config.dedupRule |
| GET | `/api/v1/system/task-gate-policies` | 查询任务门禁策略列表 | — | discovery.gate<br>discovery.gate.manage<br>system.vuln-config.gatePolicy |
| GET | `/api/v1/system/task-gate-policies/{id}/triggers` | 查询门禁触发记录 | 路径: `id`<br>参数: `page?`（默认 0）, `size?`（默认 20）, `keyword?`, `from?`, `to?` | discovery.gate<br>discovery.gate.manage<br>system.vuln-config.gatePolicy |
| POST | `/api/v1/system/task-gate-policies` | 新建任务门禁策略 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.gate.manage<br>system.vuln-config.gatePolicy |
| PUT | `/api/v1/system/task-gate-policies/{id}` | 更新任务门禁策略 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.gate.manage<br>system.vuln-config.gatePolicy |
| DELETE | `/api/v1/system/task-gate-policies/{id}` | 删除任务门禁策略 | 路径: `id` | discovery.gate.manage<br>system.vuln-config.gatePolicy |
| GET | `/api/v1/system/password-policy` | 查询密码策略 | — | 登录即可 |
| PUT | `/api/v1/system/password-policy` | 更新密码策略 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.password-policy.edit |

#### 漏洞字段目录（`VulnFieldDefController`）

查询漏洞表单可用字段定义（`sourceType` 可选过滤来源类型）与系统字段目录管理。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vuln-fields` | 查询表单可选字段列表 | 参数: `sourceType?` | 登录即可 |
| GET | `/api/v1/system/vuln-fields` | 查询全部（含停用/未发布） | — | system.field-catalog |
| POST | `/api/v1/system/vuln-fields` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.field-catalog.edit |
| PUT | `/api/v1/system/vuln-fields/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.field-catalog.edit |
| DELETE | `/api/v1/system/vuln-fields/{id}` | 删除 | 路径: `id` | system.field-catalog.edit |

#### Excel 批量导入（`ExcelImportController`）

组织架构与用户账号的 Excel 模板下载与批量导入。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/org-units/import-template` | 下载组织导入模板 | — | 登录即可 |
| POST | `/api/v1/system/org-units/import` | Excel 导入组织部门 | 表单/文件: `file`（multipart/form-data） | system.org.import |
| GET | `/api/v1/system/users/import-template` | 下载用户导入模板 | — | 登录即可 |
| POST | `/api/v1/system/users/import` | Excel 导入用户账号 | 表单/文件: `file`（multipart/form-data） | system.users.import |

#### 操作日志（日志管理）（`OpLogController`）

平台操作审计日志查询与元数据（分类、等级选项）查询。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/op-logs` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `category?`, `level?`, `action?`, `keyword?`, `from?`, `to?` | 登录即可 |
| GET | `/api/v1/system/op-logs/meta` | 查询元数据（字段与转换器选项） | — | 登录即可 |

#### 运维日志（`OpsLogController`）

运维日志文件列表、单文件下载与打包下载。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/ops-logs` | 列表查询 | — | 登录即可 |
| GET | `/api/v1/system/ops-logs/file` | 获取/下载文件内容 | — | 登录即可 |
| GET | `/api/v1/system/ops-logs/pack` | 打包下载日志文件 | 参数: `category?` | 登录即可 |

#### 消息通知与 SMTP（`NotificationController`）

站内信查询、标记已读、未读数、通知事件配置与白名单到期提醒参数、邮件 SMTP 配置与试发送。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/notification-events` | 查询通知事件配置 | — | system.notifications<br>system.notifications.edit |
| PUT | `/api/v1/notification-events/{code}` | 更新通知事件配置 | 路径: `code`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.notifications.edit |
| GET | `/api/v1/system/mail` | 查询邮件 SMTP 配置 | — | system.notifications<br>system.notifications.edit |
| PUT | `/api/v1/system/mail` | 保存邮件 SMTP 配置 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.notifications.edit |
| POST | `/api/v1/system/mail/test` | 测试发送邮件 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.notifications.edit |
| GET | `/api/v1/notifications` | 查询我发起的列表 | 参数: `keyword?`, `readStatus?`（默认 ALL）, `eventCode?`, `from?`, `to?`, `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| GET | `/api/v1/notifications/preview` | 预览（不入库） | — | 登录即可 |
| GET | `/api/v1/notifications/unread-count` | 查询未读消息数 | — | 登录即可 |
| POST | `/api/v1/notifications/{id}/read` | 标记消息已读 | 路径: `id` | 登录即可 |
| POST | `/api/v1/notifications/read-all` | 全部标记已读 | — | 登录即可 |

### 二、漏洞中心与处置

#### 漏洞中心（`VulnerabilityController`）

漏洞列表查询、详情、新建、修改、删除、Excel 导入与模板下载、处置流转、批量处置、处置历史与工作流进度。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vulnerabilities` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `severity?`, `dispositionStatus?`, `keyword?`, `updatedFrom?`, `updatedTo?`, `appSystemId?`, `appSubsystemId?`, `toolInstanceId?`, `inBaseline?`, `whitelisted?`, `regulatory?`, `regulatorySource?`, `excludeTrackExempted?`, `conditions?` | 登录即可 |
| GET | `/api/v1/vulnerabilities/{id}` | 查询详情 | 路径: `id`<br>参数: `enrich?`（默认 true） | 登录即可 |
| GET | `/api/v1/vulnerabilities/{id}/op-logs` | 查询漏洞操作日志 | 路径: `id`<br>参数: `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| POST | `/api/v1/vulnerabilities` | 新建 | JSON Body：`VulnCreateRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/vulnerabilities/import-template` | 下载导入模板 | — | 登录即可 |
| POST | `/api/v1/vulnerabilities/import` | Excel 导入漏洞 | 表单/文件: `file`（multipart/form-data） | 登录即可 |
| PUT | `/api/v1/vulnerabilities/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`VulnUpdateRequest`（Schema 见 Swagger） | 登录即可 |
| DELETE | `/api/v1/vulnerabilities/{id}` | 删除 | 路径: `id`<br>参数: `remark?` | 登录即可 |
| PATCH | `/api/v1/vulnerabilities/{id}/disposition` | 更新处置状态 | 路径: `id`<br>JSON Body：`VulnDispositionRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/vulnerabilities/{id}/disposition-history` | 查询处置历史 | 路径: `id` | 登录即可 |
| GET | `/api/v1/vulnerabilities/{id}/workflow-progress` | 查询工作流处理进度 | 路径: `id` | 登录即可 |
| POST | `/api/v1/vulnerabilities/batch-disposition` | 批量处置 | JSON Body：`VulnBatchDispositionRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/ingest-skip-rules` | 查询跳过规则列表 | — | 登录即可 |

#### 漏洞白名单（`VulnWhitelistController`）

漏洞白名单规则管理、撤销、加白漏洞与证明材料附件上传/下载。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vuln-whitelist` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `status?`, `keyword?` | 登录即可 |
| GET | `/api/v1/vuln-whitelist/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/vuln-whitelist` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/vulnerabilities/{id}/whitelist` | 将漏洞加入白名单 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| PATCH | `/api/v1/vuln-whitelist/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/vuln-whitelist/{id}/revoke` | 撤销记录（如撤销白名单） | 路径: `id` | 登录即可 |
| POST | `/api/v1/vuln-whitelist/{id}/attachments` | 上传附件 | 路径: `id`<br>表单/文件: `file`（multipart/form-data） | 登录即可 |
| GET | `/api/v1/vuln-whitelist/{id}/attachments/{attachmentId}` | 下载附件 | 路径: `id`, `attachmentId` | 登录即可 |
| DELETE | `/api/v1/vuln-whitelist/{id}/attachments/{attachmentId}` | 删除附件 | 路径: `id`, `attachmentId` | 登录即可 |

#### 漏洞基线（`VulnBaselineController`）

漏洞基线 CRUD 与基线成员（漏洞条目）管理。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vuln-baselines` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `status?`, `scopeType?`, `scopeId?`, `keyword?` | 登录即可 |
| POST | `/api/v1/vuln-baselines` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.baseline<br>vuln.list.baseline<br>vuln.detail.baseline<br>vuln.baseline.manage |
| GET | `/api/v1/vuln-baselines/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| PATCH | `/api/v1/vuln-baselines/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/vuln-baselines/{id}` | 删除 | 路径: `id` | 登录即可 |
| GET | `/api/v1/vuln-baselines/{id}/items` | 查询关联条目列表 | 路径: `id`<br>参数: `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| POST | `/api/v1/vuln-baselines/{id}/items` | 添加条目 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.baseline<br>vuln.list.baseline<br>vuln.detail.baseline<br>vuln.baseline.manage |
| POST | `/api/v1/vuln-baselines/{id}/items/batch` | 批量添加条目（分批） | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.baseline<br>vuln.list.baseline<br>vuln.detail.baseline<br>vuln.baseline.manage |
| PATCH | `/api/v1/vuln-baselines/{id}/items/{vulnId}` | 更新条目 | 路径: `id`, `vulnId`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/vuln-baselines/{id}/items/{vulnId}` | 移除条目 | 路径: `id`, `vulnId` | 登录即可 |

#### 漏洞战役（专项）（`VulnCampaignController`）

漏洞专项战役的创建、汇总、预览、关闭、条目添加/移除。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vuln-campaigns` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| POST | `/api/v1/vuln-campaigns/preview` | 预览（不入库） | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/vuln-campaigns` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| GET | `/api/v1/vuln-campaigns/summary` | 查询汇总统计 | — | 登录即可 |
| GET | `/api/v1/vuln-campaigns/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/vuln-campaigns/{id}/close` | 关闭（结束流程） | 路径: `id` | 登录即可 |
| POST | `/api/v1/vuln-campaigns/{id}/items` | 批量添加条目 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/vuln-campaigns/{id}/items/{vulnerabilityId}` | 移除条目 | 路径: `id`, `vulnerabilityId` | 登录即可 |

#### 漏洞标签（`VulnTagController`）

漏洞标签 CRUD 与颜色管理。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vuln-tags` | 列表查询 | 参数: `enabledOnly?`（默认 false） | vuln.list<br>vuln.detail<br>system.vuln-tags<br>vuln.list.edit<br>vuln.detail.edit |
| POST | `/api/v1/vuln-tags` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| PUT | `/api/v1/vuln-tags/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/vuln-tags/{id}` | 删除 | 路径: `id` | 登录即可 |

#### 风险排查与 VPT（`VulnRiskController`）

基于处置优先级（VPT）的风险排查查询与导出。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/vuln-risk/query` | 条件查询 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/vuln-risk/export` | 导出数据 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |

#### VPT 模型与威胁情报（`VptController`）

处置优先级（VPT）模型配置、权重计算、EPSS 与 KEV 情报同步配置与导入、重算。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/vpt/model` | 查询 VPT 模型配置 | — | system.vuln-config<br>system.vuln-config.dedupRule |
| PUT | `/api/v1/vpt/model` | 更新 VPT 模型配置 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | system.vuln-config.dedupRule |
| POST | `/api/v1/vpt/recalculate` | 重新计算 | JSON Body：`web.VptController.RecalcBody`（Schema 见 Swagger） | vuln.list |
| POST | `/api/v1/vpt/feeds/epss` | 上传 EPSS 文件 | 表单/文件: `file`（multipart/form-data） | system.vuln-config.dedupRule |
| POST | `/api/v1/vpt/feeds/kev` | 上传 KEV 文件 | 表单/文件: `file`（multipart/form-data） | system.vuln-config.dedupRule |
| POST | `/api/v1/vpt/feeds/epss/url` | 从 URL 导入 EPSS 情报 | JSON Body：`web.VptController.UrlBody`（Schema 见 Swagger） | system.vuln-config.dedupRule |
| POST | `/api/v1/vpt/feeds/kev/url` | 从 URL 导入 KEV 情报 | JSON Body：`web.VptController.UrlBody`（Schema 见 Swagger） | system.vuln-config.dedupRule |

#### 监管漏洞（`RegulatoryVulnController`）

监管通报漏洞台账管理、批量导入、匹配规则、命中关联与解除关联。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/regulatory-vulns/import-template` | 下载导入模板 | — | 登录即可 |
| POST | `/api/v1/regulatory-vulns/import` | Excel 批量导入 | 表单/文件: `file`（multipart/form-data） | 登录即可 |
| GET | `/api/v1/regulatory-vulns/options` | 查询下拉选项 | — | 登录即可 |
| GET | `/api/v1/regulatory-vulns` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `keyword?`, `agency?`, `sourceType?`, `severity?`, `status?`, `applyYear?`, `batchLabel?`, `issuedFrom?`, `issuedTo?` | 登录即可 |
| POST | `/api/v1/regulatory-vulns` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/regulatory-vulns/batch` | 批量新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| GET | `/api/v1/regulatory-vulns/by-vulnerability/{vulnId}` | 按漏洞关联查询 | 路径: `vulnId` | 登录即可 |
| GET | `/api/v1/regulatory-vulns/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| PATCH | `/api/v1/regulatory-vulns/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/regulatory-vulns/{id}` | 删除 | 路径: `id` | 登录即可 |
| POST | `/api/v1/regulatory-vulns/{id}/match` | 执行匹配查询 | 路径: `id` | 登录即可 |
| GET | `/api/v1/regulatory-vulns/{id}/hits` | 查询命中记录 | 路径: `id`<br>参数: `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| POST | `/api/v1/regulatory-vulns/{id}/hits` | 添加命中关联 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/regulatory-vulns/{id}/hits/{vulnId}` | 解除命中关联 | 路径: `id`, `vulnId` | 登录即可 |

#### 整改报告（`RemediationReportController`）

漏洞整改报告生成与下载。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/vulnerabilities/remediation-reports/preview` | 预览（不入库） | JSON Body：`RemReportLaunchRequest`（Schema 见 Swagger） | 登录即可 |
| POST | `/api/v1/vulnerabilities/remediation-reports` | 发起工单 | JSON Body：`RemReportLaunchRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/vulnerabilities/remediation-reports/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| GET | `/api/v1/vulnerabilities/remediation-reports` | 列表查询 | 参数: `page?`（默认 0）, `size?`（默认 20）, `appSubsystemId?` | 登录即可 |

#### 报告中心（`ExportReportController`）

报告列表查询与下载、按漏洞列表/扫描任务/监管漏洞生成导出报告。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/reports` | 列表查询 | 参数: `reportType?`, `keyword?`, `createdBy?`, `createdFrom?`, `createdTo?`, `page?`（默认 0）, `size?`（默认 20） | vuln.report<br>vuln.list<br>discovery.tasks<br>vuln.regulatory |
| GET | `/api/v1/reports/{id}/download` | 下载文件 | 路径: `id` | 登录即可 |
| POST | `/api/v1/reports/vuln-list` | 按列表生成导出报告 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | vuln.list.export<br>vuln.report |
| POST | `/api/v1/reports/regulatory` | 新建监管漏洞 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | vuln.regulatory.export<br>vuln.regulatory.manage<br>vuln.regulatory<br>vuln.report |
| POST | `/api/v1/reports/scan-tasks/{taskId}` | 新建扫描任务 | 路径: `taskId`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.export<br>discovery.tasks |

### 三、扫描任务、态势与安全画像

#### 扫描任务（`ScanTaskController`）

扫描/检测任务列表、详情、创建/暂存、重跑、同步拉取、批量删除、扫描对比与任务发现项查询。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/scan-tasks` | 查询扫描任务列表 | 参数: `page?`（默认 0）, `size?`（默认 20）, `keyword?`, `status?`, `toolInstanceId?`, `createdBy?`, `projectAssetId?`, `appSystemId?`, `appSubsystemId?`, `createdFrom?`, `createdTo?`, `gateResult?`, `gateFrom?`, `gateTo?`, `postureScope?`（默认 false） | discovery.tasks<br>discovery.compare<br>discovery.sync.run |
| GET | `/api/v1/scan-tasks/compare` | 扫描任务结果对比 | 参数: `baseJob?`, `targetJob?`, `view?`（默认 both） | discovery.compare<br>discovery.tasks |
| POST | `/api/v1/scan-tasks/batch-delete` | 批量删除 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.delete<br>discovery.tasks.sync |
| POST | `/api/v1/scan-tasks/draft` | 暂存扫描任务草稿 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.sync<br>discovery.tasks.edit |
| GET | `/api/v1/scan-tasks/{id}` | 查询扫描任务 | 路径: `id` | discovery.tasks<br>discovery.compare<br>discovery.tasks.sync<br>discovery.tasks.edit |
| GET | `/api/v1/scan-tasks/{id}/detail` | 查询扫描任务详情 | 路径: `id` | discovery.tasks<br>discovery.compare<br>discovery.sync.run<br>discovery.tasks.sync |
| PUT | `/api/v1/scan-tasks/{id}` | 更新扫描任务 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.edit<br>discovery.tasks.sync |
| POST | `/api/v1/scan-tasks/{id}/rerun` | 重跑扫描任务 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tasks.sync<br>discovery.sync.run<br>discovery.tasks.edit |
| POST | `/api/v1/scan-tasks/{id}/sync-pull` | 扫描任务同步拉取 | 路径: `id` | discovery.tasks.pull |
| DELETE | `/api/v1/scan-tasks/{id}` | 删除扫描任务 | 路径: `id` | discovery.tasks.delete<br>discovery.tasks.sync |
| POST | `/api/v1/scan-tasks/{taskId}/findings` | 推送/接入漏洞发现 | 路径: `taskId`<br>JSON Body：`List<NormalizedFindingDto>`（Schema 见 Swagger） | discovery.tasks.sync<br>discovery.sync.run |

#### 漏洞态势（`PostureController`）

漏洞态势工作台汇总指标（KPI、排行、趋势）查询。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/posture/overview` | 查询概览指标 | 参数: `range?`（默认 30d）, `projectId?` | workbench.posture |

#### 安全画像（`SecurityProfileController`）

按项目/应用系统/系统模块维度查看安全画像概览、趋势与待处置漏洞。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/security-profiles/{scopeType}/{scopeId}/overview` | 查询概览指标 | 路径: `scopeType`, `scopeId`<br>参数: `granularity?`（默认 DAY）, `from?`, `to?` | 登录即可 |
| GET | `/api/v1/security-profiles/{scopeType}/{scopeId}/trends` | 查询趋势数据 | 路径: `scopeType`, `scopeId`<br>参数: `granularity?`（默认 DAY）, `from?`, `to?` | 登录即可 |
| GET | `/api/v1/security-profiles/{scopeType}/{scopeId}/pending-vulns` | 查询待处置漏洞 | 路径: `scopeType`, `scopeId`<br>参数: `page?`（默认 0）, `size?`（默认 20）, `keyword?`, `severity?` | 登录即可 |

### 四、资产库与仓库管理

#### 资产库（项目/系统/模块）（`AssetController`）

项目资产、应用系统、系统模块的 CRUD、版本管理与 Excel 批量导入及模板下载。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/assets/projects` | 查询项目资产列表 | — | 登录即可 |
| POST | `/api/v1/assets/projects` | 新建项目资产 | JSON Body：`web.AssetController.ProjectUpsertBody`（Schema 见 Swagger） | asset.projects.create |
| PUT | `/api/v1/assets/projects/{id}` | 更新项目资产 | 路径: `id`<br>JSON Body：`web.AssetController.ProjectUpsertBody`（Schema 见 Swagger） | asset.projects.edit |
| GET | `/api/v1/assets/app-systems` | 应用系统列表 | — | 登录即可 |
| POST | `/api/v1/assets/app-systems` | 新建应用系统 | JSON Body：`web.AssetController.SystemUpsertBody`（Schema 见 Swagger） | asset.app-systems.create |
| PUT | `/api/v1/assets/app-systems/{id}` | 更新应用系统 | 路径: `id`<br>JSON Body：`web.AssetController.SystemUpsertBody`（Schema 见 Swagger） | asset.app-systems.edit |
| GET | `/api/v1/assets/app-subsystems` | 系统模块列表 | — | 登录即可 |
| POST | `/api/v1/assets/app-subsystems` | 新建系统模块 | JSON Body：`web.AssetController.SubsystemUpsertBody`（Schema 见 Swagger） | asset.app-subsystems.create |
| PUT | `/api/v1/assets/app-subsystems/{id}` | 更新系统模块 | 路径: `id`<br>JSON Body：`web.AssetController.SubsystemUpsertBody`（Schema 见 Swagger） | asset.app-subsystems.edit |
| GET | `/api/v1/assets/app-systems/{id}/versions` | 查询系统版本列表 | 路径: `id` | asset.app-systems |
| POST | `/api/v1/assets/app-systems/{id}/versions` | 新建系统版本 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| PUT | `/api/v1/assets/app-systems/{id}/versions/{versionId}` | 更新系统版本 | 路径: `id`, `versionId`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/assets/app-systems/{id}/versions/{versionId}` | 删除系统版本 | 路径: `id`, `versionId` | 登录即可 |
| POST | `/api/v1/assets/app-systems/{id}/versions/{versionId}/set-latest` | 设为系统最新版本 | 路径: `id`, `versionId` | 登录即可 |
| GET | `/api/v1/assets/app-subsystems/{id}/versions` | 查询模块版本列表 | 路径: `id` | asset.app-subsystems |
| POST | `/api/v1/assets/app-subsystems/{id}/versions` | 新建模块版本 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| PUT | `/api/v1/assets/app-subsystems/{id}/versions/{versionId}` | 更新模块版本 | 路径: `id`, `versionId`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| DELETE | `/api/v1/assets/app-subsystems/{id}/versions/{versionId}` | 删除模块版本 | 路径: `id`, `versionId` | 登录即可 |
| POST | `/api/v1/assets/app-subsystems/{id}/versions/{versionId}/set-latest` | 设为模块最新版本 | 路径: `id`, `versionId` | 登录即可 |
| GET | `/api/v1/assets/projects/import-template` | 下载项目导入模板 | — | 登录即可 |
| POST | `/api/v1/assets/projects/import` | Excel 导入项目资产 | 表单/文件: `file`（multipart/form-data） | asset.projects.import |
| GET | `/api/v1/assets/app-systems/import-template` | 应用系统导入模板下载 | — | 登录即可 |
| POST | `/api/v1/assets/app-systems/import` | Excel 导入应用系统 | 表单/文件: `file`（multipart/form-data） | asset.app-systems.import |
| GET | `/api/v1/assets/app-subsystems/import-template` | 系统模块导入模板下载 | — | 登录即可 |
| POST | `/api/v1/assets/app-subsystems/import` | Excel 导入系统模块 | 表单/文件: `file`（multipart/form-data） | asset.app-subsystems.import |

#### 资产仓库地址（`AssetRepoController`）

应用系统/系统模块的代码仓库地址管理、导入导出。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/assets/repos` | 查询仓库地址列表 | 参数: `keyword?`, `scopeType?`, `repoType?` | 登录即可 |
| GET | `/api/v1/assets/repos/import-template` | 下载仓库导入模板 | — | 登录即可 |
| POST | `/api/v1/assets/repos/import` | 导入仓库地址 | 表单/文件: `file`（multipart/form-data） | 登录即可 |
| GET | `/api/v1/assets/app-systems/{id}/repos` | 查询系统仓库地址 | 路径: `id` | 登录即可 |
| POST | `/api/v1/assets/app-systems/{id}/repos` | 新建系统仓库地址 | 路径: `id`<br>JSON Body：`web.AssetRepoController.RepoBody`（Schema 见 Swagger） | 登录即可 |
| PUT | `/api/v1/assets/app-systems/{id}/repos/{repoId}` | 更新系统仓库地址 | 路径: `id`, `repoId`<br>JSON Body：`web.AssetRepoController.RepoBody`（Schema 见 Swagger） | 登录即可 |
| DELETE | `/api/v1/assets/app-systems/{id}/repos/{repoId}` | 删除系统仓库地址 | 路径: `id`, `repoId` | 登录即可 |
| GET | `/api/v1/assets/app-subsystems/{id}/repos` | 查询模块仓库地址 | 路径: `id` | 登录即可 |
| POST | `/api/v1/assets/app-subsystems/{id}/repos` | 新建模块仓库地址 | 路径: `id`<br>JSON Body：`web.AssetRepoController.RepoBody`（Schema 见 Swagger） | 登录即可 |
| PUT | `/api/v1/assets/app-subsystems/{id}/repos/{repoId}` | 更新模块仓库地址 | 路径: `id`, `repoId`<br>JSON Body：`web.AssetRepoController.RepoBody`（Schema 见 Swagger） | 登录即可 |
| DELETE | `/api/v1/assets/app-subsystems/{id}/repos/{repoId}` | 删除模块仓库地址 | 路径: `id`, `repoId` | 登录即可 |

### 五、工具接入、同步与清洗配置

#### 工具接入、同步拉取与 Webhook（`ToolSyncController`）

工具类型管理（含二开 CRUD）、工具实例管理、连通性测试、远程项目查询、同步预览拉取、执行拉取、文件导入、Dependency-Track SBOM 上传与 Webhook 回调。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/tool-types` | 查询工具类型列表 | — | 登录即可 |
| POST | `/api/v1/tool-types` | 新建工具类型 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit |
| PUT | `/api/v1/tool-types/{id}` | 更新工具类型 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit |
| DELETE | `/api/v1/tool-types/{id}` | 删除工具类型 | 路径: `id` | discovery.tools.edit |
| GET | `/api/v1/source-types` | 查询来源类型列表 | — | 登录即可 |
| GET | `/api/v1/tool-instances` | 查询工具实例列表 | — | 登录即可 |
| GET | `/api/v1/tool-instances/{id}` | 查询工具实例详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/tool-instances` | 新建工具实例 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit<br>discovery.sync.run |
| PUT | `/api/v1/tool-instances/{id}` | 更新工具实例 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit<br>discovery.sync.run |
| DELETE | `/api/v1/tool-instances/{id}` | 停用/删除工具实例 | 路径: `id` | discovery.tools.edit |
| POST | `/api/v1/tool-instances/{id}/test-connection` | 测试连接连通性 | 路径: `id` | discovery.tools.test<br>discovery.sync.run |
| GET | `/api/v1/tool-instances/{id}/remote-projects` | 查询远端平台项目列表 | 路径: `id`<br>参数: `q?` | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| POST | `/api/v1/tool-instances/remote-projects` | 按草稿配置查询远端项目 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| GET | `/api/v1/tool-instances/{id}/capabilities` | 查询实例支持的适配能力 | 路径: `id` | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| GET | `/api/v1/tool-types/{id}/capabilities` | 查询工具类型支持的适配能力 | 路径: `id` | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| POST | `/api/v1/tool-instances/{id}/create-remote-project` | 在远端平台创建项目 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit<br>discovery.sync.run |
| GET | `/api/v1/integration/sonar-scanner` | 查询 Sonar Scanner 信息 | — | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| POST | `/api/v1/integration/sonar-scanner` | 上传 Sonar Scanner 安装包 | 参数: `version?`, `notes?`<br>表单/文件: `file`（multipart/form-data） | discovery.tools.edit |
| PUT | `/api/v1/integration/sonar-scanner/meta` | 更新 Scanner 元信息 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit |
| DELETE | `/api/v1/integration/sonar-scanner` | 删除 Sonar Scanner 安装包 | — | discovery.tools.edit |
| GET | `/api/v1/integration/sonar-scanner/download` | 下载 Sonar Scanner 安装包 | — | discovery.tools.edit<br>discovery.tools.test<br>discovery.sync.run |
| POST | `/api/v1/sync/pull` | 拉取同步入库 | JSON Body：`SyncPullRequestDto`（Schema 见 Swagger） | discovery.sync.run<br>discovery.tasks.sync |
| POST | `/api/v1/sync/dependency-track/bom` | 上传 SBOM 到 Dependency-Track | 参数: `toolInstanceCode`, `taskName?`, `defaultProjectAssetId?`, `defaultAppSystemId?`, `defaultAppSubsystemId?`, `defaultAppSystemVersionId?`, `defaultAppSubsystemVersionId?`, `scanTaskId?`<br>表单/文件: `file`（multipart/form-data） | discovery.sync.run<br>discovery.tasks.sync |
| POST | `/api/v1/sync/test-repo` | 测试代码仓库连通性 | JSON Body：`SyncPullRequestDto`（Schema 见 Swagger） | discovery.sync.run<br>discovery.tools.test<br>discovery.tasks.sync |
| POST | `/api/v1/sync/preview` | 预览（不入库） | 参数: `limit?`（默认 10）<br>JSON Body：`SyncPullRequestDto`（Schema 见 Swagger） | discovery.sync.run<br>discovery.tools.edit<br>discovery.tools.test |
| POST | `/api/v1/sync/import-file` | 上传文件导入 | 参数: `toolInstanceCode`, `taskName?`, `defaultProjectAssetId?`, `defaultAppSystemId?`, `defaultAppSubsystemId?`, `defaultAppSystemVersionId?`, `defaultAppSubsystemVersionId?`<br>表单/文件: `file`（multipart/form-data） | discovery.sync.run<br>discovery.tools.import |
| POST | `/api/v1/open/webhook/{toolInstanceCode}` | Webhook 回调接收 | 路径: `toolInstanceCode`<br>JSON Body：`byte[]`（Schema 见 Swagger） | 免登录（Webhook 适配器处理） |

#### Python 适配器脚本库（二开新增）（`AdapterScriptController`）

管理可复用的 Python 接入脚本（CRUD），并提供在线运行测试接口（不入库，返回样本与 print 日志）。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/adapter-scripts` | 列表查询 | — | 登录即可 |
| GET | `/api/v1/adapter-scripts/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/adapter-scripts` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit |
| PUT | `/api/v1/adapter-scripts/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit |
| DELETE | `/api/v1/adapter-scripts/{id}` | 删除 | 路径: `id` | discovery.tools.edit |
| POST | `/api/v1/adapter-scripts/test` | 测试运行（不入库） | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.tools.edit<br>discovery.sync.run |

#### 清洗映射配置（`CleansingProfileController`）

清洗配置（Profile）的增删改查与字段映射规则维护，支持 SCRIPT 自定义 JS 清洗脚本。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/cleansing-profiles` | 列表查询 | — | 登录即可 |
| GET | `/api/v1/cleansing-profiles/meta` | 查询元数据（字段与转换器选项） | — | 登录即可 |
| GET | `/api/v1/cleansing-profiles/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/cleansing-profiles` | 新建 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.cleansing.edit |
| PUT | `/api/v1/cleansing-profiles/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | discovery.cleansing.edit |
| DELETE | `/api/v1/cleansing-profiles/{id}` | 删除 | 路径: `id` | discovery.cleansing.edit |
| PUT | `/api/v1/cleansing-profiles/{id}/rules` | 整体替换清洗映射规则 | 路径: `id`<br>JSON Body：`List<Map<String, Object>>`（键值结构见第 5 节或 Swagger） | discovery.cleansing.edit |

#### 开放接口（外部系统推送）（`OpenApiController`）

供 CI/CD 或外部安全平台直接推送标准化漏洞数据与门禁校验（使用 X-Api-Key 鉴权，无需登录 Token）。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/open/vulnerabilities/batch` | 批量推送漏洞入库 | JSON Body：`OpenBatchIngestRequest`（Schema 见 Swagger） | X-Api-Key 鉴权 |
| POST | `/api/v1/open/gate/check` | 开放接口门禁与密钥校验 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | X-Api-Key 鉴权 |

### 六、工单与工作流

#### 工单管理（`WorkOrderController`）

工单详情、发起/批量发起、流转、审批、加签、改派、挂起/恢复、子项结论、附件与整改清单。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| POST | `/api/v1/work-orders/batch-launch/preview` | 批量发起工单预览 | JSON Body：`RemReportLaunchRequest`（Schema 见 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/batch-launch` | 批量发起工单 | JSON Body：`RemReportLaunchRequest`（Schema 见 Swagger） | 登录即可 |
| GET | `/api/v1/work-orders/todos` | 查询我的待办 | 参数: `view?`（默认 TODO）, `page?`（默认 0）, `size?`（默认 20） | 登录即可 |
| GET | `/api/v1/work-orders/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| GET | `/api/v1/work-orders/{id}/remediation-checklist.xlsx` | 查询整改核对清单 | 路径: `id` | 登录即可 |
| POST | `/api/v1/work-orders/{id}/attachments` | 上传附件 | 路径: `id`<br>表单/文件: `file`（multipart/form-data） | 登录即可 |
| GET | `/api/v1/work-orders/{id}/attachments/{attachmentId}` | 下载附件 | 路径: `id`, `attachmentId` | 登录即可 |
| DELETE | `/api/v1/work-orders/{id}/attachments/{attachmentId}` | 删除附件 | 路径: `id`, `attachmentId` | 登录即可 |
| GET | `/api/v1/work-orders/{id}/vuln-report.xlsx` | 生成漏洞报告（兼容入口） | 路径: `id` | 登录即可 |
| GET | `/api/v1/vulnerabilities/{vulnId}/work-order` | 按漏洞维度查询 | 路径: `vulnId` | 登录即可 |
| POST | `/api/v1/work-orders/{id}/transition` | 流转操作 | 路径: `id`<br>JSON Body：`WorkOrderTransitionRequest`（Schema 见 Swagger） | 登录即可 |
| PUT | `/api/v1/work-orders/{id}/item-outcomes` | 批量提交子项结论 | 路径: `id`<br>JSON Body：`WorkOrderItemOutcomesRequest`（Schema 见 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/{id}/reassign` | 工单改派 | 路径: `id`<br>JSON Body：`WorkOrderReassignRequest`（Schema 见 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/{id}/suspend` | 挂起工单 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/{id}/resume` | 恢复挂起工单 | 路径: `id` | 登录即可 |
| POST | `/api/v1/work-orders/{id}/countersign` | 工单加签 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/{id}/approve` | 审批通过 | 路径: `id`<br>JSON Body：`WorkOrderApprovalDecisionRequest`（Schema 见 Swagger） | 登录即可 |
| POST | `/api/v1/work-orders/{id}/reject` | 驳回申请 | 路径: `id`<br>JSON Body：`WorkOrderApprovalDecisionRequest`（Schema 见 Swagger） | 登录即可 |

#### 工单处理时效（`WorkOrderTimingController`）

处理时效统计指标、停滞工单与多维时长分析。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/work-orders/timing` | 查询处理时效大屏指标 | 参数: `range?`（默认 30d） | vuln.todo<br>vuln.workorder |

#### 工作流定义（`WorkflowController`）

工作流定义 CRUD、草稿与版本管理、发布流程。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/workflows` | 列表查询 | — | 登录即可 |
| GET | `/api/v1/system/workflows/{id}` | 查询详情 | 路径: `id` | 登录即可 |
| POST | `/api/v1/system/workflows` | 新建 | JSON Body：`web.WorkflowController.WorkflowUpsertBody`（Schema 见 Swagger） | system.workflows.create |
| PUT | `/api/v1/system/workflows/{id}` | 更新/保存 | 路径: `id`<br>JSON Body：`web.WorkflowController.WorkflowUpsertBody`（Schema 见 Swagger） | system.workflows.edit |
| DELETE | `/api/v1/system/workflows/{id}` | 删除 | 路径: `id` | system.workflows.delete |
| GET | `/api/v1/system/workflows/{id}/versions` | 查询版本历史列表 | 路径: `id` | 登录即可 |
| GET | `/api/v1/system/workflows/{id}/versions/{versionId}` | 查询指定版本详情 | 路径: `id`, `versionId` | 登录即可 |
| GET | `/api/v1/system/workflows/{id}/draft` | 查询草稿版本 | 路径: `id` | 登录即可 |
| PUT | `/api/v1/system/workflows/{id}/draft` | 保存草稿 | 路径: `id`<br>JSON Body：`web.WorkflowController.DraftBody`（Schema 见 Swagger） | system.workflows.edit |
| POST | `/api/v1/system/workflows/{id}/versions/{versionId}/publish` | 发布工作流版本 | 路径: `id`, `versionId` | system.workflows.publish |
| POST | `/api/v1/system/workflows/{id}/versions/{versionId}/fork-draft` | 基于已发布版本创建草稿 | 路径: `id`, `versionId` | system.workflows.edit |

#### 工作流绑定规则（`WorkflowBindingRuleController`）

工作流绑定规则 CRUD（将业务对象绑定到指定工作流）。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/workflow-binding-rules` | 列表查询 | — | 登录即可 |
| POST | `/api/v1/system/workflow-binding-rules` | 新建 | JSON Body：`web.WorkflowBindingRuleController.BindingRuleBody`（Schema 见 Swagger） | 登录即可 |
| PUT | `/api/v1/system/workflow-binding-rules/{ruleId}` | 更新/保存 | 路径: `ruleId`<br>JSON Body：`web.WorkflowBindingRuleController.BindingRuleBody`（Schema 见 Swagger） | 登录即可 |
| DELETE | `/api/v1/system/workflow-binding-rules/{ruleId}` | 删除 | 路径: `ruleId` | 登录即可 |

### 七、AI 助手与平台维护

#### AI 智能助手（`AiController`）

AI 状态与模型配置、提示词模板管理、漏洞 AI 解读、监管通报智能提取与建议采纳。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/ai/status` | 查询状态 | — | 登录即可 |
| GET | `/api/v1/ai/config` | 查询配置 | — | system.ai-config<br>system.config |
| PUT | `/api/v1/ai/config` | 更新配置 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/ai/config/test` | 测试配置连通性 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| GET | `/api/v1/ai/prompts` | 查询提示词模板列表 | — | system.ai-config<br>system.config |
| POST | `/api/v1/ai/prompts` | 新建提示词模板 | JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| PUT | `/api/v1/ai/prompts/{code}` | 更新提示词模板 | 路径: `code`<br>参数: `sourceTypeId?`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/ai/prompts/{code}/reset` | 重置提示词模板 | 路径: `code`<br>参数: `sourceTypeId?` | 登录即可 |
| DELETE | `/api/v1/ai/prompts/{code}` | 删除提示词模板 | 路径: `code` | 登录即可 |
| GET | `/api/v1/ai/vulnerabilities/{id}/interpret` | 查询最近一次 AI 解读 | 路径: `id` | 登录即可 |
| POST | `/api/v1/ai/vulnerabilities/{id}/interpret` | AI 解读漏洞 | 路径: `id` | 登录即可 |
| POST | `/api/v1/ai/suggestions/{id}/accept` | 采纳建议 | 路径: `id`<br>JSON Body：`Map<String, Object>`（键值结构见第 5 节或 Swagger） | 登录即可 |
| POST | `/api/v1/ai/regulatory/extract` | AI 提取监管通报内容 | 参数: `text?`<br>表单/文件: `file`（multipart/form-data） | 登录即可 |

#### 平台更新（`PlatformUpdateController`）

平台更新包上传、HMAC 验签、更新包列表与触发升级。

| 方法 | 接口路径 | 功能说明 | 主要参数 | 所需权限 |
| --- | --- | --- | --- | --- |
| GET | `/api/v1/system/updates` | 查询概览指标 | — | system.update |
| POST | `/api/v1/system/updates` | 上传文件 | 表单/文件: `file`（multipart/form-data） | system.update.upload |
| POST | `/api/v1/system/updates/{id}/apply` | 应用配置 | 路径: `id` | system.update.apply |

---

## 7. 典型集成场景端到端示例

### 场景 A：通过 API 配置一个第三方 JSON 接口并定时拉取漏洞

1. 获取 Token（见 2.1）。
2. 创建自定义工具类型（适配器 `custom-api`）：
   ```bash
   curl -X POST "$BASE/tool-types" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
     -d '{"code":"PARTNER_SCAN","name":"合作方扫描平台","adapterCode":"custom-api","sourceTypeId":2}'
   ```
3. 查询清洗配置 ID（可复用 `SCA_DEFAULT` 或 `IAST_DEFAULT`）：
   ```bash
   curl -s "$BASE/cleansing-profiles" -H "Authorization: Bearer $TOKEN"
   ```
4. 创建工具实例并配置上游接口与列表清洗脚本（示例见 5.2）。
5. 触发一次预览确认字段映射无误（`/sync/preview`），确认后调用 `/sync/pull` 正式入库。
6. 在外部调度器（crontab / Jenkins / K8s CronJob）中定时执行 `POST /api/v1/sync/pull`（携带长期用户 Token 或在工具脚本里自动登录续期）。

### 场景 B：用 Python 脚本对接默安 IAST

1. 调用 `GET /api/v1/adapter-scripts` 找到内置模板 `moan-iast` 的 `content`。
2. 修改模板顶部的接口路径常量（如 `DEFAULT_LIST_PATH`、`DEFAULT_TOKEN_HEADER`、`DEFAULT_RECORDS_PATH`）或通过实例 `authConfig` 传入对应键覆盖。
3. 用 `POST /api/v1/adapter-scripts/test` 在线调试（`config` 中传 `baseUrl`、`token` 或 `username`/`password`），确认 `totalCount` 与 `logs` 符合预期。
4. 通过 `POST /api/v1/adapter-scripts` 保存为正式脚本，记录返回的脚本 `id`。
5. 创建 `python-script` 工具实例，`authConfig` 中设置 `"scriptId": <上一步id>` 以及连接参数，绑定 `IAST_DEFAULT` 清洗配置。
6. 调用 `POST /api/v1/sync/pull`（Body `{"toolInstanceCode": "实例code"}`）拉取入库。

### 场景 C：CI/CD 流水线推送扫描结果并检查门禁

1. 在平台工具管理中准备一个工具实例，在其 `authConfig` 里配置 `apiKey`（例如 `ci-secret-key`）。
2. 流水线扫描结束后调用 `POST /api/v1/open/vulnerabilities/batch`（Header `X-Api-Key: ci-secret-key`），推送标准漏洞数组（示例见 5.5）。
3. 根据返回的 `gateResult`（`PASS` / `FAIL`，未配置门禁策略时可能为 `null`）与 `inserted`/`updated`/`skipped` 统计判断流水线是否放行；若为 `FAIL` 可结合 `gateReason` 打印阻断原因并终止流水线。
   ```bash
   # 示例：门禁结果为 FAIL 时以非零状态码退出，阻断 CI 流程
   RESP=$(curl -s -X POST "$BASE/open/vulnerabilities/batch" \
     -H "Content-Type: application/json" -H "X-Api-Key: ci-secret-key" \
     -d @findings.json)
   echo "$RESP"
   [ "$(echo "$RESP" | sed -n 's/.*"gateResult"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')" = "FAIL" ] && exit 1 || true
   ```
