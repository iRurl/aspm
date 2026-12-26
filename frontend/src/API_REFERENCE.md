# BuQue（补阙）Vue 重构版 API 与工具函数参考

> 本文档覆盖由 15 个原始编译 chunk 重写而来的全部 API 封装与通用工具模块。
> 所有接口路径均已通过脚本与原 chunk 中的 HTTP 方法、URL 逐一比对一致。

## 一、通用约定（写页面前必读）

1. **统一从 `http.js` 走 axios 实例**：baseURL 为 `/api/v1`，本文所有 URL 均为去掉 `/api/v1` 后的相对路径（以 `/` 开头）。
2. **返回值已解包**：`src/api/http.js` 的响应拦截器执行 `return response.data`，因此本文所有 API 函数返回的 Promise **直接 resolve 后端 JSON 响应体**：
   - 原代码里的 `const { data } = await apiFn()` 在新工程里要改成 `const data = await apiFn()`。
   - 分页接口返回 Spring Page 结构：`{ content: Array, totalElements: number, totalPages?, size?, number? }`（下文简称 **分页对象**）。原代码 `res.content` 对应新代码里的 `res.content`（只是不要再包一层 `data`）。
3. **错误处理**：Promise reject 的是 `Error` 实例，附加属性 `err.message`（字符串提示）、`err.status`（HTTP 状态码）、`err.data`（后端原始错误体）。
4. **认证**：`http.js` 自动读取 `localStorage.getItem('vuln.token')` 并附加 `Authorization: Bearer <token>`，业务代码无需处理。
5. **分页参数**：后端 `page` 从 **0** 开始计数，`size` 为每页条数。带默认值的签名（如 `page = 0, size = 20`）可不传后几个参数。
6. **文件上传**：统一使用 `FormData`（字段名见各函数说明）。调用方直接传 `File` 对象即可；模块中未手动写死 `Content-Type`（交给浏览器/axios 自动生成带 boundary 的 multipart 头）。后端导入类接口通常返回 `{ success: number, ... }` 统计对象。
7. **文件下载**：
   - 除 `downloadSonarScanner()` 外，所有 `downloadXxx` / 模板下载函数都会**自动创建临时 `<a>` 标签触发浏览器下载**，Promise resolve 值为 `undefined`。
   - `http.js` 解包后 `responseType: 'blob'` 请求 resolve 的就是 **Blob 本体**，不再是 `{ data: Blob, headers }`。如需读取响应头，请注意当前 `http.js` 未暴露 headers。
8. **模块与源 chunk 对照表**：

| 新模块 | 原始 chunk | 说明 |
| --- | --- | --- |
| `src/api/ai.js` | `ai-B6q2Hmuo.js` | AI 状态、配置、解读、建议采纳、监管提取、提示词 CRUD |
| `src/api/asset.js` | `asset-DwkC4Btk.js` | 项目、应用系统、系统模块、版本、仓库、资产 Excel 导入/模板 |
| `src/api/baseline.js` | `baseline-ByguljEd.js` | 漏洞基线与基线明细 |
| `src/api/campaign.js` | `campaign-D38_08hq.js` | 漏洞专项 |
| `src/api/discovery.js` | `discovery-CgsMNoxV.js` | 扫描任务、工具类型/实例、Scanner 集成、清洗规则、同步拉取/对比 |
| `src/api/regulatory.js` | `regulatory-Cog4N554.js` | 监管漏洞、命中关联、导入/模板 |
| `src/api/report.js` | `report-CNv1DGUe.js` | 报告列表、导出与下载（含文件名时间戳处理） |
| `src/api/tag.js` | `tagStyle-BzZNstWU.js`（接口部分） | 漏洞标签 CRUD（同时在 `api/vuln.js` 中重导出） |
| `src/api/vuln.js` | `vuln-DuWFLP0J.js`（另含 `tag.js` 重导出） | 漏洞 CRUD、处置、日志、VPT 评分/情报源、批量发起工单 |
| `src/api/whitelist.js` | `whitelist-BSX8d1r3.js` | 漏洞白名单与证明材料附件 |
| `src/api/workOrder.js` | `workOrder-m7qdKTe_.js` | 处置工单流转、审批、挂起恢复、附件与整改清单下载 |
| `src/utils/severity.js` | `severity-BP4wtRit.js` | 严重级别选项、中文标签、Tag 颜色类型、排序权重 |
| `src/utils/tagStyle.js` | `tagStyle-BzZNstWU.js`（样式函数部分） | 标签背景/文字颜色内联样式 |
| `src/utils/dataScope.js` | `dataScope-XSc5J6q3.js` | 数据范围匹配判断（纯函数，非标签/选项） |
| `src/utils/aiFeature.js` | `useAiFeature-Dg8Ge4SG.js` | AI 功能开关 composable（使用 Vue `ref`） |
| `src/utils/org.js` | `org-B_7WNnfb.js` | 组织树构建、子树 ID 集合、组织范围与树过滤（纯函数，无 HTTP 接口） |
| `src/utils/download.js` | 从多个 chunk 抽取的公共下载逻辑 | Blob 保存、Excel 模板下载、时间戳格式化 |

---

## 二、API 模块

### 1. `src/api/ai.js`

导出常量：`AI_REQUEST_TIMEOUT = 120000`（AI 长任务超时毫秒数）。

