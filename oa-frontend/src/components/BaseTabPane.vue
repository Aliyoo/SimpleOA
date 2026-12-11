<template>
  <el-tab-pane
    :label="label"
    :name="name"
    :disabled="disabled"
    :closable="closable"
    :lazy="lazy"
    :label-class="labelClass"
    :class="['base-tab-pane', customClass]"
    v-bind="$attrs"
  >
    <template v-if="$slots.label" #label>
      <slot name="label" />
    </template>
    <slot />
  </el-tab-pane>
</template>

<script setup>
defineProps({
  // 选项卡标题
  label: {
    type: String,
    default: ''
  },
  // 与选项卡绑定值 value 对应的标识符，表示选项卡别名
  name: {
    type: [String, Number],
    required: true
  },
  // 是否禁用
  disabled: {
    type: Boolean,
    default: false
  },
  // 标签是否可关闭
  closable: {
    type: Boolean,
    default: false
  },
  // 标签是否延迟渲染
  lazy: {
    type: Boolean,
    default: false
  },
  // 标签样式类名
  labelClass: {
    type: String,
    default: ''
  },
  // 自定义类名
  customClass: {
    type: String,
    default: ''
  }
})
</script>

<style scoped>
.base-tab-pane {
  /* 可以在这里添加一些默认样式 */
}
</style>

