<template>
  <div class="admin-layout">
    <!-- Top Navbar -->
    <AdminHeader
      :current-tab="activeTab"
      @select-tab="handleSelectTab"
    />

    <!-- Main Content Area -->
    <main class="admin-main">
      <div class="admin-container">

        <!-- ============================================================= -->
        <!-- 1. TAB: TỔNG QUAN (OVERVIEW)                                  -->
        <!-- ============================================================= -->
        <section v-if="activeTab === 'overview'" class="tab-pane">
          <AdminPageHeader
            title="Tổng quan hệ thống"
            description="Theo dõi toàn bộ hoạt động BlueSpace trong một không gian tập trung."
          />

          <!-- 4 Stat Cards Row -->
          <div class="stat-cards-grid">
            <AdminStatCard
              icon="users"
              label="NGƯỜI DÙNG"
              :value="overviewStats.totalUsers"
              :trend="overviewStats.totalUsersTrend"
            />
            <AdminStatCard
              icon="messages"
              label="TIN NHẮN HÔM NAY"
              :value="overviewStats.todayMessages"
              :trend="overviewStats.todayMessagesTrend"
            />
            <AdminStatCard
              icon="active"
              label="ĐANG HOẠT ĐỘNG"
              :value="overviewStats.activeUsers"
              :sub-label="overviewStats.activeUsersSub"
            />
            <AdminStatCard
              icon="api"
              label="API UPTIME"
              :value="overviewStats.apiUptime"
              :sub-label="overviewStats.apiUptimeSub"
            />
          </div>

          <!-- Dual Column Grid -->
          <div class="overview-dual-grid">
            <!-- Left Column: Recent Users -->
            <div class="grid-column">
              <AdminRecentUsers
                :users="recentUsers"
                @view-all="handleSelectTab('users')"
              />
            </div>

            <!-- Right Column: Message Chart + API Status -->
            <div class="grid-column">
              <AdminMessageChart
                :data="messageTraffic"
                :period="chartPeriod"
                @update:period="handlePeriodChange"
              />
              <AdminApiStatus
                :status-data="apiStatus"
                @view-detail="handleSelectTab('config')"
              />
            </div>
          </div>
        </section>

        <!-- ============================================================= -->
        <!-- 2. TAB: NGƯỜI DÙNG & PHÂN QUYỀN (USERS)                       -->
        <!-- ============================================================= -->
        <section v-else-if="activeTab === 'users'" class="tab-pane">
          <AdminPageHeader
            title="Người dùng & phân quyền"
            description="Quản lý an toàn, minh bạch và luôn trong tầm kiểm soát."
          />

          <AdminUserTable
            :users="usersList"
            v-model:current-role-tab="userRoleFilter"
            v-model:search-query="userSearchText"
            @add-user="openCreateUserModal"
            @edit-user="openEditUserModal"
            @toggle-lock="handleToggleUserLock"
            @reset-password="handleResetUserPassword"
            @delete-user="handleDeleteUser"
          />

          <!-- Modal Thêm / Sửa người dùng -->
          <ModalAddUser
            :show="showUserModal"
            :initial-data="editingUser"
            @close="showUserModal = false"
            @save="handleSaveUser"
          />
        </section>

        <!-- ============================================================= -->
        <!-- 3. TAB: CẤU HÌNH HỆ THỐNG (CONFIG)                           -->
        <!-- ============================================================= -->
        <section v-else-if="activeTab === 'config'" class="tab-pane">
          <AdminPageHeader
            title="Cấu hình hệ thống"
            description="Quản lý an toàn, minh bạch và luôn trong tầm kiểm soát."
          />

          <div class="config-stack">
            <!-- Trạng thái dịch vụ -->
            <AdminServiceStatus :services="servicesList" />

            <!-- Quản lý API Keys -->
            <AdminApiKeys
              :api-keys="apiKeysList"
              @create="handleCreateApiKey"
              @revoke="handleRevokeApiKey"
            />
          </div>
        </section>

        <!-- ============================================================= -->
        <!-- 3.5. TAB: GIÁM SÁT AI & CHI PHÍ (AI)                          -->
        <!-- ============================================================= -->
        <section v-else-if="activeTab === 'ai'" class="tab-pane">
          <AdminPageHeader
            title="Giám sát AI & Chi phí"
            description="Theo dõi lượng token, ngân sách tháng và hạn mức sử dụng Groq AI."
          />

          <AdminAiUsage />
        </section>

        <!-- ============================================================= -->
        <!-- 4. TAB: BẢO MẬT & NHẬT KÝ (SECURITY & LOGS)                  -->
        <!-- ============================================================= -->
        <section v-else-if="activeTab === 'security'" class="tab-pane">
          <AdminPageHeader
            title="Bảo mật & nhật ký"
            description="Quản lý an toàn, minh bạch và luôn trong tầm kiểm soát."
          />

          <AdminActivityLogs
            :logs="activityLogs"
            v-model:selected-filter="selectedLogAdmin"
          />
        </section>

        <!-- ============================================================= -->
        <!-- 5. TAB: HỒ SƠ ADMIN (ADMIN PROFILE)                           -->
        <!-- ============================================================= -->
        <section v-else-if="activeTab === 'profile'" class="tab-pane">
          <AdminPageHeader
            title="Hồ sơ quản trị viên"
            description="Quản lý và cập nhật thông tin cá nhân của bạn."
          />

          <div class="admin-profile-wrapper">
            <UserProfileEdit
              :user="adminProfile"
              :show-language="false"
              @save="handleAdminProfileSave"
            />
          </div>
        </section>

      </div>
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { wsService } from '@/services/websocket'
import AdminHeader from '@/components/admin/AdminHeader.vue'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminStatCard from '@/components/admin/AdminStatCard.vue'
import AdminRecentUsers from '@/components/admin/AdminRecentUsers.vue'
import AdminMessageChart from '@/components/admin/AdminMessageChart.vue'
import AdminApiStatus from '@/components/admin/AdminApiStatus.vue'
import AdminUserTable from '@/components/admin/AdminUserTable.vue'
import ModalAddUser from '@/components/admin/ModalAddUser.vue'
import AdminServiceStatus from '@/components/admin/AdminServiceStatus.vue'
import AdminApiKeys from '@/components/admin/AdminApiKeys.vue'
import AdminAiUsage from '@/components/admin/AdminAiUsage.vue'
import AdminActivityLogs from '@/components/admin/AdminActivityLogs.vue'
import UserProfileEdit from '@/components/settings/UserProfileEdit.vue'
import { useAuthStore } from '@/stores/auth'

