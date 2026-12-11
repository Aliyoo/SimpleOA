<template>
  <div class="oa-page-header">
    <div class="header-content">
      <div class="header-left">
        <el-button v-if="showBack" :icon="ArrowLeft" circle size="small" class="back-btn" @click="$emit('back')" />
        <div class="title-section">
          <h1 class="oa-page-title">
            {{ title }}
            <slot name="title-suffix"></slot>
          </h1>
          <p v-if="subtitle" class="oa-page-subtitle">{{ subtitle }}</p>
        </div>
      </div>
      <div class="header-extra">
        <slot name="extra"></slot>
      </div>
    </div>
    <slot name="footer"></slot>
  </div>
</template>

<script setup>
import { ArrowLeft } from '@element-plus/icons-vue'

defineProps({
  title: {
    type: String,
    required: true
  },
  subtitle: {
    type: String,
    default: ''
  },
  showBack: {
    type: Boolean,
    default: false
  }
})

defineEmits(['back'])
</script>

<style scoped>
.oa-page-header {
  margin-bottom: var(--oa-spacing-lg);
  padding: var(--oa-spacing-sm) 0;
  transition: all var(--oa-transition-base);
}

.header-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-left {
  display: flex;
  align-items: center;
  gap: var(--oa-spacing-base);
}

.title-section {
  display: flex;
  flex-direction: column;
}

.oa-page-title {
  margin: 0;
  font-size: var(--oa-font-size-xl);
  font-weight: var(--oa-font-weight-bold);
  color: var(--oa-text-primary);
  line-height: 1.2;
}

.oa-page-subtitle {
  margin: 4px 0 0 0;
  font-size: var(--oa-font-size-sm);
  color: var(--oa-text-secondary);
}

.header-extra {
  display: flex;
  align-items: center;
  gap: var(--oa-spacing-sm);
}

.back-btn {
  margin-right: var(--oa-spacing-xs);
}

/* 响应式调整 */
@media (max-width: 768px) {
  .oa-page-header {
    margin-bottom: var(--oa-spacing-base);
    padding: 0;
  }

  .header-content {
    align-items: stretch;
    flex-direction: column;
    gap: var(--oa-spacing-sm);
  }

  .header-left {
    min-width: 0;
    gap: var(--oa-spacing-sm);
  }

  .title-section {
    min-width: 0;
  }

  .oa-page-title {
    font-size: var(--oa-font-size-lg);
    overflow-wrap: anywhere;
  }

  .header-extra {
    width: 100%;
    flex-wrap: wrap;
  }

  .header-extra :deep(.el-button),
  .back-btn {
    min-height: 44px;
  }

  .header-extra :deep(.el-button) {
    flex: 1 1 auto;
    margin-left: 0;
  }
}
</style>
