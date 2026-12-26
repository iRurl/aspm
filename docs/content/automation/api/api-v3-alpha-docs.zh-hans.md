---
title: "DefectDojo API v3（alpha 版）"
description: "与 v2 并行部署的新版 API，支持 refs/expand/fields、统一的列表封装结构，以及有文档说明的过滤器约定。Alpha 阶段——相关约定可能发生变化。"
draft: false
weight: 3
aliases:
  - /en/api/api-v3-alpha-docs
---

> **Alpha——目前尚不可将此 API 作为生产环境的依赖项。**
> API v3 处于 **alpha** 阶段：其约定随时可能变更。它挂载在 **`/api/v3/`**，
> 并将在 beta 和 GA 阶段继续保留在该路径下——路径不会改变，因此无需进行 URL 迁移。Alpha
> 状态通过**带外方式**标示，而非通过 URL：OpenAPI 的 `info.version` 为 `3.0.0-alpha`，
> 每个 v3 响应都带有请求头 `X-API-Status: alpha`，此外还有本横幅提示。在依赖该 API 之前，
> 请留意这些标记，以确认其约定已稳定。

## 概述

API v3 是一个**全新的、并行运行的 API**，与现有的 [API v2](../api-v2-docs/) 同时提供服务。v3
**不会改动** v2，v2 仍获得完整支持——v3 完全是增量新增的。

