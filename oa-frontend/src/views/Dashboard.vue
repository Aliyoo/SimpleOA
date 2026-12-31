<template>
  <div class="dashboard-container oa-page-container">
    <div class="oa-page-content dashboard-inner">
      <!-- 顶部工作台标题与视图控制 -->
      <header class="dashboard-header oa-page-toolbar">
        <div class="header-main">
          <div class="welcome-title">{{ greeting }}，{{ displayUserName }}</div>
          <div class="welcome-meta">
            <span>{{ todayLabel }}</span>
            <span v-if="roleLabel" class="meta-chip">{{ roleLabel }}</span>
            <span v-if="currentUser.department" class="meta-text">{{ currentUser.department }}</span>
            <span v-if="lastRefreshedAt" class="meta-text">更新于 {{ lastRefreshedAt }}</span>
          </div>
        </div>
        <div class="header-actions">
          <div v-if="canSwitchScope" class="scope-switch" role="tablist" aria-label="统计视角切换">
            <button
              type="button"
              role="tab"
              :aria-selected="chartScope === 'personal'"
              class="scope-switch__btn"
              :class="{ 'is-active': chartScope === 'personal' }"
              @click="changeScope('personal')"
            >
              个人视图
            </button>
            <button
              type="button"
              role="tab"
              :aria-selected="chartScope === 'team'"
              class="scope-switch__btn"
              :class="{ 'is-active': chartScope === 'team' }"
              @click="changeScope('team')"
            >
              团队视图
            </button>
          </div>
          <el-button class="refresh-btn" :loading="refreshing" @click="refreshAll">
            <el-icon v-if="!refreshing"><Refresh /></el-icon>
            <span>刷新</span>
          </el-button>
        </div>
      </header>

      <!-- 接口异常提示 -->
      <el-alert
        v-if="loadError"
        class="dashboard-alert"
        type="warning"
        show-icon
        :closable="false"
        :title="loadError"
      >
        <template #default>
          <el-button type="primary" link size="small" @click="refreshAll">重新加载</el-button>
        </template>
      </el-alert>

      <!-- 快捷操作入口 -->
      <section class="quick-actions" aria-label="快捷操作">
        <div class="action-buttons">
          <button
            v-for="action in quickActions"
            :key="action.key"
            type="button"
            class="action-tile"
            :class="`action-tile--${action.tone}`"
            @click="router.push(action.route)"
          >
            <span class="action-tile__icon">
              <el-icon><component :is="actionIcons[action.icon]" /></el-icon>
            </span>
            <span class="action-tile__label">{{ action.label }}</span>
            <span v-if="action.badge" class="action-tile__badge">{{ action.badge > 99 ? '99+' : action.badge }}</span>
          </button>
        </div>
      </section>

      <!-- 核心 KPI 指标卡 -->
      <section class="stat-cards" aria-label="核心指标">
        <el-row :gutter="16">
          <el-col :xs="12" :sm="12" :md="6" :span="6">
            <el-card
              shadow="hover"
              class="stat-card stat-card--clickable"
              role="button"
              tabindex="0"
              @click="router.push(primaryPendingCard.route)"
              @keydown.enter="router.push(primaryPendingCard.route)"
            >
              <div class="stat-icon" :class="`stat-icon--${primaryPendingCard.tone}`">
                <el-icon><DocumentChecked /></el-icon>
              </div>
              <div class="stat-content">
                <div class="stat-title">{{ primaryPendingCard.title }}</div>
                <div class="stat-value tabular-nums">
                  <span v-if="statsLoading" class="stat-skeleton" />
                  <template v-else>{{ primaryPendingCard.value }}</template>
                </div>
                <div class="stat-trend" :class="primaryPendingCard.subTone">{{ primaryPendingCard.sub }}</div>
              </div>
            </el-card>
          </el-col>

          <el-col :xs="12" :sm="12" :md="6" :span="6">
            <el-card
              shadow="hover"
              class="stat-card stat-card--clickable"
              role="button"
              tabindex="0"
              @click="router.push('/time-management')"
              @keydown.enter="router.push('/time-management')"
            >
              <div class="stat-icon stat-icon--primary">
                <el-icon><Clock /></el-icon>
              </div>
              <div class="stat-content">
                <div class="stat-title">{{ chartScope === 'team' ? '本月团队工时' : '本月个人工时' }}</div>
                <div class="stat-value tabular-nums">
                  <span v-if="statsLoading" class="stat-skeleton" />
                  <template v-else>{{ displayedMonthHours }}<span class="stat-unit">h</span></template>
                </div>
                <div class="stat-trend">
                  <template v-if="chartScope === 'team'">个人 {{ stats.monthWorkHours }}h</template>
                  <template v-else>目标 {{ monthTargetHours }}h · {{ monthProgressPercent }}%</template>
                </div>
              </div>
            </el-card>
          </el-col>

          <el-col :xs="12" :sm="12" :md="6" :span="6">
            <el-card
              shadow="hover"
              class="stat-card stat-card--clickable"
              role="button"
              tabindex="0"
              @click="router.push('/projects')"
              @keydown.enter="router.push('/projects')"
            >
              <div class="stat-icon stat-icon--info">
                <el-icon><FolderOpened /></el-icon>
              </div>
              <div class="stat-content">
                <div class="stat-title">{{ projectCardTitle }}</div>
                <div class="stat-value tabular-nums">
                  <span v-if="statsLoading" class="stat-skeleton" />
                  <template v-else>{{ projectCardTotal }}</template>
                </div>
                <div class="stat-trend">进行中 {{ projectCardActive }} 个</div>
              </div>
            </el-card>
          </el-col>

          <el-col :xs="12" :sm="12" :md="6" :span="6">
            <el-card
              v-if="canViewBudget"
              shadow="hover"
              class="stat-card stat-card--clickable"
              role="button"
              tabindex="0"
              @click="router.push('/budget-management')"
              @keydown.enter="router.push('/budget-management')"
            >
              <div class="stat-icon" :class="`stat-icon--${budgetMeta.type}`">
                <el-icon><Money /></el-icon>
              </div>
              <div class="stat-content">
                <div class="stat-title">预算执行率</div>
                <div class="stat-value tabular-nums">
                  <span v-if="statsLoading" class="stat-skeleton" />
                  <template v-else>{{ stats.budgetUtilization }}<span class="stat-unit">%</span></template>
                </div>
                <div class="stat-trend" :class="{ 'is-danger': stats.unresolvedBudgetAlertCount > 0 }">
                  <template v-if="stats.unresolvedBudgetAlertCount > 0">
                    {{ stats.unresolvedBudgetAlertCount }} 条预警未处理
                  </template>
                  <template v-else>总预算 {{ formatCurrencyCompact(stats.totalBudget) }}</template>
                </div>
              </div>
            </el-card>

            <el-card
              v-else
              shadow="hover"
              class="stat-card stat-card--clickable"
              role="button"
              tabindex="0"
              @click="router.push(employeeFourthCard.route)"
              @keydown.enter="router.push(employeeFourthCard.route)"
            >
              <div class="stat-icon stat-icon--success">
                <el-icon><Calendar /></el-icon>
              </div>
              <div class="stat-content">
                <div class="stat-title">{{ employeeFourthCard.title }}</div>
                <div class="stat-value tabular-nums">
                  <span v-if="statsLoading" class="stat-skeleton" />
                  <template v-else>
                    {{ employeeFourthCard.value }}<span v-if="employeeFourthCard.unit" class="stat-unit">{{ employeeFourthCard.unit }}</span>
                  </template>
                </div>
                <div class="stat-trend">{{ employeeFourthCard.sub }}</div>
              </div>
            </el-card>
          </el-col>
        </el-row>
      </section>

      <!-- 个人工时进度 -->
      <section class="worktime-section" aria-label="工时进度">
        <el-row :gutter="16">
          <el-col :xs="12" :sm="12" :md="8" :span="8">
            <el-card shadow="hover" class="worktime-card">
              <div class="worktime-card__top">
                <span class="worktime-label">今日工时</span>
                <el-tag :type="todayStatus.type" size="small" effect="light">{{ todayStatus.label }}</el-tag>
              </div>
              <div class="worktime-row">
                <span class="worktime-value tabular-nums">{{ stats.todayWorkHours }}h</span>
                <el-button
                  v-if="Number(stats.todayWorkHours) === 0"
                  type="primary"
                  link
                  size="small"
                  @click="router.push('/time-management')"
                >
                  去填报
                </el-button>
                <span v-else class="worktime-hint">目标 8h</span>
              </div>
              <el-progress
                :percentage="todayProgressPercent"
                :stroke-width="6"
                :show-text="false"
                :status="todayProgressPercent >= 100 ? 'success' : undefined"
              />
            </el-card>
          </el-col>

          <el-col :xs="12" :sm="12" :md="8" :span="8">
            <el-card shadow="hover" class="worktime-card">
              <div class="worktime-card__top">
                <span class="worktime-label">本周工时</span>
                <span class="worktime-hint">日均 {{ weekAverageHours }}h</span>
              </div>
              <div class="worktime-row">
                <span class="worktime-value tabular-nums">{{ stats.weekWorkHours }}h</span>
                <span class="worktime-hint">目标 40h</span>
              </div>
              <el-progress
                :percentage="weekProgressPercent"
                :stroke-width="6"
                :show-text="false"
                :status="weekProgressPercent >= 100 ? 'success' : undefined"
              />
            </el-card>
          </el-col>

          <el-col class="month-worktime-column" :xs="24" :sm="24" :md="8" :span="8">
            <el-card shadow="hover" class="worktime-card">
              <div class="worktime-card__top">
                <span class="worktime-label">本月个人工时</span>
                <span class="worktime-hint">{{ monthWorkdayLabel }}</span>
              </div>
              <div class="worktime-row">
                <span class="worktime-value tabular-nums">{{ stats.monthWorkHours }}h</span>
                <span class="worktime-hint">目标 {{ monthTargetHours }}h ({{ monthProgressPercent }}%)</span>
              </div>
              <el-progress
                :percentage="monthProgressPercent"
                :stroke-width="6"
                :show-text="false"
                :status="monthProgressPercent >= 100 ? 'success' : undefined"
              />
            </el-card>
          </el-col>
        </el-row>
      </section>

      <!-- 待我审批 & 我的近期申请 -->
      <section class="workbench-section" aria-label="个人工作台">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="24" :md="12" :span="12" class="workbench-column">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>待我审批</span>
                    <el-tag v-if="stats.pendingApprovalCount > 0" type="danger" size="small" effect="light">
                      {{ stats.pendingApprovalCount }}
                    </el-tag>
                  </div>
                  <el-button text type="primary" size="small" @click="router.push('/approvals')">全部审批</el-button>
                </div>
              </template>
              <div v-if="workbenchLoading" class="panel-skeleton">
                <el-skeleton :rows="3" animated />
              </div>
              <div v-else-if="workbench.pendingApprovals.length === 0" class="panel-empty">
                <el-empty description="当前没有待审批事项" :image-size="60" />
              </div>
              <ul v-else class="feed-list">
                <li
                  v-for="item in workbench.pendingApprovals"
                  :key="`${item.requestType}-${item.id}`"
                  class="feed-item"
                  role="button"
                  tabindex="0"
                  @click="router.push('/approvals')"
                  @keydown.enter="router.push('/approvals')"
                >
                  <div class="feed-item__main">
                    <div class="feed-item__title-row">
                      <el-tag size="small" effect="plain" class="feed-type-tag">{{ item.typeLabel }}</el-tag>
                      <span class="feed-item__title">{{ item.title }}</span>
                    </div>
                    <div class="feed-item__meta">
                      <span>{{ item.applicantName }}</span>
                      <span v-if="item.summary">· {{ item.summary }}</span>
                    </div>
                  </div>
                  <div class="feed-item__side">
                    <span class="feed-item__time">{{ formatRelativeTime(item.createTime) }}</span>
                    <el-icon class="feed-item__arrow"><ArrowRight /></el-icon>
                  </div>
                </li>
              </ul>
            </el-card>
          </el-col>

          <el-col :xs="24" :sm="24" :md="12" :span="12" class="workbench-column">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>我的近期申请</span>
                    <el-tag v-if="stats.myPendingRequestCount > 0" type="warning" size="small" effect="light">
                      {{ stats.myPendingRequestCount }} 进行中
                    </el-tag>
                  </div>
                  <el-button text type="primary" size="small" @click="router.push('/leave-management')">
                    请假记录
                  </el-button>
                </div>
              </template>
              <div v-if="workbenchLoading" class="panel-skeleton">
                <el-skeleton :rows="3" animated />
              </div>
              <div v-else-if="workbench.myRecentRequests.length === 0" class="panel-empty">
                <el-empty description="暂无近期申请记录" :image-size="60" />
              </div>
              <ul v-else class="feed-list">
                <li
                  v-for="item in workbench.myRecentRequests"
                  :key="`${item.category}-${item.id}`"
                  class="feed-item"
                  role="button"
                  tabindex="0"
                  @click="router.push(item.route || '/dashboard')"
                  @keydown.enter="router.push(item.route || '/dashboard')"
                >
                  <div class="feed-item__main">
                    <div class="feed-item__title-row">
                      <el-tag size="small" effect="plain" class="feed-type-tag">{{ item.categoryLabel }}</el-tag>
                      <span class="feed-item__title">{{ item.title }}</span>
                    </div>
                    <div class="feed-item__meta">
                      <span v-if="item.summary" class="tabular-nums">{{ item.summary }}</span>
                      <span>· {{ formatRelativeTime(item.createTime) }}</span>
                    </div>
                  </div>
                  <div class="feed-item__side">
                    <el-tag :type="item.statusTone || 'info'" size="small" effect="light">
                      {{ item.statusLabel }}
                    </el-tag>
                  </div>
                </li>
              </ul>

              <div v-if="workbench.leaveBalances.length > 0" class="leave-balance-strip">
                <span class="leave-balance-strip__label">本年假期余额</span>
                <div class="leave-balance-strip__items">
                  <span
                    v-for="balance in workbench.leaveBalances.slice(0, 4)"
                    :key="balance.leaveType"
                    class="balance-pill tabular-nums"
                  >
                    {{ balance.label }} {{ balance.remainingDays }}天
                  </span>
                </div>
              </div>
            </el-card>
          </el-col>
        </el-row>
      </section>

      <!-- 图表分析区域 -->
      <section class="charts-section" aria-label="趋势与分布">
        <el-row :gutter="16">
          <el-col class="dashboard-chart-column" :xs="24" :sm="24" :md="12" :span="12">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>{{ chartScope === 'team' ? '团队工时趋势' : '个人工时趋势' }}</span>
                    <span v-if="worktimeTrendSummary.totalHours > 0" class="card-subtitle tabular-nums">
                      共 {{ worktimeTrendSummary.totalHours }}h
                    </span>
                  </div>
                  <el-button-group size="small">
                    <el-button :type="trendPeriod === 7 ? 'primary' : ''" @click="changeTrendPeriod(7)">7天</el-button>
                    <el-button :type="trendPeriod === 30 ? 'primary' : ''" @click="changeTrendPeriod(30)">
                      30天
                    </el-button>
                  </el-button-group>
                </div>
              </template>
              <div class="chart-stage">
                <div
                  v-show="worktimeTrends.length > 0 && hasWorktimeTrendData"
                  ref="worktimeChartRef"
                  class="chart-canvas"
                ></div>
                <div v-if="!worktimeLoading && !hasWorktimeTrendData" class="chart-empty">
                  <el-empty description="所选时间段暂无工时记录" :image-size="60" />
                </div>
              </div>
            </el-card>
          </el-col>

          <el-col class="dashboard-chart-column" :xs="24" :sm="24" :md="12" :span="12">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>{{ chartScope === 'team' ? '团队项目工时' : '我的项目工时' }}</span>
                    <span class="card-subtitle">近30天</span>
                  </div>
                  <el-button size="small" text @click="fetchProjectStats">
                    <el-icon><Refresh /></el-icon>
                    刷新
                  </el-button>
                </div>
              </template>
              <div class="chart-stage">
                <div v-show="projectStats.length > 0" ref="projectChartRef" class="chart-canvas"></div>
                <div v-if="!projectLoading && projectStats.length === 0" class="chart-empty">
                  <el-empty description="近30天暂无项目工时分布" :image-size="60" />
                </div>
              </div>
            </el-card>
          </el-col>
        </el-row>
      </section>

      <!-- 底部审批分布与财务/任务概览 -->
      <section class="bottom-section" aria-label="审批与业务概览">
        <el-row :gutter="16">
          <el-col class="dashboard-bottom-column" :xs="24" :sm="24" :md="12" :span="12">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>{{ chartScope === 'team' ? '全员待审分布' : '待我审批分布' }}</span>
                  </div>
                  <el-button text type="primary" size="small" @click="router.push('/approvals')">查看详情</el-button>
                </div>
              </template>
              <div class="chart-stage chart-stage--compact">
                <div v-show="approvalStats.length > 0" ref="approvalChartRef" class="chart-canvas"></div>
                <div v-if="!approvalLoading && approvalStats.length === 0" class="chart-empty">
                  <el-empty description="当前没有待审批单据" :image-size="60" />
                </div>
              </div>
            </el-card>
          </el-col>

          <el-col v-if="canViewBudget" class="dashboard-bottom-column" :xs="24" :sm="24" :md="12" :span="12">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>财务与预算概览</span>
                    <el-tag :type="budgetMeta.type" size="small" effect="light">{{ budgetMeta.label }}</el-tag>
                  </div>
                  <el-button text type="primary" size="small" @click="router.push('/budget-management')">
                    预算明细
                  </el-button>
                </div>
              </template>
              <div class="financial-overview">
                <div class="financial-progress">
                  <div class="financial-progress__head">
                    <span>预算执行进度</span>
                    <span class="tabular-nums font-medium">{{ stats.budgetUtilization }}%</span>
                  </div>
                  <el-progress
                    :percentage="computeProgressPercent(stats.totalExpenses, stats.totalBudget)"
                    :color="budgetMeta.color"
                    :stroke-width="8"
                    :show-text="false"
                  />
                </div>

                <div class="financial-grid">
                  <div class="financial-metric">
                    <span class="financial-label">总预算</span>
                    <span class="financial-value tabular-nums">{{ formatCurrency(stats.totalBudget) }}</span>
                  </div>
                  <div class="financial-metric">
                    <span class="financial-label">已支出</span>
                    <span class="financial-value expense tabular-nums">{{ formatCurrency(stats.totalExpenses) }}</span>
                  </div>
                  <div class="financial-metric">
                    <span class="financial-label">剩余预算</span>
                    <span class="financial-value remaining tabular-nums">{{
                      formatCurrency(remainingBudget)
                    }}</span>
                  </div>
                  <div class="financial-metric">
                    <span class="financial-label">本月报销（{{ stats.monthReimbursementCount }} 笔）</span>
                    <span class="financial-value tabular-nums">{{
                      formatCurrency(stats.monthReimbursementAmount)
                    }}</span>
                  </div>
                </div>
              </div>
            </el-card>
          </el-col>

          <el-col v-else class="dashboard-bottom-column" :xs="24" :sm="24" :md="12" :span="12">
            <el-card shadow="hover" class="panel-card">
              <template #header>
                <div class="card-header">
                  <div class="card-header__title">
                    <span>我的待办任务</span>
                    <el-tag v-if="stats.pendingTaskCount > 0" type="primary" size="small" effect="light">
                      {{ stats.pendingTaskCount }}
                    </el-tag>
                  </div>
                  <el-button text type="primary" size="small" @click="router.push('/tasks')">全部任务</el-button>
                </div>
              </template>
              <div v-if="workbenchLoading" class="panel-skeleton">
                <el-skeleton :rows="3" animated />
              </div>
              <div v-else-if="workbench.myPendingTasks.length === 0" class="panel-empty">
                <el-empty description="暂无未完成任务" :image-size="60" />
              </div>
              <ul v-else class="feed-list">
                <li
                  v-for="task in workbench.myPendingTasks"
                  :key="task.id"
                  class="feed-item"
                  role="button"
                  tabindex="0"
                  @click="router.push('/tasks')"
                  @keydown.enter="router.push('/tasks')"
                >
                  <div class="feed-item__main">
                    <div class="feed-item__title-row">
                      <span class="feed-item__title">{{ task.name }}</span>
                    </div>
                    <div class="feed-item__meta">
                      <span v-if="task.projectName">{{ task.projectName }}</span>
                      <span v-if="task.dueDate">· 截止 {{ task.dueDate }}</span>
                    </div>
                  </div>
                  <div class="feed-item__side">
                    <el-tag :type="taskPriorityTone(task.priority)" size="small" effect="light">
                      {{ taskPriorityLabel(task.priority) }}
                    </el-tag>
                  </div>
                </li>
              </ul>
            </el-card>
          </el-col>
        </el-row>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { useTheme } from '@/composables/useTheme'
