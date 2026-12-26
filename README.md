# BuQue（补阙）0.1.8 二次开发源码工程

> 本分支（`buque`）存放补阙（BuQue）平台的二开源码；仓库 `main` 分支为 DefectDojo 汉化版本，两者互不影响。
> 基于原发行包反编译重建，许可：原软件 Apache-2.0 + Commons Clause（允许内部自用修改，禁止转售或对外收费 SaaS/实施交付）。

## 本分支已完成的二开内容

1. **前端全面使用标准 Vue 3 `.vue` 单文件组件重写**（Vue 3 + `<script setup>` + Element Plus + vue-router 4 + axios），代码可人工编写维护；UI 按原版视觉风格（顶栏 4 个模块 + 左侧分组菜单 + 暗色/亮色双主题）重构。
2. **移除系统信息的产品授权模块**：删除后端授权导入接口与权限项，前端登录页、系统信息页与角色权限均不再包含产品授权。
3. **自定义接入能力**：支持自定义工具类型 CRUD、工具实例不受内置类型限制；内置通用 REST 适配器 `custom-api`（可视化配置接口 URL、认证、分页、返回路径），并支持 JS 脚本做数据清理加工（Rhino 引擎）。
4. **Python 脚本适配器模块**：内置脚本库管理与在线调试（实时查看返回与 `print` 日志），支持编写 Python 代码对接第三方工具，内置默安 IAST 拉取模板（`moan-iast`）与通用模板。

## 目录结构

- `backend/`：后端 Java 源码工程（Spring Boot 3.2.12，Flyway SQL 到 `V126`，`lib/rhino` 脚本引擎依赖，`deploy/Dockerfile` 含 python3 环境，`build.sh` 一键编译重打包）。
- `frontend/`：Vue 3 源码前端工程（`npm run build` 构建到 `dist/`）。

## 构建与部署

### 后端
需要 JDK 17 与原版 `vuln-platform.jar`（其 `BOOT-INF/lib` 提供依赖）：
```bash
cd backend
ORIG_JAR=/path/to/原始/vuln-platform.jar JAVA_HOME=/path/to/jdk17 ./build.sh
# 输出 backend/dist/vuln-platform.jar
```

### 前端
```bash
cd frontend
npm install
npm run build     # 产物 frontend/dist
```

### Docker 部署
将 `backend/deploy/Dockerfile` 替换原发行包的 `Dockerfile`（它额外安装了 `python3` 供 Python 适配器执行脚本），放入重打包的后端 JAR 和前端 `dist`，执行 `docker compose up -d --build`。

详细开发说明分别见 `backend/README.md` 与 `frontend/README.md`。
