<script setup>
const props = defineProps({
  modelValue: {
    type: Array,
    default: () => ['xlsx']
  }
})

const emit = defineEmits(['update:modelValue'])

const FORMAT_ORDER = ['xlsx', 'docx', 'pdf', 'md']

function handleChange(value) {
  const selected = (value || []).map(String)
  emit(
    'update:modelValue',
    FORMAT_ORDER.filter((item) => selected.includes(item))
  )
}
</script>

<template>
  <el-form-item label="格式" required>
    <el-checkbox-group
      :model-value="modelValue"
      @change="handleChange"
    >
      <el-checkbox value="xlsx">Excel</el-checkbox>
      <el-checkbox value="docx">Word</el-checkbox>
      <el-checkbox value="pdf">PDF</el-checkbox>
      <el-checkbox value="md">Markdown</el-checkbox>
    </el-checkbox-group>
    <p class="fmt-hint">可多选。选一种时直接下载该文件，选多种时打成一个压缩包。</p>
  </el-form-item>
</template>

<style scoped>
.fmt-hint {
  margin: 6px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.5;
}
</style>