import { useViewport } from '@/composables/useViewport'
import api from '../utils/axios.js'
import { initEchartsInstance } from '@/utils/echartsLoader'
import {
  getTimeGreeting,
  formatDashboardDate,
  formatCurrency,
  formatCurrencyCompact,
  formatRelativeTime,
  computeProgressPercent,
  getWorktimeStatusMeta,
  getBudgetStatusMeta,
  buildDashboardQuickActions
} from '@/utils/dashboardFormat'
import {
  FolderOpened,
  DocumentChecked,
  Money,
  Clock,
  Calendar,
  Timer,
  DocumentAdd,
  CreditCard,
  Briefcase,
  Position,
  Refresh,
  ArrowRight
} from '@element-plus/icons-vue'

const actionIcons = {
  Timer,
  DocumentAdd,
  CreditCard,
  Position,
  DocumentChecked,
  Briefcase
}

const CHART_PALETTE = ['#409EFF', '#36CFC9', '#67C23A', '#E6A23C', '#9254DE', '#F56C6C', '#909399']

const userStore = useUserStore()
const router = useRouter()
const currentUser = computed(() => userStore.user || {})
const { isDarkMode, getThemeInfo } = useTheme()
const { isMobile } = useViewport()

const stats = ref({
  userCount: 0,
  activeUserCount: 0,
  projectCount: 0,
  activeProjectCount: 0,
  myProjectCount: 0,
  myActiveProjectCount: 0,
  pendingApprovalCount: 0,
  todayApprovalCount: 0,
  myPendingRequestCount: 0,
  myPendingLeaveCount: 0,
  myPendingReimbursementCount: 0,
  myPendingTripCount: 0,
  budgetUtilization: 0,
  totalBudget: 0,
  totalExpenses: 0,
  unresolvedBudgetAlertCount: 0,
  todayWorkHours: 0,
  weekWorkHours: 0,
  monthWorkHours: 0,
  monthWorkdayCount: 22,
  monthTargetHours: 176,
  teamTodayWorkHours: 0,
  teamMonthWorkHours: 0,
  monthLeaveCount: 0,
  monthReimbursementCount: 0,
  monthReimbursementAmount: 0,
  myTaskCount: 0,
  pendingTaskCount: 0,
  annualLeaveRemaining: null,
  annualLeaveUsed: null,
  canViewTeamStats: false,
  canViewBudget: false,
  roleScope: 'EMPLOYEE'
})

