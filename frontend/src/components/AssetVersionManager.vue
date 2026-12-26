<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, vLoading } from 'element-plus'
import http from '@/api/http'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  kind: {
    type: String,
    default: 'system',
    validator: (value) => ['system', 'subsystem'].includes(value)
  },
  assetId: {
    type: [Number, String],
    default: undefined
  },
  assetName: {
    type: String,
    default: ''
  },
  readonly: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue', 'changed'])

const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingVersion = ref(null)
const form = reactive({
  version: '',
  remark: '',
  releasedAt: undefined,
  setLatest: true
})

const scopeBase = computed(() =>
  props.kind === 'system' ? '/assets/app-systems' : '/assets/app-subsystems'
)

const drawerTitle = computed(() =>
  props.readonly
    ? `版本查看 · ${props.assetName || ''}`
    : `版本维护 · ${props.assetName || ''}`
)

watch(
  () => [props.modelValue, props.assetId, props.kind],
  ([visible]) => {
    if (visible && props.assetId) loadVersions()
  },
  { immediate: true }
)

function asList(response) {
  if (Array.isArray(response)) return response
  return Array.isArray(response?.data) ? response.data : []
}

function formatDateTime(value, fallback = '—') {
  if (value == null || value === '') return fallback
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

async function loadVersions() {
  if (!props.assetId) return
  loading.value = true
  try {
    rows.value = asList(
      await http.get(`${scopeBase.value}/${props.assetId}/versions`)
    )
  } catch (error) {
    ElMessage.error(error.message || '加载版本失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  if (props.readonly) return
  editingVersion.value = null
  Object.assign(form, {
    version: '',
    remark: '',
    releasedAt: undefined,
    setLatest: true
  })
  dialogVisible.value = true
}

function openEdit(row) {
  if (props.readonly) return
  editingVersion.value = row
  Object.assign(form, {
    version: row.version,
    remark: row.remark || '',
    releasedAt: row.releasedAt ? String(row.releasedAt).slice(0, 10) : undefined,
    setLatest: !!row.latest
  })
  dialogVisible.value = true
}

async function saveVersion() {
  if (props.readonly) return
  if (!form.version.trim()) {
    ElMessage.warning('请填写版本号')
    return
  }
  saving.value = true
  try {
    const payload = {
      version: form.version.trim(),
      remark: form.remark || undefined,
      releasedAt: form.releasedAt || undefined,
      setLatest: form.setLatest
    }
    if (editingVersion.value) {
      await http.put(
        `${scopeBase.value}/${props.assetId}/versions/${editingVersion.value.id}`,
        payload
      )
    } else {
      await http.post(`${scopeBase.value}/${props.assetId}/versions`, payload)
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    await loadVersions()
    emit('changed')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function setLatest(row) {
  if (props.readonly) return
  try {
    await http.post(
      `${scopeBase.value}/${props.assetId}/versions/${row.id}/set-latest`
    )
    ElMessage.success('已设为最新版本')
    await loadVersions()
    emit('changed')
  } catch (error) {
    ElMessage.error(error.message || '设置失败')
  }
}

async function removeVersion(row) {
  if (props.readonly) return
  try {
    await ElMessageBox.confirm(`删除版本「${row.version}」？`, '确认删除', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await http.delete(
      `${scopeBase.value}/${props.assetId}/versions/${row.id}`
    )
    ElMessage.success('已删除')
    await loadVersions()
    emit('changed')
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

defineExpose({ reload: loadVersions })
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    :title="drawerTitle"
    size="760px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ver-toolbar">
      <el-button v-if="!readonly" type="primary" @click="openCreate">
        新增版本
      </el-button>
      <el-button :loading="loading" @click="loadVersions">刷新</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="rows"
      stripe
      border
      size="small"
      table-layout="fixed"
      class="ver-table"
    >
      <el-table-column
        prop="version"
        label="版本号"
        width="100"
        show-overflow-tooltip
      />
      <el-table-column label="最新" width="70" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.latest" size="small" type="success">是</el-tag>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column
        prop="remark"
        label="备注"
        min-width="120"
        show-overflow-tooltip
      />
      <el-table-column label="发布日期" width="168" show-overflow-tooltip>
        <template #default="{ row }">
          {{ formatDateTime(row.releasedAt) }}
        </template>
      </el-table-column>
      <el-table-column
        v-if="!readonly"
        label="操作"
        width="168"
        fixed="right"
      >
        <template #default="{ row }">
          <div class="ops">
            <el-button link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button
              v-if="!row.latest"
              link
              type="primary"
              @click="setLatest(row)"
            >
              设为最新
            </el-button>
            <el-button link type="danger" @click="removeVersion(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingVersion ? '编辑版本' : '新增版本'"
      width="460px"
      append-to-body
    >
      <el-form label-width="90px">
        <el-form-item label="版本号" required>
          <el-input
            v-model="form.version"
            maxlength="64"
            placeholder="如 1.0.0"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="512" />
        </el-form-item>
        <el-form-item label="发布日期">
          <el-date-picker
            v-model="form.releasedAt"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="可选"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-if="!editingVersion" label="设为最新">
          <el-switch v-model="form.setLatest" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveVersion">
          保存
        </el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.ver-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.ver-table :deep(.el-table__cell) {
  overflow: hidden;
}

.ver-table :deep(.cell) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ops {
  display: inline-flex;
  flex-wrap: nowrap;
  gap: 4px;
  white-space: nowrap;
}
</style>