import {
  getAdminOverviewStats,
  getRecentUsers,
  getMessageTraffic,
  getApiStatus,
  getAdminUsers,
  createAdminUser,
  updateAdminUser,
  toggleAdminUserLock,
  deleteAdminUser,
  resetAdminUserPassword,
  getServicesStatus,
  getApiKeys,
  createApiKey,
  revokeApiKey,
  getActivityLogs,
} from '@/api/admin.api'

const route = useRoute()
const router = useRouter()

// Tab hiện tại: 'overview' | 'users' | 'storage' | 'config' | 'security'
const activeTab = ref(route.query.tab || 'overview')

async function handleSelectTab(tab) {
  activeTab.value = tab
  router.replace({ query: { ...route.query, tab } })
  if (tab === 'config') {
    try {
      servicesList.value = await getServicesStatus()
    } catch {}
  }
}

watch(
  () => route.query.tab,
  (newTab) => {
    if (newTab && newTab !== activeTab.value) {
      activeTab.value = newTab
    }
  },
)

// --- DATA REFS ---
const overviewStats = ref({
  totalUsers: '2.438',
  totalUsersTrend: '+12.8% so với tháng trước',
  todayMessages: '12.847',
  todayMessagesTrend: '+8.2% trong 24 giờ',
  activeUsers: '386',
  activeUsersSub: '15.8% tổng người dùng',
  apiUptime: '99,98%',
  apiUptimeSub: 'Ổn định trong 30 ngày',
})

