<script setup>
// █████████████████████████████████████████████████████████████████████████████
// PHẦN 1: IMPORT, ROUTER/STORE & KHỞI TẠO STATE CÀI ĐẶT / HỒ SƠ
// █████████████████████████████████████████████████████████████████████████████
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import NavigationSidebar from '@/components/common/NavigationSidebar.vue'
import SettingToggle from '@/components/settings/SettingToggle.vue'
import UserProfileEdit from '@/components/settings/UserProfileEdit.vue'
import Modal_BlockedList from '@/components/settings/Modal_BlockedList.vue'
import Modal_AuthCredentials from '@/components/settings/Modal_AuthCredentials.vue'
import Modal_PwaInstallGuide from '@/components/settings/Modal_PwaInstallGuide.vue'
import { usePwaInstall } from '@/composables/usePwaInstall'
import { useResponsive, useMobileSwipeBack } from '@/composables/useResponsive'
import { getBlockedUsers } from '@/api/contacts.api'
import { getImageUrl, updateProfile } from '@/api/user.api'
import { http } from '@/api/http'

const router = useRouter()
const authStore = useAuthStore()

// Tab hiện tại: 'profile' (Hồ sơ cá nhân) hoặc 'general' (Tùy chọn chung)
const activeTab = ref('profile')

const { isMobile } = useResponsive()
const isGeneralOpen = computed(() => activeTab.value === 'general')
const settingsSwipe = useMobileSwipeBack(isMobile, isGeneralOpen, () => {
  activeTab.value = 'profile'
})

// Modals
const showBlockedListModal = ref(false)
const showAuthModal = ref(false)
const showPwaModal = ref(false)
const blockedCount = ref(0)

const { deferredPrompt, isInstalled: isPwaInstalled, installApp } = usePwaInstall()

const handleInstallPwa = async () => {
  if (deferredPrompt.value) {
    await installApp()
  } else {
    showPwaModal.value = true
  }
}

