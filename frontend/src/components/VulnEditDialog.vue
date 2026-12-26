<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage, vLoading } from 'element-plus'
import http from '@/api/http'
import CatalogFieldInputs from './CatalogFieldInputs.vue'

const props = defineProps({
  visible: {
    type: Boolean,
    default: undefined
  },
  modelValue: {
    type: Boolean,
    default: undefined
  },
  vulnId: {
    type: [Number, String],
    default: undefined
  }
})

const emit = defineEmits(['update:visible', 'update:modelValue', 'saved'])

const severityOptions = [
  { value: 'CRITICAL', label: '严重' },
  { value: 'HIGH', label: '高危' },
  { value: 'MEDIUM', label: '中危' },
  { value: 'LOW', label: '低危' }
]

const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const isSca = ref(false)
const customFields = ref([])
const customForm = ref({})
const projectAssets = ref([])
const appSystems = ref([])
const appSubsystems = ref([])
const tags = ref([])

const form = reactive({
  title: '',
  severityLevel: 'HIGH',
  vendorVulnId: '',
  cveId: '',
  vulnType: '',
  location: '',
  cweId: '',
  cvssScore: undefined,
  cvssVector: '',
  affectedComponent: '',
  protocol: '',
  requestMethod: '',
  port: undefined,
  description: '',
  impact: '',
  remediation: '',
  evidence: '',
  referencesText: '',
  projectAssetId: undefined,
  appSystemId: undefined,
  appSubsystemId: undefined,
  tagIds: [],
  ghsaId: '',
  osvId: '',
  publishedAt: undefined,
  vulnIntelStatus: undefined,
  componentName: '',
  affectedVersionRange: '',
  fixedVersion: '',
  cpe: '',
  dependencyScope: undefined,
  attackVector: undefined
})

const rules = computed(() => ({
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  severityLevel: [{ required: true, message: '请选择级别', trigger: 'change' }],
  componentName: isSca.value
    ? [{ required: true, message: 'SCA 漏洞请填写组件名称', trigger: 'blur' }]
    : []
}))

const filteredSubsystems = computed(() =>
  form.appSystemId
    ? appSubsystems.value.filter((item) => item.appSystemId === form.appSystemId)
    : appSubsystems.value
)

const drawerVisible = computed(() =>
  props.visible !== undefined ? props.visible : !!props.modelValue
)

function asList(response) {
  if (Array.isArray(response)) return response
  return Array.isArray(response?.data) ? response.data : []
}

function unwrap(response) {
  return response && response.data && response.id == null ? response.data : response
}

function detectSca(data) {
  return (
    data.scaVuln === true ||
    String(data.sourceTypeCode || '').toUpperCase() === 'SCA' ||
    Boolean(
      data.componentName ||
        data.affectedVersionRange ||
        data.fixedVersion ||
        data.cpe ||
        data.dependencyScope ||
        data.ghsaId ||
        data.osvId ||
        data.publishedAt ||
        data.vulnIntelStatus ||
        data.customFields?.purl ||
        data.customFields?.license ||
        data.customFields?.dependencyPath
    )
  )
}

function fillForm(data) {
  isSca.value = detectSca(data)
  form.title = data.title || ''
  form.tagIds = (data.tags || []).map((tag) => tag.id)
  form.severityLevel = data.severityLevel || 'HIGH'
  form.vendorVulnId = data.vendorVulnId || ''
  form.cveId = data.cveId || ''
  form.vulnType = data.vulnType || ''
  form.location = data.location || ''
  form.cweId = data.cweId || ''
  form.cvssScore = data.cvssScore
  form.cvssVector = data.cvssVector || ''
  form.affectedComponent = data.affectedComponent || ''
  form.protocol = data.protocol || ''
  form.requestMethod = data.requestMethod || ''
  form.port = data.port
  form.description = data.description || ''
  form.impact = data.impact || ''
  form.remediation = data.remediation || ''
  form.evidence = data.evidence || ''
  form.referencesText = data.referencesText || ''
  form.projectAssetId = data.projectAssetId
  form.appSystemId = data.appSystemId
  form.appSubsystemId = data.appSubsystemId
  form.ghsaId = data.ghsaId || ''
  form.osvId = data.osvId || ''
  form.publishedAt = data.publishedAt || undefined
  form.vulnIntelStatus = data.vulnIntelStatus || undefined
  form.componentName = data.componentName || data.affectedComponent || ''
  form.affectedVersionRange = data.affectedVersionRange || ''
  form.fixedVersion = data.fixedVersion || ''
  form.cpe = data.cpe || ''
  form.dependencyScope = data.dependencyScope || undefined
  form.attackVector = data.attackVector || undefined
  customForm.value = { ...(data.customFields || {}) }
}

