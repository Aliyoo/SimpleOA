<template>
  <el-tabs
    v-model="activeTabName"
    :type="type"
    :closable="closable"
    :addable="addable"
    :editable="editable"
    :tab-position="tabPosition"
    :stretch="stretch"
    :before-leave="beforeLeave"
    @tab-click="handleTabClick"
    @tab-change="handleTabChange"
    @tab-remove="handleTabRemove"
    @tab-add="handleTabAdd"
    :class="['base-tabs', customClass]"
    v-bind="$attrs"
  >
    <slot />
  </el-tabs>
</template>

<script setup>
import { ref, watch, computed } from 'vue'

const props = defineProps({
  // 当前激活的 tab 名称
  modelValue: {
    type: [String, Number],
    default: ''
  },
  // Tab 风格类型：card | border-card
  type: {
    type: String,
    default: '',
    validator: (value) => ['', 'card', 'border-card'].includes(value)
  },
  // 标签是否可关闭
  closable: {
    type: Boolean,
    default: false
  },
  // 标签是否可增加
  addable: {
    type: Boolean,
    default: false
  },
  // 标签是否同时可增加和关闭
  editable: {
    type: Boolean,
    default: false
  },
  // 选项卡所在位置：top | right | bottom | left
  tabPosition: {
    type: String,
    default: 'top',
    validator: (value) => ['top', 'right', 'bottom', 'left'].includes(value)
  },
  // 标签的宽度是否自撑开
  stretch: {
    type: Boolean,
    default: false
  },
  // 切换标签之前的钩子，若返回 false 或者返回 Promise 且被 reject，则阻止切换
  beforeLeave: {
    type: Function,
    default: null
  },
  // 自定义类名
  customClass: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['update:modelValue', 'tab-click', 'tab-change', 'tab-remove', 'tab-add'])

// 内部激活的 tab 名称
const activeTabName = computed({
  get: () => props.modelValue,
  set: (value) => {
    emit('update:modelValue', value)
  }
})

// 处理 tab 点击事件
const handleTabClick = (tab) => {
  emit('tab-click', tab)
}

// 处理 tab 切换事件
const handleTabChange = (name) => {
  emit('tab-change', name)
}

// 处理 tab 移除事件
const handleTabRemove = (name) => {
  emit('tab-remove', name)
}

// 处理 tab 添加事件
const handleTabAdd = () => {
  emit('tab-add')
}
</script>

<style scoped>
.base-tabs {
  width: 100%;
}

/* 可以在这里添加一些默认样式 */
.base-tabs :deep(.el-tabs__header) {
  margin-bottom: 20px;
}

.base-tabs :deep(.el-tabs__content) {
  padding: 0;
}

@media (max-width: 768px) {
  .base-tabs :deep(.el-tabs__header) {
    margin-bottom: var(--oa-spacing-sm);
  }

  .base-tabs :deep(.el-tabs__nav-wrap) {
    padding-inline: var(--oa-spacing-xs);
  }

  .base-tabs :deep(.el-tabs__item) {
    min-height: 44px;
    padding-inline: var(--oa-spacing-sm);
  }
}
</style>
