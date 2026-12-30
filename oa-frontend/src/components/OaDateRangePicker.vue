<template>
  <el-date-picker
    v-if="!isMobile"
    :model-value="modelValue"
    :type="type"
    :range-separator="rangeSeparator"
    :start-placeholder="startPlaceholder"
    :end-placeholder="endPlaceholder"
    :format="resolvedFormat"
    :value-format="resolvedValueFormat"
    :shortcuts="shortcuts"
    :clearable="clearable"
    :disabled="disabled"
    :default-value="defaultValue"
    class="oa-date-range-picker__desktop"
    @update:model-value="emitRange"
  />
  <div v-else class="oa-date-range-picker" :class="{ 'is-disabled': disabled }">
    <div class="oa-date-range-picker__inputs">
      <el-date-picker
        :model-value="startValue"
        :type="singlePickerType"
        :placeholder="startPlaceholder"
        :format="resolvedFormat"
        :value-format="resolvedValueFormat"
        :clearable="clearable"
        :disabled="disabled"
        class="oa-date-range-picker__input"
        @update:model-value="handleStartChange"
      />
      <span class="oa-date-range-picker__sep" aria-hidden="true">{{ rangeSeparator }}</span>
      <el-date-picker
        :model-value="endValue"
        :type="singlePickerType"
        :placeholder="endPlaceholder"
        :format="resolvedFormat"
        :value-format="resolvedValueFormat"
        :clearable="clearable"
        :disabled="disabled"
        class="oa-date-range-picker__input"
        @update:model-value="handleEndChange"
      />
    </div>
    <div v-if="showQuickShortcuts && quickOptions.length" class="oa-date-range-picker__shortcuts" role="group" aria-label="快捷时间范围">
      <button
        v-for="item in quickOptions"
        :key="item.label"
        type="button"
        class="oa-date-range-picker__chip"
        :disabled="disabled"
        @click="applyQuickOption(item)"
      >
        {{ item.label }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useViewport } from '@/composables/useViewport'

const props = defineProps({
  modelValue: {
    type: Array,
    default: null
  },
  type: {
    type: String,
    default: 'daterange',
    validator: (value) => ['daterange', 'monthrange'].includes(value)
  },
  valueFormat: {
    type: String,
    default: ''
  },
  format: {
    type: String,
    default: ''
  },
  startPlaceholder: {
    type: String,
    default: '开始日期'
  },
  endPlaceholder: {
    type: String,
    default: '结束日期'
  },
  rangeSeparator: {
    type: String,
    default: '至'
  },
  shortcuts: {
    type: Array,
    default: undefined
  },
  clearable: {
    type: Boolean,
    default: true
  },
  disabled: {
    type: Boolean,
    default: false
  },
  defaultValue: {
    type: [Date, Array],
    default: undefined
  },
  showQuickShortcuts: {
    type: Boolean,
    default: true
  }
})

const emit = defineEmits(['update:modelValue', 'change'])
const { isMobile } = useViewport()

const singlePickerType = computed(() => (props.type === 'monthrange' ? 'month' : 'date'))
const resolvedValueFormat = computed(
  () => props.valueFormat || (props.type === 'monthrange' ? 'YYYY-MM' : 'YYYY-MM-DD')
)
const resolvedFormat = computed(() => props.format || resolvedValueFormat.value)

const startValue = computed(() => (Array.isArray(props.modelValue) ? props.modelValue[0] || '' : ''))
const endValue = computed(() => (Array.isArray(props.modelValue) ? props.modelValue[1] || '' : ''))

