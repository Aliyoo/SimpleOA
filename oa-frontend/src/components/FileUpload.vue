<template>
  <div class="file-upload-container">
    <div class="upload-trigger-group">
      <el-upload
        v-model:file-list="internalFileList"
        :http-request="customUpload"
        :auto-upload="autoUpload"
        :limit="limit"
        :multiple="multiple"
        :accept="accept"
        :on-success="handleUploadSuccess"
        :on-error="handleUploadError"
        :on-exceed="handleExceed"
        :on-remove="handleRemove"
        :on-progress="handleProgress"
        :before-upload="beforeUpload"
        :show-file-list="false"
        :disabled="disabled"
      >
        <el-button class="upload-action-btn" :type="buttonType" :disabled="disabled">
          <el-icon><Upload /></el-icon>
          <span>{{ buttonText }}</span>
        </el-button>
        <template #tip>
          <div class="el-upload__tip" v-if="tip">
            {{ tip }}
          </div>
        </template>
      </el-upload>
      <template v-if="isMobile && !disabled && acceptSupportsImages">
        <input
          ref="cameraInputRef"
          type="file"
          accept="image/*"
          capture="environment"
          class="camera-file-input"
          tabindex="-1"
          aria-hidden="true"
          @change="handleCameraCapture"
        />
        <el-button class="upload-action-btn camera-upload-btn" plain :disabled="disabled" @click="triggerCameraInput">
          <el-icon><Camera /></el-icon>
          <span>拍照上传</span>
        </el-button>
      </template>
    </div>

    <!-- 自定义文件列表 -->
    <div v-if="internalFileList.length > 0" class="file-list-container">
      <div
        v-for="file in internalFileList"
        :key="file.uid"
        class="file-card"
        :class="{ 'uploading': file.status === 'uploading' }"
      >
        <!-- 文件预览/图标 -->
        <div class="file-preview">
          <el-image
            v-if="isImage(file)"
            :src="file.url"
            fit="cover"
            class="preview-image"
            :preview-src-list="getImagePreviewList()"
            :initial-index="getImageIndex(file)"
            :preview-teleported="true"
            :hide-on-click-modal="true"
            :z-index="9999"
            @click.stop
          />
          <el-icon v-else :size="48" :color="getFileIconColor(file)">
            <component :is="getFileIcon(file)" />
          </el-icon>
        </div>

        <!-- 文件信息 -->
        <div class="file-info">
          <div class="file-name" :title="file.name">{{ file.name }}</div>
          <div class="file-size">{{ formatFileSize(file.size) }}</div>
        </div>

        <!-- 上传进度 -->
        <el-progress
          v-if="file.status === 'uploading' && file.percentage"
          :percentage="file.percentage"
          :show-text="false"
          class="file-progress"
        />

        <!-- 操作按钮 -->
        <div class="file-actions">
          <el-button
            v-if="file.status === 'success' && !disabled"
            class="file-delete-btn"
            type="danger"
            :icon="Delete"
            circle
            size="small"
            aria-label="删除附件"
            @click="handleRemoveFile(file)"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Upload, Delete, Document, Grid, Folder, Camera } from '@element-plus/icons-vue'
import api from '../utils/axios.js'
import { useViewport } from '../composables/useViewport'

const { isMobile } = useViewport()
const cameraInputRef = ref(null)

const props = defineProps({
  // 文件列表（v-model）
  modelValue: {
    type: Array,
    default: () => []
  },
  // 上传接口地址
  action: {
    type: String,
    default: '/api/files/upload'
  },
  // 是否自动上传
  autoUpload: {
    type: Boolean,
    default: true
  },
  // 文件数量限制
  limit: {
    type: Number,
    default: 10
  },
  // 是否支持多选
  multiple: {
    type: Boolean,
    default: true
  },
  // 接受的文件类型
  accept: {
    type: String,
    default: '.jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip,.rar'
  },
  // 上传按钮文本
  buttonText: {
    type: String,
    default: '上传附件'
  },
  // 上传按钮类型
  buttonType: {
    type: String,
    default: 'primary'
  },
  // 提示文本
  tip: {
    type: String,
    default: '支持图片、PDF、Word、Excel、ZIP/RAR 等格式,单个文件不超过 50MB,最多 20 个文件,尽量压缩包形式上传'
  },
  // 是否禁用
  disabled: {
    type: Boolean,
    default: false
  },
  // 最大文件大小（MB）
  maxSize: {
    type: Number,
    default: 50
  }
})

