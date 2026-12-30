<template>
  <div class="leave-management-container oa-page-container">
    <div class="oa-page-content">
    <el-tabs v-if="!isChildRoute" v-model="activeTab">
      <el-tab-pane label="请假申请" name="apply">
        <div class="tab-content" v-if="activeTab === 'apply'">
          <div class="form-section oa-section-card">
            <div class="section-header oa-section-header">
              <h3 class="oa-section-title">申请信息</h3>
            </div>
            <div class="form-content">
              <el-form ref="leaveFormRef" :model="leaveForm" :rules="leaveFormRules" label-width="100px" class="apply-form">
                <el-form-item label="请假类型" prop="leaveType">
                  <el-select v-model="leaveForm.leaveType" placeholder="请选择请假类型" @change="onLeaveTypeChange">
                    <el-option
                      v-for="type in leaveTypes"
                      :key="type.value"
                      :label="`${type.label} (剩余: ${getLeaveBalance(type.value)}天)`"
                      :value="type.value"
                    />
                  </el-select>
                </el-form-item>

                <el-form-item label="关联项目" prop="projectId">
                  <el-select v-model="leaveForm.projectId" placeholder="可选，请选择关联项目" clearable filterable>
                    <el-option
                      v-for="project in projectList"
                      :key="project.id"
                      :label="project.name"
                      :value="project.id"
                    />
                  </el-select>
                </el-form-item>

                <!-- 显示当前选择类型的余额信息 -->
                <el-form-item v-if="leaveForm.leaveType && currentBalance" label="余额信息">
                  <el-tag type="info">
                    {{ getCurrentLeaveTypeLabel() }}: 总共{{ currentBalance.totalDays }}天，已用{{
                      currentBalance.usedDays
                    }}天，剩余{{ currentBalance.remainingDays }}天
                  </el-tag>
                </el-form-item>

                <!-- 移动端快捷时段选择 -->
                <el-form-item v-if="isMobile" label="快捷时段">
                  <div class="mobile-leave-presets" role="group" aria-label="快捷请假时段">
                    <button type="button" @click="applyLeavePreset('todayFull')">今日全天</button>
                    <button type="button" @click="applyLeavePreset('todayMorning')">今日上午</button>
                    <button type="button" @click="applyLeavePreset('todayAfternoon')">今日下午</button>
                    <button type="button" @click="applyLeavePreset('tomorrowFull')">明日全天</button>
                  </div>
                </el-form-item>

                <el-form-item label="开始时间" prop="startDate">
                  <div v-if="isMobile" class="mobile-leave-datetime">
                    <el-date-picker
                      v-model="mobileStartDate"
                      type="date"
                      placeholder="选择开始日期"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                      @change="syncLeaveDateTimes('start')"
                    />
                    <div class="mobile-half-day-group" role="group" aria-label="开始时段">
                      <button
                        type="button"
                        :class="{ 'is-active': mobileStartHalf === '09:00' }"
                        @click="setMobileHalf('start', '09:00')"
                      >
                        上午 09:00
                      </button>
                      <button
                        type="button"
                        :class="{ 'is-active': mobileStartHalf === '14:00' }"
                        @click="setMobileHalf('start', '14:00')"
                      >
                        下午 14:00
                      </button>
                    </div>
                  </div>
                  <el-date-picker
                    v-else
                    v-model="leaveForm.startDate"
                    type="datetime"
                    placeholder="选择开始时间"
                    format="YYYY-MM-DD HH:mm"
                    value-format="YYYY-MM-DD HH:mm"
                  />
                </el-form-item>

                <el-form-item label="结束时间" prop="endDate">
                  <div v-if="isMobile" class="mobile-leave-datetime">
                    <el-date-picker
                      v-model="mobileEndDate"
                      type="date"
                      placeholder="选择结束日期"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                      @change="syncLeaveDateTimes('end')"
                    />
                    <div class="mobile-half-day-group" role="group" aria-label="结束时段">
                      <button
                        type="button"
                        :class="{ 'is-active': mobileEndHalf === '12:00' }"
                        @click="setMobileHalf('end', '12:00')"
                      >
                        上午 12:00
                      </button>
                      <button
                        type="button"
                        :class="{ 'is-active': mobileEndHalf === '18:00' }"
                        @click="setMobileHalf('end', '18:00')"
                      >
                        下午 18:00
                      </button>
                    </div>
                  </div>
                  <el-date-picker
                    v-else
                    v-model="leaveForm.endDate"
                    type="datetime"
                    placeholder="选择结束时间"
                    format="YYYY-MM-DD HH:mm"
                    value-format="YYYY-MM-DD HH:mm"
                  />
                </el-form-item>

                <el-form-item v-if="estimatedLeaveDays > 0" label="预计天数">
                  <div class="leave-estimate-hint">
                    <el-tag :type="isLeaveOverBalance ? 'danger' : 'success'">
                      预计请假：{{ estimatedLeaveDays }} 天
                    </el-tag>
                    <span v-if="isLeaveOverBalance" class="leave-estimate-warning">
                      超出剩余余额（剩余 {{ currentBalance.remainingDays }} 天）
                    </span>
                  </div>
                </el-form-item>

                <el-form-item label="请假原因" prop="reason">
                  <el-input v-model="leaveForm.reason" type="textarea" :rows="4" placeholder="请输入请假原因" />
                </el-form-item>

                <el-form-item>
                  <el-button type="primary" v-throttle:2000="submitLeave">提交申请</el-button>
                </el-form-item>
              </el-form>
            </div>
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="请假列表" name="myApplications">
        <div class="tab-content" v-if="activeTab === 'myApplications'">
        <div class="oa-table-card">
          <BaseTable :data="myApplicationsList" :columns="applicationColumns" :show-pagination="false">
            <template #leaveType="{ row }">
              {{ getLeaveTypeLabel(row.leaveType) }}
            </template>
            <template #projectName="{ row }">
              {{ row.projectName || row.project?.name || '无关联项目' }}
            </template>
            <template #status="{ row }">
              <el-tag :type="getStatusTagType(row.status)">
                {{ formatLeaveStatus(row.status) }}
              </el-tag>
            </template>
          </BaseTable>
        </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="请假余额" name="balance">
        <div class="tab-content" v-if="activeTab === 'balance'">
        <div class="balance-container oa-section-card">
          <div class="oa-section-header">
            <h3 class="oa-section-title">{{ new Date().getFullYear() }}年请假余额</h3>
          </div>
          <el-row :gutter="20">
            <el-col v-for="balance in leaveBalances" :key="balance.leaveType" :xs="24" :sm="12" :md="6" :span="6">
              <el-card class="balance-card">
                <template #header>
                  <span>{{ getLeaveTypeLabel(balance.leaveType) }}</span>
                </template>
                <div class="balance-info">
                  <div class="balance-item">
                    <span class="label">总额:</span>
                    <span class="value">{{ balance.totalDays }}天</span>
                  </div>
                  <div class="balance-item">
                    <span class="label">已用:</span>
                    <span class="value used">{{ balance.usedDays }}天</span>
                  </div>
                  <div class="balance-item">
                    <span class="label">剩余:</span>
                    <span class="value remaining" :class="{ low: balance.remainingDays < 3 }"
                      >{{ balance.remainingDays }}天</span
                    >
                  </div>
                  <el-progress
                    :percentage="Math.round((balance.usedDays / balance.totalDays) * 100)"
                    :status="balance.remainingDays < 3 ? 'exception' : 'success'"
                  />
                </div>
              </el-card>
            </el-col>
          </el-row>
        </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="统计报表" name="statistics">
        <div class="tab-content" v-if="activeTab === 'statistics'">
          <div class="statistics-container">
          <div class="filter-container oa-filter-card">
            <OaDateRangePicker
              v-model="statisticsDateRange"
              type="monthrange"
              range-separator="至"
              start-placeholder="开始月份"
              end-placeholder="结束月份"
              format="YYYY-MM"
              value-format="YYYY-MM"
              @change="fetchStatisticsData"
            />
            <el-button type="primary" style="margin-left: 10px" @click="fetchStatisticsData">查询</el-button>
          </div>

          <!-- 汇总信息卡片 -->
          <div class="summary-cards oa-section-card">
            <div class="oa-section-header">
              <h3 class="oa-section-title">统计汇总</h3>
            </div>
            <el-row :gutter="20">
              <el-col :xs="12" :sm="12" :md="6" :span="6">
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">总请假天数</div>
                    <div class="card-value">{{ statisticsSummary.totalDays || 0 }}</div>
                  </div>
                </el-card>
              </el-col>
              <el-col :xs="12" :sm="12" :md="6" :span="6">
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">请假次数</div>
                    <div class="card-value">{{ statisticsSummary.totalCount || 0 }}</div>
                  </div>
                </el-card>
              </el-col>
              <el-col :xs="12" :sm="12" :md="6" :span="6">
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">通过率</div>
                    <div class="card-value">{{ statisticsSummary.approvalRate || '0%' }}</div>
                  </div>
                </el-card>
              </el-col>
              <el-col :xs="12" :sm="12" :md="6" :span="6">
                <el-card class="summary-card">
                  <div class="card-content">
                    <div class="card-title">最常用类型</div>
                    <div class="card-value">{{ getLeaveTypeLabel(statisticsSummary.mostUsedType) || '-' }}</div>
                  </div>
                </el-card>
              </el-col>
            </el-row>
          </div>

          <div class="oa-table-card">
            <BaseTable :data="statisticsData" :columns="statisticsColumns" :show-pagination="false">
              <template #type="{ row }">
                {{ getLeaveTypeLabel(row.type) }}
              </template>
            </BaseTable>
          </div>

          <div class="chart-container oa-section-card">
            <div class="oa-section-header">
              <h3 class="oa-section-title">图表</h3>
            </div>
            <el-empty v-if="!statisticsData.length" description="暂无数据" />
            <div v-else>
              <div id="leaveStatisticsChart" style="width: 100%; height: 400px"></div>
            </div>
          </div>
        </div>
        </div>
      </el-tab-pane>
    </el-tabs>
    <router-view v-else />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch, nextTick, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../utils/axios.js'
