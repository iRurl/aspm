<script setup>
const props = defineProps({
  fields: {
    type: Array,
    default: () => []
  },
  modelValue: {
    type: Object,
    default: () => ({})
  },
  title: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['update:modelValue'])

function updateField(fieldKey, value) {
  emit('update:modelValue', {
    ...(props.modelValue || {}),
    [fieldKey]: value
  })
}

function toText(value) {
  return value == null ? '' : String(value)
}

function toNumber(value) {
  if (value == null || value === '') return undefined
  const num = Number(value)
  return Number.isFinite(num) ? num : undefined
}
</script>

<template>
  <template v-if="fields.length">
    <div v-if="title" class="form-section-title">{{ title }}</div>
    <el-form-item
      v-for="field in fields"
      :key="field.fieldKey"
      :label="field.label"
      :required="!!field.required"
    >
      <el-input-number
        v-if="field.fieldType === 'NUMBER'"
        :model-value="toNumber(modelValue?.[field.fieldKey])"
        controls-position="right"
        style="width: 100%"
        @update:model-value="updateField(field.fieldKey, $event)"
      />
      <el-select
        v-else-if="field.fieldType === 'ENUM'"
        :model-value="toText(modelValue?.[field.fieldKey])"
        clearable
        style="width: 100%"
        @update:model-value="updateField(field.fieldKey, $event)"
      >
        <el-option
          v-for="option in field.options || []"
          :key="typeof option === 'object' ? option.value : option"
          :label="typeof option === 'object' ? option.label : option"
          :value="typeof option === 'object' ? option.value : option"
        />
      </el-select>
      <el-input
        v-else
        :model-value="toText(modelValue?.[field.fieldKey])"
        :type="field.fieldType === 'TEXTAREA' ? 'textarea' : 'text'"
        :rows="field.fieldType === 'TEXTAREA' ? 3 : undefined"
        :placeholder="field.description || field.label"
        @update:model-value="updateField(field.fieldKey, $event)"
      />
    </el-form-item>
  </template>
</template>

<style scoped>
.form-section-title {
  margin: 4px 0 12px;
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-lighter);
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
}
</style>