const emit = defineEmits(['update:modelValue', 'success', 'error', 'remove', 'exceed'])

// 内部文件列表
const internalFileList = ref([])
// 防止循环更新的标志
const isInternalUpdate = ref(false)
// 是否已经初始化
const isInitialized = ref(false)
// 用于跟踪已经处理过的上传成功的文件，防止重复处理
const processedUploadFiles = new Set()

// 将外部数据转换为内部格式的辅助函数
const convertToInternalFormat = (externalData) => {
  if (!externalData || !Array.isArray(externalData)) {
    return []
  }
  return externalData.map((item, index) => {
    if (typeof item === 'string') {
      // 兼容旧格式：纯字符串URL
      const name = item.substring(item.lastIndexOf('/') + 1)
      return {
        uid: `file-${index}-${Date.now()}`,
        name,
        url: item,
        status: 'success'
      }
    } else {
      // 新格式：{ url, originalName } 或 { name, url, ... }
      return {
        uid: item.uid || `file-${index}-${Date.now()}`,
        name: item.originalName || item.name || item.url.substring(item.url.lastIndexOf('/') + 1),
        url: item.url,
        status: item.status || 'success',
        size: item.size,
        response: item.response
      }
    }
  })
}

// 将内部数据转换为外部格式的辅助函数
const convertToExternalFormat = (internalData) => {
  return internalData
    .filter(file => file.status === 'success')
    .map(file => ({
      url: file.url,
      originalName: file.name,
      size: file.size,
      uid: file.uid,
      response: file.response
    }))
}

// 比较两个文件列表是否相等（基于URL和文件名）
const isFileListEqual = (list1, list2) => {
  if (!list1 && !list2) return true
  if (!list1 || !list2) return false
  if (list1.length !== list2.length) return false
  
  const getKey = (item) => {
    if (typeof item === 'string') return item
    return `${item.url || ''}-${item.originalName || item.name || ''}`
  }
  
  const keys1 = list1.map(getKey).sort()
  const keys2 = list2.map(getKey).sort()
  
  return keys1.every((key, index) => key === keys2[index])
}

// 监听外部传入的文件列表变化
watch(() => props.modelValue, (newVal, oldVal) => {
  // 如果是由内部更新触发的，忽略
  if (isInternalUpdate.value) {
    isInternalUpdate.value = false
    return
  }

  // 比较新旧值是否相同（非初始化时）
  if (isInitialized.value && isFileListEqual(newVal, oldVal)) {
    return
  }

  const newInternalList = convertToInternalFormat(newVal)
  const currentSuccessFiles = internalFileList.value.filter(f => f.status === 'success')
  const newSuccessFiles = newInternalList.filter(f => f.status === 'success')
  
  // 比较成功文件的数量和URL
  const currentUrls = currentSuccessFiles.map(f => f.url).sort().join(',')
  const newUrls = newSuccessFiles.map(f => f.url).sort().join(',')
  
  // 只有当URL列表真的不同时才更新
  if (currentUrls !== newUrls) {
    internalFileList.value = newInternalList
    // 标记为已初始化
    isInitialized.value = true
  } else if (!isInitialized.value) {
    // 如果URL相同但还未初始化，标记为已初始化
    isInitialized.value = true
  }
}, { immediate: true, deep: true })

// 监听内部文件列表变化，同步到外部
watch(internalFileList, (newVal) => {
  // 如果还未初始化，不触发 emit（初始化时会通过 immediate 的 watch 处理）
  if (!isInitialized.value) {
    return
  }
  
  const fileData = convertToExternalFormat(newVal)
  
  // 比较是否与外部值相同，避免循环更新
  if (!isFileListEqual(fileData, props.modelValue || [])) {
    isInternalUpdate.value = true
    emit('update:modelValue', fileData)
  }
}, { deep: true })

// 自定义上传函数
const customUpload = async (options) => {
  const { file, onSuccess, onError, onProgress } = options

  const formData = new FormData()
  formData.append('file', file)

  try {
    const response = await api.post(props.action, formData, {
      headers: {
        'Content-Type': 'multipart/form-data'
      },
      onUploadProgress: (progressEvent) => {
        if (progressEvent.total) {
          const percent = Math.round((progressEvent.loaded * 100) / progressEvent.total)
          onProgress({ percent })
        }
      }
    })

    onSuccess(response.data, file)
  } catch (error) {
    console.error('File upload failed:', error)
    onError(error)
  }
}

