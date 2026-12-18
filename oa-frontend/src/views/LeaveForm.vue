<template>
  <div class="leave-form oa-page-container">
    <div class="oa-page-content"><div class="oa-section-card">
      <div class="oa-section-header"><h3 class="oa-section-title">{{ isEdit ? '编辑请假申请' : '请假申请' }}</h3></div>
      <el-alert v-if="isEdit" title="仅草稿状态的申请可以编辑。" type="warning" :closable="false" />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" @submit.prevent="submit">
        <el-form-item label="请假类型" prop="leaveType"><el-select v-model="form.leaveType" placeholder="请选择请假类型"><el-option v-for="item in leaveTypes" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="关联项目" prop="projectId"><el-select v-model="form.projectId" placeholder="可选，请选择关联项目" clearable filterable><el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" /></el-select></el-form-item>
        <el-form-item label="开始时间" prop="startDate"><el-date-picker v-model="form.startDate" type="datetime" value-format="YYYY-MM-DD HH:mm" format="YYYY-MM-DD HH:mm" /></el-form-item>
        <el-form-item label="结束时间" prop="endDate"><el-date-picker v-model="form.endDate" type="datetime" value-format="YYYY-MM-DD HH:mm" format="YYYY-MM-DD HH:mm" /></el-form-item>
        <el-form-item label="请假原因" prop="reason"><el-input v-model="form.reason" type="textarea" :rows="4" /></el-form-item>
        <el-form-item>
          <el-button type="primary" @click="submit">{{ isEdit ? '保存草稿' : '提交申请' }}</el-button>
          <el-button v-if="!isEdit" @click="saveDraft">保存草稿</el-button>
          <el-button @click="router.back()">取消</el-button>
        </el-form-item>
      </el-form>
    </div></div>
  </div>
</template>
<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../utils/axios.js'
const route = useRoute(); const router = useRouter(); const formRef = ref(); const projectList = ref([])
const isEdit = computed(() => Boolean(route.params.id))
const form = reactive({ leaveType: '', projectId: null, startDate: '', endDate: '', reason: '' })
const leaveTypes = [{ value: 'ANNUAL_LEAVE', label: '年假' }, { value: 'SICK_LEAVE', label: '病假' }, { value: 'PERSONAL_LEAVE', label: '事假' }, { value: 'MARRIAGE_LEAVE', label: '婚假' }, { value: 'MATERNITY_LEAVE', label: '产假' }, { value: 'PATERNITY_LEAVE', label: '陪产假' }, { value: 'BEREAVEMENT_LEAVE', label: '丧假' }, { value: 'OTHER', label: '其他' }]
const rules = { leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }], startDate: [{ required: true, message: '请选择开始时间', trigger: 'change' }], endDate: [{ required: true, message: '请选择结束时间', trigger: 'change' }], reason: [{ required: true, message: '请输入请假原因', trigger: 'blur' }] }
const saveDraft = async () => {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  try {
    await api.post('/api/leave/drafts', { ...form })
    ElMessage.success('草稿已保存')
    router.push({ name: 'LeaveManagement' })
  } catch (error) {
    ElMessage.error('保存失败：' + (error.response?.data?.error || error.response?.data?.message || error.message))
  }
}
const fetchProjects = async () => { try { const response = await api.get('/api/projects'); const data = response.data?.content || response.data?.data || response.data; projectList.value = Array.isArray(data) ? data : [] } catch { projectList.value = [] } }
const load = async () => { if (!isEdit.value) return; const response = await api.get('/api/leave/my-applications'); const list = response.data?.content || response.data?.data || response.data; const item = Array.isArray(list) ? list.find((row) => String(row.id) === String(route.params.id)) : null; if (!item) { ElMessage.error('未找到请假申请'); return } Object.assign(form, { leaveType: item.leaveType || '', projectId: item.projectId ?? item.project?.id ?? null, startDate: item.startDate || '', endDate: item.endDate || '', reason: item.reason || '' }) }
const submit = async () => {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  try {
    if (isEdit.value) {
      await api.put(`/api/leave/${route.params.id}`, { ...form })
      ElMessage.success('草稿保存成功')
    } else {
      await api.post('/api/leave/apply', { ...form })
      ElMessage.success('请假申请提交成功')
    }
    router.push({ name: 'LeaveManagement' })
  } catch (error) {
    ElMessage.error('保存失败：' + (error.response?.data?.error || error.response?.data?.message || error.message))
  }
}
onMounted(async () => { await load(); await fetchProjects() })
</script>
<style scoped>.leave-form { padding: 0; }.el-form { max-width: 700px; margin-top: 20px; }</style>
