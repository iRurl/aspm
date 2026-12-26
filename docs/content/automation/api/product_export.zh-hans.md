---
title: "产品导出"
description: "将单个产品及其测试活动、测试、发现项、备注、文件和风险接受导出为 NDJSON。"
draft: false
weight: 5
---

## 简介

DefectDojo 提供两个用于导出数据的 API 端点：

- `GET /api/v2/export/manifest/` 描述该实例。它列出产品类型及产品及其计数、引用数据和用户，还包含公告、登录横幅和去重规则。
- `GET /api/v2/export/products/{id}/` 以流方式导出单个产品及其测试活动、测试、发现项、备注、文件和风险接受。

可使用它们备份产品、将产品迁移到另一个实例，或保留一份镜像。

只有超级用户才能调用这些端点，其他任何调用者都会收到 403。
与其他所有 [API v2](/automation/api/api-v2-docs/) 端点一样，需在 `Authorization: Token` 请求头中使用 API v2 密钥进行身份验证。

由于调用者始终是超级用户，导出不会按权限进行过滤。
私密备注也会一并导出。不存在的产品 id 会返回 404。

## 导出前须知

导出不会对数据库做快照。
如果在数据流传输期间有用户修改了产品，该改动可能出现在某一行，却不出现在另一行。
如果实例支持只读模式（DefectDojo 3.5.100 或更高版本），请先开启该模式，以保证导出结果一致。

## 清单：`GET /api/v2/export/manifest/`

```bash
curl -H "Authorization: Token <your API key>" \
  https://dojo.example/api/v2/export/manifest/
```

响应是一个 JSON 对象，包含以下键：

