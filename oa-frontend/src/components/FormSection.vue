<template>
  <div :class="['form-section', { 'form-section-card': card }]">
    <div v-if="title || $slots.header" class="section-header">
      <slot name="header">
        <h3>{{ title }}</h3>
      </slot>
      <div v-if="$slots.extra" class="section-extra">
        <slot name="extra" />
      </div>
    </div>
    <div class="form-content">
      <slot />
    </div>
  </div>
</template>

<script setup>
const props = defineProps({
  // 标题
  title: {
    type: String,
    default: ''
  },
  // 是否使用卡片样式
  card: {
    type: Boolean,
    default: false
  }
})
</script>

<style scoped>
.form-section {
  margin-bottom: 24px;
}

.form-section-card {
  background: var(--oa-card-bg);
  border-radius: var(--oa-border-radius);
  padding: 20px;
  box-shadow: var(--oa-card-shadow);
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--oa-border-color);
}

.section-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--oa-text-primary);
}

.section-extra {
  display: flex;
  align-items: center;
  gap: 8px;
}

.form-content {
  /* 内容区域默认样式 */
}

/* 当没有标题时，移除不必要的边距 */
.form-section:not(:has(.section-header)) .form-content {
  margin-top: 0;
}

@media (max-width: 768px) {
  .form-section {
    margin-bottom: var(--oa-spacing-base);
  }

  .form-section-card {
    padding: var(--oa-mobile-page-padding);
  }

  .section-header {
    align-items: flex-start;
    flex-wrap: wrap;
    gap: var(--oa-spacing-sm);
    margin-bottom: var(--oa-spacing-sm);
    padding-bottom: var(--oa-spacing-sm);
  }

  .section-extra {
    width: 100%;
    flex-wrap: wrap;
  }

  .section-extra :deep(.el-button) {
    min-height: 44px;
    margin-left: 0;
  }
}
</style>
