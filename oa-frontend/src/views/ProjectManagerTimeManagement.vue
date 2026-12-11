<template>
  <div class="project-manager-time-container oa-page-container">
    <div class="oa-page-content">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="批量填写" name="batch">
          <div class="batch-container">
            <div class="batch-header oa-filter-card">
              <div class="batch-filters">
                <el-date-picker
                  v-model="batchDateRange"
                  type="daterange"
                  range-separator="至"
                  start-placeholder="开始日期"
                  end-placeholder="结束日期"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  :default-value="getDefaultDateRangeDates()"
                  @change="onBatchDateRangeChange"
                />
                <el-switch
                  v-model="showAllProjects"
                  active-text="所有项目"
                  inactive-text="我管理的项目"
                  style="margin-left: 15px"
                  @change="onShowAllProjectsChange"
                />
                <el-input
                  v-model="projectKeyword"
                  clearable
                  placeholder="筛选项目名称"
                  style="width: 220px; margin-left: 15px"
                />
              </div>
              <div>
                <el-button type="primary" @click="refreshProjects">刷新数据</el-button>
                <el-button type="success" :icon="Download" @click="exportBatchFillData">导出Excel</el-button>
              </div>
            </div>

            <!-- 日期显示控件 -->
            <div v-if="batchDates.length > 0" class="date-pagination">
              <el-button size="small" @click="toggleDateDisplayMode">
                {{ dateDisplayMode === 'all' ? '切换按周显示' : '显示全部日期' }}
              </el-button>
              <span class="date-range-info">
                共 {{ batchDates.length }} 天，当前显示 {{ visibleDates.length }} 天
              </span>
              <template v-if="dateDisplayMode === 'week'">
                <el-button :disabled="datePageIndex === 0" size="small" @click="datePageIndex--">
                  ← 上一周
                </el-button>
                <span class="week-info">第 {{ datePageIndex + 1 }}/{{ totalDatePages }} 周</span>
                <el-button :disabled="datePageIndex >= totalDatePages - 1" size="small" @click="datePageIndex++">
                  下一周 →
                </el-button>
              </template>
            </div>

            <div v-if="filteredProjects.length > projectPageSize" class="project-pagination">
              <el-pagination
                v-model:current-page="projectPage"
                :page-size="projectPageSize"
                :total="filteredProjects.length"
                layout="prev, pager, next, total"
                size="small"
              />
            </div>

            <div v-loading="batchLoading" class="batch-projects-container">
              <!-- 项目列表（只渲染可见项目） -->
              <div
                v-for="(project, projectIndex) in visibleProjects"
                :key="project.id"
                class="project-section oa-table-card"
                :class="{ 'is-mobile-collapsed': !isMobileProjectExpanded(project.id, projectIndex) }"
              >
                <div class="project-header">
                  <div class="project-title-row">
                    <h3>{{ project.name }}</h3>
                    <button
                      type="button"
                      class="mobile-project-toggle"
                      :aria-expanded="isMobileProjectExpanded(project.id, projectIndex)"
                      :aria-controls="`mobile-project-body-${project.id}`"
                      :aria-label="`${isMobileProjectExpanded(project.id, projectIndex) ? '收起' : '展开'}项目 ${project.name}`"
                      @click="toggleMobileProject(project.id, projectIndex)"
                    >
                      <span>{{ isMobileProjectExpanded(project.id, projectIndex) ? '收起' : '展开' }}</span>
                      <el-icon><ArrowDown /></el-icon>
                    </button>
                  </div>
                  <div class="project-actions">
                    <el-button
                      v-if="isProjectManager(project)"
                      type="primary"
                      size="small"
                      @click="submitProjectTimeRecords(project.id)"
                    >
                      提交
                    </el-button>
                    <el-tag v-else type="info" size="small">只读模式</el-tag>
                    <el-tooltip
                      v-if="isProjectManager(project)"
                      content="项目经理填写的工时将自动审批通过"
                      placement="top"
                    >
                      <el-icon style="margin-left: 5px; color: #409eff"><InfoFilled /></el-icon>
                    </el-tooltip>
                  </div>
                </div>

                <div :id="`mobile-project-body-${project.id}`" class="project-section__body">
                  <!-- 项目成员工时表格 -->
                  <el-table
                  v-if="!isMobileViewport"
                  :data="project.members"
                  class="editable-time-table desktop-time-table"
                  style="width: 100%"
                  border
                  :max-height="300"
                  :cell-class-name="getCellClass"
                >
                  <!-- 固定列 -->
                  <el-table-column type="index" label="序号" width="60" fixed="left" />
                  <el-table-column prop="username" label="用户名" width="120" fixed="left" />
                  <el-table-column prop="realName" label="姓名" width="120" fixed="left" />

                  <!-- 动态日期列（只渲染可见日期，提升性能） -->
                  <el-table-column
                    v-for="date in visibleDates"
                    :key="date"
                    :label="formatDateLabel(date)"
                    :prop="date"
                    width="80"
                    align="center"
                  >
                    <template #default="scope">
                      <el-input-number
                        v-model="scope.row.hours[date]"
                        :min="0"
                        :max="8"
                        :step="1"
                        :precision="0"
                        :controls="false"
                        size="small"
                        style="width: 60px"
                        :disabled="!isProjectManager(project) || !isWorkdayForDate(date)"
                        @change="validateMemberDailyHours(date, scope.row.hours[date], scope.row.id, project.id)"
                      />
                    </template>
                  </el-table-column>

                  <!-- 项目合计列 -->
                  <el-table-column label="项目合计" width="80" align="center">
                    <template #default="scope">
                      {{ calculateTotalHours(scope.row.hours) }}
                    </template>
                  </el-table-column>

                  <!-- 跨项目合计列 -->
                  <el-table-column label="跨项目合计" width="100" fixed="right" align="center">
                    <template #default="scope">
                      <div class="cross-project-total-info">
                        <div class="total-line">{{ calculateTotalHours(scope.row.hours) }}h/{{ getMemberCrossProjectTotal(scope.row.id) }}h</div>
                        <div class="total-desc">当前/总计</div>
                      </div>
                    </template>
                  </el-table-column>

                  <!-- 操作列 -->
                  <el-table-column label="操作" width="170" fixed="right" v-if="isProjectManager(project)">
                    <template #default="scope">
                      <div class="operation-buttons">
                        <el-button 
                          size="small" 
                          type="primary" 
                          @click="quickFillMemberRow(scope.row, project.id)"
                          :disabled="batchLoading"
                        >
                          一键填
                        </el-button>
                        <el-button 
                          size="small" 
                          type="success" 
                          @click="openCalendarFill(scope.row, project.id)"
                          :disabled="batchLoading"
                        >
                          日历填
                        </el-button>
                      </div>
                    </template>
                  </el-table-column>
                  </el-table>

                  <div v-if="isMobileViewport" class="mobile-member-time-cards">
                  <article v-for="member in project.members" :key="member.id" class="mobile-member-time-card">
                    <header class="mobile-member-time-card__header">
                      <div>
                        <h4>{{ member.realName || member.username }}</h4>
                        <p>{{ member.username }}</p>
                      </div>
                      <el-tag size="small" type="info">
                        {{ calculateTotalHours(member.hours) }}h / {{ getMemberCrossProjectTotal(member.id) }}h
                      </el-tag>
                    </header>
                    <div class="mobile-member-time-card__days oa-mobile-date-grid">
                      <label v-for="date in visibleDates" :key="date" class="mobile-member-time-card__day">
                        <span>{{ formatDateLabel(date) }}</span>
                        <el-input-number
                          v-model="member.hours[date]"
                          :min="0"
                          :max="8"
                          :step="1"
                          :precision="0"
                          :controls="false"
                          :disabled="!isProjectManager(project) || !isWorkdayForDate(date)"
                          @change="validateMemberDailyHours(date, member.hours[date], member.id, project.id)"
                        />
                      </label>
                    </div>
                    <footer v-if="isProjectManager(project)" class="mobile-member-time-card__actions">
                      <el-button size="small" type="primary" :disabled="batchLoading" @click="quickFillMemberRow(member, project.id)">
                        一键填写
                      </el-button>
                      <el-button size="small" type="success" :disabled="batchLoading" @click="openCalendarFill(member, project.id)">
                        日历填写
                      </el-button>
                    </footer>
                  </article>
                  </div>

                  <div v-if="project.members.length === 0" class="project-empty">
                    <el-empty description="该项目暂无成员" />
                  </div>
                </div>
              </div>

              <div v-if="filteredProjects.length === 0 && !batchLoading" class="batch-empty">
                <el-empty :description="projectKeyword ? '未找到匹配的项目' : '暂无项目数据'" />
              </div>
            </div>
          </div>
      </el-tab-pane>

      <el-tab-pane label="统计报表" name="stats">
          <div class="stats-container">
            <div class="stats-header oa-filter-card">
              <div class="stats-filters">
                <el-date-picker
                  v-model="statsDateRange"
                  type="daterange"
                  range-separator="至"
                  start-placeholder="开始日期"
                  end-placeholder="结束日期"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  :default-value="getDefaultDateRangeDates()"
                  @change="onStatsDateRangeChange"
                />
                <el-switch
                  v-model="showAllProjectsStats"
                  active-text="所有项目"
                  inactive-text="我管理的项目"
                  style="margin-left: 15px"
                  @change="onStatsProjectScopeChange"
                />
              </div>
              <div>
                <el-button type="primary" @click="fetchProjectsStats">刷新统计</el-button>
                <el-button type="success" :icon="Download" @click="exportStatisticalReportData">导出Excel</el-button>
              </div>
            </div>

            <div v-loading="statsLoading" class="stats-content">
              <!-- 总体统计卡片 -->
              <div class="stats-overview">
                <el-row :gutter="20">
                  <el-col :span="6">
                    <el-card shadow="hover" class="stats-card">
                      <template #header>
                        <div class="card-header">
                          <span>总工时</span>
                        </div>
                      </template>
                      <div class="stats-value">{{ overallStats.totalHours || 0 }}</div>
                    </el-card>
                  </el-col>
                  <el-col :span="6">
                    <el-card shadow="hover" class="stats-card">
                      <template #header>
                        <div class="card-header">
                          <span>记录数</span>
                        </div>
                      </template>
                      <div class="stats-value">{{ overallStats.recordCount || 0 }}</div>
                    </el-card>
                  </el-col>
                  <el-col :span="6">
                    <el-card shadow="hover" class="stats-card">
                      <template #header>
                        <div class="card-header">
                          <span>平均工时/记录</span>
                        </div>
                      </template>
                      <div class="stats-value">{{ formatNumber(overallStats.averageHoursPerRecord) }}</div>
                    </el-card>
                  </el-col>
                  <el-col :span="6">
                    <el-card shadow="hover" class="stats-card">
                      <template #header>
                        <div class="card-header">
                          <span>加班工时</span>
                        </div>
                      </template>
                      <div class="stats-value">{{ formatNumber(overallStats.overtimeHours) }}</div>
                    </el-card>
                  </el-col>
                </el-row>
              </div>

              <!-- 项目统计表格 -->
              <div class="stats-projects oa-section-card">
                <div class="oa-section-header">
                  <h3 class="oa-section-title">项目工时统计</h3>
                </div>
                <BaseTable
                  class="desktop-stats-table"
                  :data="projectsStats"
                  :columns="projectStatsColumns"
                  :show-pagination="false"
                  :max-height="400"
                >
                  <template #action="{ row }">
                    <el-button type="primary" size="small" @click="viewProjectDetail(row.projectId)">
                      详情
                    </el-button>
                  </template>
                </BaseTable>
                <section class="mobile-stats-cards" aria-label="项目工时统计">
                  <article v-for="row in projectsStats" :key="row.projectId" class="mobile-stats-card">
                    <h4>{{ row.projectName }}</h4>
                    <dl><dt>总工时</dt><dd>{{ formatNumber(row.totalHours) }}</dd><dt>占比</dt><dd>{{ row.percentage }}</dd></dl>
                    <el-button type="primary" size="small" @click="viewProjectDetail(row.projectId)">查看详情</el-button>
                  </article>
                </section>
              </div>

              <!-- 人员工时统计 -->
              <div class="stats-members oa-section-card">
                <div class="oa-section-header">
                  <h3 class="oa-section-title">人员工时统计</h3>
                </div>
                <BaseTable
                  class="desktop-stats-table"
                  :data="memberStatsAggregated"
                  :columns="memberStatsColumns"
                  :show-pagination="false"
                  :max-height="400"
                  stripe
                  :row-style="() => ({ cursor: 'pointer' })"
                  @row-click="viewMemberDetail"
                >
                  <template #action="{ row }">
                    <el-button type="primary" size="small" @click.stop="viewMemberDetail(row)">
                      详情
                    </el-button>
                  </template>
                </BaseTable>
                <section class="mobile-stats-cards" aria-label="人员工时统计">
                  <article v-for="row in memberStatsAggregated" :key="row.userId || row.id || row.username" class="mobile-stats-card">
                    <h4>{{ row.realName || row.username }}</h4>
                    <p v-if="row.realName && row.username">{{ row.username }}</p>
                    <dl><dt>总工时</dt><dd>{{ formatNumber(row.totalHours) }}</dd><dt>项目数</dt><dd>{{ row.projectCount }}</dd><dt>记录数</dt><dd>{{ row.recordCount }}</dd><dt>占比</dt><dd>{{ row.percentage }}</dd></dl>
                    <el-button type="primary" size="small" @click="viewMemberDetail(row)">查看详情</el-button>
                  </article>
                </section>
              </div>

              <!-- 人员详情对话框 -->
              <el-dialog v-model="memberDetailVisible" title="人员工时详情" width="80%" destroy-on-close>
                <div v-loading="memberDetailLoading">
                  <div v-if="currentMemberDetail.realName" class="member-detail-header">
                    <h2>{{ currentMemberDetail.realName }} ({{ currentMemberDetail.username }})</h2>
                    <div class="member-detail-summary">
                      <div class="detail-item">
                        <span class="label">总工时:</span>
                        <span class="value">{{ currentMemberDetail.totalHours }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">项目数:</span>
                        <span class="value">{{ currentMemberDetail.projectCount }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">记录数:</span>
                        <span class="value">{{ currentMemberDetail.recordCount }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">平均工时/记录:</span>
                        <span class="value">{{ currentMemberDetail.averageHours }}</span>
                      </div>
                    </div>
                  </div>

                  <!-- 该人员的项目工时统计 -->
                  <div class="member-projects">
                    <h3>项目工时分布</h3>
                    <BaseTable
                      class="desktop-stats-table"
                      :data="memberProjectStats"
                      :columns="memberProjectColumns"
                      :show-pagination="false"
                      :max-height="300"
                      stripe
                    />
                    <section class="mobile-stats-cards" aria-label="人员项目工时分布">
                      <article v-for="row in memberProjectStats" :key="row.projectId || row.projectName" class="mobile-stats-card">
                        <h4>{{ row.projectName }}</h4>
                        <dl><dt>工时</dt><dd>{{ formatNumber(row.totalHours) }}</dd><dt>记录数</dt><dd>{{ row.recordCount }}</dd><dt>占比</dt><dd>{{ row.percentage }}</dd></dl>
                      </article>
                    </section>
                  </div>
                </div>
              </el-dialog>

              <!-- 项目详情对话框 -->
              <el-dialog v-model="projectDetailVisible" title="项目工时详情" width="80%" destroy-on-close>
                <div v-loading="projectDetailLoading">
                  <div v-if="currentProjectDetail.projectName" class="project-detail-header">
                    <h2>{{ currentProjectDetail.projectName }}</h2>
                    <div class="project-detail-summary">
                      <div class="detail-item">
                        <span class="label">总工时:</span>
                        <span class="value">{{ currentProjectDetail.totalHours }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">记录数:</span>
                        <span class="value">{{ currentProjectDetail.recordCount }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">平均工时/记录:</span>
                        <span class="value">{{ formatNumber(currentProjectDetail.averageHoursPerRecord) }}</span>
                      </div>
                      <div class="detail-item">
                        <span class="label">加班工时:</span>
                        <span class="value">{{ formatNumber(currentProjectDetail.overtimeHours) }}</span>
                      </div>
                    </div>
                  </div>

                  <!-- 成员工时统计 -->
                  <div class="member-stats">
                    <h3>成员工时统计</h3>
                    <BaseTable
                      class="desktop-stats-table"
                      :data="memberStats"
                      :columns="memberDetailColumns"
                      :show-pagination="false"
                      :max-height="300"
                      stripe
                    />
                    <section class="mobile-stats-cards" aria-label="项目成员工时统计">
                      <article v-for="row in memberStats" :key="row.userId || row.id || row.username" class="mobile-stats-card">
                        <h4>{{ row.realName || row.username }}</h4>
                        <p v-if="row.realName && row.username">{{ row.username }}</p>
                        <dl><dt>总工时</dt><dd>{{ formatNumber(row.totalHours) }}</dd><dt>记录数</dt><dd>{{ row.recordCount }}</dd><dt>占比</dt><dd>{{ row.percentage }}</dd></dl>
                      </article>
                    </section>
                  </div>
                </div>
              </el-dialog>
            </div>
          </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 日历填写对话框 -->
    <el-dialog
      v-model="calendarDialogVisible"
      title="日历填写工时"
      width="650px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div v-loading="calendarLoading" class="calendar-fill-container">
        <div class="calendar-header">
          <div class="member-info">
            <span class="label">成员：</span>
            <span class="value">{{ calendarMember?.realName || calendarMember?.username }}</span>
          </div>
          <div class="fill-hours-input">
            <span class="label">工时：</span>
            <el-input-number
              v-model="calendarFillHours"
              :min="0"
              :max="8"
              :step="1"
              :precision="0"
              size="small"
              style="width: 80px"
            />
            <span class="unit">h/天</span>
          </div>
          <div class="selected-info">
            已选 <span class="count">{{ selectedDates.length }}</span> 天
          </div>
        </div>

        <div class="calendar-tips">
          <span class="tip-text">💡 点击日期选择/取消，灰色为不可选</span>
        </div>

        <el-calendar v-model="calendarValue" class="custom-calendar">
          <template #date-cell="{ data }">
            <el-tooltip
              :content="getDateOccupationTooltip(data.day)"
              placement="top"
              :disabled="!shouldShowTooltip(data.day)"
              raw-content
            >
              <div
                :class="[
                  'calendar-day',
                  {
                    'is-selected': isDateSelected(data.day),
                    'is-disabled': isDateDisabled(data.day),
                    'is-workday': isDateWorkday(data.day),
                    'is-in-range': isDateInRange(data.day)
                  }
                ]"
                @click="toggleDateSelection(data.day)"
              >
                <div class="day-number">{{ data.day.split('-')[2] }}</div>
                <div v-if="getDateAvailableHours(data.day) < 8 && getDateAvailableHours(data.day) > 0" class="available-hours">
                  {{ getDateAvailableHours(data.day) }}h
                </div>
              </div>
            </el-tooltip>
          </template>
        </el-calendar>
      </div>

      <template #footer>
        <el-button @click="calendarDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmCalendarFill" :disabled="selectedDates.length === 0">
          确认填写 ({{ selectedDates.length }}天)
        </el-button>
      </template>
    </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { APP_CONFIG } from '../utils/config.js'
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import api from '../utils/axios.js'
import optimizedApi from '../utils/optimizedApi.js'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { ArrowDown, Download, InfoFilled } from '@element-plus/icons-vue'
import BaseTable from '@/components/BaseTable.vue'
import { useMobileDisclosure } from '@/composables/useMobileDisclosure'

const projectStatsColumns = [
  { type: 'index', label: '序号', width: 60, fixed: 'left' },
  { prop: 'projectName', label: '项目名称', minWidth: 250, showOverflowTooltip: true },
  { prop: 'totalHours', label: '总工时', width: 120, align: 'center', sortable: true },
  { prop: 'percentage', label: '占比', width: 120, align: 'center', sortable: true },
  { prop: 'action', label: '操作', width: 120, align: 'center', fixed: 'right', slot: 'action' }
]

const memberStatsColumns = [
  { type: 'index', label: '序号', width: 60, fixed: 'left' },
  { prop: 'username', label: '用户名', minWidth: 120, showOverflowTooltip: true },
  { prop: 'realName', label: '姓名', minWidth: 120, showOverflowTooltip: true },
  { prop: 'totalHours', label: '总工时', width: 110, align: 'center', sortable: true },
  { prop: 'projectCount', label: '项目数', width: 110, align: 'center', sortable: true },
  { prop: 'recordCount', label: '记录数', width: 110, align: 'center', sortable: true },
  { prop: 'averageHours', label: '平均工时/记录', width: 140, align: 'center', sortable: true },
  { prop: 'percentage', label: '总占比', width: 120, align: 'center' },
  { prop: 'action', label: '操作', width: 120, align: 'center', fixed: 'right', slot: 'action' }
]

const memberProjectColumns = [
  { type: 'index', label: '序号', width: 60, fixed: 'left' },
  { prop: 'projectName', label: '项目名称', minWidth: 250, showOverflowTooltip: true },
  { prop: 'totalHours', label: '工时', width: 120, align: 'center', sortable: true },
  { prop: 'recordCount', label: '记录数', width: 120, align: 'center', sortable: true },
  { prop: 'averageHours', label: '平均工时/记录', width: 150, align: 'center', sortable: true },
  { prop: 'percentage', label: '占比', width: 120, align: 'center' }
]

const memberDetailColumns = [
  { type: 'index', label: '序号', width: 60, fixed: 'left' },
  { prop: 'username', label: '用户名', minWidth: 120, showOverflowTooltip: true },
  { prop: 'realName', label: '姓名', minWidth: 120, showOverflowTooltip: true },
  { prop: 'totalHours', label: '总工时', width: 120, align: 'center', sortable: true },
  { prop: 'recordCount', label: '记录数', width: 120, align: 'center', sortable: true },
  { prop: 'averageHours', label: '平均工时/记录', width: 150, align: 'center', sortable: true },
  { prop: 'percentage', label: '占比', width: 120, align: 'center' }
]

const activeTab = ref('batch')
const userStore = useUserStore()
const currentUser = ref(userStore.user)
const managedProjects = ref([])
const allProjects = ref([])
const showAllProjects = ref(false)
const displayProjects = ref([])
const batchDateRange = ref([])
const batchDates = ref([])
const batchLoading = ref(false)
const {
  isExpanded: isMobileProjectExpanded,
  toggle: toggleMobileProject
} = useMobileDisclosure()

// ========== 日历填写相关 ==========
const calendarDialogVisible = ref(false)
const calendarLoading = ref(false)
const calendarMember = ref(null)
const calendarProjectId = ref(null)
const calendarValue = ref(new Date())
const calendarFillHours = ref(8) // 默认填写8小时
const selectedDates = ref([]) // 已选择的日期列表
const dateAvailableHoursMap = ref(new Map()) // 日期可用工时映射
const hiddenProjectsHoursMap = ref(new Map()) // 未展示项目的工时映射
const dateProjectDetailsMap = ref(new Map()) // 日期项目占用详情映射：date -> [{projectName, hours}]

// ========== 性能优化：日期显示模式 ==========
const dateDisplayMode = ref('all') // 默认展示筛选时间段内全部日期
const visibleDateCount = 7 // 按周模式每页显示7天
const datePageIndex = ref(0) // 当前日期页索引
const projectPage = ref(1)
const projectPageSize = 5
const projectKeyword = ref('')
const isMobileViewport = ref(window.innerWidth < 768)
let batchLoadSequence = 0

// 计算可见日期
const visibleDates = computed(() => {
  if (dateDisplayMode.value === 'all') {
    return batchDates.value // 显示所有日期
  }
  // 按周分页模式
  const start = datePageIndex.value * visibleDateCount
  return batchDates.value.slice(start, start + visibleDateCount)
})

// 计算总日期页数
const totalDatePages = computed(() => {
  return Math.ceil(batchDates.value.length / visibleDateCount)
})

// 切换日期显示模式
const toggleDateDisplayMode = () => {
  if (dateDisplayMode.value === 'all') {
    dateDisplayMode.value = 'week'
    datePageIndex.value = 0
  } else {
    dateDisplayMode.value = 'all'
  }
}

const filteredProjects = computed(() => {
  const keyword = projectKeyword.value.trim().toLocaleLowerCase()
  if (!keyword) return displayProjects.value
  return displayProjects.value.filter((project) =>
    (project.name || '').toLocaleLowerCase().includes(keyword)
  )
})

const visibleProjects = computed(() => {
  const start = (projectPage.value - 1) * projectPageSize
  return filteredProjects.value.slice(start, start + projectPageSize)
})

// 统计报表相关数据
const statsDateRange = ref([])
const showAllProjectsStats = ref(false) // 是否显示所有项目统计
const statsLoading = ref(false)
const overallStats = ref({
  totalHours: 0,
  recordCount: 0,
  averageHoursPerRecord: 0,
  overtimeHours: 0,
  workload: 0
})
const projectsStats = ref([])
const projectDetailVisible = ref(false)
const projectDetailLoading = ref(false)
const currentProjectDetail = ref({})
const memberStats = ref([])
const allMemberStats = ref([])
const memberStatsAggregated = ref([])

// 人员详情相关
const memberDetailVisible = ref(false)
const memberDetailLoading = ref(false)
const currentMemberDetail = ref({})
const memberProjectStats = ref([])

// 工作日缓存
const workdayCache = ref(new Map())
// 存储原始工时数据，用于对比变更
const originalWorkTimeData = ref(new Map())

// 单一加载入口：后端只返回项目、成员、工时和工作日 DTO，避免实体图和重复请求。
const loadBatchFillData = async (scope = showAllProjects.value) => {
  if (!currentUser.value?.id) currentUser.value = userStore.user
  if (!currentUser.value?.id || batchDateRange.value?.length !== 2) return

  const requestSequence = ++batchLoadSequence
  batchLoading.value = true
  try {
    const response = await api.get('/api/worktime/batch/fill-data', {
      params: {
        managerId: currentUser.value.id,
        startDate: batchDateRange.value[0],
        endDate: batchDateRange.value[1],
        showAllProjects: scope
      }
    })
    if (requestSequence !== batchLoadSequence) return

    const payload = response.data?.data || response.data || {}
    const projects = payload.projects || []
    const recordsByMember = new Map()
    ;(payload.workTimeData || []).forEach((record) => {
      const key = `${record.projectId}_${record.userId}`
      if (!recordsByMember.has(key)) recordsByMember.set(key, {})
      recordsByMember.get(key)[record.date] = record.hours || 0
    })

    originalWorkTimeData.value = new Map()
    displayProjects.value = projects.map((project) => ({
      ...project,
      members: (project.members || []).map((member) => {
        const hours = {}
        const originalHours = {}
        const recordHours = recordsByMember.get(`${project.id}_${member.id}`) || {}
        batchDates.value.forEach((date) => {
          hours[date] = recordHours[date] || 0
          originalHours[date] = hours[date]
        })
        originalWorkTimeData.value.set(`${project.id}_${member.id}`, originalHours)
        return { ...member, hours }
      })
    }))
    workdayCache.value.set(
      `${batchDateRange.value[0]}_${batchDateRange.value[1]}`,
      new Set(payload.workdays || [])
    )
    if (scope) allProjects.value = projects
    else managedProjects.value = projects
    projectPage.value = 1
    rebuildCrossProjectCache()
  } catch (error) {
    if (requestSequence === batchLoadSequence) {
      console.error('加载批量工时数据失败:', error)
      ElMessage.error('加载批量工时数据失败: ' + (error.response?.data?.message || error.message))
    }
  } finally {
    if (requestSequence === batchLoadSequence) batchLoading.value = false
  }
}

// 获取项目经理管理的项目列表
const fetchManagedProjects = () => loadBatchFillData(false)

// 获取所有项目列表
const fetchAllProjects = () => loadBatchFillData(true)

const updateDisplayProjects = () => loadBatchFillData(showAllProjects.value)

// 切换显示所有项目或仅管理的项目
const onShowAllProjectsChange = (value) => {
  console.log('切换项目显示模式:', value ? '所有项目' : '我管理的项目')

  if (value && allProjects.value.length === 0) {
    // 如果切换到显示所有项目，但还没有获取过所有项目列表，则获取
    fetchAllProjects()
  } else {
    // 否则直接更新显示的项目列表
    updateDisplayProjects()
  }
}

// 刷新项目数据
const refreshProjects = () => {
  if (showAllProjects.value) {
    fetchAllProjects()
  } else {
    fetchManagedProjects()
  }
}

// 初始化批量日期范围
const initBatchDateRange = () => {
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

}

// 生成批量表格
const generateBatchTable = async () => {
  console.log('generateBatchTable 被调用，日期范围:', batchDateRange.value)

  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    console.warn('批量填写日期范围无效:', batchDateRange.value)
    ElMessage.warning('请选择日期范围')
    return
  }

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
      batchLoading.value = false
      return
    }

    if (startDate > endDate) {
      console.error('开始日期晚于结束日期:', startDate, endDate)
      ElMessage.warning('开始日期不能晚于结束日期')
      batchLoading.value = false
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

    datePageIndex.value = 0
    await loadBatchFillData(showAllProjects.value)
  } catch (error) {
    console.error('生成批量表格失败:', error)
    ElMessage.error('生成批量表格失败: ' + error.message)
    batchLoading.value = false
  }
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

const loadSubmittedWorkTime = () => loadBatchFillData(showAllProjects.value)

// 提交指定项目的工时记录
const submitProjectTimeRecords = async (projectId) => {
  if (!projectId) {
    ElMessage.warning('项目ID无效')
    return
  }

  // 查找项目
  const project = displayProjects.value.find((p) => p.id === projectId)
  if (!project) {
    ElMessage.warning('找不到指定的项目')
    return
  }

  const records = []
  let changedCount = 0
  let deletedCount = 0

  project.members.forEach((member) => {
    const userId = member.id
    const userKey = `${projectId}_${userId}`
    const originalData = originalWorkTimeData.value.get(userKey) || {}

    Object.entries(member.hours).forEach(([date, currentHours]) => {
      const originalHours = originalData[date] || 0

      // 检查是否有变化（包括从有工时改为0工时的情况）
      if (currentHours !== originalHours) {
        changedCount++

        if (currentHours === 0) {
          deletedCount++
        }

        records.push({
          project: { id: projectId },
          user: { id: member.id },
          date,
          hours: currentHours,
          workType: '开发', // 默认值，可根据需求调整
          description: '项目经理批量填写',
          approved: true // 项目经理填写的工时自动审批通过
        })
      }
    })
  })

  console.log('项目工时变更统计:', {
    projectId,
    totalChanges: changedCount,
    recordsToSubmit: records.length,
    deletedRecords: deletedCount,
    members: project.members.length
  })

  if (records.length === 0) {
    ElMessage.info('该项目没有工时变更，无需提交')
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

  const confirmMessage = `项目「${project.name}」检测到 ${changedCount} 条工时变更：${changeInfo.join('，')}。确认提交吗？`

  try {
    // 检查项目成员是否有任何日期超过8小时
    const memberDailyTotals = {}

    // 计算所有成员跨项目的每日总工时
    project.members.forEach((member) => {
      const memberId = member.id
      batchDates.value.forEach((date) => {
        const dailyTotal = getMemberDailyHours(memberId, date)
        if (dailyTotal > 0) {
          if (!memberDailyTotals[memberId]) {
            memberDailyTotals[memberId] = {}
          }
          memberDailyTotals[memberId][date] = dailyTotal
        }
      })
    })

    // 检查是否有成员在某日超过8小时
    const overLimitMembers = []
    Object.entries(memberDailyTotals).forEach(([memberId, dates]) => {
      Object.entries(dates).forEach(([date, total]) => {
        if (total > 8) {
          const member = project.members.find((m) => m.id === parseInt(memberId))
          const memberName = member?.realName || member?.username || '未知成员'
          overLimitMembers.push(`${memberName}在${date}(${total}h)`)
        }
      })
    })

    if (overLimitMembers.length > 0) {
      ElMessage.error(`以下成员跨项目总工时超过8小时：${overLimitMembers.join('、')}，请调整后再提交`)
      return
    }

    await ElMessageBox.confirm(confirmMessage, '确认提交', {
      confirmButtonText: '确认提交',
      cancelButtonText: '取消',
      type: 'info'
    })

    batchLoading.value = true
    await api.post('/api/worktime/batch', records)
    ElMessage.success(`项目「${project.name}」成功提交 ${changedCount} 条工时变更`)
    // 加载已提交的工时数据，更新原始数据记录
    await loadSubmittedWorkTime()
  } catch (error) {
    if (error === 'cancel') {
      return
    }
    console.error('批量提交工时失败:', error)
    ElMessage.error('批量提交工时失败: ' + error.message)
  } finally {
    batchLoading.value = false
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
    return [new Date(), new Date()]
  }
}

const formatDateLabel = (dateStr) => {
  const [, month, day] = dateStr.split('-')
  return `${month}/${day}`
}

const calculateTotalHours = (hoursObj) => {
  return Object.values(hoursObj).reduce((sum, val) => sum + (val || 0), 0)
}

// ========== 性能优化：使用缓存Map避免重复计算 ==========
// 成员跨项目工时缓存：memberId -> { total, dailyHours: { date -> hours } }
const memberCrossProjectCache = ref(new Map())

// 重建跨项目工时缓存（在数据变化时调用）
const rebuildCrossProjectCache = () => {
  const cache = new Map()
  
  displayProjects.value.forEach((project) => {
    project.members.forEach((member) => {
      if (!cache.has(member.id)) {
        cache.set(member.id, { total: 0, dailyHours: {} })
      }
      const memberCache = cache.get(member.id)
      
      Object.entries(member.hours).forEach(([date, hours]) => {
        const h = hours || 0
        memberCache.total += h
        memberCache.dailyHours[date] = (memberCache.dailyHours[date] || 0) + h
      })
    })
  })
  
  memberCrossProjectCache.value = cache
}

// 计算成员跨项目每天的总工时（使用缓存）
const getMemberDailyHours = (memberId, date) => {
  const cache = memberCrossProjectCache.value.get(memberId)
  return cache?.dailyHours[date] || 0
}

// 获取成员跨项目的最高单日工时（使用缓存）
const getMaxDailyHours = (memberId) => {
  const cache = memberCrossProjectCache.value.get(memberId)
  if (!cache) return 0
  return Math.max(0, ...Object.values(cache.dailyHours))
}

// 获取成员跨所有项目的工时总合计（使用缓存）
const getMemberCrossProjectTotal = (memberId) => {
  const cache = memberCrossProjectCache.value.get(memberId)
  return cache?.total || 0
}

// 更新单个成员的缓存（工时变化时增量更新）
const updateMemberCache = (memberId, date, oldHours, newHours) => {
  const cache = memberCrossProjectCache.value.get(memberId)
  if (cache) {
    const diff = (newHours || 0) - (oldHours || 0)
    cache.total += diff
    cache.dailyHours[date] = (cache.dailyHours[date] || 0) + diff
  }
}

// 获取每日总工时的样式类
const getDailyTotalClass = (memberId) => {
  const maxHours = getMaxDailyHours(memberId)
  if (maxHours > 8) {
    return 'daily-total-over'
  } else if (maxHours === 8) {
    return 'daily-total-full'
  } else if (maxHours >= 6) {
    return 'daily-total-high'
  }
  return 'daily-total-normal'
}

const validateHours = (value) => {
  if (value < 0) return 0
  if (value > 8) return 8
  return value
}

// 验证成员每天总工时不超过8小时（跨项目）
const validateMemberDailyHours = (date, newHours, memberId, currentProjectId) => {
  console.log('验证成员每天总工时:', { date, newHours, memberId, currentProjectId })

  // 计算该成员在指定日期跨所有项目的总工时
  let totalHours = 0

  displayProjects.value.forEach((project) => {
    const member = project.members.find((m) => m.id === memberId)
    if (member) {
      if (project.id === currentProjectId) {
        // 当前项目使用新的工时值
        totalHours += newHours || 0
      } else {
        // 其他项目使用现有工时值
        totalHours += member.hours[date] || 0
      }
    }
  })

  console.log(`成员 ${memberId} 在 ${date} 的跨项目总工时: ${totalHours}`)

  // 如果总工时超过8小时，显示警告并调整
  if (totalHours > 8) {
    // 找到成员的姓名用于显示
    const currentProject = displayProjects.value.find((p) => p.id === currentProjectId)
    const member = currentProject?.members.find((m) => m.id === memberId)
    const memberName = member?.realName || member?.username || '该成员'

    ElMessage.warning(`${memberName} 在 ${date} 当天跨项目总工时不能超过8小时，当前总计：${totalHours}小时`)

    // 计算该成员在其他项目的工时总和
    const otherProjectsHours = totalHours - (newHours || 0)
    const maxAllowedHours = Math.max(0, 8 - otherProjectsHours)

    console.log(`其他项目工时: ${otherProjectsHours}, 当前项目最大允许: ${maxAllowedHours}`)

    // 调整当前项目的工时
    if (member) {
      member.hours[date] = maxAllowedHours
      ElMessage.info(`已调整 ${memberName} 在当前项目的工时为 ${maxAllowedHours} 小时，使当天总计不超过8小时`)
    }

    return maxAllowedHours
  }

  return newHours
}

const getCellClass = ({ columnIndex }) => {
  if (columnIndex > 2 && columnIndex < visibleDates.value.length + 3) {
    const date = visibleDates.value[columnIndex - 3]
    const day = new Date(date).getDay()

    // 检查是否在工作日缓存中
    if (batchDateRange.value && batchDateRange.value.length === 2) {
      const cacheKey = `${batchDateRange.value[0]}_${batchDateRange.value[1]}`
      const workdaySet = workdayCache.value.get(cacheKey)
      if (workdaySet) {
        const isWorkday = workdaySet.has(date)
        if (!isWorkday) {
          return 'non-workday-cell' // 非工作日样式
        }
      }
    }

    // 周末样式（作为备用）
    if (day === 0 || day === 6) {
      return 'weekend-cell'
    }
  }
  return ''
}

const onBatchDateRangeChange = async (range) => {
  if (range && range.length === 2) {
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

      batchDateRange.value = range

      await generateBatchTable()
    } catch (error) {
      console.error('处理日期范围时出错:', error)
      ElMessage.error('处理日期范围时出错: ' + error.message)
    }
  }
}

// 统计报表相关方法
const initStatsDateRange = () => {
  console.log('初始化统计日期范围')

  // 获取默认日期范围
  const defaultRange = getDefaultDateRange()

  if (defaultRange && defaultRange.length === 2) {
    statsDateRange.value = defaultRange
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

    statsDateRange.value = [
      `${startYear}-${String(startMonth).padStart(2, '0')}-25`,
      `${endYear}-${String(endMonth).padStart(2, '0')}-24`
    ]
  }
}

const onStatsDateRangeChange = (range) => {
  if (range && range.length === 2) {
    statsDateRange.value = range
    fetchProjectsStats()
  }
}

// 切换统计项目范围
const onStatsProjectScopeChange = (showAll) => {
  console.log('切换统计项目范围:', showAll ? '所有项目' : '我管理的项目')
  fetchProjectsStats()
}

// 获取项目经理管理的所有项目的工时统计数据
const fetchProjectsStats = async () => {
  if (!currentUser.value || !currentUser.value.id) {
    ElMessage.warning('未获取到当前用户信息')
    return
  }

  if (!statsDateRange.value || statsDateRange.value.length !== 2) {
    ElMessage.warning('请选择日期范围')
    return
  }

  try {
    statsLoading.value = true

    // 根据选择的范围获取项目列表
    if (showAllProjectsStats.value) {
      // 获取所有项目列表
      if (allProjects.value.length === 0) {
        await fetchAllProjects()
      }

      if (allProjects.value.length === 0) {
        ElMessage.warning('未找到任何项目')
        statsLoading.value = false
        return
      }
    } else {
      // 获取项目经理管理的项目列表
      if (managedProjects.value.length === 0) {
        await fetchManagedProjects()
      }

      if (managedProjects.value.length === 0) {
        ElMessage.warning('未找到您管理的项目')
        statsLoading.value = false
        return
      }
    }

    // 获取所有项目的工时统计数据
    const startDate = statsDateRange.value[0]
    const endDate = statsDateRange.value[1]

    // 构建查询参数
    const params = {
      startDate,
      endDate,
      _t: new Date().getTime() // 添加时间戳参数，避免浏览器缓存
    }

    // 使用统一的综合统计API，消除N+1查询问题
    const response = await api.get('/api/worktime/unified/stats', { params })

    // 处理返回的数据
    let stats = {}
    if (response.data && response.data.data) {
      stats = response.data.data
    } else if (response.data) {
      stats = response.data
    }

    // 处理统一API的项目工时数据 - 直接使用projects字段（保持原有格式兼容）
    const projectHours = stats.projects || {}

    // 根据选择的范围确定要统计的项目
    const targetProjects = showAllProjectsStats.value ? allProjects.value : managedProjects.value
    const targetProjectIds = targetProjects.map((p) => p.id)

    // 只保留目标项目的工时数据
    const targetProjectHours = {}
    let targetTotalHours = 0

    // 从所有项目中筛选出目标项目，并计算总工时
    Object.entries(projectHours).forEach(([projectId, hours]) => {
      const projectIdNum = parseInt(projectId)
      if (targetProjectIds.includes(projectIdNum)) {
        targetProjectHours[projectId] = hours
        targetTotalHours += hours
      }
    })

    // 构建项目统计数据
    projectsStats.value = Object.entries(targetProjectHours).map(([projectId, hours]) => {
      const project = targetProjects.find((p) => p.id === parseInt(projectId)) || { name: '未知项目' }
      return {
        projectId: parseInt(projectId),
        projectName: project.name,
        totalHours: hours,
        percentage: targetTotalHours > 0 ? ((hours / targetTotalHours) * 100).toFixed(2) + '%' : '0%'
      }
    })

    // 按工时降序排序
    projectsStats.value.sort((a, b) => b.totalHours - a.totalHours)

    // 更新总体统计数据，包含目标范围的项目
    let targetRecordCount = 0
    let targetOvertimeHours = 0
    let targetAverageHoursPerRecord = 0
    let targetWorkload = 0

    // 从统一API响应中获取项目统计数据，无需循环调用
    const targetProjectStatsData = stats.projectStats || []
    
    // 过滤出目标项目的统计数据
    const targetProjectStats = targetProjectStatsData.filter(stat => 
      targetProjectIds.includes(stat.projectId)
    )
    
    // 累加目标项目的统计数据
    for (const stat of targetProjectStats) {
      targetRecordCount += stat.recordCount || 0
      targetOvertimeHours += stat.overtimeHours || 0
      if (stat.workload) {
        targetWorkload += stat.workload
      }
    }

    // 计算平均工时/记录
    targetAverageHoursPerRecord = targetRecordCount > 0 ? targetTotalHours / targetRecordCount : 0

    // 计算平均工作负荷
    targetWorkload = targetProjects.length > 0 ? targetWorkload / targetProjects.length : 0

    // 更新总体统计数据
    overallStats.value = {
      totalHours: targetTotalHours,
      recordCount: targetRecordCount,
      averageHoursPerRecord: targetAverageHoursPerRecord,
      overtimeHours: targetOvertimeHours,
      workload: targetWorkload
    }

    console.log('获取到项目统计数据:', projectsStats.value)
    console.log('更新后的总体统计数据:', overallStats.value)

    // 获取所有目标项目的成员工时统计（一次请求，避免 N+1）
    allMemberStats.value = []
    try {
      const projectIds = targetProjectIds
      const batchResp = await optimizedApi.getProjectUserStatsBatch(projectIds, startDate, endDate)
      const data = batchResp?.data || []

      // 为计算占比先按项目汇总总工时
      const projectTotals = {}
      data.forEach(row => {
        const pid = Number(row.projectId)
        projectTotals[pid] = (projectTotals[pid] || 0) + (row.totalHours || 0)
      })

      // 映射为前端需要的结构
      const projectMap = Object.fromEntries(targetProjects.map(p => [p.id, p]))
      allMemberStats.value = data
        .filter(row => targetProjectIds.includes(Number(row.projectId)))
        .map(row => {
          const pid = Number(row.projectId)
          const totalHours = row.totalHours || 0
          const recordCount = row.recordCount || 0
          const pct = projectTotals[pid] > 0 ? ((totalHours / projectTotals[pid]) * 100).toFixed(2) + '%' : '0%'
          return {
            projectId: pid,
            projectName: projectMap[pid]?.name || '未知项目',
            userId: row.userId,
            username: row.username,
            realName: row.realName || row.username,
            totalHours,
            recordCount,
            averageHours: recordCount > 0 ? (totalHours / recordCount).toFixed(2) : '0',
            percentage: pct
          }
        })

      // 按工时降序排序
      allMemberStats.value.sort((a, b) => b.totalHours - a.totalHours)

      // 聚合生成按人员统计的数据
      aggregateMemberStats()

      console.log('获取到所有项目成员工时统计数据(批量):', allMemberStats.value)
    } catch (error) {
      console.error('批量获取项目成员工时统计失败:', error)
    }
  } catch (error) {
    console.error('获取项目统计数据失败:', error)
    ElMessage.error('获取项目统计数据失败: ' + error.message)
  } finally {
    statsLoading.value = false
  }
}

// 查看项目详情
const viewProjectDetail = async (projectId) => {
  if (!projectId) return

  try {
    projectDetailLoading.value = true
    projectDetailVisible.value = true

    // 获取项目详情
    const project = managedProjects.value.find((p) => p.id === projectId) || { name: '未知项目' }

    // 获取项目工时统计数据
    const startDate = statsDateRange.value[0]
    const endDate = statsDateRange.value[1]

    // 使用统一的综合统计API，添加项目过滤参数
    const response = await api.get('/api/worktime/unified/stats', {
      params: {
        startDate,
        endDate,
        projectId: projectId,
        _t: new Date().getTime() // 添加时间戳参数，避免浏览器缓存
      }
    })

    // 处理返回的数据
    let stats = {}
    if (response.data && response.data.data) {
      stats = response.data.data
    } else if (response.data) {
      stats = response.data
    }

    // 更新项目详情数据
    currentProjectDetail.value = {
      projectId,
      projectName: project.name,
      totalHours: stats.totalHours || 0,
      recordCount: stats.recordCount || 0,
      averageHoursPerRecord: stats.averageHoursPerRecord || 0,
      overtimeHours: stats.overtimeHours || 0
    }

    // 获取项目成员列表
    const membersResponse = await api.get(`/api/projects/${projectId}/members`)
    const members = membersResponse.data || []

    // 获取项目工时记录
    const recordsResponse = await api.get('/api/worktime/project/range', {
      params: {
        projectId,
        startDate,
        endDate,
        size: 1000, // 设置较大的分页大小，确保能获取到所有记录
        _t: new Date().getTime() // 添加时间戳参数，避免浏览器缓存
      }
    })

    // 处理返回的数据
    let workTimeRecords = []
    if (Array.isArray(recordsResponse.data)) {
      workTimeRecords = recordsResponse.data
    } else if (recordsResponse.data && recordsResponse.data.content) {
      workTimeRecords = recordsResponse.data.content
    }

    // 按用户分组统计工时
    const userHoursMap = {}
    const userRecordsMap = {}

    workTimeRecords.forEach((record) => {
      const userId = record.user?.id
      if (userId) {
        if (!userHoursMap[userId]) {
          userHoursMap[userId] = 0
          userRecordsMap[userId] = 0
        }
        userHoursMap[userId] += record.hours || 0
        userRecordsMap[userId] += 1
      }
    })

    // 构建成员工时统计数据
    memberStats.value = members.map((member) => {
      const userId = member.id
      const totalHours = userHoursMap[userId] || 0
      const recordCount = userRecordsMap[userId] || 0

      return {
        userId,
        username: member.username,
        realName: member.realName || member.username,
        totalHours,
        recordCount,
        averageHours: recordCount > 0 ? (totalHours / recordCount).toFixed(2) : '0',
        percentage:
          currentProjectDetail.value.totalHours > 0
            ? ((totalHours / currentProjectDetail.value.totalHours) * 100).toFixed(2) + '%'
            : '0%'
      }
    })

    // 按工时降序排序
    memberStats.value.sort((a, b) => b.totalHours - a.totalHours)

    console.log('获取到成员工时统计数据:', memberStats.value)
  } catch (error) {
    console.error('获取项目详情失败:', error)
    ElMessage.error('获取项目详情失败: ' + error.message)
  } finally {
    projectDetailLoading.value = false
  }
}

// 聚合生成按人员统计的数据
const aggregateMemberStats = () => {
  const memberMap = new Map()
  const totalHours = allMemberStats.value.reduce((sum, item) => sum + item.totalHours, 0)

  // 按用户ID聚合数据
  allMemberStats.value.forEach((item) => {
    const userId = item.userId
    if (!memberMap.has(userId)) {
      memberMap.set(userId, {
        userId,
        username: item.username,
        realName: item.realName,
        totalHours: 0,
        projectCount: 0,
        recordCount: 0,
        projects: []
      })
    }

    const member = memberMap.get(userId)
    member.totalHours += item.totalHours
    member.recordCount += item.recordCount
    member.projectCount += 1
    member.projects.push({
      projectId: item.projectId,
      projectName: item.projectName,
      totalHours: item.totalHours,
      recordCount: item.recordCount,
      averageHours: item.averageHours,
      percentage: item.percentage
    })
  })

  // 转换为数组并计算相关统计信息
  memberStatsAggregated.value = Array.from(memberMap.values()).map((member) => {
    const averageHours = member.recordCount > 0 ? (member.totalHours / member.recordCount).toFixed(2) : '0'
    const percentage = totalHours > 0 ? ((member.totalHours / totalHours) * 100).toFixed(2) + '%' : '0%'

    return {
      userId: member.userId,
      username: member.username,
      realName: member.realName,
      totalHours: member.totalHours,
      projectCount: member.projectCount,
      recordCount: member.recordCount,
      averageHours,
      percentage,
      projects: member.projects
    }
  })

  // 按总工时降序排序
  memberStatsAggregated.value.sort((a, b) => b.totalHours - a.totalHours)

  console.log('聚合后的人员统计数据:', memberStatsAggregated.value)
}

// 查看人员详情
const viewMemberDetail = async (member) => {
  if (!member || !member.userId) return

  try {
    memberDetailLoading.value = true
    memberDetailVisible.value = true

    // 设置当前人员详情
    currentMemberDetail.value = {
      userId: member.userId,
      username: member.username,
      realName: member.realName,
      totalHours: member.totalHours,
      projectCount: member.projectCount,
      recordCount: member.recordCount,
      averageHours: member.averageHours
    }

    // 设置该人员的项目工时分布数据
    const memberData = memberStatsAggregated.value.find((m) => m.userId === member.userId)
    if (memberData && memberData.projects) {
      // 为每个项目重新计算占比（基于该人员的总工时）
      memberProjectStats.value = memberData.projects
        .map((project) => ({
          ...project,
          percentage:
            memberData.totalHours > 0 ? ((project.totalHours / memberData.totalHours) * 100).toFixed(2) + '%' : '0%'
        }))
        .sort((a, b) => b.totalHours - a.totalHours)
    } else {
      memberProjectStats.value = []
    }

    console.log('人员详情数据:', currentMemberDetail.value)
    console.log('人员项目工时分布:', memberProjectStats.value)
  } catch (error) {
    console.error('获取人员详情失败:', error)
    ElMessage.error('获取人员详情失败: ' + error.message)
  } finally {
    memberDetailLoading.value = false
  }
}

// 格式化数字，保留两位小数
const formatNumber = (num) => {
  if (num === undefined || num === null) return '0'
  return parseFloat(num).toFixed(2)
}

// 判断当前用户是否是项目的管理者
const isProjectManager = (project) => {
  if (!project || !currentUser.value) return false

  // 检查项目的manager字段
  if (project.manager) {
    if (typeof project.manager === 'object' && project.manager.id) {
      return project.manager.id === currentUser.value.id
    } else if (typeof project.manager === 'number') {
      return project.manager === currentUser.value.id
    }
  }

  // 检查项目的managerId字段
  if (project.managerId) {
    return project.managerId === currentUser.value.id
  }

  // 检查项目是否在managedProjects列表中
  return managedProjects.value.some((p) => p.id === project.id)
}

// 导出工时批量填写Excel
const exportBatchFillData = async () => {
  console.log('导出工时批量填写Excel')
  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    ElMessage.warning('请选择有效的日期范围')
    return
  }

  if (!displayProjects.value || displayProjects.value.length === 0) {
    ElMessage.warning('没有可导出的项目数据')
    return
  }

  batchLoading.value = true
  try {
    const projectsData = displayProjects.value.map((project) => ({
      projectId: project.id,
      projectName: project.name,
      members: project.members.map((member) => ({
        userId: member.id,
        username: member.username,
        realName: member.realName,
        hours: member.hours
      }))
    }))

    const payload = {
      startDate: batchDateRange.value[0],
      endDate: batchDateRange.value[1],
      projectsData
    }

    console.log('Export payload:', payload)

    const response = await api.post('/api/export/batch-fill', payload, {
      responseType: 'blob' // Important for file download
    })

    const blob = new Blob([response.data], { type: response.headers['content-type'] })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    // Extract filename from content-disposition header if available
    const contentDisposition = response.headers['content-disposition']
    let filename = 'batch_fill_export.xlsx' // Default filename
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?(.+)"?/)
      if (filenameMatch && filenameMatch.length > 1) {
        filename = filenameMatch[1]
      }
    }
    link.setAttribute('download', filename)
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)

    ElMessage.success('成功导出批量填写数据')
  } catch (error) {
    console.error('导出工时批量填写Excel失败:', error)
    ElMessage.error('导出工时批量填写Excel失败: ' + (error.response?.data?.message || error.message))
  } finally {
    batchLoading.value = false
  }
}