const pad = (num) => String(num).padStart(2, '0')
const formatDate = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
const formatMonth = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}`

const emitRange = (value) => {
  const normalized =
    Array.isArray(value) && value.length === 2 && value[0] && value[1] ? [value[0], value[1]] : null
  emit('update:modelValue', normalized)
  emit('change', normalized)
}

const normalizeOrder = (start, end) => {
  if (!start && !end) return null
  if (start && end && start > end) {
    return [end, start]
  }
  return [start || '', end || '']
}

const handleStartChange = (value) => {
  const next = normalizeOrder(value || '', endValue.value)
  if (!next) {
    emit('update:modelValue', null)
    emit('change', null)
    return
  }
  if (next[0] && next[1]) {
    emitRange(next)
  } else {
    emit('update:modelValue', next)
  }
}

const handleEndChange = (value) => {
  const next = normalizeOrder(startValue.value, value || '')
  if (!next) {
    emit('update:modelValue', null)
    emit('change', null)
    return
  }
  if (next[0] && next[1]) {
    emitRange(next)
  } else {
    emit('update:modelValue', next)
  }
}

const quickOptions = computed(() => {
  const now = new Date()
  if (props.type === 'monthrange') {
    const monthsAgo = (count) => {
      const d = new Date(now.getFullYear(), now.getMonth() - count, 1)
      return formatMonth(d)
    }
    return [
      { label: '近3月', range: () => [monthsAgo(2), formatMonth(now)] },
      { label: '近6月', range: () => [monthsAgo(5), formatMonth(now)] },
      { label: '今年', range: () => [`${now.getFullYear()}-01`, formatMonth(now)] }
    ]
  }

  return [
    {
      label: '本周',
      range: () => {
        const day = now.getDay() || 7
        const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - day + 1)
        const sunday = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + 6)
        return [formatDate(monday), formatDate(sunday)]
      }
    },
    {
      label: '本月',
      range: () => {
        const first = new Date(now.getFullYear(), now.getMonth(), 1)
        const last = new Date(now.getFullYear(), now.getMonth() + 1, 0)
        return [formatDate(first), formatDate(last)]
      }
    },
    {
      label: '上月',
      range: () => {
        const first = new Date(now.getFullYear(), now.getMonth() - 1, 1)
        const last = new Date(now.getFullYear(), now.getMonth(), 0)
        return [formatDate(first), formatDate(last)]
      }
    },
    {
      label: '近30天',
      range: () => {
        const start = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 29)
        return [formatDate(start), formatDate(now)]
      }
    }
  ]
})

const applyQuickOption = (item) => {
  emitRange(item.range())
}
</script>

<style scoped>
.oa-date-range-picker {
  width: 100% !important;
  max-width: 100%;
  min-width: 0;
  --el-date-editor-width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.oa-date-range-picker__inputs {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
  align-items: center;
  gap: 6px;
  width: 100%;
  min-width: 0;
}

.oa-date-range-picker__input {
  width: 100% !important;
  min-width: 0;
}

.oa-date-range-picker__inputs :deep(.el-date-editor),
.oa-date-range-picker__inputs :deep(.el-date-editor.el-input),
.oa-date-range-picker__inputs :deep(.el-date-editor.el-input__wrapper) {
  width: 100% !important;
  min-width: 0 !important;
  max-width: 100% !important;
  box-sizing: border-box;
}

.oa-date-range-picker__inputs :deep(.el-input__inner) {
  width: 100%;
  min-width: 0;
}

.oa-date-range-picker__sep {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
}

.oa-date-range-picker__shortcuts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.oa-date-range-picker__chip {
  flex: 0 0 auto;
  min-height: 36px;
  padding: 4px 12px;
  border: 1px solid var(--oa-border-base);
  border-radius: 999px;
  background: var(--oa-bg-white);
  color: var(--oa-text-regular);
  font-size: var(--oa-font-size-xs);
  cursor: pointer;
}

.oa-date-range-picker__chip:active {
  background: var(--oa-primary-light-9);
  border-color: var(--oa-primary-color);
  color: var(--oa-primary-color);
}

.oa-date-range-picker__chip:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

@media (max-width: 430px) {
  .oa-date-range-picker__inputs {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }

  .oa-date-range-picker__sep {
    display: none;
  }
}
</style>
