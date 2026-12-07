<template>
  <header class="admin-topbar">
    <div class="topbar-inner">
      <!-- Left: Logo bluespace + Admin Badge -->
      <div class="logo-area" @click="$emit('select-tab', 'overview')">
        <div class="shield-logo">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
            <polyline points="9 12 11 14 15 10"/>
          </svg>
        </div>
        <span class="logo-text">Feam</span>
        <span class="admin-badge">Admin</span>
      </div>

      <!-- Center / Tabs Bar -->
      <nav class="nav-tabs">
        <button
          type="button"
          class="nav-tab"
          :class="{ active: currentTab === 'overview' }"
          @click="$emit('select-tab', 'overview')"
        >
          <svg class="tab-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="18" y1="20" x2="18" y2="10"/>
            <line x1="12" y1="20" x2="12" y2="4"/>
            <line x1="6" y1="20" x2="6" y2="14"/>
          </svg>
          <span>Tổng quan</span>
        </button>

        <button
          type="button"
          class="nav-tab"
          :class="{ active: currentTab === 'users' }"
          @click="$emit('select-tab', 'users')"
        >
          <svg class="tab-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
            <circle cx="9" cy="7" r="4"/>
            <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
            <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
          </svg>
          <span>Người dùng</span>
        </button>

        <button
          type="button"
          class="nav-tab"
          :class="{ active: currentTab === 'ai' }"
          @click="$emit('select-tab', 'ai')"
        >
          <svg class="tab-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
          </svg>
          <span>AI &amp; Chi phí</span>
        </button>

        <button
          type="button"
          class="nav-tab"
          :class="{ active: currentTab === 'config' }"
          @click="$emit('select-tab', 'config')"
        >
          <svg class="tab-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="3"/>
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/>
          </svg>
          <span>Cấu hình</span>
        </button>

        <button
          type="button"
          class="nav-tab"
          :class="{ active: currentTab === 'security' }"
          @click="$emit('select-tab', 'security')"
        >
          <svg class="tab-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
          </svg>
          <span>Bảo mật & nhật ký</span>
        </button>
      </nav>

      <!-- Right: System status, Notif, Avatar -->
      <div class="topbar-right">

        <!-- User Menu Popover -->
        <div class="user-menu-wrapper">
          <div
            class="admin-avatar"
            :class="{ 'admin-avatar--active': currentTab === 'profile' }"
            :title="adminName"
            @click="toggleDropdown"
          >
            <img v-if="adminAvatarUrl" :src="adminAvatarUrl" class="admin-avatar-img" :alt="adminName" />
            <span v-else>{{ adminInitials }}</span>
          </div>

          <div v-if="showDropdown" class="admin-dropdown" @click.stop>
            <div class="user-info-box">
              <div class="dropdown-name">{{ adminName }}</div>
              <div class="dropdown-email">{{ adminEmail }}</div>
              <span class="dropdown-role-badge">{{ roleLabel }}</span>
            </div>
            <div class="dropdown-divider"></div>

            <button type="button" class="dropdown-item" @click="handleOpenProfile">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/>
                <circle cx="12" cy="7" r="4"/>
              </svg>
              <span>Hồ sơ & Tài khoản</span>
            </button>

            <button type="button" class="dropdown-item dropdown-item--danger" @click="handleLogout">
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/>
                <polyline points="16 17 21 12 16 7"/>
                <line x1="21" y1="12" x2="9" y2="12"/>
              </svg>
              <span>Đăng xuất</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  </header>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getImageUrl } from '@/api/user.api'

defineProps({
  currentTab: {
    type: String,
    default: 'overview',
  },
})

const emit = defineEmits(['select-tab'])

const auth = useAuthStore()
const router = useRouter()
const showDropdown = ref(false)

const adminName = computed(() => auth.user?.username || 'Admin')
const adminEmail = computed(() => auth.user?.email || '')
const adminAvatarUrl = computed(() => {
  return auth.user?.avatarUrl ? getImageUrl(auth.user.avatarUrl) : ''
})
const roleLabel = computed(() => {
  if (auth.user?.role === 'SUPER_ADMIN') return 'Super Admin'
  if (auth.user?.role === 'ADMIN') return 'Admin'
  return 'Member'
})

const adminInitials = computed(() => {
  const w = (auth.user?.username || '').trim().split(/\s+/).filter(Boolean)
  if (!w.length) return 'AD'
  return (w.length === 1 ? w[0].slice(0, 2) : w[0][0] + w[w.length - 1][0]).toUpperCase()
})

