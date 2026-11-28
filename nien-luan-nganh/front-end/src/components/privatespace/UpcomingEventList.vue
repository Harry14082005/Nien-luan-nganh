<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getAllMyReminders } from '@/api/reminder.api'
import { resolveFileUrl } from '@/api/storage.api'

const router = useRouter()
const reminders = ref([])
const isLoading = ref(true)
const error = ref(null)
const avatarErrorMap = ref({})
const currentFilter = ref('ALL') // 'ALL' | 'UPCOMING' | 'HAPPENING' | 'ENDED'

onMounted(async () => {
  try {
    // includePast: true để lấy cả lịch hẹn đã qua phục vụ bộ lọc "Đã kết thúc" và "Tất cả"
    reminders.value = await getAllMyReminders({ includePast: true })
  } catch (e) {
    error.value = 'Không thể tải lịch hẹn. Vui lòng thử lại.'
    console.error('UpcomingEventList load error:', e)
  } finally {
    isLoading.value = false
  }
})

/**
 * Phân loại trạng thái sự kiện:
 * - UPCOMING: Chưa tới giờ bắt đầu (now < startAt)
 * - HAPPENING: Đang trong khoảng diễn ra (startAt <= now <= endAt)
 * - ENDED: Đã quá giờ kết thúc hoặc status là DONE / CANCELLED
 */
function getEventState(rem) {
  if (!rem) return 'ENDED'
  const rawStatus = rem.reminderStatus || rem.status
  if (rawStatus === 'DONE' || rawStatus === 'CANCELLED') return 'ENDED'

  const now = Date.now()
  const start = new Date(rem.startAt).getTime()
  // Nếu không có endAt, mặc định quy ước sự kiện kéo dài 1 tiếng
  const end = rem.endAt ? new Date(rem.endAt).getTime() : (start + 60 * 60 * 1000)

  if (!isNaN(start) && now < start) {
    return 'UPCOMING'
  }
  if (!isNaN(start) && !isNaN(end) && now >= start && now <= end) {
    return 'HAPPENING'
  }
  return 'ENDED'
}

const filteredReminders = computed(() => {
  // 1. Đặt độ ưu tiên hiển thị (số càng nhỏ sẽ hiện càng ở trên đầu)
  const priorityMap = {
    UPCOMING: 1,  // Sắp diễn ra
    HAPPENING: 2, // Đang diễn ra
    ENDED: 3,     // Đã kết thúc
  }

  // 2. Lấy danh sách theo bộ lọc
  const list = currentFilter.value === 'ALL'
    ? [...reminders.value]
    : reminders.value.filter((r) => getEventState(r) === currentFilter.value)

  // 3. Sắp xếp danh sách
  return list.sort((a, b) => {
    const stateA = getEventState(a)
    const stateB = getEventState(b)

    // So sánh thứ tự trạng thái trước
    if (priorityMap[stateA] !== priorityMap[stateB]) {
      return priorityMap[stateA] - priorityMap[stateB]
    }

    // Nếu cùng nhóm "Đã kết thúc": sự kiện mới kết thúc gần đây nhất sẽ xếp lên trước
    if (stateA === 'ENDED') {
      return new Date(b.startAt) - new Date(a.startAt)
    }

    // Nếu cùng nhóm "Sắp diễn ra" hoặc "Đang diễn ra": sự kiện sắp tới gần nhất xếp lên trước
    return new Date(a.startAt) - new Date(b.startAt)
  })
})

const countAll = computed(() => reminders.value.length)
const countUpcoming = computed(() => reminders.value.filter((r) => getEventState(r) === 'UPCOMING').length)
const countHappening = computed(() => reminders.value.filter((r) => getEventState(r) === 'HAPPENING').length)
const countEnded = computed(() => reminders.value.filter((r) => getEventState(r) === 'ENDED').length)