// 上传前的校验
const beforeUpload = (file) => {
  // 文件大小校验
  const maxSizeBytes = props.maxSize * 1024 * 1024
  if (file.size > maxSizeBytes) {
    ElMessage.error(`文件大小不能超过 ${props.maxSize}MB`)
    return false
  }

  // 文件类型校验
  const fileName = file.name.toLowerCase()
  const acceptList = props.accept.split(',').map(ext => ext.trim().replace('.', ''))
  const fileExt = fileName.substring(fileName.lastIndexOf('.') + 1)
  
  if (acceptList.length > 0 && !acceptList.includes(fileExt)) {
    ElMessage.error(`不支持的文件类型，请上传 ${props.accept} 格式的文件`)
    return false
  }

  return true
}

// 处理上传成功
const handleUploadSuccess = (response, file) => {
  // 防止重复处理：el-upload 的 on-success 可能会被触发多次
  const fileKey = file?.uid || `${file?.name || 'file'}-${Date.now()}`
  if (processedUploadFiles.has(fileKey)) {
    console.log('文件上传成功已处理过，跳过重复处理:', fileKey)
    return
  }

  // 提取 URL 和文件名
  const url = response?.data?.url || response?.url
  const originalName = response?.data?.originalName || file.name

  if (!url) {
    console.error('上传成功但未获取到文件URL:', response)
    ElMessage.error('上传成功但未获取到文件URL')
    return
  }

  // 标记为已处理
  processedUploadFiles.add(fileKey)

  // 更新文件状态
  const fileIndex = internalFileList.value.findIndex(f => f.uid === file.uid)
  if (fileIndex !== -1) {
    internalFileList.value[fileIndex] = {
      ...internalFileList.value[fileIndex],
      status: 'success',
      url: url,
      name: originalName,
      response: response
    }
  }

  // 触发成功事件
  emit('success', { url, originalName, response }, file)

  // 清理已处理的文件记录（5秒后清理，避免内存泄漏）
  setTimeout(() => {
    processedUploadFiles.delete(fileKey)
  }, 5000)
}

// 处理上传错误
const handleUploadError = (error, file) => {
  console.error('文件上传失败:', error)
  ElMessage.error(`文件 ${file.name} 上传失败`)
  
  // 更新文件状态为失败
  const fileIndex = internalFileList.value.findIndex(f => f.uid === file.uid)
  if (fileIndex !== -1) {
    internalFileList.value[fileIndex].status = 'fail'
  }

  emit('error', error, file)
}

// 处理文件超出数量限制
const handleExceed = (files, fileList) => {
  const message = `最多只能上传 ${props.limit} 个文件,当前已选择 ${fileList.length} 个文件,试图添加 ${files.length} 个文件`
  ElMessage.warning(message)
  emit('exceed', files, fileList)
}

// 处理文件移除
const handleRemove = (file) => {
  const index = internalFileList.value.findIndex(f => f.uid === file.uid)
  if (index !== -1) {
    internalFileList.value.splice(index, 1)
    emit('remove', file)
  }
}

// 手动删除文件
const handleRemoveFile = (file) => {
  handleRemove(file)
}

// 处理上传进度
const handleProgress = (event, file) => {
  const fileIndex = internalFileList.value.findIndex(f => f.uid === file.uid)
  if (fileIndex !== -1) {
    internalFileList.value[fileIndex].percentage = event.percent
  }
}

// 判断是否为图片
const isImage = (file) => {
  if (file.url) {
    const imageExts = ['.jpg', '.jpeg', '.png', '.gif', '.webp', '.bmp']
    return imageExts.some(ext => file.name.toLowerCase().endsWith(ext))
  }
  return file.type?.startsWith('image/')
}

// 获取文件类型图标组件名
const getFileIcon = (file) => {
  const name = file.name.toLowerCase()

  if (name.endsWith('.pdf')) return Document
  if (name.endsWith('.doc') || name.endsWith('.docx')) return Document
  if (name.endsWith('.xls') || name.endsWith('.xlsx')) return Grid
  if (name.endsWith('.zip') || name.endsWith('.rar')) return Folder

  return Document
}