function toggleDropdown() {
  showDropdown.value = !showDropdown.value
}

function handleOpenProfile() {
  showDropdown.value = false
  emit('select-tab', 'profile')
}

async function handleLogout() {
  showDropdown.value = false
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>

.admin-topbar {
  background-color: #ffffff;
  border-bottom: 1px solid #eef2f7;
  font-family: 'Quicksand', sans-serif;
  position: sticky;
  top: 0;
  z-index: 50;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.topbar-inner {
  max-width: 1440px;
  margin: 0 auto;
  padding: 0 32px;
  height: 64px;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 20px;
}

/* Logo */
.logo-area {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  user-select: none;
  justify-self: start;
}

.shield-logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2563eb 0%, #3b82f6 100%);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.2);
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: -0.3px;
}

.admin-badge {
  font-size: 11px;
  font-weight: 700;
  background-color: #0f172a;
  color: #ffffff;
  padding: 2px 7px;
  border-radius: 6px;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

/* Tabs */
.nav-tabs {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  height: 64px;
  justify-self: center;
  min-width: 0;
  overflow-x: auto;
  overflow-y: hidden;
  white-space: nowrap;
  scrollbar-width: none;
  -ms-overflow-style: none;
}

.nav-tabs::-webkit-scrollbar {
  display: none;
}

.nav-tab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  height: 64px;
  background: none;
  border: none;
  border-bottom: 2.5px solid transparent;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  font-weight: 600;
  color: #64748b;
  cursor: pointer;
  transition: all 0.15s ease;
  position: relative;
  flex-shrink: 0;
  white-space: nowrap;
}

.nav-tab:hover {
  color: #1e293b;
}

.nav-tab.active {
  color: #2563eb;
  border-bottom-color: #2563eb;
  font-weight: 700;
}

.tab-icon {
  flex-shrink: 0;
}

/* Right Side */
.topbar-right {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  justify-self: end;
  gap: 16px;
}

.icon-action-btn {
  background: none;
  border: none;
  color: #64748b;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background-color 0.15s, color 0.15s;
}

.icon-action-btn:hover {
  background-color: #f1f5f9;
  color: #1e293b;
}

.user-menu-wrapper {
  position: relative;
}

.admin-avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #3b82f6 0%, #2563eb 100%);
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 6px rgba(37, 99, 235, 0.15);
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
  overflow: hidden;
}

.admin-avatar:hover {
  transform: scale(1.05);
}

.admin-avatar--active {
  box-shadow: 0 0 0 2.5px #2563eb, 0 4px 10px rgba(37, 99, 235, 0.3);
}

.admin-avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 10px;
  object-fit: cover;
}

.admin-dropdown {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  width: 230px;
  background-color: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.1), 0 8px 10px -6px rgba(0, 0, 0, 0.1);
  padding: 8px;
  z-index: 100;
  animation: dropdownIn 0.15s ease-out;
}

@keyframes dropdownIn {
  from {
    opacity: 0;
    transform: translateY(-6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.user-info-box {
  padding: 8px 12px 10px 12px;
}

.dropdown-name {
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.dropdown-email {
  font-size: 12px;
  color: #64748b;
  margin-bottom: 6px;
  word-break: break-all;
}

.dropdown-role-badge {
  display: inline-block;
  font-size: 10px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  background-color: #eff6ff;
  color: #2563eb;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.dropdown-divider {
  height: 1px;
  background-color: #f1f5f9;
  margin: 4px 0;
}

.dropdown-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  border-radius: 8px;
  border: none;
  background: transparent;
  color: #334155;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
  text-align: left;
}

.dropdown-item:hover {
  background-color: #f8fafc;
  color: #2563eb;
}

.dropdown-item--danger {
  color: #ef4444;
}

.dropdown-item--danger:hover {
  background-color: #fef2f2;
  color: #dc2626;
}

@media (max-width: 900px) {
  .topbar-inner {
    display: flex;
    justify-content: space-between;
    padding: 0 20px;
    gap: 12px;
  }

  .nav-tabs {
    flex: 1;
    justify-content: flex-start;
  }
}

@media (max-width: 768px) {
  .topbar-inner {
    padding: 0 16px;
    gap: 12px;
  }

  .logo-text,
  .admin-badge {
    display: none;
  }
}
</style>
