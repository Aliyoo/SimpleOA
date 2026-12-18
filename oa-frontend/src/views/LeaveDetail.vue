<template>
  <div class="leave-detail oa-page-container"><div class="oa-page-content"><div class="oa-section-card">
    <div class="oa-section-header"><h3 class="oa-section-title">请假详情</h3></div>
    <el-skeleton v-if="loading" :rows="5" animated />
    <el-empty v-else-if="!leave" description="未找到请假申请" />
    <template v-else>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="请假类型">{{ formatLeaveType(leave.leaveType) }}</el-descriptions-item>
        <el-descriptions-item label="关联项目">{{ leave.projectName || leave.project?.name || '无关联项目' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ leave.startDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ leave.endDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请假天数">{{ leave.leaveDays ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="原因">{{ leave.reason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ leave.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态"><el-tag :type="getLeaveStatusTagType(leave.status)">{{ formatLeaveStatus(leave.status) }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="审批意见">{{ leave.comment || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="actions">
        <el-button v-if="['PENDING_MANAGER_APPROVAL', 'PENDING_LEADER_APPROVAL', 'PENDING_HR_APPROVAL'].includes(leave.status)" type="warning" @click="cancel">撤回申请</el-button>
        <el-button v-if="leave.status === 'DRAFT'" type="primary" @click="router.push({ name: 'LeaveEdit', params: { id: leave.id } })">编辑</el-button>
        <el-button v-if="leave.status === 'DRAFT'" type="success" @click="submitDraft">提交审批</el-button>
        <el-button @click="router.back()">返回</el-button>
      </div>
    </template>
  </div></div></div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../utils/axios.js'
import { formatLeaveStatus, formatLeaveType, getLeaveStatusTagType } from '../utils/format.js'
const route = useRoute(); const router = useRouter(); const loading = ref(true); const leave = ref(null)
const load = async () => { try { const response = await api.get('/api/leave/my-applications'); const list = response.data?.content || response.data?.data || response.data; leave.value = Array.isArray(list) ? list.find((row) => String(row.id) === String(route.params.id)) : null } catch (error) { ElMessage.error('获取请假详情失败：' + error.message) } finally { loading.value = false } }
const cancel = async () => { try { await ElMessageBox.confirm('确认撤回这条请假申请吗？', '撤回确认', { type: 'warning', confirmButtonText: '确认撤回', cancelButtonText: '取消' }); await api.post(`/api/leave/cancel/${route.params.id}`); ElMessage.success('申请已撤回'); await load() } catch (error) { if (error !== 'cancel') ElMessage.error('撤回失败：' + (error.response?.data?.message || error.message)) } }
const submitDraft = async () => { try { await ElMessageBox.confirm('提交后将进入经理审批，草稿不可继续编辑。', '提交请假申请', { type: 'warning', confirmButtonText: '提交', cancelButtonText: '取消' }); await api.post(`/api/leave/drafts/${route.params.id}/submit`); ElMessage.success('草稿已提交审批'); await load() } catch (error) { if (error !== 'cancel') ElMessage.error('提交失败：' + (error.response?.data?.error || error.response?.data?.message || error.message)) } }
onMounted(load)
</script>
<style scoped>.leave-detail { padding: 0; }.actions { margin-top: 20px; display: flex; gap: 10px; }</style>
