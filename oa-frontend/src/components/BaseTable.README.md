# BaseTable 组件文档

一个功能全面的 Element Plus Table 封装组件，提供了丰富的配置选项和便捷的功能。

## 功能特性

- ✅ 完整的 el-table 属性支持
- ✅ 列配置化（支持排序、筛选、格式化等）
- ✅ 选择功能（单选/多选）
- ✅ 索引列
- ✅ 操作列（可配置操作按钮）
- ✅ 分页功能
- ✅ 工具栏（刷新、导出、批量操作等）
- ✅ 列设置（显示/隐藏列）
- ✅ 自定义插槽支持
- ✅ 树形表格支持
- ✅ 合并单元格支持
- ✅ 合计行支持
- ✅ 响应式设计
- ✅ TypeScript 友好

## 基础用法

```vue
<template>
  <BaseTable
    :data="tableData"
    :columns="columns"
    :loading="loading"
    :total="total"
    :current-page="currentPage"
    :page-size="pageSize"
    @page-change="handlePageChange"
    @size-change="handleSizeChange"
  />
</template>

<script setup>
import { ref } from 'vue'
import { BaseTable } from '@/components'

const tableData = ref([
  { id: 1, name: '张三', age: 25, email: 'zhangsan@example.com' },
  { id: 2, name: '李四', age: 30, email: 'lisi@example.com' }
])

const columns = [
  { prop: 'name', label: '姓名', width: 120 },
  { prop: 'age', label: '年龄', width: 100, sortable: true },
  { prop: 'email', label: '邮箱', minWidth: 200 }
]

const loading = ref(false)
const total = ref(100)
const currentPage = ref(1)
const pageSize = ref(10)

const handlePageChange = (page) => {
  currentPage.value = page
  // 加载数据
}

const handleSizeChange = (size) => {
  pageSize.value = size
  // 加载数据
}
</script>
```

## Props

### 数据相关

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| data | 表格数据 | Array | [] |
| columns | 列配置 | Array | [] |
| loading | 加载状态 | Boolean | false |
| rowKey | 行数据的 Key | String/Function | 'id' |

### 列配置 (columns)

列配置是一个对象数组，每个对象支持以下属性：

```javascript
{
  prop: 'name',              // 字段名（支持嵌套，如 'user.name'）
  label: '姓名',              // 列标题
  width: 120,                // 列宽度
  minWidth: 100,             // 最小宽度
  fixed: 'left',             // 固定列：'left' | 'right' | true | false
  align: 'left',              // 对齐方式：'left' | 'center' | 'right'
  headerAlign: 'left',       // 表头对齐方式
  sortable: true,            // 是否可排序
  sortMethod: Function,      // 自定义排序方法
  sortBy: String/Array,      // 指定排序的字段
  sortOrders: Array,         // 排序的先后顺序
  filters: Array,            // 筛选选项
  filterMethod: Function,    // 自定义筛选方法
  filterMultiple: Boolean,   // 是否多选筛选
  formatter: Function,       // 格式化函数
  showOverflowTooltip: Boolean, // 是否显示 tooltip
  className: String,         // 列的 className
  labelClassName: String,    // 当前列标题的自定义类名
  resizable: Boolean,        // 是否可调整列宽
  slot: String,              // 自定义列内容的插槽名
  headerSlot: String,        // 自定义表头的插槽名
  render: Component,         // 自定义渲染组件
  hidden: Boolean,           // 是否隐藏
  show: Boolean             // 是否显示（优先级高于 hidden）
}
```

### 表格样式

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| height | 表格高度 | String/Number | - |
| maxHeight | 表格最大高度 | String/Number | - |
| stripe | 是否为斑马纹表格 | Boolean | false |
| border | 是否带有纵向边框 | Boolean | true |
| size | 表格尺寸 | String | 'default' |
| highlightCurrentRow | 是否要高亮当前行 | Boolean | false |
| emptyText | 空数据时显示的文本 | String | '暂无数据' |

### 选择功能

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| showSelection | 是否显示选择列 | Boolean | false |
| selectionWidth | 选择列宽度 | Number | 55 |
| selectable | 指定行是否可选择 | Function | - |
| reserveSelection | 数据更新后是否保留选择 | Boolean | false |