function formatDateTime(isoString) {
  if (!isoString) return ''
  try {
    const d = new Date(isoString)
    const days = ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']
    const dow = days[d.getDay()]
    const hh = String(d.getHours()).padStart(2, '0')
    const mm = String(d.getMinutes()).padStart(2, '0')
    const dd = String(d.getDate()).padStart(2, '0')
    const mo = String(d.getMonth() + 1).padStart(2, '0')
    const yyyy = d.getFullYear()
    return `${dow}, ${dd}/${mo}/${yyyy} · ${hh}:${mm}`
  } catch {
    return ''
  }
}

function formatTimeRange(startIso, endIso) {
  if (!startIso) return '—'
  const dStart = new Date(startIso)
  const days = ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']
  const dow = days[dStart.getDay()]
  const hhStart = String(dStart.getHours()).padStart(2, '0')
  const mmStart = String(dStart.getMinutes()).padStart(2, '0')
  const dd = String(dStart.getDate()).padStart(2, '0')
  const mo = String(dStart.getMonth() + 1).padStart(2, '0')
  const yyyy = dStart.getFullYear()

  if (!endIso) {
    return `${dow}, ${dd}/${mo}/${yyyy} · ${hhStart}:${mmStart}`
  }

  const dEnd = new Date(endIso)
  const hhEnd = String(dEnd.getHours()).padStart(2, '0')
  const mmEnd = String(dEnd.getMinutes()).padStart(2, '0')

  // Nếu cùng ngày thì chỉ hiển thị giờ kết thúc
  const isSameDay =
    dStart.getFullYear() === dEnd.getFullYear() &&
    dStart.getMonth() === dEnd.getMonth() &&
    dStart.getDate() === dEnd.getDate()

  if (isSameDay) {
    return `${dow}, ${dd}/${mo}/${yyyy} · ${hhStart}:${mmStart} - ${hhEnd}:${mmEnd}`
  }

  const ddEnd = String(dEnd.getDate()).padStart(2, '0')
  const moEnd = String(dEnd.getMonth() + 1).padStart(2, '0')
  return `${dow}, ${dd}/${mo} ${hhStart}:${mmStart} → ${ddEnd}/${moEnd} ${hhEnd}:${mmEnd}`
}

function getReminderTypeLabel(type) {
  if (type === 'GROUP') return 'Nhóm'
  if (type === 'PERSONAL') return 'Cá nhân'
  return type ?? 'Nhóm'
}

function getInitials(name = '') {
  const words = name.trim().split(/\s+/).filter(Boolean)
  if (words.length >= 2) return (words[0][0] + words[words.length - 1][0]).toUpperCase()
  return name.slice(0, 2).toUpperCase()
}

const bgPalette = ['#e0f2fe', '#fef9c3', '#dcfce7', '#ffe8d6', '#f5f3ff']
const colorPalette = ['#0284c7', '#ca8a04', '#16a34a', '#d97736', '#7c3aed']
function avatarBg(idx) { return bgPalette[idx % bgPalette.length] }
function avatarColor(idx) { return colorPalette[idx % colorPalette.length] }

function goToChatWithReminder(item) {
  if (!item?.roomId) return
  router.push({
    path: '/chat',
    query: {
      roomId: item.roomId,
      messageId: item.messageId || undefined,
      reminderId: item.reminderId || undefined,
    },
  })
}
</script>