import { initEchartsInstance } from '@/utils/echartsLoader'
import { APP_CONFIG } from '../utils/config.js'
import BaseTable from '@/components/BaseTable.vue'
import OaDateRangePicker from '@/components/OaDateRangePicker.vue'
import { useViewport } from '@/composables/useViewport'
import { formatLeaveStatus, formatLeaveType, getLeaveStatusTagType } from '../utils/format.js'
const { isMobile } = useViewport()
const route = useRoute()
const isChildRoute = computed(() => Boolean(route?.name && route.name !== 'LeaveManagement'))
const activeTab = ref('apply')

const leaveForm = reactive({
  leaveType: '',
  projectId: null,
  startDate: '',
  endDate: '',
  reason: ''
})

const mobileStartDate = ref('')
const mobileEndDate = ref('')
const mobileStartHalf = ref('09:00')
const mobileEndHalf = ref('18:00')

const formatYmd = (date) => {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

const syncLeaveDateTimes = (changedSide) => {
  if (mobileStartDate.value && mobileEndDate.value && mobileEndDate.value < mobileStartDate.value) {
    if (changedSide === 'start') {
      mobileEndDate.value = mobileStartDate.value
    } else {
      mobileStartDate.value = mobileEndDate.value
    }
  }
  leaveForm.startDate = mobileStartDate.value ? `${mobileStartDate.value} ${mobileStartHalf.value}` : ''
  leaveForm.endDate = mobileEndDate.value ? `${mobileEndDate.value} ${mobileEndHalf.value}` : ''
  if (
    leaveForm.startDate &&
    leaveForm.endDate &&
    leaveForm.endDate < leaveForm.startDate
  ) {
    if (changedSide === 'start') {
      mobileEndHalf.value = '18:00'
      leaveForm.endDate = `${mobileEndDate.value} ${mobileEndHalf.value}`
    } else {
      mobileStartHalf.value = '09:00'
      leaveForm.startDate = `${mobileStartDate.value} ${mobileStartHalf.value}`
    }
  }
}

const setMobileHalf = (side, time) => {
  if (side === 'start') {
    mobileStartHalf.value = time
  } else {
    mobileEndHalf.value = time
  }
  syncLeaveDateTimes(side)
}

const applyLeavePreset = (preset) => {
  const today = new Date()
  const tomorrow = new Date(today.getFullYear(), today.getMonth(), today.getDate() + 1)
  const todayStr = formatYmd(today)
  const tomorrowStr = formatYmd(tomorrow)

  if (preset === 'todayFull') {
    mobileStartDate.value = todayStr
    mobileEndDate.value = todayStr
    mobileStartHalf.value = '09:00'
    mobileEndHalf.value = '18:00'
  } else if (preset === 'todayMorning') {
    mobileStartDate.value = todayStr
    mobileEndDate.value = todayStr
    mobileStartHalf.value = '09:00'
    mobileEndHalf.value = '12:00'
  } else if (preset === 'todayAfternoon') {
    mobileStartDate.value = todayStr
    mobileEndDate.value = todayStr
    mobileStartHalf.value = '14:00'
    mobileEndHalf.value = '18:00'
  } else if (preset === 'tomorrowFull') {
    mobileStartDate.value = tomorrowStr
    mobileEndDate.value = tomorrowStr
    mobileStartHalf.value = '09:00'
    mobileEndHalf.value = '18:00'
  }
  syncLeaveDateTimes('start')
}

const estimatedLeaveDays = computed(() => {
  if (!leaveForm.startDate || !leaveForm.endDate) return 0
  const startMatch = String(leaveForm.startDate).match(/^(\d{4}-\d{2}-\d{2})\s+(\d{2}):(\d{2})/)
  const endMatch = String(leaveForm.endDate).match(/^(\d{4}-\d{2}-\d{2})\s+(\d{2}):(\d{2})/)
  if (!startMatch || !endMatch) return 0
  const startDay = new Date(`${startMatch[1]}T00:00:00`)
  const endDay = new Date(`${endMatch[1]}T00:00:00`)
  const diffDays = Math.round((endDay - startDay) / (24 * 3600 * 1000))
  if (diffDays < 0) return 0
  const startHour = Number(startMatch[2])
  const endHour = Number(endMatch[2])
  const startSlot = startHour >= 13 ? 0.5 : 0
  const endSlot = endHour <= 13 ? 0.5 : 1
  const total = diffDays + endSlot - startSlot
  return total > 0 ? Math.round(total * 2) / 2 : 0
})

const isLeaveOverBalance = computed(
  () =>
    Boolean(
      leaveForm.leaveType &&
        currentBalance.value &&
        typeof currentBalance.value.remainingDays === 'number' &&
        estimatedLeaveDays.value > currentBalance.value.remainingDays
    )
)

const leaveTypes = ref([
  { value: 'ANNUAL_LEAVE', label: '年假' },
  { value: 'SICK_LEAVE', label: '病假' },
  { value: 'PERSONAL_LEAVE', label: '事假' },
  { value: 'MARRIAGE_LEAVE', label: '婚假' },
  { value: 'MATERNITY_LEAVE', label: '产假' },
  { value: 'PATERNITY_LEAVE', label: '陪产假' },
  { value: 'BEREAVEMENT_LEAVE', label: '丧假' },
  { value: 'OTHER', label: '其他' }
])

const myApplicationsList = ref([])
const projectList = ref([])
const statisticsData = ref([])
const statisticsSummary = ref({})
const statisticsDateRange = ref([])
const leaveFormRef = ref()
const leaveBalances = ref([])
const currentBalance = ref(null)
let chartInstance = null

const applicationColumns = [
  { prop: 'leaveType', label: '请假类型', width: 120, slot: 'leaveType' },
  { prop: 'projectName', label: '关联项目', width: 160, slot: 'projectName' },
  { prop: 'startDate', label: '开始时间', width: 180 },
  { prop: 'endDate', label: '结束时间', width: 180 },
  { prop: 'reason', label: '原因' },
  { prop: 'status', label: '状态', width: 120, slot: 'status' },
  { prop: 'createTime', label: '申请时间', width: 180 }
]

const statisticsColumns = [
  { prop: 'type', label: '请假类型', slot: 'type' },
  { prop: 'totalDays', label: '总天数' },
  { prop: 'totalCount', label: '请假次数' },
  { prop: 'percentage', label: '占比' }
]

// 表单验证规则
const leaveFormRules = {
  leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }],
  startDate: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  reason: [{ required: true, message: '请输入请假原因', trigger: 'blur' }]
}