// 导出统计报表Excel
const exportStatisticalReportData = async () => {
  console.log('导出统计报表Excel')
  if (!statsDateRange.value || statsDateRange.value.length !== 2) {
    ElMessage.warning('请选择有效的日期范围')
    return
  }

  statsLoading.value = true
  try {
    const params = {
      startDate: statsDateRange.value[0],
      endDate: statsDateRange.value[1]
    }

    const response = await api.get('/api/export/statistical-report', {
      params,
      responseType: 'blob' // Important for file download
    })

    const blob = new Blob([response.data], { type: response.headers['content-type'] })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    // Extract filename from content-disposition header if available
    const contentDisposition = response.headers['content-disposition']
    let filename = 'statistical_report_export.xlsx' // Default filename
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?(.+)"?/)
      if (filenameMatch && filenameMatch.length > 1) {
        filename = filenameMatch[1]
      }
    }
    link.setAttribute('download', filename)
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)

    ElMessage.success('成功导出统计报表数据')
  } catch (error) {
    console.error('导出统计报表Excel失败:', error)
    ElMessage.error('导出统计报表Excel失败: ' + (error.response?.data?.message || error.message))
  } finally {
    statsLoading.value = false
  }
}

// 一键填写成员工时（前端优先 + 后端校验：结合已展示数据和未展示项目数据）
const quickFillMemberRow = async (member, projectId) => {
  const memberName = member.realName || member.username
  console.log('一键填写成员工时:', memberName, '项目ID:', projectId)
  
  if (!batchDates.value || batchDates.value.length === 0) {
    ElMessage.warning('没有可填写的日期')
    return
  }

  if (!batchDateRange.value || batchDateRange.value.length !== 2) {
    ElMessage.warning('日期范围无效')
    return
  }

  try {
    batchLoading.value = true
    
    // 1. 收集当前页面已展示项目的ID
    const displayedProjectIds = displayProjects.value.map(p => p.id)
    
    // 2. 调用后端API获取该用户在【未展示项目】的每日工时总计
    // 排除所有已展示的项目，只获取未展示项目的数据
    const response = await api.get(`/api/worktime/user/${member.id}/daily-totals`, {
      params: {
        startDate: batchDateRange.value[0],
        endDate: batchDateRange.value[1],
        excludeProjectIds: displayedProjectIds.join(',') // 排除所有已展示项目
      }
    })

    // 解析后端返回的【未展示项目】每日工时数据
    let hiddenProjectsDailyHours = {}
    if (response.data && response.data.data) {
      hiddenProjectsDailyHours = response.data.data
    }

    console.log('用户在未展示项目的每日工时:', hiddenProjectsDailyHours)

    let filledCount = 0
    let skippedCount = 0
    
    // 遍历所有日期，只填写工作日
    batchDates.value.forEach((date) => {
      if (isWorkdayForDate(date)) {
        // 3. 计算前端已展示项目（排除当前项目）的当日工时
        let displayedOtherHours = 0
        displayProjects.value.forEach((project) => {
          if (project.id !== projectId) {
            const projectMember = project.members.find((m) => m.id === member.id)
            if (projectMember) {
              displayedOtherHours += projectMember.hours[date] || 0
            }
          }
        })
        
        // 4. 获取后端返回的未展示项目当日工时
        const hiddenHours = hiddenProjectsDailyHours[date] || 0
        
        // 5. 总的其他项目工时 = 前端已展示 + 后端未展示
        const totalOtherHours = displayedOtherHours + hiddenHours
        
        // 6. 计算当前项目可以填写的最大工时（保证总工时不超过8小时）
        const maxAllowedHours = Math.max(0, 8 - totalOtherHours)
        
        if (maxAllowedHours > 0) {
          member.hours[date] = maxAllowedHours
          filledCount++
          
          if (maxAllowedHours < 8) {
            console.log(`${date}: 已展示项目${displayedOtherHours}h + 未展示项目${hiddenHours}h = ${totalOtherHours}h，本项目填写${maxAllowedHours}h`)
          }
        } else {
          skippedCount++
          console.log(`${date}: 总工时已满${totalOtherHours}h，跳过`)
        }
      }
    })
    
    // 更新跨项目缓存
    rebuildCrossProjectCache()
    
    if (filledCount > 0) {
      let msg = `已为 "${memberName}" 填写 ${filledCount} 个工作日的工时`
      if (skippedCount > 0) {
        msg += `，${skippedCount} 天因工时已满而跳过`
      }
      ElMessage.success(msg)
    } else {
      ElMessage.info(`"${memberName}" 没有可填写的工作日或当天工时已满`)
    }
  } catch (error) {
    console.error('一键填写失败:', error)
    ElMessage.error('一键填写失败: ' + (error.response?.data?.message || error.message))
  } finally {
    batchLoading.value = false
  }
}

