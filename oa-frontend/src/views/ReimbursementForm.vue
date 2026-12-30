<template>
  <div class="reimbursement-form oa-page-container">
    <div class="oa-page-content">
    <el-form :model="formData" label-width="120px" class="form-body">
      <el-form-item label="报销标题">
        <el-input v-model="formData.title" placeholder="请输入报销标题" />
      </el-form-item>
      <el-form-item label="金额">
        <el-input-number v-model="formData.amount" :precision="2" :min="0" style="width: 240px" />
      </el-form-item>
      <el-form-item label="附件">
        <FileUpload
          v-model="formData.attachments"
          :limit="20"
          accept=".jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip,.rar"
          tip="支持图片、PDF、Word、Excel、ZIP/RAR 等格式，单个文件不超过 50MB，最多 20 个文件，尽量压缩包形式上传"
        />
      </el-form-item>
    </el-form>

    <el-divider>附件预览</el-divider>
    <div v-if="formData.attachments.length > 0" class="file-list-container">
      <div v-for="(attachment, index) in formData.attachments" :key="index" class="file-card">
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
    <el-empty v-else description="暂无附件" :image-size="60" />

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
                <el-button size="small" text :disabled="!row.previewable" @click="openZipEntry(row)">
                  预览
                </el-button>
                <el-button size="small" text @click="downloadZipEntry(row)">下载</el-button>
              </template>
            </BaseTable>
            <div class="zip-tip">仅支持小压缩包，预览范围仅限图片、PDF、DOCX、XLSX。</div>
          </div>
          <div v-else class="preview-error">暂不支持该格式预览，请下载查看。</div>
        </template>
      </div>
    </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Grid, Folder } from '@element-plus/icons-vue'
import FileUpload from '@/components/FileUpload.vue'
import api from '../utils/axios.js'
import { loadMammoth, loadJSZip, loadXlsx } from '@/utils/documentPreview'
import BaseTable from '@/components/BaseTable.vue'

const formData = ref({
  title: '',
  amount: 0,
  attachments: []
})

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

const zipColumns = [
  { prop: 'name', label: '文件', minWidth: 220 },
  { prop: 'type', label: '类型', width: 120 },
  { prop: 'action', label: '操作', width: 160, slot: 'action' }
]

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

const isImage = (attachment) => {
  const url = getAttachmentUrl(attachment)
  return /\.(jpg|jpeg|png|gif|bmp|webp|tiff)$/i.test(url)
}

const getFileName = (attachment) => {
  if (typeof attachment === 'string') {
    return attachment.substring(attachment.lastIndexOf('/') + 1)
  }
  return attachment.originalName || attachment.name || attachment.url.substring(attachment.url.lastIndexOf('/') + 1)
}

const getAttachmentUrl = (attachment) => {
  return typeof attachment === 'string' ? attachment : attachment.url
}

const getImagePreviewUrl = (attachment) => {
  return buildPreviewUrl(getAttachmentUrl(attachment))
}

const getDownloadUrl = (attachment) => {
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

const getImageAttachments = () => {
  return formData.value.attachments
    .filter((attachment) => isImage(attachment))
    .map((attachment) => getImagePreviewUrl(attachment))
}

const getImageIndex = (attachment) => {
  const url = getImagePreviewUrl(attachment)
  const imageAttachments = getImageAttachments()
  return imageAttachments.indexOf(url)
}

const getFileIcon = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return Document
  if (url.endsWith('.doc') || url.endsWith('.docx')) return Document
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return Grid
  if (url.endsWith('.zip') || url.endsWith('.rar')) return Folder
  return Document
}

const getFileIconColor = (attachment) => {
  const url = getAttachmentUrl(attachment).toLowerCase()
  if (url.endsWith('.pdf')) return '#F40F02'
  if (url.endsWith('.doc') || url.endsWith('.docx')) return '#2B579A'
  if (url.endsWith('.xls') || url.endsWith('.xlsx')) return '#217346'
  if (url.endsWith('.zip') || url.endsWith('.rar')) return '#FFB900'
  return '#909399'
}
</script>

<style scoped>
.reimbursement-form {
  padding: 0;
}

.form-body {
  max-width: 800px;
}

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
  height: 160px !important;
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

.file-actions {
  display: flex;
  justify-content: center;
  gap: 6px;
}

.file-action-button {
  padding: 0;
}

.file-link {
  font-size: 12px;
  color: #606266;
  text-decoration: none;
}

.file-link:hover {
  color: #409eff;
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

@media (max-width: 768px) {
  .form-body {
    max-width: none;
  }

  .form-body :deep(.el-form-item) {
    display: block;
  }

  .form-body :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    margin-bottom: 6px;
    line-height: var(--oa-line-height-base);
    text-align: left;
  }

  .form-body :deep(.el-form-item__content) {
    display: block;
    margin-left: 0 !important;
  }

  .form-body :deep(.el-input-number),
  .form-body :deep(.el-button) {
    width: 100% !important;
  }

  .file-list-container {
    display: grid !important;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px !important;
  }

  .file-card {
    width: 100% !important;
    height: auto !important;
    min-height: 146px;
  }

  .file-actions {
    opacity: 1;
  }

  .preview-body {
    min-height: 220px;
  }

  .preview-image-full,
  .preview-iframe,
  .docx-container,
  .xlsx-container {
    max-height: 56dvh;
  }

  .preview-iframe {
    height: 56dvh;
  }
}
</style>
