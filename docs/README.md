# 文档编写指南

> **站点构建位置。** docs.defectdojo.com 由这些页面与 DefectDojo Pro 页面以及站点主题共同构建，后两者位于另一个仓库中。本目录保留基于原版 Doks 主题的预览，方便你在提交拉取请求前检查改动：指向 Pro 页面的链接仅在已发布的站点上可解析（文档 CI 会在那里检查它们），而仅存在于已发布站点上的截图会显示为带标签的占位符。属于 DefectDojo Pro 的页面（`audience: pro`、`pro-feature: true`、`PRO__*` 文件，或 `releases/pro/` 下的任何内容）应放在那个仓库中，本目录的文档 CI 会拒绝接收此类页面。

编写文档时，在提交拉取请求之前需要完成以下步骤

1. 借助浏览器中的[热重载](#development-with-hot-reloading)实时编写文档
2. 通过[生产构建](#mimic-production-environment)验证改动，确保 Hugo 能正确压缩所有内容

## 前置条件

站点需要 Hugo extended（版本见 `.github/workflows/validate_docs_build.yml`）以及 `PATH` 中的 [Dart Sass](https://github.com/sass/dart-sass/releases) `sass` 可执行文件，因为 Hugo 不再内置 Sass 编译器。请使用 Dart Sass 1.x：Bootstrap 5 无法在 Dart Sass 2 上编译。

## 使用热重载开发

该方法在 `django-DefectDojo/docs` 目录下执行以下操作：

1. 删除已有的包，以便每次都进行全新安装：`rm -rf public node_modules`
2. 安装所有包：`npm install`
3. 启动服务器：`npm run dev`
4. 在浏览器中[访问站点 http://localhost:1313](http://localhost:1313)

### 执行命令列表

```bash
rm -rf public node_modules
npm install
npm run dev
```

或单行命令：

```bash
rm -rf public node_modules && \
npm install && \
npm run dev
```

## 模拟生产环境

该方法在 `django-DefectDojo/docs` 目录下执行以下操作：

1. 删除已有的包，以便每次都进行全新安装：`rm -rf public node_modules`
2. 以 CI 模式安装所有包，仅从 `package-lock.json` 安装：`npm ci`
3. 按 CI 任务的方式运行 Hugo 构建站点，但使用开发环境，以便完整性检查指向 `localhost`：`npm run build -- --environment development`
4. 切换到新建的 `public` 目录以在本地运行站点：`cd public`
5. 运行一个轻量级 Web 服务器提供文件，并[访问站点 http://localhost:8080](http://localhost:8080)：`python3 -m http.server 8080`
6. 终止 Web 服务器进程后，返回 `django-DefectDojo/docs` 目录：`cd ../`

### 执行命令列表

```bash
rm -rf public node_modules
npm ci
npm run build -- --environment development
cd public
python3 -m http.server 8080
cd ../
```

或单行命令：

```bash
rm -rf public node_modules && \
npm ci && \
npm run build -- --environment development && \
cd public && \
python3 -m http.server 8080 && \
cd ../
```

## 记录 API 访问方式

当某个页面向读者说明如何以编程方式使用某项功能时，请引导其使用**公开的、基于 token 认证的 `/api/v2/` API**——绝不要指向 `/api/vue/` 路径。

`/api/vue/` 端点是 **DefectDojo Pro（Vue）界面的内部端点**。它们仅通过浏览器**会话 Cookie**（以及 CSRF）进行认证，按设计**被排除在 `/api/v2/` 的 Swagger 模式之外**，并且会拒绝客户自动化脚本使用的 `Authorization: Token <key>` 请求头，因此将其记录为"该 API"会直接把读者带进 `403` 错误。这种情况确实发生过；本说明正是为了避免再犯这样的错误。

规则：

- 自动化脚本、curl 示例和集成指南必须使用 `/api/v2/...` 路径。
- 如果某功能确实**尚无** `/api/v2/` 端点，请如实说明。**不要**通过记录 `/api/vue/` 路径来掩盖这一缺口——正确的做法是通过在公开路由器上双重挂载 viewset 来补齐代码（参见 Pro 仓库中的 `dashboard_v2` / 页面布局 / Custom Fields 先例），而不是在文档上做变通。
- 措辞可参考 Custom Dashboards API 页面，该页先点明内部镜像，再引导读者使用稳定路径：
  `content/metrics_reports/dashboards/PRO__custom_dashboards_api.md`：*"Vue UI 调用这些端点在 `/api/vue/dashboard_v2/` 下的内部镜像。请始终针对本文记录的稳定、面向客户的 `/api/v2/dashboards/` 路径编写自动化脚本。"*

## AI 助手提示词

面向 AI 助手的提示词（"……配合 AI 助手使用"章节）存放在 `content/prompts/` 下的独立文件中，绝不写在展示它的页面里。页面通过 `{{< prompt "<name>" >}}` 嵌入该提示词，[Prompt Recipes](content/automation/api/prompt_recipes.md) 页面会自动列出所有提示词。要新增一个提示词，请创建包含 `title`、`weight` 和 `page`（嵌入该提示词的页面路径）的 `content/prompts/<name>.md`，然后在对应页面添加该短代码。如果短代码引用了不存在的提示词，或某个提示词的 `page` 不存在，构建将失败。