// ========== 日历填写相关方法 ==========

// 打开日历填写对话框
const openCalendarFill = async (member, projectId) => {
  calendarMember.value = member
  calendarProjectId.value = projectId
  calendarFillHours.value = 8
  selectedDates.value = []
  dateAvailableHoursMap.value.clear()
  hiddenProjectsHoursMap.value.clear()
  
  calendarDialogVisible.value = true
  
  // 加载数据
  await loadCalendarData()
}

// 加载日历数据（计算每天可用工时）
const loadCalendarData = async () => {
  if (!calendarMember.value || !batchDateRange.value || batchDateRange.value.length !== 2) {
    return
  }

  try {
    calendarLoading.value = true
    
    // 收集已展示项目ID
    const displayedProjectIds = displayProjects.value.map(p => p.id)
    
    // 并行获取：1. 未展示项目的每日工时总计  2. 未展示项目的详细分布
    const [totalsResponse, detailsResponse] = await Promise.all([
      api.get(`/api/worktime/user/${calendarMember.value.id}/daily-totals`, {
        params: {
          startDate: batchDateRange.value[0],
          endDate: batchDateRange.value[1],
          excludeProjectIds: displayedProjectIds.join(',')
        }
      }),
      api.get(`/api/worktime/user/${calendarMember.value.id}/daily-project-details`, {
        params: {
          startDate: batchDateRange.value[0],
          endDate: batchDateRange.value[1],
          excludeProjectIds: displayedProjectIds.join(',')
        }
      })
    ])

    let hiddenHours = {}
    if (totalsResponse.data && totalsResponse.data.data) {
      hiddenHours = totalsResponse.data.data
    }

    let hiddenProjectDetails = {}
    if (detailsResponse.data && detailsResponse.data.data) {
      hiddenProjectDetails = detailsResponse.data.data
    }

    // 计算每天的可用工时和项目占用详情
    batchDates.value.forEach((date) => {
      const projectDetails = []
      
      // 1. 收集前端已展示项目（排除当前项目）的工时
      let displayedOtherHours = 0
      displayProjects.value.forEach((project) => {
        if (project.id !== calendarProjectId.value) {
          const projectMember = project.members.find((m) => m.id === calendarMember.value.id)
          if (projectMember && projectMember.hours[date]) {
            const hours = projectMember.hours[date]
            displayedOtherHours += hours
            projectDetails.push({
              projectName: project.name,
              hours: hours
            })
          }
        }
      })
      
      // 2. 收集未展示项目的工时详情
      const hiddenProjectHours = hiddenHours[date] || 0
      const hiddenDetails = hiddenProjectDetails[date] || []
      hiddenDetails.forEach(detail => {
        projectDetails.push({
          projectName: detail.projectName,
          hours: detail.hours
        })
      })
      
      // 3. 计算总的其他项目工时和可用工时
      const totalOtherHours = displayedOtherHours + hiddenProjectHours
      const availableHours = Math.max(0, 8 - totalOtherHours)
      
      dateAvailableHoursMap.value.set(date, availableHours)
      hiddenProjectsHoursMap.value.set(date, hiddenProjectHours)
      dateProjectDetailsMap.value.set(date, projectDetails)
    })
    
    console.log('日历数据加载完成，可用工时映射:', Object.fromEntries(dateAvailableHoursMap.value))
  } catch (error) {
    console.error('加载日历数据失败:', error)
    ElMessage.error('加载日历数据失败: ' + (error.response?.data?.message || error.message))
  } finally {
    calendarLoading.value = false
  }
}

