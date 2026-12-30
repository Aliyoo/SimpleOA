<template>
  <div class="time-management-container oa-page-container">
    <div class="oa-page-content">
      <el-tabs v-model="activeTab">
      <el-tab-pane label="工时填报" name="report">
        <div class="tab-content">
          <div class="form-section oa-section-card">
            <div class="section-header oa-section-header">
              <h3 class="oa-section-title">填报信息</h3>
            </div>
            <div class="form-content">
              <el-form :model="timeReportForm" label-width="100px" class="report-form">
                <el-form-item label="项目名称" prop="project">
                  <el-select v-model="timeReportForm.project.id" placeholder="请选择项目">
                    <el-option v-for="project in worktimeEntryProjects" :key="project.id" :label="project.name"
                      :value="project.id" />
                  </el-select>
                  <div v-if="worktimeEntryProjects.length === 0" class="form-item-hint">
                    <el-alert title="您没有参与任何项目，请联系管理员添加您到项目中" type="info" :closable="false" show-icon />
                  </div>
                </el-form-item>

                <el-form-item label="工作日期" prop="date">
                  <el-date-picker v-model="timeReportForm.date" type="date" placeholder="选择日期" format="YYYY-MM-DD"
                    value-format="YYYY-MM-DD" />
                </el-form-item>

                <el-form-item label="工时(小时)" prop="hours">
                  <el-input-number v-model="timeReportForm.hours" :min="0.5" :max="24" :step="0.5" />
                </el-form-item>

                <el-form-item label="工作类型" prop="workType">
                  <el-select v-model="timeReportForm.workType" placeholder="请选择工作类型">
                    <el-option label="开发" value="开发" />
                    <el-option label="测试" value="测试" />
                    <el-option label="设计" value="设计" />
                    <el-option label="文档" value="文档" />
                    <el-option label="会议" value="会议" />
                    <el-option label="其他" value="其他" />
                  </el-select>
                </el-form-item>

                <el-form-item label="工作内容" prop="description">
                  <el-input v-model="timeReportForm.description" type="textarea" :rows="4" placeholder="请输入工作内容" />
                </el-form-item>

                <el-form-item>
                  <el-button type="primary" v-throttle:2000="submitTimeReport">提交</el-button>
                </el-form-item>
              </el-form>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="工时列表" name="approval">
        <div class="tab-content">
          <div class="approval-container">
            <!-- 搜索和筛选区域 -->
            <div class="search-bar oa-filter-card">
              <el-form :inline="true" :model="approvalSearchForm" class="search-form">
                <el-form-item label="项目">
                  <el-select v-model="approvalSearchForm.projectId" placeholder="选择项目" clearable style="width: 200px">
                    <el-option v-for="project in projectList" :key="project.id" :label="project.name"
                      :value="project.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="日期范围">
                  <OaDateRangePicker v-model="approvalSearchForm.dateRange" type="daterange" range-separator="至"
                    start-placeholder="开始日期" end-placeholder="结束日期" format="YYYY-MM-DD" value-format="YYYY-MM-DD"
                    clearable style="width: 300px" />
                </el-form-item>
                <el-form-item label="状态">
                  <el-select v-model="approvalSearchForm.status" placeholder="选择状态" clearable style="width: 150px">
                    <el-option label="待审批" value="pending" />
                    <el-option label="已通过" value="approved" />
                  </el-select>
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="searchApprovalList">查询</el-button>
                  <el-button @click="resetApprovalSearch">重置</el-button>
                </el-form-item>
              </el-form>
            </div>

            <!-- 查询结果提示 -->
            <div v-if="!approvalLoading && approvalList.length > 0" class="query-result-info">
              当前显示 <span class="highlight">{{ approvalList.length }}</span> 条记录， 时间范围：
              <span class="highlight">{{ approvalSearchForm.dateRange[0] || '-' }}</span> 至
              <span class="highlight">{{ approvalSearchForm.dateRange[1] || '-' }}</span>
            </div>

            <BaseTable class="desktop-time-list" :data="approvalList" :total="approvalPagination.total" :loading="approvalLoading"
              :key="(row) => row.id" :columns="columns" :current-page="approvalPagination.currentPage" :page-size="approvalPagination.pageSize"
              @page-change="handleApprovalCurrentChange" @size-change="handleApprovalSizeChange" >
              <template #status="{ row }">
                <el-tag :type="getStatusTagType(row.approved)">
                  {{ row.approved ? '已通过' : '待审批' }}
                </el-tag>
              </template>
              <template #action="{ row }">
                <el-button v-if="!row.approved && isApprover" size="small" type="success"
                  @click="approveTimeReport(row)">
                  通过
                </el-button>
                <el-button v-if="!row.approved && isApprover" size="small" type="warning"
                  @click="rejectTimeReport(row)">
                  驳回
                </el-button>
                <el-button v-if="!row.approved" size="small" type="danger" @click="deleteTimeReport(row)">
                  删除
                </el-button>
                <el-button size="small" type="info" @click="viewTimeReportDetail(row)"> 详情 </el-button>
              </template>
            </BaseTable>
            <section class="mobile-time-records" :aria-busy="approvalLoading">
              <article v-for="row in approvalList" :key="row.id" class="mobile-time-record">
                <header>
                  <div>
                    <h4>{{ row.project?.name || '未知项目' }}</h4>
                    <p>{{ row.date }} · {{ row.workType || '未分类' }}</p>
                  </div>
                  <el-tag :type="getStatusTagType(row.approved)">{{ row.approved ? '已通过' : '待审批' }}</el-tag>
                </header>
                <p class="mobile-time-record__description">{{ row.description || '未填写工作内容' }}</p>
                <dl>
                  <dt>填报工时</dt><dd>{{ row.hours }} 小时</dd>
                </dl>
                <footer>
                  <el-button v-if="!row.approved && isApprover" size="small" type="success" @click="approveTimeReport(row)">通过</el-button>
                  <el-button v-if="!row.approved && isApprover" size="small" type="warning" @click="rejectTimeReport(row)">驳回</el-button>
                  <el-button v-if="!row.approved" size="small" type="danger" @click="deleteTimeReport(row)">删除</el-button>
                  <el-button size="small" @click="viewTimeReportDetail(row)">详情</el-button>
                </footer>
              </article>
              <el-empty v-if="!approvalLoading && approvalList.length === 0" description="暂无工时记录" />
              <el-pagination v-if="approvalPagination.total > 0" :current-page="approvalPagination.currentPage" :page-size="approvalPagination.pageSize" :total="approvalPagination.total" layout="prev, pager, next" small background @current-change="handleApprovalCurrentChange" />
            </section>
            <!-- 工时记录列表 -->
            <!-- <el-table v-loading="approvalLoading" :data="approvalList" style="width: 100%" :row-key="(row) => row.id">
              <el-table-column label="项目" width="180">
                <template #default="scope">
                  {{ scope.row.project?.name || '未知项目' }}
                </template>
              </el-table-column>
              <el-table-column prop="date" label="工作日期" width="120">
                <template #default="scope">
                  <span>{{ scope.row.date }}</span>
                  <el-tooltip content="工作日期" placement="top">
                    <el-icon class="ml-1">
                      <Calendar />
                    </el-icon>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column prop="hours" label="工时" width="100" />
              <el-table-column prop="workType" label="工作类型" width="100" />
              <el-table-column prop="description" label="工作内容" show-overflow-tooltip />
              <el-table-column label="状态" width="120">
                <template #status="{ row }">
                  <el-tag :type="getStatusTagType(row.approved)">
                    {{ row.approved ? '已通过' : '待审批' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="180">
                <template #default="scope">
                  <el-button v-if="!scope.row.approved && isApprover" size="small" type="success"
                    @click="approveTimeReport(scope.row)">
                    通过
                  </el-button>
                  <el-button v-if="!scope.row.approved && isApprover" size="small" type="warning"
                    @click="rejectTimeReport(scope.row)">
                    驳回
                  </el-button>
                  <el-button v-if="!scope.row.approved" size="small" type="danger" @click="deleteTimeReport(scope.row)">
                    删除
                  </el-button>
                  <el-button size="small" type="info" @click="viewTimeReportDetail(scope.row)"> 详情 </el-button>
                </template>
              </el-table-column>
            </el-table> -->

            <!-- 分页控件 -->
            <!-- <div class="pagination-container">
              <el-pagination :current-page="approvalPagination.currentPage" :page-size="approvalPagination.pageSize"
                :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next, jumper"
                :total="approvalPagination.total" @size-change="handleApprovalSizeChange"
                @current-change="handleApprovalCurrentChange"
                @update:current-page="(val) => (approvalPagination.currentPage = val)"
                @update:page-size="(val) => (approvalPagination.pageSize = val)" />
            </div> -->

            <!-- 详情对话框 -->
            <el-dialog v-model="timeReportDetailVisible" title="工时记录详情" width="50%">
              <div v-if="selectedTimeReport">
                <el-descriptions :column="2" border>
                  <el-descriptions-item label="项目">{{
                    selectedTimeReport.project?.name || '未知项目'
                  }}</el-descriptions-item>
                  <el-descriptions-item label="工作日期">{{ selectedTimeReport.date }}</el-descriptions-item>
                  <el-descriptions-item label="工时">{{ selectedTimeReport.hours }}</el-descriptions-item>
                  <el-descriptions-item label="工作类型">{{ selectedTimeReport.workType }}</el-descriptions-item>
                  <el-descriptions-item label="状态">
                    <el-tag :type="getStatusTagType(selectedTimeReport.approved)">
                      {{ selectedTimeReport.approved ? '已通过' : '待审批' }}
                    </el-tag>
                  </el-descriptions-item>
                  <el-descriptions-item label="工作内容" :span="2">{{
                    selectedTimeReport.description
                  }}</el-descriptions-item>
                </el-descriptions>
              </div>
              <template #footer>
                <span class="dialog-footer">
                  <el-button @click="timeReportDetailVisible = false">关闭</el-button>
                  <el-button v-if="selectedTimeReport && !selectedTimeReport.approved && isApprover" type="success"
                    @click="approveTimeReport(selectedTimeReport)">通过</el-button>
                  <el-button v-if="selectedTimeReport && !selectedTimeReport.approved && isApprover" type="warning"
                    @click="rejectTimeReport(selectedTimeReport)">驳回</el-button>
                  <el-button v-if="selectedTimeReport && !selectedTimeReport.approved" type="danger"
                    @click="deleteTimeReport(selectedTimeReport)">删除</el-button>
                </span>
              </template>
            </el-dialog>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="批量填写" name="batch">
        <div class="tab-content">
          <div class="batch-container">
            <div class="batch-header">
              <div class="batch-date-picker">
                <OaDateRangePicker style="width: 100%;" v-model="batchDateRange" type="daterange" range-separator="至"
                  start-placeholder="开始日期" end-placeholder="结束日期" format="YYYY-MM-DD" value-format="YYYY-MM-DD"
                  :default-value="getDefaultDateRangeDates()" @change="onBatchDateRangeChange" />
              </div>
              <el-button type="primary" @click="submitBatchTimeRecords">批量提交</el-button>
            </div>

            <div v-loading="batchLoading" class="batch-table-container">
              <!-- 项目数据表格 -->
              <el-table v-if="batchProjects.length > 0" :data="batchProjects" class="batch-edit-table desktop-batch-edit-table" style="width: 100%" border
                :max-height="500" :cell-class-name="getCellClass">
                <!-- 固定列 -->
                <el-table-column type="index" label="序号" width="60" fixed="left" />
                <el-table-column prop="name" label="项目名称" width="200" fixed="left" />
                <el-table-column prop="managerName" label="项目经理" width="120" fixed="left" />

                <!-- 动态日期列 -->
                <el-table-column v-for="date in batchDates" :key="date" :label="formatDateLabel(date)" :prop="date"
                  width="100" align="center">
                  <template #default="scope">
                    <el-input-number v-model="scope.row.hours[date]" :min="0" :max="8" :step="1" :precision="0"
                      :controls="false" size="small" style="width: 60px" :disabled="!isWorkdayForDate(date)"
                      @change="validateUserDailyHours(date, scope.row.hours[date], scope.row.id)" />
                  </template>
                </el-table-column>

                <!-- 合计列 -->
                <el-table-column label="合计" width="80" fixed="right" align="center">
                  <template #default="scope">
                    {{ calculateTotalHours(scope.row.hours) }}
                  </template>
                </el-table-column>

                <!-- 操作列 -->
                <el-table-column label="操作" width="100" fixed="right">
                  <template #default="scope">
                    <el-button size="small" type="primary" @click="quickFillRow(scope.row)" :disabled="batchLoading">
                      一键填写
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>

              <section v-if="batchProjects.length > 0" class="mobile-batch-projects" aria-label="批量工时填写">
                <article
                  v-for="(project, projectIndex) in batchProjects"
                  :key="`mobile-batch-${project.id}`"
                  class="mobile-batch-project"
                  :class="{ 'is-collapsed': !isMobileBatchProjectExpanded(project.id, projectIndex) }"
                >
                  <header>
                    <button
                      type="button"
                      class="mobile-batch-project__toggle"
                      :aria-expanded="isMobileBatchProjectExpanded(project.id, projectIndex)"
                      :aria-controls="`mobile-batch-project-body-${project.id}`"
                      @click="toggleMobileBatchProject(project.id, projectIndex)"
                    >
                      <el-icon><ArrowDown /></el-icon>
                      <span class="mobile-batch-project__heading">
                        <span class="mobile-batch-project__name">{{ project.name }}</span>
                        <span class="mobile-batch-project__manager">项目经理：{{ project.managerName || '未设置' }}</span>
                      </span>
                    </button>
                    <el-button size="small" type="primary" :disabled="batchLoading" @click="quickFillRow(project)">
                      一键填写
                    </el-button>
                  </header>
                  <div :id="`mobile-batch-project-body-${project.id}`" class="mobile-batch-project__body">
                    <div class="mobile-batch-quick-bar" role="group" aria-label="快捷填写工时">
                      <button type="button" :disabled="batchLoading" @click="quickFillRowWithHours(project, 8)">全填8h</button>
                      <button type="button" :disabled="batchLoading" @click="quickFillRowWithHours(project, 4)">全填4h</button>
                      <button type="button" :disabled="batchLoading" @click="quickFillRowWithHours(project, 0)">清零</button>
                    </div>
                    <div class="mobile-batch-project__days oa-mobile-date-grid">
                      <label v-for="date in batchDates" :key="`${project.id}-${date}`" class="mobile-batch-project__day">
                        <span>{{ formatDateLabel(date) }}</span>
                        <el-input-number
                          v-model="project.hours[date]"
                          :min="0"
                          :max="8"
                          :step="1"
                          :precision="0"
                          :controls="false"
                          inputmode="numeric"
                          :disabled="!isWorkdayForDate(date)"
                          @change="validateUserDailyHours(date, project.hours[date], project.id)"
                        />
                      </label>
                    </div>
                    <footer>合计 <strong>{{ calculateTotalHours(project.hours) }} 小时</strong></footer>
                  </div>
                </article>
              </section>

              <div
                v-if="activeTab === 'batch' && batchProjects.length > 0"
                class="mobile-batch-sticky-bar"
                role="region"
                aria-label="批量工时提交"
              >
                <div class="mobile-batch-sticky-bar__summary">
                  <span>本批合计</span>
                  <strong>{{ batchGrandTotalHours }} 小时</strong>
                </div>
                <el-button type="primary" :loading="batchLoading" @click="submitBatchTimeRecords">批量提交</el-button>
              </div>

              <!-- 空状态显示 -->
              <div v-if="batchProjects.length === 0 && !batchLoading" class="batch-empty">
                <el-empty description="暂无项目数据">
                  <template #description>
                    <div class="empty-description">
                      <p v-if="projectLoadingState.hasError">获取项目数据失败，请检查网络连接或联系管理员</p>
                      <p v-else-if="projectLoadingState.retryCount >= projectLoadingState.maxRetries">
                        已尝试多次获取项目数据，请联系管理员确认您的项目权限
                      </p>
                      <p v-else>当前没有可用的项目数据</p>
                    </div>
                  </template>
                  <template #extra>
                    <el-button type="primary" :disabled="projectLoadingState.isLoading ||
                      projectLoadingState.retryCount >= projectLoadingState.maxRetries
                      " :loading="projectLoadingState.isLoading" @click="retryFetchProjects">
                      {{ projectLoadingState.isLoading ? '重新获取中...' : '重新获取项目' }}
                    </el-button>
                    <el-button v-if="projectLoadingState.retryCount >= projectLoadingState.maxRetries" type="info"
                      @click="resetProjectState">
                      重置状态
                    </el-button>
                  </template>
                </el-empty>
              </div>

              <!-- 项目加载状态提示 -->
              <div v-if="!batchLoading && batchProjects.length > 0" class="batch-status-info">
                <el-alert v-if="
                  projectLoadingState.retryCount > 0 &&
                  projectLoadingState.retryCount < projectLoadingState.maxRetries
                " :title="`已重试 ${projectLoadingState.retryCount} 次获取项目数据`" type="warning" :closable="false"
                  show-icon />
              </div>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="统计报表" name="statistics">
        <div class="tab-content">
          <div class="statistics-container">
            <div class="statistics-header">
              <div class="statistics-filters">
                <OaDateRangePicker v-model="statisticsDateRange" type="daterange" range-separator="至"
                  start-placeholder="开始日期" end-placeholder="结束日期" format="YYYY-MM-DD" value-format="YYYY-MM-DD"
                  :default-value="getDefaultDateRangeDates()" style="width: 300px" @change="onDateRangeChange" />
                <el-select v-model="selectedProjectId" placeholder="选择项目" clearable
                  style="width: 200px; margin-left: 10px">
                  <el-option key="all" label="所有项目" value="" />
                  <el-option v-for="project in projectList" :key="project.id" :label="project.name"
                    :value="project.id" />
                </el-select>
              </div>
              <el-button type="primary" :disabled="!statisticsDateRange || statisticsDateRange.length !== 2"
                @click="fetchStatisticsData">刷新数据</el-button>
            </div>

            <div class="statistics-summary">
              <el-card shadow="hover">
                <template #header>
                  <div class="clearfix">
                    <span>工时汇总</span>
                  </div>
                </template>
                <div class="summary-content">
                  <div class="summary-item">
                    <span class="summary-label">总工时：</span>
                    <span class="summary-value">{{ summaryData.totalHours }} 小时</span>
                  </div>
                  <div class="summary-item">
                    <span class="summary-label">加班时长：</span>
                    <span class="summary-value">{{ summaryData.overtimeHours }} 小时</span>
                  </div>
                  <div class="summary-item">
                    <span class="summary-label">工作负荷：</span>
                    <span class="summary-value">{{ summaryData.workload }}%</span>
                  </div>
                  <div class="summary-item">
                    <span class="summary-label">记录数量：</span>
                    <span class="summary-value">{{ summaryData.recordCount }} 条</span>
                  </div>
                  <div class="summary-item">
                    <span class="summary-label">平均工时：</span>
                    <span class="summary-value">{{ summaryData.averageHoursPerRecord }} 小时/条</span>
                  </div>
                </div>
              </el-card>
            </div>

            <!-- 项目统计表格 -->
            <div class="statistics-section">
              <h3 class="section-title">项目工时统计</h3>
              <BaseTable
                :data="statisticsData"
                :columns="statisticsColumns"
                :show-pagination="false"
                :row-class-name="tableRowClassName"
                style="width: 100%;"
              />
            </div>

            <!-- 图表展示 -->
            <div class="statistics-section">
              <h3 class="section-title">工时分布图表</h3>
              <div class="chart-container">
                <el-empty v-if="!statisticsData.length" description="暂无数据" />
                <div v-else style="width: 100%;display: flex;justify-content: center;">
                  <div id="timeStatisticsChart" style="width: 400px; height: 400px"></div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { APP_CONFIG } from '../utils/config.js'
import { ref, reactive, computed, onMounted, watch } from 'vue'
import api from '../utils/axios.js'
import { ElMessage, ElMessageBox } from 'element-plus'
import { initEchartsInstance } from '@/utils/echartsLoader'
import { useUserStore } from '../stores/user'
import { ArrowDown, Calendar } from '@element-plus/icons-vue'
import { useMobileDisclosure } from '@/composables/useMobileDisclosure'
import BaseTable from '@/components/BaseTable.vue'
import OaDateRangePicker from '@/components/OaDateRangePicker.vue'

// 定义 tabs 数组，用于自定义 tabs 导航
const tabs = [
  { name: 'report', label: '工时填报' },
  { name: 'batch', label: '批量填写' },
  { name: 'approval', label: '工时列表' },
  { name: 'statistics', label: '统计报表' }
]

const columns = [
  {
    prop: 'project',
    label: '项目',
    formatter: (row) => {
      return row.project.name
    }
  },
  {
    prop: 'date',
    label: '工作日期',
  },
  {
    prop: 'hours',
    label: '工时',
  },
  {
    prop: 'workType',
    label: '工作类型',
  },
  {
    prop: 'description',
    label: '工作内容',
    minWidth: 200
  },
  {
    prop: 'status',
    label: '状态',
    slot: 'status'
  },
  {
    prop: 'action',
    label: '操作',
    width: 180,
    slot: 'action',
    fixed: 'right'
  }
]

const statisticsColumns = [
  { type: 'index', label: '序号', width: 60, fixed: 'left' },
  { prop: 'projectName', label: '项目', minWidth: 200, showOverflowTooltip: true },
  {
    prop: 'totalHours',
    label: '总工时',
    width: 150,
    align: 'center',
    formatter: (row) => `${Number(row.totalHours || 0).toFixed(2)} 小时`
  },
  { prop: 'percentage', label: '占比', width: 120, align: 'center' }
]



// 添加日志以检查默认日期范围是否正确设置
console.log('默认日期范围(字符串):', APP_CONFIG.DEFAULT_DATE_RANGE.getRange())
console.log('默认日期范围(Date对象):', APP_CONFIG.DEFAULT_DATE_RANGE.getRangeDates())
const statisticsDateRange = ref([])
console.log('statisticsDateRange initial value:', statisticsDateRange.value)
const batchDateRange = ref([])
const activeTab = ref('report')
const userStore = useUserStore()
const currentUser = ref(userStore.user)

const summaryData = ref({
  totalHours: '0.00',
  overtimeHours: '0.00',
  workload: '0',
  recordCount: 0,
  averageHoursPerRecord: '0.00'
})

const timeReportForm = reactive({
  project: { id: '' },
  user: { id: '' },
  date: '',
  hours: 8,
  workType: '开发',
  description: '',
  approved: false
})

const projectList = ref([])
const worktimeEntryProjects = computed(() =>
  projectList.value.filter((project) => !['CLOSED', 'COMPLETED'].includes(project.status))
)
const approvalList = ref([])
const statisticsData = ref([])
const selectedProjectId = ref('') // 默认为空字符串，表示所有项目
const isApprover = ref(false)

// Enhanced state management for project loading and batch operations
const projectLoadingState = ref({
  isLoading: false,
  hasError: false,
  errorMessage: '',
  lastFetchTime: null,
  retryCount: 0,
  maxRetries: 3,
  cacheValid: false,
  lastErrorTime: null,
  errorCooldown: 30000 // 30秒冷却时间，避免频繁显示错误
})

const batchState = ref({
  isEmpty: false,
  isFiltered: false,
  showEmptyState: false,
  filterCriteria: {},
  lastGenerationTime: null,
  isGenerating: false,
  hasShownEmptyWarning: false // 标记是否已显示过空项目警告
})

// 批量填写相关数据
const batchDates = ref([])
const batchProjects = ref([])
const batchLoading = ref(false)
const {
  isExpanded: isMobileBatchProjectExpanded,
  toggle: toggleMobileBatchProject
} = useMobileDisclosure()
const workdayCache = ref(new Map()) // 工作日缓存
const originalWorkTimeData = ref(new Map()) // 存储原始工时数据，用于对比变更
const terminalProjectDailyHours = ref({}) // 终态项目已提交工时按日期汇总，仅用于每日上限校验

// 工时列表相关数据
const approvalLoading = ref(false)
const approvalSearchForm = reactive({
  projectId: '',
  // 设置默认日期范围
  dateRange: [],
  status: ''
})

// 初始化函数
const initApprovalSearchForm = () => {
  approvalSearchForm.dateRange = getDefaultDateRange()
}
const approvalPagination = reactive({
  currentPage: 1,
  pageSize: 10,
  total: 0
})
const timeReportDetailVisible = ref(false)
const selectedTimeReport = ref(null)

const fetchProjects = async (forceRefresh = false) => {
  // 检查是否正在加载中，避免重复请求
  if (projectLoadingState.value.isLoading) {
    console.log('项目列表正在加载中，跳过重复请求')
    return
  }

  // 检查缓存是否有效且不强制刷新
  if (!forceRefresh && projectLoadingState.value.cacheValid && projectList.value.length > 0) {
    console.log('使用缓存的项目列表')
    return
  }

  if (!currentUser.value || !currentUser.value.id) {
    // 如果没有用户信息，尝试从缓存中获取
    if (userStore.user && userStore.user.id) {
      // 用户信息存在于缓存中
      currentUser.value = userStore.user
    } else {
      // 只在冷却时间过后才显示警告
      const now = Date.now()
      if (
        !projectLoadingState.value.lastErrorTime ||
        now - projectLoadingState.value.lastErrorTime > projectLoadingState.value.errorCooldown
      ) {
        ElMessage.warning('未获取到当前用户信息')
        projectLoadingState.value.lastErrorTime = now
      }
      return
    }
  }

  projectLoadingState.value.isLoading = true
  projectLoadingState.value.hasError = false

  try {
    // 获取当前用户参与的项目列表；填报入口会通过 worktimeEntryProjects 过滤终态项目
    const response = await api.get(`/api/projects/user/${currentUser.value.id}`)
    projectList.value = response.data || []
    console.log('获取到用户参与的项目列表:', projectList.value)

    // 更新加载状态
    projectLoadingState.value.cacheValid = true
    projectLoadingState.value.lastFetchTime = Date.now()
    projectLoadingState.value.retryCount = 0
    projectLoadingState.value.hasError = false

    // 在项目列表加载完成后初始化批量填写表格
    if (activeTab.value === 'batch') {
      await initBatchDateRange()
    }
  } catch (error) {
    console.error('获取项目列表失败:', error)
    projectLoadingState.value.hasError = true
    projectLoadingState.value.errorMessage = error.message
    projectLoadingState.value.retryCount++

    // 只在冷却时间过后才显示错误消息
    const now = Date.now()
    if (
      !projectLoadingState.value.lastErrorTime ||
      now - projectLoadingState.value.lastErrorTime > projectLoadingState.value.errorCooldown
    ) {
      ElMessage.error('获取项目列表失败: ' + error.message)
      projectLoadingState.value.lastErrorTime = now
    }
  } finally {
    projectLoadingState.value.isLoading = false
  }
}

const fetchApprovalList = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    // 如果没有用户信息，尝试从缓存中获取
    if (userStore.user && userStore.user.id) {
      // 用户信息存在于缓存中
      currentUser.value = userStore.user
    } else {
      ElMessage.warning('未获取到当前用户信息')
      return
    }
  }

  approvalLoading.value = true

  try {
    // 构建查询参数
    const params = {
      _t: new Date().getTime() // 添加时间戳参数，避免浏览器缓存
    }

    // 如果有项目筛选
    if (approvalSearchForm.projectId) {
      params.projectId = approvalSearchForm.projectId
    }

    // 如果有日期范围筛选
    if (approvalSearchForm.dateRange && approvalSearchForm.dateRange.length === 2) {
      params.startDate = approvalSearchForm.dateRange[0]
      params.endDate = approvalSearchForm.dateRange[1]
    } else {
      // 默认日期范围：当前年度的所有日期
      const now = new Date()
      const year = now.getFullYear()

      // 当前年的第一天
      params.startDate = `${year}-01-01`

      // 当前年的最后一天
      params.endDate = `${year}-12-31`
    }

    // 如果有状态筛选
    if (approvalSearchForm.status) {
      params.approved = approvalSearchForm.status === 'approved'
    }

    // 添加分页参数
    params.page = approvalPagination.currentPage - 1 // 后端从0开始计数
    params.size = approvalPagination.pageSize

    console.log('获取工时记录，参数:', params)

    // 调用API获取工时记录
    const response = await api.get(`/api/worktime/user/${currentUser.value.id}/range`, { params })

    // 处理返回的数据
    if (Array.isArray(response.data)) {
      // 如果返回的是数组，则直接使用
      approvalList.value = response.data
      approvalPagination.total = response.data.length // 注意：这里只是临时处理，实际应该由后端返回总数
    } else if (response.data && response.data.content) {
      // 如果返回的是分页对象，则提取content属性
      approvalList.value = response.data.content
      approvalPagination.total = response.data.totalElements || 0
    } else {
      approvalList.value = []
      approvalPagination.total = 0
    }

    // 按日期降序排序
    approvalList.value.sort((a, b) => new Date(b.date) - new Date(a.date))

    console.log('获取到工时记录:', approvalList.value.length, '条')
  } catch (error) {
    console.error('获取工时记录失败:', error)
    ElMessage.error('获取工时记录失败: ' + error.message)
    approvalList.value = []
  } finally {
    approvalLoading.value = false
  }
}