async function loadOptions() {
  const [projects, systems, subsystems] = await Promise.all([
    http.get('/assets/projects'),
    http.get('/assets/app-systems'),
    http.get('/assets/app-subsystems')
  ])
  projectAssets.value = asList(projects)
  appSystems.value = asList(systems)
  appSubsystems.value = asList(subsystems)
}

async function loadDetail() {
  if (!drawerVisible.value || !props.vulnId) return
  loading.value = true
  try {
    await loadOptions()
    const detail = unwrap(await http.get(`/vulnerabilities/${props.vulnId}`))
    const enabledTags = await http
      .get('/vuln-tags', { params: { enabledOnly: true } })
      .catch(() => [])
    const tagMap = new Map()
    for (const tag of asList(enabledTags)) tagMap.set(tag.id, tag)
    for (const tag of detail.tags || []) tagMap.set(tag.id, { ...tag, enabled: true })
    tags.value = [...tagMap.values()]
    fillForm(detail)
    nextTick(() => formRef.value?.clearValidate())
    try {
      const fields = await http.get('/vuln-fields', {
        params: detail.sourceTypeCode ? { sourceType: detail.sourceTypeCode } : undefined
      })
      customFields.value = asList(fields)
    } catch {
      customFields.value = []
    }
  } catch (error) {
    ElMessage.error(error.message || '加载漏洞失败')
    closeDrawer()
  } finally {
    loading.value = false
  }
}

function handleSubsystemParentChange() {
  if (
    form.appSubsystemId != null &&
    !filteredSubsystems.value.some((item) => item.id === form.appSubsystemId)
  ) {
    form.appSubsystemId = undefined
  }
}

function tagColor(id) {
  return tags.value.find((tag) => tag.id === id)?.color || '#1B3A5F'
}

function tagName(id) {
  return tags.value.find((tag) => tag.id === id)?.name || String(id)
}

function tagStyle(color) {
  const hex = (color || '#1B3A5F').replace('#', '')
  const r = Number.parseInt(hex.slice(0, 2), 16)
  const g = Number.parseInt(hex.slice(2, 4), 16)
  const b = Number.parseInt(hex.slice(4, 6), 16)
  const valid = [r, g, b].every((num) => Number.isFinite(num))
  const textColor =
    (valid ? (0.299 * r + 0.587 * g + 0.114 * b) / 255 : 0) > 0.62
      ? '#1F2A37'
      : '#FFFFFF'
  const bgColor = valid ? `#${hex.slice(0, 6)}` : '#1B3A5F'
  return { backgroundColor: bgColor, borderColor: bgColor, color: textColor }
}

function removeTag(id) {
  form.tagIds = form.tagIds.filter((tagId) => tagId !== id)
}

async function handleTagChange(values) {
  const ids = []
  for (const value of values || []) {
    if (typeof value === 'number') {
      ids.push(value)
      continue
    }
    const name = String(value).trim()
    if (!name) continue
    const existing = tags.value.find(
      (tag) => tag.name.toLowerCase() === name.toLowerCase()
    )
    if (existing) {
      ids.push(existing.id)
      continue
    }
    try {
      const created = unwrap(await http.post('/vuln-tags', { name }))
      tags.value = [...tags.value, created]
      ids.push(created.id)
    } catch (error) {
      ElMessage.error(error.message || '创建标签失败')
    }
  }
  form.tagIds = [...new Set(ids)]
}

function closeDrawer() {
  emit('update:visible', false)
  emit('update:modelValue', false)
}

