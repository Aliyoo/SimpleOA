<template>
  <div class="contract-manager">
    <div class="contract-manager__toolbar">
      <div>
        <h3 class="contract-manager__title">项目合同</h3>
        <p v-if="!canWriteContracts" class="contract-manager__hint">合同财务资料只读；仅财务或管理员可维护</p>
      </div>
      <div class="contract-manager__actions">
        <el-button size="small" @click="fetchContracts">刷新</el-button>
        <el-button v-if="canWriteContracts" type="primary" size="small" @click="openCreateDialog">新增合同</el-button>
      </div>
    </div>

    <el-alert
      v-if="loadError"
      :title="loadError"
      type="error"
      show-icon
      :closable="false"
      class="contract-manager__alert"
    />

    <el-table v-loading="loading" :data="contracts" row-key="id" empty-text="暂无合同" class="contract-manager__table">
      <el-table-column type="expand">
        <template #default="{ row }">
          <div class="contract-manager__expanded">
            <el-descriptions
              :column="contractDescriptionColumns"
              border
              size="small"
              class="contract-manager__acceptance"
            >
              <el-descriptions-item label="计划初验">{{
                formatDate(row.planInitialAcceptanceDate)
              }}</el-descriptions-item>
              <el-descriptions-item label="初验状态">{{ row.initialAcceptanceStatus || '-' }}</el-descriptions-item>
              <el-descriptions-item label="实际初验">{{ formatDate(row.initialAcceptanceDate) }}</el-descriptions-item>
              <el-descriptions-item label="计划终验">{{
                formatDate(row.planFinalAcceptanceDate)
              }}</el-descriptions-item>
              <el-descriptions-item label="终验状态">{{ row.finalAcceptanceStatus || '-' }}</el-descriptions-item>
              <el-descriptions-item label="实际终验">{{ formatDate(row.finalAcceptanceDate) }}</el-descriptions-item>
              <el-descriptions-item label="创建人">{{ row.createdByName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="创建时间">{{ formatDateTime(row.createTime) }}</el-descriptions-item>
            </el-descriptions>

            <h4 class="contract-manager__terms-title">付款条件</h4>
            <el-table :data="row.paymentTerms || []" size="small" empty-text="暂无付款条件">
              <el-table-column label="顺序" width="70">
                <template #default="{ $index, row: term }">{{ term.termOrder || $index + 1 }}</template>
              </el-table-column>
              <el-table-column prop="termName" label="名称" min-width="140" show-overflow-tooltip />
              <el-table-column label="金额" width="130">
                <template #default="{ row: term }">{{ formatMoney(term.amount) }}</template>
              </el-table-column>
              <el-table-column label="计划收款日期" width="130">
                <template #default="{ row: term }">{{ formatDate(term.plannedDate) }}</template>
              </el-table-column>
              <el-table-column label="付款条件" min-width="220">
                <template #default="{ row: term }">
                  <span class="contract-manager__condition">{{ term.condition || '-' }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="name" label="合同名称" min-width="170" show-overflow-tooltip />
      <el-table-column prop="clientName" label="合同甲方" min-width="150" show-overflow-tooltip />
      <el-table-column label="合同额" width="130">
        <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
      </el-table-column>
      <el-table-column label="累计回款" width="130">
        <template #default="{ row }">{{ formatMoney(row.collectedAmount || 0) }}</template>
      </el-table-column>
      <el-table-column label="待回款" width="145">
        <template #default="{ row }">
          <el-tag v-if="row.overCollected" type="warning" size="small">
            超额 {{ formatMoney((row.collectedAmount || 0) - (row.amount || 0)) }}
          </el-tag>
          <span v-else>{{ formatMoney(row.pendingAmount ?? (row.amount || 0) - (row.collectedAmount || 0)) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'SIGNED' ? 'success' : 'info'" size="small">
            {{ formatContractStatus(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="签订日期" width="115">
        <template #default="{ row }">{{ formatDate(row.signDate) }}</template>
      </el-table-column>
      <el-table-column label="计划初验" width="115">
        <template #default="{ row }">{{ formatDate(row.planInitialAcceptanceDate) }}</template>
      </el-table-column>
      <el-table-column label="计划终验" width="115">
        <template #default="{ row }">{{ formatDate(row.planFinalAcceptanceDate) }}</template>
      </el-table-column>
      <el-table-column label="付款条件" width="90">
        <template #default="{ row }">{{ (row.paymentTerms || []).length }} 笔</template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="canWriteContracts"
            size="small"
            link
            type="primary"
            :loading="detailLoadingId === row.id"
            @click="openEditDialog(row)"
          >
            编辑
          </el-button>
          <span v-else class="contract-manager__readonly">只读</span>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingContractId ? '编辑合同' : '新增合同'"
      :width="contractDialogWidth"
      destroy-on-close
      class="contract-dialog"
    >
      <el-form ref="contractFormRef" :model="contractForm" :rules="rules" label-width="112px">
        <el-divider content-position="left">基本信息</el-divider>
        <div class="contract-form__grid">
          <el-form-item label="合同名称" prop="name">
            <el-input v-model="contractForm.name" placeholder="请输入合同名称（最多255个字符）" />
          </el-form-item>
          <el-form-item label="合同甲方" prop="clientName">
            <el-input v-model="contractForm.clientName" placeholder="请输入合同甲方（最多255个字符）" />
          </el-form-item>
          <el-form-item label="合同金额" prop="amount">
            <el-input-number
              v-model="contractForm.amount"
              :precision="2"
              :controls="false"
              placeholder="请输入合同金额"
              class="contract-form__wide"
            />
          </el-form-item>
          <el-form-item label="合同状态" prop="status">
            <el-select v-model="contractForm.status" class="contract-form__wide">
              <el-option label="未签订" value="UNSIGNED" />
              <el-option label="已签订" value="SIGNED" />
            </el-select>
          </el-form-item>
          <el-form-item label="签订日期" prop="signDate">
            <el-date-picker
              v-model="contractForm.signDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="已签订时必选"
              :disabled="contractForm.status !== 'SIGNED'"
              class="contract-form__wide"
            />
          </el-form-item>
        </div>

        <el-divider content-position="left">验收信息</el-divider>
        <div class="contract-form__grid contract-form__grid--three">
          <el-form-item label="计划初验" prop="planInitialAcceptanceDate">
            <el-date-picker
              v-model="contractForm.planInitialAcceptanceDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择计划初验日期"
              class="contract-form__wide"
            />
          </el-form-item>
          <el-form-item label="初验状态" prop="initialAcceptanceStatus">
            <el-input
              v-model="contractForm.initialAcceptanceStatus"
              placeholder="如未开始/进行中/已通过（最多50个字符）"
            />
          </el-form-item>
          <el-form-item label="实际初验" prop="initialAcceptanceDate">
            <el-date-picker
              v-model="contractForm.initialAcceptanceDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择实际初验日期"
              class="contract-form__wide"
            />
          </el-form-item>
          <el-form-item label="计划终验" prop="planFinalAcceptanceDate">
            <el-date-picker
              v-model="contractForm.planFinalAcceptanceDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择计划终验日期"
              class="contract-form__wide"
            />
          </el-form-item>
          <el-form-item label="终验状态" prop="finalAcceptanceStatus">
            <el-input
              v-model="contractForm.finalAcceptanceStatus"
              placeholder="如未开始/进行中/已通过（最多50个字符）"
            />
          </el-form-item>
          <el-form-item label="实际终验" prop="finalAcceptanceDate">
            <el-date-picker
              v-model="contractForm.finalAcceptanceDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择实际终验日期"
              class="contract-form__wide"
            />
          </el-form-item>
        </div>

        <el-divider content-position="left">付款条件</el-divider>
        <el-table
          :data="contractForm.paymentTerms"
          size="small"
          empty-text="暂无付款条件"
          class="contract-form__terms-table"
        >
          <el-table-column label="顺序" width="60">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="名称" min-width="145">
            <template #default="scope">
              <el-form-item
                :prop="`paymentTerms.${scope.$index}.termName`"
                :rules="termNameRules"
                class="contract-form__cell-form-item"
              >
                <el-input v-model="scope.row.termName" placeholder="如第1笔付款" />
              </el-form-item>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="145">
            <template #default="scope">
              <el-form-item
                :prop="`paymentTerms.${scope.$index}.amount`"
                :rules="termAmountRules"
                class="contract-form__cell-form-item"
              >
                <el-input-number
                  v-model="scope.row.amount"
                  :precision="2"
                  :controls="false"
                  class="contract-form__wide"
                />
              </el-form-item>
            </template>
          </el-table-column>
          <el-table-column label="计划收款日期" width="155">
            <template #default="scope">
              <el-date-picker
                v-model="scope.row.plannedDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="可选"
                class="contract-form__wide"
              />
            </template>
          </el-table-column>
          <el-table-column label="付款条件" min-width="190">
            <template #default="scope">
              <el-input v-model="scope.row.condition" type="textarea" :rows="1" placeholder="如验收后30日内支付" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="scope">
              <el-button
                size="small"
                link
                type="primary"
                :disabled="scope.$index === 0"
                @click="movePaymentTerm(scope.$index, -1)"
                >上移</el-button
              >
              <el-button
                size="small"
                link
                type="primary"
                :disabled="scope.$index === contractForm.paymentTerms.length - 1"
                @click="movePaymentTerm(scope.$index, 1)"
              >
                下移
              </el-button>
              <el-button size="small" link type="danger" @click="removePaymentTerm(scope.$index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="contract-form__terms-footer">
          <el-button @click="addPaymentTerm">+ 添加付款条件</el-button>
          <span v-if="contractForm.paymentTerms.length" class="contract-form__terms-total">
            付款条件合计 {{ formatMoney(paymentTermsTotal) }} / 合同金额
            {{ formatMoney(contractForm.amount) }}（仅展示，不强制一致）
          </span>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitContract">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../utils/axios'
import { formatDateOnly } from '../utils/dateOnly'
import { canManageProjectFinancials } from '../utils/projectFinancials'
import { useUserStore } from '../stores/user'

const props = defineProps({
  project: {
    type: Object,
    required: true
  }
})

const userStore = useUserStore()
const contracts = ref([])
const loading = ref(false)
const saving = ref(false)
const detailLoadingId = ref(null)
const loadError = ref('')
const dialogVisible = ref(false)
const editingContractId = ref(null)
const initialPaymentTermsSnapshot = ref('[]')
const contractFormRef = ref(null)

const emptyPaymentTerm = () => ({
  id: null,
  termName: '',
  amount: null,
  condition: '',
  plannedDate: ''
})

const emptyForm = () => ({
  name: '',
  clientName: '',
  amount: null,
  status: 'UNSIGNED',
  signDate: '',
  planInitialAcceptanceDate: '',
  initialAcceptanceStatus: '',
  initialAcceptanceDate: '',
  planFinalAcceptanceDate: '',
  finalAcceptanceStatus: '',
  finalAcceptanceDate: '',
  paymentTerms: []
})

const contractForm = ref(emptyForm())

const canWriteContracts = computed(() => canManageProjectFinancials(userStore.user))
const contractDialogWidth = computed(() => (window.innerWidth < 1000 ? '96vw' : '960px'))
const contractDescriptionColumns = computed(() => (window.innerWidth < 768 ? 1 : 2))

const codePointLength = (value) => Array.from(value || '').length
const trimToNull = (value) => {
  const trimmed = (value || '').trim()
  return trimmed || null
}

const validateRequiredText = (message, maxLength) => (rule, value, callback) => {
  if (!value || !value.trim()) {
    callback(new Error(message))
    return
  }
  if (codePointLength(value.trim()) > maxLength) {
    callback(new Error(`${message.replace('请输入', '').replace('不能为空', '')}不能超过${maxLength}个字符`))
    return
  }
  callback()
}

const validatePositiveAmount = (message) => (rule, value, callback) => {
  if (value == null || !Number.isFinite(Number(value)) || Number(value) <= 0) {
    callback(new Error(message))
    return
  }
  callback()
}

const validateOptionalTextLength = (label, maxLength) => (rule, value, callback) => {
  if (codePointLength((value || '').trim()) > maxLength) {
    callback(new Error(`${label}不能超过${maxLength}个字符`))
    return
  }
  callback()
}

const validateDateOrder = (candidateGetter, baselineGetter, message) => (rule, value, callback) => {
  const candidate = candidateGetter()
  const baseline = baselineGetter()
  if (candidate && baseline && candidate < baseline) {
    callback(new Error(message))
    return
  }
  callback()
}

const rules = {
  name: [{ required: true, validator: validateRequiredText('请输入合同名称', 255), trigger: 'blur' }],
  clientName: [{ required: true, validator: validateRequiredText('请输入合同甲方', 255), trigger: 'blur' }],
  amount: [{ required: true, validator: validatePositiveAmount('合同金额必须大于0'), trigger: 'blur' }],
  status: [{ required: true, message: '请选择合同状态', trigger: 'change' }],
  signDate: [
    {
      validator: (rule, value, callback) => {
        if (contractForm.value.status === 'SIGNED' && !value) {
          callback(new Error('已签订合同必须填写签订日期'))
          return
        }
        if (contractForm.value.status !== 'SIGNED' && value) {
          callback(new Error('未签订合同不能填写签订日期'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ],
  initialAcceptanceStatus: [{ validator: validateOptionalTextLength('初验状态', 50), trigger: 'blur' }],
  finalAcceptanceStatus: [{ validator: validateOptionalTextLength('终验状态', 50), trigger: 'blur' }],
  planFinalAcceptanceDate: [
    {
      validator: validateDateOrder(
        () => contractForm.value.planFinalAcceptanceDate,
        () => contractForm.value.planInitialAcceptanceDate,
        '计划终验日期不能早于计划初验日期'
      ),
      trigger: 'change'
    }
  ],
  finalAcceptanceDate: [
    {
      validator: validateDateOrder(
        () => contractForm.value.finalAcceptanceDate,
        () => contractForm.value.initialAcceptanceDate,
        '终验日期不能早于初验日期'
      ),
      trigger: 'change'
    }
  ]
}

const termNameRules = [{ required: true, validator: validateRequiredText('请输入付款条件名称', 255), trigger: 'blur' }]
const termAmountRules = [{ required: true, validator: validatePositiveAmount('付款金额必须大于0'), trigger: 'blur' }]

const paymentTermsTotal = computed(() =>
  contractForm.value.paymentTerms.reduce((sum, term) => sum + (Number(term.amount) || 0), 0)
)

const fetchContracts = async () => {
  if (!props.project?.id) return
  loading.value = true
  loadError.value = ''
  try {
    const response = await api.get(`/api/projects/${props.project.id}/contracts`)
    contracts.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    console.error('获取项目合同失败:', error)
    contracts.value = []
    loadError.value = error.response?.status === 403 ? '您没有权限查看该项目合同' : '获取项目合同失败'
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  editingContractId.value = null
  initialPaymentTermsSnapshot.value = '[]'
  contractForm.value = emptyForm()
}

const openCreateDialog = () => {
  resetForm()
  dialogVisible.value = true
}

const copyTermToForm = (term) => ({
  id: term.id ?? null,
  termName: term.termName || '',
  amount: term.amount ?? null,
  condition: term.condition || '',
  plannedDate: term.plannedDate || ''
})

const serializePaymentTerms = (terms) =>
  JSON.stringify(
    (terms || []).map((term) => [
      term.id ?? null,
      (term.termName || '').trim(),
      term.amount == null ? null : Number(term.amount),
      trimToNull(term.condition),
      term.plannedDate || null
    ])
  )

const fillForm = (contract) => {
  editingContractId.value = contract.id
  contractForm.value = {
    name: contract.name || '',
    clientName: contract.clientName || '',
    amount: contract.amount ?? null,
    status: contract.status || 'UNSIGNED',
    signDate: contract.signDate || '',
    planInitialAcceptanceDate: contract.planInitialAcceptanceDate || '',
    initialAcceptanceStatus: contract.initialAcceptanceStatus || '',
    initialAcceptanceDate: contract.initialAcceptanceDate || '',
    planFinalAcceptanceDate: contract.planFinalAcceptanceDate || '',
    finalAcceptanceStatus: contract.finalAcceptanceStatus || '',
    finalAcceptanceDate: contract.finalAcceptanceDate || '',
    paymentTerms: (contract.paymentTerms || []).map(copyTermToForm)
  }
  initialPaymentTermsSnapshot.value = serializePaymentTerms(contractForm.value.paymentTerms)
}

const openEditDialog = async (contract) => {
  detailLoadingId.value = contract.id
  try {
    const response = await api.get(`/api/contracts/${contract.id}`)
    fillForm(response.data)
    dialogVisible.value = true
  } catch (error) {
    console.error('获取合同详情失败:', error)
  } finally {
    detailLoadingId.value = null
  }
}

const addPaymentTerm = () => {
  contractForm.value.paymentTerms.push(emptyPaymentTerm())
}

const removePaymentTerm = (index) => {
  contractForm.value.paymentTerms.splice(index, 1)
}

const movePaymentTerm = (index, direction) => {
  const targetIndex = index + direction
  if (targetIndex < 0 || targetIndex >= contractForm.value.paymentTerms.length) return
  const terms = contractForm.value.paymentTerms
  const [term] = terms.splice(index, 1)
  terms.splice(targetIndex, 0, term)
}

const validatePaymentTerms = () => {
  for (const [index, term] of contractForm.value.paymentTerms.entries()) {
    if (!term.termName || !term.termName.trim()) {
      return `第${index + 1}笔付款条件名称不能为空`
    }
    if (codePointLength(term.termName.trim()) > 255) {
      return `第${index + 1}笔付款条件名称不能超过255个字符`
    }
    if (term.amount == null || !Number.isFinite(Number(term.amount)) || Number(term.amount) <= 0) {
      return `第${index + 1}笔付款金额必须大于0`
    }
  }
  return null
}

const buildPayload = () => {
  const payload = {
    name: contractForm.value.name.trim(),
    clientName: contractForm.value.clientName.trim(),
    amount: Number(contractForm.value.amount),
    status: contractForm.value.status,
    signDate: contractForm.value.status === 'SIGNED' ? contractForm.value.signDate || null : null,
    planInitialAcceptanceDate: contractForm.value.planInitialAcceptanceDate || null,
    initialAcceptanceStatus: trimToNull(contractForm.value.initialAcceptanceStatus),
    initialAcceptanceDate: contractForm.value.initialAcceptanceDate || null,
    planFinalAcceptanceDate: contractForm.value.planFinalAcceptanceDate || null,
    finalAcceptanceStatus: trimToNull(contractForm.value.finalAcceptanceStatus),
    finalAcceptanceDate: contractForm.value.finalAcceptanceDate || null
  }

  if (
    !editingContractId.value ||
    serializePaymentTerms(contractForm.value.paymentTerms) !== initialPaymentTermsSnapshot.value
  ) {
    payload.paymentTerms = contractForm.value.paymentTerms.map((term, index) => ({
      id: term.id ?? undefined,
      termName: term.termName.trim(),
      amount: Number(term.amount),
      condition: trimToNull(term.condition),
      plannedDate: term.plannedDate || null,
      termOrder: index + 1
    }))
  }

  return payload
}

const submitContract = async () => {
  if (!contractFormRef.value) return
  const valid = await contractFormRef.value.validate().catch(() => false)
  const paymentTermError = validatePaymentTerms()
  if (paymentTermError) {
    ElMessage.error(paymentTermError)
    return
  }
  if (!valid) return

  saving.value = true
  try {
    const payload = buildPayload()
    if (editingContractId.value) {
      await api.put(`/api/contracts/${editingContractId.value}`, payload)
      ElMessage.success('合同更新成功')
    } else {
      await api.post(`/api/projects/${props.project.id}/contracts`, payload)
      ElMessage.success('合同创建成功')
    }
    dialogVisible.value = false
    await fetchContracts()
  } catch (error) {
    console.error('保存合同失败:', error)
  } finally {
    saving.value = false
  }
}

const formatContractStatus = (status) => ({ SIGNED: '已签订', UNSIGNED: '未签订' })[status] || status || '-'
const formatDate = (value) => formatDateOnly(value, '-') || '-'
const formatDateTime = (value) => {
  if (!value) return '-'
  const normalized = typeof value === 'string' ? value.replace(' ', 'T') : value
  const date = new Date(normalized)
  return Number.isNaN(date.getTime()) ? '-' : date.toLocaleString('zh-CN')
}
const formatMoney = (value) => {
  if (value == null || value === '') return '-'
  const number = Number(value)
  if (!Number.isFinite(number)) return '-'
  return `¥${number.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

watch(
  () => contractForm.value.status,
  (status) => {
    if (status !== 'SIGNED') {
      contractForm.value.signDate = ''
    }
  }
)

watch(
  () => props.project?.id,
  () => {
    fetchContracts()
  }
)

onMounted(() => {
  fetchContracts()
})
</script>

<style scoped>
.contract-manager__toolbar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.contract-manager__title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.contract-manager__hint {
  margin: 4px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.contract-manager__actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.contract-manager__alert {
  margin-bottom: 12px;
}

.contract-manager__table {
  width: 100%;
}

.contract-manager__expanded {
  padding: 8px 12px 12px;
}

.contract-manager__acceptance {
  margin-bottom: 14px;
}

.contract-manager__terms-title {
  margin: 0 0 8px;
  font-size: 14px;
}

.contract-manager__condition {
  white-space: pre-line;
}

.contract-manager__readonly {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.contract-form__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 16px;
}

.contract-form__grid--three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.contract-form__wide {
  width: 100%;
}

.contract-form__cell-form-item {
  margin-bottom: 0;
}

.contract-form__cell-form-item :deep(.el-form-item__content) {
  margin-left: 0 !important;
}

.contract-form__terms-table {
  width: 100%;
  margin-bottom: 12px;
}

.contract-form__terms-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.contract-form__terms-total {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

@media (max-width: 900px) {
  .contract-form__grid,
  .contract-form__grid--three {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .contract-manager__toolbar,
  .contract-manager__actions {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
