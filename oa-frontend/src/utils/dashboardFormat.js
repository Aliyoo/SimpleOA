const WEEKDAYS_ZH = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']

export function getTimeGreeting(date = new Date()) {
  const hour = date.getHours()
  if (hour < 6) return '夜深了'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function formatDashboardDate(date = new Date()) {
  const d = date instanceof Date ? date : new Date(date)
  if (Number.isNaN(d.getTime())) return ''
  const year = d.getFullYear()
  const month = d.getMonth() + 1
  const day = d.getDate()
  const weekday = WEEKDAYS_ZH[d.getDay()]
  return `${year}年${month}月${day}日 ${weekday}`
}

export function formatCurrency(amount) {
  const num = Number(amount)
  if (!Number.isFinite(num) || num === 0) return '¥0'
  return `¥${num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
}

export function formatCurrencyCompact(amount) {
  const num = Number(amount)
  if (!Number.isFinite(num) || num === 0) return '¥0'
  const abs = Math.abs(num)
  const sign = num < 0 ? '-' : ''
  if (abs >= 100000000) {
    return `${sign}¥${(abs / 100000000).toFixed(2)}亿`
  }
  if (abs >= 10000) {
    const val = abs / 10000
    return `${sign}¥${val >= 100 ? val.toFixed(1) : val.toFixed(2).replace(/\.?0+$/, '')}万`
  }
  return `${sign}¥${abs.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
}

export function formatRelativeTime(dateInput, now = new Date()) {
  if (!dateInput) return ''
  const date = dateInput instanceof Date ? dateInput : new Date(dateInput)
  if (Number.isNaN(date.getTime())) return ''

  const diffMs = now.getTime() - date.getTime()
  const diffMinutes = Math.floor(diffMs / 60000)
  if (diffMinutes < 1) return '刚刚'
  if (diffMinutes < 60) return `${diffMinutes}分钟前`
  const diffHours = Math.floor(diffMinutes / 60)
  if (diffHours < 24) return `${diffHours}小时前`
  const diffDays = Math.floor(diffHours / 24)
  if (diffDays === 1) return '昨天'
  if (diffDays < 7) return `${diffDays}天前`

  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${month}-${day}`
}

export function computeProgressPercent(current, target) {
  const c = Number(current)
  const t = Number(target)
  if (!Number.isFinite(c) || !Number.isFinite(t) || t <= 0 || c <= 0) return 0
  return Math.min(100, Math.round((c / t) * 100))
}

export function getWorktimeStatusMeta(hours, target = 8) {
  const h = Number(hours) || 0
  const t = Number(target) || 8
  if (h >= t) return { label: '已达标', type: 'success' }
  if (h > 0) return { label: '进行中', type: 'warning' }
  return { label: '待填报', type: 'info' }
}

export function getBudgetStatusMeta(utilization) {
  const u = Number(utilization) || 0
  if (u >= 95) return { label: '预警', color: 'var(--oa-danger-color, #F56C6C)', type: 'danger' }
  if (u >= 80) return { label: '偏高', color: 'var(--oa-warning-color, #E6A23C)', type: 'warning' }
  return { label: '正常', color: 'var(--oa-success-color, #67C23A)', type: 'success' }
}

export function buildDashboardQuickActions({ pendingApprovalCount = 0 } = {}) {
  return [
    { key: 'time', label: '填报工时', route: '/time-management', icon: 'Timer', tone: 'primary' },
    { key: 'leave', label: '申请请假', route: '/leave-management', icon: 'DocumentAdd', tone: 'success' },
    { key: 'reimbursement', label: '申请报销', route: '/reimbursement', icon: 'CreditCard', tone: 'warning' },
    { key: 'travel', label: '申请出差', route: '/travel-management', icon: 'Position', tone: 'info' },
    {
      key: 'approvals',
      label: '待我审批',
      route: '/approvals',
      icon: 'DocumentChecked',
      tone: 'danger',
      badge: Number(pendingApprovalCount) > 0 ? Number(pendingApprovalCount) : 0
    },
    { key: 'projects', label: '项目管理', route: '/projects', icon: 'Briefcase', tone: 'primary' }
  ]
}
