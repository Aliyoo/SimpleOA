<template>
  <div class="project-detail oa-page-container">
    <div class="oa-page-content" v-loading="loading">
      <template v-if="project">
        <section class="project-detail__hero oa-filter-card">
          <div class="project-detail__heading">
            <div>
              <div class="project-detail__title-row">
                <h2>{{ project.name }}</h2>
                <el-tag :type="getProjectStatusType(project.status)" size="small">
                  {{ formatProjectStatus(project.status) }}
                </el-tag>
                <el-tag v-if="project.isFormal" type="success" size="small">正式</el-tag>
                <el-tag v-else type="info" size="small">临时</el-tag>
              </div>
              <p class="project-detail__description">{{ project.description || '暂无项目描述' }}</p>
            </div>
            <div class="project-detail__actions">
              <el-button @click="goBack">返回列表</el-button>
              <el-button v-if="canManageProject" type="primary" @click="goEdit">编辑项目</el-button>
            </div>
          </div>

          <el-descriptions :column="descriptionColumns" border class="project-detail__descriptions">
            <el-descriptions-item label="项目经理">
              {{ project.manager?.realName || project.manager?.username || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="项目周期">
              {{ formatDate(project.startDate) }} 至 {{ formatDate(project.endDate) }}
            </el-descriptions-item>
            <el-descriptions-item label="项目类型">{{ project.type || '-' }}</el-descriptions-item>
            <el-descriptions-item label="优先级">{{ project.priority || '-' }}</el-descriptions-item>
            <el-descriptions-item label="项目总预算">{{ formatBudget(project.totalBudget) }}</el-descriptions-item>
            <el-descriptions-item label="转正时间">{{ formatDateTime(project.changeTime) }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(project.createdAt) }}</el-descriptions-item>
            <el-descriptions-item label="最近更新">{{ formatDateTime(project.updatedAt) }}</el-descriptions-item>
          </el-descriptions>
        </section>

        <section class="project-detail__section oa-table-card">
          <div class="project-detail__section-header">
            <h3>项目成员</h3>
            <span class="project-detail__muted">{{ members.length }} 名成员</span>
          </div>
          <div v-if="members.length" class="project-detail__members">
            <el-tag
              v-for="member in members"
              :key="member.id"
              :type="member.personnelStatus === 'RESIGNED' ? 'danger' : 'default'"
              class="project-detail__member-tag"
            >
              {{ member.realName || member.username }}
              <span v-if="member.personnelStatus === 'RESIGNED'">（已离职）</span>
            </el-tag>
          </div>
          <el-empty v-else description="暂无项目成员" :image-size="72" />
        </section>

        <section class="project-detail__section oa-table-card">
          <div class="project-detail__section-header">
            <h3>业务入口</h3>
          </div>
          <div class="project-detail__module-grid">
            <el-card
              v-for="entry in moduleEntries"
              :key="entry.title"
              shadow="never"
              class="project-detail__module-card"
            >
              <div class="project-detail__module-title">{{ entry.title }}</div>
              <p class="project-detail__module-description">{{ entry.description }}</p>
              <el-button
                v-if="entry.routeName || entry.anchor"
                size="small"
                type="primary"
                plain
                :disabled="!canOpenEntry(entry)"
                @click="openEntry(entry)"
              >
                {{ entry.actionLabel || `前往${entry.title}` }}
              </el-button>
            </el-card>
          </div>
        </section>

        <section v-if="canViewContracts" ref="contractSectionRef" class="project-detail__section oa-table-card">
          <ProjectContractManager :project="project" />
        </section>

        <section class="project-detail__section oa-table-card">
          <TaskManager :project="project" />
        </section>
      </template>
      <el-empty v-else-if="!loading" description="项目不存在或加载失败" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../utils/axios'
import TaskManager from '@/components/TaskManager.vue'
import ProjectContractManager from '@/components/ProjectContractManager.vue'
import { canViewProjectFinancials } from '@/utils/projectFinancials'
import { useUserStore } from '../stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const project = ref(null)
const loading = ref(false)
const contractSectionRef = ref(null)

const descriptionColumns = computed(() => (window.innerWidth < 768 ? 1 : 2))
const members = computed(() => project.value?.members || [])

const hasAdminRole = () => {
  const roles = userStore.user?.roles || []
  return (
    userStore.isAdmin ||
    roles.some((role) => {
      const roleName = typeof role === 'string' ? role : role?.name
      return roleName === 'ADMIN' || roleName === 'ROLE_ADMIN'
    })
  )
}

const canManageProject = computed(() => {
  const currentUserId = userStore.user?.id
  if (!project.value || !currentUserId) return false
  return hasAdminRole() || project.value.manager?.id === currentUserId || project.value.createdBy === currentUserId
})

const canViewContracts = computed(() => canViewProjectFinancials(userStore.user, project.value))

const moduleEntries = computed(() =>
  [
    {
      title: '预算管理',
      description: '进入预算模块后选择本项目，查看和维护预算信息。',
      routeName: 'BudgetManagement',
      permission: 'budget:view'
    },
    {
      title: '工时管理',
      description: '进入工时模块后选择本项目，登记或查看工时记录。',
      routeName: 'TimeManagement',
      permission: 'time:view'
    },
    {
      title: '报销管理',
      description: '进入报销模块后选择本项目，发起或查看相关报销。',
      routeName: 'Reimbursement',
      permission: 'reimbursement:view'
    },
    {
      title: '回款管理',
      description: '进入回款台账按合同维护回款、查看月度看板与计划回款提醒。',
      routeName: 'PaymentManagement',
      permission: 'payment:view'
    },
    {
      title: '人力与报销报表',
      description: '查看本项目工时人力估算成本与已批准报销分类汇总，并支持导出 Excel。',
      routeName: 'ProjectReportDashboard',
      permission: 'budget:view',
      query: { projectId: project.value?.id }
    },
    {
      title: '合同维护',
      description: '查看项目合同、验收节点与付款条件；财务或管理员可维护。',
      anchor: 'contracts',
      actionLabel: '查看合同',
      requiresFinancialView: true
    }
  ].filter((entry) => !entry.requiresFinancialView || canViewContracts.value)
)

const canOpenEntry = (entry) => !entry.permission || userStore.hasPermission(entry.permission)
const openEntry = (entry) => {
  if (entry.anchor === 'contracts') {
    contractSectionRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    return
  }
  if (entry.routeName && canOpenEntry(entry)) {
    router.push({ name: entry.routeName, ...(entry.query ? { query: entry.query } : {}) })
  }
}

const fetchProject = async () => {
  const projectId = route.params.id
  if (!projectId) return
  loading.value = true
  try {
    const response = await api.get(`/api/projects/${projectId}`)
    project.value = response.data
  } catch (error) {
    console.error('获取项目详情失败:', error)
    project.value = null
    ElMessage.error('获取项目详情失败')
  } finally {
    loading.value = false
  }
}

const goBack = () => router.push('/projects')
const goEdit = () => router.push(`/projects/edit/${route.params.id}`)

const formatProjectStatus = (status) =>
  ({
    PLANNING: '规划中',
    IN_PROGRESS: '进行中',
    REQUIREMENT: '需求阶段',
    DESIGN: '设计阶段',
    DEVELOPMENT: '开发阶段',
    ACCEPTANCE: '终验阶段',
    COMPLETED: '正常结项',
    CANCELLED: '已取消',
    CLOSED: '中途关闭'
  })[status] ||
  status ||
  '-'

const getProjectStatusType = (status) =>
  ({
    PLANNING: 'info',
    IN_PROGRESS: 'primary',
    REQUIREMENT: 'warning',
    DESIGN: 'warning',
    DEVELOPMENT: 'primary',
    ACCEPTANCE: 'success',
    COMPLETED: 'success',
    CANCELLED: 'danger',
    CLOSED: 'info'
  })[status] || 'default'

const formatDate = (value) => {
  if (!value) return '-'
  if (typeof value === 'string') {
    const dateOnly = value.match(/^(\d{4}-\d{2}-\d{2})/)
    if (dateOnly) return dateOnly[1]
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '-'
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

const formatDateTime = (value) => {
  if (!value) return '-'
  const normalized = typeof value === 'string' ? value.replace(' ', 'T') : value
  const date = new Date(normalized)
  return Number.isNaN(date.getTime()) ? '-' : date.toLocaleString('zh-CN')
}

const formatBudget = (value) => {
  if (value == null) return '待补录'
  return `¥${Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

watch(
  () => route.params.id,
  () => {
    fetchProject()
  }
)

onMounted(() => {
  fetchProject()
})
</script>

<style scoped>
.project-detail {
  padding: 0;
}

.project-detail__hero,
.project-detail__section {
  margin-bottom: 16px;
  padding: 20px;
}

.project-detail__heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 18px;
}

.project-detail__title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.project-detail__title-row h2 {
  margin: 0;
  font-size: 24px;
}

.project-detail__description {
  margin: 8px 0 0;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}

.project-detail__actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.project-detail__section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}

.project-detail__section-header h3 {
  margin: 0;
  font-size: 18px;
}

.project-detail__muted {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.project-detail__members {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.project-detail__member-tag {
  margin-right: 0;
}

.project-detail__module-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 12px;
}

.project-detail__module-card {
  border-color: var(--el-border-color-light);
}

.project-detail__module-title {
  font-weight: 600;
  margin-bottom: 8px;
}

.project-detail__module-description {
  min-height: 42px;
  margin: 0 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  line-height: 1.5;
}

@media (max-width: 720px) {
  .project-detail__heading,
  .project-detail__actions {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
