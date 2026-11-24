<template>
  <div class="activity-logs-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-log">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2">
            <line x1="8" y1="6" x2="21" y2="6"/>
            <line x1="8" y1="12" x2="21" y2="12"/>
            <line x1="8" y1="18" x2="21" y2="18"/>
            <line x1="3" y1="6" x2="3.01" y2="6"/>
            <line x1="3" y1="12" x2="3.01" y2="12"/>
            <line x1="3" y1="18" x2="3.01" y2="18"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Nhật ký hoạt động</h3>
          <p class="card-sub">Theo dõi mọi thay đổi do quản trị viên thực hiện</p>
        </div>
      </div>

      <!-- Dropdown filter -->
      <div class="filter-dropdown-wrap">
        <select
          :value="selectedFilter"
          class="admin-filter-select"
          @change="$emit('update:selectedFilter', $event.target.value)"
        >
          <option value="ALL">Tất cả Admin</option>
          <option
            v-for="admin in adminOptions"
            :key="admin"
            :value="admin"
          >
            {{ admin }}
          </option>
        </select>
      </div>
    </div>

    <!-- Logs List -->
    <div class="logs-list">
      <div
        v-for="log in filteredLogs"
        :key="log.id"
        class="log-row"
      >
        <!-- Initials Avatar -->
        <div class="log-avatar" :style="{ backgroundColor: getAvatarBg(log.initials) }">
          {{ log.initials }}
        </div>

        <!-- Log Description -->
        <div class="log-info">
          <div class="admin-name">{{ log.adminName }}</div>
          <div class="action-text">{{ log.actionText }}</div>
        </div>

        <!-- Time -->
        <div class="log-time">{{ log.timeText }}</div>
      </div>

      <div v-if="filteredLogs.length === 0" class="empty-logs">
        <span>Không có nhật ký hoạt động nào.</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  logs: {
    type: Array,
    default: () => [],
  },
  selectedFilter: {
    type: String,
    default: 'ALL',
  },
})

defineEmits(['update:selectedFilter'])

const adminOptions = computed(() => {
  const set = new Set(props.logs.map((l) => l.adminName).filter(Boolean))
  return Array.from(set)
})

const filteredLogs = computed(() => {
  if (!props.selectedFilter || props.selectedFilter === 'ALL') {
    return props.logs
  }
  return props.logs.filter((l) => l.adminName === props.selectedFilter)
})

function getAvatarBg(initials = '') {
  const map = {
    HN: '#3b82f6',
    BP: '#0ea5e9',
    MP: '#8b5cf6',
  }
  return map[initials] || '#6366f1'
}
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.activity-logs-card {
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
  gap: 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-log {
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

.admin-filter-select {
  padding: 6px 12px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12.5px;
  font-weight: 600;
  color: #475569;
  background-color: #ffffff;
  outline: none;
  cursor: pointer;
}

.admin-filter-select:focus {
  border-color: #2563eb;
}

.logs-list {
  display: flex;
  flex-direction: column;
}

.log-row {
  display: flex;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid #f1f5f9;
  gap: 14px;
}

.log-row:last-child {
  border-bottom: none;
  padding-bottom: 4px;
}

.log-avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.log-info {
  flex: 1;
  min-width: 0;
}

.admin-name {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 2px;
}

.action-text {
  font-size: 12.5px;
  color: #64748b;
  font-weight: 500;
}

.log-time {
  font-size: 12px;
  color: #94a3b8;
  font-weight: 500;
  white-space: nowrap;
}

.empty-logs {
  padding: 30px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}
</style>
