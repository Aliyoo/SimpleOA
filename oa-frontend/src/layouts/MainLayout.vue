<template>
  <el-container class="layout-container" :class="{ 'mobile-menu-open': mobileMenuOpen }">
    <button
      v-if="mobileMenuOpen"
      class="mobile-menu-backdrop"
      type="button"
      aria-label="关闭导航菜单"
      @click="closeMobileMenu"
    ></button>
    <el-aside
      id="app-mobile-drawer"
      ref="sidebarRef"
      width="200px"
      class="app-sidebar"
      :aria-modal="mobileMenuOpen ? 'true' : undefined"
      :role="mobileMenuOpen ? 'dialog' : undefined"
      aria-label="系统导航"
      @keydown.esc="closeMobileMenu"
      @keydown.tab="trapMobileFocus"
      @touchstart.passive="onDrawerTouchStart"
      @touchend.passive="onDrawerTouchEnd"
    >
      <div class="mobile-drawer-header">
        <div class="mobile-drawer-user">
          <el-avatar size="small" :src="userStore.user?.avatar || defaultAvatar" />
          <span class="mobile-drawer-username">
            {{ userStore.user?.realName || userStore.user?.name || userStore.user?.username || '用户' }}
          </span>
        </div>
        <el-button
          class="mobile-drawer-close"
          text
          circle
          aria-label="关闭导航菜单"
          @click="closeMobileMenu"
        >
          <el-icon><Close /></el-icon>
        </el-button>
      </div>
      <el-menu
        :default-active="route.path"
        class="el-menu-vertical"
        :router="true"
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409EFF"
      >
        <!-- Admin用户显示所有菜单 -->
        <template v-if="userStore.isAdmin">
          <el-menu-item index="/dashboard">
            <el-icon><Odometer /></el-icon>
            <span>仪表盘</span>
          </el-menu-item>

          <!-- OA办公模块 -->
          <el-sub-menu index="oa">
            <template #title>
              <el-icon><OfficeBuilding /></el-icon>
              <span>OA办公</span>
            </template>
            <el-menu-item index="/time-management">
              <el-icon><Clock /></el-icon>
              <span>工时管理</span>
            </el-menu-item>
            <el-menu-item index="/project-manager-time">
              <el-icon><Clock /></el-icon>
              <span>项目工时</span>
            </el-menu-item>
            <el-menu-item index="/leave-management">
              <el-icon><Calendar /></el-icon>
              <span>请假管理</span>
            </el-menu-item>
            <el-menu-item index="/travel-management">
              <el-icon><Position /></el-icon>
              <span>出差管理</span>
            </el-menu-item>
            <el-menu-item index="/reimbursement">
              <el-icon><Wallet /></el-icon>
              <span>报销管理</span>
            </el-menu-item>
            <el-menu-item index="/approvals">
              <el-icon><Document /></el-icon>
              <span>审批管理</span>
            </el-menu-item>
          </el-sub-menu>

          <!-- 项目管理模块 -->
          <el-sub-menu index="pm">
            <template #title>
              <el-icon><Folder /></el-icon>
              <span>项目管理</span>
            </template>
            <el-menu-item index="/projects">
              <el-icon><Tickets /></el-icon>
              <span>项目信息</span>
            </el-menu-item>
            <el-menu-item index="/tasks">
              <el-icon><List /></el-icon>
              <span>任务管理</span>
            </el-menu-item>
            <el-menu-item index="/outsourcing-management">
              <el-icon><Connection /></el-icon>
              <span>外包管理</span>
            </el-menu-item>
            <el-menu-item index="/payment-management">
              <el-icon><Money /></el-icon>
              <span>付款管理</span>
            </el-menu-item>
            <el-menu-item index="/budget-management">
              <el-icon><Coin /></el-icon>
              <span>预算管理</span>
            </el-menu-item>
            <el-menu-item index="/budget-expense-management">
              <el-icon><Coin /></el-icon>
              <span>预算支出管理</span>
            </el-menu-item>
            <el-menu-item index="/performance-management">
              <el-icon><DataAnalysis /></el-icon>
              <span>绩效管理</span>
            </el-menu-item>
          </el-sub-menu>

          <!-- 配置管理模块 -->
          <el-sub-menu index="config">
            <template #title>
              <el-icon><SetUp /></el-icon>
              <span>配置管理</span>
            </template>
            <el-menu-item index="/annual-leave-rules">
              <el-icon><Setting /></el-icon>
              <span>年假规则配置</span>
            </el-menu-item>
            <el-menu-item index="/leave-balance">
              <el-icon><Wallet /></el-icon>
              <span>假期余额管理</span>
            </el-menu-item>
            <el-menu-item index="/workday-management">
              <el-icon><Calendar /></el-icon>
              <span>工作日配置</span>
            </el-menu-item>
            <el-menu-item index="/holiday-management">
              <el-icon><Calendar /></el-icon>
              <span>节假日配置</span>
            </el-menu-item>
          </el-sub-menu>

          <!-- 系统管理模块 -->
          <el-sub-menu index="sys">
            <template #title>
              <el-icon><Setting /></el-icon>
              <span>系统管理</span>
            </template>
            <el-menu-item index="/user-management">
              <el-icon><User /></el-icon>
              <span>用户管理</span>
            </el-menu-item>
            <el-menu-item index="/role-management">
              <el-icon><Lock /></el-icon>
              <span>角色管理</span>
            </el-menu-item>
            <el-menu-item index="/permission-management">
              <el-icon><Key /></el-icon>
              <span>权限管理</span>
            </el-menu-item>
            <el-menu-item index="/log-management">
              <el-icon><DocumentCopy /></el-icon>
              <span>日志管理</span>
            </el-menu-item>
            <el-menu-item index="/notification">
              <el-icon><Bell /></el-icon>
              <span>通知管理</span>
            </el-menu-item>
            <el-menu-item index="/announcement">
              <el-icon><Notification /></el-icon>
              <span>公告管理</span>
            </el-menu-item>
            <el-menu-item index="/system-config">
              <el-icon><Tools /></el-icon>
              <span>系统配置</span>
            </el-menu-item>
          </el-sub-menu>

          <el-menu-item index="/profile">
            <el-icon><User /></el-icon>
            <span>个人资料</span>
          </el-menu-item>
        </template>

        <!-- 非Admin用户动态生成菜单 -->
        <template v-else-if="userStore.menus && userStore.menus.length > 0">
          <!-- 顶级菜单 -->
          <template v-for="menu in userStore.menus" :key="`menu-outer-${menu.id}`">
            <!-- 如果没有子菜单，直接显示菜单项 -->
            <el-menu-item
              v-if="!menu.children || menu.children.length === 0"
              :key="`menu-${menu.id}`"
              :index="menu.path"
            >
              <el-icon><component :is="getIconComponent(menu.icon)" /></el-icon>
              <span>{{ menu.name }}</span>
            </el-menu-item>

            <!-- 如果有子菜单，显示子菜单 -->
            <el-sub-menu v-else :key="`submenu-${menu.id}`" :index="menu.path || String(menu.id)">
              <template #title>
                <el-icon><component :is="getIconComponent(menu.icon)" /></el-icon>
                <span>{{ menu.name }}</span>
              </template>

              <!-- 递归渲染子菜单 -->
              <el-menu-item
                v-for="child in getVisibleChildren(menu.children)"
                :key="`child-${child.id}`"
                :index="child.path"
              >
                <el-icon><component :is="getIconComponent(child.icon)" /></el-icon>
                <span>{{ child.name }}</span>
              </el-menu-item>
            </el-sub-menu>
          </template>
        </template>

        <!-- 如果没有菜单数据，显示默认菜单 -->
        <template v-else>
          <el-menu-item index="/dashboard">
            <el-icon><Odometer /></el-icon>
            <span>仪表盘</span>
          </el-menu-item>

          <el-menu-item index="/profile">
            <el-icon><User /></el-icon>
            <span>个人资料</span>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>
    <el-container :inert="mobileMenuOpen && isMobile ? true : undefined">
      <el-header>
        <div class="header-container">
          <div class="header-left">
            <el-button
              v-if="showMobileBack"
              class="mobile-menu-trigger mobile-back-trigger"
              text
              circle
              aria-label="返回上一页"
              @click="handleMobileBack"
            >
              <el-icon><ArrowLeft /></el-icon>
            </el-button>
            <el-button
              v-else
              class="mobile-menu-trigger"
              ref="mobileMenuTriggerRef"
              text
              circle
              aria-label="打开导航菜单"
              :aria-expanded="String(mobileMenuOpen)"
              aria-controls="app-mobile-drawer"
              @click="toggleMobileMenu"
            >
              <el-icon><Menu /></el-icon>
            </el-button>
            <h1 class="header-title">SimpleOA 办公系统</h1>
            <div v-if="pageTitle" class="page-title-divider"></div>
            <div v-if="pageTitle" class="page-title">{{ pageTitle }}</div>
          </div>
          <div class="header-right">
            <ThemeToggle mode="dropdown" />
            <el-dropdown>
              <span class="user-dropdown">
                <el-avatar
                  size="small"
                  :src="userStore.user?.avatar || defaultAvatar"
                  style="margin-right: 8px"
                ></el-avatar>
                {{ userStore.user?.realName || userStore.user?.name || userStore.user?.username || '用户' }}
                <el-icon class="el-icon--right"><arrow-down /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="goToProfile">个人资料</el-dropdown-item>
                  <el-dropdown-item @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </div>
      </el-header>
      <el-main :class="{ 'has-mobile-bottom-nav': showMobileBottomNav }">
        <router-view />
      </el-main>
    </el-container>
    <nav
      v-if="showMobileBottomNav"
      class="mobile-bottom-nav"
      aria-label="快捷导航"
      :style="{ gridTemplateColumns: `repeat(${visibleMobileNavItems.length}, minmax(0, 1fr))` }"
    >
      <button
        v-for="item in visibleMobileNavItems"
        :key="item.path"
        type="button"
        class="mobile-bottom-nav__item"
        :class="{ 'is-active': isActiveMobileNav(item.path) }"
        :aria-current="isActiveMobileNav(item.path) ? 'page' : undefined"
        @click="navigateTo(item.path)"
      >
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </button>
    </nav>
  </el-container>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import defaultAvatar from '@/assets/default-avatar.png'
