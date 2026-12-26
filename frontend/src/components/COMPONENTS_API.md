# 共享业务组件 API 说明

本文档对应 `src/components/` 下从原编译产物重写出的 Vue 3 SFC。所有组件均为 `<script setup>`（`AssetVersionPopover.vue` 额外含一个普通 `<script>` 用于转发命名导出），Element Plus 组件和图标可直接在模板中使用。

## 通用约定

- HTTP 统一使用 `import http from '@/api/http'`，其 resolve 值直接是后端 JSON（`response.data`）。组件内部已按后端返回的原始对象/数组处理，并兼容少数 `{ data: ... }` 包装。
- `v-model` 使用 `modelValue` + `update:modelValue`；`VulnEditDialog` 同时兼容原版的 `visible` + `update:visible`。
- 日期时间显示格式与原前端一致：`YYYY-MM-DD HH:mm:ss`，空值显示 `—`。

组件清单：

| 文件 | 默认导出 | 原 chunk 对应组件 |
| --- | --- | --- |
| `@/components/VulnEditDialog.vue` | `VulnEditDialog` | 漏洞信息编辑抽屉（`V`） |
| `@/components/CatalogFieldInputs.vue` | `CatalogFieldInputs` | 目录自定义字段输入组（`C`） |
| `@/components/ExportFormatField.vue` | `ExportFormatField` | 导出格式多选字段（`E`） |
| `@/components/AssetVersionPopover.vue` | `AssetVersionPopover` | 版本历史悬浮弹层（原 `b`），并命名导出 `AssetVersionManager`、`AssetRepoManager` |
| `@/components/AssetVersionManager.vue` | `AssetVersionManager` | 资产版本维护抽屉（原 `A`），也可从 `AssetVersionPopover.vue` 命名导入 |
| `@/components/AssetRepoManager.vue` | `AssetRepoManager` | 资产仓库维护抽屉（原 `a`），也可从 `AssetVersionPopover.vue` 命名导入 |
| `@/components/HandlerProcessPopover.vue` | `HandlerProcessPopover` | 处理人与过程悬浮弹层（`H`） |

> 说明：原 `AssetVersionPopover-DzDtEpDT.js` 一个 chunk 里实际打包了 3 个组件：版本历史悬浮层（`__name: AssetVersionPopover`）、版本维护抽屉（`AssetVersionManager`）、仓库维护抽屉（`AssetRepoManager`）。为保持文件名与 `__name` 一致，`AssetVersionPopover.vue` 默认导出是**版本历史悬浮层**；版本/仓库维护抽屉分别放在同目录独立 SFC 中，同时由 `AssetVersionPopover.vue` 命名导出，应用系统页（AppSystems）和系统模块页（Subsystems）三种都能直接用到。

---

## 1. VulnEditDialog（漏洞编辑抽屉）

原组件实际为**编辑**抽屉（标题“修改漏洞信息”，调用 `PUT /vulnerabilities/{id}`），需要传入 `vulnId` 才会拉取详情并允许保存。非 SCA 漏洞自动隐藏协议/请求方法/端口等 SCA 无关项并展示 Web 字段；SCA 漏洞展示“开源组件信息”分组（组件名称必填）。支持标签多选、输入新标签自动创建（`POST /vuln-tags`）、标签颜色样式、项目/系统/模块联动、来源扩展字段（`CatalogFieldInputs`）。

### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `visible` | `Boolean` | `undefined` | 抽屉显示状态，原版 `v-model:visible` 用法 |
| `modelValue` | `Boolean` | `undefined` | 抽屉显示状态的别名；当 `visible` 未传时生效，支持 `v-model` |
| `vulnId` | `Number \| String` | `undefined` | 漏洞 ID；为空时不发起请求、保存也不执行 |

### Emits

| 事件 | 回调参数 | 触发时机 |
| --- | --- | --- |
| `update:visible` | `(value: Boolean)` | 关闭抽屉（关闭图标、遮罩/ESC、取消按钮、保存成功） |
| `update:modelValue` | `(value: Boolean)` | 同上，供普通 `v-model` 同步 |
| `saved` | `(vuln: Object)` | 保存成功，返回后端更新后的漏洞对象 |