const workbench = ref({
  pendingApprovals: [],
  myRecentRequests: [],
  leaveBalances: [],
  myPendingTasks: []
})

const trendPeriod = ref(30)
const chartScope = ref('personal')
const worktimeTrends = ref([])
const worktimeTrendSummary = ref({ totalHours: 0, avgHours: 0 })
const projectStats = ref([])
const projectTotalHours = ref(0)
const approvalStats = ref([])

const statsLoading = ref(false)
const workbenchLoading = ref(false)
const worktimeLoading = ref(false)
const projectLoading = ref(false)
const approvalLoading = ref(false)
const refreshing = ref(false)
const loadError = ref('')
const lastRefreshedAt = ref('')

const worktimeChartRef = ref(null)
const projectChartRef = ref(null)
const approvalChartRef = ref(null)
const chartInstances = {
  worktime: null,
  project: null,
  approval: null
}
let resizeObserver = null
let resizeFrame = null

const displayUserName = computed(() => currentUser.value.realName || currentUser.value.username || '同事')
const greeting = computed(() => getTimeGreeting())
const todayLabel = computed(() => formatDashboardDate())

const canViewBudget = computed(() => Boolean(stats.value.canViewBudget || userStore.canViewBudget))
const canSwitchScope = computed(() => stats.value.canViewTeamStats === true)