### 索引列

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| showIndex | 是否显示索引列 | Boolean | false |
| indexLabel | 索引列标签 | String | '#' |
| indexWidth | 索引列宽度 | Number | 60 |
| indexMethod | 自定义索引计算方法 | Function | - |

### 操作列

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| showActionColumn | 是否显示操作列 | Boolean | false |
| actionColumnLabel | 操作列标签 | String | '操作' |
| actionColumnWidth | 操作列宽度 | Number/String | 'auto' |
| actionColumnFixed | 操作列是否固定 | Boolean/String | false |
| actionColumnAlign | 操作列对齐方式 | String | 'center' |
| actions | 操作按钮配置 | Array | [] |

### 操作按钮配置 (actions)

```javascript
{
  label: '编辑',              // 按钮文本
  type: 'primary',           // 按钮类型
  size: 'small',             // 按钮尺寸
  icon: Edit,                // 图标
  disabled: Function,        // 是否禁用（函数返回 true/false）
  loading: Function,         // 是否加载中（函数返回 true/false）
  handler: Function,         // 点击处理函数
  link: Boolean,             // 是否为链接按钮
  text: Boolean              // 是否为文本按钮
}
```

### 分页

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| showPagination | 是否显示分页 | Boolean | true |
| currentPage | 当前页码 | Number | 1 |
| pageSize | 每页显示条目个数 | Number | 10 |
| pageSizes | 每页显示个数选择器的选项 | Array | [10, 20, 50, 100] |
| total | 总条目数 | Number | 0 |
| paginationLayout | 组件布局 | String | 'total, sizes, prev, pager, next, jumper' |
| paginationBackground | 是否为分页按钮添加背景色 | Boolean | true |
| paginationSmall | 是否使用小型分页样式 | Boolean | false |
| paginationDisabled | 是否禁用分页 | Boolean | false |

### 工具栏

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| showToolbar | 是否显示工具栏 | Boolean | false |
| showExport | 是否显示导出按钮 | Boolean | false |
| showRefresh | 是否显示刷新按钮 | Boolean | false |
| showColumnSetting | 是否显示列设置按钮 | Boolean | false |
| exportFileName | 导出文件名 | String | 'table-data' |

### 树形表格

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| defaultExpandAll | 是否默认展开所有行 | Boolean | false |
| expandRowKeys | 可以通过该属性设置 Table 目前的展开行 | Array | - |
| defaultExpandedRowKeys | 默认展开的行 | Array | [] |
| indent | 展示树形数据时，树节点的缩进 | Number | 16 |
| lazy | 是否懒加载子节点数据 | Boolean | false |
| load | 加载子节点数据的函数 | Function | - |
| treeProps | 渲染嵌套数据的配置选项 | Object | { children: 'children', hasChildren: 'hasChildren' } |

### 其他

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| defaultSort | 默认排序 | Object | - |
| showSummary | 是否在表尾显示合计行 | Boolean | false |
| summaryMethod | 自定义的合计计算方法 | Function | - |
| spanMethod | 合并行或列的计算方法 | Function | - |
| containerClass | 容器类名 | String | '' |

## Events

| 事件名 | 说明 | 参数 |
|--------|------|------|
| select | 当用户手动勾选数据行的 Checkbox 时触发 | selection, row |
| select-all | 当用户手动勾选全选 Checkbox 时触发 | selection |
| selection-change | 当选择项发生变化时会触发该事件 | selection |
| cell-click | 当某个单元格被点击时会触发该事件 | row, column, cell, event |
| cell-dblclick | 当某个单元格被双击击时会触发该事件 | row, column, cell, event |
| row-click | 当某一行被点击时会触发该事件 | row, column, event |
| row-dblclick | 当某一行被双击时会触发该事件 | row, column, event |
| sort-change | 当表格的排序条件发生变化的时候会触发该事件 | { column, prop, order } |
| filter-change | 当表格的筛选条件发生变化的时候会触发该事件 | filters |
| current-change | 当表格的当前行发生变化的时候会触发该事件 | currentRow, oldCurrentRow |
| expand-change | 当用户展开或收起某一行的时候会触发该事件 | row, expandedRows |
| page-change | 当前页改变时触发 | page |
| size-change | 每页条数改变时触发 | size |
| refresh | 点击刷新按钮时触发 | - |
| export | 点击导出按钮时触发 | data, fileName |
| action | 点击操作按钮时触发 | action, row, index |
| batch-delete | 点击批量删除按钮时触发 | selectedRows |