### Expose

| 方法 | 签名 | 说明 |
| --- | --- | --- |
| `reload` | `() => Promise<void>` | 重新拉取下拉选项、漏洞详情、标签和来源扩展字段 |
| `save` | `() => Promise<void>` | 触发表单校验并保存（与点击“保存”一致） |

### 请求接口

- `GET /assets/projects`、`GET /assets/app-systems`、`GET /assets/app-subsystems`
- `GET /vulnerabilities/{vulnId}`
- `GET /vuln-tags?enabledOnly=true`（同时合并详情 `tags` 中已停用标签）
- `GET /vuln-fields?sourceType={sourceTypeCode}`（失败时静默置空扩展字段）
- `POST /vuln-tags`（输入新标签时，body `{ name }`）
- `PUT /vulnerabilities/{vulnId}`（保存）

### 使用示例

```vue
<script setup>
import { ref } from 'vue'
import VulnEditDialog from '@/components/VulnEditDialog.vue'

const editVisible = ref(false)
const currentVulnId = ref(null)
const detail = ref(null)

function openEdit(row) {
  currentVulnId.value = row.id
  editVisible.value = true
}

function onSaved(savedVuln) {
  // 刷新列表或详情
  console.log('已保存', savedVuln.id)
}
</script>

<template>
  <el-button @click="openEdit({ id: 123 })">编辑漏洞</el-button>

  <!-- 原版写法（推荐，与旧页面一致） -->
  <VulnEditDialog
    v-model:visible="editVisible"
    :vuln-id="currentVulnId"
    @saved="onSaved"
  />
</template>
```

---

## 2. CatalogFieldInputs（目录自定义字段输入组）

按字段定义数组渲染一组 `el-form-item`，字段为空数组时不渲染任何内容。值通过不可变对象方式更新（`{ ...modelValue, [fieldKey]: value }`），不会直接修改父组件传入的对象引用。

### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `fields` | `Array` | `[]` | 字段定义列表，元素字段：`fieldKey`（键名）、`label`（标签）、`required`（是否必填星号）、`fieldType`（`TEXT` / `TEXTAREA` / `NUMBER` / `ENUM`）、`options`（ENUM 选项，支持字符串数组或 `{label, value}` 数组）、`description`（输入框 placeholder，缺省用 `label`） |
| `modelValue` | `Object` | `{}` | 自定义字段键值对象，如 `{ purl: 'pkg:npm/...', level: 2 }` |
| `title` | `String` | `''` | 分组标题；非空时显示在字段上方（带分隔线） |

### Emits

| 事件 | 回调参数 | 触发时机 |
| --- | --- | --- |
| `update:modelValue` | `(next: Object)` | 任一字段值变化时，返回合并后的新对象 |

### Expose

无（无需命令式方法）。

### 控件映射规则

- `NUMBER`：`el-input-number`（右侧控制按钮、宽 100%）；非数字或空串映射为 `undefined`。
- `ENUM`：可清空的 `el-select`，选项值为字符串。
- `TEXTAREA`：`type="textarea"`、`rows=3` 的 `el-input`。
- 其余（如 `TEXT`）：普通 `el-input`，placeholder 为 `description || label`。

### 使用示例

```vue
<script setup>
import { ref } from 'vue'
import CatalogFieldInputs from '@/components/CatalogFieldInputs.vue'

const customFields = ref({ license: 'MIT' })
const fieldDefs = ref([
  { fieldKey: 'license', label: '许可证', fieldType: 'TEXT', required: false },
  {
    fieldKey: 'severity',
    label: '来源等级',
    fieldType: 'ENUM',
    options: ['低', '中', '高'],
    required: true
  }
])
</script>

<template>
  <CatalogFieldInputs
    v-model="customFields"
    :fields="fieldDefs"
    title="来源扩展字段"
  />
</template>
```

---

## 3. ExportFormatField（导出格式多选字段）

单个带必填星号的表单项，包含 Excel / Word / PDF / Markdown 四个复选框和说明文案。变更时固定按 `['xlsx', 'docx', 'pdf', 'md']` 顺序输出，保证提交顺序稳定。

### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `modelValue` | `Array<String>` | `['xlsx']` | 已选格式数组，元素取值 `'xlsx'`、`'docx'`、`'pdf'`、`'md'` |

### Emits

| 事件 | 回调参数 | 触发时机 |
| --- | --- | --- |
| `update:modelValue` | `(formats: String[])` | 勾选状态变化时 |

### Expose

无。

### 使用示例

```vue
<script setup>
import { ref } from 'vue'
import ExportFormatField from '@/components/ExportFormatField.vue'

const formats = ref(['xlsx'])
</script>

<template>
  <!-- 父级 el-form 内直接放置 -->
  <ExportFormatField v-model="formats" />
</template>
```

---

## 4. AssetVersionPopover（版本历史悬浮层）及版本/仓库维护抽屉

### 4.1 AssetVersionPopover（默认导出）

鼠标悬停版本号时弹出历史版本列表；无版本记录时显示“暂无版本记录”。

#### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `latestVersion` | `String` | `''` | 触发文字（最新版本号），为空显示 `—`；若提供默认插槽则由插槽替代 |
| `versions` | `Array` | `[]` | 版本数组，元素含 `id`、`version`、`latest`、`remark`、`releasedAt`、`createdAt` |

#### Emits / Slots / Expose

- Emits：无。
- Slots：`default`（可选，自定义触发区域内容；原组件仅用 `latestVersion` 文本，此处为向后兼容的扩展）。
- Expose：无。

#### 示例

```vue
<script setup>
import AssetVersionPopover from '@/components/AssetVersionPopover.vue'
</script>

<template>
  <AssetVersionPopover
    :latest-version="row.latestVersion"
    :versions="row.versions"
  />
</template>
```

### 4.2 AssetVersionManager（版本维护抽屉，命名导出）

管理应用系统（`kind="system"`）或系统模块（`kind="subsystem"`）的版本列表。只读模式隐藏新增/操作列，标题为“版本查看 · xxx”。

接口路径前缀：`kind === 'system'` 时为 `/assets/app-systems`，否则为 `/assets/app-subsystems`。
- 列表：`GET {base}/{assetId}/versions`
- 新增：`POST {base}/{assetId}/versions`
- 编辑：`PUT {base}/{assetId}/versions/{versionId}`
- 设为最新：`POST {base}/{assetId}/versions/{versionId}/set-latest`
- 删除：`DELETE {base}/{assetId}/versions/{versionId}`

#### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `modelValue` | `Boolean` | `false` | 抽屉是否打开，配合 `v-model` |
| `kind` | `'system' \| 'subsystem'` | `'system'` | 资产类型：应用系统或系统模块 |
| `assetId` | `Number \| String` | `undefined` | 系统/模块 ID，打开抽屉且有值时自动加载 |
| `assetName` | `String` | `''` | 系统/模块名称，拼在抽屉标题后 |
| `readonly` | `Boolean` | `false` | 是否只读查看（隐藏新增和行操作） |

#### Emits

| 事件 | 回调参数 | 触发时机 |
| --- | --- | --- |
| `update:modelValue` | `(value: Boolean)` | 抽屉显隐变化 |
| `changed` | 无 | 新增、编辑、设为最新、删除成功后 |

#### Expose

| 方法 | 说明 |
| --- | --- |
| `reload()` | 重新加载版本列表 |

### 4.3 AssetRepoManager（仓库维护抽屉，命名导出）

维护应用系统/系统模块关联的 Git/SVN 仓库地址、分支、账号密码与备注。原组件没有 `readonly` 属性，调用方通过权限决定是否挂载。

接口路径前缀同 4.2，子路径为 `/{assetId}/repos` 及 `/{assetId}/repos/{repoId}`。

#### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `modelValue` | `Boolean` | `false` | 抽屉是否打开，配合 `v-model` |
| `kind` | `'system' \| 'subsystem'` | `'system'` | 资产类型 |
| `assetId` | `Number \| String` | `undefined` | 系统/模块 ID |
| `assetName` | `String` | `''` | 标题展示用名称 |

#### Emits

| 事件 | 回调参数 | 触发时机 |
| --- | --- | --- |
| `update:modelValue` | `(value: Boolean)` | 抽屉显隐变化 |
| `changed` | 无 | 新增、编辑、删除仓库成功（原组件未发此事件，为新增扩展，可不监听） |

