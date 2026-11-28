<template>
  <div class="api-status-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-api">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#10b981" stroke-width="2">
            <rect x="2" y="3" width="20" height="4" rx="1"/>
            <rect x="2" y="10" width="20" height="4" rx="1"/>
            <rect x="2" y="17" width="20" height="4" rx="1"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Trạng thái API</h3>
          <p class="card-sub">Cập nhật vừa xong</p>
        </div>
      </div>

      <span :class="statusData.isOnline !== false ? 'badge-online' : 'badge-offline'">
        <span :class="statusData.isOnline !== false ? 'dot-online' : 'dot-offline'"></span>
        {{ statusData.statusText || (statusData.isOnline !== false ? 'Trực tuyến' : 'Mất kết nối') }}
      </span>
    </div>

    <!-- Metrics List -->
    <div class="metrics-list">
      <div class="metric-row">
        <div class="metric-label">
          <svg class="metric-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#64748b" stroke-width="2">
            <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
          </svg>
          <span>Thời gian phản hồi</span>
        </div>
        <span class="metric-val">{{ statusData.responseTime || '-- ms' }}</span>
      </div>

      <div class="metric-row">
        <div class="metric-label">
          <svg class="metric-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#64748b" stroke-width="2">
            <line x1="18" y1="20" x2="18" y2="10"/>
            <line x1="12" y1="20" x2="12" y2="4"/>
            <line x1="6" y1="20" x2="6" y2="14"/>
          </svg>
          <span>Lượt gọi hôm nay</span>
        </div>
        <span class="metric-val">{{ statusData.callsToday || '0' }}</span>
      </div>

      <div class="metric-row">
        <div class="metric-label">
          <svg class="metric-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#64748b" stroke-width="2">
            <polyline points="20 6 9 17 4 12"/>
          </svg>
          <span>Tỷ lệ thành công</span>
        </div>
        <span class="metric-val text-green">{{ statusData.successRate || '100.0%' }}</span>
      </div>
    </div>

    <!-- Action Link Button -->
    <button type="button" class="btn-tech-detail" @click="$emit('view-detail')">
      <span>Xem chi tiết kỹ thuật</span>
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
        <line x1="5" y1="12" x2="19" y2="12"/>
        <polyline points="12 5 19 12 12 19"/>
      </svg>
    </button>
  </div>
</template>

<script setup>
defineProps({
  statusData: {
    type: Object,
    default: () => ({}),
  },
})

defineEmits(['view-detail'])
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.api-status-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
  display: flex;
  flex-direction: column;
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

.icon-box-api {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #d1fae5;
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

.badge-online {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background-color: #ecfdf5;
  color: #059669;
  font-size: 12px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 999px;
}

.dot-online {
  width: 6.5px;
  height: 6.5px;
  border-radius: 50%;
  background-color: #10b981;
}

.metrics-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-bottom: 20px;
}

.metric-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 0;
}

.metric-label {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  color: #64748b;
  font-weight: 600;
}

.metric-icon {
  flex-shrink: 0;
}

.metric-val {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
}

.text-green {
  color: #059669;
}

.btn-tech-detail {
  margin-top: auto;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 11px;
  background-color: #eff6ff;
  color: #2563eb;
  border: none;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-tech-detail:hover {
  background-color: #dbeafe;
  color: #1d4ed8;
}
</style>
