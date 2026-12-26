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
  }
})

const emit = defineEmits(['update:modelValue', 'changed'])

const repos = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingRepo = ref(null)
const form = reactive({
  repoType: 'GIT',
  repoUrl: '',
  branch: '',
  username: '',
  password: '',
  remark: ''
})

const scopeBase = computed(() =>
  props.kind === 'system' ? '/assets/app-systems' : '/assets/app-subsystems'
)

const permissionHint = computed(() =>
  props.kind === 'system'
    ? '仅该应用系统负责人与平台管理员可见，其他人看不到这些地址和分支。'
    : '仅该系统模块负责人、所属系统负责人与平台管理员可见，其他人看不到这些地址和分支。'
)

watch(
  () => [props.modelValue, props.assetId, props.kind],
  ([visible]) => {
    if (visible && props.assetId) loadRepos()
  },
  { immediate: true }
)

function asList(response) {
  if (Array.isArray(response)) return response
  return Array.isArray(response?.data) ? response.data : []
}

async function loadRepos() {
  if (!props.assetId) return
  loading.value = true
  try {
    repos.value = asList(
      await http.get(`${scopeBase.value}/${props.assetId}/repos`)
    )
  } catch (error) {
    ElMessage.error(error.message || '加载仓库失败')
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    repoType: 'GIT',
    repoUrl: '',
    branch: '',
    username: '',
    password: '',
    remark: ''
  })
}

function openCreate() {
  editingRepo.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  editingRepo.value = row
  Object.assign(form, {
    repoType: row.repoType || 'GIT',
    repoUrl: row.repoUrl || '',
    branch: row.branch || '',
    username: row.username || '',
    password: '',
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

async function saveRepo() {
  if (!form.repoUrl.trim()) {
    ElMessage.warning('请填写仓库地址')
    return
  }
  saving.value = true
  try {
    const payload = {
      repoType: form.repoType,
      repoUrl: form.repoUrl.trim(),
      branch: form.branch.trim() || null,
      username: form.username.trim() || null,
      password: form.password,
      remark: form.remark.trim() || null
    }
    if (editingRepo.value) {
      await http.put(
        `${scopeBase.value}/${props.assetId}/repos/${editingRepo.value.id}`,
        payload
      )
    } else {
      await http.post(`${scopeBase.value}/${props.assetId}/repos`, payload)
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    await loadRepos()
    emit('changed')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function removeRepo(row) {
  try {
    await ElMessageBox.confirm(`删除仓库「${row.repoUrl}」？`, '确认删除', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await http.delete(
      `${scopeBase.value}/${props.assetId}/repos/${row.id}`
    )
    ElMessage.success('已删除')
    await loadRepos()
    emit('changed')
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

defineExpose({ reload: loadRepos })
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    :title="`仓库地址 · ${assetName || ''}`"
    size="860px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <p class="hint">{{ permissionHint }}</p>
    <div class="ver-toolbar">
      <el-button type="primary" @click="openCreate">新增仓库</el-button>
      <el-button :loading="loading" @click="loadRepos">刷新</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="repos"
      stripe
      border
      size="small"
      table-layout="fixed"
      class="ver-table"
    >
      <el-table-column label="类型" width="72">
        <template #default="{ row }">
          {{ row.repoType === 'SVN' ? 'SVN' : 'Git' }}
        </template>
      </el-table-column>
      <el-table-column
        prop="repoUrl"
        label="地址"
        min-width="220"
        show-overflow-tooltip
      />
      <el-table-column label="分支" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.branch || '—' }}</template>
      </el-table-column>
      <el-table-column label="账号" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.username || '—' }}</template>
      </el-table-column>
      <el-table-column label="密码" width="88" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.passwordSet" size="small" type="success">
            已设置
          </el-tag>
          <span v-else>未设置</span>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="100" show-overflow-tooltip>
        <template #default="{ row }">{{ row.remark || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <div class="ops">
            <el-button link type="primary" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button link type="danger" @click="removeRepo(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingRepo ? '编辑仓库' : '新增仓库'"
      width="520px"
      append-to-body
    >
      <el-form label-width="90px">
        <el-form-item label="类型" required>
          <el-select v-model="form.repoType" style="width: 100%">
            <el-option label="Git" value="GIT" />
            <el-option label="SVN" value="SVN" />
          </el-select>
        </el-form-item>
        <el-form-item label="仓库地址" required>
          <el-input
            v-model="form.repoUrl"
            maxlength="1024"
            placeholder="https://git.example.com/group/repo.git"
          />
        </el-form-item>
        <el-form-item label="分支">
          <el-input
            v-model="form.branch"
            maxlength="256"
            placeholder="Git 分支，或 SVN 路径，可空"
          />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input
            v-model="form.username"
            maxlength="256"
            autocomplete="off"
          />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            maxlength="512"
            autocomplete="new-password"
            :placeholder="
              editingRepo?.passwordSet ? '已设置，留空则不修改' : '可选'
            "
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="512" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRepo">
          保存
        </el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.hint {
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  line-height: 1.5;
}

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