// 判断日期是否在选择范围内
const isDateInRange = (dateStr) => {
  if (!batchDateRange.value || batchDateRange.value.length !== 2) return false
  return dateStr >= batchDateRange.value[0] && dateStr <= batchDateRange.value[1]
}

// 判断日期是否为工作日
const isDateWorkday = (dateStr) => {
  return isWorkdayForDate(dateStr)
}

// 判断日期是否被禁用（非工作日或工时已满）
const isDateDisabled = (dateStr) => {
  if (!isDateInRange(dateStr)) return true
  if (!isDateWorkday(dateStr)) return true
  
  const availableHours = dateAvailableHoursMap.value.get(dateStr)
  return availableHours === 0
}

// 判断日期是否已选择
const isDateSelected = (dateStr) => {
  return selectedDates.value.includes(dateStr)
}

// 获取日期的可用工时
const getDateAvailableHours = (dateStr) => {
  return dateAvailableHoursMap.value.get(dateStr) || 0
}

// 判断是否应该显示tooltip（禁用日期或有项目占用的日期）
const shouldShowTooltip = (dateStr) => {
  // 禁用的日期显示tooltip
  if (isDateDisabled(dateStr)) {
    return true
  }
  
  // 有项目占用的日期也显示tooltip
  const projectDetails = dateProjectDetailsMap.value.get(dateStr) || []
  return projectDetails.length > 0
}

