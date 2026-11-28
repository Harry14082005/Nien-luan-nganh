<template>
  <div class="recent-users-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-recent">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2">
            <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
            <circle cx="9" cy="7" r="4"/>
            <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
            <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Tài khoản mới nhất</h3>
          <p class="card-sub">{{ subtitle }}</p>
        </div>
      </div>

      <button type="button" class="view-all-btn" @click="$emit('view-all')">
        <span>Xem tất cả</span>
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
          <line x1="5" y1="12" x2="19" y2="12"/>
          <polyline points="12 5 19 12 12 19"/>
        </svg>
      </button>
    </div>

    <!-- Danh sách người dùng -->
    <div class="user-list">
      <div
        v-for="(user, index) in displayUsers"
        :key="user.id ?? index"
        class="user-item-row"
      >
        <!-- Avatar -->
        <img
          v-if="user.avatarUrl"
          :src="getImageUrl(user.avatarUrl)"
          :alt="user.name"
          class="user-avatar-img"
          @error="user.avatarUrl = null"
        />
        <div
          v-else
          class="user-avatar"
          :style="{ backgroundColor: getHashedBg(user.name || user.email || 'User') }"
        >
          {{ user.initials || getInitials(user.name) }}
        </div>

        <!-- Name + Email / Phone -->
        <div class="user-meta">
          <div class="user-name">{{ user.name }}</div>
          <div class="user-email">{{ getUserIdentifier(user) }}</div>
        </div>

        <!-- Role Badge (Không hiển thị vai trò Member) -->
        <span
          v-if="user.role === 'SUPER_ADMIN' || user.role === 'ADMIN'"
          class="role-badge"
          :class="getRoleClass(user.role)"
        >
          {{ formatRole(user.role) }}
        </span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { getImageUrl } from '@/api/user.api'

const props = defineProps({
  users: {
    type: Array,
    default: () => [],
  },
  subtitle: {
    type: String,
    default: 'Tài khoản vừa tham gia BlueSpace',
  },
})

defineEmits(['view-all'])

const displayUsers = computed(() => props.users.slice(0, 5))

function getInitials(name = '') {
  const words = name.trim().split(/\s+/).filter(Boolean)
  if (!words.length) return 'U'
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase()
  return (words[0][0] + words[words.length - 1][0]).toUpperCase()
}

const COLOR_PALETTE = [
  '#3b82f6',
  '#6366f1',
  '#8b5cf6',
  '#a855f7',
  '#ec4899',
  '#f43f5e',
  '#f59e0b',
  '#10b981',
  '#06b6d4',
  '#0284c7',
  '#0d9488',
  '#e11d48',
]

function getHashedBg(str = '') {
  if (!str) return COLOR_PALETTE[0]
  let hash = 0
  for (let i = 0; i < str.length; i++) {
    hash = str.charCodeAt(i) + ((hash << 5) - hash)
    hash |= 0
  }
  const index = Math.abs(hash) % COLOR_PALETTE.length
  return COLOR_PALETTE[index]
}

function getUserIdentifier(user) {
  if (user?.email && user.email.trim()) {
    return user.email
  }
  if (user?.phoneNumber && user.phoneNumber.trim()) {
    return user.phoneNumber
  }
  return ''
}

function formatRole(role = '') {
  if (role === 'SUPER_ADMIN' || role === 'super_admin') return 'Super Admin'
  if (role === 'ADMIN' || role === 'admin') return 'Admin'
  return 'Member'
}

function getRoleClass(role = '') {
  if (role === 'SUPER_ADMIN' || role === 'super_admin') return 'role--super'
  if (role === 'ADMIN' || role === 'admin') return 'role--admin'
  return 'role--member'
}
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.recent-users-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-recent {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #eff6ff;
  display: flex;
  align-items: center;
  justify-content: center;
}

.card-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 2px 0;
}

.card-sub {
  font-size: 12px;
  color: #94a3b8;
  margin: 0;
}

.view-all-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: none;
  border: none;
  color: #2563eb;
  font-family: 'Quicksand', sans-serif;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: color 0.15s;
}

.view-all-btn:hover {
  color: #1d4ed8;
}

.user-list {
  display: flex;
  flex-direction: column;
}

.user-item-row {
  display: flex;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid #f1f5f9;
  gap: 12px;
}

.user-item-row:last-child {
  border-bottom: none;
  padding-bottom: 2px;
}

.user-avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  color: #ffffff;
  font-size: 12.5px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.user-avatar-img {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  object-fit: cover;
  flex-shrink: 0;
  display: block;
}

.user-meta {
  flex: 1;
  min-width: 0;
}

.user-name {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-email {
  font-size: 11.5px;
  color: #94a3b8;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.role-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 6px;
  white-space: nowrap;
}

.role--super {
  background-color: #eff6ff;
  color: #2563eb;
}

.role--admin {
  background-color: #eff6ff;
  color: #0284c7;
}

.role--member {
  background-color: #f1f5f9;
  color: #64748b;
}

.status-indicator {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  min-width: 82px;
  justify-content: flex-end;
}

.status--active {
  color: #10b981;
}

.status--active .status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background-color: #10b981;
}

.status--locked {
  color: #f59e0b;
}

.status--locked .status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background-color: #f59e0b;
}
</style>
