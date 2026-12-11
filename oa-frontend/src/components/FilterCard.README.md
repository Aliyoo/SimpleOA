# FilterCard 组件使用文档

## 概述
`FilterCard` 是一个统一的搜索/筛选组件，用于 OA 系统中的各类列表页面。它提供了灵活的配置方式，支持多种筛选控件类型。

## 基本用法

```vue
<template>
  <FilterCard
    v-model="filters"
    :filters="filterConfig"
    @submit="handleSearch"
    @reset="handleReset"
  />
</template>

<script setup>
import { ref } from 'vue'
import { FilterCard } from '@/components'

const filters = ref({
  keyword: '',
  status: null,
  dateRange: null
})

const filterConfig = [
  {
    prop: 'keyword',
    label: '关键字',
    type: 'input',
    placeholder: '请输入标题关键字',
    width: '200px'
  },
  {
    prop: 'status',
    label: '状态',
    type: 'select',
    options: [
      { label: '全部', value: null },
      { label: '待审批', value: 'PENDING' },
      { label: '已通过', value: 'APPROVED' }
    ],
    width: '150px'
  },
  {
    prop: 'dateRange',
    label: '日期范围',
    type: 'daterange',
    width: '250px'
  }
]

const handleSearch = (data) => {
  console.log('搜索参数:', data)
  // 执行搜索逻辑
}

const handleReset = (data) => {
  console.log('重置后的参数:', data)
  // 执行重置逻辑
}
</script>
```

## 支持的筛选类型

### 1. 输入框 (`type: 'input'`)
```javascript
{
  prop: 'keyword',
  label: '关键字',
  type: 'input',
  placeholder: '请输入关键字',
  width: '200px',
  clearable: true
}
```

### 2. 下拉选择 (`type: 'select'`)
```javascript
{
  prop: 'status',
  label: '状态',
  type: 'select',
  options: [
    { label: '选项1', value: '1' },
    { label: '选项2', value: '2' }
  ],
  multiple: false,  // 是否多选
  width: '150px'
}
```

### 3. 日期选择 (`type: 'date'`)
```javascript
{
  prop: 'startDate',
  label: '开始日期',
  type: 'date',
  dateType: 'date',  // date, datetime, month, year
  format: 'YYYY-MM-DD',
  valueFormat: 'YYYY-MM-DD',
  width: '200px'
}
```

### 4. 日期范围 (`type: 'daterange'`)
```javascript
{
  prop: 'dateRange',
  label: '日期范围',
  type: 'daterange',
  startPlaceholder: '开始日期',
  endPlaceholder: '结束日期',
  format: 'YYYY-MM-DD',
  valueFormat: 'YYYY-MM-DD',
  width: '250px'
}
```

### 5. 数字输入 (`type: 'number'`)
```javascript
{
  prop: 'amount',
  label: '金额',
  type: 'number',
  min: 0,
  max: 10000,
  step: 100,
  precision: 2,
  width: '150px'
}
```

### 6. 自定义插槽 (`type: 'slot'`)
```vue
<FilterCard :filters="filterConfig">
  <template #customField="{ filter }">
    <el-input v-model="customValue" placeholder="自定义控件" />
  </template>
</FilterCard>
```

```javascript
{
  prop: 'customField',
  label: '自定义',
  type: 'slot'
}
```

## Props

| 参数 | 说明 | 类型 | 默认值 |
|------|------|------|--------|
| modelValue | 绑定值 | Object | {} |
| filters | 筛选配置数组 | Array | [] |
| inline | 是否内联布局 | Boolean | true |
| labelWidth | 标签宽度 | String | 'auto' |
| hideActions | 隐藏操作按钮 | Boolean | false |
| searchText | 搜索按钮文字 | String | '查询' |
| resetText | 重置按钮文字 | String | '重置' |

## Events

| 事件名 | 说明 | 参数 |
|--------|------|------|
| submit | 点击查询按钮或按下回车时触发 | data: 当前筛选数据 |
| reset | 点击重置按钮时触发 | data: 重置后的数据 |
| change | 任一筛选字段值变化时触发 | (prop: string, value: any) |

## Slots

| 插槽名 | 说明 |
|--------|------|
| prepend | 前置内容，插入在第一个筛选项之前 |
| append | 后置内容，插入在最后一个筛选项之后、操作按钮之前 |
| actions | 操作按钮区域，可追加自定义按钮 |
| [prop] | 自定义筛选控件，对应 `type: 'slot'` 的字段 |

## 完整示例

```vue
<template>
  <div>
    <FilterCard
      v-model="queryParams"
      :filters="filterConfig"
      @submit="handleSearch"
      @reset="handleReset"
      @change="handleChange"
    >
      <!-- 前置内容 -->
      <template #prepend>
        <el-form-item label="快速筛选">
          <el-radio-group v-model="quickFilter">
            <el-radio-button label="all">全部</el-radio-button>
            <el-radio-button label="today">今日</el-radio-button>
            <el-radio-button label="week">本周</el-radio-button>
          </el-radio-group>
        </el-form-item>
      </template>

      <!-- 自定义筛选项 -->
      <template #project="{ filter }">
        <el-select v-model="queryParams.project" placeholder="选择项目" clearable>
          <el-option
            v-for="p in projects"
            :key="p.id"
            :label="p.name"
            :value="p.id"
          />
        </el-select>
      </template>

      <!-- 额外操作按钮 -->
      <template #actions>
        <el-button type="success" @click="handleExport">导出</el-button>
      </template>
    </FilterCard>

    <PagedTable :data="list" :columns="columns" />
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { FilterCard, PagedTable } from '@/components'

const queryParams = ref({
  keyword: '',
  status: null,
  dateRange: null,
  project: null
})

const filterConfig = [
  {
    prop: 'keyword',
    label: '关键字',
    type: 'input',
    width: '200px'
  },
  {
    prop: 'status',
    label: '状态',
    type: 'select',
    options: [
      { label: '全部', value: null },
      { label: '待审批', value: 'PENDING' },
      { label: '已通过', value: 'APPROVED' },
      { label: '已拒绝', value: 'REJECTED' }
    ],
    width: '150px'
  },
  {
    prop: 'dateRange',
    label: '日期范围',
    type: 'daterange',
    width: '250px'
  },
  {
    prop: 'project',
    label: '关联项目',
    type: 'slot',  // 使用插槽自定义
    width: '200px'
  }
]

const handleSearch = (data) => {
  console.log('搜索:', data)
  // 调用 API 获取数据
}

const handleReset = (data) => {
  console.log('重置:', data)
  // 重置后重新获取数据
}

const handleChange = (prop, value) => {
  console.log(`字段 ${prop} 变更为:`, value)
}

const handleExport = () => {
  console.log('导出数据')
}
</script>
```

## 样式定制

组件内部使用了 CSS 变量，可通过全局 CSS 进行定制：

```css
/* 修改卡片背景色 */
.filter-card {
  --oa-card-bg: #f5f5f5;
  --oa-card-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
}
```

## 注意事项

1. **字段校验**：`filters` 数组中的每个配置项必须包含 `prop` 和 `type` 字段
2. **双向绑定**：使用 `v-model` 绑定筛选数据，组件内部会自动同步
3. **回车搜索**：在输入框中按下回车键会自动触发搜索
4. **重置逻辑**：重置时会将字段设为 `null` 或配置的 `defaultValue`，并自动触发一次搜索