// 获取日期的项目占用详情（用于tooltip）
const getDateOccupationTooltip = (dateStr) => {
  if (!isDateInRange(dateStr)) {
    return '不在选择范围内'
  }
  
  if (!isDateWorkday(dateStr)) {
    return '非工作日'
  }
  
  const projectDetails = dateProjectDetailsMap.value.get(dateStr) || []
  if (projectDetails.length === 0) {
    return '无项目占用，可填写8小时'
  }
  
  const lines = ['已占用项目：']
  projectDetails.forEach(detail => {
    lines.push(`• ${detail.projectName}: ${detail.hours}h`)
  })
  
  const totalOccupied = projectDetails.reduce((sum, d) => sum + d.hours, 0)
  const available = 8 - totalOccupied
  lines.push(`\n总计: ${totalOccupied}h / 8h`)
  lines.push(`剩余: ${available}h`)
  
  return lines.join('\n')
}

// 切换日期选择状态
const toggleDateSelection = (dateStr) => {
  if (isDateDisabled(dateStr)) {
    return
  }
  
  const index = selectedDates.value.indexOf(dateStr)
  if (index > -1) {
    selectedDates.value.splice(index, 1)
  } else {
    selectedDates.value.push(dateStr)
  }
}

// 确认日历填写
const confirmCalendarFill = () => {
  if (selectedDates.value.length === 0) {
    ElMessage.warning('请选择要填写的日期')
    return
  }

  const memberName = calendarMember.value?.realName || calendarMember.value?.username
  
  // 找到当前项目和成员
  const project = displayProjects.value.find(p => p.id === calendarProjectId.value)
  if (!project) {
    ElMessage.error('项目不存在')
    return
  }
  
  const member = project.members.find(m => m.id === calendarMember.value.id)
  if (!member) {
    ElMessage.error('成员不存在')
    return
  }

  let filledCount = 0
  let adjustedCount = 0
  
  // 遍历选中的日期进行填写
  selectedDates.value.forEach((date) => {
    const availableHours = dateAvailableHoursMap.value.get(date) || 0
    
    if (availableHours > 0) {
      // 填写工时，不超过可用工时
      const hoursToFill = Math.min(calendarFillHours.value, availableHours)
      member.hours[date] = hoursToFill
      filledCount++
      
      if (hoursToFill < calendarFillHours.value) {
        adjustedCount++
        console.log(`${date}: 可用${availableHours}h，填写${hoursToFill}h（自动调整）`)
      }
    }
  })
  
  // 更新跨项目缓存
  rebuildCrossProjectCache()
  
  // 关闭对话框
  calendarDialogVisible.value = false
  
  // 提示消息
  let msg = `已为 "${memberName}" 填写 ${filledCount} 天的工时`
  if (adjustedCount > 0) {
    msg += `，其中 ${adjustedCount} 天因工时限制自动调整`
  }
  ElMessage.success(msg)
}

