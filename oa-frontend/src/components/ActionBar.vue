<template>
  <div :class="['action-bar', `action-bar-${align}`]">
    <div v-if="$slots.left" class="action-bar-left">
      <slot name="left" />
    </div>
    <div class="action-bar-content">
      <slot />
    </div>
    <div v-if="$slots.right" class="action-bar-right">
      <slot name="right" />
    </div>
  </div>
</template>

<script setup>
const props = defineProps({
  // 对齐方式: left, center, right, space-between
  align: {
    type: String,
    default: 'right',
    validator: (value) => ['left', 'center', 'right', 'space-between'].includes(value)
  }
})
</script>

<style scoped>
.action-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 0;
  margin-top: 24px;
}

.action-bar-left {
  justify-content: flex-start;
}

.action-bar-center {
  justify-content: center;
}

.action-bar-right {
  justify-content: flex-end;
}

.action-bar-space-between {
  justify-content: space-between;
}

.action-bar-content {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
}

/* 当设置为 right 对齐时，让内容靠右 */
.action-bar-right .action-bar-content {
  justify-content: flex-end;
}

/* 当设置为 center 对齐时，让内容居中 */
.action-bar-center .action-bar-content {
  justify-content: center;
}

/* 当设置为 left 对齐时，让内容靠左 */
.action-bar-left .action-bar-content {
  justify-content: flex-start;
}

/* space-between 模式下的特殊处理 */
.action-bar-space-between .action-bar-left {
  flex: 0 0 auto;
}

.action-bar-space-between .action-bar-content {
  flex: 1;
  justify-content: flex-end;
}

.action-bar-space-between .action-bar-right {
  flex: 0 0 auto;
}

/* 按钮组内的按钮间距 */
.action-bar :deep(.el-button + .el-button) {
  margin-left: 0;
}

@media (max-width: 768px) {
  .action-bar {
    align-items: stretch;
    flex-direction: column;
    gap: var(--oa-spacing-sm);
    margin-top: var(--oa-spacing-base);
    padding: var(--oa-spacing-sm) 0;
  }

  .action-bar-content,
  .action-bar-left,
  .action-bar-right {
    display: grid;
    width: 100%;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: var(--oa-spacing-sm);
  }

  .action-bar :deep(.el-button) {
    width: 100%;
    min-height: 44px;
    margin-left: 0;
  }
}
</style>
