<template>
  <div class="paged-table-container">
    <BaseTable
      :data="data"
      :columns="columns"
      :loading="loading"
      :current-page="currentPage"
      :page-size="pageSize"
      :total="total"
      :show-pagination="showPagination"
      :pagination-layout="paginationLayout"
      :page-sizes="pageSizes"
      v-bind="$attrs"
      @page-change="handlePageChange"
      @size-change="handleSizeChange"
    >
      <!-- 透传所有插槽 -->
      <template v-for="(_, name) in $slots" #[name]="slotProps">
        <slot :name="name" v-bind="slotProps || {}" />
      </template>
    </BaseTable>
  </div>
</template>

<script setup>
import { BaseTable } from './index'

const props = defineProps({
  // 表格数据
  data: {
    type: Array,
    default: () => []
  },
  // 列配置
  columns: {
    type: Array,
    required: true
  },
  // 加载状态
  loading: {
    type: Boolean,
    default: false
  },
  // 当前页码
  currentPage: {
    type: Number,
    default: 1
  },
  // 每页显示条数
  pageSize: {
    type: Number,
    default: 10
  },
  // 总条数
  total: {
    type: Number,
    default: 0
  },
  // 是否显示分页
  showPagination: {
    type: Boolean,
    default: true
  },
  // 分页布局
  paginationLayout: {
    type: String,
    default: 'total, sizes, prev, pager, next, jumper'
  },
  // 每页显示个数选择器的选项
  pageSizes: {
    type: Array,
    default: () => [10, 20, 50, 100]
  }
})

const emit = defineEmits(['page-change', 'size-change', 'update:currentPage', 'update:pageSize'])

// 处理页码变化
const handlePageChange = (page) => {
  emit('update:currentPage', page)
  emit('page-change', page)
}

// 处理每页条数变化
const handleSizeChange = (size) => {
  emit('update:pageSize', size)
  emit('size-change', size)
}
</script>

<style scoped>
.paged-table-container {
  width: 100%;
}
</style>