const roleLabel = computed(() => {
  switch (stats.value.roleScope) {
    case 'ADMIN':
      return '管理员'
    case 'FINANCE':
      return '财务'
    case 'MANAGER':
      return '项目经理'
    default:
      return ''
  }
})

const quickActions = computed(() =>
  buildDashboardQuickActions({
    canViewBudget: canViewBudget.value,
    isAdmin: userStore.isAdmin,
    pendingApprovalCount: stats.value.pendingApprovalCount
  })
)

const monthTargetHours = computed(() => Number(stats.value.monthTargetHours) || 176)
const monthWorkdayLabel = computed(() => `${Number(stats.value.monthWorkdayCount) || 22} 个工作日`)
const displayedMonthHours = computed(() =>
  chartScope.value === 'team' ? stats.value.teamMonthWorkHours : stats.value.monthWorkHours
)

const todayProgressPercent = computed(() => computeProgressPercent(stats.value.todayWorkHours, 8))
const weekProgressPercent = computed(() => computeProgressPercent(stats.value.weekWorkHours, 40))
const monthProgressPercent = computed(() => computeProgressPercent(stats.value.monthWorkHours, monthTargetHours.value))
const weekAverageHours = computed(() => ((Number(stats.value.weekWorkHours) || 0) / 5).toFixed(1))
const todayStatus = computed(() => getWorktimeStatusMeta(stats.value.todayWorkHours, 8))

const budgetMeta = computed(() => getBudgetStatusMeta(stats.value.budgetUtilization))
const remainingBudget = computed(() => (Number(stats.value.totalBudget) || 0) - (Number(stats.value.totalExpenses) || 0))

const primaryPendingCard = computed(() => {
  const pendingApproval = Number(stats.value.pendingApprovalCount) || 0
  if (pendingApproval > 0 || canSwitchScope.value) {
    return {
      title: '待我审批',
      value: pendingApproval,
      sub: `今日新增 ${stats.value.todayApprovalCount || 0} 件`,
      tone: pendingApproval > 0 ? 'danger' : 'info',
      subTone: pendingApproval > 0 ? 'is-danger' : '',
      route: '/approvals'
    }
  }
  const myPending = Number(stats.value.myPendingRequestCount) || 0
  return {
    title: '我的申请中',
    value: myPending,
    sub: `请假${stats.value.myPendingLeaveCount || 0} · 报销${stats.value.myPendingReimbursementCount || 0} · 出差${stats.value.myPendingTripCount || 0}`,
    tone: myPending > 0 ? 'warning' : 'info',
    subTone: '',
    route: '/leave-management'
  }
})