const recentUsers = ref([])
const messageTraffic = ref([])
const chartPeriod = ref(7)
const apiStatus = ref({})

const usersList = ref([])
const userRoleFilter = ref('ALL')
const userSearchText = ref('')
const showUserModal = ref(false)
const editingUser = ref(null)

const servicesList = ref([])
const apiKeysList = ref([])

const activityLogs = ref([])
const selectedLogAdmin = ref('ALL')

const authStore = useAuthStore()
const adminProfile = ref({
  displayName: '',
  username: '',
  initials: '',
  statusText: 'Đang hoạt động',
  bio: '',
  description: '',
  avatar: '',
  online: true,
  gender: '',
  preferredLanguage: 'vi',
  email: '',
  phoneNumber: '',
})

function buildInitials(name = '') {
  const words = (name || '').trim().split(/\s+/).filter(Boolean)
  if (!words.length) return 'AD'
  return (words.length === 1 ? words[0].slice(0, 2) : words[0][0] + words[words.length - 1][0]).toUpperCase()
}

async function loadAdminProfile() {
  try {
    const me = (await authStore.initUser()) || authStore.user
    if (me) {
      adminProfile.value = {
        displayName: me.username || me.displayName || '',
        username: me.username || '',
        initials: buildInitials(me.username),
        statusText: 'Đang hoạt động',
        bio: me.description || '',
        description: me.description || '',
        avatar: me.avatarUrl || '',
        online: me.isOnline ?? true,
        gender: me.gender || '',
        preferredLanguage: me.preferredLanguage || 'vi',
        email: me.email || '',
        phoneNumber: me.phoneNumber || '',
      }
    }
  } catch (e) {
    console.warn('Không tải được hồ sơ admin:', e)
  }
}

async function handleAdminProfileSave(updatedUser) {
  adminProfile.value = {
    ...adminProfile.value,
    ...updatedUser,
    displayName: updatedUser.username || updatedUser.displayName,
    initials: buildInitials(updatedUser.username || updatedUser.displayName),
  }
  if (authStore.user) {
    authStore.user = {
      ...authStore.user,
      ...updatedUser,
      avatarUrl: updatedUser.avatar || authStore.user.avatarUrl,
    }
    localStorage.setItem('currentUser', JSON.stringify(authStore.user))
  }
}

// --- DATA FETCHING ---
async function loadAllAdminData() {
  try {
    const [stats, rUsers, traffic, aStatus, users, services, keys, logs] =
      await Promise.all([
        getAdminOverviewStats(),
        getRecentUsers(),
        getMessageTraffic(chartPeriod.value),
        getApiStatus(),
        getAdminUsers(),
        getServicesStatus(),
        getApiKeys(),
        getActivityLogs(),
      ])

    overviewStats.value = stats
    recentUsers.value = rUsers
    messageTraffic.value = traffic
    apiStatus.value = aStatus
    usersList.value = users
    servicesList.value = services
    apiKeysList.value = keys
    activityLogs.value = logs
  } catch (err) {
    console.warn('Lỗi tải dữ liệu admin:', err)
  }
}

async function handlePeriodChange(p) {
  chartPeriod.value = p
  messageTraffic.value = await getMessageTraffic(p)
}

// User Actions
function openCreateUserModal() {
  editingUser.value = null
  showUserModal.value = true
}

function openEditUserModal(user) {
  editingUser.value = { ...user }
  showUserModal.value = true
}