## Slots

| 插槽名 | 说明 | 参数 |
|--------|------|------|
| toolbar-left | 工具栏左侧内容 | - |
| toolbar-right | 工具栏右侧内容 | - |
| empty | 空数据时显示的内容 | - |
| action | 操作列内容 | { row, column, $index } |
| expand | 展开行内容 | { row, column, $index } |
| [column.slot] | 自定义列内容 | { row, column, $index, value } |
| [column.headerSlot] | 自定义表头 | { column, index } |

## Methods

通过 ref 可以访问到以下方法：

| 方法名 | 说明 | 参数 |
|--------|------|------|
| clearSelection | 用于多选表格，清空用户的选择 | - |
| toggleRowSelection | 用于多选表格，切换某一行的选中状态 | row, selected |
| toggleAllSelection | 用于多选表格，切换全选和全不选 | - |
| setCurrentRow | 用于单选表格，设定某一行为选中行 | row |
| clearSort | 用于清空排序条件，数据会恢复成未排序的状态 | - |
| clearFilter | 用于清空筛选条件，数据会恢复成未筛选的状态 | columnKeys |
| doLayout | 对表格进行重新布局 | - |
| scrollTo | 滚动到指定位置 | options |
| setScrollTop | 设置垂直滚动位置 | top |
| setScrollLeft | 设置横向滚动位置 | left |
| getSelectedRows | 获取选中的行 | - |
| getCurrentRow | 获取当前行 | - |

## 使用示例

### 1. 基础表格

```vue
<BaseTable
  :data="tableData"
  :columns="columns"
  :total="total"
  :current-page="currentPage"
  :page-size="pageSize"
  @page-change="handlePageChange"
/>
```

### 2. 带选择功能

```vue
<BaseTable
  :data="tableData"
  :columns="columns"
  :show-selection="true"
  :show-toolbar="true"
  @selection-change="handleSelectionChange"
  @batch-delete="handleBatchDelete"
/>
```

### 3. 带操作列

```vue
<BaseTable
  :data="tableData"
  :columns="columns"
  :show-action-column="true"
  :actions="actions"
  @action="handleAction"
/>
```

### 4. 自定义列内容

```vue
<BaseTable :data="tableData" :columns="columns">
  <template #status="{ row }">
    <el-tag :type="row.status === 'active' ? 'success' : 'info'">
      {{ row.status === 'active' ? '激活' : '禁用' }}
    </el-tag>
  </template>
</BaseTable>
```

### 5. 带排序和筛选

```vue
<BaseTable
  :data="tableData"
  :columns="sortableColumns"
  @sort-change="handleSortChange"
  @filter-change="handleFilterChange"
/>
```

### 6. 树形表格

```vue
<BaseTable
  :data="treeData"
  :columns="columns"
  :row-key="'id'"
  :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
/>
```

### 7. 合并单元格

```vue
<BaseTable
  :data="tableData"
  :columns="columns"
  :span-method="spanMethod"
/>
```

### 8. 合计行

```vue
<BaseTable
  :data="tableData"
  :columns="columns"
  :show-summary="true"
  :summary-method="summaryMethod"
/>
```

## 完整示例

查看 `BaseTable.example.vue` 文件获取更多完整示例。

## 注意事项

1. `columns` 配置中的 `prop` 支持嵌套属性，如 `'user.name'`
2. 使用自定义插槽时，需要在 `columns` 配置中指定 `slot` 属性
3. 操作按钮的 `disabled` 和 `loading` 可以是函数，接收 `(row, index)` 参数
4. 分页的 `current-page` 和 `page-size` 支持 v-model 双向绑定
5. 列设置功能需要确保列配置中有 `prop` 或 `type` 属性作为唯一标识

## 更新日志

### v1.0.0
- 初始版本
- 支持所有 el-table 基础功能
- 支持列配置化
- 支持选择、分页、工具栏等功能
