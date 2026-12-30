<template>
  <el-dialog
    v-model="dialogVisible"
    width="70%"
    class="reimbursement-detail-dialog"
    :close-on-click-modal="true"
    :close-on-press-escape="true"
    @close="handleClose"
  >
    <template #header>
      <span>报销详情</span>
    </template>
    <div v-loading="loading" style="min-height: 200px">
      <div v-if="reimbursementData">
        <el-descriptions class="reimbursement-summary" :column="2" border>
          <el-descriptions-item label="标题">{{ reimbursementData.title }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{
            reimbursementData.applicant?.realName || reimbursementData.applicant?.username || '未知'
          }}</el-descriptions-item>
          <el-descriptions-item label="项目">{{ reimbursementData.project?.name || '无' }}</el-descriptions-item>
          <template v-if="reimbursementData.destination || reimbursementData.tripStart">
            <el-descriptions-item label="出差地点">{{ reimbursementData.destination || '无' }}</el-descriptions-item>
            <el-descriptions-item label="出差时间段">
              {{ reimbursementData.tripStart }} 至 {{ reimbursementData.tripEnd || reimbursementData.tripStart }}
            </el-descriptions-item>
          </template>
          <el-descriptions-item label="状态">
            <el-tag :type="getReimbursementStatusTagType(reimbursementData.status)">
              {{ formatReimbursementStatus(reimbursementData.status) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDate(reimbursementData.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="总金额">{{ formatMoney(reimbursementData.totalAmount) }}</el-descriptions-item>
        </el-descriptions>

        <BaseTable class="desktop-reimbursement-detail-items" :data="reimbursementData.items" :columns="itemColumns" :show-pagination="false" style="margin-top: 20px">
          <template #expenseDate="{ row }">
            {{ formatDate(row.expenseDate) }}
          </template>
          <template #replacement="{ row }">
            {{ row.hasReplacementTicket ? '含' : '不含' }}
          </template>
          <template #amount="{ row }">
            {{ formatMoney(row.amount) }}
          </template>
          <template #budget="{ row }">
            {{ row.budget?.name || row.budgetItem?.name || '无' }}
          </template>
        </BaseTable>
        <section class="mobile-reimbursement-detail-items">
          <article v-for="(item, index) in reimbursementData.items" :key="item.id || index" class="mobile-reimbursement-detail-item">
            <header>
              <h4>费用明细 {{ index + 1 }}</h4>
              <strong>{{ formatMoney(item.amount) }}</strong>
            </header>
            <dl>
              <dt>日期</dt><dd>{{ formatDate(item.expenseDate) }}</dd>
              <dt>类别</dt><dd>{{ item.itemCategory || '-' }}</dd>
              <dt>预算来源</dt><dd>{{ item.budget?.name || item.budgetItem?.name || '无' }}</dd>
              <dt>是否替票</dt><dd>{{ item.hasReplacementTicket ? '含' : '不含' }}</dd>
              <dt v-if="item.remark">备注</dt><dd v-if="item.remark">{{ item.remark }}</dd>
            </dl>
            <p v-if="item.description" class="mobile-reimbursement-detail-item__description">{{ item.description }}</p>
          </article>
        </section>

        <el-divider>附件</el-divider>
        <div v-if="reimbursementData.attachments && reimbursementData.attachments.length > 0">
          <div class="file-list-container">
            <div
              v-for="(attachment, index) in reimbursementData.attachments"
              :key="index"
              class="file-card"
            >
              <!-- 文件预览/图标 -->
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

              <!-- 文件信息 -->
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
        <div v-else>
          <el-empty description="暂无附件" :image-size="60" />
        </div>
      </div>
      <div v-else-if="!loading" style="text-align: center; color: #999; padding: 40px">无数据</div>
    </div>
    <template #footer>
      <el-button @click="handleClose">关闭</el-button>
    </template>
  </el-dialog>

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
          <el-tabs v-model="activeSheetName">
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
          <BaseTable :data="zipEntries" :columns="zipColumns" :show-pagination="false" size="small">
            <template #action="{ row }">
              <el-button size="small" text :disabled="!row.previewable" @click="openZipEntry(row)">预览</el-button>
              <el-button size="small" text @click="downloadZipEntry(row)">下载</el-button>
            </template>
          </BaseTable>
          <div class="zip-tip">仅支持小压缩包，预览范围仅限图片、PDF、DOCX、XLSX。</div>
        </div>
        <div v-else class="preview-error">暂不支持该格式预览，请下载查看。</div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Picture, Document, Grid, Folder } from '@element-plus/icons-vue'
import api from '../utils/axios.js'
import { formatMoney, formatDate, formatReimbursementStatus, getReimbursementStatusTagType } from '../utils/format.js'
import { loadMammoth, loadJSZip, loadXlsx } from '@/utils/documentPreview'
import BaseTable from '@/components/BaseTable.vue'

// Props
const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  reimbursement: {
    type: [Object, Number],
    default: null
  }
})

// Emits
const emit = defineEmits(['close'])

// Local state
const dialogVisible = ref(props.visible)
const reimbursementData = ref(null)
const loading = ref(false)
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

