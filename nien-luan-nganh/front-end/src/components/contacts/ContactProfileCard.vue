<script setup>
import { computed } from 'vue'
import IconMessageSquare from '@/components/icons/IconMessageSquare.vue'
import ContactMenu from './ContactMenu.vue'

const props = defineProps({
  contact: {
    type: Object,
    required: true,
  },
  // [RESPONSIVE] Ẩn nút 3 chấm nội bộ & dịch status-pill sang trái khi dùng trong popup đã có sẵn nút 3 chấm + nút đóng
  showBannerMenu: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['message', 'add-friend', 'cancel-friend-request', 'unblock', 'block', 'remove'])

const palette = [
  { bg: '#FFE9DC', color: '#D2693B' },
  { bg: '#DDF5EA', color: '#2E9A6B' },
  { bg: '#FFF3D6', color: '#B8860B' },
  { bg: '#E3EDFF', color: '#3B6FD2' },
  { bg: '#ECE9FF', color: '#6B5BD2' },
  { bg: '#DCE7FE', color: '#2563EB' },
]

const avatarStyle = computed(() => {
  if (props.contact?.bgColor && props.contact?.color) {
    return {
      backgroundColor: props.contact.bgColor,
      color: props.contact.color,
    }
  }
  let hash = 0
  for (const ch of props.contact?.name || '') hash = (hash * 31 + ch.charCodeAt(0)) >>> 0
  const c = palette[hash % palette.length]
  return { backgroundColor: c.bg, color: c.color }
})

const avatarText = computed(() => {
  if (props.contact?.initials) return props.contact.initials.slice(0, 2).toUpperCase()
  const words = (props.contact?.name || '').trim().split(/\s+/).filter(Boolean)
  if (!words.length) return '?'
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase()
  return (words[0][0] + words[words.length - 1][0]).toUpperCase()
})

const isOnline = computed(() => !!props.contact?.online)

const statusLabel = computed(() => {
  if (props.contact?.statusText) return props.contact.statusText
  return isOnline.value ? 'Đang hoạt động' : 'Ngoại tuyến'
})

function onSendMessage() {
  emit('message', props.contact)
}

function onAddFriend() {
  emit('add-friend', props.contact)
}

function onCancelFriendRequest() {
  emit('cancel-friend-request', props.contact)
}

function onUnblock() {
  emit('unblock', props.contact)
}

function onBlock() {
  emit('block', props.contact)
}
</script>

<template>
  <div class="profile-card">
    <!-- Header Banner with decorative curves -->
    <div class="banner">
      <svg
        class="banner-pattern"
        viewBox="0 0 600 160"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        preserveAspectRatio="none"
      >
        <circle cx="500" cy="80" r="140" stroke="rgba(255, 255, 255, 0.12)" stroke-width="1.5" />
        <circle cx="500" cy="80" r="90" stroke="rgba(255, 255, 255, 0.1)" stroke-width="1.5" />
        <circle cx="500" cy="80" r="40" stroke="rgba(255, 255, 255, 0.08)" stroke-width="1.5" />
      </svg>

      <!-- [RESPONSIVE] Đem status-pill và nút 3 chấm lên góc trên bên phải banner, đồng bộ chiều cao -->
      <div class="banner-top-actions" :class="{ 'banner-top-actions--offset': !showBannerMenu }">
        <div class="status-pill" :class="{ 'is-online': isOnline }">
          <span class="pill-dot"></span>
          <span class="pill-text">{{ statusLabel }}</span>
        </div>
        <div v-if="showBannerMenu && !contact.isMe && !contact.isBlocked" class="banner-menu-btn">
          <ContactMenu @block="onBlock" @remove="emit('remove', contact)" />
        </div>
      </div>
    </div>

    <!-- Main Card Body -->
    <div class="card-content">
      <!-- Avatar Section S -->
      <div class="avatar-container">
        <div class="avatar-wrapper">
          <img
            v-if="contact.avatar"
            :src="contact.avatar"
            :alt="contact.name"
            class="avatar-image"
          />
          <div v-else class="avatar-text" :style="avatarStyle">
            {{ avatarText }}
          </div>
          <span v-if="isOnline" class="online-dot"></span>
        </div>
      </div>

      <!-- User Info & Status -->
      <div class="info-container">
        <div class="name-status-row">
          <div class="name-column">
            <h2 class="user-name">{{ contact.name }}</h2>
            <p class="user-role">{{ contact.role || 'Thành viên' }}</p>
          </div>
        </div>

        <!-- Bio Quote -->
        <p class="user-bio">
          {{ contact.bio || '' }}
        </p>

        <!-- Divider line -->
        <div class="card-divider"></div>

        <!-- Actions Row -->
        <div class="actions-row">
          <!-- Nếu người dùng đã bị chặn -->
          <template v-if="contact.isBlocked">
            <div class="blocked-badge">
              <font-awesome-icon icon="ban" class="btn-icon" />
              <span>Đã chặn người dùng</span>
            </div>
            <button
              type="button"
              class="btn-unblock"
              title="Bỏ chặn người dùng này"
              @click="onUnblock"
            >
              <font-awesome-icon icon="unlock" class="btn-icon" />
              <span>Bỏ chặn</span>
            </button>
          </template>

          <template v-else>
            <button class="btn-message" @click="onSendMessage">
              <IconMessageSquare class="btn-icon" :size="18" />
              <span>Nhắn tin</span>
            </button>

            <!-- Nút Kết bạn nếu chưa là bạn bè và chưa gửi lời mời -->
            <button
              v-if="!contact.isMe && !contact.isFriend && !contact.isPending"
              class="btn-add-friend"
              @click="onAddFriend"
            >
              <font-awesome-icon icon="user-plus" class="btn-icon" />
              <span>Kết bạn</span>
            </button>

            <!-- Nút Thu hồi lời mời nếu đã gửi lời mời kết bạn -->
            <button
              v-else-if="!contact.isMe && !contact.isFriend && contact.isPending"
              class="btn-revoke-friend"
              title="Bấm để thu hồi lời mời kết bạn đã gửi"
              @click="onCancelFriendRequest"
            >
              <font-awesome-icon icon="user-xmark" class="btn-icon" />
              <span>Thu hồi lời mời</span>
            </button>

            <!-- Huy hiệu Bạn bè -->
            <div v-else-if="!contact.isMe && contact.isFriend" class="friend-badge">
              <font-awesome-icon icon="check" class="check-icon" />
              <span>Bạn bè</span>
            </div>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>

.profile-card {
  font-family: 'Quicksand', sans-serif;
  background-color: #ffffff;
  border-radius: 20px;
  overflow: hidden;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.03);
  border: 1px solid #eef2f7;
  width: 100%;
  max-width: 800px;
}