const fetchMyApplicationsList = async () => {
  try {
    const response = await api.get('/api/leave/my-applications')
    const data = response.data?.content || response.data?.data || response.data
    myApplicationsList.value = Array.isArray(data) ? data : []
  } catch (error) {
    ElMessage.error('获取我的申请列表失败: ' + error.message)
  }
}

const fetchStatisticsData = async () => {
  if (!statisticsDateRange.value || statisticsDateRange.value.length !== 2) {
    return
  }

  try {
    const response = await api.get('/api/leave/statistics', {
      params: {
        startDate: statisticsDateRange.value[0],
        endDate: statisticsDateRange.value[1]
      }
    })
    statisticsData.value = response.data.details || []
    statisticsSummary.value = response.data.summary || {}
    
    // Only render chart if the tab is active
    if (activeTab.value === 'statistics') {
      nextTick(() => {
        renderChart()
      })
    }
  } catch (error) {
    ElMessage.error('获取统计数据失败: ' + error.message)
  }
}

const renderChart = async () => {
  const chartDom = document.getElementById('leaveStatisticsChart')
  if (!chartDom) return

  if (chartInstance) {
    chartInstance.dispose()
    chartInstance = null
  }

  chartInstance = await initEchartsInstance(chartDom)
  if (!chartInstance || !chartDom.isConnected) return
  const option = {
    tooltip: {
      trigger: 'item'
    },
    legend: {
      orient: 'vertical',
      left: 'left'
    },
    series: [
      {
        name: '请假分布',
        type: 'pie',
        radius: '50%',
        data: statisticsData.value.map((item) => ({
          value: item.totalDays,
          name: getLeaveTypeLabel(item.type)
        })),
        emphasis: {
          itemStyle: {
            shadowBlur: 10,
            shadowOffsetX: 0,
            shadowColor: 'rgba(0, 0, 0, 0.5)'
          }
        }
      }
    ]
  }

  chartInstance.setOption(option)
}

