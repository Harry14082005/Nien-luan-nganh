<template>
  <div class="user-management-block">
    <!-- Sub-tabs & Create User Button -->
    <div class="subtabs-action-bar">
      <div class="subtabs-group">
        <button
          type="button"
          class="subtab-btn"
          :class="{ active: currentRoleTab === 'ALL' }"
          @click="$emit('update:currentRoleTab', 'ALL')"
        >
          <span>Người dùng</span>
          <span class="subtab-count">{{ regularUsersCount.toLocaleString('vi-VN') }}</span>
        </button>

        <button
          type="button"
          class="subtab-btn"
          :class="{ active: currentRoleTab === 'ADMIN' }"
          @click="$emit('update:currentRoleTab', 'ADMIN')"
        >
          <span>Quản trị viên</span>
          <span class="subtab-count">{{ adminUsersCount.toLocaleString('vi-VN') }}</span>
        </button>
      </div>

      <button type="button" class="btn-add-account" @click="$emit('add-user')">
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
          <line x1="12" y1="5" x2="12" y2="19"/>
          <line x1="5" y1="12" x2="19" y2="12"/>
        </svg>
        <span>Thêm tài khoản</span>
      </button>
    </div>

    <!-- Search & Filter Bar -->
    <div class="search-filter-row">
      <div class="search-input-box">
        <svg class="search-svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="11" cy="11" r="8"/>
          <line x1="21" y1="21" x2="16.65" y2="16.65"/>
        </svg>
        <input
          type="text"
          class="admin-search-input"
          placeholder="Tìm theo tên, email..."
          :value="searchQuery"
          @input="$emit('update:searchQuery', $event.target.value)"
        />
        <button
          v-if="searchQuery"
          type="button"
          class="clear-search-btn"
          @click="$emit('update:searchQuery', '')"
        >
          ✕
        </button>
      </div>

      <button
        v-if="currentRoleTab !== 'ADMIN'"
        type="button"
        class="filter-toggle-btn"
        :class="{ active: showFilters }"
        @click="showFilters = !showFilters"
      >
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <line x1="4" y1="21" x2="4" y2="14"/>
          <line x1="4" y1="10" x2="4" y2="3"/>
          <line x1="12" y1="21" x2="12" y2="12"/>
          <line x1="12" y1="8" x2="12" y2="3"/>
          <line x1="20" y1="21" x2="20" y2="16"/>
          <line x1="20" y1="12" x2="20" y2="3"/>
        </svg>
        <span>Bộ lọc</span>
      </button>
    </div>

    <!-- Filter dropdown panel if open -->
    <div v-if="showFilters && currentRoleTab !== 'ADMIN'" class="filter-panel">
      <div class="filter-group">
        <span class="filter-title">Trạng thái:</span>
        <button
          type="button"
          class="filter-pill"
          :class="{ active: filterStatus === 'ALL' }"
          @click="filterStatus = 'ALL'"
        >
          Tất cả
        </button>
        <button
          type="button"
          class="filter-pill"
          :class="{ active: filterStatus === 'ACTIVE' }"
          @click="filterStatus = 'ACTIVE'"
        >
          Bình thường
        </button>
        <button
          type="button"
          class="filter-pill"
          :class="{ active: filterStatus === 'LOCKED' }"
          @click="filterStatus = 'LOCKED'"
        >
          Đã khóa
        </button>
      </div>
    </div>

    <!-- Users Table Card -->
    <div class="table-card">
      <table class="users-table">
        <colgroup>
          <col class="col-account" />
          <col class="col-status" />
          <col class="col-date" />
          <col class="col-actions" />
        </colgroup>
        <thead>
          <tr>
            <th class="th-account">TÀI KHOẢN</th>
            <th class="th-status">TRẠNG THÁI</th>
            <th class="th-date">NGÀY THAM GIA</th>
            <th class="th-actions">THAO TÁC</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="user in paginatedUsers" :key="user.id">
            <!-- Account -->
            <td class="td-account">
              <div class="user-col">
                <img
                  v-if="user.avatarUrl"
                  :src="getImageUrl(user.avatarUrl)"
                  :alt="user.name"
                  class="user-avatar-img"
                  @error="handleAvatarError($event, user)"
                />
                <div
                  v-else
                  class="user-avatar-sq"
                  :style="{ backgroundColor: getHashedBg(user.name || user.email || 'User') }"
                >
                  {{ user.initials || getInitials(user.name) }}
                </div>
                <div class="user-name-col">
                  <div class="name-text">{{ user.name }}</div>
                  <div class="email-text">{{ getUserIdentifier(user) }}</div>
                </div>
              </div>
            </td>

            <!-- Status -->
            <td class="td-status">
              <span class="status-indicator-table" :class="user.status === 'LOCKED' ? 'st-locked' : 'st-active'">
                <span class="dot"></span>
                {{ user.status === 'LOCKED' ? 'Đã khóa' : 'Bình thường' }}
              </span>
            </td>

            <!-- Joined Date -->
            <td class="td-date">
              <span class="date-text">{{ user.joinedAt }}</span>
            </td>

            <!-- Actions -->
            <td class="td-actions">
              <div class="actions-group">
                <button
                  type="button"
                  class="action-icon-btn"
                  title="Chỉnh sửa tài khoản"
                  @click="$emit('edit-user', user)"
                >
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M12 20h9"/>
                    <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/>
                  </svg>
                </button>

                <button
                  type="button"
                  class="action-icon-btn"
                  title="Khôi phục mật khẩu"
                  @click="$emit('reset-password', user)"
                >
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M21 2l-2 2m-7.61 7.61a5.5 5.5 0 1 1-7.778 7.778 5.5 5.5 0 0 1 7.777-7.777zm0 0L15.5 7.5m0 0l3 3L22 7l-3-3m-3.5 3.5L19 4"/>
                  </svg>
                </button>

                <button
                  type="button"
                  class="action-icon-btn"
                  :title="user.status === 'LOCKED' ? 'Mở khóa tài khoản' : 'Khóa tài khoản'"
                  @click="$emit('toggle-lock', user)"
                >
                  <svg v-if="user.status === 'LOCKED'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#f59e0b" stroke-width="2">
                    <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
                    <path d="M7 11V7a5 5 0 0 1 9.9-1"/>
                  </svg>
                  <svg v-else width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
                    <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
                  </svg>
                </button>

                <button
                  type="button"
                  class="action-icon-btn action-delete"
                  title="Xóa tài khoản"
                  @click="$emit('delete-user', user)"
                >
                  <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polyline points="3 6 5 6 21 6"/>
                    <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>
                  </svg>
                </button>
              </div>
            </td>
          </tr>

          <tr v-if="paginatedUsers.length === 0">
            <td colspan="4" class="empty-table-cell">
              Không tìm thấy người dùng phù hợp.
            </td>
          </tr>
        </tbody>
      </table>

      <!-- Pagination Row -->
      <div class="pagination-bar">
        <div class="page-size-select-wrap">
          <span class="page-size-label">Hiển thị</span>
          <select :value="pageSize" class="page-size-select" @change="pageSize = Number($event.target.value)">
            <option :value="5">5</option>
            <option :value="10">10</option>
            <option :value="20">20</option>
          </select>
          <span class="page-size-label">dòng</span>
        </div>

        <div class="pagination-pages">
          <button
            type="button"
            class="page-nav-btn"
            :disabled="currentPage === 1"
            @click="currentPage--"
          >
            ←
          </button>

          <button
            v-for="p in totalPages"
            :key="p"
            type="button"
            class="page-num-btn"
            :class="{ active: currentPage === p }"
            @click="currentPage = p"
          >
            {{ p }}
          </button>

          <button
            type="button"
            class="page-nav-btn"
            :disabled="currentPage === totalPages || totalPages === 0"
            @click="currentPage++"
          >
            →
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { getImageUrl } from '@/api/user.api'

