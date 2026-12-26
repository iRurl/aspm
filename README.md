# BuQue（补阙）0.1.8 二次开发纯净源码工程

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