// 搜索工时列表
const searchApprovalList = () => {
  approvalPagination.currentPage = 1 // 重置到第一页
  fetchApprovalList()
}

// 重置搜索条件
const resetApprovalSearch = () => {
  approvalSearchForm.projectId = ''
  approvalSearchForm.dateRange = []
  approvalSearchForm.status = ''
  searchApprovalList()
}

// 分页大小变化处理
const handleApprovalSizeChange = (size) => {
  approvalPagination.pageSize = size
  fetchApprovalList()
}

// 分页页码变化处理
const handleApprovalCurrentChange = (page) => {
  approvalPagination.currentPage = page
  fetchApprovalList()
}

// 查看工时记录详情
const viewTimeReportDetail = (record) => {
  selectedTimeReport.value = record
  timeReportDetailVisible.value = true
}

const rejectTimeReport = async (record) => {
  try {
    const reason = await ElMessageBox.prompt('请输入驳回原因', '驳回工时', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      inputPlaceholder: '请输入驳回原因'
    })

    await api.put(`/api/worktime/reject/${record.id}`, { reason: reason.value })
    ElMessage.success('工时已驳回')
    record.approved = false
    fetchApprovalList() // 刷新列表
    timeReportDetailVisible.value = false
  } catch (error) {
    if (error === 'cancel') {
      return
    }
    console.error('驳回工时失败:', error)
    ElMessage.error('驳回工时失败: ' + error.message)
  }
}