// Thông tin người dùng — load từ API
const userProfile = ref({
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

// Cài đặt tùy chọn chung (đồng bộ trực tiếp với Database qua updateProfile)
const settings = ref({
  messageNotifications: true,
  soundNotifications: false,
  readReceiptsEnabled: true,
  autoTranslate: false,
  aiSuggestionsEnabled: true,
})

const savingSetting = ref(false)

async function handleToggleUserSetting(field, value) {
  settings.value[field] = value
  if (savingSetting.value) return
  savingSetting.value = true
  try {
    const updated = await updateProfile({ [field]: value })
    if (authStore.user) {
      authStore.user = {
        ...authStore.user,
        autoTranslate: updated?.autoTranslate ?? settings.value.autoTranslate,
        aiSuggestionsEnabled: updated?.aiSuggestionsEnabled ?? settings.value.aiSuggestionsEnabled,
        messageNotifications: updated?.messageNotifications ?? settings.value.messageNotifications,
        readReceiptsEnabled: updated?.readReceiptsEnabled ?? settings.value.readReceiptsEnabled,
      }
      localStorage.setItem('currentUser', JSON.stringify(authStore.user))
    }
  } catch (err) {
    console.error('Lỗi cập nhật cài đặt:', err)
    settings.value[field] = !value
  } finally {
    savingSetting.value = false
  }
}

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 2: TẢI DỮ LIỆU HỒ SƠ CÁ NHÂN & DANH SÁCH CHẶN
// █████████████████████████████████████████████████████████████████████████████

const avatarSrc = computed(() => getImageUrl(userProfile.value.avatar))

function buildInitials(name = '') {
  const words = name.trim().split(/\s+/).filter(Boolean)
  if (!words.length) return '??'
  return (words.length === 1 ? words[0].slice(0, 2) : words[0][0] + words[words.length - 1][0]).toUpperCase()
}

async function loadBlockedCount() {
  try {
    const res = await getBlockedUsers()
    const list = Array.isArray(res) ? res : res?.content || []
    blockedCount.value = list.length
  } catch {
    blockedCount.value = 0
  }
}

async function loadProfile() {
  try {
    const me = (await authStore.initUser()) || authStore.user
    if (me) {
      userProfile.value = {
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
      settings.value.autoTranslate = Boolean(me.autoTranslate)
      settings.value.aiSuggestionsEnabled = me.aiSuggestionsEnabled !== false
      settings.value.messageNotifications = me.messageNotifications !== false
      settings.value.readReceiptsEnabled = me.readReceiptsEnabled !== false
    }
    loadBlockedCount()
  } catch (e) {
    console.warn('Không tải được hồ sơ:', e)
  }
}

onMounted(loadProfile)

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 3: CẬP NHẬT HỒ SƠ & ĐĂNG XUẤT
// █████████████████████████████████████████████████████████████████████████████

async function handleProfileSave(updatedUser) {
  userProfile.value = {
    ...userProfile.value,
    ...updatedUser,
    displayName: updatedUser.username || updatedUser.displayName,
    initials: buildInitials(updatedUser.username || updatedUser.displayName),
  }
  // Cập nhật auth store
  if (authStore.user) {
    authStore.user = {
      ...authStore.user,
      ...updatedUser,
      avatarUrl: updatedUser.avatar || authStore.user.avatarUrl,
    }
    localStorage.setItem('currentUser', JSON.stringify(authStore.user))
  }
  // Đồng bộ avatar vào chat store để realtime cập nhật avatar ở mọi nơi (tin nhắn, seen, sidebar)
  const newAv = updatedUser.avatar || updatedUser.avatarUrl
  if (newAv) {
    const chatStore = useChatStore()
    const myId = authStore.user?.userId || authStore.user?.id
    if (myId) {
      chatStore.updateUserAvatar(myId, newAv)
    }
  }
}

async function handleLogout() {
  await authStore.logout()
  router.push('/login')
}
</script>

<template>
  <div
    class="app-container"
    :class="{ 'mobile-general-open': isMobile && activeTab === 'general' }"
  >
    <!-- Cột 1: Navigation Sidebar -->
    <NavigationSidebar current-page="setting" />

    <!-- Cột 2: Settings Sidebar Menu -->
    <div class="settings-sidebar">
      <!-- App Header -->
      <section class="nameApp">
        <div class="logo-title">feam.</div>
      </section>

      <!-- Sidebar Section Header -->
      <div class="sidebar-header">
        <div class="title-row">
          <h1 class="page-title">{{ activeTab === 'profile' ? 'Hồ sơ' : 'Cài đặt' }}</h1>
          <!-- [RESPONSIVE] Trên Mobile: bấm icon setting để mở Tùy chọn chung, bấm lại để về Hồ sơ cá nhân -->
          <button
            class="settings-action-btn"
            :title="activeTab === 'profile' ? 'Tùy chọn chung' : 'Quay lại hồ sơ'"
            @click="activeTab = activeTab === 'profile' ? 'general' : 'profile'"
          >
            <font-awesome-icon v-if="activeTab === 'general'" icon="chevron-left" />
            <font-awesome-icon v-else icon="gear" />
          </button>
        </div>
      </div>

      <!-- Navigation Category -->
      <div class="nav-category">
        <span class="category-title">TÙY CHỈNH</span>
      </div>

      <!-- Settings Menu Items -->
      <div class="settings-menu-list">
        <!-- Mục 1: Hồ sơ cá nhân -->
        <div
          class="menu-item"
          :class="{ active: activeTab === 'profile' }"
          role="button"
          tabindex="0"
          @click="activeTab = 'profile'"
          @keydown.enter="activeTab = 'profile'"
        >
          <div class="item-left">
            <svg
              class="item-icon"
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
              <circle cx="12" cy="7" r="4" />
            </svg>
            <span class="item-text">Hồ sơ cá nhân</span>
          </div>
          <svg
            class="chevron-icon"
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </div>

        <!-- Mục 2: Tùy chọn chung -->
        <div
          class="menu-item"
          :class="{ active: activeTab === 'general' }"
          role="button"
          tabindex="0"
          @click="activeTab = 'general'"
          @keydown.enter="activeTab = 'general'"
        >
          <div class="item-left">
            <svg
              class="item-icon"
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <circle cx="12" cy="12" r="3" />
              <path
                d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"
              />
            </svg>
            <span class="item-text">Tùy chọn chung</span>
          </div>
          <svg
            class="chevron-icon"
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <polyline points="9 18 15 12 9 6" />
          </svg>
        </div>
      </div>

      <!-- Bottom Mini Profile -->
    </div>

    <!-- Cột 3: Nội dung chính của Cài đặt -->
    <div class="settings-content-view">
      <!-- 1. Giao diện Hồ sơ cá nhân -->
      <div v-if="!isMobile ? activeTab === 'profile' : true" class="tab-pane">
        <!-- Header -->
        <div class="content-header">
          <span class="tag-label">HỒ SƠ CÁ NHÂN</span>
          <h1 class="heading-title">Xin chào, {{ userProfile.displayName || 'bạn' }}.</h1>
        </div>

        <!-- Component chỉnh sửa & hiển thị hồ sơ -->
        <div class="profile-component-wrap">
          <UserProfileEdit
            :user="userProfile"
            @save="handleProfileSave"
          />
        </div>
      </div>

      <!-- 2. Giao diện Tùy chọn chung (Trên Mobile là lớp xếp tầng trượt từ phải, hỗ trợ vuốt trái->phải để đóng) -->
      <div
        v-if="activeTab === 'general'"
        class="tab-pane settings-general-layer"
        :class="{ 'is-swiping': settingsSwipe.isSwiping.value }"
        :style="settingsSwipe.detailStyle()"
        @touchstart.passive="settingsSwipe.onTouchStart"
        @touchmove.passive="settingsSwipe.onTouchMove"
        @touchend="settingsSwipe.onTouchEnd"
      >
        <!-- Mobile Subview Header -->
        <div v-if="isMobile" class="mobile-settings-header">
          <button type="button" class="mobile-back-btn" @click="activeTab = 'profile'">
            <font-awesome-icon icon="chevron-left" />
            <span>Hồ sơ</span>
          </button>
          <span class="mobile-settings-title">Cài đặt</span>
        </div>

        <!-- Header -->
        <div class="content-header">
          <h2 class="heading-title">CÀI ĐẶT CHUNG</h2>
        </div>

        <div class="settings-cards-wrap">
          <!-- Card 1: Thông báo -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge blue">
                <svg
                  width="18"
                  height="18"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9" />
                  <path d="M13.73 21a2 2 0 0 1-3.46 0" />
                </svg>
              </div>
              <div class="card-title-text">
                <h3>Thông báo</h3>
              </div>
            </div>

            <div class="toggle-list">
              <!-- Thông báo tin nhắn (tầng 1 tổng thể, lưu DB) -->
              <SettingToggle
                :model-value="settings.messageNotifications"
                :disabled="savingSetting"
                title="Thông báo tin nhắn"
                description="Nhận thông báo khi có tin nhắn mới"
                @update:model-value="(val) => handleToggleUserSetting('messageNotifications', val)"
              />

              <!-- Âm thanh thông báo (giữ trong code nhưng ẩn theo yêu cầu) -->
              <SettingToggle
                v-if="false"
                v-model="settings.soundNotifications"
                title="Âm thanh thông báo"
                description="Phát âm thanh cho các cập nhật mới"
              />
            </div>
          </div>

          <!-- Card 2: Tính năng AI (đồng bộ Backend đa thiết bị) -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge blue">
                <font-awesome-icon icon="language" />
              </div>
              <div class="card-title-text">
                <h3>Tính năng AI</h3>
              </div>
            </div>

            <div class="toggle-list">
              <SettingToggle
                :model-value="settings.autoTranslate"
                :disabled="savingSetting"
                title="Tự động dịch tin nhắn mới"
                description="Tự động dịch tin nhắn ngôn ngữ khác trong phòng đang mở"
                @update:model-value="(val) => handleToggleUserSetting('autoTranslate', val)"
              />

              <div class="card-inner-divider"></div>

              <SettingToggle
                :model-value="settings.aiSuggestionsEnabled"
                :disabled="savingSetting"
                title="Gợi ý tạo bình chọn & lời nhắc"
                description="Hiển thị gợi ý AI tự động khi hội thoại có nội dung hẹn lịch hoặc bình chọn"
                @update:model-value="(val) => handleToggleUserSetting('aiSuggestionsEnabled', val)"
              />
            </div>
          </div>

          <!-- Card 3: Quyền riêng tư (đã bỏ chế độ tối theo thống nhất) -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge purple">
                <svg
                  width="18"
                  height="18"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                </svg>
              </div>
              <div class="card-title-text">
                <h3>Quyền riêng tư</h3>
              </div>
            </div>

            <div class="toggle-list">
              <!-- Hiển thị đã xem (lưu DB) -->
              <SettingToggle
                :model-value="settings.readReceiptsEnabled"
                :disabled="savingSetting"
                title="Hiển thị đã xem"
                description="Người khác biết bạn đã đọc tin nhắn"
                @update:model-value="(val) => handleToggleUserSetting('readReceiptsEnabled', val)"
              />
            </div>
          </div>

          <!-- Card 4: Danh sách chặn (cấu trúc đồng bộ với các settings-card khác) -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge red">
                <font-awesome-icon icon="ban" />
              </div>
              <div class="card-title-text">
                <h3>Danh sách chặn</h3>
              </div>
            </div>

            <div class="toggle-list">
              <div
                class="settings-clickable-row"
                role="button"
                tabindex="0"
                @click="showBlockedListModal = true"
                @keydown.enter="showBlockedListModal = true"
              >
                <div class="clickable-row-left">
                  <div class="row-texts">
                    <span class="row-title">Người dùng đã chặn</span>
                    <span class="row-desc">Quản lý những người dùng bạn đã chặn</span>
                  </div>
                </div>
                <div class="clickable-row-right">
                  <span v-if="blockedCount > 0" class="badge-count">{{ blockedCount }}</span>
                  <svg
                    class="chevron-icon"
                    width="16"
                    height="16"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.5"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  >
                    <polyline points="9 18 15 12 9 6" />
                  </svg>
                </div>
              </div>
            </div>
          </div>

          <!-- Card 5: Thông tin xác thực (đồng bộ cấu trúc với các settings-card phía trên) -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge blue">
                <font-awesome-icon icon="lock" />
              </div>
              <div class="card-title-text">
                <h3>Thông tin xác thực</h3>
              </div>
            </div>

            <div class="toggle-list">
              <div
                class="settings-clickable-row"
                role="button"
                tabindex="0"
                @click="showAuthModal = true"
                @keydown.enter="showAuthModal = true"
              >
                <div class="clickable-row-left">
                  <div class="row-texts">
                    <span class="row-title">Chỉnh sửa thông tin xác thực</span>
                    <span class="row-desc">Cập nhật email, số điện thoại và mật khẩu</span>
                  </div>
                </div>
                <div class="clickable-row-right">
                  <svg
                    class="chevron-icon"
                    width="16"
                    height="16"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.5"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  >
                    <polyline points="9 18 15 12 9 6" />
                  </svg>
                </div>
              </div>
            </div>
          </div>

          <!-- Card 6: Ứng dụng PWA (đồng bộ cấu trúc với các settings-card phía trên) -->
          <div class="settings-card">
            <div class="card-title-group">
              <div class="card-icon-badge blue">
                <svg
                  width="18"
                  height="18"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <rect x="5" y="2" width="14" height="20" rx="2" ry="2" />
                  <line x1="12" y1="18" x2="12.01" y2="18" />
                </svg>
              </div>
              <div class="card-title-text">
                <h3>Ứng dụng Feam</h3>
              </div>
            </div>

            <div class="toggle-list">
              <div
                v-if="!isPwaInstalled"
                class="settings-clickable-row"
                role="button"
                tabindex="0"
                @click="handleInstallPwa"
                @keydown.enter="handleInstallPwa"
              >
                <div class="clickable-row-left">
                  <div class="row-texts">
                    <span class="row-title">Cài đặt ứng dụng Feam (PWA)</span>
                    <span class="row-desc">Thêm vào màn hình chính để truy cập nhanh hơn</span>
                  </div>
                </div>
                <div class="clickable-row-right">
                  <svg
                    class="chevron-icon"
                    width="16"
                    height="16"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2.5"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  >
                    <polyline points="9 18 15 12 9 6" />
                  </svg>
                </div>
              </div>

              <div v-else class="settings-clickable-row" style="cursor: default;">
                <div class="clickable-row-left">
                  <div class="row-texts">
                    <span class="row-title">Ứng dụng Feam đã được cài đặt</span>
                    <span class="row-desc">Đang sẵn sàng trên thiết bị của bạn</span>
                  </div>
                </div>
                <div class="clickable-row-right">
                  <span class="badge-pwa-installed">Đã cài</span>
                </div>
              </div>
            </div>
          </div>

          <!-- Quick Navigation Actions -->
          <div class="action-links-group">

            <!-- Đăng xuất khỏi BlueSpace -->
            <div
              class="action-item danger"
              role="button"
              tabindex="0"
              @click="handleLogout"
              @keydown.enter="handleLogout"
            >
              <div class="action-left">
                <svg
                  width="18"
                  height="18"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                  <polyline points="16 17 21 12 16 7" />
                  <line x1="21" y1="12" x2="9" y2="12" />
                </svg>
                <span>Đăng xuất</span>
              </div>
              <svg
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2.5"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <polyline points="9 18 15 12 9 6" />
              </svg>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Modal Danh sách chặn -->
    <Modal_BlockedList
      v-if="showBlockedListModal"
      @close="showBlockedListModal = false"
      @unblocked="loadBlockedCount"
    />

    <!-- Modal Chỉnh sửa thông tin xác thực -->
    <Modal_AuthCredentials
      v-if="showAuthModal"
      :email="userProfile.email"
      :phone-number="userProfile.phoneNumber"
      @close="showAuthModal = false"
    />

    <!-- Modal Hướng dẫn cài đặt PWA -->
    <Modal_PwaInstallGuide
      :show="showPwaModal"
      @close="showPwaModal = false"
    />
  </div>
</template>

<style scoped>

.app-container {
  display: grid;
  grid-template-columns: 80px 370px 1fr;
  width: 100%;
  height: 100vh;
  overflow: hidden;
  font-family: 'Quicksand', sans-serif;
}

/* Cột 2: Settings Sidebar */
.settings-sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #ffffff;
  border-right: 1px solid #e6eaf2;
  box-sizing: border-box;
}

.nameApp {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 24px 8px 24px;
}

.logo-title {
  font-size: 26px;
  font-weight: 700;
  background: linear-gradient(
    to right,
    #0a192f 0%,
    #1e3a8a 25%,
    #2563eb 50%,
    #3b82f6 75%,
    #60a5fa 100%
  );
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  letter-spacing: -0.5px;
}

.menu-icon {
  font-size: 18px;
  color: #94a3b8;
  cursor: pointer;
  transition: color 0.2s ease;
}

.menu-icon:hover {
  color: #3b82f6;
}

.sidebar-header {
  padding: 10px 24px 14px 24px;
}

.title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 36px;
}

.page-title {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.25;
  color: #1e293b;
  margin: 0;
}

.settings-action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  background-color: #e6edfd;
  border: none;
  border-radius: 10px;
  color: #2563eb;
  cursor: pointer;
  transition: all 0.2s ease;
}

