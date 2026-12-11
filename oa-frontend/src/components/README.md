# 人员管理组件

本目录包含了人员管理增强功能的前端组件，主要包括人员选择器和人员筛选器。

## 组件列表

### PersonnelSelector.vue
智能人员选择器组件，支持单选/多选、状态显示、搜索和筛选功能。

### PersonnelFilter.vue  
人员筛选器组件，支持多条件筛选、快捷预设和实时搜索。

## 快速开始

### 1. PersonnelSelector 使用示例

```vue
<template>
  <div>
    <!-- 基础单选 -->
    <PersonnelSelector
      v-model="selectedUserId"
      placeholder="请选择用户"
    />

    <!-- 多选模式 -->
    <PersonnelSelector
      v-model="selectedUserIds"
      :multiple="true"
      :show-selected-info="true"
      placeholder="请选择多个用户"
    />

    <!-- 包含离职人员 -->
    <PersonnelSelector
      v-model="selectedUserIds"
      :multiple="true"
      :include-resigned="true"
      placeholder="选择用户（包含离职）"
    />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import PersonnelSelector from '@/components/PersonnelSelector.vue'

const selectedUserId = ref(null)
const selectedUserIds = ref([])
</script>
```

### 2. PersonnelFilter 使用示例

```vue
<template>
  <div>
    <PersonnelFilter
      v-model="filterParams"
      @search="handleSearch"
      @reset="handleReset"
      @filter-change="handleFilterChange"
    />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import PersonnelFilter from '@/components/PersonnelFilter.vue'

const filterParams = ref({
  statuses: ['ACTIVE'],
  department: '',
  roleName: '',
  keyword: '',
  includeResigned: false
})

function handleSearch(params) {
  console.log('搜索参数:', params)
}

function handleReset() {
  console.log('重置筛选')
}

function handleFilterChange(params) {
  console.log('筛选变更:', params)
}
</script>
```

## PersonnelSelector API

### Props

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| modelValue | Number/Array | null | 绑定值，单选时为数字，多选时为数组 |
| multiple | Boolean | false | 是否多选 |
| placeholder | String | '请选择人员' | 占位符文本 |
| disabled | Boolean | false | 是否禁用 |
| clearable | Boolean | true | 是否可清空 |
| showSearch | Boolean | true | 是否显示搜索框 |
| showStatusFilter | Boolean | true | 是否显示状态筛选器 |
| showEmployeeNumber | Boolean | true | 是否显示工号 |
| showDepartment | Boolean | true | 是否显示部门 |
| showSelectedInfo | Boolean | false | 是否显示已选择信息 |
| includeStatuses | Array | ['ACTIVE', 'PROBATION'] | 包含的人员状态 |
| includeResigned | Boolean | false | 是否包含离职人员 |
| excludeUserIds | Array | [] | 排除的用户ID列表 |
| customFilter | Function | null | 自定义筛选函数 |

### Events

| 事件名 | 参数 | 说明 |
|--------|------|------|
| update:modelValue | value | 值变更时触发 |
| change | value | 值变更时触发 |
| selection-change | users | 选择变更时触发，返回用户对象数组 |
| search | keyword | 搜索时触发 |
| filter-change | filters | 筛选变更时触发 |

### Methods

| 方法名 | 参数 | 说明 |
|--------|------|------|
| refresh | - | 刷新用户列表 |
| getSelectedUsers | - | 获取选中的用户对象 |
| clearSelection | - | 清空选择 |

## PersonnelFilter API

### Props

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| modelValue | Object | {} | 绑定的筛选条件 |
| inline | Boolean | true | 是否内联显示 |
| labelWidth | String | '80px' | 标签宽度 |
| showPresets | Boolean | true | 是否显示快捷预设 |
| showDepartment | Boolean | true | 是否显示部门筛选 |
| showRole | Boolean | true | 是否显示角色筛选 |
| showHireDate | Boolean | true | 是否显示入职日期筛选 |
| showKeyword | Boolean | true | 是否显示关键词搜索 |
| showIncludeResigned | Boolean | true | 是否显示包含离职选项 |
| showActions | Boolean | true | 是否显示操作按钮 |
| showExport | Boolean | false | 是否显示导出按钮 |
| showStats | Boolean | false | 是否显示统计信息 |
| showActiveFilters | Boolean | true | 是否显示活跃筛选条件 |
| autoSearch | Boolean | true | 是否自动搜索 |
| searchDelay | Number | 500 | 搜索防抖延迟（毫秒） |

### Events

| 事件名 | 参数 | 说明 |
|--------|------|------|
| update:modelValue | value | 筛选条件变更时触发 |
| search | params | 搜索时触发 |
| reset | - | 重置时触发 |
| export | params | 导出时触发 |
| filter-change | params | 筛选条件变更时触发 |
| preset-change | preset | 预设变更时触发 |

### Methods

| 方法名 | 参数 | 说明 |
|--------|------|------|
| handleSearch | - | 执行搜索 |
| handleReset | - | 重置筛选条件 |
| updateFilterStats | stats | 更新筛选统计 |
| getFilterParams | - | 获取当前筛选条件 |
| setFilterParams | params | 设置筛选条件 |
| applyPreset | preset | 应用预设筛选条件 |

## 人员状态说明

系统支持以下人员状态：

- **ACTIVE**: 在职 - 正常工作状态
- **PROBATION**: 试用期 - 试用期员工
- **SUSPENDED**: 停职 - 暂时停止工作
- **RESIGNED**: 离职 - 已离职员工

## 最佳实践

### 1. 状态筛选
- 默认情况下，选择器只显示 ACTIVE 和 PROBATION 状态的用户
- 如需包含离职人员，设置 `includeResigned: true`
- 可通过 `includeStatuses` 自定义包含的状态

### 2. 搜索功能
- 支持按姓名、工号、部门进行搜索
- 搜索是实时的，支持防抖处理
- 可通过 `customFilter` 实现自定义筛选逻辑

### 3. 性能优化
- 组件支持懒加载，只在需要时获取用户列表
- 搜索和筛选都在前端进行，减少服务器请求
- 支持虚拟滚动（在用户量大时）

### 4. 组合使用
```vue
<template>
  <div>
    <!-- 筛选器 -->
    <PersonnelFilter
      v-model="filterParams"
      @search="handleFilterSearch"
    />
    
    <!-- 选择器，使用筛选器的条件 -->
    <PersonnelSelector
      v-model="selectedUsers"
      :multiple="true"
      :include-statuses="filterParams.statuses"
      :include-resigned="filterParams.includeResigned"
    />
  </div>
</template>
```

## 样式定制

组件使用 Element Plus 的设计规范，支持主题定制：

```css
/* 自定义状态标签颜色 */
.personnel-selector .status-tag.el-tag--success {
  background-color: #f0f9ff;
  border-color: #67c23a;
  color: #67c23a;
}

/* 自定义筛选器样式 */
.personnel-filter .preset-container {
  background-color: #f8f9fa;
  border-radius: 6px;
}
```

## 注意事项

1. **权限控制**: 组件会根据后端API返回的用户列表进行显示，确保后端已实现相应的权限控制
2. **数据同步**: 当用户状态发生变更时，需要调用 `refresh()` 方法更新组件数据
3. **国际化**: 组件内的文本支持国际化，可通过 Element Plus 的国际化机制进行配置
4. **浏览器兼容**: 支持现代浏览器，IE11+ 

## 更新日志

### v1.0.0 (2024-01-13)
- 初始版本发布
- 支持人员选择和筛选功能
- 支持多种人员状态管理
- 支持搜索和自定义筛选