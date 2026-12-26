# BuQue（补阙）0.1.8 二次开发纯净源码工程

## 文档导航

- **[API 接口使用手册](docs/API-Manual.md)**：覆盖 34 个控制器、287 个 REST 接口的完整清单与参数/权限说明，包含会话 Token 与 API Key 鉴权、分页与错误格式、curl/Python 调用示例、`custom-api` 自定义接口拉取、`python-script` 与脚本库（含默安 IAST 模板）、JS 清洗脚本以及外部系统批量推送/门禁接口的端到端集成示例。在线接口文档也可直接访问运行服务的 `/swagger-ui.html`（OpenAPI JSON 路径 `/api-docs`）。

## 用 Docker Compose 部署（通过 .env 配置端口和数据库）

服务器装好 Docker 与 Docker Compose 后，进入目录直接启动（端口、数据库连接、admin 初始密码都在 `.env` 里配置）：

```bash
git clone -b buque https://github.com/iRurl/aspm.git
cd aspm
docker compose up -d --build
```

### `.env` 配置说明

仓库自带 `.env` 模板，默认使用内置 PostgreSQL，端口 `8080`，初始账号 `admin`、初始密码 `Admin@2026`。

```dotenv
# 宿主机访问端口
HTTP_PORT=8080

# 内置 PostgreSQL 开关：embedded 启动内置库；连接外部库时留空（COMPOSE_PROFILES=）
COMPOSE_PROFILES=embedded

# 数据库连接（内置库：POSTGRES_DB/POSTGRES_USER/POSTGRES_PASSWORD 与下面保持一致）
# DB_NAME 为内置 PostgreSQL 自动创建的库名，需与 DB_JDBC_URL 末尾库名一致
DB_NAME=vuln_mgmt
DB_JDBC_URL=jdbc:postgresql://postgres:5432/vuln_mgmt
DB_USER=vuln
DB_PASSWORD=buque_db_pass_2026
DB_DRIVER=org.postgresql.Driver

# 首次部署写入的 admin 初始密码（只执行一次，后续重启不会覆盖你改过的密码）
ADMIN_PASSWORD=Admin@2026
```

内置 PostgreSQL 同样支持在 `.env` 自定义**数据库名（`DB_NAME` + `DB_JDBC_URL` 末尾库名同步改）、用户名（`DB_USER`）、密码（`DB_PASSWORD`）**。注意：内置库的库名/账号/密码只在 `./data/postgres` 目录为空（首次初始化）时写入数据库实例，修改 `.env` 后需重建 `./data/postgres`（仅全新部署或确认不要旧数据时）才会生效；若保留已有数据，请在库内用 SQL 修改密码并手动建库。

### 连接外部自建 PostgreSQL 或 GaussDB

编辑 `.env`，把 `COMPOSE_PROFILES=` 留空（不再启动内置 PostgreSQL 容器），并把数据库连接改为自建库地址：

**自建 PostgreSQL 示例：**
```dotenv
HTTP_PORT=8080
COMPOSE_PROFILES=
DB_JDBC_URL=jdbc:postgresql://192.168.1.100:5432/vuln_mgmt
DB_USER=vuln
DB_PASSWORD=你的数据库密码
DB_DRIVER=org.postgresql.Driver
ADMIN_PASSWORD=Admin@2026
```

**自建 GaussDB（openGauss / GaussDB for openGauss，兼容 PostgreSQL 协议）示例：**
```dotenv
HTTP_PORT=8080
COMPOSE_PROFILES=
DB_JDBC_URL=jdbc:postgresql://192.168.1.101:8000/vuln_mgmt
DB_USER=vuln
DB_PASSWORD=你的数据库密码
DB_DRIVER=org.postgresql.Driver
ADMIN_PASSWORD=Admin@2026
```

关于 GaussDB 的说明：
- 应用默认使用 `org.postgresql.Driver` 连接（兼容 PostgreSQL 协议的 openGauss / GaussDB），并在编排中固定了 `PostgreSQLDialect` 方言以保证 Hibernate 正常映射；数据源 URL 由 `.env` 的 `DB_JDBC_URL` 完全控制，不带 PG 专有 `options=` 参数。
- 请为 GaussDB 建一个 UTF-8 编码的空数据库（如 `vuln_mgmt`）以及有建表权限的账号；首次启动由 Flyway 自动执行全部建表迁移（V1–V126）。若你的 GaussDB 实例需专用华为 JDBC 驱动，可把驱动 jar 放进 `backend/` 并在 `pom.xml` 添加对应依赖、把 `DB_DRIVER` 改为 `com.huawei.gaussdb.jdbc.Driver`（URL 前缀相应改为 `jdbc:gaussdb://`）。
- 首次初始化 admin 密码使用后端自身的 BCrypt 加密写入（不依赖数据库 `pgcrypto` 扩展），所以 PG 和 GaussDB 都能通用；标记文件保存在挂载卷 `./data/uploads/.admin-init-done` 中，重启或重新部署不会覆盖后来修改的密码。

常用命令：
```bash
docker compose logs -f app      # 查看日志
docker compose down             # 停止服务（保留 ./data 与数据库）
docker compose up -d --build    # 重新构建并启动
```

---