/* Banner */
.banner {
  position: relative;
  height: 140px;
  background: linear-gradient(135deg, #3275ea 0%, #4686f5 60%, #68a0ff 100%);
  overflow: visible;
}

/* [RESPONSIVE] Nhóm status-pill + nút 3 chấm góc trên bên phải banner đồng bộ chiều cao 32px */
.banner-top-actions {
  position: absolute;
  top: 14px;
  right: 14px;
  z-index: 10;
  display: flex;
  align-items: center;
  gap: 8px;
}

.banner-top-actions--offset {
  right: 98px;
}

.banner-top-actions .status-pill {
  height: 32px;
  padding: 0 12px;
  box-sizing: border-box;
  background-color: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(4px);
}

.banner-menu-btn {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  background-color: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(4px);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #334155;
}

.banner-pattern {
  position: absolute;
  top: 0;
  right: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

/* Card Content */
.card-content {
  padding: 0 32px 32px 32px;
}

.avatar-container {
  display: flex;
  align-items: flex-end;
  margin-top: -42px;
  margin-bottom: 16px;
}

.avatar-wrapper {
  position: relative;
  width: 84px;
  height: 84px;
  border-radius: 18px;
  background-color: #ffffff;
  padding: 4px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.06);
}

.avatar-image {
  width: 100%;
  height: 100%;
  border-radius: 14px;
  object-fit: cover;
}

.avatar-text {
  width: 100%;
  height: 100%;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.5px;
}

.online-dot {
  position: absolute;
  right: -2px;
  bottom: -2px;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background-color: #22c55e;
  box-shadow: 0 0 0 2px rgba(34, 197, 94, 0.25);
  border: 1px solid #fff;
}


/* Info container */
.info-container {
  display: flex;
  flex-direction: column;
}

.name-status-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.name-column {
  display: flex;
  flex-direction: column;
}

.user-name {
  font-size: 22px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 4px 0;
}

.user-role {
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  margin: 0;
}

/* Status Pill */
.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  background-color: #f1f5f9;
  border-radius: 20px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  white-space: nowrap;
}