.settings-action-btn:hover {
  background-color: #dbeafe;
}

.nav-category {
  padding: 8px 24px 6px 24px;
}

.category-title {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.6px;
  color: #94a3b8;
}

.settings-menu-list {
  flex: 1;
  padding: 8px 16px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-radius: 12px;
  cursor: pointer;
  color: #64748b;
  font-weight: 600;
  transition: all 0.15s ease;
  user-select: none;
}

.menu-item:hover {
  background-color: #f8fafd;
  color: #1e293b;
}

.menu-item.active {
  background-color: #eff6ff;
  color: #2563eb;
}

.item-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.item-icon {
  flex-shrink: 0;
}

.item-text {
  font-size: 14px;
}

.chevron-icon {
  color: #94a3b8;
  transition: transform 0.15s;
}

.menu-item:hover .chevron-icon {
  transform: translateX(2px);
}

.menu-item.active .chevron-icon {
  color: #2563eb;
}
/* Cột 3: Main Settings View */
.settings-content-view {
  flex: 1;
  height: 100%;
  background-color: #f8f9fd;
  overflow-y: auto;
  padding: 40px 48px;
  box-sizing: border-box;
}

.tab-pane {
  display: flex;
  flex-direction: column;
}

.content-header {
  margin-bottom: 30px;
}
.heading-title {
  font-size: 32px;
  font-weight: 700;
  color: #1e293b;
  margin: 6px 0 8px 0;
}

