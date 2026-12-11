<template>
  <div class="personnel-components-example">
    <h2>人员选择器和筛选器示例</h2>
    
    <!-- 人员筛选器示例 -->
    <el-card class="example-card">
      <template #header>
        <h3>人员筛选器 (PersonnelFilter)</h3>
      </template>
      
      <PersonnelFilter
        v-model="filterParams"
        @search="handleSearch"
        @reset="handleReset"
        @filter-change="handleFilterChange"
        @preset-change="handlePresetChange"
      />
      
      <div class="filter-result">
        <h4>当前筛选参数：</h4>
        <pre>{{ JSON.stringify(filterParams, null, 2) }}</pre>
      </div>
    </el-card>

    <!-- 人员选择器示例 -->
    <el-card class="example-card">
      <template #header>
        <h3>人员选择器 (PersonnelSelector)</h3>
      </template>
      
      <div class="selector-examples">
        <!-- 单选示例 -->
        <div class="example-item">
          <h4>单选模式</h4>
          <PersonnelSelector
            v-model="selectedUser"
            :multiple="false"
            placeholder="请选择一个用户"
            @change="handleUserChange"
          />
          <p>选中的用户ID: {{ selectedUser }}</p>
        </div>

        <!-- 多选示例 -->
        <div class="example-item">
          <h4>多选模式</h4>
          <PersonnelSelector
            v-model="selectedUsers"
            :multiple="true"
            placeholder="请选择多个用户"
            :show-selected-info="true"
            @selection-change="handleUsersChange"
          />
          <p>选中的用户IDs: {{ selectedUsers }}</p>
        </div>

        <!-- 包含离职人员示例 -->
        <div class="example-item">
          <h4>包含离职人员</h4>
          <PersonnelSelector
            v-model="selectedUsersWithResigned"
            :multiple="true"
            :include-resigned="true"
            placeholder="选择用户（包含离职）"
            :show-selected-info="true"
          />
          <p>选中的用户IDs: {{ selectedUsersWithResigned }}</p>
        </div>

        <!-- 自定义筛选示例 -->
        <div class="example-item">
          <h4>自定义筛选（仅技术部）</h4>
          <PersonnelSelector
            v-model="selectedTechUsers"
            :multiple="true"
            :custom-filter="techDepartmentFilter"
            placeholder="选择技术部用户"
            :show-selected-info="true"
          />
          <p>选中的用户IDs: {{ selectedTechUsers }}</p>
        </div>
      </div>
    </el-card>

    <!-- 组合使用示例 -->
    <el-card class="example-card">
      <template #header>
        <h3>组合使用示例</h3>
      </template>
      
      <div class="combined-example">
        <p>使用筛选器的条件来动态配置选择器：</p>
        
        <PersonnelSelector
          v-model="combinedSelectedUsers"
          :multiple="true"
          :include-statuses="filterParams.statuses"
          :include-resigned="filterParams.includeResigned"
          placeholder="根据筛选条件选择用户"
          :show-selected-info="true"
        />
        
        <p>选中的用户IDs: {{ combinedSelectedUsers }}</p>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import PersonnelSelector from '../components/PersonnelSelector.vue'
import PersonnelFilter from '../components/PersonnelFilter.vue'

// 筛选器相关数据
const filterParams = ref({
  statuses: ['ACTIVE'],
  department: '',
  roleName: '',
  hireDateRange: null,
  keyword: '',
  includeResigned: false
})

// 选择器相关数据
const selectedUser = ref(null)
const selectedUsers = ref([])
const selectedUsersWithResigned = ref([])
const selectedTechUsers = ref([])
const combinedSelectedUsers = ref([])

// 筛选器事件处理
function handleSearch(params) {
  console.log('搜索参数:', params)
}

function handleReset() {
  console.log('重置筛选条件')
}

function handleFilterChange(params) {
  console.log('筛选条件变更:', params)
}

function handlePresetChange(preset) {
  console.log('应用预设:', preset)
}

// 选择器事件处理
function handleUserChange(userId) {
  console.log('单选用户变更:', userId)
}

function handleUsersChange(users) {
  console.log('多选用户变更:', users)
}

// 自定义筛选函数
function techDepartmentFilter(user) {
  return user.department === '技术部'
}
</script>

<style scoped>
.personnel-components-example {
  padding: 20px;
  max-width: 1200px;
  margin: 0 auto;
}

.example-card {
  margin-bottom: 24px;
}

.example-card h3 {
  margin: 0;
  color: #303133;
}

.filter-result {
  margin-top: 16px;
  padding: 12px;
  background-color: #f8f9fa;
  border-radius: 4px;
}

.filter-result h4 {
  margin: 0 0 8px 0;
  font-size: 14px;
  color: #606266;
}

.filter-result pre {
  margin: 0;
  font-size: 12px;
  color: #909399;
  white-space: pre-wrap;
  word-break: break-all;
}

.selector-examples {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.example-item {
  padding: 16px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  background-color: #fafafa;
}

.example-item h4 {
  margin: 0 0 12px 0;
  font-size: 16px;
  color: #303133;
}

.example-item p {
  margin: 8px 0 0 0;
  font-size: 14px;
  color: #606266;
}

.combined-example {
  padding: 16px;
  border: 1px solid #e6a23c;
  border-radius: 6px;
  background-color: #fdf6ec;
}

.combined-example p {
  margin: 0 0 12px 0;
  font-size: 14px;
  color: #e6a23c;
  font-weight: 500;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .personnel-components-example {
    padding: 12px;
  }
  
  .example-card {
    margin-bottom: 16px;
  }
  
  .selector-examples {
    gap: 16px;
  }
  
  .example-item {
    padding: 12px;
  }
}
</style>