<template>
  <div class="event-list-container">
    <!-- Header -->
    <div class="list-header">
      <div class="header-left">
        <div class="header-icon">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="3" y="4" width="18" height="18" rx="2" ry="2"/>
            <line x1="16" y1="2" x2="16" y2="6"/>
            <line x1="8" y1="2" x2="8" y2="6"/>
            <line x1="3" y1="10" x2="21" y2="10"/>
          </svg>
        </div>
        <div>
          <h2 class="list-title">Lịch hẹn trong các nhóm</h2>
          <p class="list-subtitle">Tổng hợp tất cả các lịch hẹn và nhắc nhở từ các nhóm chat của bạn</p>
        </div>
      </div>

      <!-- Filters & Count -->
      <div class="header-actions">
        <div class="filter-pills">
          <button
            type="button"
            class="filter-pill"
            :class="{ active: currentFilter === 'ALL' }"
            @click="currentFilter = 'ALL'"
          >
            Tất cả ({{ countAll }})
          </button>
          <button
            type="button"
            class="filter-pill"
            :class="{ active: currentFilter === 'UPCOMING' }"
            @click="currentFilter = 'UPCOMING'"
          >
            Sắp diễn ra ({{ countUpcoming }})
          </button>
          <button
            type="button"
            class="filter-pill"
            :class="{ active: currentFilter === 'HAPPENING' }"
            @click="currentFilter = 'HAPPENING'"
          >
            Đang diễn ra ({{ countHappening }})
          </button>
          <button
            type="button"
            class="filter-pill"
            :class="{ active: currentFilter === 'ENDED' }"
            @click="currentFilter = 'ENDED'"
          >
            Đã kết thúc ({{ countEnded }})
          </button>
        </div>
      </div>
    </div>

    <!-- Loading -->
    <div v-if="isLoading" class="state-box">
      <div class="spinner"></div>
      <p>Đang tải danh sách lịch hẹn...</p>
    </div>

    <!-- Error -->
    <div v-else-if="error" class="state-box error-box">
      <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#ef4444" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">
        <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
      </svg>
      <p>{{ error }}</p>
    </div>

    <!-- Empty -->
    <div v-else-if="filteredReminders.length === 0" class="state-box">
      <svg width="56" height="56" viewBox="0 0 24 24" fill="none" stroke="#94a3b8" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round">
        <rect x="3" y="4" width="18" height="18" rx="2" ry="2"/>
        <line x1="16" y1="2" x2="16" y2="6"/>
        <line x1="8" y1="2" x2="8" y2="6"/>
        <line x1="3" y1="10" x2="21" y2="10"/>
        <line x1="8" y1="15" x2="16" y2="15"/>
      </svg>
      <p class="empty-title">Không tìm thấy lịch hẹn nào</p>
      <p class="empty-hint">Các lịch hẹn được tạo trong nhóm sẽ xuất hiện ở đây.</p>
    </div>

    <!-- Reminders Grid (1 hàng 2 card) -->
    <div v-else class="reminders-grid">
      <div
        v-for="(item, idx) in filteredReminders"
        :key="item.reminderId ?? idx"
        class="reminder-card"
        title="Nhấn để nhảy tới tin nhắn thông báo nhắc hẹn trong phòng chat"
        @click="goToChatWithReminder(item)"
      >
        <!-- Card Header -->
        <div class="card-header">
          <!-- Badge trạng thái: ĐANG DIỄN RA (Xanh lá + Live pulse) | SẮP DIỄN RA (#2D74A8) | ĐÃ KẾT THÚC (Xám) -->
          <div
            class="badge-tag"
            :class="{
              'is-happening': getEventState(item) === 'HAPPENING',
              'is-upcoming': getEventState(item) === 'UPCOMING',
              'is-ended': getEventState(item) === 'ENDED',
            }"
          >
            <span v-if="getEventState(item) === 'HAPPENING'" class="pulse-dot"></span>
            <svg
              v-else-if="getEventState(item) === 'UPCOMING'"
              width="13"
              height="13"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <circle cx="12" cy="12" r="10"/>
              <polyline points="12 6 12 12 16 14"/>
            </svg>
            <svg
              v-else
              width="13"
              height="13"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <polyline points="20 6 9 17 4 12"/>
            </svg>

            <span>
              {{
                getEventState(item) === 'HAPPENING'
                  ? 'ĐANG DIỄN RA'
                  : getEventState(item) === 'UPCOMING'
                  ? 'SẮP DIỄN RA'
                  : 'ĐÃ KẾT THÚC'
              }}
            </span>
          </div>

          <!-- Group Tag -->
          <div class="group-tag">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
              <circle cx="9" cy="7" r="4" />
              <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
              <path d="M16 3.13a4 4 0 0 1 0 7.75" />
            </svg>
            <span>{{ item.roomName || 'Nhóm' }}</span>
          </div>
        </div>

        <!-- Card Body -->
        <div class="card-body">
          <h3 class="reminder-title">{{ item.title || '(Không có tiêu đề)' }}</h3>
          <p class="reminder-meta">
            Loại: <strong>{{ getReminderTypeLabel(item.reminderType) }}</strong> · {{ formatDateTime(item.createdAt) || 'Nhắc hẹn nhóm' }}
          </p>

          <!-- Time Box -->
          <div class="time-box">
            <div class="time-icon-wrap">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <rect x="3" y="4" width="18" height="18" rx="2" ry="2"/>
                <line x1="16" y1="2" x2="16" y2="6"/>
                <line x1="8" y1="2" x2="8" y2="6"/>
                <line x1="3" y1="10" x2="21" y2="10"/>
              </svg>
            </div>
            <div class="time-text-wrap">
              <span class="time-main">{{ formatTimeRange(item.startAt, item.endAt) }}</span>
            </div>
          </div>

          <!-- Description if exists -->
          <p v-if="item.description" class="reminder-desc">
            {{ item.description }}
          </p>
        </div>

        <div class="card-divider"></div>

        <!-- Footer -->
        <div class="card-footer">
          <!-- Participant avatars or count -->
          <div class="participants-col">
            <div v-if="item.participants && item.participants.length" class="avatar-stack">
              <div
                v-for="(p, pi) in item.participants.slice(0, 4)"
                :key="p.userId ?? pi"
                class="stacked-avatar"
                :style="{ backgroundColor: avatarBg(pi), color: avatarColor(pi), zIndex: 10 - pi }"
                :title="p.username ?? ''"
              >
                <img
                  v-if="p.avatarUrl && !avatarErrorMap[p.userId || pi]"
                  :src="resolveFileUrl(p.avatarUrl)"
                  class="avatar-img"
                  alt=""
                  @error="avatarErrorMap[p.userId || pi] = true"
                />
                <span v-else>{{ getInitials(p.username ?? '') }}</span>
              </div>
              <div v-if="item.participants.length > 4" class="stacked-avatar more-avatar">
                +{{ item.participants.length - 4 }}
              </div>
            </div>
            <span v-else class="no-participants-text">
              Lịch hẹn cho nhóm
            </span>
          </div>

          <!-- Action Link -->
          <div class="action-link">
            <span>Xem lịch hẹn</span>
            <svg
              class="arrow-icon"
              width="14"
              height="14"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2.5"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <line x1="5" y1="12" x2="19" y2="12" />
              <polyline points="12 5 19 12 12 19" />
            </svg>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@300..700&display=swap');

