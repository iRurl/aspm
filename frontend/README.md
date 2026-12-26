# BuQue（补阙）前端工程 — Vue 3 源码重构版

这是使用标准 Vue 3 单文件组件（`.vue`）重构的前端工程，**所有页面与组件都是可人工编写和阅读的源码**，不再依赖压缩后的构建产物。

## 技术栈与命令

- Vue 3（`^3.5`）+ `<script setup>` 组合式 API
- Element Plus `2.8.8`（已全局注册组件、中文语言包与全部图标）
- vue-router 4、axios

```bash
npm install
npm run dev      # 开发服务器 http://localhost:5173，/api 自动代理到 http://127.0.0.1:18080（见 vite.config.js）
npm run build    # 生产构建，产物输出到 dist/
```

后端加载前端：将 `VULN_UI_STATIC_DIR` 指向 `dist/` 的绝对路径。

## 目录结构

```
src/
├── main.js                  # 应用入口：注册 Vue Router、Element Plus（中文 locale）、全部图标
├── App.vue                  # 根组件（<router-view />）
├── styles.css               # 全局页面卡片、工具栏、分页条样式
├── api/
│   ├── http.js              # axios 实例：baseURL=/api/v1，自动附加 Bearer token，统一解包 response.data
│   ├── vuln.js ...          # 按业务域封装的接口函数（见 API_REFERENCE.md）
│   └── ...
├── stores/auth.js           # 登录状态、用户/角色/菜单权限缓存与 hasPerm 判断
├── utils/                   # 严重级别、标签样式、数据范围、文件下载等纯函数工具
├── components/
│   ├── AppLayout.vue        # 主布局：侧边菜单、顶栏、用户菜单、路由出口
│   ├── VulnEditDialog.vue   # 漏洞编辑抽屉（见 COMPONENTS_API.md）
│   └── ...                  # 其它共享业务组件（见 COMPONENTS_API.md）
├── views/                   # 42 个路由页面对应的 .vue 文件（一一对应）
├── router/index.js          # 路由表、登录守卫与权限守卫
└── menu-config.json         # 侧边菜单分组配置（path / title / menuCode）
```

## 常用约定

- **接口请求**：在组件里写 `import http from '@/api/http'`，`await http.get('/vulnerabilities', { params })` 直接拿到后端 JSON；`try/catch` 中 `err.message` 为后端错误信息。文件上传用 `FormData`，下载文件用 `http.get(url, { responseType: 'blob' })` 配合 `@/utils/download` 的 `saveBlob`。
- **权限**：按钮可用 `v-if="hasPerm('xxx.yyy')"`（从 `@/stores/auth` 导入 `hasPerm`）。
- **登录**：token 存放在 `localStorage['vuln.token']`，由 `http.js` 自动携带。

## 本轮业务调整

1. **移除产品授权模块**：登录页与系统信息配置页（`views/Config.vue`）均不再展示产品授权；后端已移除授权导入接口与权限项。
2. **自定义工具类型、工具实例与自定义 API 拉取**：
   - `views/Tools.vue` 支持工具类型的新增/编辑/删除、工具实例的新增/编辑/测试连接/预览拉取/执行拉取。
   - 适配器选 `custom-api` 时提供结构化 API 配置：接口地址、请求方法、认证方式（NONE/Bearer/Basic/API Key）、请求头、查询参数、POST 请求体模板、响应数组路径、分页配置、字段重命名和**列表级 JS 加工脚本**。
3. **数据清洗脚本加工**：`views/Cleansing.vue` 的映射规则中「转换类型」支持「自定义 JS 脚本」（`SCRIPT`），可用变量 `value`、`row`，支持 `return` 返回或最后表达式返回。

## 原版视觉风格与 Python 脚本适配器更新

### 界面按原版视觉重构
- 采用原版设计变量与配色：默认暗色科技风（背景 `#0b1016`、面板 `#121821`、边框 `#243041`、青色强调 `#2dd4bf` / `#5eead4`），同时保留原版亮色主题（`#f4f7fb`、强调色 `#0f766e`）。
- 布局结构对齐原版：顶部 52px `app-header`（品牌 + 版本胶囊 + 横向 4 个一级模块按钮「工作台 / 漏洞中心 / 资产库 / 系统管理」 + 暗色/亮色切换 + 消息铃铛 + 用户菜单），下方左侧 210px 分组可折叠二级菜单（按漏洞数据/扫描发现/组织权限/平台配置/检测接入等分组）+ 右侧内容区。
- 引入 Element Plus 官方暗色变量并全局覆盖表格、弹窗、按钮、分页样式；全部业务页面的卡片、背景、文字、边框颜色已统一映射为主题 CSS 变量，暗色/亮色切换无白底刺眼问题。

### Python 脚本适配器与「接入脚本」页面
- 新增页面 `views/AdapterScripts.vue`（菜单：系统管理 → 检测接入 → 接入脚本，路由 `/discovery/scripts`）：Python 脚本列表、新建/编辑（带行号的代码编辑器，支持 Tab 缩进）、另存副本、删除、编写指南。
- 支持**在线调试运行**（`POST /api/v1/adapter-scripts/test`）：配置测试 Base URL 与 config JSON 后点击「运行测试」，直接查看脚本拉到的数据条数、返回内容预览以及 `print(...)` 调试日志，不写入平台漏洞库。
- 内置 2 个脚本模板：`moan-iast`（默安雳鉴 IAST 拉取模板）与 `python-http-generic`（通用 HTTP 模板）。
- `Tools.vue` 中选择工具类型为「Python 脚本适配器」（`adapterCode = python-script`）时，提供「引用脚本库脚本（scriptId）」与「内联 Python 代码」两种模式及超时时间配置。