const handleViewportResize = () => {
  isMobileViewport.value = window.innerWidth < 768
}

watch(activeTab, (tab) => {
  if (tab === 'stats' && projectsStats.value.length === 0 && !statsLoading.value) {
    fetchProjectsStats()
  }
})

watch(projectKeyword, () => {
  projectPage.value = 1
})

onMounted(async () => {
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

  // 初始化批量日期范围
  initBatchDateRange()
  await generateBatchTable()
  window.addEventListener('resize', handleViewportResize)

  // 初始化统计日期范围
  initStatsDateRange()

})

onUnmounted(() => {
  window.removeEventListener('resize', handleViewportResize)
})
</script>

<style scoped>
.project-manager-time-container {
  padding: 0;
  max-width: 100%;
  overflow-x: auto;
}

.batch-container {
  margin-top: 20px;
}

.batch-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 28px;
  gap: 10px; /* Added to provide spacing for multiple buttons */
}

.batch-filters {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.batch-table-container {
  margin-top: 20px;
  overflow-x: auto;
}

.batch-empty {
  margin-top: 20px;
  text-align: center;
}

.batch-projects-container {
  margin-top: 20px;
}

.project-section {
  margin-bottom: 38px;
}

.project-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 15px;
  background-color: #f5f7fa;
  border-bottom: 1px solid #ebeef5;
}