// 获取文件图标颜色
const getFileIconColor = (file) => {
  const name = file.name.toLowerCase()

  if (name.endsWith('.pdf')) return '#F40F02'
  if (name.endsWith('.doc') || name.endsWith('.docx')) return '#2B579A'
  if (name.endsWith('.xls') || name.endsWith('.xlsx')) return '#217346'
  if (name.endsWith('.zip') || name.endsWith('.rar')) return '#FFB900'

  return '#909399'
}

// 格式化文件大小
const formatFileSize = (bytes) => {
  if (!bytes) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return Math.round(bytes / Math.pow(k, i) * 100) / 100 + ' ' + sizes[i]
}

// 获取所有图片的预览列表
const getImagePreviewList = () => {
  return internalFileList.value
    .filter(file => file.status === 'success' && isImage(file))
    .map(file => file.url)
}

const acceptSupportsImages = computed(
  () => !props.accept || /image\/|\.(jpg|jpeg|png|gif|webp|bmp)/i.test(props.accept)
)

const triggerCameraInput = () => {
  cameraInputRef.value?.click()
}

const handleCameraCapture = (event) => {
  const files = Array.from(event.target?.files || [])
  if (event.target) event.target.value = ''
  if (!files.length) return

  if (internalFileList.value.length + files.length > props.limit) {
    handleExceed(files, internalFileList.value)
    return
  }

  files.forEach((rawFile) => {
    if (!beforeUpload(rawFile)) return
    const uid = `cam-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
    const previewUrl = typeof URL !== 'undefined' && URL.createObjectURL ? URL.createObjectURL(rawFile) : ''
    const fileEntry = {
      uid,
      name: rawFile.name || `photo-${Date.now()}.jpg`,
      size: rawFile.size,
      type: rawFile.type,
      url: previewUrl,
      status: 'uploading',
      percentage: 0,
      raw: rawFile
    }
    internalFileList.value.push(fileEntry)
    customUpload({
      file: Object.assign(rawFile, { uid }),
      onProgress: (progressEvent) => handleProgress(progressEvent, fileEntry),
      onSuccess: (response) => handleUploadSuccess(response, fileEntry),
      onError: (error) => handleUploadError(error, fileEntry)
    })
  })
}

// 获取图片在预览列表中的索引
const getImageIndex = (file) => {
  const imageList = getImagePreviewList()
  return imageList.indexOf(file.url)
}
</script>

<style scoped>
.file-upload-container {
  width: 100%;
}

.upload-trigger-group {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 8px;
}

.camera-file-input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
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
  background: var(--oa-bg-card);
  border: 1px solid var(--oa-border-base);
  border-radius: 8px;
  padding: 8px;
  box-sizing: border-box;
  transition: all 0.3s;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.file-card:hover {
  border-color: var(--oa-primary-color);
  box-shadow: var(--oa-shadow-light);
  transform: translateY(-2px);
}

.file-card.uploading {
  opacity: 0.8;
}

.file-preview {
  width: 100px !important;
  height: 100px !important;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--oa-bg-secondary);
  border-radius: 6px;
  margin-bottom: 8px;
  overflow: hidden;
  flex-shrink: 0;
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
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.file-name {
  font-size: 12px;
  color: var(--oa-text-regular);
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.2;
}

.file-size {
  font-size: 11px;
  color: var(--oa-text-secondary);
  line-height: 1;
}

.file-actions {
  position: absolute;
  top: -8px;
  right: -8px;
  opacity: 0;
  transition: opacity 0.3s;
  z-index: 10;
}

.file-delete-btn {
  position: relative;
}

.file-delete-btn::after {
  content: '';
  position: absolute;
  inset: -10px;
}

.file-card:hover .file-actions {
  opacity: 1;
}

.file-progress {
  position: absolute;
  bottom: 8px;
  left: 12px;
  right: 12px;
}

:deep(.el-upload__tip) {
  margin-top: 8px;
  color: var(--oa-text-secondary);
  font-size: 12px;
}

@media (hover: none), (max-width: 768px) {
  .file-actions {
    opacity: 1;
  }

  .upload-action-btn {
    min-height: 44px;
  }
}

@media (max-width: 768px) {
  .file-list-container {
    display: grid !important;
    grid-template-columns: repeat(auto-fill, minmax(100px, 1fr));
    gap: 10px !important;
  }

  .file-card {
    width: 100% !important;
    height: auto !important;
    min-height: 148px;
  }

  .file-preview {
    width: 100% !important;
    height: auto !important;
    aspect-ratio: 1 / 1;
  }
}
</style>