#### Expose

| 方法 | 说明 |
| --- | --- |
| `reload()` | 重新加载仓库列表 |

#### 4.2 / 4.3 组合使用示例（AppSystems / Subsystems 页）

```vue
<script setup>
import { ref } from 'vue'
import AssetVersionPopover, {
  AssetVersionManager,
  AssetRepoManager
} from '@/components/AssetVersionPopover.vue'

// 也可分别直接导入：
// import AssetVersionManager from '@/components/AssetVersionManager.vue'
// import AssetRepoManager from '@/components/AssetRepoManager.vue'

const versionVisible = ref(false)
const repoVisible = ref(false)
const current = ref({ id: null, name: '', canManage: true })

function openVersion(row) {
  current.value = row
  versionVisible.value = true
}

function openRepo(row) {
  current.value = row
  repoVisible.value = true
}
</script>

<template>
  <AssetVersionPopover
    :latest-version="row.latestVersion"
    :versions="row.versions"
  />
  <el-button link @click="openVersion(row)">版本维护</el-button>
  <el-button link @click="openRepo(row)">仓库</el-button>

  <AssetVersionManager
    v-model="versionVisible"
    kind="system"
    :asset-id="current.id"
    :asset-name="current.name"
    :readonly="!current.canManage"
    @changed="fetchList"
  />
  <AssetRepoManager
    v-model="repoVisible"
    kind="system"
    :asset-id="current.id"
    :asset-name="current.name"
  />
</template>
```

---

## 5. HandlerProcessPopover（处理人与过程悬浮层）

悬停触发文字时展示当前处理人、过程处理人标签以及按时间倒序的处理时间线（最新日志在最上方）。`logs` 为空时禁用弹层，触发文字不显示虚线下划线。

### Props

| 名称 | 类型 | 默认值 | 含义 |
| --- | --- | --- | --- |
| `logs` | `Array` | `[]` | 处理日志（原接口 `handlerLogs`）。日志字段：`id`、`createdAt`、`eventType`、`eventTypeLabel`、`actorName`、`fromAssigneeName`、`toAssigneeName`、`fromStage`、`toStage`、`remark`；`eventType === 'REASSIGN'` 时显示 `原处理人 → 新处理人` |
| `currentHandlerName` | `String` | `''` | 当前处理人姓名 |
| `processHandlers` | `Array` | `[]` | 过程处理人列表，元素含 `userId`、`displayName`，以 `el-tag` 展示 |

### Emits / Slots / Expose

- Emits：无。
- Slots：`default`（触发器内容，例如处理人链接或标签；未提供插槽时回退显示 `currentHandlerName || '处理过程'`）。
- Expose：无。

### 使用示例

```vue
<script setup>
import HandlerProcessPopover from '@/components/HandlerProcessPopover.vue'
</script>

<template>
  <HandlerProcessPopover
    :logs="detail.handlerLogs"
    :current-handler-name="detail.currentHandlerName || detail.assigneeName"
    :process-handlers="detail.processHandlers"
  >
    <el-tag type="info" size="small" effect="plain">
      {{ detail.assigneeName || '未分派' }}
    </el-tag>
  </HandlerProcessPopover>
</template>
```

---

## 相对原版的行为说明与微调

- **未改变接口路径与字段**：5 个组件的所有接口地址、请求参数和保存 payload 均与原版一致（适配新 `http.js` 直接返回后端 JSON 的约定）。
- **交互健壮性微调**（非功能删减）：
  - `ElMessageBox.confirm` 的取消操作、`el-form.validate()` 的校验不通过均做了捕获，不再产生未处理的 Promise rejection。
  - `VulnEditDialog` 在 `vulnId` 变化且抽屉已打开时也会重新加载详情；保存成功回调 `saved` 参数即后端返回的漏洞对象。
  - `AssetRepoManager` 额外发出 `changed` 事件（原版只发 `update:modelValue`），父组件不监听不受影响。
- **无刻意简化的复杂功能**：自定义标签创建与颜色样式、SCA 分支字段、应用/模块级联、来源扩展字段、仓库密码留空语义等核心交互均已还原。
