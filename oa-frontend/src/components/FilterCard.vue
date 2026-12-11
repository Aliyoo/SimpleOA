<template>
  <div class="filter-card oa-filter-card">
    <el-form :model="formData" :inline="inline" :label-width="labelWidth" label-position="top">
      <slot name="prepend" />

      <el-form-item v-for="filter in filters" :key="filter.prop" :label="filter.label" :prop="filter.prop">
        <!-- 输入框 -->
        <el-input
          v-if="filter.type === 'input'"
          v-model="formData[filter.prop]"
          :placeholder="filter.placeholder || `请输入${filter.label}`"
          :clearable="filter.clearable !== false"
          :style="{ width: filter.width || '200px' }"
          @clear="handleClear"
          @keyup.enter="handleSubmit"
        />

        <!-- 下拉选择框 -->
        <el-select
          v-else-if="filter.type === 'select'"
          v-model="formData[filter.prop]"
          :placeholder="filter.placeholder || `请选择${filter.label}`"
          :clearable="filter.clearable !== false"
          :multiple="filter.multiple"
          :style="{ width: filter.width || '150px' }"
          @change="handleChange(filter.prop)"
        >
          <el-option v-for="option in filter.options" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>

        <!-- 日期选择器 -->
        <el-date-picker
          v-else-if="filter.type === 'date'"
          v-model="formData[filter.prop]"
          :type="filter.dateType || 'date'"
          :placeholder="filter.placeholder || `请选择${filter.label}`"
          :clearable="filter.clearable !== false"
          :format="filter.format || 'YYYY-MM-DD'"
          :value-format="filter.valueFormat || 'YYYY-MM-DD'"
          :style="{ width: filter.width || '200px' }"
          @change="handleChange(filter.prop)"
        />

        <!-- 日期范围选择器 -->
        <el-date-picker
          v-else-if="filter.type === 'daterange'"
          v-model="formData[filter.prop]"
          type="daterange"
          range-separator="至"
          :start-placeholder="filter.startPlaceholder || '开始日期'"
          :end-placeholder="filter.endPlaceholder || '结束日期'"
          :clearable="filter.clearable !== false"
          :format="filter.format || 'YYYY-MM-DD'"
          :value-format="filter.valueFormat || 'YYYY-MM-DD'"
          :style="{ width: filter.width || '250px' }"
          @change="handleChange(filter.prop)"
        />

        <!-- 数字输入框 -->
        <el-input-number
          v-else-if="filter.type === 'number'"
          v-model="formData[filter.prop]"
          :min="filter.min"
          :max="filter.max"
          :step="filter.step || 1"
          :precision="filter.precision"
          :style="{ width: filter.width || '150px' }"
          @change="handleChange(filter.prop)"
        />

        <!-- 自定义插槽 -->
        <slot v-else-if="filter.type === 'slot'" :name="filter.prop" :filter="filter" />
      </el-form-item>

      <slot name="append" />

      <!-- 操作按钮 -->
      <el-form-item v-if="!hideActions">
        <el-button type="primary" :icon="Search" @click="handleSubmit">
          {{ searchText }}
        </el-button>
        <el-button @click="handleReset">
          {{ resetText }}
        </el-button>
        <slot name="actions" />
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'
import { Search } from '@element-plus/icons-vue'

const props = defineProps({
  // 筛选配置数组
  filters: {
    type: Array,
    default: () => [],
    validator: (filters) => {
      return filters.every((filter) => filter.prop && filter.type)
    }
  },
  // 初始值
  modelValue: {
    type: Object,
    default: () => ({})
  },
  // 是否内联布局
  inline: {
    type: Boolean,
    default: true
  },
  // 标签宽度
  labelWidth: {
    type: String,
    default: 'auto'
  },
  // 隐藏操作按钮
  hideActions: {
    type: Boolean,
    default: false
  },
  // 搜索按钮文字
  searchText: {
    type: String,
    default: '查询'
  },
  // 重置按钮文字
  resetText: {
    type: String,
    default: '重置'
  }
})

const emit = defineEmits(['update:modelValue', 'submit', 'reset', 'change'])

// 表单数据
const formData = reactive({ ...props.modelValue })

// 监听 modelValue 变化
watch(
  () => props.modelValue,
  (newVal) => {
    Object.assign(formData, newVal)
  },
  { deep: true }
)

// 监听 formData 变化，同步到父组件
watch(
  formData,
  (newVal) => {
    emit('update:modelValue', { ...newVal })
  },
  { deep: true }
)

// 提交搜索
const handleSubmit = () => {
  emit('submit', { ...formData })
}

// 重置表单
const handleReset = () => {
  // 重置为空对象，保留 filters 中定义的字段
  const resetData = {}
  props.filters.forEach((filter) => {
    resetData[filter.prop] = filter.defaultValue !== undefined ? filter.defaultValue : null
  })
  Object.assign(formData, resetData)
  emit('reset', { ...formData })
  emit('submit', { ...formData })
}

// 清除单个字段
const handleClear = () => {
  emit('submit', { ...formData })
}

// 字段值变化
const handleChange = (prop) => {
  emit('change', prop, formData[prop])
}
</script>

<style scoped>
.filter-card {
  margin-bottom: 16px;
}

.filter-card :deep(.el-form-item) {
  margin-bottom: 0;
}

.filter-card :deep(.el-form--inline .el-form-item) {
  margin-right: 16px;
}

.filter-card :deep(.el-form-item__label) {
  padding-bottom: 4px;
}

@media (max-width: 768px) {
  .filter-card {
    margin-bottom: var(--oa-spacing-sm);
  }

  .filter-card :deep(.el-form--inline .el-form-item) {
    width: 100%;
    margin: 0 0 var(--oa-spacing-sm);
  }

  .filter-card :deep(.el-form-item:last-child .el-form-item__content) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--oa-spacing-sm);
  }

  .filter-card :deep(.el-form-item:last-child .el-button) {
    width: 100%;
    min-height: 44px;
    margin-left: 0;
  }
}
</style>
