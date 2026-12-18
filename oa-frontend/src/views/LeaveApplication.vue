<template>
  <div class="leave-application-container oa-page-container">
    <div class="oa-page-content">
      <div class="oa-section-card">
        <div class="oa-section-header">
          <h3 class="oa-section-title">申请信息</h3>
        </div>
        <el-form ref="formRef" :model="leaveForm" :rules="rules" label-width="120px">
          <el-form-item label="请假类型" prop="leaveType">
            <el-select v-model="leaveForm.leaveType" placeholder="请选择请假类型">
              <el-option label="年假" value="ANNUAL_LEAVE"></el-option>
              <el-option label="病假" value="SICK_LEAVE"></el-option>
              <el-option label="事假" value="PERSONAL_LEAVE"></el-option>
              <el-option label="婚假" value="MARRIAGE_LEAVE"></el-option>
              <el-option label="产假" value="MATERNITY_LEAVE"></el-option>
              <el-option label="陪产假" value="PATERNITY_LEAVE"></el-option>
              <el-option label="丧假" value="BEREAVEMENT_LEAVE"></el-option>
              <el-option label="其他" value="OTHER"></el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="关联项目" prop="projectId">
            <el-select v-model="leaveForm.projectId" placeholder="可选，请选择关联项目" clearable filterable>
              <el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="开始时间" prop="startDate">
            <el-date-picker v-model="leaveForm.startDate" type="datetime" value-format="YYYY-MM-DD HH:mm" format="YYYY-MM-DD HH:mm" placeholder="选择开始时间"> </el-date-picker>
          </el-form-item>
          <el-form-item label="结束时间" prop="endDate">
            <el-date-picker v-model="leaveForm.endDate" type="datetime" value-format="YYYY-MM-DD HH:mm" format="YYYY-MM-DD HH:mm" placeholder="选择结束时间"> </el-date-picker>
          </el-form-item>
          <el-form-item label="请假原因" prop="reason">
            <el-input v-model="leaveForm.reason" type="textarea" rows="4"></el-input>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="submitForm">提交申请</el-button>
            <el-button @click="resetForm">重置</el-button>
          </el-form-item>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import api from '../utils/axios.js'
import { ElMessage } from 'element-plus'

const formRef = ref(null)
const projectList = ref([])

const leaveForm = ref({
  leaveType: '',
  projectId: null,
  startDate: '',
  endDate: '',
  reason: ''
})

const fetchProjects = async () => {
  try {
    const response = await api.get('/api/projects')
    const data = response.data?.content || response.data?.data || response.data
    projectList.value = Array.isArray(data) ? data : []
  } catch {
    projectList.value = []
  }
}

onMounted(fetchProjects)

const rules = {
  leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }],
  startDate: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  reason: [{ required: true, message: '请输入请假原因', trigger: 'blur' }]
}

const submitForm = async () => {
  if (formRef.value) {
    try {
      await formRef.value.validate()
    } catch {
      return
    }
  }
  try {
    await api.post('/api/leave/apply', { ...leaveForm.value })
    ElMessage.success('请假申请提交成功')
    resetForm()
  } catch (error) {
    ElMessage.error('提交失败：' + (error.response?.data?.error || error.response?.data?.message || error.message))
  }
}

const resetForm = () => {
  leaveForm.value = {
    leaveType: '',
    projectId: null,
    startDate: '',
    endDate: '',
    reason: ''
  }
  formRef.value?.clearValidate?.()
}
</script>

<style scoped>
.leave-application-container {
  padding: 20px;
}
</style>