const projectCardTitle = computed(() => {
  if (chartScope.value === 'team' || stats.value.roleScope === 'ADMIN' || stats.value.roleScope === 'FINANCE') {
    return '项目总数'
  }
  if (stats.value.roleScope === 'MANAGER') return '管辖项目'
  return '参与项目'
})

const projectCardTotal = computed(() => {
  if (chartScope.value === 'team' || stats.value.roleScope === 'ADMIN' || stats.value.roleScope === 'FINANCE') {
    return stats.value.projectCount
  }
  return stats.value.myProjectCount ?? stats.value.projectCount
})

const projectCardActive = computed(() => {
  if (chartScope.value === 'team' || stats.value.roleScope === 'ADMIN' || stats.value.roleScope === 'FINANCE') {
    return stats.value.activeProjectCount
  }
  return stats.value.myActiveProjectCount ?? stats.value.activeProjectCount
})

const employeeFourthCard = computed(() => {
  if (stats.value.annualLeaveRemaining !== null && stats.value.annualLeaveRemaining !== undefined) {
    return {
      title: '剩余年假',
      value: stats.value.annualLeaveRemaining,
      unit: '天',
      sub: `今年已休 ${stats.value.annualLeaveUsed || 0} 天`,
      route: '/leave-management'
    }
  }
  return {
    title: '我的待办任务',
    value: stats.value.pendingTaskCount || 0,
    unit: '',
    sub: `累计分配 ${stats.value.myTaskCount || 0} 项`,
    route: '/tasks'
  }
})

const hasWorktimeTrendData = computed(() => worktimeTrends.value.some((item) => Number(item.hours) > 0))

const taskPriorityLabel = (priority) => {
  if (priority === 'HIGH') return '高'
  if (priority === 'MEDIUM') return '中'
  if (priority === 'LOW') return '低'
  return '常规'
}

const taskPriorityTone = (priority) => {
  if (priority === 'HIGH') return 'danger'
  if (priority === 'MEDIUM') return 'warning'
  return 'info'
}

const stampRefreshed = () => {
  const now = new Date()
  const h = String(now.getHours()).padStart(2, '0')
  const m = String(now.getMinutes()).padStart(2, '0')
  lastRefreshedAt.value = `${h}:${m}`
}

const fetchStats = async () => {
  statsLoading.value = true
  try {
    const response = await api.get('/api/dashboard/stats')
    stats.value = {
      ...stats.value,
      ...(response.data || {})
    }
    return true
  } catch (error) {
    console.error('获取仪表盘统计数据失败:', error)
    return false
  } finally {
    statsLoading.value = false
  }
}

const fetchWorkbench = async () => {
  workbenchLoading.value = true
  try {
    const response = await api.get('/api/dashboard/workbench')
    const data = response.data || {}
    workbench.value = {
      pendingApprovals: Array.isArray(data.pendingApprovals) ? data.pendingApprovals : [],
      myRecentRequests: Array.isArray(data.myRecentRequests) ? data.myRecentRequests : [],
      leaveBalances: Array.isArray(data.leaveBalances) ? data.leaveBalances : [],
      myPendingTasks: Array.isArray(data.myPendingTasks) ? data.myPendingTasks : []
    }
    return true
  } catch (error) {
    console.error('获取工作台数据失败:', error)
    return false
  } finally {
    workbenchLoading.value = false
  }
}

const fetchWorktimeTrends = async (days = trendPeriod.value) => {
  worktimeLoading.value = true
  try {
    const response = await api.get(`/api/dashboard/worktime-trends?days=${days}&scope=${chartScope.value}`)
    const data = response.data || {}
    worktimeTrends.value = Array.isArray(data.dailyTrends) ? data.dailyTrends : []
    worktimeTrendSummary.value = {
      totalHours: Number(data.totalHours) || 0,
      avgHours: Number(data.avgHours) || 0
    }
    await nextTick()
    await updateWorktimeChart()
    return true
  } catch (error) {
    console.error('获取工时趋势数据失败:', error)
    worktimeTrends.value = []
    worktimeTrendSummary.value = { totalHours: 0, avgHours: 0 }
    return false
  } finally {
    worktimeLoading.value = false
  }
}

const fetchProjectStats = async () => {
  projectLoading.value = true
  try {
    const response = await api.get(`/api/dashboard/project-stats?scope=${chartScope.value}&days=30`)
    const data = response.data || {}
    projectStats.value = Array.isArray(data.projectWorkHours) ? data.projectWorkHours : []
    projectTotalHours.value = Number(data.totalHours) || 0
    await nextTick()
    await updateProjectChart()
    return true
  } catch (error) {
    console.error('获取项目工时统计失败:', error)
    projectStats.value = []
    projectTotalHours.value = 0
    return false
  } finally {
    projectLoading.value = false
  }
}

const fetchApprovalStats = async () => {
  approvalLoading.value = true
  try {
    const response = await api.get(`/api/dashboard/approval-stats?scope=${chartScope.value}`)
    const data = response.data || {}
    approvalStats.value = Array.isArray(data.approvalTypeDistribution) ? data.approvalTypeDistribution : []
    await nextTick()
    await updateApprovalChart()
    return true
  } catch (error) {
    console.error('获取审批分布统计失败:', error)
    approvalStats.value = []
    return false
  } finally {
    approvalLoading.value = false
  }
}

const refreshAll = async () => {
  refreshing.value = true
  loadError.value = ''
  try {
    const results = await Promise.all([
      fetchStats(),
      fetchWorkbench(),
      fetchWorktimeTrends(trendPeriod.value),
      fetchProjectStats(),
      fetchApprovalStats()
    ])
    const failedCount = results.filter((ok) => !ok).length
    if (failedCount === results.length) {
      loadError.value = '仪表盘数据加载失败，请检查网络或服务状态后重试。'
    } else if (failedCount > 0) {
      loadError.value = '部分模块数据加载失败，已展示可用数据。'
    }
    stampRefreshed()
  } finally {
    refreshing.value = false
  }
}

const getChartTheme = () => {
  const themeInfo = getThemeInfo()
  const styles = typeof window !== 'undefined' ? getComputedStyle(document.documentElement) : null
  const pick = (name, fallback) => styles?.getPropertyValue(name).trim() || fallback

  return {
    isDark: themeInfo.isDark,
    backgroundColor: pick('--oa-chart-bg', themeInfo.isDark ? '#2A2A2A' : '#FFFFFF'),
    textColor: pick('--oa-chart-text', themeInfo.isDark ? '#E8E8E8' : '#303133'),
    secondaryText: pick('--oa-text-secondary', themeInfo.isDark ? '#A3A6AD' : '#909399'),
    lineColor: pick('--oa-chart-line', themeInfo.isDark ? '#4A4A4A' : '#E4E7ED'),
    gridColor: pick('--oa-chart-grid', themeInfo.isDark ? '#3A3A3A' : '#F2F4F7')
  }
}