async function handleSave() {
  if (!props.vulnId) return
  try {
    await formRef.value?.validate()
  } catch {
    return
  }

  saving.value = true
  try {
    const payload = {
      title: form.title,
      severityLevel: form.severityLevel,
      vendorVulnId: form.vendorVulnId || undefined,
      cveId: form.cveId || undefined,
      vulnType: form.vulnType || undefined,
      location: form.location || undefined,
      cweId: form.cweId || undefined,
      cvssScore: form.cvssScore,
      cvssVector: form.cvssVector || undefined,
      affectedComponent: isSca.value
        ? form.componentName || form.affectedComponent || undefined
        : form.affectedComponent || undefined,
      protocol: form.protocol || undefined,
      requestMethod: form.requestMethod || undefined,
      port: form.port,
      description: form.description || undefined,
      impact: form.impact || undefined,
      remediation: form.remediation || undefined,
      evidence: form.evidence || undefined,
      referencesText: form.referencesText || undefined,
      projectAssetId: form.projectAssetId,
      appSystemId: form.appSystemId,
      appSubsystemId: form.appSubsystemId,
      customFields: customForm.value,
      tagIds: form.tagIds
    }
    if (isSca.value) {
      payload.componentName = form.componentName || undefined
      payload.affectedVersionRange = form.affectedVersionRange || undefined
      payload.fixedVersion = form.fixedVersion || undefined
      payload.cpe = form.cpe || undefined
      payload.dependencyScope = form.dependencyScope || undefined
      payload.ghsaId = form.ghsaId || undefined
      payload.osvId = form.osvId || undefined
      payload.publishedAt = form.publishedAt || undefined
      payload.vulnIntelStatus = form.vulnIntelStatus || undefined
      payload.attackVector = form.attackVector || undefined
    }

    const saved = unwrap(await http.put(`/vulnerabilities/${props.vulnId}`, payload))
    ElMessage.success('已保存')
    emit('saved', saved)
    closeDrawer()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

watch(
  () => [drawerVisible.value, props.vulnId],
  ([visible, id], [prevVisible, prevId] = []) => {
    if (visible && (!prevVisible || id !== prevId)) loadDetail()
  },
  { immediate: true }
)

defineExpose({ reload: loadDetail, save: handleSave })
</script>

<template>
  <el-drawer
    :model-value="drawerVisible"
    title="修改漏洞信息"
    direction="rtl"
    :size="isSca ? '560px' : '480px'"
    destroy-on-close
    class="vuln-edit-drawer"
    @close="closeDrawer"
  >
    <div v-loading="loading" class="vuln-edit-body">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" placeholder="漏洞标题" />
        </el-form-item>

        <el-form-item label="标签">
          <el-select
            v-model="form.tagIds"
            class="tag-select"
            multiple
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入新标签"
            style="width: 100%"
            @change="handleTagChange"
          >
            <template #prefix>
              <span
                v-for="id in form.tagIds"
                :key="id"
                class="picked-tag"
                :style="tagStyle(tagColor(id))"
              >
                {{ tagName(id) }}
                <i class="picked-x" @click.stop="removeTag(id)">×</i>
              </span>
            </template>
            <el-option
              v-for="tag in tags"
              :key="tag.id"
              :label="tag.name"
              :value="tag.id"
            >
              <span class="tag-dot" :style="{ background: tag.color }" />
              {{ tag.name }}
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item label="严重级别" prop="severityLevel">
          <el-select v-model="form.severityLevel" style="width: 100%">
            <el-option
              v-for="item in severityOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="第三方编号">
          <el-input v-model="form.vendorVulnId" />
        </el-form-item>
        <el-form-item label="CVE">
          <el-input v-model="form.cveId" />
        </el-form-item>
        <el-form-item label="CWE">
          <el-input v-model="form.cweId" placeholder="如 CWE-89" />
        </el-form-item>
        <el-form-item label="CVSS 评分">
          <el-input-number
            v-model="form.cvssScore"
            :min="0"
            :max="10"
            :step="0.1"
            :precision="1"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="CVSS 向量">
          <el-input v-model="form.cvssVector" />
        </el-form-item>
        <el-form-item label="漏洞类型">
          <el-input v-model="form.vulnType" />
        </el-form-item>

        <el-form-item v-if="!isSca" label="受影响组件">
          <el-input v-model="form.affectedComponent" />
        </el-form-item>
        <el-form-item label="发现位置">
          <el-input v-model="form.location" />
        </el-form-item>

        <template v-if="!isSca">
          <el-form-item label="协议">
            <el-input v-model="form.protocol" placeholder="如 HTTPS" />
          </el-form-item>
          <el-form-item label="请求方法">
            <el-input v-model="form.requestMethod" placeholder="如 GET" />
          </el-form-item>
          <el-form-item label="端口">
            <el-input-number
              v-model="form.port"
              :min="1"
              :max="65535"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
        </template>

        <template v-if="isSca">
          <div class="form-section-title">开源组件信息</div>
          <el-form-item label="组件名称" prop="componentName">
            <el-input v-model="form.componentName" placeholder="SCA 场景建议填写" />
          </el-form-item>
          <el-form-item label="受影响版本范围">
            <el-input
              v-model="form.affectedVersionRange"
              placeholder="如 >=1.0.0,<1.2.3"
            />
          </el-form-item>
          <el-form-item label="修复版本">
            <el-input v-model="form.fixedVersion" />
          </el-form-item>
          <el-form-item label="依赖层级">
            <el-select
              v-model="form.dependencyScope"
              clearable
              style="width: 100%"
            >
              <el-option label="直接依赖" value="DIRECT" />
              <el-option label="传递依赖" value="TRANSITIVE" />
            </el-select>
          </el-form-item>
          <el-form-item label="CPE">
            <el-input v-model="form.cpe" />
          </el-form-item>
          <el-form-item label="GHSA">
            <el-input v-model="form.ghsaId" />
          </el-form-item>
          <el-form-item label="OSV">
            <el-input v-model="form.osvId" />
          </el-form-item>
          <el-form-item label="披露时间">
            <el-date-picker
              v-model="form.publishedAt"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ssZ"
              style="width: 100%"
              clearable
            />
          </el-form-item>
          <el-form-item label="情报状态">
            <el-select
              v-model="form.vulnIntelStatus"
              clearable
              style="width: 100%"
            >
              <el-option label="已公开" value="PUBLIC" />
              <el-option label="已修复" value="FIXED" />
              <el-option label="存在 PoC" value="HAS_POC" />
              <el-option label="在野利用" value="IN_THE_WILD" />
            </el-select>
          </el-form-item>
          <el-form-item label="攻击向量">
            <el-select
              v-model="form.attackVector"
              clearable
              style="width: 100%"
            >
              <el-option label="网络 (N)" value="N" />
              <el-option label="相邻 (A)" value="A" />
              <el-option label="本地 (L)" value="L" />
              <el-option label="物理 (P)" value="P" />
            </el-select>
          </el-form-item>
        </template>

        <el-form-item label="项目资产">
          <el-select
            v-model="form.projectAssetId"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="item in projectAssets"
              :key="item.id"
              :label="`${item.name} (${item.code})`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="应用系统">
          <el-select
            v-model="form.appSystemId"
            clearable
            filterable
            style="width: 100%"
            @change="handleSubsystemParentChange"
          >
            <el-option
              v-for="item in appSystems"
              :key="item.id"
              :label="`${item.name} (${item.code})`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="系统模块">
          <el-select
            v-model="form.appSubsystemId"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="item in filteredSubsystems"
              :key="item.id"
              :label="`${item.name} (${item.code})`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="漏洞描述">
          <el-input v-model="form.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="影响分析">
          <el-input v-model="form.impact" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="修复建议">
          <el-input v-model="form.remediation" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="复现/证据">
          <el-input v-model="form.evidence" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="参考链接">
          <el-input
            v-model="form.referencesText"
            type="textarea"
            :rows="2"
            placeholder="每行一个链接"
          />
        </el-form-item>

        <CatalogFieldInputs
          v-model="customForm"
          :fields="customFields"
          title="来源扩展字段"
        />
      </el-form>
    </div>

    <template #footer>
      <div class="drawer-footer">
        <el-button @click="closeDrawer">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">
          保存
        </el-button>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped>
.vuln-edit-body {
  min-height: 160px;
}

.tag-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  margin-right: 6px;
  border-radius: 50%;
}

.picked-tag {
  display: inline-flex;
  align-items: center;
  height: 22px;
  margin: 2px 4px 2px 0;
  padding: 0 8px;
  border: 1px solid transparent;
  border-radius: 4px;
  font-size: 12px;
  font-style: normal;
  line-height: 1;
}

.picked-x {
  margin-left: 4px;
  cursor: pointer;
  font-style: normal;
}

.tag-select :deep(.el-select__selection .el-tag),
.tag-select :deep(.el-select__tags .el-tag) {
  display: none;
}

.form-section-title {
  margin: 4px 0 12px;
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-lighter);
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