const fetchStatisticsData = async () => {
  console.log('fetchStatisticsData 被调用，日期范围:', statisticsDateRange.value)

  if (
    !statisticsDateRange.value ||
    statisticsDateRange.value.length !== 2 ||
    !currentUser.value ||
    !currentUser.value.id
  ) {
    console.log('条件检查未通过:', {
      hasDateRange: !!statisticsDateRange.value,
      dateRangeLength: statisticsDateRange.value ? statisticsDateRange.value.length : 0,
      hasCurrentUser: !!currentUser.value,
      hasUserId: currentUser.value ? !!currentUser.value.id : false
    })

    if (!currentUser.value || !currentUser.value.id) {
      console.log('尝试获取用户信息')
      if (userStore.user && userStore.user.id) {
        console.log('从 userStore 获取到用户信息')
        currentUser.value = userStore.user
      } else if (userStore.token) {
        console.log('尝试从服务器获取用户信息')
        await userStore.fetchUser()
        if (userStore.user && userStore.user.id) {
          console.log('从服务器获取到用户信息')
          currentUser.value = userStore.user
        } else {
          console.log('无法获取用户信息')
          ElMessage.warning('未获取到当前用户信息')
          return
        }
      } else {
        console.log('无法获取用户信息，没有 token')
        ElMessage.warning('未获取到当前用户信息')
        return
      }
    }

    if (!statisticsDateRange.value || statisticsDateRange.value.length !== 2) {
      console.log('日期范围无效，退出函数')
      return
    }
  }

  try {
    console.log('开始处理日期范围并获取统计数据')

    // 确保日期格式正确
    let startDate, endDate

    // 检查日期格式是否为 YYYY-MM-DD
    if (statisticsDateRange.value[0].includes('-') && statisticsDateRange.value[0].split('-').length === 3) {
      // 已经是 YYYY-MM-DD 格式
      startDate = statisticsDateRange.value[0]
    } else if (statisticsDateRange.value[0].includes('-') && statisticsDateRange.value[0].split('-').length === 2) {
      // 是 YYYY-MM 格式，转换为 YYYY-MM-01
      startDate = `${statisticsDateRange.value[0]}-01`
    } else {
      // 其他格式，使用当前日期
      const now = new Date()
      startDate = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
    }

    // 检查结束日期格式
    if (statisticsDateRange.value[1].includes('-') && statisticsDateRange.value[1].split('-').length === 3) {
      // 已经是 YYYY-MM-DD 格式
      endDate = statisticsDateRange.value[1]
    } else if (statisticsDateRange.value[1].includes('-') && statisticsDateRange.value[1].split('-').length === 2) {
      // 是 YYYY-MM 格式，计算月末
      const [endYear, endMonthStr] = statisticsDateRange.value[1].split('-')
      const endMonthNum = parseInt(endMonthStr)
      // 使用下个月的第0天来获取当前月的最后一天
      const lastDay = new Date(parseInt(endYear), endMonthNum, 0).getDate()
      endDate = `${statisticsDateRange.value[1]}-${String(lastDay).padStart(2, '0')}`
    } else {
      // 其他格式，使用当前日期的月末
      const now = new Date()
      const lastDay = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate()
      endDate = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(lastDay).padStart(2, '0')}`
    }

    console.log('处理后的日期范围:', startDate, '至', endDate)

    console.log('获取统计数据，日期范围:', startDate, '至', endDate)
    console.log('当前用户ID:', currentUser.value.id)
    console.log('选择的项目ID:', selectedProjectId.value)

    // 使用统一的综合统计API，消除N+1查询问题
    const apiUrl = '/api/worktime/unified/stats'
    let params = { startDate, endDate }

    // 始终添加当前用户过滤，统计报表仅统计当前用户工时
    if (currentUser.value && currentUser.value.id) {
      params.userId = currentUser.value.id
    }

    // 如果选择了项目，再叠加项目过滤（个人视角下的某个项目）
    if (selectedProjectId.value) {
      params.projectId = selectedProjectId.value
    }

    console.log('使用统一综合统计API:', apiUrl, '参数:', params)
    const response = await api.get(apiUrl, { params })

    console.log('API响应数据:', response.data)

    // 处理统一API的响应数据结构
    let responseData
    if (response.data && response.data.code === 200 && response.data.data) {
      // 统一API的嵌套结构 {code, message, data}
      responseData = response.data.data
      console.log('使用统一API数据结构:', responseData)
    } else {
      // 直接结构（兼容性处理）
      responseData = response.data
      console.log('使用直接数据结构:', responseData)
    }

    // 从统一API响应中获取聚合数据
    const totalHours = responseData.totalHours || 0
    const overtimeHours = responseData.overtimeHours || 0
    const workload = responseData.workload || 0
    const recordCount = responseData.recordCount || 0
    const averageHoursPerRecord = responseData.averageHoursPerRecord || 0
    const projectStats = responseData.projectStats || []
    const userStats = responseData.userStats || []

    console.log('项目统计数据:', projectStats)
    console.log('用户统计数据:', userStats)
    console.log('汇总统计数据:', {
      totalHours,
      overtimeHours,
      workload,
      recordCount,
      averageHoursPerRecord
    })

    // 处理统计数据用于表格显示
    if (selectedProjectId.value && projectStats.length > 0) {
      // 如果选择了特定项目，显示该项目的用户分布数据
      statisticsData.value = userStats.map(userStat => ({
        projectName: `${userStat.userName} (${userStat.userEmail})`,
        totalHours: userStat.totalHours,
        percentage: totalHours > 0 ? ((userStat.totalHours / totalHours) * 100).toFixed(2) + '%' : '0%'
      }))
    } else {
      // 显示所有项目的数据
      statisticsData.value = projectStats.map(projectStat => ({
        projectName: projectStat.projectName,
        totalHours: projectStat.totalHours,
        percentage: totalHours > 0 ? ((projectStat.totalHours / totalHours) * 100).toFixed(2) + '%' : '0%'
      }))
    }

    // 按工时降序排序
    statisticsData.value.sort((a, b) => b.totalHours - a.totalHours)

    // 更新汇总数据
    summaryData.value = {
      totalHours: totalHours.toFixed(2),
      overtimeHours: overtimeHours.toFixed(2),
      workload: (workload * 100).toFixed(2), // 转换为百分比
      recordCount: recordCount,
      averageHoursPerRecord: averageHoursPerRecord.toFixed(2)
    }

    console.log('获取到统计数据:', statisticsData.value)

    // 初始化图表
    if (statisticsData.value.length > 0) {
      console.log('准备初始化图表，数据条数:', statisticsData.value.length)
      setTimeout(() => {
        initStatisticsChart()
      }, 100)
    } else {
      console.log('没有统计数据，不初始化图表')
    }
  } catch (error) {
    console.error('获取统计数据失败:', error)
    ElMessage.error('获取统计数据失败: ' + error.message)
    statisticsData.value = []
    summaryData.value = {
      totalHours: '0.00',
      overtimeHours: '0.00',
      workload: '0',
      recordCount: 0,
      averageHoursPerRecord: '0.00'
    }
  }
}

const initStatisticsChart = async () => {
  try {
    console.log('开始初始化图表')
    const chartDom = document.getElementById('timeStatisticsChart')
    if (!chartDom) {
      console.error('找不到图表DOM元素')
      return
    }

    console.log('准备图表数据')
    // 确保统计数据有效
    if (!statisticsData.value || statisticsData.value.length === 0) {
      console.warn('没有有效的统计数据用于图表')
      return
    }

    // 准备图表数据
    const chartData = statisticsData.value.map((item) => ({
      value: item.totalHours,
      name: item.projectName
    }))
    console.log('图表数据:', chartData)

    // 初始化图表
    console.log('初始化ECharts实例')
    const myChart = await initEchartsInstance(chartDom)
    if (!myChart || !chartDom.isConnected) return

    const option = {
      tooltip: {
        trigger: 'item',
        formatter: '{a} <br/>{b}: {c} 小时 ({d}%)'
      },
      legend: {
        top: '5%',
        left: 'center'
      },
      series: [
        {
          name: '工时分布',
          type: 'pie',
          radius: ['40%', '70%'],
          avoidLabelOverlap: false,
          itemStyle: {
            borderRadius: 10,
            borderColor: '#fff',
            borderWidth: 2
          },
          label: {
            show: false,
            position: 'center'
          },
          emphasis: {
            label: {
              show: true,
              fontSize: 20,
              fontWeight: 'bold'
            }
          },
          labelLine: {
            show: false
          },
          data: chartData
        }
      ]
    }

    console.log('设置图表选项')
    myChart.setOption(option)
    console.log('图表初始化完成')
  } catch (error) {
    console.error('初始化图表失败:', error)
  }
}

const submitTimeReport = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    // 如果没有用户信息，尝试从缓存中获取
    if (userStore.user && userStore.user.id) {
      // 用户信息存在于缓存中
      currentUser.value = userStore.user
    } else {
      ElMessage.warning('未获取到当前用户信息')
      return
    }
  }

  timeReportForm.user.id = currentUser.value.id

  try {
    await api.post('/api/worktime', timeReportForm)
    ElMessage.success('工时提交成功')
    // 重置表单
    timeReportForm.project.id = ''
    timeReportForm.date = ''
    timeReportForm.hours = 8
    timeReportForm.workType = '开发'
    timeReportForm.description = ''
  } catch (error) {
    console.error('提交工时失败:', error)
    ElMessage.error('提交工时失败: ' + error.message)
  }
}

const approveTimeReport = async (record) => {
  try {
    await api.put(`/api/worktime/approve/${record.id}`)
    ElMessage.success('审批通过')
    record.approved = true
    fetchApprovalList() // 刷新列表
    timeReportDetailVisible.value = false
  } catch (error) {
    console.error('审批工时失败:', error)
    ElMessage.error('审批工时失败: ' + error.message)
  }
}

const deleteTimeReport = async (record) => {
  try {
    await ElMessageBox.confirm('确定要删除这条工时记录吗？', '确认删除', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await api.delete(`/api/worktime/${record.id}`)
    ElMessage.success('删除成功')
    fetchApprovalList() // 刷新列表
    timeReportDetailVisible.value = false
  } catch (error) {
    if (error === 'cancel') {
      return
    }
    console.error('删除工时失败:', error)
    ElMessage.error('删除工时失败: ' + error.message)
  }
}

// 从全局配置获取默认日期范围（字符串格式）
const getDefaultDateRange = () => {
  try {
    return APP_CONFIG?.DEFAULT_DATE_RANGE?.getRange() || []
  } catch (error) {
    console.error('获取默认日期范围失败:', error)
    return []
  }
}

// 从全局配置获取默认日期范围（Date对象格式）
const getDefaultDateRangeDates = () => {
  try {
    return APP_CONFIG?.DEFAULT_DATE_RANGE?.getRangeDates() || [new Date(), new Date()]
  } catch (error) {
    console.error('获取默认日期范围(Date对象)失败:', error)
    // 返回默认值：当前日期和当前日期
    return [new Date(), new Date()]
  }
}

const initBatchDateRange = async () => {
  console.log('初始化批量日期范围，当前值:', batchDateRange.value)

  // 检查日期范围是否有效
  let needsReset = true

  if (batchDateRange.value && batchDateRange.value.length === 2) {
    try {
      const startDate = new Date(batchDateRange.value[0])
      const endDate = new Date(batchDateRange.value[1])

      if (!isNaN(startDate.getTime()) && !isNaN(endDate.getTime()) && startDate <= endDate) {
        console.log('当前批量日期范围有效，无需重置')
        needsReset = false
      } else {
        console.warn('当前批量日期范围无效，需要重置')
      }
    } catch (error) {
      console.error('解析批量日期范围时出错:', error)
    }
  } else {
    console.warn('批量日期范围不完整，需要重置')
  }

  if (needsReset) {
    // 获取默认日期范围
    const defaultRange = getDefaultDateRange()
    console.log('获取到的默认日期范围:', defaultRange)

    if (defaultRange && defaultRange.length === 2) {
      batchDateRange.value = defaultRange
      console.log('已重置批量日期范围为默认值:', batchDateRange.value)
    } else {
      // 如果默认日期范围无效，则使用当前月的日期范围
      const now = new Date()
      const year = now.getFullYear()
      const month = now.getMonth() + 1

      // 上个月的25号到当前月的24号
      let startMonth, startYear, endMonth, endYear

      if (now.getDate() < 25) {
        // 如果当前日期小于25号，则是上上个月25号到上个月24号
        if (month === 1) {
          startMonth = 11
          startYear = year - 1
          endMonth = 12
          endYear = year - 1
        } else if (month === 2) {
          startMonth = 12
          startYear = year - 1
          endMonth = 1
          endYear = year
        } else {
          startMonth = month - 2
          startYear = year
          endMonth = month - 1
          endYear = year
        }
      } else {
        // 如果当前日期大于等于25号，则是上个月25号到当前月24号
        if (month === 1) {
          startMonth = 12
          startYear = year - 1
          endMonth = 1
          endYear = year
        } else {
          startMonth = month - 1
          startYear = year
          endMonth = month
          endYear = year
        }
      }

      batchDateRange.value = [
        `${startYear}-${String(startMonth).padStart(2, '0')}-25`,
        `${endYear}-${String(endMonth).padStart(2, '0')}-24`
      ]

      console.log('已设置批量日期范围为上月25日至本月24日:', batchDateRange.value)
    }
  }

  // 预加载工作日数据
  await fetchWorkdays(batchDateRange.value)

  // 生成批量表格
  generateBatchTable()

  // 加载已提交的工时数据
  loadSubmittedWorkTime()
}

const generateBatchTable = async () => {
  console.log('generateBatchTable 被调用，日期范围:', batchDateRange.value)

  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    console.warn('批量填写日期范围无效:', batchDateRange.value)
    ElMessage.warning('请选择日期范围')
    return
  }

  // 防止重复生成
  if (batchState.value.isGenerating) {
    console.log('批量表格正在生成中，跳过重复请求')
    return
  }

  batchState.value.isGenerating = true
  batchLoading.value = true
  console.log('开始生成批量表格，日期范围:', batchDateRange.value[0], '至', batchDateRange.value[1])

  try {
    // 确保日期格式正确
    const startDate = new Date(batchDateRange.value[0])
    const endDate = new Date(batchDateRange.value[1])

    console.log('解析后的日期对象:', startDate, endDate)

    if (isNaN(startDate.getTime()) || isNaN(endDate.getTime())) {
      console.error('日期格式无效:', batchDateRange.value)
      ElMessage.warning('日期格式无效，请重新选择')
      return
    }

    if (startDate > endDate) {
      console.error('开始日期晚于结束日期:', startDate, endDate)
      ElMessage.warning('开始日期不能晚于结束日期')
      return
    }

    // 计算日期列表
    const dates = []
    let currentDate = new Date(startDate)
    while (currentDate <= endDate) {
      const year = currentDate.getFullYear()
      const month = String(currentDate.getMonth() + 1).padStart(2, '0')
      const day = String(currentDate.getDate()).padStart(2, '0')
      dates.push(`${year}-${month}-${day}`)
      currentDate.setDate(currentDate.getDate() + 1)
    }
    batchDates.value = dates
    console.log('生成的日期列表:', batchDates.value)
    console.log('批量日期数组详情:', {
      total: batchDates.value.length,
      first: batchDates.value[0],
      last: batchDates.value[batchDates.value.length - 1],
      samples: batchDates.value.slice(0, 10)
    })

    // 检查项目列表
    if (!worktimeEntryProjects.value || worktimeEntryProjects.value.length === 0) {
      console.warn('项目列表为空，尝试获取项目数据')

      // 检查是否已经达到最大重试次数
      if (projectLoadingState.value.retryCount >= projectLoadingState.value.maxRetries) {
        console.warn('已达到最大重试次数，显示空状态')
        batchState.value.isEmpty = true
        batchState.value.showEmptyState = true

        // 只在第一次显示空状态警告时提示用户
        if (!batchState.value.hasShownEmptyWarning) {
          ElMessage.info('当前没有可用的项目数据，请联系管理员确认您的项目权限')
          batchState.value.hasShownEmptyWarning = true
        }

        batchProjects.value = []
        return
      }

      try {
        await fetchProjects(true) // 强制刷新项目列表

        if (worktimeEntryProjects.value && worktimeEntryProjects.value.length > 0) {
          console.log('成功获取项目列表，继续生成表格')
          buildBatchProjects(dates)
          batchState.value.isEmpty = false
          batchState.value.showEmptyState = false
          // 加载已提交的工时数据
          await loadSubmittedWorkTime()
        } else {
          console.warn('获取项目列表后仍为空')
          batchState.value.isEmpty = true
          batchState.value.showEmptyState = true
          batchProjects.value = []

          // 只在冷却时间过后才显示警告
          const now = Date.now()
          if (
            !batchState.value.hasShownEmptyWarning ||
            !projectLoadingState.value.lastErrorTime ||
            now - projectLoadingState.value.lastErrorTime > projectLoadingState.value.errorCooldown
          ) {
            ElMessage.warning('暂无可用项目，请联系管理员确认您的项目权限')
            batchState.value.hasShownEmptyWarning = true
            projectLoadingState.value.lastErrorTime = now
          }
        }
      } catch (error) {
        console.error('获取项目列表失败:', error)
        batchState.value.isEmpty = true
        batchState.value.showEmptyState = true
        batchProjects.value = []

        // 只在冷却时间过后才显示错误消息
        const now = Date.now()
        if (
          !projectLoadingState.value.lastErrorTime ||
          now - projectLoadingState.value.lastErrorTime > projectLoadingState.value.errorCooldown
        ) {
          ElMessage.error('获取项目列表失败，请稍后重试')
          projectLoadingState.value.lastErrorTime = now
        }
      }
    } else {
      // 构建项目数据
      buildBatchProjects(dates)
      batchState.value.isEmpty = false
      batchState.value.showEmptyState = false
      // 加载已提交的工时数据
      await loadSubmittedWorkTime()
    }
  } catch (error) {
    console.error('生成批量表格失败:', error)
    batchState.value.isEmpty = true
    batchState.value.showEmptyState = true

    // 只在冷却时间过后才显示错误消息
    const now = Date.now()
    if (
      !projectLoadingState.value.lastErrorTime ||
      now - projectLoadingState.value.lastErrorTime > projectLoadingState.value.errorCooldown
    ) {
      ElMessage.error('生成批量表格失败: ' + error.message)
      projectLoadingState.value.lastErrorTime = now
    }
  } finally {
    batchLoading.value = false
    batchState.value.isGenerating = false
    batchState.value.lastGenerationTime = Date.now()
  }
}

// 加载已提交的工时数据
const loadSubmittedWorkTime = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    // 如果没有用户信息，尝试从缓存中获取
    if (userStore.user && userStore.user.id) {
      // 用户信息存在于缓存中
      currentUser.value = userStore.user
    } else {
      console.warn('未获取到当前用户信息，无法加载已提交工时')
      return
    }
  }

  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    console.warn('批量填写日期范围无效，无法加载已提交工时')
    return
  }

  try {
    batchLoading.value = true
    console.log('加载已提交工时，日期范围:', batchDateRange.value[0], '至', batchDateRange.value[1])

    // 构建查询参数
    const params = {
      startDate: batchDateRange.value[0],
      endDate: batchDateRange.value[1],
      _t: new Date().getTime(), // 添加时间戳参数，避免浏览器缓存
      size: 1000 // 设置较大的分页大小，确保能获取到所有记录
    }

    console.log('查询工时记录参数:', params)

    // 调用API获取工时记录
    const response = await api.get(`/api/worktime/user/${currentUser.value.id}/range`, { params })

    // 处理返回的数据
    let workTimeRecords = []
    if (Array.isArray(response.data)) {
      // 如果返回的是数组，则直接使用
      workTimeRecords = response.data
    } else if (response.data && response.data.content) {
      // 如果返回的是分页对象，则提取content属性
      workTimeRecords = response.data.content
    }

    console.log('获取到工时记录:', workTimeRecords.length, '条')

    // 将已提交的工时数据填充到批量表格中
    terminalProjectDailyHours.value = {}
    const terminalProjectIds = new Set(
      projectList.value
        .filter((project) => ['CLOSED', 'COMPLETED'].includes(project.status))
        .map((project) => project.id)
    )
    if (workTimeRecords.length > 0) {
      // 创建一个映射，用于存储已提交的工时记录
      const submittedHoursMap = {}
      const terminalHoursByProject = {}

      // 处理已提交的工时记录；终态项目不进入可编辑表格，但仍计入每日总工时
      workTimeRecords.forEach((record) => {
        const projectId = record.project?.id
        const date = record.date
        const hours = record.hours

        if (projectId && date && hours !== undefined) {
          const isTerminalProject = terminalProjectIds.has(projectId)
            || ['CLOSED', 'COMPLETED'].includes(record.project?.status)
          if (isTerminalProject) {
            if (!terminalHoursByProject[projectId]) {
              terminalHoursByProject[projectId] = {}
            }
            terminalHoursByProject[projectId][date] = Math.max(
              terminalHoursByProject[projectId][date] || 0,
              hours
            )
            return
          }
          if (!submittedHoursMap[projectId]) {
            submittedHoursMap[projectId] = {}
          }
          submittedHoursMap[projectId][date] = hours
        }
      })

      // 与后端统计口径一致：同员工、同项目、同日期重复记录取最大值，再跨项目汇总
      Object.values(terminalHoursByProject).forEach((projectHours) => {
        Object.entries(projectHours).forEach(([date, hours]) => {
          terminalProjectDailyHours.value[date] = (terminalProjectDailyHours.value[date] || 0) + hours
        })
      })

      // 清空原始数据映射
      originalWorkTimeData.value.clear()

      // 填充已提交的工时数据，并记录原始数据
      batchProjects.value.forEach((project) => {
        const projectId = project.id
        const submittedHours = submittedHoursMap[projectId] || {}

        // 为这个项目创建原始数据映射
        const projectOriginalData = {}

        batchDates.value.forEach((date) => {
          // 记录原始工时数据（包括0值）
          const originalHours = submittedHours[date] || 0
          projectOriginalData[date] = originalHours

          // 更新界面显示的工时数据
          project.hours[date] = originalHours
        })

        // 存储项目的原始数据
        originalWorkTimeData.value.set(projectId, projectOriginalData)
      })

      console.log('已填充工时数据到批量表格，并保存原始数据用于变更对比')
      console.log('原始工时数据映射:', originalWorkTimeData.value)
    } else {
      // 如果没有已提交的工时记录，也需要记录原始数据（全为0）
      originalWorkTimeData.value.clear()
      batchProjects.value.forEach((project) => {
        const projectOriginalData = {}
        batchDates.value.forEach((date) => {
          projectOriginalData[date] = 0
        })
        originalWorkTimeData.value.set(project.id, projectOriginalData)
      })
      console.log('未找到已提交工时记录，记录全0原始数据')
    }
  } catch (error) {
    console.error('加载已提交工时失败:', error)
    ElMessage.error('加载已提交工时失败: ' + error.message)
  } finally {
    batchLoading.value = false
  }
}

// 辅助函数：构建批量项目数据
const buildBatchProjects = (dates) => {
  console.log('构建批量项目数据，项目数量:', worktimeEntryProjects.value.length)

  // 清空原始数据映射
  originalWorkTimeData.value.clear()

  batchProjects.value = worktimeEntryProjects.value.map((project) => {
    const hours = {}
    const projectOriginalData = {}

    dates.forEach((date) => {
      hours[date] = 0
      projectOriginalData[date] = 0 // 初始化原始数据也为0
    })

    // 存储项目的原始数据
    originalWorkTimeData.value.set(project.id, projectOriginalData)

    // 获取项目经理名称
    let managerName = '未知'
    if (project.managerName) {
      // 如果直接有managerName字段
      managerName = project.managerName
    } else if (project.manager) {
      // 如果有manager对象
      if (typeof project.manager === 'string') {
        // 如果manager是字符串
        managerName = project.manager
      } else if (project.manager.realName) {
        // 优先使用realName（真实姓名）
        managerName = project.manager.realName
      } else if (project.manager.name) {
        // 如果manager对象有name属性
        managerName = project.manager.name
      } else if (project.manager.username) {
        // 最后使用username（登录账号）
        managerName = project.manager.username
      } else if (project.manager.firstName && project.manager.lastName) {
        // 如果manager对象有firstName和lastName属性
        managerName = `${project.manager.firstName} ${project.manager.lastName}`
      } else if (project.manager.firstName) {
        // 如果manager对象只有firstName属性
        managerName = project.manager.firstName
      } else if (project.manager.lastName) {
        // 如果manager对象只有lastName属性
        managerName = project.manager.lastName
      }
    }

    console.log('项目:', project.name, '经理:', managerName)

    return {
      id: project.id,
      name: project.name,
      managerName: managerName,
      hours
    }
  })
  console.log('批量项目数据构建完成，数量:', batchProjects.value.length)
  console.log('初始化原始数据映射，项目数量:', originalWorkTimeData.value.size)
}

const formatDateLabel = (dateStr) => {
  const [, month, day] = dateStr.split('-') // 使用逗号跳过不需要的年份变量
  return `${month}/${day}`
}

const calculateTotalHours = (hoursObj) => {
  return Object.values(hoursObj).reduce((sum, val) => sum + (val || 0), 0)
}

const validateHours = (value) => {
  if (value < 0) return 0
  if (value > 8) return 8
  return value
}

// 验证用户每天总工时不超过8小时
const validateUserDailyHours = (date, newHours, projectId) => {
  console.log('验证用户每天总工时:', { date, newHours, projectId })

  // 计算用户在指定日期的总工时；终态项目历史工时不可编辑但仍占用当天额度
  let totalHours = terminalProjectDailyHours.value[date] || 0
  batchProjects.value.forEach((project) => {
    if (project.id === projectId) {
      // 当前项目使用新的工时值
      totalHours += newHours || 0
    } else {
      // 其他项目使用现有工时值
      totalHours += project.hours[date] || 0
    }
  })

  console.log(`用户在 ${date} 的总工时: ${totalHours}`)

  // 如果总工时超过8小时，显示警告并调整
  if (totalHours > 8) {
    ElMessage.warning(`${date} 当天总工时不能超过8小时，当前总计：${totalHours}小时`)

    // 计算当前项目的最大允许工时
    const otherProjectsHours = totalHours - (newHours || 0)
    const maxAllowedHours = Math.max(0, 8 - otherProjectsHours)

    console.log(`其他项目工时: ${otherProjectsHours}, 当前项目最大允许: ${maxAllowedHours}`)

    // 找到并调整当前项目的工时
    const project = batchProjects.value.find((p) => p.id === projectId)
    if (project) {
      project.hours[date] = maxAllowedHours
      ElMessage.info(`已调整为 ${maxAllowedHours} 小时，使当天总计不超过8小时`)
    }

    return maxAllowedHours
  }

  return newHours
}

// 获取工作日数据
const fetchWorkdays = async (dateRange) => {
  if (!dateRange || dateRange.length !== 2) {
    console.warn('日期范围无效')
    return
  }

  const cacheKey = `${dateRange[0]}_${dateRange[1]}`
  if (workdayCache.value.has(cacheKey)) {
    console.log('使用缓存的工作日数据')
    return workdayCache.value.get(cacheKey)
  }

  try {
    const startDate = new Date(dateRange[0])
    const endDate = new Date(dateRange[1])

    const response = await api.get('/api/workdays/by-range', {
      params: {
        startDate: dateRange[0],
        endDate: dateRange[1]
      }
    })

    const workdays = response.data || []
    // 后端已修复时区问题，直接使用日期字符串
    const workdaySet = new Set(
      workdays.map((wd) => {
        // 如果后端返回的是 'yyyy-MM-dd' 格式，直接使用
        if (typeof wd.date === 'string' && wd.date.match(/^\d{4}-\d{2}-\d{2}$/)) {
          return wd.date
        }
        // 如果是时间戳格式，则提取日期部分
        return wd.date.split('T')[0]
      })
    )

    // 缓存结果
    workdayCache.value.set(cacheKey, workdaySet)
    console.log('获取到工作日数据:', workdaySet.size, '个工作日')
    console.log('工作日列表:', Array.from(workdaySet).sort())
    console.log('工作日缓存详情:', {
      cacheKey,
      workdayCount: workdaySet.size,
      workdayArray: Array.from(workdaySet).sort()
    })

    // 详细分析7月5日和6日的状态
    console.log('特别检查 2025-07-05:', workdaySet.has('2025-07-05') ? '工作日' : '非工作日')
    console.log('特别检查 2025-07-06:', workdaySet.has('2025-07-06') ? '工作日' : '非工作日')
    console.log('特别检查 2025-07-04:', workdaySet.has('2025-07-04') ? '工作日' : '非工作日')
    console.log('特别检查 2025-07-07:', workdaySet.has('2025-07-07') ? '工作日' : '非工作日')

    return workdaySet
  } catch (error) {
    console.error('获取工作日数据失败:', error)
    ElMessage.error('获取工作日数据失败')
    return new Set()
  }
}

// 检查是否为工作日
const isWorkday = async (date) => {
  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    // 如果没有日期范围，默认按周末判断
    const day = new Date(date).getDay()
    return day !== 0 && day !== 6
  }

  const workdaySet = await fetchWorkdays(batchDateRange.value)
  return workdaySet.has(date)
}

// 同步检查是否为工作日（用于模板中的禁用状态）
const isWorkdayForDate = (date) => {
  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    // 如果没有日期范围，默认按周末判断
    const day = new Date(date).getDay()
    return day !== 0 && day !== 6
  }

  const cacheKey = `${batchDateRange.value[0]}_${batchDateRange.value[1]}`
  const workdaySet = workdayCache.value.get(cacheKey)
  if (workdaySet) {
    return workdaySet.has(date)
  }

  // 如果没有缓存，默认按周末判断
  const day = new Date(date).getDay()
  return day !== 0 && day !== 6
}

const getCellClass = ({ columnIndex }) => {
  // 添加调试信息
  console.log('getCellClass called with columnIndex:', columnIndex, 'batchDates length:', batchDates.value.length)

  if (columnIndex > 2 && columnIndex < batchDates.value.length + 3) {
    const dateIndex = columnIndex - 3
    const date = batchDates.value[dateIndex]

    console.log('Column', columnIndex, '-> Date index:', dateIndex, '-> Date:', date)

    if (!date) {
      console.warn('Date is undefined for columnIndex:', columnIndex, 'dateIndex:', dateIndex)
      return ''
    }

    const day = new Date(date).getDay()

    // 检查是否在工作日缓存中
    if (batchDateRange.value && batchDateRange.value.length === 2) {
      const cacheKey = `${batchDateRange.value[0]}_${batchDateRange.value[1]}`
      const workdaySet = workdayCache.value.get(cacheKey)
      if (workdaySet) {
        const isWorkday = workdaySet.has(date)
        console.log('Date:', date, 'is workday:', isWorkday)
        if (!isWorkday) {
          return 'non-workday-cell' // 非工作日样式
        }
      }
    }

    // 周末样式（作为备用）
    if (day === 0 || day === 6) {
      console.log('Date:', date, 'is weekend')
      return 'weekend-cell'
    }
  }
  return ''
}

const submitBatchTimeRecords = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    // 如果没有用户信息，尝试从缓存中获取
    if (userStore.user && userStore.user.id) {
      // 用户信息存在于缓存中
      currentUser.value = userStore.user
    } else {
      ElMessage.warning('未获取到当前用户信息')
      return
    }
  }

  const records = []
  let changedCount = 0
  let deletedCount = 0

  batchProjects.value.forEach((project) => {
    const projectId = project.id
    const originalData = originalWorkTimeData.value.get(projectId) || {}

    Object.entries(project.hours).forEach(([date, currentHours]) => {
      const originalHours = originalData[date] || 0

      // 检查是否有变化（包括从有工时改为0工时的情况）
      if (currentHours !== originalHours) {
        changedCount++

        if (currentHours === 0) {
          deletedCount++
        }

        records.push({
          project: { id: project.id },
          user: { id: currentUser.value.id },
          date,
          hours: currentHours,
          workType: '开发', // 默认值，可根据需求调整
          description: '批量填写',
          approved: false
        })
      }
    })
  })

  console.log('变更统计:', {
    totalChanges: changedCount,
    recordsToSubmit: records.length,
    deletedRecords: deletedCount,
    originalDataSize: originalWorkTimeData.value.size
  })

  if (records.length === 0) {
    ElMessage.info('没有工时变更，无需提交')
    return
  }

  // 显示变更统计信息
  const changeInfo = []
  if (deletedCount > 0) {
    changeInfo.push(`${deletedCount} 条记录将被清零`)
  }
  if (changedCount - deletedCount > 0) {
    changeInfo.push(`${changedCount - deletedCount} 条记录将被更新`)
  }

  const confirmMessage = `检测到 ${changedCount} 条工时变更：${changeInfo.join('，')}。确认提交吗？`

  try {
    // 只校验本次发生变更的日期；未修改日期的历史遗留超限不应阻断其他日期提交
    const affectedDates = new Set(records.map((record) => record.date))
    const dailyTotals = {}
    records.forEach((record) => {
      if (!dailyTotals[record.date]) {
        dailyTotals[record.date] = 0
      }
      dailyTotals[record.date] += record.hours
    })

    // 检查现有数据中的其他项目工时
    batchProjects.value.forEach((project) => {
      Object.entries(project.hours).forEach(([date, hours]) => {
        if (!affectedDates.has(date)) return
        if (!records.find((r) => r.date === date && r.project.id === project.id)) {
          // 如果这个日期和项目不在要提交的记录中，说明没有变更，需要计算现有工时
          if (!dailyTotals[date]) {
            dailyTotals[date] = 0
          }
          dailyTotals[date] += hours || 0
        }
      })
    })

    Object.entries(terminalProjectDailyHours.value).forEach(([date, hours]) => {
      if (!affectedDates.has(date)) return
      dailyTotals[date] = (dailyTotals[date] || 0) + hours
    })

    // 检查是否有超过8小时的日期
    const overLimitDates = Object.entries(dailyTotals).filter(([date, total]) => total > 8)

    if (overLimitDates.length > 0) {
      const overLimitInfo = overLimitDates.map(([date, total]) => `${date}(${total}h)`).join('、')
      ElMessage.error(`以下日期总工时超过8小时：${overLimitInfo}，请调整后再提交`)
      return
    }

    await ElMessageBox.confirm(confirmMessage, '确认提交', {
      confirmButtonText: '确认提交',
      cancelButtonText: '取消',
      type: 'info'
    })

    await api.post('/api/worktime/batch', records)
    ElMessage.success(`成功提交 ${changedCount} 条工时变更`)
    // 加载已提交的工时数据，更新原始数据记录
    await loadSubmittedWorkTime()
  } catch (error) {
    if (error === 'cancel') {
      return
    }
    console.error('批量提交工时失败:', error)
    ElMessage.error('批量提交工时失败: ' + error.message)
  }
}

const getStatusTagType = (approved) => {
  return approved ? 'success' : 'warning'
}

const onDateRangeChange = (range) => {
  console.log('统计报表日期范围已更改:', range)
  if (range && range.length === 2) {
    // 日期范围变化时自动获取统计数据
    fetchStatisticsData()
  }
}

const onBatchDateRangeChange = async (range) => {
  console.log('批量填写日期范围已更改:', range)
  if (range && range.length === 2) {
    // 确保日期范围有效
    try {
      const startDate = new Date(range[0])
      const endDate = new Date(range[1])

      if (isNaN(startDate.getTime()) || isNaN(endDate.getTime())) {
        console.error('日期格式无效')
        ElMessage.warning('日期格式无效，请重新选择')
        return
      }

      if (startDate > endDate) {
        console.error('开始日期不能晚于结束日期')
        ElMessage.warning('开始日期不能晚于结束日期')
        return
      }

      // 更新日期范围
      batchDateRange.value = range
      console.log('更新后的批量日期范围:', batchDateRange.value)

      // 预加载工作日数据
      await fetchWorkdays(range)

      // 生成表格
      generateBatchTable()
      // 加载已提交的工时数据
      loadSubmittedWorkTime()
    } catch (error) {
      console.error('处理日期范围时出错:', error)
      ElMessage.error('处理日期范围时出错: ' + error.message)
    }
  } else {
    console.warn('日期范围无效或不完整')
  }
}

// 一键填写当前行的工时
const quickFillRow = (project) => {
  console.log('一键填写项目工时:', project.name)

  if (!batchDates.value || batchDates.value.length === 0) {
    ElMessage.warning('没有可填写的日期')
    return
  }

  let filledCount = 0

  // 遍历所有日期，只填写工作日
  batchDates.value.forEach((date) => {
    // 检查是否是工作日
    if (isWorkdayForDate(date)) {
      // 计算当前日期其他项目的工时总和，包含不可编辑的终态项目历史工时
      let otherProjectsHours = terminalProjectDailyHours.value[date] || 0
      batchProjects.value.forEach((otherProject) => {
        if (otherProject.id !== project.id) {
          otherProjectsHours += otherProject.hours[date] || 0
        }
      })

      // 计算当前项目可以填写的最大工时（保证总工时不超过8小时）
      const maxAllowedHours = Math.max(0, 8 - otherProjectsHours)

      if (maxAllowedHours > 0) {
        // 填写工时，最多8小时
        const hoursToFill = Math.min(8, maxAllowedHours)
        project.hours[date] = hoursToFill
        filledCount++
      } else {
        // 如果当天已经有8小时工时，则不填写
        console.log(`${date} 当天已有工时 ${otherProjectsHours} 小时，无法为项目 ${project.name} 添加工时`)
      }
    }
  })

  if (filledCount > 0) {
    ElMessage.success(`已为项目 "${project.name}" 填写 ${filledCount} 个工作日的工时`)
  } else {
    ElMessage.info(`项目 "${project.name}" 没有可填写的工作日或当天工时已满`)
  }
}

const batchGrandTotalHours = computed(() =>
  batchProjects.value.reduce((sum, project) => sum + calculateTotalHours(project.hours || {}), 0)
)

const quickFillRowWithHours = (project, targetHours) => {
  if (!batchDates.value || batchDates.value.length === 0) {
    ElMessage.warning('没有可填写的日期')
    return
  }

  let filledCount = 0
  batchDates.value.forEach((date) => {
    if (!isWorkdayForDate(date)) return
    if (targetHours === 0) {
      project.hours[date] = 0
      filledCount++
      return
    }
    let otherProjectsHours = terminalProjectDailyHours.value[date] || 0
    batchProjects.value.forEach((otherProject) => {
      if (otherProject.id !== project.id) {
        otherProjectsHours += otherProject.hours[date] || 0
      }
    })
    const maxAllowedHours = Math.max(0, 8 - otherProjectsHours)
    project.hours[date] = Math.min(targetHours, maxAllowedHours)
    validateUserDailyHours(date, project.hours[date], project.id)
    filledCount++
  })

  if (filledCount > 0) {
    ElMessage.success(
      targetHours === 0
        ? `已清零项目 "${project.name}" ${filledCount} 个工作日的工时`
        : `已为项目 "${project.name}" 批量填写 ${filledCount} 个工作日（目标 ${targetHours}h/天）`
    )
  }
}

// 监听项目选择变化
watch(selectedProjectId, (newValue) => {
  console.log('选择的项目已更改:', newValue)
  if (statisticsDateRange.value && statisticsDateRange.value.length === 2) {
    // 项目选择变化时自动获取统计数据
    fetchStatisticsData()
  }
})

const tableRowClassName = () => {
  // 可以根据行数据设置不同的类名
  return ''
}

// 重试获取项目数据
const retryFetchProjects = async () => {
  console.log('用户手动重试获取项目数据')

  // 重置错误状态
  projectLoadingState.value.hasError = false
  projectLoadingState.value.errorMessage = ''
  batchState.value.hasShownEmptyWarning = false

  // 强制刷新项目列表
  await fetchProjects(true)

  // 如果获取成功，重新生成批量表格
  if (worktimeEntryProjects.value && worktimeEntryProjects.value.length > 0) {
    await generateBatchTable()
  }
}

// 重置项目加载状态
const resetProjectState = () => {
  console.log('重置项目加载状态')

  projectLoadingState.value.retryCount = 0
  projectLoadingState.value.hasError = false
  projectLoadingState.value.errorMessage = ''
  projectLoadingState.value.lastErrorTime = null
  projectLoadingState.value.cacheValid = false

  batchState.value.hasShownEmptyWarning = false
  batchState.value.isEmpty = false
  batchState.value.showEmptyState = false

  ElMessage.success('状态已重置，您可以重新尝试获取项目数据')
}

onMounted(async () => {
  try {
    // 初始化工时列表搜索表单
    initApprovalSearchForm()

    // 在页面加载时确保从缓存中获取用户信息，如果没有则从服务器获取
    if (!currentUser.value || !currentUser.value.id) {
      if (userStore.user && userStore.user.id) {
        currentUser.value = userStore.user
      } else if (userStore.token) {
        await userStore.fetchUser()
        if (userStore.user && userStore.user.id) {
          currentUser.value = userStore.user
        }
      }
    }

    // 先获取项目列表
    await fetchProjects()

    // 然后获取工时列表
    await fetchApprovalList()
  } catch (error) {
    console.error('组件初始化失败:', error)
    ElMessage.error('页面加载失败，请刷新重试')
  }

  // 初始化统计日期范围为当前和上个月
  if (!statisticsDateRange.value || statisticsDateRange.value.length !== 2) {
    // 获取默认日期范围
    const defaultRange = getDefaultDateRange()
    console.log('获取到的默认日期范围:', defaultRange)

    if (defaultRange && defaultRange.length === 2) {
      // 使用全局配置的默认日期范围
      statisticsDateRange.value = defaultRange
      console.log('已设置统计日期范围为默认值:', statisticsDateRange.value)
    } else {
      // 如果默认日期范围无效，则使用上个月1号到当前月最后一天
      const now = new Date()
      const year = now.getFullYear()
      const month = now.getMonth() + 1
      const lastMonth = month === 1 ? 12 : month - 1
      const lastYear = month === 1 ? year - 1 : year

      // 上个月的第一天
      const startDate = `${lastYear}-${String(lastMonth).padStart(2, '0')}-01`

      // 当前月的最后一天
      const lastDay = new Date(year, month, 0).getDate()
      const endDate = `${year}-${String(month).padStart(2, '0')}-${String(lastDay).padStart(2, '0')}`

      statisticsDateRange.value = [startDate, endDate]
      console.log('已设置统计日期范围为上月1日至本月最后一天:', statisticsDateRange.value)
    }
  }

  // 自动获取统计数据
  if (statisticsDateRange.value && statisticsDateRange.value.length === 2) {
    fetchStatisticsData()
  }

  // 检查当前用户是否为审批人（这里是简化的逻辑，实际应根据权限系统判断）
  if (currentUser.value && currentUser.value.role) {
    // 确保 roleStr 是字符串类型，并检查是否包含 'manager'
    const roleStr = Array.isArray(currentUser.value.role)
      ? currentUser.value.role.join(',')
      : String(currentUser.value.role)
    if (roleStr.includes('manager')) {
      isApprover.value = true
    }
  }
})

watch(activeTab, async (newTab) => {
  if (newTab === 'batch' && worktimeEntryProjects.value.length > 0) {
    await initBatchDateRange()
  } else if (newTab === 'approval') {
    fetchApprovalList()
  }
})
</script>

<style scoped>
.time-management-container {
  padding: 0;
  max-width: 100%;
  overflow-x: auto;
}

.tab-content {
  padding: 0;
}

.form-section {
  margin-bottom: 32px;
}

.form-content {
  background: transparent;
  padding: 8px 0 0;
  border-radius: 0;
  border: none;
}

.report-form {
  max-width: 600px;
  margin: 0 auto;
}

.approval-container {
  margin-top: 28px;
}

.search-bar {
  margin-bottom: 28px;
}

.search-form {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}

.query-result-info {
  margin-bottom: 16px;
  padding: 10px 15px;
  background-color: #e6f7ff;
  border: 1px solid #bae7ff;
  border-radius: 4px;
  color: #1890ff;
  font-size: 14px;
}

.highlight {
  font-weight: bold;
  color: #0052cc;
}

.pagination-container {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}

.batch-container {
  margin-top: 20px;
}

.batch-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;

}

.batch-date-picker {
  width: 300px;
}

.batch-table-container {
  margin-top: 20px;
  overflow-x: auto;
}

.batch-empty {
  margin-top: 20px;
  text-align: center;
}

:deep(.batch-edit-table td.el-table__cell) {
  padding: 0;
}

.statistics-container {
  margin-top: 20px;
}

.statistics-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.statistics-filters {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.statistics-summary {
  margin-bottom: 20px;
}

.summary-content {
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
}

.summary-item {
  margin: 10px 0;
  min-width: 200px;
}

.summary-label {
  color: #909399;
  font-size: 14px;
}

.summary-value {
  color: #303133;
  font-size: 18px;
  font-weight: bold;
}

.statistics-section {
  margin-bottom: 30px;
}

.section-title {
  font-size: 18px;
  color: #303133;
  margin-bottom: 15px;
  padding-bottom: 10px;
  border-bottom: 1px solid #ebeef5;
}

.chart-container {
  margin-top: 30px;
}

.weekend-cell {
  background-color: #f0f9ff;
}

.non-workday-cell {
  background-color: #fff2f0;
}

.non-workday-cell .el-input-number {
  background-color: #fff2f0;
}

.non-workday-cell .el-input-number.is-disabled {
  background-color: #f5f5f5;
  color: #c0c4cc;
  cursor: not-allowed;
}

/* Tab 内容样式 */
.tab-pane {
  padding: 10px 0;
}

.form-item-hint {
  margin-top: 8px;
  font-size: 12px;
}

/* 批量填写优化样式 */
.batch-empty {
  margin-top: 40px;
  padding: 20px;
}

.empty-description {
  margin: 10px 0;
  color: #909399;
  font-size: 14px;
  line-height: 1.5;
}

.empty-description p {
  margin: 8px 0;
}

.batch-status-info {
  margin-top: 15px;
}

.batch-status-info .el-alert {
  margin-bottom: 10px;
}

/* 项目加载状态样式 */
.project-loading-indicator {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  color: #909399;
  font-size: 14px;
}

.project-loading-indicator .el-icon {
  margin-right: 8px;
  animation: rotate 2s linear infinite;
}

@keyframes rotate {
  from {
    transform: rotate(0deg);
  }

  to {
    transform: rotate(360deg);
  }
}

/* 重试按钮样式 */
.retry-actions {
  margin-top: 15px;
  display: flex;
  gap: 10px;
  justify-content: center;
}

.retry-actions .el-button {
  min-width: 120px;
}

/* 确保表格撑满宽度的样式 */
.full-width-table {
  width: 100% !important;
  table-layout: auto;
}

.full-width-table .el-table__body-wrapper {
  width: 100% !important;
}

.full-width-table .el-table__header-wrapper {
  width: 100% !important;
}

/* 移动卡片是桌面表格的替代视图，默认不能与桌面视图同时渲染。 */
.mobile-time-records,
.mobile-batch-projects {
  display: none;
}

@media (max-width: 768px) {
  .time-management-container {
    overflow-x: visible;
  }

  .report-form {
    max-width: none;
  }

  .report-form :deep(.el-form-item) {
    display: block;
  }

  .report-form :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    margin-bottom: 6px;
    line-height: var(--oa-line-height-base);
    text-align: left;
  }

  .report-form :deep(.el-form-item__content) {
    display: block;
    margin-left: 0 !important;
  }

  .report-form :deep(.el-select),
  .report-form :deep(.el-date-editor),
  .report-form :deep(.el-input-number),
  .report-form :deep(.el-textarea) {
    width: 100%;
  }

  .batch-header,
  .statistics-header {
    align-items: flex-start;
    flex-direction: column;
    gap: var(--oa-spacing-sm);
  }

  .batch-date-picker {
    width: 100%;
  }

  .summary-item {
    width: 100%;
    min-width: 0;
  }

  .desktop-time-list {
    display: none;
  }

  .desktop-batch-edit-table {
    display: none;
  }

  .mobile-batch-projects {
    display: grid;
    gap: 8px;
  }

  .mobile-batch-project {
    padding: 10px;
    background: var(--oa-bg-white);
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    box-shadow: var(--oa-shadow-light);
  }

  .mobile-batch-project header,
  .mobile-batch-project footer {
    display: flex;
    gap: 8px;
    justify-content: space-between;
    align-items: center;
  }

  .mobile-batch-project__name {
    display: block;
    color: var(--oa-text-primary);
    font-size: var(--oa-font-size-base);
    font-weight: var(--oa-font-weight-medium);
    line-height: 1.35;
  }

  .mobile-batch-project__manager {
    display: block;
    margin-top: 2px;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-sm);
  }

  .mobile-batch-project__toggle {
    min-width: 0;
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 2px 0;
    color: inherit;
    text-align: left;
    background: transparent;
    border: 0;
    cursor: pointer;
  }

  .mobile-batch-project__heading {
    min-width: 0;
  }

  .mobile-batch-project__toggle .el-icon {
    flex: 0 0 auto;
    color: var(--oa-text-secondary);
    transition: transform var(--oa-transition-fast);
  }

  .mobile-batch-project:not(.is-collapsed) .mobile-batch-project__toggle .el-icon {
    transform: rotate(180deg);
  }

  .mobile-batch-project__toggle:focus-visible {
    outline: 2px solid var(--oa-primary-color);
    outline-offset: 3px;
    border-radius: var(--oa-border-radius-sm);
  }

  .mobile-batch-project.is-collapsed .mobile-batch-project__body {
    display: none;
  }

  .mobile-batch-project__days {
    margin: 10px 0;
  }

  .mobile-batch-project__day {
    display: grid;
    gap: 3px;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-xs);
    text-align: center;
  }

  .mobile-batch-project__day :deep(.el-input-number) {
    width: 100%;
  }

  .mobile-batch-project__day :deep(.el-input__wrapper) {
    min-height: 34px;
    padding: 0 5px;
  }

  .mobile-batch-project footer {
    padding-top: 8px;
    border-top: 1px solid var(--oa-border-lighter);
    color: var(--oa-text-secondary);
  }

  .mobile-batch-project footer strong {
    color: var(--oa-primary-color);
  }

  .mobile-time-records {
    display: grid;
    gap: 12px;
    margin-top: 12px;
  }

  .mobile-time-record {
    padding: 14px;
    background: var(--oa-bg-white);
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    box-shadow: var(--oa-shadow-light);
  }

  .mobile-time-record header,
  .mobile-time-record footer {
    display: flex;
    gap: 8px;
    justify-content: space-between;
    align-items: flex-start;
  }

  .mobile-time-record h4 { margin: 0; color: var(--oa-text-primary); }
  .mobile-time-record header p { margin: 4px 0 0; color: var(--oa-text-secondary); font-size: var(--oa-font-size-sm); }
  .mobile-time-record__description { margin: 12px 0; color: var(--oa-text-regular); overflow-wrap: anywhere; }
  .mobile-time-record dl { display: grid; grid-template-columns: auto 1fr; gap: 8px; margin: 0 0 12px; font-size: var(--oa-font-size-sm); }
  .mobile-time-record dt { color: var(--oa-text-secondary); }
  .mobile-time-record dd { margin: 0; color: var(--oa-text-regular); }
  .mobile-time-record footer { flex-wrap: wrap; padding-top: 12px; border-top: 1px solid var(--oa-border-lighter); }
  .mobile-time-record footer :deep(.el-button) { flex: 1 1 calc(50% - 4px); margin-left: 0; min-height: 44px; }
  .mobile-time-records :deep(.el-pagination) { justify-self: center; }

  .mobile-batch-projects {
    padding-bottom: 84px;
  }

  .mobile-batch-quick-bar {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 10px;
  }

  .mobile-batch-quick-bar button {
    flex: 1 1 auto;
    min-height: 36px;
    padding: 4px 10px;
    border: 1px solid var(--oa-border-base);
    border-radius: 999px;
    background: var(--oa-bg-secondary);
    color: var(--oa-text-regular);
    font-size: var(--oa-font-size-xs);
    cursor: pointer;
  }

  .mobile-batch-quick-bar button:active {
    border-color: var(--oa-primary-color);
    color: var(--oa-primary-color);
    background: var(--oa-primary-light-9);
  }

  .mobile-batch-sticky-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: calc(var(--oa-mobile-nav-height) + env(safe-area-inset-bottom, 0px));
    z-index: calc(var(--oa-z-index-navigation) + 10);
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 10px 12px;
    background: var(--oa-bg-white);
    border-top: 1px solid var(--oa-border-light);
    box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.08);
  }

  .mobile-batch-sticky-bar__summary {
    display: flex;
    flex-direction: column;
    font-size: var(--oa-font-size-xs);
    color: var(--oa-text-secondary);
  }

  .mobile-batch-sticky-bar__summary strong {
    font-size: var(--oa-font-size-md);
    color: var(--oa-primary-color);
  }

  .mobile-batch-sticky-bar :deep(.el-button) {
    min-height: 44px;
    padding: 0 22px;
  }
}

@media (min-width: 769px) {
  .mobile-batch-quick-bar,
  .mobile-batch-sticky-bar {
    display: none;
  }
}
</style>