const updateWorktimeChart = async () => {
  const el = worktimeChartRef.value
  if (!el || !hasWorktimeTrendData.value) return

  const chart = await initEchartsInstance(el)
  if (!chart || !el.isConnected) return
  chartInstances.worktime = chart

  const theme = getChartTheme()
  const mobile = isMobile.value
  const labelInterval = mobile ? Math.max(0, Math.floor(worktimeTrends.value.length / 6) - 1) : 'auto'

  chart.setOption(
    {
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        backgroundColor: theme.backgroundColor,
        borderColor: theme.lineColor,
        textStyle: { color: theme.textColor },
        formatter: (params) => {
          const item = Array.isArray(params) ? params[0] : params
          if (!item) return ''
          return `${item.axisValue}<br/>工时：<b>${item.value}h</b>`
        }
      },
      grid: {
        top: 20,
        left: 12,
        right: 16,
        bottom: 12,
        containLabel: true
      },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: worktimeTrends.value.map((item) => item.date),
        axisLine: { lineStyle: { color: theme.lineColor } },
        axisLabel: { color: theme.secondaryText, interval: labelInterval, fontSize: mobile ? 11 : 12 }
      },
      yAxis: {
        type: 'value',
        axisLine: { show: false },
        axisLabel: { color: theme.secondaryText, formatter: '{value}h', fontSize: mobile ? 11 : 12 },
        splitLine: { lineStyle: { color: theme.gridColor, type: 'dashed' } }
      },
      series: [
        {
          name: '工时',
          type: 'line',
          data: worktimeTrends.value.map((item) => item.hours),
          smooth: true,
          symbol: 'circle',
          symbolSize: 6,
          lineStyle: { color: '#409EFF', width: 2.5 },
          itemStyle: { color: '#409EFF' },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: 'rgba(64, 158, 255, 0.24)' },
                { offset: 1, color: 'rgba(64, 158, 255, 0.02)' }
              ]
            }
          }
        }
      ]
    },
    true
  )
  chart.resize()
}

const updateProjectChart = async () => {
  const el = projectChartRef.value
  if (!el || projectStats.value.length === 0) return

  const chart = await initEchartsInstance(el)
  if (!chart || !el.isConnected) return
  chartInstances.project = chart

  const theme = getChartTheme()
  const mobile = isMobile.value

  chart.setOption(
    {
      backgroundColor: 'transparent',
      color: CHART_PALETTE,
      title: {
        text: `${projectTotalHours.value}h`,
        subtext: '总工时',
        left: mobile ? '49%' : '35%',
        top: mobile ? '34%' : '42%',
        textAlign: 'center',
        textStyle: {
          fontSize: mobile ? 16 : 20,
          fontWeight: 600,
          color: theme.textColor
        },
        subtextStyle: {
          fontSize: 11,
          color: theme.secondaryText
        }
      },
      tooltip: {
        trigger: 'item',
        backgroundColor: theme.backgroundColor,
        borderColor: theme.lineColor,
        textStyle: { color: theme.textColor },
        formatter: '{b}<br/>工时：{c}h ({d}%)'
      },
      legend: mobile
        ? {
            type: 'scroll',
            orient: 'horizontal',
            bottom: 0,
            left: 'center',
            itemWidth: 10,
            itemHeight: 10,
            textStyle: { color: theme.textColor, fontSize: 11 }
          }
        : {
            type: 'scroll',
            orient: 'vertical',
            right: 8,
            top: 'middle',
            itemWidth: 10,
            itemHeight: 10,
            textStyle: {
              color: theme.textColor,
              width: 150,
              overflow: 'truncate'
            }
          },
      series: [
        {
          name: '项目工时',
          type: 'pie',
          radius: mobile ? ['46%', '68%'] : ['52%', '76%'],
          center: mobile ? ['50%', '42%'] : ['36%', '50%'],
          avoidLabelOverlap: true,
          itemStyle: {
            borderRadius: 4,
            borderColor: theme.backgroundColor,
            borderWidth: 2
          },
          label: { show: false },
          labelLine: { show: false },
          data: projectStats.value
        }
      ]
    },
    true
  )
  chart.resize()
}

const updateApprovalChart = async () => {
  const el = approvalChartRef.value
  if (!el || approvalStats.value.length === 0) return

  const chart = await initEchartsInstance(el)
  if (!chart || !el.isConnected) return
  chartInstances.approval = chart

  const theme = getChartTheme()
  const mobile = isMobile.value

  chart.setOption(
    {
      backgroundColor: 'transparent',
      color: ['#F56C6C', '#E6A23C', '#409EFF', '#67C23A', '#9254DE', '#909399'],
      tooltip: {
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        backgroundColor: theme.backgroundColor,
        borderColor: theme.lineColor,
        textStyle: { color: theme.textColor },
        formatter: '{b}<br/>待审批：{c} 件'
      },
      grid: {
        top: 12,
        left: 12,
        right: 28,
        bottom: 12,
        containLabel: true
      },
      xAxis: {
        type: 'value',
        minInterval: 1,
        axisLine: { show: false },
        axisLabel: { color: theme.secondaryText, fontSize: mobile ? 11 : 12 },
        splitLine: { lineStyle: { color: theme.gridColor, type: 'dashed' } }
      },
      yAxis: {
        type: 'category',
        data: approvalStats.value.map((item) => item.name),
        axisLine: { lineStyle: { color: theme.lineColor } },
        axisLabel: { color: theme.textColor, fontSize: mobile ? 12 : 13 }
      },
      series: [
        {
          name: '待审批',
          type: 'bar',
          barMaxWidth: 22,
          data: approvalStats.value.map((item) => item.value),
          itemStyle: {
            borderRadius: [0, 6, 6, 0]
          },
          label: {
            show: true,
            position: 'right',
            color: theme.textColor,
            fontSize: 12
          }
        }
      ]
    },
    true
  )
  chart.resize()
}

const resizeAllCharts = () => {
  if (resizeFrame !== null) return
  resizeFrame = requestAnimationFrame(() => {
    resizeFrame = null
    Object.values(chartInstances).forEach((instance) => {
      if (instance && !instance.isDisposed?.()) {
        instance.resize()
      }
    })
  })
}

const setupResizeHandling = () => {
  if (typeof window !== 'undefined') {
    window.addEventListener('resize', resizeAllCharts)
  }
  if (typeof ResizeObserver !== 'undefined') {
    resizeObserver = new ResizeObserver(() => resizeAllCharts())
    ;[worktimeChartRef.value, projectChartRef.value, approvalChartRef.value].forEach((el) => {
      if (el) resizeObserver.observe(el)
    })
  }
}

