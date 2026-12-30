<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    :title="`报销详情 - ${data?.title || ''}`"
    width="900px"
    @close="handleClose"
  >
    <el-tabs v-model="activeTab" type="border-card">
      <!-- 基本信息 Tab -->
      <el-tab-pane label="基本信息" name="basic">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="报销ID">{{ data?.id }}</el-descriptions-item>
          <el-descriptions-item label="报销标题">{{ data?.title }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ data?.applicant?.realName }}</el-descriptions-item>
          <el-descriptions-item label="申请人账号">{{ data?.applicant?.username }}</el-descriptions-item>
          <el-descriptions-item label="所属部门">{{ data?.applicant?.department?.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="关联项目">{{ data?.project?.name || '-' }}</el-descriptions-item>
          <template v-if="data?.destination || data?.tripStart">
            <el-descriptions-item label="出差地点">{{ data?.destination || '-' }}</el-descriptions-item>
            <el-descriptions-item label="出差时间段">
              {{ data?.tripStart }} 至 {{ data?.tripEnd || data?.tripStart }}
            </el-descriptions-item>
          </template>
          <el-descriptions-item label="报销总金额">
            <span style="color: #f56c6c; font-weight: bold; font-size: 18px">
              ¥{{ data?.totalAmount }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="getStatusType(data?.status)">{{ getStatusText(data?.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ data?.createTime }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ data?.updateTime }}</el-descriptions-item>
          <el-descriptions-item label="报销说明" :span="2">
            {{ data?.description || '无' }}
          </el-descriptions-item>
        </el-descriptions>
      </el-tab-pane>

      <!-- 费用明细 Tab -->
      <el-tab-pane label="费用明细" name="items">
        <el-table :data="data?.items || []" border stripe>
          <el-table-column prop="expenseDate" label="费用日期" width="120" align="center" />
          <el-table-column prop="itemCategory" label="费用类别" width="120" align="center" />
          <el-table-column prop="description" label="费用说明" min-width="200" />
          <el-table-column label="是否替票" width="120" align="center">
            <template #default="scope">
              {{ scope.row.hasReplacementTicket ? '含' : '不含' }}
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="180" />
          <el-table-column prop="amount" label="金额(元)" width="120" align="right">
            <template #default="scope">
              <span style="color: #f56c6c; font-weight: bold">¥{{ scope.row.amount }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="invoiceNumber" label="发票号" width="150" align="center" />
          <el-table-column label="附件" width="100" align="center">
            <template #default="scope">
              <el-tag v-if="scope.row.attachment" type="success" size="small">有</el-tag>
              <el-tag v-else type="info" size="small">无</el-tag>
            </template>
          </el-table-column>
        </el-table>

        <el-divider />

        <el-row :gutter="20">
          <el-col :span="12">
            <el-statistic title="明细数量" :value="data?.items?.length || 0" />
          </el-col>
          <el-col :span="12">
            <el-statistic title="总计金额" :value="data?.totalAmount || 0" :precision="2" prefix="¥" />
          </el-col>
        </el-row>
      </el-tab-pane>

      <!-- 附件 Tab -->
      <el-tab-pane label="附件" name="attachments">
        <div v-if="data?.attachments && data.attachments.length > 0">
          <div class="file-list-container">
            <div
              v-for="(attachment, index) in data.attachments"
              :key="index"
              class="file-card"
            >
              <div 
                class="file-preview"
                :class="{ clickable: !isImage(attachment) }"
                @click="!isImage(attachment) && openPreview(attachment)"
              >
                <el-image
                  v-if="isImage(attachment)"
                  :src="getImagePreviewUrl(attachment)"
                  fit="cover"
                  class="preview-image"
                  :preview-src-list="getImageAttachments()"
                  :initial-index="getImageIndex(attachment)"
                  :preview-teleported="true"
                  :hide-on-click-modal="true"
                  :z-index="9999"
                  @click.stop
                />
                <el-icon v-else :size="48" :color="getFileIconColor(attachment)">
                  <component :is="getFileIcon(attachment)" />
                </el-icon>
              </div>
              <div class="file-info">
                <div class="file-name" :title="getFileName(attachment)">
                  {{ getFileName(attachment) }}
                </div>
                <div class="file-actions">
                  <el-button size="small" text class="file-action-button" @click.stop="openPreview(attachment)">
                    预览
                  </el-button>
                  <el-button size="small" text class="file-action-button" @click.stop="downloadAttachment(attachment)">
                    下载
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无附件" :image-size="60" />
      </el-tab-pane>

      <!-- 审批历史 Tab -->
      <el-tab-pane label="审批历史" name="approval">
        <el-timeline>
          <el-timeline-item
            v-for="(record, index) in approvalHistory"
            :key="index"
            :timestamp="record.timestamp"
            :type="record.type"
            placement="top"
          >
            <el-card>
              <h4>{{ record.title }}</h4>
              <p><strong>操作人:</strong> {{ record.operator }}</p>
              <p v-if="record.comment"><strong>意见:</strong> {{ record.comment }}</p>
              <p><strong>时间:</strong> {{ record.timestamp }}</p>
            </el-card>
          </el-timeline-item>
        </el-timeline>
      </el-tab-pane>

      <!-- 财务审查 Tab -->
      <el-tab-pane label="财务审查" name="finance">
        <el-timeline v-if="data?.status === 'PENDING_FINANCE_REVIEW' || hasFinanceReview">
          <el-timeline-item
            v-if="data?.status === 'PENDING_FINANCE_REVIEW'"
            timestamp="待审查"
            type="warning"
            placement="top"
          >
            <el-alert
              title="等待财务审查"
              type="warning"
              description="此申请正在等待财务人员进行审查"
              :closable="false"
              show-icon
            />
          </el-timeline-item>

          <el-timeline-item
            v-for="review in financeReviews"
            :key="review.id"
            :timestamp="review.reviewTime"
            :type="review.decision === 'APPROVE' ? 'success' : 'danger'"
            placement="top"
          >
            <el-card>
              <h4>{{ review.decision === 'APPROVE' ? '审查通过' : '审查拒绝' }}</h4>
              <p><strong>审查人:</strong> {{ review.reviewerName }}</p>
              <p v-if="review.comment"><strong>审查意见:</strong> {{ review.comment }}</p>
              <p><strong>审查时间:</strong> {{ review.reviewTime }}</p>
            </el-card>
          </el-timeline-item>
        </el-timeline>

        <el-empty v-else description="暂无财务审查记录" />
      </el-tab-pane>
    </el-tabs>

    <template #footer>
      <el-button @click="handleClose">关闭</el-button>
    </template>
  </el-dialog>

  <!-- 附件预览对话框 -->
  <el-dialog
    v-model="previewVisible"
    width="80%"
    :close-on-click-modal="false"
    :append-to-body="true"
    class="attachment-preview-dialog"
    @closed="resetPreview"
  >
    <template #header>
      <span>{{ previewTitle || '附件预览' }}</span>
    </template>
    <div v-loading="previewLoading" class="preview-body">
      <div v-if="previewError" class="preview-error">{{ previewError }}</div>
      <template v-else>
        <img v-if="previewType === 'image'" :src="previewUrl" class="preview-image-full" alt="preview" />
        <iframe v-else-if="previewType === 'pdf'" :src="previewUrl" class="preview-iframe" />
        <div v-else-if="previewType === 'docx'" class="docx-container" v-html="docxHtml" />
        <div v-else-if="previewType === 'xlsx'" class="xlsx-container">
          <el-tabs v-model="activeSheetName" type="card">
            <el-tab-pane v-for="sheet in previewSheets" :key="sheet.name" :label="sheet.name" :name="sheet.name">
              <div class="xlsx-table-wrapper">
                <table class="xlsx-table">
                  <thead>
                    <tr>
                      <th v-for="(header, index) in sheet.headers" :key="`${sheet.name}-h-${index}`">
                        {{ header }}
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="(row, rowIndex) in sheet.rows" :key="`${sheet.name}-r-${rowIndex}`">
                      <td v-for="(cell, cellIndex) in row" :key="`${sheet.name}-c-${rowIndex}-${cellIndex}`">
                        {{ cell }}
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </el-tab-pane>
          </el-tabs>
        </div>
        <div v-else-if="previewType === 'zip'" class="zip-container">
          <el-table :data="zipEntries" size="small" style="width: 100%">
            <el-table-column prop="name" label="文件" min-width="220" />
            <el-table-column prop="type" label="类型" width="120" />
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <el-button
                  size="small"
                  text
                  :disabled="!row.previewable"
                  @click="openZipEntry(row)"
                >
                  预览
                </el-button>
                <el-button size="small" text @click="downloadZipEntry(row)">下载</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="zip-tip">仅支持小压缩包，预览范围仅限图片、PDF、DOCX、XLSX。</div>
        </div>
        <div v-else class="preview-error">暂不支持该格式预览，请下载查看。</div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Grid, Folder } from '@element-plus/icons-vue'
import axios from '@/utils/axios'
import { 
  formatMoney, 
  formatDate, 
  formatReimbursementStatus, 
  getReimbursementStatusTagType 
} from '@/utils/format.js'
import { loadMammoth, loadJSZip, loadXlsx } from '@/utils/documentPreview'

const props = defineProps({
  visible: {
    type: Boolean,
    required: true
  },
  data: {
    type: Object,
    default: null
  }
})

const emit = defineEmits(['close', 'update:visible'])

const activeTab = ref('basic')

// 预览状态
const previewVisible = ref(false)
const previewLoading = ref(false)
const previewError = ref('')
const previewType = ref('unknown')
const previewTitle = ref('')
const previewUrl = ref('')
const docxHtml = ref('')
const previewSheets = ref([])
const activeSheetName = ref('')
const zipEntries = ref([])
let previewObjectUrl = null

// 计算是否有财务审查记录
const hasFinanceReview = computed(() => {
  return props.data?.financeReviews && props.data.financeReviews.length > 0
})

// 财务审查记录
const financeReviews = computed(() => {
  return props.data?.financeReviews || []
})

// 审批历史(模拟数据,实际应该从后端获取)
const approvalHistory = computed(() => {
  const history = []

  // 提交记录
  if (props.data?.createTime) {
    history.push({
      title: '提交申请',
      operator: props.data?.applicant?.realName || '未知',
      timestamp: props.data.createTime,
      type: 'primary',
      comment: props.data?.description || '提交报销申请'
    })
  }

  // 财务审查记录
  if (hasFinanceReview.value) {
    financeReviews.value.forEach(review => {
      history.push({
        title: review.decision === 'APPROVE' ? '财务审查通过' : '财务审查拒绝',
        operator: review.reviewerName,
        timestamp: review.reviewTime,
        type: review.decision === 'APPROVE' ? 'success' : 'danger',
        comment: review.comment
      })
    })
  }

  // 领导审批记录(如果有)
  if (props.data?.status === 'APPROVED' || props.data?.status === 'REJECTED') {
    history.push({
      title: props.data?.status === 'APPROVED' ? '领导审批通过' : '领导审批拒绝',
      operator: props.data?.approver?.realName || '系统',
      timestamp: props.data?.approvalTime || props.data?.updateTime,
      type: props.data?.status === 'APPROVED' ? 'success' : 'danger',
      comment: props.data?.approvalComment || '审批完成'
    })
  }

  return history
})

// 获取状态文本
const getStatusText = (status) => formatReimbursementStatus(status)

// 获取状态标签类型
const getStatusType = (status) => getReimbursementStatusTagType(status)

const handleClose = () => {
  emit('close')
  emit('update:visible', false)
}

// 监听visible变化,重置tab
watch(() => props.visible, (newVal) => {
  if (newVal) {
    activeTab.value = 'basic'
  }
})

// 附件相关逻辑
const getAttachmentUrl = (attachment) => {
  return typeof attachment === 'string' ? attachment : attachment.url
}

const getFileName = (attachment) => {
  if (typeof attachment === 'string') {
    return attachment.substring(attachment.lastIndexOf('/') + 1)
  }
  return attachment.originalName || attachment.url.substring(attachment.url.lastIndexOf('/') + 1)
}

const isImage = (attachment) => {
  const url = getAttachmentUrl(attachment)
  return /\.(jpg|jpeg|png|gif|bmp|webp|tiff)$/i.test(url)
}

const getFileExtension = (nameOrUrl) => {
  if (!nameOrUrl) return ''
  const cleaned = nameOrUrl.split('?')[0].split('#')[0]
  const dotIndex = cleaned.lastIndexOf('.')
  return dotIndex > -1 ? cleaned.substring(dotIndex + 1).toLowerCase() : ''
}

const normalizeAttachmentPath = (rawUrl) => {
  if (!rawUrl) return ''
  try {
    if (rawUrl.startsWith('http://') || rawUrl.startsWith('https://')) {
      return new URL(rawUrl).pathname
    }
  } catch (error) {
    console.warn('Failed to parse attachment url:', error)
  }
  return rawUrl
}

const buildPreviewUrl = (rawUrl, download = false) => {
  const path = normalizeAttachmentPath(rawUrl)
  const params = new URLSearchParams({ path })
  if (download) {
    params.append('download', '1')
  }
  return `/api/files/preview?${params.toString()}`
}

const getImagePreviewUrl = (attachment) => {
  return buildPreviewUrl(getAttachmentUrl(attachment))
}

const getImageAttachments = () => {
  if (!props.data?.attachments) return []
  return props.data.attachments
    .filter((att) => isImage(att))
    .map((att) => getImagePreviewUrl(att))
}

const getImageIndex = (attachment) => {
  const url = getImagePreviewUrl(attachment)
  return getImageAttachments().indexOf(url)
}

const getFileIcon = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return Document
  if (url.endsWith('.doc') || url.endsWith('.docx')) return Document
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return Grid
  if (url.endsWith('.zip')) return Folder
  return Document
}

const getFileIconColor = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return '#F40F02'
  if (url.endsWith('.doc') || url.endsWith('.docx')) return '#2B579A'
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return '#217346'
  if (url.endsWith('.zip')) return '#FFB900'
  return '#909399'
}

const downloadAttachment = async (attachment) => {
  try {
    const url = getAttachmentUrl(attachment)
    const filename = getFileName(attachment)
    const response = await axios.get(buildPreviewUrl(url, true), {
      responseType: 'blob'
    })
    const blob = new Blob([response.data])
    const objectUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = objectUrl
    link.download = filename || 'download'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(objectUrl)
  } catch (error) {
    console.error('附件下载失败:', error)
    ElMessage.error('下载失败，请稍后重试')
  }
}

const cleanupObjectUrl = () => {
  if (previewObjectUrl) {
    URL.revokeObjectURL(previewObjectUrl)
    previewObjectUrl = null
  }
}

const resetPreview = () => {
  previewLoading.value = false
  previewError.value = ''
  previewType.value = 'unknown'
  previewTitle.value = ''
  previewUrl.value = ''
  docxHtml.value = ''
  previewSheets.value = []
  activeSheetName.value = ''
  zipEntries.value = []
  cleanupObjectUrl()
}

const fetchArrayBuffer = async (url) => {
  const response = await axios.get(buildPreviewUrl(url), {
    responseType: 'arraybuffer'
  })
  return response.data
}

const buildSheetPreview = (sheetName, rows) => {
  if (!rows || rows.length === 0) {
    return { name: sheetName, headers: ['(空表)'], rows: [] }
  }
  const headers = rows[0].map((cell, index) => (cell ? String(cell) : `列${index + 1}`))
  const bodyRows = rows.slice(1, 201).map((row) => headers.map((_, index) => row?.[index] ?? ''))
  return { name: sheetName, headers, rows: bodyRows }
}

const openPreview = async (attachment) => {
  const url = getAttachmentUrl(attachment)
  const fileName = getFileName(attachment)
  const ext = getFileExtension(fileName || url)

  previewVisible.value = true
  previewLoading.value = true
  previewError.value = ''
  previewTitle.value = fileName
  previewType.value = 'unknown'
  cleanupObjectUrl()

  try {
    if (isImage(attachment)) {
      previewType.value = 'image'
      previewUrl.value = buildPreviewUrl(url)
      return
    }
    if (ext === 'pdf') {
      const buffer = await fetchArrayBuffer(url)
      const blob = new Blob([buffer], { type: 'application/pdf' })
      previewObjectUrl = URL.createObjectURL(blob)
      previewType.value = 'pdf'
      previewUrl.value = previewObjectUrl
      return
    }
    if (ext === 'docx') {
      const [buffer, mammoth] = await Promise.all([fetchArrayBuffer(url), loadMammoth()])
      const result = await mammoth.convertToHtml({ arrayBuffer: buffer })
      docxHtml.value = result.value || ''
      previewType.value = 'docx'
      return
    }
    if (ext === 'xlsx' || ext === 'xls') {
      const [buffer, XLSX] = await Promise.all([fetchArrayBuffer(url), loadXlsx()])
      const workbook = XLSX.read(buffer, { type: 'array' })
      const sheets = workbook.SheetNames.map((name) => {
        const sheet = workbook.Sheets[name]
        const rows = XLSX.utils.sheet_to_json(sheet, { header: 1, blankrows: false })
        return buildSheetPreview(name, rows)
      })
      previewSheets.value = sheets
      activeSheetName.value = sheets[0]?.name || ''
      previewType.value = 'xlsx'
      return
    }
    if (ext === 'zip') {
      const [buffer, JSZip] = await Promise.all([fetchArrayBuffer(url), loadJSZip()])
      const zip = await JSZip.loadAsync(buffer)
      const files = Object.values(zip.files).filter((file) => !file.dir)
      zipEntries.value = files.slice(0, 200).map((file) => {
        const entryExt = getFileExtension(file.name)
        const previewable = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'pdf', 'docx', 'xlsx', 'xls'].includes(
          entryExt
        )
        return {
          name: file.name,
          type: entryExt || '未知',
          entry: file,
          previewable
        }
      })
      previewType.value = 'zip'
      return
    }
    previewError.value = '暂不支持该格式预览，请下载查看。'
  } catch (error) {
    console.error('附件预览失败:', error)
    previewError.value = '预览失败，请下载后查看。'
  } finally {
    previewLoading.value = false
  }
}

