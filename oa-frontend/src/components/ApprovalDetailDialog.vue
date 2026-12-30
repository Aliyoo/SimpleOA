<template>
  <el-dialog
    v-model="dialogVisible"
    width="600px"
    class="approval-detail-dialog"
    :close-on-click-modal="true"
    :close-on-press-escape="true"
    @close="handleClose"
  >
    <template #header>
      <span>{{ dialogTitle }}</span>
    </template>
    <el-descriptions v-if="approval" :column="2" border>
      <template v-if="workTimeRecord">
        <el-descriptions-item label="申请人">{{
          workTimeRecord.user?.realName || workTimeRecord.user?.username || '-'
        }}</el-descriptions-item>
        <el-descriptions-item label="项目">{{ workTimeRecord.project?.name || '-' }}</el-descriptions-item>
        <el-descriptions-item label="日期">{{ formatDate(workTimeRecord.date) }}</el-descriptions-item>
        <el-descriptions-item label="工时">{{
          workTimeRecord.hours == null ? '-' : `${workTimeRecord.hours} 小时`
        }}</el-descriptions-item>
        <el-descriptions-item label="工作类型">{{ workTimeRecord.workType || '-' }}</el-descriptions-item>
        <el-descriptions-item label="工作内容">{{ workTimeRecord.description || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审批状态">
          <el-tag :type="getApprovalFlowStatusTagType(approval.status)">
            {{ formatApprovalFlowStatus(approval.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审批意见">{{ approval.comment || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTime(approval.createTime) }}</el-descriptions-item>
      </template>
      <template v-else-if="leaveRequest">
        <el-descriptions-item label="申请人">{{
          leaveRequest.applicant?.realName || leaveRequest.applicant?.username || '-'
        }}</el-descriptions-item>
        <el-descriptions-item label="请假类型">{{ formatLeaveType(leaveRequest.leaveType) }}</el-descriptions-item>
        <el-descriptions-item label="关联项目">{{ leaveRequest.projectName || '无关联项目' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ leaveRequest.startDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ leaveRequest.endDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请假天数">{{
          leaveRequest.leaveDays == null ? '-' : `${leaveRequest.leaveDays} 天`
        }}</el-descriptions-item>
        <el-descriptions-item label="原因">{{ leaveRequest.reason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请假单状态">{{ formatLeaveStatus(leaveRequest.status) }}</el-descriptions-item>
        <el-descriptions-item label="审批意见">{{
          leaveRequest.comment || approval.comment || '-'
        }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTime(approval.createTime) }}</el-descriptions-item>
      </template>
      <template v-else-if="businessTripRequest">
        <el-descriptions-item label="申请人">{{
          businessTripRequest.applicant?.realName || businessTripRequest.applicant?.username || '-'
        }}</el-descriptions-item>
        <el-descriptions-item label="目的地">{{ businessTripRequest.destination || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始日期">{{ formatDate(businessTripRequest.startDate) }}</el-descriptions-item>
        <el-descriptions-item label="结束日期">{{ formatDate(businessTripRequest.endDate) }}</el-descriptions-item>
        <el-descriptions-item label="出差天数">{{
          businessTripRequest.days == null ? '-' : `${businessTripRequest.days} 天`
        }}</el-descriptions-item>
        <el-descriptions-item label="事由">{{ businessTripRequest.reason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="getApprovalFlowStatusTagType(approval.status)">
            {{ formatApprovalFlowStatus(approval.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审批意见">{{ approval.comment || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatDateTime(approval.createTime) }}</el-descriptions-item>
      </template>
    </el-descriptions>
    <template #footer>
      <template v-if="canAct && approval">
        <el-button type="success" @click="handleApprove">同意</el-button>
        <el-button type="danger" @click="handleReject">拒绝</el-button>
      </template>
      <el-button @click="handleClose">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import {
  formatDate,
  formatLeaveType,
  formatLeaveStatus,
  formatApprovalFlowStatus,
  getApprovalFlowStatusTagType
} from '../utils/format.js'

const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  approval: {
    type: Object,
    default: null
  },
  canAct: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['close', 'approve', 'reject'])

const dialogVisible = ref(props.visible)

watch(
  () => props.visible,
  (newVal) => {
    dialogVisible.value = newVal
  },
  { immediate: true }
)

const workTimeRecord = computed(() =>
  props.approval?.requestType === 'WORKTIME' ? props.approval.workTimeRecord : null
)
const leaveRequest = computed(() => (props.approval?.requestType === 'LEAVE' ? props.approval.leaveRequest : null))
const businessTripRequest = computed(() =>
  props.approval?.requestType === 'BUSINESS_TRIP' ? props.approval.businessTripRequest : null
)

const dialogTitle = computed(() => {
  const titleMap = {
    WORKTIME: '工时审批详情',
    LEAVE: '请假审批详情',
    BUSINESS_TRIP: '出差审批详情'
  }
  return titleMap[props.approval?.requestType] || '审批详情'
})

const formatDateTime = (value) => formatDate(value, 'datetime')

const handleClose = () => {
  dialogVisible.value = false
  emit('close')
}

const handleApprove = () => {
  emit('approve', props.approval)
}

const handleReject = () => {
  emit('reject', props.approval)
}
</script>

<style scoped>
@media (max-width: 768px) {
  .approval-detail-dialog :deep(.el-dialog) {
    width: calc(100% - 24px) !important;
    margin: 12px auto;
  }

  .approval-detail-dialog :deep(.el-dialog__footer .el-button) {
    min-height: 44px;
  }
}
</style>