const changeTrendPeriod = (days) => {
  if (trendPeriod.value === days) return
  trendPeriod.value = days
  fetchWorktimeTrends(days)
}

const changeScope = (scope) => {
  if (scope === 'team' && !canSwitchScope.value) return
  if (chartScope.value === scope) return
  chartScope.value = scope
  Promise.all([fetchWorktimeTrends(trendPeriod.value), fetchProjectStats(), fetchApprovalStats()])
}

watch(canSwitchScope, (allowed) => {
  if (!allowed && chartScope.value !== 'personal') {
    chartScope.value = 'personal'
  }
})

watch(
  [isDarkMode, isMobile],
  () => {
    nextTick(() => {
      updateWorktimeChart()
      updateProjectChart()
      updateApprovalChart()
    })
  },
  { flush: 'post' }
)

onMounted(async () => {
  await refreshAll()
  await nextTick()
  setupResizeHandling()
})

onBeforeUnmount(() => {
  if (resizeFrame !== null) {
    cancelAnimationFrame(resizeFrame)
    resizeFrame = null
  }
  if (typeof window !== 'undefined') {
    window.removeEventListener('resize', resizeAllCharts)
  }
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
  Object.keys(chartInstances).forEach((key) => {
    const instance = chartInstances[key]
    if (instance && !instance.isDisposed?.()) {
      instance.dispose()
    }
    chartInstances[key] = null
  })
})
</script>

<style scoped>
.dashboard-container {
  padding: 20px;
  background-color: var(--oa-bg-primary);
  min-height: 100%;
  transition: background-color var(--oa-transition-base);
}

.dashboard-inner {
  max-width: 1600px;
  margin: 0 auto;
}

.tabular-nums {
  font-variant-numeric: tabular-nums;
}

.font-medium {
  font-weight: var(--oa-font-weight-medium);
}

/* 顶部工作台标题栏 */
.dashboard-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
  padding: 18px 22px;
  background: var(--oa-bg-card);
  border: 1px solid var(--oa-border-light);
  border-radius: var(--oa-border-radius-md);
  box-shadow: var(--oa-shadow-sm);
}

.header-main {
  min-width: 0;
}

.welcome-title {
  font-size: var(--oa-font-size-xl);
  font-weight: var(--oa-font-weight-bold);
  color: var(--oa-text-primary);
  line-height: 1.3;
  margin-bottom: 6px;
}

.welcome-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--oa-primary-light-9);
  color: var(--oa-primary-color);
  font-weight: var(--oa-font-weight-medium);
}

.meta-text {
  color: var(--oa-text-secondary);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.scope-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: var(--oa-border-radius-base);
  background: var(--oa-bg-secondary);
  border: 1px solid var(--oa-border-light);
}

.scope-switch__btn {
  border: none;
  background: transparent;
  color: var(--oa-text-regular);
  font-size: var(--oa-font-size-xs);
  font-weight: var(--oa-font-weight-medium);
  padding: 6px 12px;
  border-radius: 4px;
  cursor: pointer;
  transition: all var(--oa-transition-fast);
}

.scope-switch__btn.is-active {
  background: var(--oa-bg-card);
  color: var(--oa-primary-color);
  box-shadow: var(--oa-shadow-sm);
}

.refresh-btn {
  border-radius: var(--oa-border-radius-base);
}

.dashboard-alert {
  margin-bottom: 16px;
  border-radius: var(--oa-border-radius-md);
}

/* 快捷操作栏 */
.quick-actions {
  margin-bottom: 16px;
  padding: 12px 14px;
  background: var(--oa-bg-card);
  border: 1px solid var(--oa-border-light);
  border-radius: var(--oa-border-radius-md);
  box-shadow: var(--oa-shadow-sm);
}

.action-buttons {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.action-tile {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 10px 12px;
  min-height: 44px;
  border: 1px solid var(--oa-border-lighter);
  border-radius: var(--oa-border-radius-base);
  background: var(--oa-bg-card);
  color: var(--oa-text-primary);
  font-size: var(--oa-font-size-sm);
  font-weight: var(--oa-font-weight-medium);
  cursor: pointer;
  transition: all var(--oa-transition-fast);
}

.action-tile:hover {
  border-color: var(--oa-primary-light-5);
  background: var(--oa-primary-light-9);
  transform: translateY(-1px);
}

.action-tile:focus-visible {
  outline: 2px solid var(--oa-primary-color);
  outline-offset: 2px;
}

.action-tile__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 6px;
  font-size: 16px;
  flex-shrink: 0;
}

.action-tile--primary .action-tile__icon {
  background: rgba(64, 158, 255, 0.12);
  color: var(--oa-primary-color);
}

.action-tile--success .action-tile__icon {
  background: rgba(103, 194, 58, 0.12);
  color: var(--oa-success-color);
}

.action-tile--warning .action-tile__icon {
  background: rgba(230, 162, 60, 0.14);
  color: var(--oa-warning-color);
}

.action-tile--danger .action-tile__icon {
  background: rgba(245, 108, 108, 0.12);
  color: var(--oa-danger-color);
}

.action-tile--info .action-tile__icon {
  background: rgba(144, 147, 153, 0.14);
  color: var(--oa-text-regular);
}

.action-tile__label {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.action-tile__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--oa-danger-color);
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

/* 核心 KPI 指标卡 */
.stat-cards {
  margin-bottom: 16px;
}

.stat-card {
  border-radius: var(--oa-border-radius-md);
  border: 1px solid var(--oa-border-light);
  background: var(--oa-bg-card);
  transition: all var(--oa-transition-fast);
  height: 100%;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--oa-shadow-base);
}

.stat-card--clickable {
  cursor: pointer;
}

.stat-card--clickable:focus-visible {
  outline: 2px solid var(--oa-primary-color);
  outline-offset: 2px;
}

.stat-card :deep(.el-card__body) {
  padding: 18px !important;
  display: flex !important;
  align-items: center !important;
  gap: 14px !important;
}

.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  flex-shrink: 0;
}

.stat-icon--primary {
  background: rgba(64, 158, 255, 0.12);
  color: var(--oa-primary-color);
}

.stat-icon--success {
  background: rgba(103, 194, 58, 0.12);
  color: var(--oa-success-color);
}

.stat-icon--warning {
  background: rgba(230, 162, 60, 0.14);
  color: var(--oa-warning-color);
}

.stat-icon--danger {
  background: rgba(245, 108, 108, 0.12);
  color: var(--oa-danger-color);
}

.stat-icon--info {
  background: rgba(144, 147, 153, 0.14);
  color: var(--oa-text-regular);
}