const itemColumns = [
  { prop: 'expenseDate', label: '日期', width: 150, slot: 'expenseDate' },
  { prop: 'itemCategory', label: '类别', width: 150 },
  { prop: 'description', label: '描述' },
  { prop: 'replacement', label: '是否替票', width: 110, slot: 'replacement' },
  { prop: 'remark', label: '备注', minWidth: 180 },
  { prop: 'amount', label: '金额 (¥)', width: 150, slot: 'amount' },
  { prop: 'budget', label: '预算来源', width: 200, slot: 'budget' }
]

const zipColumns = [
  { prop: 'name', label: '文件', minWidth: 220 },
  { prop: 'type', label: '类型', width: 120 },
  { prop: 'action', label: '操作', width: 160, slot: 'action' }
]

// Fetch reimbursement data
const fetchData = async () => {
  console.log('ReimbursementDetail fetchData called with:', props.reimbursement)
  console.log('Type of reimbursement prop:', typeof props.reimbursement)

  if (typeof props.reimbursement === 'number') {
    // Fetch by ID
    console.log('Fetching by ID:', props.reimbursement)
    loading.value = true
    try {
      const response = await api.get(`/api/oa/reimbursement/${props.reimbursement}`)
      console.log('API response in detail component:', response.data)
      reimbursementData.value = response.data.data || response.data
    } catch (error) {
      console.error('获取报销信息失败:', error)
      ElMessage.error('获取报销信息失败')
      reimbursementData.value = null
    } finally {
      loading.value = false
    }
  } else if (props.reimbursement) {
    // Use provided object
    console.log('Using provided object:', props.reimbursement)
    reimbursementData.value = props.reimbursement
  } else {
    console.log('No reimbursement data provided')
    reimbursementData.value = null
  }

  console.log('Final reimbursementData in detail component:', reimbursementData.value)
}

// Watch visible prop
watch(
  () => props.visible,
  (newVal) => {
    console.log('Visible changed to:', newVal)
    dialogVisible.value = newVal
    if (newVal && props.reimbursement) {
      console.log('Calling fetchData from visible watch')
      fetchData()
    }
  },
  { immediate: true }
)

// Watch reimbursement prop
watch(
  () => props.reimbursement,
  (newVal) => {
    console.log('Reimbursement prop changed to:', newVal)
    if (newVal && props.visible) {
      console.log('Calling fetchData from reimbursement watch')
      fetchData()
    }
  },
  { immediate: true }
)

// 格式化函数现在从统一的格式化工具导入

// 判断是否为图片（兼容新旧格式）
function isImage(attachment) {
  const url = getAttachmentUrl(attachment)
  return /\.(jpg|jpeg|png|gif|bmp|webp|tiff)$/i.test(url)
}

// 获取文件名（兼容新旧格式）
function getFileName(attachment) {
  if (typeof attachment === 'string') {
    // 旧格式：纯字符串URL
    return attachment.substring(attachment.lastIndexOf('/') + 1)
  } else {
    // 新格式：{ url, originalName }
    return attachment.originalName || attachment.url.substring(attachment.url.lastIndexOf('/') + 1)
  }
}

// 获取附件URL（兼容新旧格式）
function getAttachmentUrl(attachment) {
  return typeof attachment === 'string' ? attachment : attachment.url
}

function getImagePreviewUrl(attachment) {
  return buildPreviewUrl(getAttachmentUrl(attachment))
}

function getDownloadUrl(attachment) {
  return buildPreviewUrl(getAttachmentUrl(attachment), true)
}

