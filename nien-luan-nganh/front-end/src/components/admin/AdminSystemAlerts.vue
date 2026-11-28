<template>
  <div class="system-alerts-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-alert">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#f59e0b" stroke-width="2">
            <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/>
            <line x1="12" y1="9" x2="12" y2="13"/>
            <line x1="12" y1="17" x2="12.01" y2="17"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Cảnh báo hệ thống</h3>
          <p class="card-sub">Các sự kiện cần chú ý</p>
        </div>
      </div>

      <span class="badge-count">{{ alerts.length }} mới</span>
    </div>

    <!-- Alert Items List -->
    <div class="alerts-list">
      <div
        v-for="alert in alerts"
        :key="alert.id"
        class="alert-item"
        @click="$emit('select-alert', alert)"
      >
        <span class="indicator-dot" :class="`dot--${alert.type}`"></span>
        <div class="alert-content">
          <div class="alert-title">{{ alert.title }}</div>
          <div class="alert-sub">{{ alert.subtitle }}</div>
        </div>
        <svg class="chevron-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <polyline points="9 18 15 12 9 6"/>
        </svg>
      </div>

      <div v-if="alerts.length === 0" class="empty-alerts">
        <span>Không có cảnh báo mới nào.</span>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  alerts: {
    type: Array,
    default: () => [
      { id: 1, type: 'error', title: 'Tỷ lệ lỗi API tăng 2.4%', subtitle: 'Authentication · 8 phút trước' },
      { id: 2, type: 'warning', title: 'Đăng nhập bất thường được phát hiện', subtitle: 'IP mới từ Singapore · 24 phút trước' },
      { id: 3, type: 'info', title: '2 báo cáo vi phạm mới', subtitle: 'Nội dung trò chuyện · 1 giờ trước' },
    ],
  },
})

defineEmits(['select-alert'])
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.system-alerts-card {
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
  margin-bottom: 18px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-alert {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #fef3c7;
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

.badge-count {
  font-size: 11.5px;
  font-weight: 700;
  color: #f59e0b;
  background-color: #fef3c7;
  padding: 3px 10px;
  border-radius: 999px;
}

.alerts-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.alert-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background-color: #ffffff;
  border: 1px solid #f1f5f9;
  cursor: pointer;
  transition: all 0.15s ease;
}

.alert-item:hover {
  background-color: #f8fafc;
  border-color: #e2e8f0;
  transform: translateX(2px);
}

.indicator-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.dot--error {
  background-color: #ef4444;
  box-shadow: 0 0 0 3px #fee2e2;
}

.dot--warning {
  background-color: #f59e0b;
  box-shadow: 0 0 0 3px #fef3c7;
}

.dot--info {
  background-color: #3b82f6;
  box-shadow: 0 0 0 3px #dbeafe;
}

.alert-content {
  flex: 1;
  min-width: 0;
}

.alert-title {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.alert-sub {
  font-size: 12px;
  color: #94a3b8;
  font-weight: 500;
}

.chevron-icon {
  color: #94a3b8;
  flex-shrink: 0;
  transition: transform 0.15s ease;
}

.alert-item:hover .chevron-icon {
  transform: translateX(3px);
  color: #475569;
}

.empty-alerts {
  padding: 24px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}
</style>
