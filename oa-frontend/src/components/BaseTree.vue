<template>
  <div class="base-tree-container">
    <el-tree ref="treeRef" v-bind="treeProps" :data="data" :props="treeProps" :node-key="nodeKey"
      :default-expanded-keys="defaultExpandedKeys" :default-checked-keys="defaultCheckedKeys"
      :expand-on-click-node="expandOnClickNode" :check-on-click-node="checkOnClickNode" :show-checkbox="showCheckbox"
      :check-strictly="checkStrictly" :default-expand-all="defaultExpandAll" :render-after-expand="renderAfterExpand"
      :accordion="accordion" :indent="indent" :icon="icon" :lazy="lazy" :load="load"
      :highlight-current="highlightCurrent" :current-node-key="currentNodeKey" :draggable="draggable"
      :allow-drop="allowDrop" :allow-drag="allowDrag" :auto-expand-parent="autoExpandParent" :line="line" :size="size"
      :filter-node-method="filterNodeMethod" :filter-text="filterText" @node-click="handleNodeClick"
      @node-contextmenu="handleNodeContextmenu" @node-dblclick="handleNodeDblclick" @node-expand="handleNodeExpand"
      @node-collapse="handleNodeCollapse" @check-change="handleCheckChange" @check="handleCheck"
      @current-change="handleCurrentChange" @node-drop="handleNodeDrop" @node-drag-start="handleNodeDragStart"
      @node-drag-enter="handleNodeDragEnter" @node-drag-leave="handleNodeDragLeave" @node-drag-over="handleNodeDragOver"
      @node-drag-end="handleNodeDragEnd" @load="handleLoad" @filter-change="handleFilterChange">
      <!-- 自定义节点内容 -->
      <slot name="default" v-bind="{ node, data, store }">
        <template v-if="renderContent">
          <component :is="renderContent" :node="node" :data="data" :store="store" />
        </template>
        <template v-else>
          {{ node.label }}
        </template>
      </slot>
      <!-- 前置内容 -->
      <slot name="prepend"></slot>
      <!-- 后置内容 -->
      <slot name="append"></slot>
    </el-tree>
  </div>
</template>

<script setup>
import { ref } from 'vue'

// 定义props
const props = defineProps({
  // 树数据
  data: {
    type: Array,
    default: () => []
  },
  // 配置项
  treeProps: {
    type: Object,
    default: () => ({ label: 'label', children: 'children' })
  },
  // 节点唯一标识
  nodeKey: {
    type: String,
    default: 'id'
  },
  // 默认展开的节点key
  defaultExpandedKeys: {
    type: Array,
    default: () => []
  },
  // 默认选中的节点key
  defaultCheckedKeys: {
    type: Array,
    default: () => []
  },
  // 点击节点时展开/折叠节点
  expandOnClickNode: {
    type: Boolean,
    default: true
  },
  // 点击节点时选中节点
  checkOnClickNode: {
    type: Boolean,
    default: false
  },
  // 显示复选框
  showCheckbox: {
    type: Boolean,
    default: false
  },
  // 严格的父子节点选中规则
  checkStrictly: {
    type: Boolean,
    default: false
  },
  // 默认展开所有节点
  defaultExpandAll: {
    type: Boolean,
    default: false
  },
  // 是否在第一次展开某个树节点后才渲染其子节点
  renderAfterExpand: {
    type: Boolean,
    default: true
  },
  // 手风琴模式
  accordion: {
    type: Boolean,
    default: false
  },
  // 缩进大小
  indent: {
    type: Number,
    default: 16
  },
  // 自定义图标
  icon: {
    type: [String, Object],
    default: ''
  },
  // 是否懒加载
  lazy: {
    type: Boolean,
    default: false
  },
  // 加载函数
  load: {
    type: Function,
    default: null
  },
  // 是否高亮当前节点
  highlightCurrent: {
    type: Boolean,
    default: false
  },
  // 当前节点key
  currentNodeKey: {
    type: [String, Number],
    default: ''
  },
  // 是否可拖拽
  draggable: {
    type: Boolean,
    default: false
  },
  // 拖拽时判定目标节点能否被放置
  allowDrop: {
    type: Function,
    default: null
  },
  // 拖拽时判定节点能否被拖拽
  allowDrag: {
    type: Function,
    default: null
  },
  // 展开子节点的时候是否自动展开父节点
  autoExpandParent: {
    type: Boolean,
    default: true
  },
  // 是否显示连接线
  line: {
    type: Boolean,
    default: false
  },
  // 树的尺寸
  size: {
    type: String,
    default: 'default'
  },
  // 节点过滤方法
  filterNodeMethod: {
    type: Function,
    default: null
  },
  // 过滤文本
  filterText: {
    type: String,
    default: ''
  },
  // 自定义节点渲染函数
  renderContent: {
    type: [Function, Object],
    default: null
  }
})