.profile-component-wrap {
  display: flex;
  flex-direction: column;
}

/* General Options Cards */
.settings-cards-wrap {
  display: flex;
  flex-direction: column;
  gap: 20px;
  width: 100%;
  max-width: 800px;
  margin: 0 auto;
}

.settings-card {
  background-color: #ffffff;
  border-radius: 20px;
  padding: 24px;
  border: 1px solid #eef2f7;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.03);
}

.card-title-group {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
}

.card-icon-badge {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.card-icon-badge.blue {
  background-color: #eff6ff;
  color: #2563eb;
}

.card-icon-badge.purple {
  background-color: #f5f3ff;
  color: #7c3aed;
}

.card-title-text h3 {
  font-size: 16px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 2px 0;
}

.card-title-text p {
  font-size: 13px;
  color: #64748b;
  margin: 0;
}

.toggle-list {
  display: flex;
  flex-direction: column;
}

.card-inner-divider {
  height: 1px;
  background-color: #f1f5f9;
  margin: 4px 20px;
}

/* Action Links */
.action-links-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.action-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 24px;
  background-color: #ffffff;
  border-radius: 16px;
  border: 1px solid #eef2f7;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.02);
  cursor: pointer;
  color: #334155;
  font-weight: 600;
  font-size: 14px;
  transition: all 0.15s ease;
  user-select: none;
}