import {
  Odometer,
  OfficeBuilding,
  Clock,
  Calendar,
  Position,
  Wallet,
  Document,
  Folder,
  Tickets,
  List,
  Connection,
  Money,
  Coin,
  DataAnalysis,
  Setting,
  User,
  Lock,
  Key,
  DocumentCopy,
  Bell,
  Notification,
  Tools,
  SetUp,
  Menu,
  Close,
  ArrowLeft,
  ArrowDown,
  House,
  Files,
  Edit,
  Check,
  Star,
  Briefcase,
  CreditCard,
  Timer,
  PieChart,
  Histogram,
  Grid,
  Avatar,
  UserFilled,
  Management,
  Memo,
  Notebook,
  Stamp
} from '@element-plus/icons-vue'
import ThemeToggle from '@/components/ThemeToggle.vue'
import { useViewport } from '@/composables/useViewport'
import { getMobileNavConfig, getMobileParentPath, isMobileSubRoute } from '@/utils/mobileNavigation'

const ElementPlusIconsVue = {
  Odometer,
  OfficeBuilding,
  Clock,
  Calendar,
  Position,
  Wallet,
  Document,
  Folder,
  Tickets,
  List,
  Connection,
  Money,
  Coin,
  DataAnalysis,
  Setting,
  User,
  Lock,
  Key,
  DocumentCopy,
  Bell,
  Notification,
  Tools,
  SetUp,
  Menu,
  Close,
  ArrowLeft,
  ArrowDown,
  House,
  Files,
  Edit,
  Check,
  Star,
  Briefcase,
  CreditCard,
  Timer,
  PieChart,
  Histogram,
  Grid,
  Avatar,
  UserFilled,
  Management,
  Memo,
  Notebook,
  Stamp
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { isMobile } = useViewport()
const mobileMenuOpen = ref(false)
const sidebarRef = ref()
const mobileMenuTriggerRef = ref()
const drawerTouchStart = ref(null)

const navIconComponents = {
  Odometer,
  Clock,
  Calendar,
  Wallet,
  Document,
  Tickets,
  Money,
  Coin,
  User
}

const mobileNavItems = computed(() =>
  getMobileNavConfig(userStore.user?.roles, userStore.isAdmin).map((item) => ({
    ...item,
    icon: navIconComponents[item.iconName] || Document
  }))
)

const visibleMenuPaths = computed(() => {
  const paths = new Set()
  const collect = (menus) => {
    menus?.forEach((menu) => {
      if (!menu.isHidden && menu.path) paths.add(menu.path)
      collect(menu.children)
    })
  }
  collect(userStore.menus)
  return paths
})

const visibleMobileNavItems = computed(() => {
  const items = mobileNavItems.value
  if (userStore.isAdmin) return items
  if (visibleMenuPaths.value.size === 0) {
    return items.filter((item) => ['/dashboard', '/profile'].includes(item.path))
  }
  return items.filter((item) => visibleMenuPaths.value.has(item.path))
})

const showMobileBack = computed(() => isMobile.value && isMobileSubRoute(route))
const showMobileBottomNav = computed(() => visibleMobileNavItems.value.length > 0 && !showMobileBack.value)

const pageTitle = computed(() => {
  const matched = [...route.matched].reverse()
  const metaTitle = matched.find((record) => record.meta && record.meta.pageTitle)?.meta?.pageTitle
  return metaTitle || ''
})

// 获取图标组件
const getIconComponent = (iconName) => {
  if (!iconName) return ElementPlusIconsVue.Document // 默认图标

  // 如果图标名称存在于ElementPlusIconsVue中，则返回对应的组件
  if (ElementPlusIconsVue[iconName]) {
    return ElementPlusIconsVue[iconName]
  }

  // 根据路径或名称映射图标
  const iconMap = {
    dashboard: ElementPlusIconsVue.Odometer,
    'time-management': ElementPlusIconsVue.Clock,
    'project-manager-time': ElementPlusIconsVue.Clock,
    'leave-management': ElementPlusIconsVue.Calendar,
    'annual-leave-rules': ElementPlusIconsVue.Setting,
    'leave-balance': ElementPlusIconsVue.Wallet,
    'travel-management': ElementPlusIconsVue.Position,
    reimbursement: ElementPlusIconsVue.Wallet,
    approvals: ElementPlusIconsVue.Document,
    projects: ElementPlusIconsVue.Tickets,
    tasks: ElementPlusIconsVue.List,
    'outsourcing-management': ElementPlusIconsVue.Connection,
    'payment-management': ElementPlusIconsVue.Money,
    'budget-management': ElementPlusIconsVue.Coin,
    'budget-expense-management': ElementPlusIconsVue.Coin,
    'performance-management': ElementPlusIconsVue.DataAnalysis,
    'user-management': ElementPlusIconsVue.User,
    'role-management': ElementPlusIconsVue.Lock,
    'permission-management': ElementPlusIconsVue.Key,
    'log-management': ElementPlusIconsVue.DocumentCopy,
    notification: ElementPlusIconsVue.Bell,
    announcement: ElementPlusIconsVue.Notification,
    'system-config': ElementPlusIconsVue.Tools,
    calendar: ElementPlusIconsVue.Calendar,
    profile: ElementPlusIconsVue.User,
    oa: ElementPlusIconsVue.OfficeBuilding,
    pm: ElementPlusIconsVue.Folder,
    config: ElementPlusIconsVue.SetUp,
    sys: ElementPlusIconsVue.Setting
  }

  return iconMap[iconName] || ElementPlusIconsVue.Document
}

// 获取可见的子菜单
const getVisibleChildren = (children) => {
  if (!children || !Array.isArray(children)) return []
  return children.filter((child) => !child.isHidden)
}

const toggleMobileMenu = async () => {
  mobileMenuOpen.value = !mobileMenuOpen.value
  if (mobileMenuOpen.value && isMobile.value) {
    await nextTick()
    sidebarRef.value?.$el
      ?.querySelector('[role="menuitem"], button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])')
      ?.focus()
  }
}

const closeMobileMenu = () => {
  const shouldRestoreFocus = mobileMenuOpen.value && isMobile.value
  mobileMenuOpen.value = false
  if (shouldRestoreFocus) {
    nextTick(() => mobileMenuTriggerRef.value?.$el?.focus())
  }
}

const onDrawerTouchStart = (event) => {
  if (!mobileMenuOpen.value || !isMobile.value) return
  const touch = event.touches?.[0]
  if (touch) {
    drawerTouchStart.value = { x: touch.clientX, y: touch.clientY }
  }
}

const onDrawerTouchEnd = (event) => {
  if (!drawerTouchStart.value || !mobileMenuOpen.value || !isMobile.value) {
    drawerTouchStart.value = null
    return
  }
  const touch = event.changedTouches?.[0]
  if (touch) {
    const dx = touch.clientX - drawerTouchStart.value.x
    const dy = touch.clientY - drawerTouchStart.value.y
    if (dx < -60 && Math.abs(dx) > Math.abs(dy)) {
      closeMobileMenu()
    }
  }
  drawerTouchStart.value = null
}

const handleMobileBack = () => {
  if (typeof window !== 'undefined' && window.history?.state?.back) {
    router.back()
    return
  }
  router.push(getMobileParentPath(route))
}

const trapMobileFocus = (event) => {
  if (!mobileMenuOpen.value || !isMobile.value) return
  const focusable = [
    ...(sidebarRef.value?.$el?.querySelectorAll(
      '[role="menuitem"], button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
    ) || [])
  ].filter((element) => element.offsetParent !== null)
  if (!focusable.length) return
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

const navigateTo = (path) => {
  if (route.path !== path) {
    router.push(path)
  }
}

const isActiveMobileNav = (path) => route.path === path || route.path.startsWith(`${path}/`)

watch(
  () => route.fullPath,
  () => closeMobileMenu()
)

watch(isMobile, (mobile) => {
  if (!mobile && mobileMenuOpen.value) {
    closeMobileMenu()
  }
})

const handleLogout = async () => {
  try {
    await userStore.logout()
    router.push('/login')
  } catch (error) {
    console.error('Logout failed:', error)
  }
}

const goToProfile = () => {
  router.push('/profile')
}
</script>

<style scoped>
.layout-container {
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
  background-color: var(--oa-bg-primary);
}

.el-aside {
  background-color: var(--oa-sidebar-bg);
  transition: width var(--oa-transition-base);
  width: var(--oa-sidebar-width);
  box-shadow: var(--oa-shadow-light);
}

.el-menu-vertical:not(.el-menu--collapse) {
  width: var(--oa-sidebar-width);
  min-height: 100vh;
}

.el-menu {
  border-right: none;
  background-color: transparent;
}

.el-menu-item {
  color: var(--oa-sidebar-text);
  transition: all var(--oa-transition-fast);
  border-radius: var(--oa-border-radius-base);
  margin: var(--oa-spacing-xs) var(--oa-spacing-sm);
}

.el-menu-item.is-active {
  background-color: var(--oa-sidebar-active-bg) !important;
  color: var(--oa-bg-white) !important;
  box-shadow: var(--oa-shadow-light);
}

.el-sub-menu__title {
  color: var(--oa-sidebar-text);
  transition: all var(--oa-transition-fast);
  border-radius: var(--oa-border-radius-base);
  margin: var(--oa-spacing-xs) var(--oa-spacing-sm);
}

.el-sub-menu__title:hover,
.el-menu-item:hover {
  background-color: var(--oa-sidebar-hover-bg) !important;
  color: var(--oa-sidebar-active-text) !important;
  transform: translateX(2px);
}

.el-header {
  background-color: var(--oa-bg-white);
  border-bottom: 1px solid var(--oa-border-light);
  padding: 0 var(--oa-spacing-lg);
  height: var(--oa-header-height);
  box-shadow: var(--oa-shadow-light);
  z-index: var(--oa-z-index-top);
}

.mobile-drawer-header,
.mobile-menu-trigger,
.mobile-bottom-nav,
.mobile-menu-backdrop {
  display: none;
}

.header-container {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-left {
  display: flex;
  align-items: center;
  gap: var(--oa-spacing-base);
}

.header-title {
  font-size: var(--oa-font-size-lg);
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-primary);
  margin: 0;
}

.page-title-divider {
  width: 1px;
  height: 14px;
  background-color: var(--oa-border-light);
}

.page-title {
  font-size: var(--oa-font-size-base);
  font-weight: var(--oa-font-weight-medium);
  color: var(--oa-text-regular);
}

.toggle-sidebar {
  font-size: var(--oa-font-size-xl);
  cursor: pointer;
  color: var(--oa-text-regular);
  transition: color var(--oa-transition-fast);
  padding: var(--oa-spacing-sm);
  border-radius: var(--oa-border-radius-base);
}

.toggle-sidebar:hover {
  color: var(--oa-primary-color);
  background-color: var(--oa-primary-light-9);
}

.header-right {
  display: flex;
  align-items: center;
  gap: var(--oa-spacing-base);
}

.user-dropdown {
  display: flex;
  align-items: center;
  cursor: pointer;
  color: var(--oa-text-primary);
  padding: var(--oa-spacing-sm) var(--oa-spacing-base);
  border-radius: var(--oa-border-radius-base);
  transition: all var(--oa-transition-fast);
  font-weight: var(--oa-font-weight-medium);
}

.user-dropdown:hover {
  background-color: var(--oa-primary-light-9);
  color: var(--oa-primary-color);
}

.user-dropdown .el-icon {
  margin-left: var(--oa-spacing-xs);
  transition: transform var(--oa-transition-fast);
}

.user-dropdown:hover .el-icon {
  transform: rotate(180deg);
}

.el-main {
  background-color: var(--oa-bg-primary);
  padding: var(--oa-content-padding);
  overflow-y: auto;
  height: calc(100vh - var(--oa-header-height));
  min-width: var(--oa-content-min-width);
}

/* 侧边栏子菜单样式优化 */
.el-sub-menu .el-menu-item {
  background-color: transparent;
  color: var(--oa-sidebar-text);
  padding-left: 48px !important;
}

.el-sub-menu .el-menu-item.is-active {
  background-color: var(--oa-primary-color) !important;
  color: var(--oa-bg-white) !important;
}

.el-sub-menu .el-menu-item:hover {
  background-color: var(--oa-sidebar-hover-bg) !important;
  color: var(--oa-sidebar-active-text) !important;
}

/* 头像样式优化 */
.el-avatar {
  border: 2px solid var(--oa-border-light);
  transition: border-color var(--oa-transition-fast);
}

.user-dropdown:hover .el-avatar {
  border-color: var(--oa-primary-color);
}

/* 菜单图标优化 */
.el-menu-item .el-icon,
.el-sub-menu__title .el-icon {
  margin-right: var(--oa-spacing-sm);
  font-size: var(--oa-font-size-md);
  color: inherit;
}

/* 响应式适配 */
@media (max-width: 768px) {
  .layout-container {
    overflow: visible;
  }

  .mobile-menu-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    z-index: var(--oa-z-index-backdrop);
    border: 0;
    background: var(--oa-bg-overlay);
  }

  .el-aside {
    position: fixed;
    z-index: var(--oa-z-index-drawer);
    top: 0;
    bottom: 0;
    left: 0;
    width: min(84vw, 320px) !important;
    max-width: calc(100vw - var(--oa-safe-area-inline));
    overflow-y: auto;
    -webkit-overflow-scrolling: touch;
    padding-top: env(safe-area-inset-top, 0px);
    padding-bottom: env(safe-area-inset-bottom, 0px);
    transform: translateX(-105%);
    transition: transform var(--oa-transition-base);
  }

  .mobile-menu-open .el-aside {
    transform: translateX(0);
  }

  .mobile-drawer-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: var(--oa-spacing-sm);
    padding: 12px 12px 12px 16px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.12);
    color: var(--oa-bg-white);
  }

  .mobile-drawer-user {
    display: flex;
    align-items: center;
    gap: 10px;
    min-width: 0;
  }

  .mobile-drawer-username {
    font-size: var(--oa-font-size-base);
    font-weight: var(--oa-font-weight-medium);
    color: #fff;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .mobile-drawer-close {
    min-width: 44px;
    min-height: 44px;
    color: #fff;
    flex-shrink: 0;
  }

  .el-menu-vertical:not(.el-menu--collapse) {
    width: 100%;
    min-height: 0;
  }

  .el-main {
    padding: var(--oa-mobile-page-padding);
    padding-bottom: calc(var(--oa-mobile-page-padding) + env(safe-area-inset-bottom, 0px));
    min-width: auto;
    height: calc(100dvh - var(--oa-header-height) - env(safe-area-inset-top, 0px));
  }

  .el-main.has-mobile-bottom-nav {
    padding-bottom: calc(
      var(--oa-mobile-page-padding) + var(--oa-mobile-nav-height) + env(safe-area-inset-bottom, 0px)
    );
    scroll-padding-bottom: calc(var(--oa-mobile-nav-height) + env(safe-area-inset-bottom, 0px) + 16px);
  }

  .header-container {
    padding: 0;
  }

  .header-title {
    display: none;
  }

  .el-header {
    height: calc(var(--oa-header-height) + env(safe-area-inset-top, 0px));
    padding: env(safe-area-inset-top, 0px) max(var(--oa-mobile-page-padding), env(safe-area-inset-right, 0px)) 0
      max(var(--oa-mobile-page-padding), env(safe-area-inset-left, 0px));
  }

  .mobile-menu-trigger {
    display: inline-flex;
    min-width: 44px;
    min-height: 44px;
    margin-left: -10px;
    color: var(--oa-text-primary);
  }

  .header-left {
    min-width: 0;
    gap: var(--oa-spacing-xs);
  }

  .page-title {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .page-title-divider {
    display: none;
  }

  .header-right {
    gap: var(--oa-spacing-xs);
  }

  .user-dropdown {
    min-width: 44px;
    min-height: 44px;
    justify-content: center;
    padding: var(--oa-spacing-xs);
    font-size: 0;
  }

  .user-dropdown .el-avatar {
    margin-right: 0 !important;
  }

  .user-dropdown .el-icon {
    display: none;
  }

  .mobile-bottom-nav {
    position: fixed;
    z-index: var(--oa-z-index-navigation);
    right: 0;
    bottom: 0;
    left: 0;
    display: grid;
    min-height: var(--oa-mobile-nav-height);
    padding: 6px max(var(--oa-mobile-page-padding), env(safe-area-inset-right))
      calc(6px + env(safe-area-inset-bottom)) max(var(--oa-mobile-page-padding), env(safe-area-inset-left));
    border-top: 1px solid var(--oa-border-light);
    background: var(--oa-bg-white);
    box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.06);
  }

  .mobile-bottom-nav__item {
    display: inline-flex;
    min-width: 44px;
    min-height: 44px;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    border: 0;
    border-radius: var(--oa-border-radius-base);
    color: var(--oa-text-secondary);
    background: transparent;
    font: inherit;
    font-size: 11px;
    cursor: pointer;
  }

  .mobile-bottom-nav__item .el-icon {
    font-size: 20px;
  }

  .mobile-bottom-nav__item.is-active {
    color: var(--oa-primary-color);
    background: var(--oa-primary-light-9);
    font-weight: var(--oa-font-weight-medium);
  }

  .mobile-bottom-nav__item:focus-visible,
  .mobile-menu-trigger:focus-visible,
  .mobile-drawer-close:focus-visible {
    outline: 2px solid var(--oa-primary-color);
    outline-offset: 2px;
  }
}

/* 布局收缩动画 */
.layout-container.collapsed .el-aside {
  width: var(--oa-sidebar-collapsed-width);
}

.layout-container.collapsed .el-menu-item span,
.layout-container.collapsed .el-sub-menu__title span {
  display: none;
}

/* 加载状态 */
.layout-container.loading {
  pointer-events: none;
}

.layout-container.loading::after {
  content: '';
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: var(--oa-bg-overlay);
  z-index: var(--oa-z-index-modal);
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
