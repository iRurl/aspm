<script setup>
import { computed } from 'vue'

const props = defineProps({
  logs: {
    type: Array,
    default: () => []
  },
  currentHandlerName: {
    type: String,
    default: ''
  },
  processHandlers: {
    type: Array,
    default: () => []
  }
})

const orderedLogs = computed(() => [...(props.logs || [])].reverse())
const hasLogs = computed(() => (props.logs?.length || 0) > 0)

function formatTime(value) {
  if (value == null || value === '') return '—'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}
</script>

<template>
  <el-popover
    placement="top"
    :width="380"
    trigger="hover"
    :disabled="!hasLogs"
    popper-class="handler-process-popper"
  >
    <template #reference>
      <span
        class="handler-pop-trigger"
        :class="{ 'is-hoverable': hasLogs }"
      >
        <slot>{{ currentHandlerName || '处理过程' }}</slot>
      </span>
    </template>

    <div class="handler-pop">
      <div class="handler-pop-head">处理人与过程</div>
      <div v-if="currentHandlerName" class="handler-pop-current">
        当前处理人：<strong>{{ currentHandlerName }}</strong>
      </div>
      <div v-if="processHandlers?.length" class="handler-pop-people">
        <el-tag
          v-for="person in processHandlers"
          :key="person.userId"
          size="small"
          effect="plain"
          style="margin: 0 4px 4px 0"
        >
          {{ person.displayName }}
        </el-tag>
      </div>
      <el-timeline class="handler-pop-timeline">
        <el-timeline-item
          v-for="item in orderedLogs"
          :key="item.id"
          :timestamp="formatTime(item.createdAt)"
          placement="top"
        >
          <div>
            <strong>{{ item.eventTypeLabel || item.eventType }}</strong>
            <span v-if="item.actorName"> · 操作人 {{ item.actorName }}</span>
          </div>
          <div v-if="item.toAssigneeName || item.fromAssigneeName" class="muted">
            <template v-if="item.eventType === 'REASSIGN'">
              {{ item.fromAssigneeName || '-' }} → {{ item.toAssigneeName || '-' }}
            </template>
            <template v-else-if="item.toAssigneeName">
              处理人：{{ item.toAssigneeName }}
            </template>
          </div>
          <div v-if="item.fromStage || item.toStage" class="muted">
            阶段：{{ item.fromStage || '-' }} → {{ item.toStage || '-' }}
          </div>
          <div v-if="item.remark">{{ item.remark }}</div>
        </el-timeline-item>
      </el-timeline>
    </div>
  </el-popover>
</template>

<style scoped>
.handler-pop-trigger.is-hoverable {
  cursor: help;
  border-bottom: 1px dashed var(--el-color-primary);
}

.handler-pop-head {
  font-weight: 600;
  margin-bottom: 8px;
}

.handler-pop-current {
  font-size: 13px;
  margin-bottom: 6px;
}

.handler-pop-people {
  margin-bottom: 10px;
}

.handler-pop-timeline {
  max-height: 320px;
  overflow: auto;
  padding-left: 2px;
}

.muted {
  color: var(--el-text-color-secondary);
  margin-top: 2px;
  font-size: 12px;
}
</style>