.action-item:hover {
  background-color: #f8fafc;
  transform: translateY(-1px);
}

.action-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.action-item.danger {
  color: #dc2626;
}

.action-item.danger:hover {
  background-color: #fef2f2;
}

.action-item.pwa-install {
  border-color: #dbeafe;
  background-color: #f8faff;
  color: #1d4ed8;
}

.action-item.pwa-install:hover {
  background-color: #eff6ff;
  border-color: #bfdbfe;
}

.action-item.pwa-installed {
  opacity: 0.85;
  cursor: default;
}

.badge-pwa-install {
  font-size: 0.75rem;
  font-weight: 600;
  color: #ffffff;
  background-color: #2563eb;
  padding: 4px 12px;
  border-radius: 20px;
  box-shadow: 0 2px 4px rgba(37, 99, 235, 0.2);
}

.badge-pwa-installed {
  font-size: 0.75rem;
  font-weight: 600;
  color: #16a34a;
  background-color: #dcfce7;
  padding: 4px 12px;
  border-radius: 20px;
}

/* Clickable row inside card (Danh sách chặn) */
.settings-clickable-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 20px;
  border-radius: 14px;
  cursor: pointer;
  transition: all 0.15s ease;
  user-select: none;
}

.settings-clickable-row:hover {
  background-color: #f8fafc;
}