const props = defineProps({
  users: {
    type: Array,
    default: () => [],
  },
  currentRoleTab: {
    type: String,
    default: 'ALL', // 'ALL' | 'ADMIN'
  },
  searchQuery: {
    type: String,
    default: '',
  },
})

defineEmits(['update:currentRoleTab', 'update:searchQuery', 'add-user', 'edit-user', 'reset-password', 'toggle-lock', 'delete-user'])

const showFilters = ref(false)
const filterStatus = ref('ALL') // 'ALL' | 'ACTIVE' | 'LOCKED'
const currentPage = ref(1)
const pageSize = ref(5)

const regularUsersCount = computed(() => {
  return props.users.filter((u) => u.role !== 'ADMIN' && u.role !== 'SUPER_ADMIN').length
})

const adminUsersCount = computed(() => {
  return props.users.filter((u) => u.role === 'ADMIN' || u.role === 'SUPER_ADMIN').length
})

const filteredUsers = computed(() => {
  let list = props.users

  if (props.currentRoleTab === 'ADMIN') {
    list = list.filter((u) => u.role === 'ADMIN' || u.role === 'SUPER_ADMIN')
  } else if (props.currentRoleTab === 'ALL') {
    list = list.filter((u) => u.role !== 'ADMIN' && u.role !== 'SUPER_ADMIN')
  }

  if (props.currentRoleTab !== 'ADMIN' && filterStatus.value !== 'ALL') {
    list = list.filter((u) => u.status === filterStatus.value)
  }

  if (props.searchQuery) {
    const q = props.searchQuery.toLowerCase().trim()
    list = list.filter(
      (u) =>
        (u.name && u.name.toLowerCase().includes(q)) ||
        (u.email && u.email.toLowerCase().includes(q)) ||
        (u.phoneNumber && u.phoneNumber.includes(q)),
    )
  }

  return list
})