| 导出函数签名 | HTTP 方法与 URL（前缀 `/api/v1`） | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchAiStatus()` | GET `/ai/status` | 状态对象 `{ enabled: boolean, ready?, ... }` |
| `fetchAiConfig()` | GET `/ai/config` | 配置对象 `{ enabled, baseUrl, model, ... }` |
| `updateAiConfig(payload)` | PUT `/ai/config` | 最新配置对象（含 `enabled`、`ready` 等） |
| `testAiConfig(payload)` | POST `/ai/config/test`（timeout 45s） | 测试结果 `{ ok: boolean, latencyMs?: number, message?: string }` |
| `fetchVulnerabilityInterpretation(vulnId)` | GET `/ai/vulnerabilities/{vulnId}/interpret` | 已有解读对象，未生成时可能为 null/空 |
| `generateVulnerabilityInterpretation(vulnId)` | POST `/ai/vulnerabilities/{vulnId}/interpret`，body `{}`（timeout 120s） | 新生成的解读对象 |
| `acceptAiSuggestion(suggestionId, payload)` | POST `/ai/suggestions/{suggestionId}/accept`（timeout 120s） | 采纳结果对象（如 `{ applyRemediation, applyDescription, ... }` 的处理结果） |
| `extractRegulatoryWithAi(file?, text?)` | POST `/ai/regulatory/extract`，FormData 字段 `file`（有值才传）和 `text`（非空 trim 后传），timeout 120s | 提取结果对象，含 `result` 字段（调用方使用 `res.result`） |
| `fetchAiPrompts()` | GET `/ai/prompts` | `{ items: Array, purposes: Array, sourceTypes: Array }` |
| `createAiPrompt(payload)` | POST `/ai/prompts`（body 如 `{ purposeCode, sourceTypeId, systemPrompt, userTemplate }`） | 提示词对象 |
| `updateAiPrompt(purposeCode, payload, sourceTypeId?)` | PUT `/ai/prompts/{purposeCode}`，`sourceTypeId != null` 时带 query `?sourceTypeId=...` | 提示词列表/提示词数据（与原 `res.data` 结构一致，供 `K(...)` 刷新列表） |
| `resetAiPrompt(purposeCode, sourceTypeId?)` | POST `/ai/prompts/{purposeCode}/reset`（无 body，query 规则同上） | 重置后的提示词列表数据（同上） |
| `deleteAiPrompt(purposeCode, sourceTypeId?)` | DELETE `/ai/prompts/{purposeCode}`（query 带 `sourceTypeId`，`null/undefined` 时不传） | 删除后的提示词列表数据（同上） |

### 2. `src/api/asset.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchProjects()` | GET `/assets/projects` | 项目对象数组 |
| `createProject(payload)` | POST `/assets/projects` | 项目对象 |
| `updateProject(id, payload)` | PUT `/assets/projects/{id}` | 项目对象 |
| `fetchAppSystems()` | GET `/assets/app-systems` | 应用系统数组 |
| `createAppSystem(payload)` | POST `/assets/app-systems` | 应用系统对象 |
| `updateAppSystem(id, payload)` | PUT `/assets/app-systems/{id}` | 应用系统对象 |
| `fetchAppSubsystems()` | GET `/assets/app-subsystems` | 系统模块数组 |
| `fetchSourceTypes()` | GET `/source-types` | **`{ coreFields: Array, fields: Array, ... }` 对象（不是纯数组）** |
| `createAppSubsystem(payload)` | POST `/assets/app-subsystems` | 系统模块对象 |
| `updateAppSubsystem(id, payload)` | PUT `/assets/app-subsystems/{id}` | 系统模块对象 |
| `fetchAppSystemVersions(systemId)` | GET `/assets/app-systems/{systemId}/versions` | 版本数组（元素含 `id`、`latest` 等） |
| `createAppSystemVersion(systemId, payload)` | POST `/assets/app-systems/{systemId}/versions` | 后端返回的版本/保存结果 |
| `updateAppSystemVersion(systemId, versionId, payload)` | PUT `/assets/app-systems/{systemId}/versions/{versionId}` | 后端返回的版本/保存结果 |
| `deleteAppSystemVersion(systemId, versionId)` | DELETE `/assets/app-systems/{systemId}/versions/{versionId}` | 删除结果（页面通常忽略直接刷新列表） |
| `setLatestAppSystemVersion(systemId, versionId)` | POST `/assets/app-systems/{systemId}/versions/{versionId}/set-latest`（无 body） | 设置结果 |
| `fetchAppSubsystemVersions(subsystemId)` | GET `/assets/app-subsystems/{subsystemId}/versions` | 版本数组（含 `id`、`latest` 等） |
| `createAppSubsystemVersion(subsystemId, payload)` | POST `/assets/app-subsystems/{subsystemId}/versions` | 版本/保存结果 |
| `updateAppSubsystemVersion(subsystemId, versionId, payload)` | PUT `/assets/app-subsystems/{subsystemId}/versions/{versionId}` | 版本/保存结果 |
| `deleteAppSubsystemVersion(subsystemId, versionId)` | DELETE `/assets/app-subsystems/{subsystemId}/versions/{versionId}` | 删除结果 |
| `setLatestAppSubsystemVersion(subsystemId, versionId)` | POST `/assets/app-subsystems/{subsystemId}/versions/{versionId}/set-latest`（无 body） | 设置结果 |
| `fetchAppSystemRepos(systemId)` | GET `/assets/app-systems/{systemId}/repos` | 仓库数组 |
| `createAppSystemRepo(systemId, payload)` | POST `/assets/app-systems/{systemId}/repos` | 仓库/保存结果 |
| `updateAppSystemRepo(systemId, repoId, payload)` | PUT `/assets/app-systems/{systemId}/repos/{repoId}` | 仓库/保存结果 |
| `deleteAppSystemRepo(systemId, repoId)` | DELETE `/assets/app-systems/{systemId}/repos/{repoId}` | 删除结果 |
| `fetchAppSubsystemRepos(subsystemId)` | GET `/assets/app-subsystems/{subsystemId}/repos` | 仓库数组 |
| `createAppSubsystemRepo(subsystemId, payload)` | POST `/assets/app-subsystems/{subsystemId}/repos` | 仓库/保存结果 |
| `updateAppSubsystemRepo(subsystemId, repoId, payload)` | PUT `/assets/app-subsystems/{subsystemId}/repos/{repoId}` | 仓库/保存结果 |
| `deleteAppSubsystemRepo(subsystemId, repoId)` | DELETE `/assets/app-subsystems/{subsystemId}/repos/{repoId}` | 删除结果 |
| `fetchRepos(params)` | GET `/assets/repos`（query 透传 `params`，如 `{ keyword, scopeType, repoType }`） | **仓库数组（非分页对象）** |
| `downloadRepoImportTemplate()` | GET `/assets/repos/import-template`（blob） | 触发下载 `仓库地址导入模板.xlsx`，resolve `undefined` |
| `importRepos(file)` | POST `/assets/repos/import`，FormData `file` | 导入结果 `{ success: number, ... }` |
| `downloadProjectImportTemplate()` | GET `/assets/projects/import-template`（blob） | 触发下载 `项目资产导入模板.xlsx`，resolve `undefined` |
| `importProjects(file)` | POST `/assets/projects/import`，FormData `file` | 导入结果 `{ success: number, ... }` |
| `downloadAppSystemImportTemplate()` | GET `/assets/app-systems/import-template`（blob） | 触发下载 `应用系统导入模板.xlsx`，resolve `undefined` |
| `importAppSystems(file)` | POST `/assets/app-systems/import`，FormData `file` | 导入结果 `{ success: number, ... }` |
| `downloadAppSubsystemImportTemplate()` | GET `/assets/app-subsystems/import-template`（blob） | 触发下载 `系统模块导入模板.xlsx`，resolve `undefined` |
| `importAppSubsystems(file)` | POST `/assets/app-subsystems/import`，FormData `file` | 导入结果 `{ success: number, ... }` |

### 3. `src/api/baseline.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchBaselines(params)` | GET `/vuln-baselines`（query 透传 `params`，常用 `{ page, size, keyword, status, scopeType, scopeId, sourceScanTaskId }`） | **分页对象** `{ content, totalElements, ... }` |
| `createBaseline(payload)` | POST `/vuln-baselines`（body 如 `{ name, scopeType, scopeId, description, ... }`） | 新建的基线对象（含 `id`） |
| `updateBaseline(id, payload)` | **PATCH** `/vuln-baselines/{id}` | 更新后的基线对象 |
| `deleteBaseline(id)` | DELETE `/vuln-baselines/{id}` | 删除结果（页面通常忽略） |
| `fetchBaselineItems(id, page = 0, size = 20)` | GET `/vuln-baselines/{id}/items`（query `{ page, size }`） | **分页对象** `{ content, totalElements, ... }` |
| `addBaselineItem(id, payload)` | POST `/vuln-baselines/{id}/items`（body 如 `{ vulnerabilityId, planFixAt?, planNote? }`） | 添加结果 |
| `addBaselineItemsBatch(id, payload)` | POST `/vuln-baselines/{id}/items/batch`（**注意 body 直接是 `payload` 对象**，如 `{ vulnerabilityIds, planFixAt, planNote }`） | 批量添加结果（调用方解构使用） |
| `removeBaselineItem(id, vulnerabilityId)` | DELETE `/vuln-baselines/{id}/items/{vulnerabilityId}`（路径末段是**漏洞 ID**，原调用传 `item.vulnerabilityId`） | 移除结果 |

### 4. `src/api/campaign.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchCampaigns(page = 0, size = 20)` | GET `/vuln-campaigns`（query `{ page, size }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchCampaignSummary()` | GET `/vuln-campaigns/summary` | 汇总统计对象 |
| `previewCampaign(payload)` | POST `/vuln-campaigns/preview` | 预览对象（含 `regWithoutHits` 及命中数量统计等） |
| `createCampaign(payload)` | POST `/vuln-campaigns` | 创建结果 `{ total: number, createdWorkOrders?: number, ... }` |
| `fetchCampaign(id)` | GET `/vuln-campaigns/{id}` | 专项详情对象（含 `items: Array`） |
| `closeCampaign(id)` | POST `/vuln-campaigns/{id}/close`（无 body） | 后端返回结果（页面忽略并刷新详情） |
| `addCampaignItems(id, vulnerabilityIds)` | POST `/vuln-campaigns/{id}/items`，body `{ vulnerabilityIds }`（参数直接传 ID 数组） | `{ added: number, ... }` |
| `removeCampaignItem(id, vulnerabilityId)` | DELETE `/vuln-campaigns/{id}/items/{vulnerabilityId}` | **最新专项详情对象（含 `items`）** |

### 5. `src/api/discovery.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchScanTasks(params)` | GET `/scan-tasks`（query 如 `{ page, size, keyword, status }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchScanTask(id)` | GET `/scan-tasks/{id}` | 扫描任务对象（含 `id`、`status` 等） |
| `createScanTaskDraft(payload)` | POST `/scan-tasks/draft` | 暂存任务对象（含 `id`） |
| `updateScanTask(id, payload)` | PUT `/scan-tasks/{id}` | 更新后的任务对象 |
| `rerunScanTask(id, payload?)` | POST `/scan-tasks/{id}/rerun`，body 为 `payload \|\| {}` | 后端返回结果 |
| `syncPullScanTask(id)` | POST `/scan-tasks/{id}/sync-pull`（无 body） | `{ inserted?: number, updated?: number, ... }` |
| `fetchScanTaskDetail(id)` | GET `/scan-tasks/{id}/detail` | 详情对象（含 `task`、`syncJobs` 等） |
| `batchDeleteScanTasks(ids)` | POST `/scan-tasks/batch-delete`，body `{ ids }` | `{ deleted: number }` |
| `compareScanTasks(base, target, view = 'both', options = {})` | GET `/scan-tasks/compare`（query `{ base, target, view, baseJob, targetJob }`，`options` 可传 `{ baseJob, targetJob }`） | 对比结果对象 |
| `fetchToolTypes()` | GET `/tool-types` | 工具类型数组 |
| `fetchToolInstances()` | GET `/tool-instances` | 工具实例数组 |
| `createToolInstance(payload)` | POST `/tool-instances` | 实例/保存结果 |
| `updateToolInstance(id, payload)` | PUT `/tool-instances/{id}` | 实例/保存结果 |
| `deleteToolInstance(id)` | DELETE `/tool-instances/{id}` | 删除/停用结果（原页面提示“已停用”） |
| `testToolInstanceConnection(id)` | POST `/tool-instances/{id}/test-connection`（无 body） | `{ demo?: boolean, message?: string, ... }` |
| `testRepoSync(payload)` | POST `/sync/test-repo`（body 如 `{ toolInstanceCode, taskConfig }`） | `{ message?: string, ... }` |
| `fetchToolInstanceCapabilities(id)` | GET `/tool-instances/{id}/capabilities` | 能力配置数组 |
| `fetchToolTypeCapabilities(toolTypeId)` | GET `/tool-types/{toolTypeId}/capabilities` | 能力配置数组 |
| `fetchSonarScannerInfo()` | GET `/integration/sonar-scanner` | 元信息对象 `{ version, notes, originalFileName, ... }`（未配置时可能为 null） |
| `uploadSonarScanner(file, meta?)` | POST `/integration/sonar-scanner`，FormData `file` 及非空的 `version`、`notes`（`meta = { version?, notes? }`），timeout 600s | 上传/保存结果对象 |
| `updateSonarScannerMeta(payload)` | PUT `/integration/sonar-scanner/meta`（body `{ version, notes }`） | 保存结果对象 |
| `deleteSonarScanner()` | DELETE `/integration/sonar-scanner` | 删除结果 |
| `downloadSonarScanner()` | GET `/integration/sonar-scanner/download`（blob，timeout 600s） | **仅返回 `Blob`，不自动下载**。调用方示例：`const blob = await downloadSonarScanner(); saveBlob(blob, info.originalFileName || 'sonar-scanner.zip')`（`saveBlob` 来自 `utils/download.js`） |
| `fetchCleansingProfiles()` | GET `/cleansing-profiles` | 清洗规则集数组 |
| `fetchCleansingProfile(id)` | GET `/cleansing-profiles/{id}` | 清洗规则集详情对象 |
| `fetchCleansingProfileMeta()` | GET `/cleansing-profiles/meta` | `{ targetFields, transforms, sourceHints, sonarSourceHints?, ... }` |
| `createCleansingProfile(payload)` | POST `/cleansing-profiles`（body 如 `{ code, name, description, rules }`） | 新建的规则集对象 |
| `updateCleansingProfile(id, payload)` | PUT `/cleansing-profiles/{id}` | 更新后的规则集对象 |
| `deleteCleansingProfile(id)` | DELETE `/cleansing-profiles/{id}` | 删除结果 |
| `previewSync(payload, limit = 10)` | POST `/sync/preview`（body 为 `payload` 如 `{ toolInstanceCode, taskName }`，query `{ limit }`） | `{ samples: Array<{ mapped, ... }>, previewCount, totalPulled, ... }` |
| `pullSync(payload)` | POST `/sync/pull` | `{ asyncAccepted?: boolean, ... }` |
| `uploadDependencyTrackBom(file, options = {})` | POST `/sync/dependency-track/bom`（timeout 180s）。FormData 必含 `file`、`toolInstanceCode`；可选非空 `taskName`；`!= null` 转字符串的 `defaultProjectAssetId`、`defaultAppSystemId`、`defaultAppSubsystemId`、`defaultAppSystemVersionId`、`defaultAppSubsystemVersionId`、`scanTaskId` | 导入结果对象 |

### 6. `src/api/regulatory.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchRegulatoryVulns(params)` | GET `/regulatory-vulns`（query 如 `{ page, size, keyword, agency }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchRegulatoryOptions()` | GET `/regulatory-vulns/options` | 下拉选项对象 `{ agencies: Array, sourceTypes: Array, ... }`（含 severity 等选项字段） |
| `fetchRegulatoryVuln(id)` | GET `/regulatory-vulns/{id}` | 监管漏洞详情对象 |
| `createRegulatoryVuln(payload)` | POST `/regulatory-vulns` | 创建结果对象 |
| `createRegulatoryVulnsBatch(items)` | POST `/regulatory-vulns/batch`，body `{ items }`（参数为条目数组） | `{ success: number, ... }` |
| `updateRegulatoryVuln(id, payload)` | **PATCH** `/regulatory-vulns/{id}` | 更新结果对象 |
| `deleteRegulatoryVuln(id)` | DELETE `/regulatory-vulns/{id}` | 删除结果 |
| `matchRegulatoryVuln(id)` | POST `/regulatory-vulns/{id}/match`（无 body） | `{ added: number, removed?: number, ... }` |
| `fetchRegulatoryHits(id, page = 0, size = 20)` | GET `/regulatory-vulns/{id}/hits`（query `{ page, size }`） | **分页对象** `{ content, totalElements, ... }` |
| `addRegulatoryHit(id, vulnerabilityId)` | POST `/regulatory-vulns/{id}/hits`，body `{ vulnerabilityId }` | 关联结果 |
| `removeRegulatoryHit(id, vulnerabilityId)` | DELETE `/regulatory-vulns/{id}/hits/{vulnerabilityId}`（路径末段为 `vulnerabilityId`） | 解除结果 |
| `fetchRegulatoryByVulnerability(vulnId)` | GET `/regulatory-vulns/by-vulnerability/{vulnId}` | 监管漏洞**数组** |
| `downloadRegulatoryImportTemplate()` | GET `/regulatory-vulns/import-template`（blob） | 触发下载 `监管漏洞导入模板.xlsx`，resolve `undefined` |
| `importRegulatoryVulns(file)` | POST `/regulatory-vulns/import`（FormData `file`） | `{ success: number, ... }` |

### 7. `src/api/report.js`

导出函数除 API 外还包含 2 个纯辅助函数（来自原模块内部未导出但页面下载链路依赖的逻辑）：

| 导出函数签名 | HTTP 方法与 URL / 说明 | 返回值（Promise resolve 内容 / 纯函数返回） |
| --- | --- | --- |
| `fetchReports(params)` | GET `/reports`（query 如 `{ reportType, keyword, createdBy, page, size }`，timeout 60s） | **分页对象** `{ content, totalElements, ... }` |
| `exportVulnListReport(payload)` | POST `/reports/vuln-list`（timeout 180s；body 如 `{ mode, ids?, title?, formats?, ... }`） | 报告记录对象 `{ id, downloadName, itemCount?, ... }` |
| `exportScanTaskReport(taskId, formats?)` | POST `/reports/scan-tasks/{taskId}`，body `{ formats: formats?.length ? formats : ['xlsx'] }`（timeout 180s） | 报告记录对象 `{ id, downloadName, ... }` |
| `downloadReport(reportId, fileName?)` | GET `/reports/{reportId}/download`（blob，timeout 180s），随后自动保存 | resolve `undefined`；文件名经 `normalizeReportFileName` 处理（默认回退 `report-${reportId}.xlsx`） |
| `getReportMimeType(fileName)` | 纯函数：按扩展名 `.docx`/`.pdf`/`.md`/`.zip` 返回对应 MIME，其余返回 xlsx MIME | `string` |
| `normalizeReportFileName(fileName)` | 纯函数：空名回退 `report.xlsx`；若主文件名末尾无 `-yyyyMMdd-HHmmss` 或 `-yyyyMMdd-HHmmss-SSS` 则自动追加当前时间戳；缺合法扩展名时补 `.xlsx`（支持 xlsx/docx/pdf/md/zip，后缀统一小写） | 处理后的文件名字符串 |

### 8. `src/api/tag.js`（并已在 `src/api/vuln.js` 中重导出）

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchVulnTags(enabledOnly = false)` | GET `/vuln-tags`（query `{ enabledOnly }`） | **标签数组**（非分页） |
| `createVulnTag(payload)` | POST `/vuln-tags`（body 如 `{ name, color, catalog? }`） | 新建标签对象（含 `id`） |
| `updateVulnTag(id, payload)` | PUT `/vuln-tags/{id}`（可部分传 `{ color }`、`{ enabled }`） | 更新结果 |
| `deleteVulnTag(id)` | DELETE `/vuln-tags/{id}` | 删除结果 |