async function handleSaveUser(userData) {
  try {
    if (editingUser.value) {
      const updated = await updateAdminUser(editingUser.value.id, userData)
      const idx = usersList.value.findIndex((u) => u.id === editingUser.value.id)
      if (idx !== -1) {
        usersList.value[idx] = updated
      }
    } else {
      const created = await createAdminUser(userData)
      usersList.value.unshift(created)
    }
    // Tải lại danh sách để đồng bộ
    usersList.value = await getAdminUsers()
    overviewStats.value = await getAdminOverviewStats()
    activityLogs.value = await getActivityLogs(selectedLogAdmin.value)
    showUserModal.value = false
  } catch (err) {
    alert(err.response?.data?.message || err.message || 'Không thể lưu thông tin người dùng')
  }
}

async function handleToggleUserLock(user) {
  try {
    const updated = await toggleAdminUserLock(user.id, user.status)
    const idx = usersList.value.findIndex((u) => u.id === user.id)
    if (idx !== -1 && updated) {
      usersList.value[idx].status = updated.status
    }
    activityLogs.value = await getActivityLogs(selectedLogAdmin.value)
  } catch (err) {
    alert(err.response?.data?.message || err.message || 'Không thể thay đổi trạng thái tài khoản')
  }
}

async function handleResetUserPassword(user) {
  if (!confirm(`Bạn có chắc muốn khôi phục mật khẩu cho tài khoản "${user.name}" không?`)) return
  try {
    const res = await resetAdminUserPassword(user.id)
    activityLogs.value = await getActivityLogs(selectedLogAdmin.value)
    if (res?.deliveryMethod === 'EMAIL') {
      alert(`Đã đặt lại và gửi mật khẩu tạm mới tới email: ${res.target}`)
    } else {
      alert(`Đã đặt lại mật khẩu cho "${user.name}".\nMật khẩu tạm mới (chế độ giả lập): ${res?.temporaryPassword || ''}`)
    }
  } catch (err) {
    alert(err?.response?.data?.message || 'Không thể khôi phục mật khẩu cho tài khoản này')
  }
}

async function handleDeleteUser(user) {
  if (confirm(`Bạn có chắc chắn muốn xóa tài khoản "${user.name}" không?`)) {
    try {
      await deleteAdminUser(user.id)
      usersList.value = usersList.value.filter((u) => u.id !== user.id)
      overviewStats.value = await getAdminOverviewStats()
      activityLogs.value = await getActivityLogs(selectedLogAdmin.value)
    } catch (err) {
      alert(err.response?.data?.message || err.message || 'Không thể xóa người dùng')
    }
  }
}

// Config Actions
async function handleCreateApiKey() {
  const name = prompt('Nhập tên cho API Key mới:', 'Dịch vụ đối tác')
  if (name) {
    const newKey = await createApiKey(name)
    apiKeysList.value.push(newKey)
  }
}

async function handleRevokeApiKey(keyId) {
  if (confirm('Bạn có chắc chắn muốn thu hồi khóa API này không?')) {
    await revokeApiKey(keyId)
    apiKeysList.value = apiKeysList.value.filter((k) => k.id !== keyId)
  }
}

let unsubAdminUsers = null
let unsubPresence = null
let unsubAdminLogs = null
let unsubAdminMessages = null
let pollInterval = null

watch(selectedLogAdmin, async (val) => {
  activityLogs.value = await getActivityLogs(val)
})