const totalPages = computed(() => Math.max(1, Math.ceil(filteredUsers.value.length / pageSize.value)))

const paginatedUsers = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredUsers.value.slice(start, start + pageSize.value)
})

function getInitials(name = '') {
  const words = name.trim().split(/\s+/).filter(Boolean)
  if (!words.length) return 'U'
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase()
  return (words[0][0] + words[words.length - 1][0]).toUpperCase()
}

// Bảng màu ngẫu nhiên cho Avatar Initial
const COLOR_PALETTE = [
  '#3b82f6', // Xanh dương
  '#6366f1', // Chàm
  '#8b5cf6', // Tím hoa cà
  '#a855f7', // Tím tươi
  '#ec4899', // Hồng
  '#f43f5e', // Hồng đỏ
  '#f59e0b', // Vàng cam
  '#10b981', // Xanh ngọc lục
  '#06b6d4', // Cyan
  '#0284c7', // Sky Blue
  '#0d9488', // Teal
  '#e11d48', // Ruby
]

// Hàm băm tên username thành màu cố định trong bảng màu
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

// Lấy thông tin hiển thị dưới tên: Ưu tiên Email, nếu không có email thì hiện Số điện thoại
function getUserIdentifier(user) {
  if (user?.email && user.email.trim()) {
    return user.email
  }
  if (user?.phoneNumber && user.phoneNumber.trim()) {
    return user.phoneNumber
  }
  return ''
}

function handleAvatarError(e, user) {
  user.avatarUrl = null
}
</script>

<style scoped>

.user-management-block {
  display: flex;
  flex-direction: column;
  gap: 16px;
  font-family: 'Quicksand', sans-serif;
}

/* Sub-tabs & Create button */
.subtabs-action-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.subtabs-group {
  display: flex;
  align-items: center;
  gap: 24px;
  border-bottom: 2px solid transparent;
}

.subtab-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: none;
  border: none;
  padding: 8px 0;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  color: #64748b;
  cursor: pointer;
  position: relative;
  transition: color 0.15s;
}

.subtab-btn:hover {
  color: #1e293b;
}

.subtab-btn.active {
  color: #2563eb;
  font-weight: 700;
}

.subtab-btn.active::after {
  content: '';
  position: absolute;
  bottom: -2px;
  left: 0;
  right: 0;
  height: 2.5px;
  background-color: #2563eb;
  border-radius: 999px;
}

.subtab-count {
  font-size: 12px;
  color: #94a3b8;
}

.subtab-btn.active .subtab-count {
  color: #2563eb;
  font-weight: 700;
}

.btn-add-account {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 18px;
  background-color: #2563eb;
  color: #ffffff;
  border: none;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.15s ease, transform 0.15s ease;
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.2);
}

.btn-add-account:hover {
  background-color: #1d4ed8;
  transform: translateY(-1px);
}

/* Search & Filter Row */
.search-filter-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.search-input-box {
  position: relative;
  flex: 1;
  display: flex;
  align-items: center;
}

.search-svg {
  position: absolute;
  left: 14px;
  color: #94a3b8;
  pointer-events: none;
}

.admin-search-input {
  width: 100%;
  padding: 11px 40px 11px 40px;
  background-color: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  color: #1e293b;
  outline: none;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.admin-search-input:focus {
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.08);
}

.admin-search-input::placeholder {
  color: #94a3b8;
}

.clear-search-btn {
  position: absolute;
  right: 12px;
  background: none;
  border: none;
  color: #94a3b8;
  cursor: pointer;
  font-size: 12px;
}

.filter-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 11px 16px;
  background-color: #ffffff;
  color: #475569;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.filter-toggle-btn:hover,
.filter-toggle-btn.active {
  background-color: #f8fafc;
  border-color: #cbd5e1;
  color: #1e293b;
}