| 键 | 内容 |
|-----|---------------|
| `schema` | 导出格式的版本，当前为 `1`。 |
| `generated_at` | 服务器构建响应的时间，采用 ISO 8601 格式。 |
| `source` | 实例信息：`version`、`install_id`、`url` 和 `locations_enabled`。`install_id` 是该实例的随机 id。 |
| `max_file_bytes` | `files_over_cap` 计数所使用的文件大小上限。 |
| `token` | 调用者信息：`username`、`is_superuser` 和 `expires_at`。当 API 密钥永不过期时，`expires_at` 为 `null`；在会话认证或基本认证下也始终为 `null`。 |
| `features` | 导出中可选组成部分的列表。`check_lists` 表示测试活动行会在 `check_list_detail` 中携带该测试活动的检查清单。`import_history`、`audit_history`、`product_extras`、`jira` 和 `external_issues` 表示实例接受同名参数。参见[导入历史行](#import-history-lines)、[审计历史行](#audit-history-lines)、[产品附加行](#product-extras-lines)、[Jira 行](#jira-lines)和[外部问题行](#external-issue-lines)。较旧的实例没有 `features` 键。 |
| `announcement` | 实例的公告，格式为 `{message, style, dismissable}`。实例没有公告时为 `null`。 |
| `login_banner` | 登录横幅，格式为 `{banner_enable, banner_message}`。`banner_enable` 可以为 `null`。当实例没有登录横幅记录时，整个值为 `null`。 |
| `deduplication` | 客户在实例上设置的去重规则，格式为 `{algorithm_per_parser, hashcode_fields_per_scanner, hashcode_allows_null_cwe}`。每一项都是从扫描类型到对应值的映射，值为算法或哈希字段列表。在 `hashcode_allows_null_cwe` 中，值为 `true` 或 `false`，表示哈希是否接受缺失的 CWE。映射中只包含值与出厂设置不同的扫描类型，也包含 DefectDojo 未自带的扫描类型。客户删除的扫描类型会一并列出，并附上 DefectDojo 此时采用的值：即 `legacy` 算法、空的哈希字段列表或 `true`。当该值与出厂设置相同时，已删除的扫描类型不会列出。如果客户未做任何更改，映射为空。较旧的实例没有 `deduplication` 键。 |
| `scan_types` | 实例上所有测试的扫描类型，已排序。 |
| `reference` | 产品导出按 id 引用的查找表，包括 `sla_configurations`、`development_environments`、`regulations`、`test_types`、`note_types`、`product_platforms`、`product_lifecycles`、`product_origins`、`contacts`、`report_types` 和 `users`。每个用户都带有其 `contact_info`。产品将其平台、生命周期和来源分别作为 `product_platforms`、`product_lifecycles` 和 `product_origins` 中某条目的 `value` 来引用。`finding_templates` 保存实例的发现项模板。`questionnaires`、`general_surveys`、`open_survey_responses` 和 `benchmark_types` 保存问卷和基准目录。这些字段见[问卷与基准](#questionnaires-and-benchmarks)。测试类型的格式为 `{id, name, static_tool, dynamic_tool, active, dynamically_generated}`，其中由导入创建的测试类型其 `dynamically_generated` 为 true。联系人的格式为 `{id, name, email, team, is_admin, is_globally_read_only}`。报告类型的格式为 `{id, name}`。测试活动通过 `requester` 和 `report_type` 引用它们。 |
| `product_types` | 每个产品类型对应一条记录，包含 `id`、`name` 和 `counts`。其 `counts` 中还包含 `products`。 |
| `products` | 每个产品对应一条记录，包含 `id`、`name`、`prod_type`（产品类型 id）和 `counts`。还包含 `description`、`tags`（名称列表）、`business_criticality`、`sla_configuration`（SLA id）以及三个用户 id：`product_manager`、`technical_contact`、`team_manager`。每个值均与 `/api/v2/products/` 返回的值一致，该端点返回 `null` 时这里也为 `null`。 |
| `totals` | 所有产品的计数之和，另加 `product_types` 和 `products`。 |

`install_id` 在实例的整个生命周期内保持不变，只有一个例外。
初始化程序在再次执行首次启动时会重新加载设置夹具，而该次加载会写入一个新的 `install_id`。
仅当 `DD_ADMIN_USER` 账号不存在时，首次启动才会再次执行。
这种重新初始化还会重置所有其他系统设置。

`counts` 的键见[计数](#counts)。下面是一条产品条目示例（Locations 关闭时）：

```json
{"id": 1, "name": "Security How-to", "prod_type": 2, "counts": {"engagements": 1, "tests": 1, "findings": 4, "endpoints": 2, "notes": 2, "files": 2, "files_over_cap": 0, "risk_acceptances": 1, "finding_groups": 0}, "description": "Security How-to", "tags": [], "business_criticality": null, "sla_configuration": 1, "product_manager": null, "technical_contact": null, "team_manager": null}
```

清单接受以下参数：

| 参数 | 类型 | 默认值 | 作用 |
|-----------|------|---------|--------------|
| `max_file_bytes` | 整数，0 至 104857600（100 MiB） | `10485760`（10 MiB） | 文件大小上限。超过此大小的文件计入 `files_over_cap`。参见[文件](#files)。 |
| `file_counts` | 布尔值 | `true` | 设为 `false` 时，服务器不读取存储中每个文件的大小，且 `files_over_cap` 为 `null`。 |
| `import_history` | 布尔值 | `false` | 设为 `true` 时，`counts` 和 `totals` 还包含 `test_imports` 和 `test_import_actions`。参见[计数](#counts)。 |
| `audit_history` | 布尔值 | `false` | 设为 `true` 时，`counts` 和 `totals` 还包含 `audit_events` 和 `legacy_audit_entries`。参见[计数](#counts)。 |
| `product_extras` | 布尔值 | `false` | 设为 `true` 时，`counts` 和 `totals` 还包含 `tracking_files`、`benchmarks` 和 `answered_surveys`。参见[计数](#counts)。 |
| `jira` | 布尔值 | `false` | 设为 `true` 时，`counts` 和 `totals` 还包含 `jira_projects` 和 `jira_issues`，`reference` 还包含 `jira_instances`。参见[Jira 行](#jira-lines)。 |
| `external_issues` | 布尔值 | `false` | 设为 `true` 时，`counts` 和 `totals` 还包含 `github_projects`、`github_issues` 和 `sonarqube_issues`，`reference` 还包含 `github_configurations`。参见[外部问题行](#external-issue-lines)。 |

空值（如 `?max_file_bytes=` 或 `?file_counts=`）会使用默认值。
`max_file_bytes` 的值如果不是 0 至 104857600 之间的整数，会返回 400。
`file_counts`、`import_history`、`audit_history`、`product_extras`、`jira` 或 `external_issues` 的值如果不是布尔值，会返回 400。
为统计 `files_over_cap`，服务器会逐个读取存储中每个文件的大小，每个文件调用一次。在文件很多或使用远程存储的实例上，清单可能需要一些时间才能返回。
传入 `file_counts=false` 可跳过这些读取。`files` 计数不需要这些读取，因此仍会保留。此时每个产品、每个产品类型以及 `totals` 中的 `files_over_cap` 均为 `null`。

### 问卷与基准

`reference.questionnaires` 中的每个条目格式为 `{id, name, description, active, questions}`。
`questions` 先按 `order` 排序，再按 `id` 排序。
一道题目的格式为 `{id, type, order, optional, text}`。`type` 为 `text` 或 `choice`。
选择题还包含 `multichoice` 和 `choices`。`choices` 是 `{id, order, label}` 的列表，先按 `order` 排序，再按 `id` 排序。
两份问卷可以包含同一道题目，它们各自列出该题时使用的 `id` 相同。

`reference.general_surveys` 列出开放的问卷链接，格式为 `{id, survey, num_responses, generated, expiration}`。
`survey` 是 `reference.questionnaires` 中某条目的 id。

`reference.open_survey_responses` 列出没有关联测试活动的已作答问卷。
已作答问卷的格式为 `{id, engagement, survey, assignee, responder, completed, answered_on, answers}`。
在此列表中 `engagement` 为 `null`。`assignee` 和 `responder` 是用户 id，或为 `null`。
`answers` 按题目 id 排序。
文本答案为 `{question, type, text}`。选择答案为 `{question, type, choices}`，其中 `choices` 是选项 id 的列表。

`reference.benchmark_types` 是基准目录，格式为 `{id, name, version, benchmark_source, enabled, categories}`。
类别格式为 `{id, name, objective, references, enabled, requirements}`。
要求格式为 `{id, objective_number, objective, references, level_1, level_2, level_3, enabled}`。
每个列表均按 `id` 排序。

## 产品数据流：`GET /api/v2/export/products/{id}/`

```bash
curl -H "Authorization: Token <your API key>" \
  -o product-2.ndjson \
  https://dojo.example/api/v2/export/products/2/
```

响应的内容类型为 `application/x-ndjson`：每行一个 JSON 对象。
`Content-Disposition` 响应头将文件名指定为 `defectdojo-product-2-export.ndjson`。
该端点接受与清单相同的 `max_file_bytes`、`import_history`、`audit_history`、`product_extras`、`jira` 和 `external_issues` 参数，并忽略 `file_counts`。
如果不指定 `import_history=true`、`audit_history=true`、`product_extras=true`、`jira=true` 和 `external_issues=true`，数据流与这些参数出现之前的版本相同。

各行按以下顺序输出：

1. 一行 `header`。
2. 产品的每个 `engagement`，按 id 排序。
3. 每个 `test`，按 id 排序。
4. 每个 `finding`，先按测试、再按测试内的 id 排序。可以在发现项到达时按测试对它们分组。
5. 每个 `risk_acceptance`，按 id 排序。
6. 当 `product_extras=true` 时，每个 `tracking_file`，按 id 排序。参见[产品附加行](#product-extras-lines)。
7. 当 `product_extras=true` 时，每个 `benchmark`，按基准类型 id 排序。
8. 当 `product_extras=true` 时，每个 `answered_survey`，按 id 排序。
9. 当 `product_extras=true` 时，每个 `product_endpoint`，按 id 排序。参见[产品端点行](#product-endpoint-lines)。
10. 当 `import_history=true` 时，每个 `test_import`，先按测试、再按测试内的 id 排序。每一条之后紧跟其 `test_import_actions` 行。
11. 当 `audit_history=true` 时，每个 `audit_event`，先按模型、再按对象 id、最后按事件 id 排序。参见[审计历史行](#audit-history-lines)。
12. 当 `audit_history=true` 时，每个 `legacy_audit_entry`，按条目 id 排序。
13. 一行 `end`。

每个对象独占一行，并按 id 指明其父对象。
备注、文件、端点条目和发现项分组嵌套在各自所属的行内。
没有 `end` 行的数据流是不完整的：连接在导出完成前断开，请重新导出该产品。

单行可能达到数 MiB。一个 10 MiB 的文件会产生约 13.5 MiB 的一行。
有行长度限制的读取器必须调高该限制。例如，Go 的 `bufio.Scanner` 默认在 64 KiB 处停止。

### 行类型

| `type` | 该行的内容 |
|--------|---------------------|
| `header` | `schema`（`1`）、`generated_at`、`max_file_bytes`、与清单中相同的 `source`、`product` 和 `engagement_presets`。`product` 与 `/api/v2/products/` 返回的产品相同，其 `prod_type` 为嵌套对象，且不含 `findings_count` 和 `findings_list`。`product` 中的 `product_meta` 键保存产品的元数据。预设详见[测试活动预设](#engagement-presets)。 |
| `engagement` | `data`：与 `/api/v2/engagements/` 返回的测试活动相同，但按[测试活动行](#engagement-lines)所述有所调整。`files` 保存文件条目。`risk_acceptance` 保存关联到该测试活动的所有风险接受的 id。 |
| `test` | `data`：与 `/api/v2/tests/` 返回的测试相同。`files` 保存文件条目。`finding_groups` 保存该测试的所有发现项分组，包括不含发现项的分组。 |
| `finding` | `data`：与 `/api/v2/findings/` 返回的发现项相同，但按以下说明有所调整。`finding_meta` 保存发现项的元数据。 |
| `risk_acceptance` | `data`：与 `/api/v2/risk_acceptance/` 返回的风险接受相同，但按以下说明有所调整。 |
| `tracking_file` | `data`：产品的一个跟踪文件。仅当 `product_extras=true` 时出现。参见[产品附加行](#product-extras-lines)。 |
| `benchmark` | `data`：某个基准类型针对该产品的汇总和结果。仅当 `product_extras=true` 时出现。参见[产品附加行](#product-extras-lines)。 |
| `answered_survey` | `data`：产品某个测试活动的一份已作答问卷。仅当 `product_extras=true` 时出现。参见[产品附加行](#product-extras-lines)。 |
| `product_endpoint` | `data`：产品的一个端点；若开启 Locations，则为产品的一个位置。仅当 `product_extras=true` 时出现。参见[产品端点行](#product-endpoint-lines)。 |
| `test_import` | `data`：测试的一次导入或重新导入。仅当 `import_history=true` 时出现。参见[导入历史行](#import-history-lines)。 |
| `test_import_actions` | `data`：某次导入的部分操作。仅当 `import_history=true` 时出现。参见[导入历史行](#import-history-lines)。 |
| `audit_event` | `data`：产品或其中某个对象的一次变更，包含变更后的值。仅当 `audit_history=true` 时出现。参见[审计历史行](#audit-history-lines)。 |
| `legacy_audit_entry` | `data`：旧版审计日志中针对产品或其中某个对象的一条记录。仅当 `audit_history=true` 时出现。参见[审计历史行](#audit-history-lines)。 |
| `end` | `counts`：数据流写出的内容。参见[计数](#counts)。 |

一条 `header` 行示例（已精简）：

```text
{"type": "header", "schema": 1, "generated_at": "...", "max_file_bytes": 10485760, "source": {"version": "...", "install_id": "...", "url": "...", "locations_enabled": true}, "product": {"id": 2, "name": "Security How-to", "prod_type": {"id": 2, "name": "ebooks", ...}, ...}, "engagement_presets": [...]}
```

用户字段（例如 `lead`、`reporter` 和 `mitigated_by`）仍为用户 id。
可在清单的 `reference.users` 中查找它们。
备注嵌套在每一行中，并带有其作者信息。

### 测试活动预设

`header` 行携带产品的测试活动预设。
该键是一个按 id 排序的列表；产品没有预设时为空列表。
数据流中没有为它们单独设置行类型。

`engagement_presets` 中的每个条目包含以下键：

| 键 | 内容 |
|-----|---------------|
| `id` | 预设 id。测试活动行的 `preset` 字段保存此 id。 |
| `title` | 预设标题。 |
| `notes` | 预设备注。 |
| `scope` | 预设的范围。 |
| `created` | 预设的创建时间。 |
| `test_type` | 测试类型名称列表，而非 id。 |
| `network_locations` | 网络位置列表，为字符串。 |

条目中没有 `product` 键，因为头部已指明所属产品。

### 发现项行

发现项行与 `/api/v2/findings/` 在以下字段上有所不同：

- `endpoints` 是端点条目列表，而非 id 列表。
- `files` 是文件条目列表，而非 id 列表。
- `risk_acceptances` 是风险接受 id 的列表。
- `request_response_pairs` 取代 `request_response`。它按 id 保存该发现项的所有请求与响应对，格式与 `/api/v2/request_response_pairs/` 返回的一致：`id`、`finding`、`burpRequestBase64` 和 `burpResponseBase64`。这两个 base64 值为原样存储的字节。
- 行中不含 `accepted_risks` 和 `related_fields`。

每个端点条目包含以下键：

| 键 | Locations 关闭 | Locations 开启 |
|-----|---------------|--------------|
| `id` | 端点 id。 | 位置 id。 |
| `uri` | 以 URI 表示的端点。 | 位置的值。 |
| `location_type` | `null` | 位置类型，例如 `url`。 |
| `tags` | 端点标签。 | 位置标签。 |
| `status` | 端点状态对象，与 `/api/v2/endpoint_status/` 返回的一致。 | 此发现项的位置引用对象。 |

头部的 `source.locations_enabled` 可告知 `status` 采用哪种结构。
下面是一条 Locations 开启时的条目示例：

```json
{"id": 2, "uri": "ftp://localhost", "location_type": "url", "tags": [], "status": {"id": 1, "location_type": "url", "location_value": "ftp://localhost", "created": null, "updated": null, "relationship": "", "relationship_data": {}, "audit_time": null, "status": "Active", "location": 2, "finding": 2, "auditor": null}}
```

### 测试活动行

测试活动行与 `/api/v2/engagements/` 在以下字段上有所不同：

- `files` 是文件条目列表，而非 id 列表。
- `check_list_detail` 是该测试活动的检查清单；若测试活动没有检查清单则为 `null`。`/api/v2/engagements/` 中不含该字段。

`check_list` 保持与 `/api/v2/engagements/` 返回的一致。它是一个布尔标记，表示该测试活动是否使用检查清单。`check_list` 为 `true` 并不意味着检查清单确实存在；即使该标记为 `false`，也可能存在 `check_list_detail`。

拥有多个检查清单的测试活动只携带 id 最小的那一个。
检查清单包含以下键：

| 键 | 内容 |
|-----|---------------|
| `id` | 检查清单 id。 |
| `session_management`, `encryption_crypto`, `configuration_management`, `authentication`, `authorization_and_access_control`, `data_input_sanitization_validation`, `sensitive_data`, `other` | 各项检查的文本，例如 `Pass`、`Fail` 或 `N/A`。 |
| `session_issues`, `crypto_issues`, `config_issues`, `auth_issues`, `author_issues`, `data_issues`, `sensitive_issues`, `other_issues` | 对每一项检查，按 id 顺序列出其关联发现项的 id。某个发现项 id 可能指向另一个产品中的发现项。 |

一条 `check_list_detail` 示例：

```json
{"id": 1, "session_management": "Pass", "encryption_crypto": "Fail", "configuration_management": "N/A", "authentication": "Pass", "authorization_and_access_control": "Fail", "data_input_sanitization_validation": "N/A", "sensitive_data": "Pass", "other": "Fail", "session_issues": [2, 3], "crypto_issues": [], "config_issues": [], "auth_issues": [], "author_issues": [], "data_issues": [], "sensitive_issues": [], "other_issues": [3]}
```

### 威胁模型

每条 `engagement` 行始终包含 `threat_model_file`。当测试活动没有威胁模型文件时为 `null`；否则为一个包含 `filename`、`size`、`content_type` 和 `data_base64` 的对象。它遵循[文件](#files)中的规则，包括 `max_file_bytes` 和 `line_cap` 错误。测试活动的布尔字段 `threat_model` 保持原值不变。
只有当文件位于媒体根目录内时，服务器才会读取它。位于媒体根目录之外的文件，其 `size` 和 `data_base64` 为 `null`，并带有 `"error": "missing"`。
威胁模型在 `files` 和 `files_over_cap` 中按一个文件计入。`tmodel_path` 仍保留在该行中。

### 配置权限

`reference.users` 中的每个用户都包含 `configuration_permissions`，这是一个排序后的 `app_label.codename` 字符串列表，列出该用户及其所属用户组的配置权限，每项只出现一次。
`reference.configuration_permissions` 是实例所有配置权限的排序列表，格式相同。这两个键始终存在。

### 外部问题行

当 `external_issues=true` 时，导出会携带产品的 GitHub 项目、GitHub 问题关联以及 SonarQube 问题。整个过程不会调用 GitHub 或 SonarQube：导出只读取 DefectDojo 中保存的记录。

- `header` 行包含 `github_projects`：由 `{"id", "git_project", "git_conf", "git_push_notes"}` 组成的列表。`git_conf` 是 GitHub 配置的 id，或为 `null`。
- `finding` 行包含 `github_issue`：`null`，或 `{"issue_id", "issue_url"}`。
- `finding` 行包含 `sonarqube_issue`：`null`，或 `{"key", "status", "type", "transitions"}`。`transitions` 是按 id 排序的 `{"created", "finding_status", "sonarqube_status", "transitions"}` 列表。不带该参数时，`sonarqube_issue` 与之前一样是问题的整数 id。
- 清单的 `reference` 包含 `github_configurations`：`{"id", "configuration_name"}` 的列表。

GitHub API 密钥绝不会随导出传输。

### Jira 行

当 `jira=true` 时，导出会携带产品的 Jira 项目和 Jira 问题关联。整个过程不会调用 Jira：导出只读取 DefectDojo 中保存的记录。

- `header` 行包含 `jira_projects`：按 id 排序的产品项目列表。产品没有项目时为空列表。属于某个测试活动的项目不在此列表中，而位于对应的测试活动行中。
- `engagement` 行包含 `jira_project`（该测试活动的所属项目）和 `jira_issue`（该测试活动的 Epic 问题）。没有时各为 `null`。
- `finding` 行包含 `jira_issue`，即该发现项关联的问题，或为 `null`。
- 无论是否指定该参数，发现项行上的 `finding_groups` 条目始终包含其 `jira_issue`。
- 清单的 `reference` 包含 `jira_instances`：按 id 排序的 Jira 实例列表。

Jira 实例包含该实例除 `password` 外的所有字段。密码绝不会随导出传输。
Jira 项目包含该项目除 `archived_at` 和 `archive_batch` 外的所有字段。`jira_instance`、`product` 和 `engagement` 均为 id。
Jira 问题包含 `id`、`jira_id`、`jira_key`、`jira_creation`、`jira_change`、`jira_project`、`finding`、`engagement` 和 `finding_group`。最后四个为 id，且 `finding`、`engagement`、`finding_group` 中只会设置其中一个。

一条发现项行中的 `jira_issue` 示例：

```json
{"id": 7, "jira_id": "10042", "jira_key": "SEC-12", "jira_creation": "2026-11-01T09:00:00Z", "jira_change": null, "jira_project": 3, "finding": 120, "engagement": null, "finding_group": null}
```

### 风险接受行

风险接受行与 `/api/v2/risk_acceptance/` 在以下字段上有所不同：

- `engagement` 是包含该风险接受的某个测试活动的 id；若没有测试活动包含它则为 `null`。一个风险接受可以关联多个测试活动，测试活动行会通过其 `risk_acceptance` id 列出所有关联。
- `notes` 为嵌套内容，而非 id 列表。
- `proof` 取代 `path`。它包含 `filename`、`size`、`content_type` 和 `data_base64`；没有证明文件时为 `null`。证明文件的大小上限和缺失文件规则与文件条目相同。它是该行中唯一的文件。

### 产品附加行

当 `product_extras=true` 时，数据流会发送产品的跟踪文件、基准结果和已作答问卷。
它还会发送产品的端点。参见[产品端点行](#product-endpoint-lines)。
这些行位于风险接受行之后、导入历史之前。
没有这些内容的产品不会产生此类行。

`tracking_file` 行的 `data` 包含以下键：

| 键 | 内容 |
|-----|---------------|
| `id` | 跟踪文件 id。 |
| `name`, `path`, `folder`, `artifact` | 跟踪文件的各项值，每一项都可以为 `null`。 |
| `review_status` | 审核状态的名称。审核状态没有名称时为 `null`。 |
| `tags` | 标签名称列表。 |
| `created` | 创建时间，采用 ISO 8601 格式。 |

`benchmark` 行保存某个基准类型针对该产品的数据。
对于该产品有汇总或结果的每个基准类型，数据流各发送一行。
各行按类型 id 排序。
`benchmark` 行的 `data` 包含以下键：

| 键 | 内容 |
|-----|---------------|
| `benchmark_type` | `reference.benchmark_types` 中某条目的 id。 |
| `desired_level` | 汇总的目标等级，例如 `Level 2`。产品没有该类型的汇总时为 `null`。 |
| `publish` | 产品是否公开该类型的得分。产品没有该类型的汇总时为 `null`。 |
| `controls` | 产品在该类型下的结果，按 `control` 排序。产品有汇总但没有结果时，该列表为空。 |

控制项的格式为 `{control, pass_fail, enabled, notes}`。
`control` 是 `reference.benchmark_types` 中某项要求的 id。
`pass_fail` 表示产品是否满足该要求，`enabled` 表示该要求是否适用于该产品。
`notes` 为嵌套内容，与测试活动行中相同。
该行不包含汇总的得分或当前等级。

`answered_survey` 行的 `data` 包含 `reference.open_survey_responses` 中某条目的各个键。
参见[问卷与基准](#questionnaires-and-benchmarks)。
`engagement` 是产品中某个测试活动的 id。数据流不会发送没有关联测试活动的已作答问卷，
那些问卷位于 `reference.open_survey_responses` 中。

各类行示例（已精简）：

```text
{"type": "tracking_file", "data": {"id": 4, "name": "app.war", "path": "/srv/app.war", "folder": "/srv", "artifact": null, "review_status": "Reviewed", "tags": ["alpha"], "created": "2025-03-04T05:06:07.123456Z"}}
{"type": "benchmark", "data": {"benchmark_type": 1, "desired_level": "Level 2", "publish": true, "controls": [{"control": 17, "pass_fail": true, "enabled": true, "notes": []}]}}
{"type": "answered_survey", "data": {"id": 9, "engagement": 3, "survey": 2, "assignee": 1, "responder": null, "completed": true, "answered_on": "2026-11-03", "answers": [{"question": 5, "type": "text", "text": "A web shop"}]}}
```

### 产品端点行

当 `product_extras=true` 时，数据流为产品的每个端点发送一行 `product_endpoint`。
若开启 Locations，则为产品引用的每个位置发送一行。
这些行位于 `answered_survey` 行之后，按 id 排序。
没有端点的产品不会产生此类行。

发现项行只携带其所属发现项的端点。
`product_endpoint` 行还涵盖没有被任何发现项使用的端点。
一行中的 `uri` 与发现项行中对应端点条目的 `uri` 相同，可用它来匹配两者。

`product_endpoint` 行的 `data` 包含以下键：

| 键 | Locations 关闭 | Locations 开启 |
|-----|---------------|--------------|
| `id` | 端点 id。 | 位置 id。 |
| `uri` | 以 URI 表示的端点。 | 位置的值。 |
| `location_type` | `null` | 位置类型，例如 `url`。 |
| `tags` | 端点标签。 | 位置标签。 |
| `status` | `null` | 该位置在此产品中的状态：`Active` 或 `Mitigated`。 |
| `relationship` | `null` | 该位置与此产品的关系：`owned_by`、`used_by` 或空字符串。 |
| `relationship_data` | `null` | 该关系的附加数据，为对象。 |
| `meta` | 端点的元数据。 | 该位置针对此产品的元数据。 |
| `location_meta` | 空列表。 | 未被任何产品拥有的位置元数据。 |

`meta` 和 `location_meta` 中的每一项均为 `{name, value}`，各项按 id 排序。
被多个产品引用的位置会在每个产品的导出中各占一行。
各行携带各自的 `status`、`relationship`、`relationship_data` 和 `meta`。
两行的 `location_meta` 相同。

一条 Locations 关闭时的行示例：

```json
{"type": "product_endpoint", "data": {"id": 2, "uri": "ftp://localhost", "location_type": null, "tags": [], "status": null, "relationship": null, "relationship_data": null, "meta": [{"name": "owner", "value": "team-a"}], "location_meta": []}}
```

一条 Locations 开启时的行示例：

```json
{"type": "product_endpoint", "data": {"id": 2, "uri": "ftp://localhost", "location_type": "url", "tags": [], "status": "Active", "relationship": "owned_by", "relationship_data": {}, "meta": [{"name": "owner", "value": "team-a"}], "location_meta": [{"name": "zone", "value": "dmz"}]}}
```

### 导入历史行

当 `import_history=true` 时，数据流会在风险接受行之后发送产品的导入历史。
一次导入是指对某个测试执行一次导入或重新导入。
每次导入各有一条 `test_import` 行，其后紧跟对应的 `test_import_actions` 行，然后是下一次导入。
没有操作的导入不会有 `test_import_actions` 行。

`test_import` 行的 `data` 包含以下键：

| 键 | 内容 |
|-----|---------------|
| `id` | 导入 id。 |
| `test` | 测试的 id。 |
| `type` | `import` 或 `reimport`。 |
| `version`, `build_id`, `commit_hash`, `branch_tag` | 导入时设置的值，每一项都可以为 `null` 或空。 |
| `import_settings` | 实例保存的导入设置，可以为 `null`。 |
| `created`, `modified` | 导入的时间，采用 ISO 8601 格式。 |

`test_import_actions` 行的 `data` 包含键 `test_import`（导入 id）和 `actions`。
`actions` 是按操作 id 排序的 `[finding, action, created, modified]` 列表。
`finding` 是发现项 id。
`action` 为单个字母：`N` 表示导入创建的发现项，`C` 表示导入关闭的发现项，`R` 表示导入重新激活的发现项，`U` 表示导入未做改动的发现项。
该值可以为 `null`。`created` 和 `modified` 是操作的时间。
一行最多包含 10000 条操作；操作更多的导入会占用多行。

一次导入及其操作放在一行的示例：

```text
{"type": "test_import", "data": {"id": 6829, "test": 90, "type": "reimport", "version": "1.2", "build_id": "b7", "commit_hash": "abc123", "branch_tag": "main", "import_settings": {"close_old_findings": true}, "created": "2025-03-04T05:06:07.123456Z", "modified": "2025-03-05T06:07:08.654321Z"}}
{"type": "test_import_actions", "data": {"test_import": 6829, "actions": [[232, "N", "2025-03-04T05:06:07.130000Z", "2025-03-04T05:06:07.130000Z"], [233, "C", "2025-03-04T05:06:07.140000Z", "2025-03-04T05:06:07.140000Z"]]}}
```

### 审计历史行

当 `audit_history=true` 时，数据流会在导入历史之后发送产品的审计历史。
DefectDojo 将这部分历史保存在两处：`audit_event` 行保存 DefectDojo 当前记录的历史。
`legacy_audit_entry` 行保存旧版审计日志中的条目。DefectDojo 已不再写入该旧日志，但旧条目仍会保留。

历史涵盖产品及其测试活动、测试、发现项、发现项分组和风险接受。
当产品的某个测试活动持有某风险接受，或该风险接受接受了产品的某个发现项时，该风险接受属于该产品。
数据流不会发送已删除对象的历史，因为该对象已不再属于产品。
也不会发送其他模型的历史，例如用户、端点和标签。

`audit_event` 行的 `data` 包含以下键：

| 键 | 内容 |
|-----|---------------|
| `model` | 对象的模型：`dojo.product`、`dojo.engagement`、`dojo.test`、`dojo.finding`、`dojo.finding_group` 或 `dojo.risk_acceptance`。 |
| `pgh_id` | 事件 id。 |
| `pgh_created_at` | 事件时间，采用 ISO 8601 格式。 |
| `pgh_label` | 发生的动作：`insert`、`update`、`delete` 或 `initial_backfill`。 |
| `pgh_obj_id` | 对象的 id。 |
| `data` | 事件发生后的对象。它按列名包含该对象的每一列。指向其他对象的列保存其 id，且列名以 `_id` 结尾，例如 `test_id`。日期列采用 ISO 8601 格式，文件列保存文件名。其中绝不含 `pgh_` 键。 |
| `context` | DefectDojo 记录的引发该变更的请求或任务信息：`id`、`created_at`、`updated_at` 和 `metadata`。`metadata` 为对象，例如包含 `user`、`url` 和 `remote_addr`。变更没有上下文时为 `null`。 |

事件按模型排序，顺序与上表 `model` 列表一致。同一模型内按对象排序，顺序为 `pgh_obj_id`。
同一对象的事件按 `pgh_id` 排序。

`legacy_audit_entry` 行的 `data` 按字段名包含该条目的所有字段。这些字段为：

| 键 | 内容 |
|-----|---------------|
| `id` | 条目 id。 |
| `content_type` | 对象的模型，格式为 `app_label.model`，例如 `dojo.finding`。其取值与 `audit_event` 行中的 `model` 相同。 |
| `object_pk`, `object_id` | 对象的 id。`object_pk` 为文本，`object_id` 为数字。 |
| `object_repr` | 写入条目时用于指代该对象的文本。 |
| `action` | `0` 表示创建，`1` 表示更新，`2` 表示删除，`3` 表示访问。 |
| `changes`, `changes_text` | 旧版日志所保存的变更内容。 |
| `serialized_data` | 对象的一份副本，可以为 `null`。 |
| `actor_id`, `actor_email` | 执行该变更的用户，可以为 `null`。 |
| `cid`, `remote_addr`, `remote_port` | 请求的关联 id 与地址，可以为 `null`。 |
| `timestamp` | 条目的时间，采用 ISO 8601 格式。 |
| `additional_data` | 条目的附加数据，可以为 `null`。 |

数据流发送上述六个模型中 `object_id` 为产品对象 id 的条目，按条目 id 排序。
`changes` 中的 id 保持旧版日志写入时的原值。

一条 `audit_event` 行示例（发现项的 `data` 已精简）：

```text
{"type": "audit_event", "data": {"model": "dojo.finding", "pgh_id": 4120, "pgh_created_at": "2025-03-04T05:06:07.123456Z", "pgh_label": "update", "pgh_obj_id": 232, "data": {"id": 232, "title": "Edited", "test_id": 90, ...}, "context": {"id": "5f0d8d6e-8f0e-4a6f-8a53-0c1b6a5b7d11", "created_at": "2025-03-04T05:06:07.100000Z", "updated_at": "2025-03-04T05:06:07.100000Z", "metadata": {"user": 1, "url": "/finding/232/edit", "remote_addr": "192.0.2.10"}}}}
```

### 文件

测试活动行、测试行和发现项行在 `files` 中携带各自的文件。每个文件条目包含以下键：

| 键 | 内容 |
|-----|---------------|
| `id` | 文件 id。 |
| `title` | 文件标题。 |
| `filename` | 存储的文件名（含扩展名）。 |
| `size` | 文件大小，单位为字节。 |
| `content_type` | 内容类型，由文件名推断。文件名没有已知扩展名时为 `null`。 |
| `data_base64` | base64 编码的文件内容。 |
| `error` | 仅当条目因服务端原因没有内容时出现：`missing` 或 `line_cap`。 |

有两个上限决定哪些文件携带其内容：

- **文件大小上限 `max_file_bytes`。** 大小不超过该值的文件会携带其内容。更大的文件保留其 `size`，而 `data_base64` 为 `null`，条目中没有 `error`，导出中也没有该文件的下载链接。默认值为 10 MiB，最大值为 104857600（100 MiB），更大的值会返回 400。
- **行上限。** 同一行的所有文件合计最多携带 48 MiB（50331648 字节）的 base64 文本。服务器按 id 顺序依次添加文件。超过该上限的文件保留其 `size` 和 `content_type`，其 `data_base64` 为 `null`，并且条目带有 `"error": "line_cap"`。其后更小的文件只要仍有余量，仍会携带内容。超过 `max_file_bytes` 的文件没有内容，因此不占用行上限。

base64 文本比原文件大三分之一，因此行上限约可容纳 36 MiB 的文件。无论 `max_file_bytes` 设为多少，更大的文件都不会携带内容。
要携带更大的文件，请调高 `max_file_bytes`。例如，`?max_file_bytes=33554432` 可在行上限允许的范围内携带最大 32 MiB 的文件。
一行最多约需 170 MiB 的服务器内存。
服务器写入某行时，其内存占用峰值约为文件大小的 4.7 倍。
服务器无法读取的文件，其 `size` 和 `data_base64` 为 `null`，并带有 `"error": "missing"`。
这包括存储中已丢失的文件、服务器无法编码的文件名以及任何其他存储错误。
该错误可能来自大小读取，也可能来自内容读取。导出会继续处理下一个文件。
服务器会记录一条包含文件 id 和错误类别的警告日志。

## 计数

清单为每个产品给出 `counts`。数据流在 `end` 行给出 `counts`，顺序如下：

| 键 | 清单 | 数据流（`end.counts`） |
|-----|----------|-----------------------|
| `engagements` | 产品中的测试活动数。 | 测试活动行数。 |
| `tests` | 产品中的测试数。 | 测试行数。 |
| `findings` | 产品中的发现项数。 | 发现项行数。 |
| `endpoints` | 产品中的端点数；开启 Locations 时为产品中的位置数。 | 发现项行中的端点条目数。同一端点出现在三个发现项中即计三次。 |
| `notes` | 测试活动、测试、发现项和风险接受上的备注数，每个所属对象计一次。一条备注出现在两个发现项上即计两次。 | 同上，按行统计。 |
| `files` | 测试活动、测试和发现项上的文件条目数，以及测试活动的威胁模型。风险接受的证明文件不计入。 | 同上，按行统计。 |
| `files_over_cap` | 超过 `max_file_bytes` 的文件条目数。缺失文件和带有 `"error": "line_cap"` 的文件不计入。`file_counts=false` 时为 `null`。 | 同上，按行统计。 |
| `risk_acceptances` | 产品某个测试活动持有的、或接受了产品发现项的风险接受数。 | 风险接受行数。 |
| `finding_groups` | 产品中的发现项分组数。 | 发现项行中不同发现项分组的数量。 |
| `jira_projects` | 产品及其测试活动的 Jira 项目数。仅当 `jira=true` 时出现。 | 头部及测试活动行中的项目数。仅当 `jira=true` 时出现。 |
| `jira_issues` | 产品的发现项、发现项分组和测试活动的 Jira 问题数。仅当 `jira=true` 时出现。 | 发现项行和测试活动行中的问题数，以及产品发现项分组的问题数。仅当 `jira=true` 时出现。 |
| `github_projects` | 产品的 GitHub 项目数。仅当 `external_issues=true` 时出现。 | 头部中的项目数。仅当 `external_issues=true` 时出现。 |
| `github_issues` | 产品发现项的 GitHub 问题数。仅当 `external_issues=true` 时出现。 | 发现项行中的 `github_issue` 值数。仅当 `external_issues=true` 时出现。 |
| `sonarqube_issues` | 产品有关联 SonarQube 问题的发现项数。仅当 `external_issues=true` 时出现。 | 发现项行中的 `sonarqube_issue` 对象数。仅当 `external_issues=true` 时出现。 |
| `tracking_files` | 产品的跟踪文件数。仅当 `product_extras=true` 时出现。 | `tracking_file` 行数。仅当 `product_extras=true` 时出现。 |
| `benchmarks` | 对产品有汇总或结果的基准类型数。仅当 `product_extras=true` 时出现。 | `benchmark` 行数。仅当 `product_extras=true` 时出现。 |
| `answered_surveys` | 产品中测试活动的已作答问卷数。仅当 `product_extras=true` 时出现。 | `answered_survey` 行数。仅当 `product_extras=true` 时出现。 |
| `product_endpoints` | 无此键。`endpoints` 保存相同数值。 | `product_endpoint` 行数。仅当 `product_extras=true` 时出现。 |
| `test_imports` | 产品中测试的导入与重新导入次数。仅当 `import_history=true` 时出现。 | `test_import` 行数。仅当 `import_history=true` 时出现。 |
| `test_import_actions` | 这些导入的操作数。仅当 `import_history=true` 时出现。 | `test_import_actions` 行中的操作数。仅当 `import_history=true` 时出现。 |
| `audit_events` | 审计历史所涵盖对象的事件数。仅当 `audit_history=true` 时出现。 | `audit_event` 行数。仅当 `audit_history=true` 时出现。 |
| `legacy_audit_entries` | 这些对象的旧版审计日志条目数。仅当 `audit_history=true` 时出现。 | `legacy_audit_entry` 行数。仅当 `audit_history=true` 时出现。 |

除 `endpoints` 和 `finding_groups` 外，两侧在每个键上均一致。
不含发现项的发现项分组会计入清单，但不计入数据流。
`notes` 计数不包含基准结果上的备注。

一条 `end` 行示例：

```json
{"type": "end", "counts": {"engagements": 5, "tests": 10, "findings": 15, "endpoints": 1, "notes": 3, "files": 0, "files_over_cap": 0, "risk_acceptances": 0, "finding_groups": 0}}
```

## 不会随导出传输的内容

- JIRA 凭据。当 `jira=true` 时，实例、项目和问题关联会随导出传输，但实例密码不会。不带该参数时，除发现项分组条目的 `jira_issue` 外，其他内容均不传输。
- GitHub API 密钥。当 `external_issues=true` 时，GitHub 配置、项目和问题关联以及 SonarQube 问题会随导出传输，但 API 密钥不会。
- 产品成员与产品用户组。
- CI/CD 基础设施。其 id 仍保留在测试活动行中：`cicd_scm_server`、`cicd_build_server` 和 `cicd_orchestration_engine`。
- 语言与技术栈。
- [审计历史行](#audit-history-lines)未提及的所有模型的审计历史，以及已不属于产品的任何对象的审计历史。
- 用户密码和密码哈希。用户条目中没有 `password` 字段。
- 其他密钥与实例设置：SSO 凭据和 JIRA 凭据、通知设置与 API 密钥。公告、登录横幅和去重规则位于清单中。

`duplicate_finding` id 可能指向另一个产品中的发现项，该 id 在此产品的导出中会成为悬空引用。
风险接受行中的 `accepted_findings` id 也可能以同样的方式指向另一个产品中的发现项。