const submitLeave = async () => {
  if (!leaveFormRef.value) return

  try {
    await leaveFormRef.value.validate()
  } catch {
    return
  }

  try {
    await api.post('/api/leave/apply', leaveForm)
    ElMessage.success('请假申请提交成功')
    // 重置表单
    Object.assign(leaveForm, {
      leaveType: '',
      projectId: null,
      startDate: '',
      endDate: '',
      reason: ''
    })
    mobileStartDate.value = ''
    mobileEndDate.value = ''
    mobileStartHalf.value = '09:00'
    mobileEndHalf.value = '18:00'
    fetchMyApplicationsList()
  } catch (error) {
    console.error('请假申请错误:', error)
    console.error('响应数据:', error.response?.data)
    const errorMsg = error.response?.data?.error || error.response?.data?.message || error.message
    ElMessage.error('提交失败: ' + errorMsg)
  }
}

const getStatusTagType = (status) => {
  return getLeaveStatusTagType(status)
}

// 将英文请假类型转换为中文显示
const getLeaveTypeLabel = (value) => formatLeaveType(value)

// 获取请假余额
const fetchLeaveBalances = async () => {
  try {
    const response = await api.get('/api/leave/balance/simple', { params: { year: new Date().getFullYear() } })
    const data = response.data?.data || response.data
    leaveBalances.value = Array.isArray(data) ? data : []
  } catch (error) {
    console.error('获取请假余额失败:', error)
    leaveBalances.value = [] // 失败时设为空数组
  }
}