.stat-content {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.stat-title {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-value {
  font-size: 26px;
  font-weight: var(--oa-font-weight-bold);
  color: var(--oa-text-primary);
  line-height: 1.2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-unit {
  font-size: 14px;
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-secondary);
  margin-left: 2px;
}

.stat-skeleton {
  display: inline-block;
  width: 56px;
  height: 24px;
  border-radius: 4px;
  background: var(--oa-bg-secondary);
}

.stat-trend {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-trend.is-danger {
  color: var(--oa-danger-color);
  font-weight: var(--oa-font-weight-medium);
}

/* 工时进度条 */
.worktime-section {
  margin-bottom: 16px;
}

.worktime-card {
  border-radius: var(--oa-border-radius-md);
  border: 1px solid var(--oa-border-light);
  background: var(--oa-bg-card);
  height: 100%;
}

.worktime-card :deep(.el-card__body) {
  padding: 16px 18px !important;
}

.worktime-card__top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.worktime-label {
  font-size: var(--oa-font-size-sm);
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-primary);
}

.worktime-hint {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
  white-space: nowrap;
}

.worktime-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 10px;
}

.worktime-value {
  font-size: 24px;
  font-weight: var(--oa-font-weight-bold);
  color: var(--oa-text-primary);
  line-height: 1.2;
}

/* 通用面板卡片 */
.workbench-section,
.charts-section,
.bottom-section {
  margin-bottom: 16px;
}

.panel-card {
  border-radius: var(--oa-border-radius-md);
  border: 1px solid var(--oa-border-light);
  background: var(--oa-bg-card);
  height: 100%;
}

.panel-card :deep(.el-card__header) {
  padding: 14px 18px !important;
  border-bottom: 1px solid var(--oa-border-lighter);
  background: var(--oa-bg-card);
}

.panel-card :deep(.el-card__body) {
  padding: 16px 18px !important;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-primary);
}

.card-header__title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.card-subtitle {
  font-size: var(--oa-font-size-xs);
  font-weight: var(--oa-font-weight-normal);
  color: var(--oa-text-secondary);
}

/* 动态列表 */
.feed-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.feed-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 8px;
  border-bottom: 1px solid var(--oa-border-lighter);
  border-radius: 6px;
  cursor: pointer;
  transition: background-color var(--oa-transition-fast);
}

.feed-item:last-child {
  border-bottom: none;
}

.feed-item:hover {
  background: var(--oa-bg-secondary);
}

.feed-item__main {
  min-width: 0;
  flex: 1;
}

.feed-item__title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 3px;
}

.feed-type-tag {
  flex-shrink: 0;
}

.feed-item__title {
  font-size: var(--oa-font-size-sm);
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.feed-item__meta {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
  display: flex;
  gap: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.feed-item__side {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.feed-item__time {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
}

.feed-item__arrow {
  color: var(--oa-text-placeholder);
  font-size: 14px;
}

.leave-balance-strip {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--oa-border-light);
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.leave-balance-strip__label {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
  flex-shrink: 0;
}

.leave-balance-strip__items {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.balance-pill {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--oa-bg-secondary);
  color: var(--oa-text-regular);
  font-size: var(--oa-font-size-xs);
}

.panel-empty,
.panel-skeleton {
  padding: 12px 0;
}

/* 图表容器 */
.chart-stage {
  position: relative;
  width: 100%;
  height: 280px;
}

.chart-stage--compact {
  height: 240px;
}

.chart-canvas {
  width: 100%;
  height: 100%;
}

.chart-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 财务与预算概览（全部采用 --oa-* 变量兼容深色模式） */
.financial-overview {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.financial-progress {
  padding: 12px 14px;
  border-radius: var(--oa-border-radius-base);
  background: var(--oa-bg-secondary);
}

.financial-progress__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-regular);
  margin-bottom: 8px;
}

.financial-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.financial-metric {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border: 1px solid var(--oa-border-lighter);
  border-radius: var(--oa-border-radius-base);
  background: var(--oa-bg-card);
}

.financial-label {
  font-size: var(--oa-font-size-xs);
  color: var(--oa-text-secondary);
}

.financial-value {
  font-size: var(--oa-font-size-md);
  font-weight: var(--oa-font-weight-bold);
  color: var(--oa-text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.financial-value.expense {
  color: var(--oa-danger-color);
}

.financial-value.remaining {
  color: var(--oa-success-color);
}

/* 平板适配 */
@media (max-width: 1024px) {
  .action-buttons {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

/* 移动端适配 */
@media (max-width: 768px) {
  .dashboard-container {
    padding: 0;
  }

  .dashboard-header {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
    margin-bottom: 10px;
    padding: 12px 14px;
  }

  .welcome-title {
    font-size: var(--oa-font-size-lg);
    margin-bottom: 4px;
  }

  .header-actions {
    width: 100%;
    justify-content: space-between;
  }

  .refresh-btn {
    min-height: 40px;
  }

  .quick-actions {
    margin-bottom: 10px;
    padding: 8px;
  }

  .action-buttons {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 6px;
  }

  .action-tile {
    flex-direction: column;
    gap: 4px;
    padding: 8px 4px;
    min-height: 58px;
    font-size: var(--oa-font-size-xs);
  }

  .action-tile__badge {
    position: absolute;
    top: 4px;
    right: 4px;
  }

  .stat-cards,
  .worktime-section,
  .workbench-section,
  .charts-section,
  .bottom-section {
    margin-bottom: 12px;
  }

  :deep(.stat-cards .el-col) {
    width: 50%;
    max-width: 50%;
    margin-bottom: 8px;
  }

  .stat-card :deep(.el-card__body) {
    padding: 12px !important;
    gap: 10px !important;
  }

  .stat-icon {
    width: 36px;
    height: 36px;
    font-size: 18px;
    border-radius: 8px;
  }

  .stat-value {
    font-size: 20px;
  }

  .worktime-section :deep(.el-row) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    margin: 0 !important;
  }

  .worktime-section :deep(.el-col) {
    width: auto;
    max-width: none;
    padding: 0 !important;
  }

  .worktime-section :deep(.month-worktime-column) {
    grid-column: 1 / -1;
  }

  .worktime-card :deep(.el-card__body) {
    padding: 12px !important;
  }

  .worktime-value {
    font-size: 20px;
  }

  .workbench-column,
  .dashboard-chart-column,
  .dashboard-bottom-column {
    margin-bottom: 10px;
  }

  .panel-card :deep(.el-card__header) {
    padding: 12px 14px !important;
  }

  .panel-card :deep(.el-card__body) {
    padding: 12px 14px !important;
  }

  .chart-stage,
  .chart-stage--compact {
    height: 240px;
  }

  .financial-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
}

/* 超窄屏适配 */
@media (max-width: 390px) {
  .action-buttons {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .stat-icon {
    display: none;
  }

  .financial-grid {
    grid-template-columns: 1fr;
  }
}
</style>