### 9. `src/api/vuln.js`

> 本模块额外重导出 `fetchVulnTags`、`createVulnTag`、`updateVulnTag`、`deleteVulnTag`（来自 `./tag.js`），签名与上表完全相同。

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchVulnFields(sourceType?)` | GET `/vuln-fields`（`sourceType` 真值时 query `{ sourceType }`） | 字段定义**数组** |
| `fetchVulnerabilities(params = {})` | GET `/vulnerabilities`（query 如 `{ page, size, keyword, conditions, ... }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchVulnerability(id, options = {})` | GET `/vulnerabilities/{id}`；仅当 `options.enrich === false` 时带 query `enrich=false` | 漏洞详情对象（含 `whitelistRuleId` 等字段） |
| `fetchVulnerabilityOpLogs(id, params = {})` | GET `/vulnerabilities/{id}/op-logs`（query 如 `{ page, size }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchVulnerabilityDispositionHistory(id)` | GET `/vulnerabilities/{id}/disposition-history` | 处置历史**数组** |
| `fetchVulnerabilityWorkflowProgress(id)` | GET `/vulnerabilities/{id}/workflow-progress` | 工作流进度对象（含 `workflowName` 等），未配置时可能为 `null` |
| `createVulnerability(payload)` | POST `/vulnerabilities` | 新建漏洞对象（含 `id`） |
| `updateVulnerability(id, payload)` | PUT `/vulnerabilities/{id}` | 更新后的漏洞对象 |
| `updateVulnerabilityDisposition(id, disposition)` | **PATCH** `/vulnerabilities/{id}/disposition`；`disposition` 为字符串时 body 包装为 `{ dispositionStatus: disposition }`，为对象时直接作为 body（可含 `forceClose` 等） | 更新后的漏洞对象（原页面失败回退时也直接使用该返回值） |
| `deleteVulnerability(id)` | DELETE `/vulnerabilities/{id}` | 删除结果 |
| `batchUpdateDisposition(ids, dispositionStatus)` | POST `/vulnerabilities/batch-disposition`，body `{ ids, dispositionStatus }` | `{ updated: number, ... }` |
| `previewBatchLaunchWorkOrders(payload)` | POST `/work-orders/batch-launch/preview` | 预览对象 `{ suggestedTitle?: string, eligibleCount: number, ... }`（含跳过原因列表等） |
| `launchBatchWorkOrders(payload)` | POST `/work-orders/batch-launch` | 发起结果 `{ ticketNo?: string, successCount: number, ... }` |
| `downloadVulnImportTemplate()` | GET `/vulnerabilities/import-template`（blob） | 触发下载 `漏洞导入模板.xlsx`，resolve `undefined` |
| `importVulnerabilities(file)` | POST `/vulnerabilities/import`（FormData `file`） | `{ success: number, ... }` |
| `recalculateVpt(payload)` | POST `/vpt/recalculate`（body 如 `{ scope: 'VULN' \| 'TASK', id }` 等） | `{ runId: number\|string, ... }` |
| `importEpssFeed(file)` | POST `/vpt/feeds/epss`（FormData `file`，timeout 180s） | `{ message?: string, updated?: number, ... }` |
| `importKevFeed(file)` | POST `/vpt/feeds/kev`（FormData `file`，timeout 180s） | `{ message?: string, updated?: number, ... }` |
| `importEpssFromUrl(url)` | POST `/vpt/feeds/epss/url`，body `{ url }`（timeout 180s） | `{ message: string, updated: number, ... }` |
| `importKevFromUrl(url)` | POST `/vpt/feeds/kev/url`，body `{ url }`（timeout 180s） | `{ message: string, updated: number, ... }` |

### 10. `src/api/whitelist.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchWhitelists(params)` | GET `/vuln-whitelist`（query 如 `{ page, size, keyword, status }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchWhitelist(id)` | GET `/vuln-whitelist/{id}` | 白名单详情对象（含 `attachments: Array`） |
| `createWhitelist(payload)` | POST `/vuln-whitelist` | 创建结果对象：含 `created` 数量；单条时有 `id`，批量时可能有 `items: [{ id }]` |
| `createVulnWhitelist(vulnId, payload)` | POST `/vulnerabilities/{vulnId}/whitelist`（body 如 `{ reason, expiresAt }`） | 创建的白名单规则对象（含 `id`，用于紧接着上传证明材料） |
| `updateWhitelist(id, payload)` | **PATCH** `/vuln-whitelist/{id}`（body 如 `{ expiresAt, reason }`） | 更新结果 |
| `revokeWhitelist(id)` | POST `/vuln-whitelist/{id}/revoke`（无 body） | 撤销结果 |
| `uploadWhitelistAttachment(id, file)` | POST `/vuln-whitelist/{id}/attachments`（FormData `file`） | 附件对象 |
| `downloadWhitelistAttachment(id, attachment)` | GET `/vuln-whitelist/{id}/attachments/{attachment.id}`（blob） | 触发浏览器下载，文件名为 `attachment.fileName \|\| 'file'`，resolve `undefined`。**第二个参数是附件对象（至少含 `id`），不是纯 ID** |
| `deleteWhitelistAttachment(id, attachmentId)` | DELETE `/vuln-whitelist/{id}/attachments/{attachmentId}` | 删除结果 |

### 11. `src/api/workOrder.js`

| 导出函数签名 | HTTP 方法与 URL | 返回值（Promise resolve 内容） |
| --- | --- | --- |
| `fetchWorkOrderTodos(params = {})` | GET `/work-orders/todos`（query 如 `{ view, page, size }`） | **分页对象** `{ content, totalElements, ... }` |
| `fetchWorkOrder(id)` | GET `/work-orders/{id}` | 工单详情对象（含 `ticketNo`、`items`、`attachments` 等） |
| `fetchVulnerabilityWorkOrder(vulnId)` | GET `/vulnerabilities/{vulnId}/work-order` | 关联工单对象（无工单时页面按 null 处理） |
| `transitionWorkOrder(id, payload)` | POST `/work-orders/{id}/transition`（body 如 `{ toStage, remark, itemOutcomes }`） | **最新工单对象**（原页面直接 `order = res` 覆盖本地状态） |
| `saveWorkOrderItemOutcomes(id, payload)` | PUT `/work-orders/{id}/item-outcomes`（body 如 `{ items, remark }`） | **最新工单对象** |
| `reassignWorkOrder(id, payload)` | POST `/work-orders/{id}/reassign`（body 如 `{ assigneeId, remark }`） | **最新工单对象** |
| `suspendWorkOrder(id, payload)` | POST `/work-orders/{id}/suspend`（body 如 `{ remark, resumePlan, resumeDueOn }`） | **最新工单对象** |
| `resumeWorkOrder(id)` | POST `/work-orders/{id}/resume`（body 固定 `{}`） | **最新工单对象** |
| `countersignWorkOrder(id, payload)` | POST `/work-orders/{id}/countersign`（body 如 `{ remark, userIds, toStage }`） | **最新工单对象** |
| `approveWorkOrder(id, payload?)` | POST `/work-orders/{id}/approve`（body 为 `payload \|\| {}`，如 `{ remark }`） | **最新工单对象** |
| `rejectWorkOrder(id, payload?)` | POST `/work-orders/{id}/reject`（body 为 `payload \|\| {}`） | **最新工单对象** |
| `downloadRemediationChecklist(id, ticketNo?)` | GET `/work-orders/{id}/remediation-checklist.xlsx`（blob） | 触发浏览器下载，文件名 `漏洞整改清单-${ticketNo \|\| id}-${yyyyMMdd-HHmmss-SSS}.xlsx`，resolve `undefined` |
| `uploadWorkOrderAttachment(id, file)` | POST `/work-orders/{id}/attachments`（FormData `file`） | 新上传的附件对象（原页面直接 push 进 `order.attachments`） |
| `downloadWorkOrderAttachment(id, attachmentId, fileName)` | GET `/work-orders/{id}/attachments/{attachmentId}`（blob） | 触发浏览器下载，文件名使用 `fileName`（通常传 `attachment.fileName`），resolve `undefined` |
| `deleteWorkOrderAttachment(id, attachmentId)` | DELETE `/work-orders/{id}/attachments/{attachmentId}` | 删除结果 |

---

## 三、工具函数模块（`src/utils/`）

### 1. `severity.js`

| 导出名称 | 类型 / 签名 | 说明与返回值 |
| --- | --- | --- |
| `SEVERITY_OPTIONS` | 常量数组 | `[{ value: 'CRITICAL', label: '严重' }, { value: 'HIGH', label: '高危' }, { value: 'MEDIUM', label: '中危' }, { value: 'LOW', label: '低危' }]` |
| `SEVERITY_WEIGHTS` | 常量对象（新增辅助） | `{ CRITICAL: 4, HIGH: 3, MEDIUM: 2, LOW: 1 }` |
| `severityLabel(value)` | `(value: string) => string` | 中文标签转换。空值返回 `'-'`；`CRITICAL/HIGH/MEDIUM/LOW`（忽略大小写）映射为严重/高危/中危/低危；兼容 `'超危'->'严重'`、`'高'->'高危'`、`'中'->'中危'`、`'低'->'低危'`；无法识别时原样返回输入 |
| `severityTagType(value)` | `(value: string) => 'danger' \| 'warning' \| 'info'` | Element Plus `el-tag` 的 `type`：CRITICAL/HIGH 为 `'danger'`，MEDIUM 为 `'warning'`，其余为 `'info'` |
| `severityWeight(value)` | `(value: string) => number` | 新增排序辅助：返回权重 4/3/2/1（兼容中文标签），未知返回 0 |

### 2. `tagStyle.js`

| 导出名称 | 签名 | 说明与返回值 |
| --- | --- | --- |
| `getTagStyle(color = '#1B3A5F')` | `(color?: string) => { backgroundColor: string, borderColor: string, color: string }` | 根据背景色亮度计算文字色（相对亮度 > 0.62 用 `'#1F2A37'`，否则 `'#FFFFFF'`）；颜色无法解析 RGB 时背景回退 `'#1B3A5F'`。直接用于 `<el-tag :style="getTagStyle(row.color)">` |

### 3. `dataScope.js`

> 原 chunk 实际导出的是 4 个“数据范围可见性判断”纯函数（不是标签或下拉选项），全部按原逻辑保留。

- `scope` 结构约定：`{ all?: boolean, projectIds?: Array, orgUnitIds?: Array, appSystemIds?: Array, appSubsystemIds?: Array }`。

| 导出名称 | 签名 | 返回值与逻辑摘要 |
| --- | --- | --- |
| `isAllDataScope(scope)` | `(scope) => boolean` | `!scope` 或 `scope.all === true` 时为 `true`（全量范围） |
| `matchesProjectDataScope(scope, project, appSystems?)` | `(scope, project: { id, ownerDeptId?, appSystemIds? }, appSystems?: Array) => boolean` | 全量、`scope.projectIds` 命中 `project.id`、`orgUnitIds` 命中 `ownerDeptId`、`appSystemIds` 有交集时返回 `true`；否则若有 `appSystems` 列表则按项目下各系统归属部门二次判断 |
| `matchesAppSystemDataScope(scope, appSystem)` | `(scope, appSystem: { id, devDeptId?, bizDeptId?, deptId? }) => boolean` | 全量、`scope.appSystemIds` 含系统 id、或 `orgUnitIds` 含系统部门（`devDeptId ?? bizDeptId ?? deptId`）时返回 `true` |
| `matchesAppSubsystemDataScope(scope, subsystem, parentSystem?)` | `(scope, subsystem, parentSystem?: object) => boolean` | 全量、`scope.appSubsystemIds` 含模块 id、或（`subsystem.appSystemId` 真值时）`scope.appSystemIds` 含所属系统 id 时返回 `true`；否则按模块/父系统部门链匹配 `orgUnitIds` |

### 4. `aiFeature.js`

| 导出名称 | 签名 / 类型 | 说明与返回值 |
| --- | --- | --- |
| `aiEnabled` | `Ref<boolean>`（模块级共享单例） | 全局共享的 AI 开关响应式状态，初始 `false` |
| `loadAiFeature()` | `() => Promise<void>` | 请求 `GET /ai/status`，将 `aiEnabled.value` 设为 `!!status.enabled`；并发调用复用同一进行中 Promise；请求失败置 `false` 且不 reject |
| `useAiFeature()` | `() => { aiEnabled: Ref<boolean>, loadAiFeature: () => Promise<void> }` | 与原 composable 一致：**调用时立即触发一次 `loadAiFeature()`（不阻塞）**，并返回 `{ aiEnabled, loadAiFeature }`。组件中用法：`const { aiEnabled, loadAiFeature } = useAiFeature()` |

### 5. `org.js`

> 原 `org-B_7WNnfb.js` 全部为纯函数，**没有任何后端请求**，因此放在 `utils/` 而非 `api/`。

| 导出名称 | 签名 | 返回值与说明 |
| --- | --- | --- |
| `buildOrgTree(orgUnits)` | `(orgUnits: Array<{ id, name, parentId? }>) => Array<{ value, label, children? }>` | 扁平组织转树。根节点条件为 `!parentId` 或父节点不在列表中；**叶子节点会删除 `children` 属性**（不是空数组） |
| `collectOrgSubtreeIds(orgUnits, rootId)` | `(orgUnits, rootId) => Set<any>` | 返回包含 `rootId` 自身及全部子孙组织 id 的 `Set`（防循环引用；`rootId` 不在列表中也包含自身） |
| `isOrgInSelectedScope(orgUnits, selectedOrgId, targetOrgId)` | `(orgUnits, selectedOrgId, targetOrgId) => boolean` | `selectedOrgId == null` 恒 `true`（不限制）；`targetOrgId == null` 返回 `false`；否则判断 `targetOrgId` 是否在 `selectedOrgId` 的子树集合内 |
| `filterOrgTreeNode(query, node, treeNode)` | `(query: string, node: { label, children? }, treeNode?: object) => boolean` | 可直接传给 Element Plus `<el-tree :filter-node-method="filterOrgTreeNode">`。匹配规则：关键字 trim 后为空恒 `true`；否则匹配 `node.label`、祖先 label（优先取 `treeNode.ancestorLabels`，否则沿 `treeNode.parent` 链读 `data.label`）或任一子孙节点 label（忽略大小写） |

### 6. `download.js`（公共下载辅助，供页面或其它模块复用）

| 导出名称 | 签名 | 说明与返回值 |
| --- | --- | --- |
| `formatTimestamp(date = new Date())` | `(date?: Date) => string` | 返回 `yyyyMMdd-HHmmss-SSS` 格式字符串（如 `20261226-153045-123`） |
| `saveBlob(blob, filename)` | `(blob: Blob, filename: string) => void` | 创建 Object URL 并通过临时 `<a download>` 触发浏览器保存，随后移除节点并回收 URL。非 Blob 输入会尝试包装成 Blob |
| `downloadXlsxTemplate(url, filename)` | `(url: string, filename: string) => Promise<void>` | `http.get(url, { responseType: 'blob' })` 后调用 `saveBlob` 下载 Excel 模板 |

---

## 四、迁移注意事项与已知说明

1. **从原 chunk 迁移页面代码时最容易踩的坑**：
   - 原代码 `const { data: list } = await fetchXxx()` → 新代码写 `const list = await fetchXxx()`（因为 `http.js` 已解包）。
   - 原代码中 `Promise.all([...]).then(list => list.map(r => r.data))` → 新代码直接用 `Promise.all` 的结果数组。
   - 个别原页面（如 `SecurityProfile`）曾写 `t.data.content`，同样是旧 axios 响应包裹导致的写法；新接口若返回分页对象则直接 `res.content`。
2. **`deleteAiPrompt` 的参数差异**：原代码硬拼字符串 `` `/ai/prompts/${t}?sourceTypeId=${r}` ``，当 `r` 为 `undefined` 时会发出字面量 `sourceTypeId=undefined`。新实现使用 axios `params` 并在 `sourceTypeId == null` 时省略该 query，避免脏参数；`updateAiPrompt`/`resetAiPrompt` 行为与原逻辑一致（仅 `!= null` 时携带）。
3. **`http.patch` 可用性**：`baseline.js`、`regulatory.js`、`vuln.js`、`whitelist.js` 使用了 HTTP PATCH，`http.js` 是标准 axios 实例，原生支持 `http.patch`。
4. **下载附件 Blob 类型**：axios 在 `responseType: 'blob'` 下已按响应头 `Content-Type` 构造好 Blob，因此 `saveBlob` 优先直接使用返回的 Blob 实例，保留后端给出的 MIME 类型（原 workOrder chunk 需要手动读 `n.headers['content-type']` 是因为旧封装返回完整 AxiosResponse）。
