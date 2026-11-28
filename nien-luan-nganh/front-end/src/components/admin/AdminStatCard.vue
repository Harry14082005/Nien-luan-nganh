<template>
  <div class="stat-card">
    <div class="stat-card-top">
      <div class="icon-wrapper" :class="`icon-wrapper--${icon}`">
        <!-- Icon người dùng -->
        <svg v-if="icon === 'users'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/>
          <circle cx="9" cy="7" r="4"/>
          <path d="M23 21v-2a4 4 0 0 0-3-3.87"/>
          <path d="M16 3.13a4 4 0 0 1 0 7.75"/>
        </svg>

        <!-- Icon tin nhắn -->
        <svg v-else-if="icon === 'messages'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
        </svg>

        <!-- Icon đang hoạt động -->
        <svg v-else-if="icon === 'active'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>
        </svg>

        <!-- Icon API Uptime -->
        <svg v-else-if="icon === 'api'" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <rect x="2" y="3" width="20" height="4" rx="1"/>
          <rect x="2" y="10" width="20" height="4" rx="1"/>
          <rect x="2" y="17" width="20" height="4" rx="1"/>
        </svg>
      </div>

      <div class="stat-info">
        <span class="stat-label">{{ label }}</span>
        <h2 class="stat-value">{{ value }}</h2>
        <div class="stat-footer">
          <span v-if="trend" class="stat-trend" :class="trendClass">
            {{ trend }}
          </span>
          <span v-if="subLabel" class="stat-sublabel">{{ subLabel }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  icon: {
    type: String,
    default: 'users',
    validator: (v) => ['users', 'messages', 'active', 'api'].includes(v),
  },
  value: {
    type: String,
    default: '0',
  },
  label: {
    type: String,
    default: 'Thống kê',
  },
  subLabel: {
    type: String,
    default: '',
  },
  trend: {
    type: String,
    default: '',
  },
})

const trendClass = computed(() => {
  if (!props.trend) return ''
  return props.trend.startsWith('-') ? 'trend--down' : 'trend--up'
})
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.stat-card {
  font-family: 'Quicksand', sans-serif;
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 20px 22px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.05);
}

.stat-card-top {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.icon-wrapper {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.icon-wrapper--users {
  background-color: #eff6ff;
  color: #2563eb;
}

.icon-wrapper--messages {
  background-color: #f5f3ff;
  color: #7c3aed;
}

.icon-wrapper--active {
  background-color: #f0fdfa;
  color: #0d9488;
}

.icon-wrapper--api {
  background-color: #ecfdf5;
  color: #059669;
}

.stat-info {
  flex: 1;
  min-width: 0;
}

.stat-label {
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.6px;
  color: #94a3b8;
  text-transform: uppercase;
  margin: 0 0 4px 0;
  display: block;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 6px 0;
  line-height: 1.1;
  letter-spacing: -0.5px;
}

.stat-footer {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.stat-trend {
  font-size: 12px;
  font-weight: 600;
}

.trend--up {
  color: #10b981;
}

.trend--down {
  color: #ef4444;
}

.stat-sublabel {
  font-size: 12px;
  color: #94a3b8;
  font-weight: 500;
}
</style>