.project-header h3 {
  margin: 0;
  font-size: 16px;
  color: #303133;
}

.project-actions {
  display: flex;
  gap: 10px;
}

.project-empty {
  padding: 20px;
  text-align: center;
}

:deep(.editable-time-table td.el-table__cell) {
  padding: 0;
}

.weekend-cell {
  background-color: #f0f9ff;
}

/* 统计报表样式 */
.stats-container {
  margin-top: 20px;
  width: 100%;
}

.stats-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 28px;
  gap: 10px; /* Added to provide spacing for multiple buttons */
}

.stats-filters {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.stats-content {
  margin-top: 20px;
  width: 100%;
}

.stats-overview {
  margin-bottom: 30px;
}

.stats-card {
  text-align: center;
}

.card-header {
  display: flex;
  justify-content: center;
  align-items: center;
  font-weight: bold;
}

.stats-value {
  font-size: 24px;
  font-weight: bold;
  color: #409eff;
}

.stats-projects {
  margin-top: 30px;
  width: 100%;
}

.stats-projects .el-table {
  width: 100% !important;
  table-layout: auto;
}

.stats-members {
  margin-top: 30px;
  width: 100%;
}

.stats-members .el-table {
  width: 100% !important;
  table-layout: auto;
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

.project-detail-header {
  margin-bottom: 20px;
}

.project-detail-header h2 {
  margin-bottom: 10px;
  font-size: 20px;
  color: #333;
}

.member-detail-header {
  margin-bottom: 20px;
}

.member-detail-header h2 {
  margin-bottom: 10px;
  font-size: 20px;
  color: #333;
}

.member-detail-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin-bottom: 20px;
}

.member-projects h3 {
  margin-bottom: 15px;
  font-size: 18px;
  color: #333;
}

.member-projects .el-table {
  width: 100% !important;
  table-layout: auto;
}

.project-detail-summary {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin-bottom: 20px;
}

.detail-item {
  display: flex;
  align-items: center;
}

.detail-item .label {
  font-weight: bold;
  margin-right: 5px;
}

.detail-item .value {
  color: #409eff;
  font-weight: bold;
}

.member-stats h3 {
  margin-bottom: 15px;
  font-size: 18px;
  color: #333;
}

.member-stats .el-table {
  width: 100% !important;
  table-layout: auto;
}

/* 每日工时合计样式 */
.daily-total-info {
  font-size: 12px;
}

.daily-total-normal {
  color: #67c23a;
}

.daily-total-high {
  color: #e6a23c;
}

.daily-total-full {
  color: #409eff;
  font-weight: bold;
}

.daily-total-over {
  color: #f56c6c;
  font-weight: bold;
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

/* 跨项目合计信息样式 */
.cross-project-total-info {
  font-size: 12px;
  line-height: 1.3;
  text-align: center;
}

.total-line {
  font-weight: bold;
  color: #333;
  margin-bottom: 2px;
}

.total-desc {
  font-size: 10px;
  color: #909399;
  font-weight: normal;
}

/* 日期显示控件样式 */
.date-pagination {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 10px 15px;
  margin-bottom: 10px;
  background: #f5f7fa;
  border-radius: 4px;
}

.date-range-info {
  font-size: 13px;
  color: #606266;
}

.week-info {
  font-size: 13px;
  color: #409eff;
  font-weight: 500;
}

/* 操作按钮样式 */
.operation-buttons {
  display: flex;
  gap: 8px;
  flex-wrap: nowrap;
  justify-content: center;
  padding: 0 6px;
}

.operation-buttons .el-button {
  padding: 5px 8px;
  font-size: 12px;
  min-width: 64px;
}

.mobile-member-time-cards {
  display: none;
}

.mobile-project-toggle {
  display: none;
}

/* 移动卡片是桌面表格的替代视图，默认不能与桌面视图同时渲染。 */
.mobile-stats-cards {
  display: none;
}

/* 日历填写对话框样式 */
.calendar-fill-container {
  min-height: 350px;
}

.calendar-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 13px;
}

.member-info,
.fill-hours-input,
.selected-info {
  display: flex;
  align-items: center;
  gap: 6px;
}

.member-info .label,
.fill-hours-input .label {
  font-weight: 500;
  color: #606266;
  font-size: 13px;
}

.member-info .value {
  color: #409eff;
  font-weight: 600;
  font-size: 14px;
}

.fill-hours-input .unit {
  color: #909399;
  font-size: 12px;
}

.selected-info {
  color: #606266;
  font-size: 13px;
}

.selected-info .count {
  color: #409eff;
  font-weight: 600;
  font-size: 16px;
}

.calendar-tips {
  margin-bottom: 10px;
  padding: 6px 10px;
  background: #f0f9ff;
  border-radius: 4px;
  border-left: 3px solid #409eff;
}

.tip-text {
  font-size: 12px;
  color: #606266;
}

.custom-calendar {
  border-radius: 4px;
}

.custom-calendar :deep(.el-calendar__header) {
  padding: 8px;
}

.custom-calendar :deep(.el-calendar__body) {
  padding: 8px;
}

.calendar-day {
  width: 100%;
  height: 50px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  border-radius: 4px;
  transition: all 0.15s;
  position: relative;
}

.calendar-day:hover:not(.is-disabled) {
  background: #ecf5ff;
  transform: scale(1.05);
}

.calendar-day.is-selected {
  background: #409eff;
  color: white;
}

.calendar-day.is-disabled {
  background: #f5f7fa;
  color: #c0c4cc;
  cursor: not-allowed;
}

.calendar-day.is-workday:not(.is-disabled):not(.is-selected) {
  background: #f0f9ff;
}

.calendar-day:not(.is-in-range) {
  opacity: 0.3;
}

.day-number {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 1px;
}

.available-hours {
  font-size: 10px;
  color: #67c23a;
  font-weight: 500;
}

.calendar-day.is-selected .available-hours {
  color: white;
}

.calendar-day.is-disabled .available-hours {
  color: #c0c4cc;
}

@media (max-width: 768px) {
  .project-manager-time-container {
    overflow-x: visible;
  }

  .batch-container {
    margin-top: 12px;
  }

  .batch-projects-container {
    margin-top: 12px;
  }

  .project-section {
    margin-bottom: 10px;
  }

  .batch-header,
  .stats-header,
  .date-pagination,
  .project-header {
    align-items: stretch;
    flex-direction: column;
  }

  .batch-filters,
  .stats-filters,
  .project-actions {
    width: 100%;
  }

  .batch-filters :deep(.el-date-editor),
  .stats-filters :deep(.el-date-editor) {
    width: 100%;
  }

  .batch-header > div:last-child,
  .stats-header > div:last-child,
  .project-actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .batch-header > div:last-child :deep(.el-button),
  .stats-header > div:last-child :deep(.el-button),
  .project-actions :deep(.el-button) {
    width: 100%;
    margin-left: 0;
  }

  .date-pagination {
    gap: 8px;
    padding: 8px;
    margin-bottom: 8px;
    text-align: center;
  }

  .project-header {
    gap: 8px;
    padding: 10px 12px;
  }

  .project-title-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    width: 100%;
  }

  .project-title-row h3 {
    min-width: 0;
    margin: 0;
    font-size: var(--oa-font-size-base);
    line-height: 1.4;
  }

  .mobile-project-toggle {
    display: inline-flex;
    flex: 0 0 auto;
    align-items: center;
    gap: 4px;
    min-height: 36px;
    padding: 0 4px;
    color: var(--oa-primary-color);
    background: transparent;
    border: 0;
    cursor: pointer;
  }

  .mobile-project-toggle .el-icon {
    transition: transform var(--oa-transition-fast);
  }

  .project-section:not(.is-mobile-collapsed) .mobile-project-toggle .el-icon {
    transform: rotate(180deg);
  }

  .mobile-project-toggle:focus-visible {
    outline: 2px solid var(--oa-primary-color);
    outline-offset: 2px;
    border-radius: var(--oa-border-radius-sm);
  }

  .project-section.is-mobile-collapsed .project-section__body {
    display: none;
  }

  .desktop-time-table {
    display: none;
  }

  .desktop-stats-table {
    display: none;
  }

  .mobile-stats-cards {
    display: grid;
    gap: 12px;
  }

  .mobile-stats-card {
    padding: 14px;
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-white);
  }

  .mobile-stats-card h4 {
    margin: 0;
    color: var(--oa-text-primary);
  }

  .mobile-stats-card > p {
    margin: 4px 0 0;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-sm);
  }

  .mobile-stats-card dl {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    gap: 8px 12px;
    margin: 14px 0;
    font-size: var(--oa-font-size-sm);
  }

  .mobile-stats-card dt { color: var(--oa-text-secondary); }
  .mobile-stats-card dd { margin: 0; color: var(--oa-text-regular); overflow-wrap: anywhere; }
  .mobile-stats-card :deep(.el-button) { width: 100%; min-height: 36px; }

  .mobile-member-time-cards {
    display: grid;
    gap: 8px;
    padding: 8px;
  }

  .mobile-member-time-card {
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    padding: 10px;
    background: var(--oa-bg-white);
  }

  .mobile-member-time-card__header {
    display: flex;
    justify-content: space-between;
    gap: 12px;
    align-items: flex-start;
  }

  .mobile-member-time-card__header h4 {
    margin: 0;
    color: var(--oa-text-primary);
  }

  .mobile-member-time-card__header p {
    margin: 2px 0 0;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-sm);
  }

  .mobile-member-time-card__days {
    margin-top: 10px;
  }

  .mobile-member-time-card__day {
    display: grid;
    gap: 3px;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-xs);
    text-align: center;
  }

  .mobile-member-time-card__day :deep(.el-input-number) {
    width: 100%;
  }

  .mobile-member-time-card__day :deep(.el-input__wrapper) {
    min-height: 34px;
    padding: 0 5px;
  }

  .mobile-member-time-card__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
    margin-top: 10px;
    padding-top: 8px;
    border-top: 1px solid var(--oa-border-lighter);
  }

  .mobile-member-time-card__actions :deep(.el-button) {
    width: 100%;
    margin-left: 0;
  }

  .stats-overview :deep(.el-col) {
    width: 50%;
    max-width: 50%;
    margin-bottom: 12px;
  }
}
</style>