.status-pill.is-online {
  background-color: #ecfdf5;
  color: #16a34a;
  font-weight: 600;
}

.pill-dot {
  width: 7px;
  height: 7px;
  background-color: #94a3b8;
  border-radius: 50%;
}

.status-pill.is-online .pill-dot {
  background-color: #10b981;
}

/* Bio */
.user-bio {
  font-size: 14px;
  font-weight: 500;
  line-height: 1.6;
  color: #475569;
  margin: 18px 0 0 0;
}

/* Divider */
.card-divider {
  height: 1px;
  background-color: #f1f5f9;
  margin: 24px 0 20px 0;
}

/* Actions Row */
.actions-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.btn-message {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background-color: #2f5fd0;
  color: #ffffff;
  border: none;
  border-radius: 12px;
  padding: 10px 22px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
  box-shadow: 0 4px 14px rgba(47, 95, 208, 0.25);
}

.btn-message:hover {
  background-color: #254eb2;
  transform: translateY(-1px);
  box-shadow: 0 6px 18px rgba(47, 95, 208, 0.35);
}

.btn-message:active {
  transform: translateY(0);
}

.btn-add-friend {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background-color: #eff6ff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
  border-radius: 12px;
  padding: 10px 20px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-add-friend:hover:not(:disabled) {
  background-color: #dbeafe;
  border-color: #93c5fd;
  color: #1d4ed8;
  transform: translateY(-1px);
}

.btn-add-friend:disabled {
  background-color: #f1f5f9;
  color: #94a3b8;
  border-color: #e2e8f0;
  cursor: default;
}

.btn-revoke-friend {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background-color: #fef2f2;
  color: #dc2626;
  border: 1px solid #fecaca;
  border-radius: 12px;
  padding: 10px 20px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-revoke-friend:hover {
  background-color: #fee2e2;
  border-color: #fca5a5;
  color: #b91c1c;
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(220, 38, 38, 0.15);
}

.btn-revoke-friend:active {
  transform: translateY(0);
}

.friend-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background-color: #f0fdf4;
  color: #16a34a;
  border: 1px solid #bbf7d0;
  border-radius: 12px;
  padding: 8px 16px;
  font-size: 13.5px;
  font-weight: 600;
}

.blocked-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background-color: #fef2f2;
  color: #dc2626;
  border: 1px solid #fecaca;
  border-radius: 12px;
  padding: 10px 16px;
  font-size: 13.5px;
  font-weight: 600;
}

.btn-unblock {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background-color: #eff6ff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
  border-radius: 12px;
  padding: 10px 20px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-unblock:hover {
  background-color: #dbeafe;
  border-color: #93c5fd;
  color: #1d4ed8;
  transform: translateY(-1px);
}

.btn-unblock:active {
  transform: translateY(0);
}

.btn-block-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background-color: #ffffff;
  color: #dc2626;
  border: 1px solid #fecaca;
  border-radius: 12px;
  padding: 10px 18px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-block-action:hover {
  background-color: #fef2f2;
  border-color: #f87171;
  color: #b91c1c;
  transform: translateY(-1px);
}

.btn-block-action:active {
  transform: translateY(0);
}

.check-icon {
  font-size: 13px;
}

.btn-icon {
  flex-shrink: 0;
}

@media (max-width: 767px) {
  .profile-card {
    border-radius: 16px;
  }

  .banner {
    height: 92px;
  }

  .card-content {
    padding: 0 16px 16px;
  }

  .avatar-container {
    margin-top: -40px;
    margin-bottom: 10px;
  }

  .card-divider {
    margin: 12px 0;
  }
}
</style>