// 定义事件
const emit = defineEmits([
  'node-click',
  'node-contextmenu',
  'node-dblclick',
  'node-expand',
  'node-collapse',
  'check-change',
  'check',
  'current-change',
  'node-drop',
  'node-drag-start',
  'node-drag-enter',
  'node-drag-leave',
  'node-drag-over',
  'node-drag-end',
  'load',
  'filter-change'
])

// 树实例
const treeRef = ref(null)

// 事件处理函数
const handleNodeClick = (data, node, component) => {
  emit('node-click', data, node, component)
}

const handleNodeContextmenu = (event, data, node, component) => {
  emit('node-contextmenu', event, data, node, component)
}

const handleNodeDblclick = (data, node, component) => {
  emit('node-dblclick', data, node, component)
}

const handleNodeExpand = (data, node, component) => {
  emit('node-expand', data, node, component)
}

const handleNodeCollapse = (data, node, component) => {
  emit('node-collapse', data, node, component)
}

const handleCheckChange = (data, checked, indeterminate) => {
  emit('check-change', data, checked, indeterminate)
}

const handleCheck = (data, checked, indeterminate) => {
  emit('check', data, checked, indeterminate)
}

const handleCurrentChange = (data, node) => {
  emit('current-change', data, node)
}

const handleNodeDrop = (draggingNode, dropNode, dropType, event) => {
  emit('node-drop', draggingNode, dropNode, dropType, event)
}

const handleNodeDragStart = (node, event) => {
  emit('node-drag-start', node, event)
}

const handleNodeDragEnter = (draggingNode, dropNode, event) => {
  emit('node-drag-enter', draggingNode, dropNode, event)
}

const handleNodeDragLeave = (draggingNode, dropNode, event) => {
  emit('node-drag-leave', draggingNode, dropNode, event)
}

const handleNodeDragOver = (draggingNode, dropNode, event) => {
  emit('node-drag-over', draggingNode, dropNode, event)
}

const handleNodeDragEnd = (draggingNode, dropNode, dropType, event) => {
  emit('node-drag-end', draggingNode, dropNode, dropType, event)
}

const handleLoad = (node, resolve) => {
  emit('load', node, resolve)
}

const handleFilterChange = (value) => {
  emit('filter-change', value)
}

// 暴露方法
defineExpose({
  // 获取树实例
  treeRef,
  // 根据key获取节点
  getNode: (key) => {
    return treeRef.value?.getNode(key)
  },
  // 设置当前节点
  setCurrentNode: (node) => {
    return treeRef.value?.setCurrentNode(node)
  },
  // 设置选中的节点
  setCheckedNodes: (nodes, leafOnly = false) => {
    return treeRef.value?.setCheckedNodes(nodes, leafOnly)
  },
  // 获取选中的节点
  getCheckedNodes: (leafOnly = false) => {
    return treeRef.value?.getCheckedNodes(leafOnly)
  },
  // 设置选中的节点key
  setCheckedKeys: (keys, leafOnly = false) => {
    return treeRef.value?.setCheckedKeys(keys, leafOnly)
  },
  // 获取选中的节点key
  getCheckedKeys: (leafOnly = false) => {
    return treeRef.value?.getCheckedKeys(leafOnly)
  },
  // 设置半选中的节点key
  setHalfCheckedKeys: (keys) => {
    return treeRef.value?.setHalfCheckedKeys(keys)
  },
  // 获取半选中的节点key
  getHalfCheckedKeys: () => {
    return treeRef.value?.getHalfCheckedKeys()
  },
  // 设置展开的节点
  setExpandedNodes: (nodes) => {
    return treeRef.value?.setExpandedNodes(nodes)
  },
  // 获取展开的节点
  getExpandedNodes: () => {
    return treeRef.value?.getExpandedNodes()
  },
  // 设置展开的节点key
  setExpandedKeys: (keys) => {
    return treeRef.value?.setExpandedKeys(keys)
  },
  // 获取展开的节点key
  getExpandedKeys: () => {
    return treeRef.value?.getExpandedKeys()
  },
  // 过滤节点
  filter: (value) => {
    return treeRef.value?.filter(value)
  },
  // 更新节点的子节点
  updateKeyChildren: (key, data) => {
    return treeRef.value?.updateKeyChildren(key, data)
  },
  // 移除节点
  remove: (data) => {
    return treeRef.value?.remove(data)
  },
  // 追加节点
  append: (data, parentNode) => {
    return treeRef.value?.append(data, parentNode)
  },
  // 在指定节点前插入节点
  insertBefore: (data, refNode) => {
    return treeRef.value?.insertBefore(data, refNode)
  },
  // 在指定节点后插入节点
  insertAfter: (data, refNode) => {
    return treeRef.value?.insertAfter(data, refNode)
  },
  // 获取当前节点
  getCurrentNode: () => {
    return treeRef.value?.getCurrentNode()
  }
})
</script>

<style scoped lang="scss">
.base-tree-container {
  width: 100%;
  height: 100%;
  overflow: auto;
}
</style>