// 获取指定类型的余额
const getLeaveBalance = (leaveType) => {
  // 防御性检查：确保 leaveBalances.value 是数组
  if (!Array.isArray(leaveBalances.value)) {
    return 0
  }
  const balance = leaveBalances.value.find((b) => b.leaveType === leaveType)
  return balance ? balance.remainingDays : 0
}

// 当请假类型改变时
const onLeaveTypeChange = () => {
  if (leaveForm.leaveType) {
    currentBalance.value = leaveBalances.value.find((b) => b.leaveType === leaveForm.leaveType)
  } else {
    currentBalance.value = null
  }
}

// 获取当前选择的请假类型标签
const getCurrentLeaveTypeLabel = () => {
  return getLeaveTypeLabel(leaveForm.leaveType)
}

const fetchProjects = async () => {
  try {
    const response = await api.get('/api/projects')
    const data = response.data?.content || response.data?.data || response.data
    projectList.value = Array.isArray(data) ? data : []
  } catch {
    projectList.value = []
  }
}

onMounted(async () => {
  fetchMyApplicationsList()
  fetchLeaveBalances()
  fetchProjects()

  // 从全局配置获取默认日期范围
  statisticsDateRange.value = APP_CONFIG.DEFAULT_DATE_RANGE.getRange()
  fetchStatisticsData()
  
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  if (chartInstance) {
    chartInstance.dispose()
  }
})

