<script setup>
import { computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { useNotificationStore } from '@/stores/notification'
import { getImageUrl } from '@/api/user.api'

const props = defineProps({
  currentPage: {
    type: String,
    default: '',
  },
})
const auth = useAuthStore()
const chatStore = useChatStore()
const notificationStore = useNotificationStore()
const { user: me } = storeToRefs(auth)

// Kiểm tra có tin nhắn chưa đọc ở các phòng chat
const hasNewMessages = computed(() => {
  if (chatStore.totalUnreadCount > 0) return true
  return (chatStore.rooms || []).some((r) => r.hasUnread || (r.unreadCount || 0) > 0)
})

// Kiểm tra có thông báo kết bạn mới chưa đọc (ẩn khi đang đứng ở tab Danh bạ)
const hasNewContacts = computed(() => {
  if (activeTab.value === 'contactList') return false
  return (notificationStore.notifications || []).some(
    (n) => !n.isRead && String(n.notificationType || '').startsWith('FRIEND_'),
  )
})

// Kiểm tra có lịch hẹn hoặc bình chọn mới chưa đọc (ẩn khi đang đứng ở tab Không gian của tôi)
const hasNewPrivateSpace = computed(() => {
  if (activeTab.value === 'home') return false
  return (notificationStore.notifications || []).some((n) => {
    if (n.isRead) return false
    const t = String(n.notificationType || '')
    return t.startsWith('REMINDER_') || t.startsWith('POLL_')
  })
})

const isAdmin = computed(() => {
  const role = me.value?.role
  return role === 'ADMIN' || role === 'SUPER_ADMIN'
})

const myInitials = computed(() => {
  const w = (me.value?.username || '').trim().split(/\s+/).filter(Boolean)
  if (!w.length) return '  '
  return (w.length === 1 ? w[0].slice(0, 2) : w[0][0] + w[w.length - 1][0]).toUpperCase()
})

const myAvatarSrc = computed(() => getImageUrl(me.value?.avatarUrl || ''))

onMounted(() => auth.initUser())

const router = useRouter()
const route = useRoute()

const activeTab = computed(() => {
  if (props.currentPage) return props.currentPage
  if (!route) return 'message'
  if (route.path.startsWith('/contacts')) return 'contactList'
  if (route.path.startsWith('/chat')) return 'message'
  if (route.path.startsWith('/private-space')) return 'home'
  if (route.path.startsWith('/settings')) return 'setting'
  if (route.path.startsWith('/admin')) return 'admin'
  return 'message'
})

// Tự động đánh dấu đã đọc các thông báo thuộc tab khi người dùng mở tab đó
watch(
  activeTab,
  (tab) => {
    if (tab === 'contactList') {
      ;(notificationStore.notifications || [])
        .filter((n) => !n.isRead && String(n.notificationType || '').startsWith('FRIEND_'))
        .forEach((n) => notificationStore.markAsRead(n.notificationId))
    } else if (tab === 'home') {
      ;(notificationStore.notifications || [])
        .filter((n) => {
          if (n.isRead) return false
          const t = String(n.notificationType || '')
          return t.startsWith('REMINDER_') || t.startsWith('POLL_')
        })
        .forEach((n) => notificationStore.markAsRead(n.notificationId))
    }
  },
  { immediate: true },
)

function navigateTo(page, targetPath) {
  if (route && route.path === targetPath) return
  router.push(targetPath)
}
</script>

<template>
  <div class="sidebar">
    <img
      src="/logo/feam_logo.png"
      alt="Feam"
      class="logo"
      title="Feam"
      @click="navigateTo('message', '/chat')"
    />

    <div class="navigation">
      <div
        class="nav-item"
        :class="{ active: activeTab === 'home' }"
        title="Không gian của tôi"
        role="button"
        tabindex="0"
        @click="navigateTo('home', '/private-space')"
        @keydown.enter="navigateTo('home', '/private-space')"
      >
        <div class="icon-box">
          <font-awesome-icon class="nav-icon" :icon="['far', 'house']" />
          <span class="dot" :class="{ 'dot--new': hasNewPrivateSpace }"></span>
        </div>
      </div>

      <!-- Tin nhắn / Chat -->
      <div
        class="nav-item"
        :class="{ active: activeTab === 'message' }"
        title="Tin nhắn"
        role="button"
        tabindex="0"
        @click="navigateTo('message', '/chat')"
        @keydown.enter="navigateTo('message', '/chat')"
      >
        <div class="icon-box">
          <font-awesome-icon class="nav-icon" :icon="['far', 'message']" />
          <span class="dot" :class="{ 'dot--new': hasNewMessages }"></span>
        </div>
      </div>

      <!-- Danh bạ / Contacts -->
      <div
        class="nav-item"
        :class="{ active: activeTab === 'contactList' }"
        title="Danh bạ"
        role="button"
        tabindex="0"
        @click="navigateTo('contactList', '/contacts')"
        @keydown.enter="navigateTo('contactList', '/contacts')"
      >
        <div class="icon-box">
          <font-awesome-icon class="nav-icon" icon="user-group" />
          <span class="dot" :class="{ 'dot--new': hasNewContacts }"></span>
        </div>
      </div>

      <!-- Cài đặt / Settings -->
      <div
        class="nav-item"
        :class="{ active: activeTab === 'setting' }"
        title="Cài đặt"
        role="button"
        tabindex="0"
        @click="navigateTo('setting', '/settings')"
        @keydown.enter="navigateTo('setting', '/settings')"
      >
        <div class="icon-box">
          <font-awesome-icon class="nav-icon" icon="gear" />
          <span class="dot"></span>
        </div>
      </div>

      <!-- Quản trị hệ thống / Admin Portal (Chỉ hiển thị cho Quản trị viên) -->
      <div
        v-if="isAdmin"
        class="nav-item"
        :class="{ active: activeTab === 'admin' }"
        title="Trung tâm quản trị (Admin)"
        role="button"
        tabindex="0"
        @click="navigateTo('admin', '/admin')"
        @keydown.enter="navigateTo('admin', '/admin')"
      >
        <div class="icon-box">
          <font-awesome-icon class="nav-icon" icon="user-shield" />
          <span class="dot"></span>
        </div>
      </div>
    </div>

    <!-- Tài khoản -->
    <div
      class="account"
      title="Tài khoản"
      role="button"
      tabindex="0"
      @click="navigateTo('setting', '/settings')"
      @keydown.enter="navigateTo('setting', '/settings')"
    >
      <img v-if="myAvatarSrc" :src="myAvatarSrc" :alt="myInitials" class="account-avatar-img" />
      <span v-else class="account-avatar-initials">{{ myInitials }}</span>
    </div>
  </div>
</template>

<style scoped>

.sidebar {
  display: flex;
  flex-direction: column;
  font-family: 'Quicksand', sans-serif;
  font-size: 100%;
  font-weight: 600;
  width: 80px;
  height: 100%;
  background-color: #0f2547;
  color: #e6edfd;
  align-items: center;
  box-sizing: border-box;
  padding: 16px 0;
  user-select: none;
  flex-shrink: 0;
}

.logo {
  width: 44px;
  height: 44px;
  object-fit: cover;
  border-radius: 1rem;
  cursor: pointer;
  outline: none;
  transition:
    transform 0.15s ease,
    opacity 0.15s ease;
}

.logo:hover {
  opacity: 0.92;
  transform: scale(1.05);
}

.logo:focus,
.logo:focus-visible {
  outline: none;
}

.navigation {
  display: flex;
  flex-direction: column;
  gap: 32px;
  font-size: 26px;
  margin-top: 36px;
  color: #6b81a2;
  width: 100%;
  align-items: center;
}

.nav-item {
  position: relative;
  width: 100%;
  display: flex;
  justify-content: center;
  cursor: pointer;
  outline: none;
  -webkit-tap-highlight-color: transparent;
}

.nav-item:focus,
.nav-item:focus-visible {
  outline: none;
}

.icon-box {
  position: relative;
  display: flex;
  justify-content: center;
  align-items: center;
  width: 48px;
  height: 48px;
  border-radius: 0.7rem;
  color: #6b81a2;
  outline: none;
  transition: all 0.2s ease-in;
}

.icon-box:focus,
.icon-box:focus-visible {
  outline: none;
}

.nav-icon {
  padding: 7px;
  transition: all 0.2s ease-in;
}

.nav-item:hover .icon-box {
  color: white;
  background-color: #294a86;
}

.nav-item.active .icon-box {
  background-color: #294a86;
  color: white;
}

/* === DẤU GẠCH TRẠNG THÁI ACTIVE === */
.nav-item.active::before {
  content: '';
  position: absolute;
  left: 0; /* Sát mép trái tuyệt đối của thanh sidebar */
  top: 50%;
  transform: translateY(-50%);
  width: 4px;
  height: 28px;
  background-color: #799bf1;
  border-radius: 0 4px 4px 0;
}

/* === ĐỊNH DẠNG DẤU CHẤM === */
.dot {
  display: none; /* Ẩn mặc định ở tất cả các nút */
  position: absolute;
  top: 6px;
  right: 6px;
  width: 10px;
  height: 10px;
  background-color: #799bf1;
  border-radius: 50%;
  border: 2px solid #294a86;
}

/* CHỈ HIỂN THỊ DẤU CHẤM Ở NÚT ĐANG ACTIVE HOẶC KHI CÓ THÔNG BÁO MỚI */
.nav-item.active .dot {
  display: block;
}

.dot.dot--new {
  display: block;
  background-color: #ef4444;
  border-color: #1e3766;
}

.account {
  width: 46px;
  height: 46px;
  margin-top: auto;
  margin-bottom: 8px;
  background-color: #294a86;
  border-radius: 0.9rem;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  outline: none;
  transition:
    transform 0.15s ease,
    background-color 0.15s ease;
  user-select: none;
}

.account:hover {
  background-color: #3b65b0;
  transform: scale(1.03);
}

.account:focus,
.account:focus-visible {
  outline: none;
}

.account-avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 0.9rem;
  object-fit: cover;
  display: block;
}