const openZipEntry = async (row) => {
  if (!row?.entry) return
  previewLoading.value = true
  previewError.value = ''
  cleanupObjectUrl()

  try {
    const buffer = await row.entry.async('arraybuffer')
    const entryExt = getFileExtension(row.name)
    previewTitle.value = row.name

    if (['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'pdf', 'docx', 'xlsx', 'xls'].includes(entryExt)) {
      if (['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp'].includes(entryExt)) {
        const blob = new Blob([buffer])
        previewObjectUrl = URL.createObjectURL(blob)
        previewUrl.value = previewObjectUrl
        previewType.value = 'image'
      } else if (entryExt === 'pdf') {
        const blob = new Blob([buffer], { type: 'application/pdf' })
        previewObjectUrl = URL.createObjectURL(blob)
        previewUrl.value = previewObjectUrl
        previewType.value = 'pdf'
      } else if (entryExt === 'docx') {
        const mammoth = await loadMammoth()
        const result = await mammoth.convertToHtml({ arrayBuffer: buffer })
        docxHtml.value = result.value || ''
        previewType.value = 'docx'
      } else if (entryExt === 'xlsx' || entryExt === 'xls') {
        const XLSX = await loadXlsx()
        const workbook = XLSX.read(buffer, { type: 'array' })
        const sheets = workbook.SheetNames.map((name) => {
          const sheet = workbook.Sheets[name]
          const rows = XLSX.utils.sheet_to_json(sheet, { header: 1, blankrows: false })
          return buildSheetPreview(name, rows)
        })
        previewSheets.value = sheets
        activeSheetName.value = sheets[0]?.name || ''
        previewType.value = 'xlsx'
      }
    } else {
      previewError.value = '暂不支持该格式预览，请下载查看。'
    }
  } catch (error) {
    console.error('ZIP 条目预览失败:', error)
    previewError.value = '预览失败，请下载后查看。'
  } finally {
    previewLoading.value = false
  }
}

const downloadZipEntry = async (row) => {
  if (!row?.entry) return
  try {
    const blob = await row.entry.async('blob')
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = row.name.split('/').pop() || 'download'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
  } catch (error) {
    console.error('ZIP 下载失败:', error)
    ElMessage.error('下载失败，请稍后重试')
  }
}
</script>

<style scoped>
:deep(.el-descriptions__label) {
  width: 120px;
  font-weight: 500;
}

:deep(.el-timeline-item__timestamp) {
  font-weight: 500;
}

:deep(.el-timeline-item__wrapper) {
  padding-left: 20px;
}

:deep(.el-card) {
  margin-bottom: 10px;
}

:deep(.el-card h4) {
  margin: 0 0 10px 0;
  font-size: 16px;
  color: #303133;
}

:deep(.el-card p) {
  margin: 5px 0;
  color: #606266;
}

/* 附件列表样式 */
.file-list-container {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 16px;
}

.file-card {
  width: 120px;
  height: 160px;
  background: #fff;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  padding: 8px;
  box-sizing: border-box;
  transition: all 0.3s;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.file-card:hover {
  border-color: #409eff;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  transform: translateY(-2px);
}

.file-preview {
  width: 100px;
  height: 100px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  border-radius: 6px;
  margin-bottom: 8px;
  overflow: hidden;
  flex-shrink: 0;
}

.file-preview.clickable {
  cursor: pointer;
}

.file-preview :deep(.el-image),
.file-preview .preview-image {
  width: 100%;
  height: 100%;
}

.file-preview :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.file-info {
  width: 100%;
  text-align: center;
}

.file-name {
  font-size: 12px;
  color: #606266;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 4px;
}

.file-actions {
  display: flex;
  justify-content: center;
  gap: 4px;
}

.file-action-button {
  padding: 0;
}

/* 预览对话框样式 */
.attachment-preview-dialog :deep(.el-dialog__body) {
  padding-top: 0;
}

.preview-body {
  min-height: 400px;
}

.preview-error {
  color: #f56c6c;
  text-align: center;
  padding: 40px 0;
}

.preview-image-full {
  width: 100%;
  max-height: 70vh;
  object-fit: contain;
}

.preview-iframe {
  width: 100%;
  height: 70vh;
  border: none;
}

.docx-container {
  max-height: 70vh;
  overflow: auto;
  padding: 20px;
  background: #fff;
  border: 1px solid #ebeef5;
}

.xlsx-container {
  max-height: 70vh;
  overflow: hidden;
}

.xlsx-table-wrapper {
  max-height: 60vh;
  overflow: auto;
  border: 1px solid #ebeef5;
}

.xlsx-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.xlsx-table th,
.xlsx-table td {
  border: 1px solid #ebeef5;
  padding: 8px;
  text-align: left;
  white-space: nowrap;
}

.xlsx-table th {
  background-color: #f5f7fa;
  font-weight: bold;
}

.zip-container {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.zip-tip {
  font-size: 12px;
  color: #909399;
  text-align: right;
}
</style>