.event-list-container {
  font-family: 'Quicksand', sans-serif;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* Header */
.list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.header-icon {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: #eef5fa;
  color: #2D74A8;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.list-title {
  font-size: 20px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 2px 0;
}

.list-subtitle {
  font-size: 13px;
  color: #64748b;
  margin: 0;
}

/* Filter pills */
.filter-pills {
  display: flex;
  align-items: center;
  background: #ffffff;
  padding: 4px;
  border-radius: 12px;
  border: 1px solid #eef2f7;
  gap: 4px;
  flex-wrap: wrap;
}

.filter-pill {
  border: none;
  background: none;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
  padding: 6px 14px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.filter-pill:hover {
  color: #2D74A8;
  background: #eef5fa;
}

.filter-pill.active {
  background: #2D74A8;
  color: #ffffff;
}

/* State boxes */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 56px 24px;
  color: #94a3b8;
  font-size: 14px;
  text-align: center;
  background: #ffffff;
  border-radius: 20px;
  border: 1px solid #eef2f7;
}

.error-box { color: #ef4444; }

.empty-title {
  font-size: 15px;
  font-weight: 600;
  color: #64748b;
  margin: 0;
}

.empty-hint {
  font-size: 13px;
  color: #94a3b8;
  margin: 0;
}

/* Spinner */
.spinner {
  width: 36px;
  height: 36px;
  border: 3px solid #e2e8f0;
  border-top-color: #2D74A8;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}

@keyframes spin { to { transform: rotate(360deg); } }

/* Grid: 1 hàng 2 card */
.reminders-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;
}

@media (max-width: 860px) {
  .reminders-grid {
    grid-template-columns: 1fr;
  }
}

/* Card */
.reminder-card {
  background: #ffffff;
  border-radius: 18px;
  padding: 22px;
  border: 1px solid #eef2f7;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.03);
  transition: all 0.2s ease;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.reminder-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(45, 116, 168, 0.12);
  border-color: #b3d1e6;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.badge-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 8px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.4px;
}

.badge-tag.is-upcoming {
  background: #eef5fa;
  color: #2D74A8;
}

.badge-tag.is-happening {
  background: #ecfdf5;
  color: #059669;
}

.badge-tag.is-ended {
  background: #f1f5f9;
  color: #64748b;
}

/* Pulse animation cho sự kiện đang diễn ra */
.pulse-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background-color: #10b981;
  display: inline-block;
  box-shadow: 0 0 0 0 rgba(16, 185, 129, 0.7);
  animation: pulse 1.5s infinite;
}

@keyframes pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(16, 185, 129, 0.7);
  }
  70% {
    box-shadow: 0 0 0 6px rgba(16, 185, 129, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(16, 185, 129, 0);
  }
}