onMounted(() => {
  loadAllAdminData()
  loadAdminProfile()

  // 1. Lắng nghe thay đổi tài khoản người dùng từ WebSocket Server (/topic/admin.users)
  unsubAdminUsers = wsService.subscribe('/topic/admin.users', async (data) => {
    console.log('⚡ [Admin WebSocket] Có cập nhật tài khoản người dùng:', data)
    try {
      usersList.value = await getAdminUsers()
      overviewStats.value = await getAdminOverviewStats()
      activityLogs.value = await getActivityLogs(selectedLogAdmin.value)
    } catch (e) {
      console.warn('Lỗi đồng bộ danh sách user qua WebSocket:', e)
    }
  })

  // 2. Lắng nghe trạng thái Online / Offline thời gian thực (/topic/users.presence)
  unsubPresence = wsService.subscribe('/topic/users.presence', async (data) => {
    if (data?.userId) {
      const uId = data.userId.toString()
      const target = usersList.value.find((u) => u.id === uId)
      if (target) {
        target.lastActive = data.online ? 'Đang trực tuyến' : 'Vừa xong'
      }
      try {
        overviewStats.value = await getAdminOverviewStats()
      } catch {}
    }
  })

  // 3. Lắng nghe nhật ký hoạt động thời gian thực (/topic/admin.logs)
  unsubAdminLogs = wsService.subscribe('/topic/admin.logs', (newLog) => {
    if (newLog) {
      activityLogs.value.unshift(newLog)
    }
  })

  // 4. Lắng nghe tin nhắn mới thời gian thực từ toàn bộ hệ thống (/topic/admin.messages)
  unsubAdminMessages = wsService.subscribe('/topic/admin.messages', async (data) => {
    console.log('⚡ [Admin WebSocket] Có tin nhắn mới trong hệ thống:', data)
    try {
      const [traffic, stats] = await Promise.all([
        getMessageTraffic(chartPeriod.value),
        getAdminOverviewStats(),
      ])
      messageTraffic.value = traffic
      overviewStats.value = stats
    } catch (e) {
      console.warn('Lỗi đồng bộ lưu lượng tin nhắn thời gian thực:', e)
    }
  })

  // 5. Cơ chế Polling nền định kỳ 10 giây hỗ trợ dự phòng
  pollInterval = setInterval(async () => {
    try {
      const [latestUsers, latestStats, latestTraffic, latestApiStatus] = await Promise.all([
        getAdminUsers(),
        getAdminOverviewStats(),
        getMessageTraffic(chartPeriod.value),
        getApiStatus(),
      ])
      usersList.value = latestUsers
      overviewStats.value = latestStats
      messageTraffic.value = latestTraffic
      apiStatus.value = latestApiStatus
    } catch {}
  }, 10000)
})

onUnmounted(() => {
  if (unsubAdminUsers) unsubAdminUsers()
  if (unsubPresence) unsubPresence()
  if (unsubAdminLogs) unsubAdminLogs()
  if (unsubAdminMessages) unsubAdminMessages()
  if (pollInterval) clearInterval(pollInterval)
})
</script>

<style scoped>

.admin-layout {
  min-height: 100vh;
  background-color: #f8fafc;
  font-family: 'Quicksand', sans-serif;
  color: #1e293b;
  display: flex;
  flex-direction: column;
}

.admin-main {
  flex: 1;
  padding: 32px 0 64px 0;
}

.admin-container {
  max-width: 1440px;
  margin: 0 auto;
  padding: 0 32px;
}

.tab-pane {
  display: flex;
  flex-direction: column;
  animation: fadeIn 0.2s ease-in-out;
}

@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(4px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 4 Stat Cards */
.stat-cards-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
  margin-bottom: 24px;
}

/* Overview 2 Columns */
.overview-dual-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 24px;
  align-items: start;
}

.grid-column {
  display: flex;
  flex-direction: column;
  gap: 24px;
  min-width: 0;
}

/* Config Stack */
.config-stack {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.config-dual-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 24px;
  align-items: start;
}

.admin-profile-wrapper {
  max-width: 850px;
  margin: 0 auto;
  width: 100%;
}

@media (max-width: 1100px) {
  .stat-cards-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .overview-dual-grid,
  .config-dual-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 680px) {
  .stat-cards-grid {
    grid-template-columns: 1fr;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): tối ưu khoảng cách, hỗ trợ từ 360px & bảng cuộn ngang cục bộ */
@media (max-width: 767px) {
  .admin-main {
    padding: 16px 0 36px 0;
  }

  .admin-container {
    padding: 0 14px;
  }

  .admin-layout :deep(table) {
    display: block;
    width: 100%;
    overflow-x: auto;
    -webkit-overflow-scrolling: touch;
  }
}
</style>