const downloadAttachment = async (attachment) => {
  try {
    const url = getAttachmentUrl(attachment)
    const filename = getFileName(attachment)
    const response = await api.get(buildPreviewApiRequestUrl(url) + '&download=1', {
      responseType: 'blob',
      skipGlobalErrorHandler: true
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

const buildPreviewApiRequestUrl = (rawUrl) => {
  const path = normalizeAttachmentPath(rawUrl)
  const params = new URLSearchParams({ path })
  return `/api/files/preview?${params.toString()}`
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
  const response = await api.get(buildPreviewApiRequestUrl(url), {
    responseType: 'arraybuffer',
    skipGlobalErrorHandler: true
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
    if (ext === 'doc') {
      previewError.value = '暂不支持 .doc 格式预览，请下载查看。'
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

    if (['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp'].includes(entryExt)) {
      const blob = new Blob([buffer])
      previewObjectUrl = URL.createObjectURL(blob)
      previewUrl.value = previewObjectUrl
      previewType.value = 'image'
      return
    }
    if (entryExt === 'pdf') {
      const blob = new Blob([buffer], { type: 'application/pdf' })
      previewObjectUrl = URL.createObjectURL(blob)
      previewUrl.value = previewObjectUrl
      previewType.value = 'pdf'
      return
    }
    if (entryExt === 'docx') {
      const mammoth = await loadMammoth()
      const result = await mammoth.convertToHtml({ arrayBuffer: buffer })
      docxHtml.value = result.value || ''
      previewType.value = 'docx'
      return
    }
    if (entryExt === 'xlsx' || entryExt === 'xls') {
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
      return
    }
    previewError.value = '暂不支持该格式预览，请下载查看。'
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

// 获取图片附件列表
function getImageAttachments() {
  if (!reimbursementData.value?.attachments) return []
  return reimbursementData.value.attachments
    .filter((attachment) => isImage(attachment))
    .map((attachment) => getImagePreviewUrl(attachment))
}

// 获取图片索引
function getImageIndex(attachment) {
  const url = getImagePreviewUrl(attachment)
  const imageAttachments = getImageAttachments()
  return imageAttachments.indexOf(url)
}

// 获取文件类型图标（兼容新旧格式）
const getFileIcon = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return Document
  if (url.endsWith('.doc') || url.endsWith('.docx')) return Document
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return Grid
  if (url.endsWith('.zip')) return Folder
  return Document
}

// 获取文件图标颜色（兼容新旧格式）
const getFileIconColor = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return '#F40F02'
  if (url.endsWith('.doc') || url.endsWith('.docx')) return '#2B579A'
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return '#217346'
  if (url.endsWith('.zip')) return '#FFB900'
  return '#909399'
}

// Handle close action
const handleClose = () => {
  dialogVisible.value = false
  emit('close')
}
</script>

<style scoped>
/* 附件列表样式优化 */
.file-list-container {
  display: flex !important;
  flex-wrap: wrap !important;
  gap: 16px !important;
  margin-top: 16px;
  width: 100%;
}

.file-card {
  position: relative;
  width: 120px !important;
  height: 160px !important; /* 固定高度 */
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
  width: 100px !important;
  height: 100px !important;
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

/* 强制图片填满容器 */
.file-preview :deep(.el-image),
.file-preview .preview-image {
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
}

.file-preview :deep(.el-image__inner) {
  width: 100%;
  height: 100%;
  object-fit: cover !important;
}

.file-info {
  width: 100%;
  text-align: center;
}

.file-name {
  font-size: 12px;
  color: #606266;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.2;
}

.file-link {
  font-size: 12px;
  color: #606266;
  text-decoration: none;
}

.file-link:hover {
  color: #409eff;
}

.file-actions {
  display: flex;
  justify-content: center;
  gap: 6px;
}

.file-action-button {
  padding: 0;
}

.attachment-preview-dialog :deep(.el-dialog__body) {
  padding-top: 10px;
}

.preview-body {
  min-height: 320px;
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
  padding: 16px;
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
  padding: 6px 8px;
  text-align: left;
  white-space: nowrap;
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

.mobile-reimbursement-detail-items {
  display: none;
}

@media (max-width: 768px) {
  .reimbursement-detail-dialog :deep(.el-dialog) {
    width: calc(100% - 24px) !important;
    max-height: calc(100dvh - 24px);
    margin: 12px auto;
  }

  .reimbursement-detail-dialog :deep(.el-dialog__body) {
    max-height: calc(100dvh - 148px);
    overflow-y: auto;
  }

  .reimbursement-summary :deep(.el-descriptions__table) {
    display: block;
  }

  .reimbursement-summary :deep(.el-descriptions__body tr),
  .reimbursement-summary :deep(.el-descriptions__body td),
  .reimbursement-summary :deep(.el-descriptions__body th) {
    display: block;
    width: 100%;
    box-sizing: border-box;
  }

  .reimbursement-summary :deep(.el-descriptions__label) {
    padding-bottom: 4px;
    border-bottom: 0;
    color: var(--oa-text-secondary);
  }

  .reimbursement-summary :deep(.el-descriptions__content) {
    padding-top: 0;
    border-top: 0;
  }

  .desktop-reimbursement-detail-items {
    display: none;
  }

  .mobile-reimbursement-detail-items {
    display: grid;
    gap: 12px;
    margin-top: 16px;
  }

  .mobile-reimbursement-detail-item {
    padding: 14px;
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-primary);
  }

  .mobile-reimbursement-detail-item header {
    display: flex;
    justify-content: space-between;
    gap: 12px;
  }

  .mobile-reimbursement-detail-item h4 { margin: 0; color: var(--oa-text-primary); }
  .mobile-reimbursement-detail-item strong { color: var(--oa-warning-color); }
  .mobile-reimbursement-detail-item dl { display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 8px 12px; margin: 12px 0 0; font-size: var(--oa-font-size-sm); }
  .mobile-reimbursement-detail-item dt { color: var(--oa-text-secondary); }
  .mobile-reimbursement-detail-item dd { margin: 0; color: var(--oa-text-regular); overflow-wrap: anywhere; }
  .mobile-reimbursement-detail-item__description { margin: 12px 0 0; padding-top: 12px; border-top: 1px solid var(--oa-border-lighter); color: var(--oa-text-regular); overflow-wrap: anywhere; }

  .file-list-container { grid-template-columns: repeat(2, minmax(0, 1fr)); }

  .attachment-preview-dialog :deep(.el-dialog) {
    width: calc(100% - 24px) !important;
    margin: 12px auto;
  }

  .preview-body,
  .preview-iframe { min-height: 0; height: 58dvh; }
}
</style>