.filter-panel {
  padding: 12px 16px;
  background-color: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 10px;
  display: flex;
  align-items: center;
  gap: 16px;
}

.filter-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-title {
  font-size: 12.5px;
  font-weight: 600;
  color: #64748b;
}

.filter-pill {
  padding: 4px 10px;
  border-radius: 6px;
  background-color: #f1f5f9;
  color: #64748b;
  border: none;
  font-family: 'Quicksand', sans-serif;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.filter-pill.active {
  background-color: #eff6ff;
  color: #2563eb;
  font-weight: 700;
}

/* Table Card */
.table-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
  overflow: hidden;
}

.users-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
}

.col-account {
  width: 42%;
}

.col-status {
  width: 20%;
}

.col-date {
  width: 22%;
}

.col-actions {
  width: 16%;
}

.users-table th {
  padding: 12px 20px;
  font-size: 11px;
  font-weight: 700;
  color: #94a3b8;
  letter-spacing: 0.6px;
  border-bottom: 1px solid #f1f5f9;
  background-color: #fafbfd;
  text-align: left;
}

.users-table td {
  padding: 13px 20px;
  border-bottom: 1px solid #f8fafc;
  vertical-align: middle;
  text-align: left;
}

.th-account, .td-account {
  text-align: left;
}

.th-status, .td-status {
  text-align: left;
}

.th-date, .td-date {
  text-align: left;
}

.th-actions, .td-actions {
  text-align: left;
}

.td-actions .actions-group {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 8px;
}

.users-table tr:last-child td {
  border-bottom: none;
}

.user-col {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-avatar-sq {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  color: #ffffff;
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.user-avatar-img {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  object-fit: cover;
  flex-shrink: 0;
  display: block;
}

.name-text {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
}

.email-text {
  font-size: 11.5px;
  color: #94a3b8;
}

.title-text {
  font-size: 13px;
  color: #64748b;
  font-weight: 500;
}

.role-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 6px;
  display: inline-block;
}

.pill-super {
  background-color: #eff6ff;
  color: #2563eb;
}

.pill-admin {
  background-color: #eff6ff;
  color: #0284c7;
}

.pill-member {
  background-color: #f1f5f9;
  color: #64748b;
}

.status-indicator-table {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 600;
}

.st-active {
  color: #10b981;
}

.st-active .dot {
  width: 6.5px;
  height: 6.5px;
  border-radius: 50%;
  background-color: #10b981;
}

.st-locked {
  color: #f59e0b;
}

.st-locked .dot {
  width: 6.5px;
  height: 6.5px;
  border-radius: 50%;
  background-color: #f59e0b;
}

.date-text {
  font-size: 12.5px;
  color: #64748b;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.date-text--online {
  color: #10b981;
  font-weight: 600;
}

.online-dot-mini {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background-color: #10b981;
  box-shadow: 0 0 0 2px #d1fae5;
  display: inline-block;
  animation: pulseDot 2s infinite;
}

@keyframes pulseDot {
  0%, 100% {
    transform: scale(1);
    opacity: 1;
  }
  50% {
    transform: scale(1.2);
    opacity: 0.8;
  }
}

.actions-group {
  display: flex;
  align-items: center;
  gap: 6px;
}

.action-icon-btn {
  width: 30px;
  height: 30px;
  border-radius: 6px;
  background: none;
  border: none;
  color: #94a3b8;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.15s ease;
}

.action-icon-btn:hover {
  background-color: #f1f5f9;
  color: #1e293b;
}

.action-delete:hover {
  background-color: #fee2e2;
  color: #ef4444;
}

.empty-table-cell {
  text-align: center;
  padding: 36px;
  color: #94a3b8;
  font-size: 13.5px;
}

/* Pagination Bar */
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 20px;
  background-color: #ffffff;
  border-top: 1px solid #f1f5f9;
}

.page-size-select-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
}

.page-size-label {
  font-size: 12.5px;
  color: #94a3b8;
  font-weight: 500;
}

.page-size-select {
  padding: 4px 8px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  outline: none;
}

.pagination-pages {
  display: flex;
  align-items: center;
  gap: 4px;
}

.page-nav-btn {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: none;
  border: 1px solid #e2e8f0;
  color: #64748b;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  transition: all 0.15s;
}

.page-nav-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.page-num-btn {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: none;
  border: none;
  color: #64748b;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
}

.page-num-btn:hover {
  background-color: #f1f5f9;
  color: #1e293b;
}

.page-num-btn.active {
  background-color: #2563eb;
  color: #ffffff;
  font-weight: 700;
}
</style>
