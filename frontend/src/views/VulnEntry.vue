<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  fetchAppSystems,
  fetchAppSubsystems,
  fetchProjects,
  fetchSourceTypes
} from '@/api/asset'
import { createVulnerability, fetchVulnFields } from '@/api/vuln'
import CatalogFieldInputs from '@/components/CatalogFieldInputs.vue'
import { SEVERITY_OPTIONS } from '@/utils/severity'
import { hasPerm } from '@/stores/auth'

const router = useRouter()

const formRef = ref(null)
const saving = ref(false)
const projects = ref([])
const appSystems = ref([])
const appSubsystems = ref([])
const sourceTypes = ref([])
const catalogFields = ref([])
const customFields = ref({})

function createInitialForm() {
  return {
    title: '',
    severityLevel: 'HIGH',
    vendorVulnId: '',
    cveId: '',
    vulnType: '',
    location: '',
    cweId: '',
    cvssScore: undefined,
    affectedComponent: '',
    description: '',
    impact: '',
    remediation: '',
    evidence: '',
    referencesText: '',
    projectAssetId: undefined,
    appSystemId: undefined,
    appSubsystemId: undefined,
    sourceTypeId: undefined
  }
}

const form = reactive(createInitialForm())

const formRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  severityLevel: [{ required: true, message: '请选择级别', trigger: 'change' }]
}

// 当前应用系统下的可选系统模块
const filteredSubsystems = computed(() =>
  form.appSystemId
    ? appSubsystems.value.filter((item) => item.appSystemId === form.appSystemId)
    : appSubsystems.value
)

const canSave = computed(
  () => hasPerm('vuln.entry.save') || hasPerm('vuln.list.create')
)

function currentSourceTypeCode() {
  return sourceTypes.value.find((item) => item.id === form.sourceTypeId)?.code
}

async function loadCatalogFields() {
  try {
    catalogFields.value = (await fetchVulnFields(currentSourceTypeCode())) || []
  } catch {
    catalogFields.value = []
  }
}

function handleSourceTypeChange() {
  customFields.value = {}
  loadCatalogFields()
}

function handleAppSystemChange() {
  form.appSubsystemId = undefined
}

// 重置时保留已选的来源类型，与原页面行为一致
function resetForm() {
  const sourceTypeId = form.sourceTypeId
  Object.assign(form, createInitialForm(), { sourceTypeId })
  customFields.value = {}
  formRef.value?.clearValidate()
}

async function submitForm() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    const created = await createVulnerability({
      ...form,
      customFields: customFields.value
    })
    ElMessage.success('已入库')
    router.push(`/vulnerabilities/${created.id}`)
  } catch (err) {
    ElMessage.error(err.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    const [projectList, systemList, subsystemList, sourceTypeResult] =
      await Promise.all([
        fetchProjects(),
        fetchAppSystems(),
        fetchAppSubsystems(),
        fetchSourceTypes()
      ])
    projects.value = projectList || []
    appSystems.value = systemList || []
    appSubsystems.value = subsystemList || []
    // 兼容 /source-types 直接返回数组或包装对象两种情况
    sourceTypes.value = Array.isArray(sourceTypeResult)
      ? sourceTypeResult
      : sourceTypeResult?.sourceTypes || sourceTypeResult?.items || []

    const defaultSourceType =
      sourceTypes.value.find((item) => item.code === 'PENTEST') ||
      sourceTypes.value[0]
    form.sourceTypeId = defaultSourceType?.id
    await loadCatalogFields()
  } catch (err) {
    ElMessage.error(err.message || '加载基础选项失败')
  }
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h2 class="page-title">录入漏洞</h2>
      <el-button @click="router.push('/vulnerabilities')">返回列表</el-button>
    </div>

    <div class="page-card entry-card">
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="120px"
      >
        <el-form-item label="漏洞类型">
          <el-select
            v-model="form.sourceTypeId"
            style="width: 100%"
            @change="handleSourceTypeChange"
          >
            <el-option
              v-for="item in sourceTypes"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" placeholder="漏洞标题" />
        </el-form-item>

        <el-form-item label="严重级别" prop="severityLevel">
          <el-select v-model="form.severityLevel" style="width: 100%">
            <el-option
              v-for="item in SEVERITY_OPTIONS"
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

        <el-form-item label="类型">
          <el-input v-model="form.vulnType" />
        </el-form-item>

        <el-form-item label="位置">
          <el-input v-model="form.location" />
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

        <el-form-item label="受影响组件">
          <el-input v-model="form.affectedComponent" />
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
          v-model="customFields"
          :fields="catalogFields"
          title="来源扩展字段"
        />

        <el-form-item label="项目资产">
          <el-select
            v-model="form.projectAssetId"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="item in projects"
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
            @change="handleAppSystemChange"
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

        <el-form-item>
          <el-button @click="resetForm">重置</el-button>
          <el-button
            v-if="canSave"
            type="primary"
            :loading="saving"
            @click="submitForm"
          >
            保存并入库
          </el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<style scoped>
.page {
  padding: 16px;
  color: var(--el-text-color-primary);
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.page-card {
  background: var(--bg-elevated);
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.entry-card {
  max-width: 720px;
}
</style>
