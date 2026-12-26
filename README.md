# BuQue（补阙）0.1.8 二次开发纯净源码工程

## 新机器一键 Docker 部署（推荐）

适用于全新 Linux 服务器（Ubuntu/Debian/CentOS/Rocky/Alma/Arch 等）。脚本会自动检测并安装 Docker 与 Docker Compose、生成随机数据库密码、从纯源码构建前后端、启动数据库和应用、初始化管理员并做登录自检。

**方式一：一键下载脚本并执行（无需预先 clone）**
```bash
curl -fsSL https://raw.githubusercontent.com/iRurl/aspm/buque/deploy.sh -o deploy.sh
bash deploy.sh
```
（若新机器还没有 `curl`，可先用系统包管理器安装 `curl` 与 `ca-certificates`，或用方式二。）

**方式二：克隆仓库后在目录内执行**
```bash
git clone -b buque https://github.com/iRurl/aspm.git
cd aspm
bash deploy.sh
```

**初始账号与密码**
- 用户名：`admin`
- 初始密码：`Admin@2026`（首次部署自动写入 BCrypt 加密密码并关闭强制改密；脚本最后会调用登录接口自检，确认能登录才报告成功）
- 重复执行 `bash deploy.sh` 属于升级重部署，**会保留你修改后的 admin 密码**；如需强制重置为 `Admin@2026`，执行 `RESET_ADMIN=1 bash deploy.sh`。

**常用参数与运维**
- 自定义端口：默认 `8080`（被占用会自动顺延并写入 `.env`）；指定端口执行 `HTTP_PORT=9000 bash deploy.sh`。
- 可选启动 SonarQube（社区版较耗内存，默认关闭）：`WITH_SONARQUBE=1 bash deploy.sh`（映射宿主机 9000 端口）。
- 非 root 用户执行时脚本会自动使用 `sudo`（可能需要输入 sudo 密码）。
- 部署目录生成的文件：
  - `docker-compose.buque.yml`：部署编排文件（PostgreSQL 只在 Docker 内网通信，不暴露宿主机端口）
  - `.env`：随机生成的数据库密码、密钥与实际 HTTP 端口（权限 600）
  - `data/`：PostgreSQL 数据与上传附件持久化目录（**请勿删除，否则业务数据丢失**）
  - `.admin-initialized`：首次密码初始化标记

常用运维命令（在部署目录执行）：
```bash
docker compose -f docker-compose.buque.yml logs -f app      # 查看实时日志
docker compose -f docker-compose.buque.yml restart app      # 重启应用
docker compose -f docker-compose.buque.yml down             # 停止服务（保留 data 数据）
```

---

> 本分支（`buque`）为**纯净的源码工程**：后端是标准 Maven 工程（`pom.xml`），前端是标准 npm/Vite 工程（`package.json`），所有第三方依赖均从公共仓库在线下载，**构建时完全不需要任何原版的预编译 `vuln-platform.jar` 或 dist 产物**。
> 仓库 `main` 分支为另一套 DefectDojo 汉化版本，互不影响。

## 目录结构

```
├── backend/            # 后端 Maven 源码工程（pom.xml + src/main/java + src/main/resources）
│   ├── pom.xml         # 精确版本依赖清单与 Spring Boot 打包配置（含 Rhino JS 引擎）
│   └── src/            # Java 源码 + 配置 + Flyway 数据库迁移 SQL（V1 ~ V126）
├── frontend/           # 前端 Vue 3 源码工程（package.json + Vite + 全部 .vue 源码页面）
└── Dockerfile          # 全栈纯净多阶段构建 Dockerfile（前端构建 + 后端 Maven 构建 + 运行环境）
```

## 一键全栈 Docker 构建（推荐，零原版文件依赖）

在本仓库根目录执行：
```bash
docker build -t buque:custom .
```
随后在原发行包 `docker-compose.yml` 中把 `app` 服务的 `build` 改为本仓库构建出的镜像（或直接将 `app.image` 设为 `buque:custom`、移除 `app.build` 后执行 `docker compose up -d`）。数据库迁移会自动执行。

## 本地分开构建

### 后端（Maven）
需要 JDK 17、Maven 3.9+：
```bash
cd backend
mvn clean package -DskipTests
# 产物：backend/target/vuln-platform.jar
```
（若本机访问默认 Maven Central 出现 TLS 握手失败或慢，可加 `-s settings.xml` 配置阿里云公共镜像 `https://maven.aliyun.com/repository/public`，详见 `backend/README.md`。）

### 前端（npm / Vite）
需要 Node.js 18/20+：
```bash
cd frontend
npm install
npm run build
# 产物：frontend/dist（纯静态文件）
```

后端通过环境变量 `VULN_UI_STATIC_DIR=/绝对路径/frontend/dist` 指定静态目录即可提供前端页面。

## 已完成的二开功能

1. **前端全量 Vue 3 SFC 源码重写**：42 个路由页面与共享组件均为可人工编写的 `.vue` 文件，UI 按原版暗色/亮色视觉体系重构。
2. **移除产品授权模块**：去除后端授权接口与权限项、前端产品授权展示。
3. **自定义接入工具与 API 拉取**：自定义工具类型 CRUD、通用 `custom-api` 适配器（可视化配置接口、认证、分页、解析路径），支持 Rhino JS 列表/字段清洗脚本。
4. **Python 脚本适配器模块**：支持编写 Python 脚本对接第三方工具（内置默安 IAST 模板），带脚本库 CRUD 与在线调试接口（运行测试不入库、返回 print 调试日志），运行时需安装 `python3`。

## 许可说明

原软件许可为 Apache-2.0 + Commons Clause：允许修改与内部自用部署，禁止将软件或衍生作品作为独立产品转售或对外提供收费 SaaS/实施交付。
