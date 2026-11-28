<script setup>
import { computed } from 'vue'
import { formatLanguageLabel } from '@/constants/languages'

const props = defineProps({
  user: {
    type: Object,
    required: true,
  },
  showLanguage: {
    type: Boolean,
    default: true,
  },
})

const displayHandle = computed(() => {
  const raw = props.user?.username || props.user?.name || props.user?.displayName || 'user'
  return `@${String(raw).replace(/^@/, '')}`
})

const genderLabel = computed(() => {
  const val = props.user?.gender
  if (!val) return 'Chưa cập nhật'
  const upper = String(val).toUpperCase()
  if (upper === 'MALE' || upper === 'NAM') return 'Nam'
  if (upper === 'FEMALE' || upper === 'NU' || upper === 'NỮ') return 'Nữ'
  if (upper === 'OTHER' || upper === 'KHAC' || upper === 'KHÁC') return 'Khác'
  return val
})

const bioText = computed(() => {
  return props.user?.description || props.user?.bio || 'Chưa cập nhật'
})

const languageLabel = computed(() => {
  return formatLanguageLabel(props.user?.preferredLanguage)
})
</script>

<template>
  <div class="profile-info-card">
    <div class="info-card-header">
      <h3>Thông tin cá nhân</h3>
    </div>

    <div class="info-list">
      <!-- Tên người dùng -->
      <div class="info-row">
        <div class="info-label-group">
          <svg
            class="info-icon"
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
          <span class="info-label">Tên người dùng</span>
        </div>
        <div class="info-value">{{ displayHandle }}</div>
      </div>

      <div class="divider"></div>

      <!-- Giới tính -->
      <div class="info-row">
        <div class="info-label-group">
          <svg
            class="info-icon"
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <circle cx="12" cy="12" r="10" />
            <path d="M8 14s1.5 2 4 2 4-2 4-2" />
            <line x1="9" y1="9" x2="9.01" y2="9" />
            <line x1="15" y1="9" x2="15.01" y2="9" />
          </svg>
          <span class="info-label">Giới tính</span>
        </div>
        <div class="info-value">{{ genderLabel }}</div>
      </div>

      <div class="divider"></div>

      <!-- Tiểu sử -->
      <div class="info-row align-top">
        <div class="info-label-group">
          <svg
            class="info-icon"
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
            <polyline points="14 2 14 8 20 8" />
            <line x1="16" y1="13" x2="8" y2="13" />
            <line x1="16" y1="17" x2="8" y2="17" />
          </svg>
          <span class="info-label">Tiểu sử</span>
        </div>
        <div class="info-value bio-text">{{ bioText }}</div>
      </div>

      <!-- Ngôn ngữ ưa thích -->
      <template v-if="showLanguage">
        <div class="divider"></div>
        <div class="info-row">
          <div class="info-label-group">
            <svg
              class="info-icon"
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <circle cx="12" cy="12" r="10" />
              <line x1="2" y1="12" x2="22" y2="12" />
              <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
            </svg>
            <span class="info-label">Ngôn ngữ ưa thích</span>
          </div>
          <div class="info-value">{{ languageLabel }}</div>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.profile-info-card {
  font-family: 'Quicksand', sans-serif;
  background-color: #ffffff;
  border-radius: 20px;
  padding: 24px 32px;
  border: 1px solid #eef2f7;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.03);
  width: 100%;
  max-width: 800px;
}

.info-card-header h3 {
  font-size: 17px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 16px 0;
}

.info-list {
  display: flex;
  flex-direction: column;
}

.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 0;
}

.info-row.align-top {
  align-items: flex-start;
}

.info-label-group {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #64748b;
  flex-shrink: 0;
}

.info-icon {
  color: #94a3b8;
}

.info-label {
  font-size: 14px;
  font-weight: 600;
  color: #475569;
}

.info-value {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
  text-align: right;
  word-break: break-word;
}

.divider {
  height: 1px;
  background-color: #f1f5f9;
}

@media (max-width: 767px) {
  .profile-info-card {
    padding: 14px 16px;
    border-radius: 16px;
  }

  .info-card-header h3 {
    font-size: 15.5px;
    margin-bottom: 8px;
  }

  .info-row {
    padding: 9px 0;
  }
}
</style>