const handleResize = () => {
  if (chartInstance) {
    chartInstance.resize()
  }
}

// 监听 tab 切换，当切换到对应 tab 时刷新数据或重新渲染图表
watch(activeTab, (newVal) => {
  if (newVal === 'statistics') {
    nextTick(() => {
      renderChart()
    })
  } else if (newVal === 'myApplications') {
    fetchMyApplicationsList()
  } else if (newVal === 'balance') {
    fetchLeaveBalances()
  }
})

watch(isChildRoute, (inChild, wasInChild) => {
  if (wasInChild && !inChild) {
    fetchMyApplicationsList()
    fetchLeaveBalances()
  }
})
</script>

<style scoped>
.leave-management-container {
  padding: 0;
}

.tab-content {
  /* padding: 20px; Removed to avoid double padding with global styles */
}

.form-section {
  margin-bottom: 24px;
}

.balance-container {
  padding: 0;
}

.balance-card {
  margin-bottom: 20px;
  height: 200px;
}

.balance-info {
  padding: 10px 0;
}

.balance-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}

.balance-item .label {
  color: #666;
  font-size: 14px;
}

.balance-item .value {
  font-weight: bold;
  font-size: 14px;
}

.balance-item .value.used {
  color: #e6a23c;
}

.balance-item .value.remaining {
  color: #67c23a;
}

.balance-item .value.remaining.low {
  color: #f56c6c;
}

.apply-form {
  max-width: 700px;
  margin: 0 auto;
}

.summary-card {
  text-align: center;
}

@media (max-width: 768px) {
  .apply-form {
    max-width: none;
  }

  .apply-form :deep(.el-form-item) {
    display: block;
  }

  .apply-form :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    margin-bottom: 6px;
    line-height: var(--oa-line-height-base);
    text-align: left;
  }

  .apply-form :deep(.el-form-item__content) {
    display: block;
    margin-left: 0 !important;
  }

  .apply-form :deep(.el-select),
  .apply-form :deep(.el-date-editor),
  .apply-form :deep(.el-button) {
    width: 100%;
  }

  .balance-container :deep(.el-col),
  .summary-cards :deep(.el-col) {
    margin-bottom: 12px;
  }

  .balance-card {
    height: auto;
    min-height: 176px;
    margin-bottom: 0;
  }

  .statistics-container > .oa-filter-card {
    display: flex;
    flex-direction: column;
    gap: var(--oa-spacing-sm);
  }

  .statistics-container > .oa-filter-card :deep(.el-date-editor),
  .statistics-container > .oa-filter-card :deep(.el-button) {
    width: 100%;
    margin-left: 0 !important;
  }

  .mobile-leave-presets {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .mobile-leave-presets button {
    min-height: 40px;
    padding: 6px 10px;
    border: 1px solid var(--oa-border-base);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-secondary);
    color: var(--oa-text-regular);
    font-size: var(--oa-font-size-sm);
    cursor: pointer;
  }

  .mobile-leave-presets button:active {
    background: var(--oa-primary-light-9);
    border-color: var(--oa-primary-color);
    color: var(--oa-primary-color);
  }

  .mobile-leave-datetime {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .mobile-half-day-group {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .mobile-half-day-group button {
    min-height: 44px;
    border: 1px solid var(--oa-border-base);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-white);
    color: var(--oa-text-regular);
    font-size: var(--oa-font-size-sm);
    cursor: pointer;
  }

  .mobile-half-day-group button.is-active {
    background: var(--oa-primary-light-9);
    border-color: var(--oa-primary-color);
    color: var(--oa-primary-color);
    font-weight: var(--oa-font-weight-medium);
  }
}

.leave-estimate-hint {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.leave-estimate-warning {
  font-size: var(--oa-font-size-sm);
  color: var(--oa-danger-color);
}
</style>