.account-avatar-initials {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: 'Quicksand', sans-serif;
  font-size: 15px;
  font-weight: 700;
  color: #ffffff;
  background: linear-gradient(135deg, #3b82f6, #6366f1);
  border-radius: 0.9rem;
}

/* [RESPONSIVE] Tablet (768px - 1024px): thu gọn nhẹ thanh nav dọc */
@media (max-width: 1024px) {
  .sidebar {
    width: var(--nav-width-tablet, 68px);
    padding: 14px 0;
  }

  .navigation {
    gap: 24px;
    font-size: 22px;
    margin-top: 28px;
  }

  .icon-box {
    width: 44px;
    height: 44px;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): chuyển 4 nút điều hướng thành Bottom Navigation Bar */
@media (max-width: 767px) {
  .sidebar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    width: 100%;
    height: var(--nav-height-mobile, 58px);
    flex-direction: row;
    justify-content: space-around;
    align-items: center;
    padding: 0 8px;
    z-index: 1200;
    border-top: 1px solid rgba(255, 255, 255, 0.1);
    box-shadow: 0 -2px 12px rgba(15, 37, 71, 0.18);
  }

  .logo,
  .account {
    display: none;
  }

  .navigation {
    flex-direction: row;
    justify-content: space-around;
    align-items: center;
    gap: 0;
    margin-top: 0;
    width: 100%;
    height: 100%;
    font-size: 20px;
  }

  .nav-item {
    flex: 1;
    height: 100%;
    align-items: center;
  }

  .icon-box {
    width: 44px;
    height: 44px;
  }

  .nav-item.active::before {
    left: 50%;
    top: 0;
    transform: translateX(-50%);
    width: 28px;
    height: 3px;
    border-radius: 0 0 4px 4px;
  }
}
</style>