.clickable-row-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.row-texts {
  display: flex;
  flex-direction: column;
}

.row-title {
  font-size: 14px;
  font-weight: 700;
  color: #1e293b;
}

.row-desc {
  font-size: 12px;
  color: #64748b;
  margin-top: 1px;
}

.clickable-row-right {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #94a3b8;
}

.badge-count {
  padding: 2px 8px;
  border-radius: 12px;
  background-color: #fee2e2;
  color: #dc2626;
  font-size: 12px;
  font-weight: 700;
}

.card-icon-badge.red {
  background-color: #fee2e2;
  color: #dc2626;
}

/* [RESPONSIVE] Tablet (768px - 1024px): thu nhỏ cột menu cài đặt bên trái */
@media (max-width: 1024px) {
  .app-container {
    grid-template-columns: var(--nav-width-tablet, 68px) var(--list-width-tablet, 270px) 1fr;
  }

  .settings-content-view {
    padding: 24px 20px;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): mặc định mở Hồ sơ cá nhân, thu gọn padding & chiều cao để hạn chế cuộn */
@media (max-width: 767px) {
  .app-container {
    display: flex;
    flex-direction: column;
    height: 100dvh;
    overflow-y: auto;
    padding-bottom: var(--nav-height-mobile, 58px);
  }

  .settings-sidebar {
    width: 100%;
    height: auto;
    border-right: none;
    border-bottom: 1px solid #e6eaf2;
    flex-shrink: 0;
  }

  .sidebar-header {
    padding: 10px 14px;
  }

  .page-title {
    font-size: 20px;
  }

  .nav-category,
  .settings-menu-list {
    display: none;
  }

  .settings-content-view {
    width: 100%;
    height: auto;
    overflow-y: visible;
    border-left: none;
    padding: 10px 12px;
  }

  /* [RESPONSIVE] Ẩn phần chữ tiêu đề thừa ("Hồ sơ cá nhân / Xin chào...", "Cài đặt chung") trên Mobile */
  .content-header {
    display: none;
  }

  .settings-cards-wrap {
    max-width: 100%;
    gap: 10px;
  }

  .settings-card {
    padding: 10px 12px;
    border-radius: 14px;
  }

  .settings-card :deep(.toggle-row),
  .settings-clickable-row {
    padding: 7px 6px;
  }

  /* [RESPONSIVE] Lớp xếp tầng cho Cài đặt chung khi mở từ Hồ sơ trên Mobile */
  .settings-general-layer {
    position: fixed;
    inset: 0;
    z-index: 25;
    background-color: #f8f9fd;
    overflow-y: auto;
    padding: 0 12px calc(var(--nav-height-mobile, 58px) + 16px) 12px;
    box-shadow: -8px 0 28px rgba(15, 23, 42, 0.16);
    animation: settingsSlideIn 0.24s cubic-bezier(0.25, 1, 0.5, 1);
    will-change: transform;
  }

  .settings-general-layer.is-swiping {
    transition: none !important;
  }

  .mobile-settings-header {
    position: sticky;
    top: 0;
    z-index: 5;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 10px 4px 12px 4px;
    background-color: #f8f9fd;
  }

  .mobile-back-btn {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    border: none;
    background: #eef2ff;
    color: #2563eb;
    font-family: inherit;
    font-size: 13px;
    font-weight: 700;
    padding: 6px 12px;
    border-radius: 10px;
    cursor: pointer;
  }

  .mobile-settings-title {
    position: absolute;
    left: 50%;
    transform: translateX(-50%);
    pointer-events: none;
    font-size: 17px;
    font-weight: 700;
    color: #1e293b;
  }

  @keyframes settingsSlideIn {
    from {
      transform: translateX(100%);
    }
    to {
      transform: translateX(0);
    }
  }
}
</style>