alpha 版本涵盖七个对象——`organization`、`asset`、`engagement`、`test`、`finding`、
`location`、`user`——以及一个统一的 `import` 端点。在 v3 达到功能对等之前，其余功能继续使用
v2。（`organization` 和 `asset` 是 v3 接口中的名称，对应 v2 中的 `product_type`
和 `product`——参见 [命名：组织与资产](#naming-organizations-and-assets)。）

v3 相比 v2 提供的改进：

- **默认返回精简响应，关联对象以 `{id, name}` 引用形式呈现**，可通过 `?expand=` 选择内联相关对象，
  通过 `?fields=` 选择返回列——取代 v2 序列化后处理的 `?prefetch=`。由于 expand 会驱动实际的
  `select_related`/`prefetch_related`，查询次数**恒定，与获取的行数无关**（v2 的 `?prefetch=` 会按行发起查询）。
- **所有集合使用统一的列表封装结构**，`meta` 中可选包含聚合总数。
- **一份有文档说明、带版本号的过滤器约定**，由所有列表共用。
- **RFC 9457 `application/problem+json` 错误**，并带有用于校验的 `fields` 扩展字段。

### 交互式文档

- 交互式 API 参考（Swagger UI）：**`/api/v3/docs`**
- 现代化 API 参考（Scalar）：**`/api/v3/reference`**
- OpenAPI 规范：**`/api/v3/openapi.json`**（`info.version = 3.0.0-alpha`）

“try it out” 流程可使用您已登录的会话，或粘贴一个令牌（见下文）。

Scalar 页面**从 DefectDojo 自身的静态文件**提供其 UI——该资源包在镜像构建时由现有的前端依赖步骤安装
（精确锁定版本，并通过 lockfile 校验完整性），运行时不会从任何 CDN 拉取内容。因此它同样适用于
隔离网络（air-gapped）部署，与 `/docs` 下的 Swagger UI 完全一致。

## 身份验证

**每个**端点均支持以下两种模式：

- **令牌——您现有的 v2 令牌可原样使用。** 发送 `Authorization: Token <key>`。v3 与 v2 使用
  同一个令牌存储进行校验，因此可在 `/api/v2/` 使用的密钥，当天即可在 `/api/v3/` 使用——
  无需新令牌，也无需重新签发。

  ```
  Authorization: Token c8572a5adf107a693aa6c72584da31f4d1f1dcff
  ```

- **Django 会话 + CSRF。** 会话 Cookie 加上非安全方法（`POST`/`PATCH`/`PUT`/`DELETE`）所需的
  `X-CSRFToken` 请求头。这是第一方 Web UI 所使用的方式。

匿名请求会返回 `401` `application/problem+json`。身份验证与授权相互独立：请求通过身份验证后，
对象访问将经由与 v2 完全相同的 `get_authorized_*` 查询集和 RBAC 流程处理。

## 一页看懂约定

### 列表封装结构

每个列表都返回相同的固定结构封装——不多不少：

```jsonc
{
  "count": 4321,          // exact below a cap; a planner estimate above it (see Known gaps)
  "next": "https://.../api/v3/findings?limit=25&offset=50&severity=High",
  "previous": null,
  "results": [ /* slim objects */ ],
  "meta": { }             // present only when ?include= adds content
}
```

`limit` 默认为 `25`，最大 `250`；`offset` ≥ 0。**请将 `next`/`previous` 视为不透明的 URL**——
不要自行构造它们。

### 游标（键集）分页

对于导出/同步类消费方，可在任意顶级列表端点（findings、assets、organizations、engagements、
tests、users、locations）上通过 `?pagination=cursor` 选择仅向前的键集分页。封装结构不变，
但有以下两点差异：

- `count` 始终为 `null`（游标模式从不计数——这正是其设计目的：不执行 `COUNT` 查询，因此无论集合
  多大，每页开销都恒定）。
- `previous` 始终为 `null`——游标模式**仅支持向前**（GitLab 风格）。通过不断跟随 `next` 直到其为
  `null` 来遍历整个集合；不存在向后游标。

`next` 是带有不透明签名 `cursor=` 令牌的同一 URL。**请将其视为不透明值**——不要解码或自行构造。
游标具有防篡改保护；被修改、损坏或排序不匹配的游标会返回 `400 application/problem+json`
（分页错误类型）。

排序仅限于**键集安全的排序方式**——`id`、`created`、`updated`（每个都可选加 `-` 前缀表示降序），
以资源实际声明的为准。每种排序都会自动追加确定性的 `id` 作为并列时的决胜字段。默认（不指定 `o=`）
为 `id` 升序。没有 `created`/`updated` 列的资源仅允许 `id`。任何其他 `o=` 值（或超过一个字段）
都会返回 `400`：

| 资源 | 键集安全的排序方式（每种均支持 ± 方向） |
|---|---|
| findings, assets, organizations, engagements, tests | `id`, `created`, `updated` |
| users, locations | `id` |

```jsonc
// GET /api/v3/findings?pagination=cursor&limit=25&o=-updated&severity=High
{
  "count": null,
  "next": "https://.../api/v3/findings?limit=25&o=-updated&severity=High&pagination=cursor&cursor=eyJ...",
  "previous": null,
  "results": [ /* slim objects */ ]
}
```

过滤器、`q=`、`fields=`、`expand=` 和 `include=counts` 与游标模式的组合方式和偏移模式完全一致
（`include=counts` 仍会填充 `meta.counts`，即使 `count` 为 `null`）。**注意：**游标仅编码排序与位置，
**不**包含您的过滤器——在遍历中途更改过滤器（或排序）会使位置失效，并导致后续遍历结果未定义。
若要更改任何过滤器，请重新开始一次遍历。

### 引用（Refs）

默认情况下，每个关联关系都渲染为一个固定结构的引用（ref）：

```jsonc
{ "id": 42, "name": "Q3 Pentest" }
```

关联键本身已表明类型，因此引用不带 `type` 字段——**例外**是 location 引用，它会额外包含
`"type": "<location_type>"`。写入时通过**整数 id** 引用关联对象（`"test": 9`）；读取时返回的
则是引用对象。这种不对称是有意为之。

每个可写资源（findings、assets、organizations、engagements、tests、users；locations 在 alpha 阶段保持只读）
都提供两种更新动词。**`PATCH`** 为部分更新——仅修改您发送的字段。**`PUT`** 为完整替换：按与创建
相同的必填字段进行校验，并将任何省略的可选字段重置为默认值，与 v2 的 `update(partial=False)` 一致。
两者都会拒绝未知字段（`400`），并遵循相同的权限阶梯。不可变的父对象（发现项的 `test`、测试的
`engagement`）在这两种动词下都不可重新指派。

### `?expand=`, `?fields=`, `?include=`

| 参数 | 作用 | 示例 |
|---|---|---|
| `?expand=` | 将引用**内联**替换为目标的精简对象，并驱动查询集。以逗号分隔的点分路径，受预算限制。 | `?expand=test.engagement,reporter` |
| `?fields=` | 要返回字段的允许列表（`id` 始终包含）。字段选择器；在列表上也可请求任意**详情**字段。 | `?fields=id,title,impact` |
| `?include=counts` | 通过一次查询，将基于**已过滤、已授权**查询集的严重程度/状态总数添加到 `meta`，无需二次往返。 | `?include=counts` |

**列表上的 `?fields=` 可升级为详情结构。** 列表默认返回精简结构。`?fields=` 接受精简字段集**或**
详情字段集中的任意字段（以及 expand 键），因此列表可以直接获取通常仅在详情中提供的字段，如
`impact` 或 `references`，而无需再向详情端点发起第二次请求——`GET /findings?fields=id,title,impact`。
字段均为普通行列，因此这只是同一条查询中更宽的 `SELECT`，绝不会产生按行开销：默认列表根本不会
从数据库读取开销较高的详情列，而在 `?fields=` 中指定某列时，仅取消对该列的延迟加载。
**限制：**仅*行列*符合条件。任何按行计算的内容（SLA/时效计算、按行计数）都永久排除在 `?fields=`
之外——否则会重新引入精简默认结构所消除的 N+1 问题。未知字段名仍会返回 `400`。

发现项的 locations 比较特殊：`?expand=locations` 会将开销较低的 `locations_count` 替换为完整的
边行 `{location, status, audit_time, auditor}`。

### 过滤器语法

语法是固定的，每个对象的可用字段词表均有文档说明并经过快照测试：

- 精确匹配 `field=`，以及查找后缀 `field__gte` / `__lte` / `__gt` / `__lt` / `__in` / `__icontains` /
  `__isnull`（`__in` 接受逗号分隔的值），
- 多字段排序 `o=`（逗号分隔列表，`-` 前缀表示降序，例如 `o=-severity,date`），
- 全文搜索 `q=`。

未知的过滤器参数、未知的 `?fields=`、以及未知或超出预算的 `?expand=` 都会返回 `400`
`application/problem+json`。

### 错误

```jsonc
{ "type": "https://docs.defectdojo.com/en/api/api-v3-alpha-docs/#error-validation",
  "title": "Validation failed", "status": 400,
  "detail": "2 fields failed validation",
  "fields": { "severity": ["Not a valid choice."], "date": ["Required."] } }
```

`401` 未认证 · `403` 禁止访问 · `404` 对象不存在**或无权访问**（绝不泄露对象是否存在；若某次发现项
PATCH 或 PUT 写入过程中被另一请求删除，也会返回此状态码）· `400` 校验/expand/过滤器错误 ·
`409` 冲突（某个唯一字段值——例如组织或资产名称——已存在；请改为获取或更新已有记录，而不是
新建记录。若在创建完成前另一请求删除了该新发现项，发现项创建也会返回 `409`）。

## v2 → v3 映射

下表同时充当重命名说明文档（D11）：在 v3 接口中，`product_type` → `organization`，
`product` → `asset`。

| 对象 | v2 | v3（alpha） | 说明 |
|---|---|---|---|
| 组织（v2“产品类型”） | `/api/v2/product_types/` | `/api/v3/organizations` | **已重命名**（D11）；CRUD（`PATCH` 部分更新 + `PUT` 完整替换） |
| 资产（v2“产品”） | `/api/v2/products/` | `/api/v3/assets` | **已重命名**（D11）；CRUD |
| 测试活动 | `/api/v2/engagements/` | `/api/v3/engagements` | CRUD |
| 测试 | `/api/v2/tests/` | `/api/v3/tests` | CRUD |
| 发现项 | `/api/v2/findings/` | `/api/v3/findings` | CRUD + `?expand=`、`?include=counts` |
| 位置 | `/api/v2/endpoints/`（旧称 `Endpoint`） | `/api/v3/locations` | **概念变更**（见下文）；alpha 阶段只读 |
| 用户 | `/api/v2/users/` | `/api/v3/users` | 读取 + 自身；仅管理员可写 |
| 导入 | `/api/v2/import-scan/` + `/api/v2/reimport-scan/` | `/api/v3/import` | **已合并**——单一端点，`mode=auto\|import\|reimport` |

### 命名：组织与资产

v3 采用产品新的领域语言：v2 中的**产品类型**在 v3 接口中称为 **`organization`**，
v2 中的**产品**称为 **`asset`**。此次重命名在接口层面彻底且一致地生效（D11，“全有或全无”）：
路径（`/organizations`、`/assets`）、引用键（`finding.asset`、`finding.organization`、
`engagement.asset`、`asset.organization`）、过滤器参数（`asset=`、`organization=`、……）、
`?expand=` 键（`expand=asset`、`expand=organization`）、导入表单字段（`asset_name`、
`organization_name`）、OpenAPI 标签与模式类，以及本文档。

**为何现在改名：**全新的 API 不应把旧名称固化到客户端将长期据此生成代码的接口表面上。
alpha 是唯一可以免费进行此次重命名的时机——进入 beta 后再改，就意味着要永久保留别名和弃用标记。

**无条件生效——API 命名不跟随 UI 的重命名开关。** Web UI 中产品类型→组织 / 产品→资产的
重命名由 `DD_ENABLE_V3_ORGANIZATION_ASSET_RELABEL`（默认开启）控制。**v3 API 忽略该开关**：
无论部署实例的 UI 标签如何，v3 始终使用 `organizations`/`assets`。逐实例变化的 API 约定会
给代码生成带来灾难，因此接口名称是固定的。

**未重命名：**底层 Django 模型（`Product_Type`、`Product`）、数据库表以及内部模块路径均未
改动——DTO 层正是将接口名称与模型解耦的所在。（少数标量模型列字段在接口中仍保留原名——
`organization` 的标志字段 `critical_product`/`key_product`，以及 `asset` 的用户角色引用
`asset_manager`，其模型列名为 `product_manager`；这些属于模型字段透传，而非实体引用。）

### 位置（Locations）取代端点（Endpoints）

v3 不再暴露旧版 `Endpoint` 模型。发现项与**位置**为多对多关系，状态（`Active` / `Mitigated` /
`FalsePositive` / `RiskAccepted` / `OutOfScope`）保存在关联边上。精简发现项带有 `locations_count`；
完整的边列表是一个子资源：

- `GET /api/v3/findings/{id}/locations` → `{ location: {id, name, type}, status, audit_time, auditor }`
- `GET /api/v3/assets/{id}/locations` → `{ location: {id, name, type}, status }`

### 一次调用完成导入

`POST /api/v3/import`（multipart）涵盖全部三种流程。`mode=auto` 通过 `asset_name` +
`engagement_name`（以及可选的 `organization_name`）解析已有目标；`import` 和 `reimport`
则为显式指定。**破坏性标志绝不会由 mode 隐含推定**——若省略 `close_old_findings`，
将采用导入器默认值，且响应会回显生效值：

```jsonc
{ "mode_resolved": "reimport", "test": { "id": 9, "name": "ZAP Scan" },
  "statistics": { "new": 4, "reactivated": 1, "closed": 2, "untouched": 37 },
  "close_old_findings": true }
```

## 备注、标签与文件的统一处理方式

v2 为各资源不断叠加专属操作和机制，而 v3 为每种机制提供了**一个通用子资源**，
挂载到模型存储该数据的每个资源上（备注/文件：finding、engagement、test；标签：除上述外还包括 asset）：

```
GET / POST         /api/v3/<resource>/{id}/notes      { "entry": "...", "private": false }
GET / PUT / POST   /api/v3/<resource>/{id}/tags       { "tags": ["pci"] }   # PUT replaces, POST appends
DELETE             /api/v3/<resource>/{id}/tags/{tag}
GET / POST         /api/v3/<resource>/{id}/files      (multipart: file, title)
GET                /api/v3/<resource>/{id}/files/{file_id}/download
```

子资源的授权继承自其父对象。

更多完整的请求/响应示例见仓库根目录的 [`api_v3_examples.md`](https://github.com/DefectDojo/django-DefectDojo/blob/dev/api_v3_examples.md)。

## CSV 导出

每个顶级列表端点都在 `GET /<resource>/export.csv` 提供 CSV 投影（findings、assets、
organizations、engagements、tests、users、locations——`locations` 仍保留超级用户门禁）：

```
GET /api/v3/findings/export.csv?severity=High&o=-date&fields=id,title,impact
```

- **与列表使用完全相同的过滤器约定。** `export.csv` 接受与 `GET /<resource>` 一致的过滤器、
  `o=` 排序、`q=` 全文搜索和 `?fields=`（包括详情字段升级）。它**不分页**：
  响应包含经过滤、有权访问的全部结果。`expand`、`include`、`limit`、`offset`、
  `pagination` 和 `cursor` 均不适用，会返回 `400` `application/problem+json`。
- **流式附件。** 响应为 `Content-Type: text/csv; charset=utf-8`，并带有
  `Content-Disposition: attachment; filename="<resource>-export.csv"`，逐行流式输出，
  因此无论行数多少，内存和查询次数都保持有界。
- **行数上限。** 若过滤后的结果超过 `DD_API_V3_EXPORT_MAX_ROWS`（默认 100 000），请求会
  返回 `400`，要求缩小过滤范围——导出**绝不会静默截断**。
- **列扁平化。** 列取自 JSON 行的字段（按模式顺序，并受 `?fields=` 选择限制）：
  - `{id, name}` 引用变为两列 `<key>_id` 和 `<key>_name`（location 引用额外增加 `<key>_type`）；
  - `tags` 变为单列，以分号连接；
  - 日期时间采用 ISO-8601 `Z` 格式，日期采用 `YYYY-MM-DD`，布尔值为小写 `true`/`false`，
    `null` 渲染为空单元格。
  零行导出仍会返回表头行。
- **电子表格注入防护。** 任何文本以 `=`、`+`、`-`、`@` 或制表符开头的单元格都会加上单引号前缀，
  以防电子表格软件将其当作公式执行。

## alpha 阶段的已知缺口

alpha 版本交付了上述约定和七个读/写接口面。以下属于**已知且有意为之**的缺口——其中若干项
是为了让 alpha 保持增量、便于评审而刻意保留：

- **备注的副作用在 alpha 阶段与 v2 对等。** 通过 `POST .../{id}/notes` 创建备注会触发与 v2
  备注端点相同的副作用，按资源划分：发现项会触发 JIRA 评论同步（已关联工单时同步到该工单，
  否则同步到发现项分组工单）、写入 `last_reviewed` / `last_reviewed_by` 标记，以及 `@mention`
  通知；测试活动和测试仅触发 `@mention` 通知（其 v2 端点既无 JIRA 同步，也无 `last_reviewed` 标记）。
- **发现项写入与 v2 序列化器一致，而非与 UI 视图一致。** 发现项创建/更新服务复现了 v2 API
  序列化器的语义（JIRA 推送、风险接受、vuln-ids/CWE）。仅在 UI 中实现的行为被推迟：
  `active` 关闭时的自动缓解、误报历史重新激活、`last_reviewed` 标记、发现项分组推送、
  GitHub 同步，以及 JIRA 关联/取消关联。
- **尚无批量操作或工作流操作。** 不支持批量操作、工作流操作
  （`close`/`request_review`/`mark_duplicate`）、聚合/图表端点、已保存视图、XLSX 导出
  （CSV 导出**已提供**——见上文），也不支持删除影响预览。这些均已作为 alpha 之后的明确工作项
  记录在计划的待办列表中。

## 平台限制（非 v3 缺口）

- **仅 URL 位置带有详情字段。** `/api/v3/locations` 会列出实例存储的所有位置，无论其类型，
  并可通过 `?type=` 按类型过滤。开源版仅存储 `url` 位置；DefectDojo Pro 还支持更多类型，
  如 `dependency`、`code`、`image` 和 `cloud`。每个位置都会返回 `id`、`name`、`type` 和 `tags`，
  但详情字段（`protocol`、`host`、`port`、`path`、`query`、`fragment`，在 retrieve 时返回）
  仅对 `url` 位置填充，其他类型均为 `null`。位置在 alpha 阶段为**只读**（生命周期由导入驱动）。

## 需要了解的设计决策

- **超过上限的计数为估算值——这是有意为之。** 低于 `COUNT_CAP`（默认 10,000）时，`count`
  为精确值。高于该值时，`count` 为 Postgres 查询规划器对过滤后查询的行数估算，下限钳制为
  ≥ CAP+1，并在 `meta` 中标记 `"count_exact": false`。这是文档化的计数策略（在无界表上保持有界开销），
  而非待修复的缺陷。估算值依赖规划器统计信息，可能发生漂移；当翻页跳转到接近估算末尾的位置时，
  可能得到空的 `results` 和 `next: null`。

完整的约定规范和决策日志见仓库中的 `API_V3_PLAN.md`。