.group-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  background: #f8fafc;
  padding: 4px 10px;
  border-radius: 8px;
  border: 1px solid #f1f5f9;
}

/* Card Body */
.card-body {
  display: flex;
  flex-direction: column;
}

.reminder-title {
  font-size: 17px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 4px 0;
  line-height: 1.35;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.reminder-meta {
  font-size: 12.5px;
  color: #94a3b8;
  margin: 0 0 14px 0;
}

.reminder-meta strong {
  color: #64748b;
}

/* Time Box */
.time-box {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 12px;
  padding: 10px 14px;
  margin-bottom: 12px;
  transition: border-color 0.15s ease;
}

.reminder-card:hover .time-box {
  border-color: #d1e3f0;
  background: #f5f9fc;
}

.time-icon-wrap {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: #ffffff;
  color: #2D74A8;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
  flex-shrink: 0;
}

.time-text-wrap {
  display: flex;
  flex-direction: column;
}

.time-main {
  font-size: 13.5px;
  font-weight: 700;
  color: #334155;
}

.reminder-desc {
  font-size: 13px;
  color: #64748b;
  line-height: 1.5;
  margin: 0 0 4px 0;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card-divider {
  height: 1px;
  background: #f1f5f9;
  margin: 16px 0 14px 0;
}

/* Card Footer */
.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.participants-col {
  display: flex;
  align-items: center;
}

.no-participants-text {
  font-size: 12px;
  color: #94a3b8;
  font-weight: 500;
}

/* Avatar stack */
.avatar-stack {
  display: flex;
  align-items: center;
}

.stacked-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  border: 2px solid #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 9.5px;
  font-weight: 700;
  margin-left: -7px;
  overflow: hidden;
  flex-shrink: 0;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
}

.stacked-avatar:first-child { margin-left: 0; }

.more-avatar {
  background: #e2e8f0;
  color: #475569;
  font-size: 10px;
}

.avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
  display: block;
}

.action-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13px;
  font-weight: 700;
  color: #2D74A8;
}

.arrow-icon {
  transition: transform 0.2s ease;
}

.reminder-card:hover .arrow-icon {
  transform: translateX(4px);
}
</style>