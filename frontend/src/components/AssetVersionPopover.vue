<script>
export { default as AssetVersionManager } from './AssetVersionManager.vue'
export { default as AssetRepoManager } from './AssetRepoManager.vue'
</script>

<script setup>
defineProps({
  latestVersion: {
    type: String,
    default: ''
  },
  versions: {
    type: Array,
    default: () => []
  }
})

function formatDateTime(value, fallback = '—') {
  if (value == null || value === '') return fallback
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}
</script>

<template>
  <el-popover placement="top" :width="360" trigger="hover">
    <template #reference>
      <span class="ver-latest">
        <slot>{{ latestVersion || '—' }}</slot>
      </span>
    </template>

    <div v-if="versions?.length" class="ver-history">
      <div class="ver-history-title">历史版本</div>
      <div
        v-for="item in versions"
        :key="item.id"
        class="ver-history-row"
      >
        <span class="ver-no">
          {{ item.version }}
          <el-tag
            v-if="item.latest"
            size="small"
            type="success"
            effect="plain"
          >
            最新
          </el-tag>
        </span>
        <span class="ver-meta">{{ item.remark || '—' }}</span>
        <span class="ver-date">
          {{ formatDateTime(item.releasedAt || item.createdAt) }}
        </span>
      </div>
    </div>
    <div v-else class="ver-empty">暂无版本记录</div>
  </el-popover>
</template>

<style scoped>
.ver-latest {
  cursor: default;
  color: var(--el-color-primary);
  border-bottom: 1px dashed var(--el-color-primary-light-5);
}

.ver-history-title {
  font-weight: 600;
  margin-bottom: 8px;
  font-size: 13px;
}

.ver-history-row {
  display: grid;
  grid-template-columns: 90px 1fr auto;
  gap: 8px;
  font-size: 12px;
  padding: 4px 0;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.ver-history-row:last-child {
  border-bottom: none;
}

.ver-no {
  display: flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;
}

.ver-meta {
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ver-date {
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.ver-empty {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
