<template>
  <div class="chart-card">
    <div class="chart-header">
      <div class="header-left">
        <div class="icon-box-chart">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#7c3aed" stroke-width="2">
            <line x1="18" y1="20" x2="18" y2="10"/>
            <line x1="12" y1="20" x2="12" y2="4"/>
            <line x1="6" y1="20" x2="6" y2="14"/>
          </svg>
        </div>
        <div>
          <h3 class="chart-title">Lưu lượng tin nhắn</h3>
          <p class="chart-sub">{{ period === 30 ? '30 ngày gần nhất' : '7 ngày gần nhất' }}</p>
        </div>
      </div>

      <div class="header-right">
        <!-- Dropdown period -->
        <select :value="period" class="period-select" @change="$emit('update:period', Number($event.target.value))">
          <option :value="7">7 ngày</option>
          <option :value="30">30 ngày</option>
        </select>

        <!-- Total summary -->
        <div class="total-block">
          <div class="total-num">{{ totalFormatted }}</div>
          <div class="total-label">Tổng tin nhắn</div>
        </div>
      </div>
    </div>

    <!-- SVG Bar Chart -->
    <div class="svg-container">
      <svg viewBox="0 0 540 220" class="bar-chart-svg">
        <!-- Horizontal Gridlines & Y-Axis Labels -->
        <g class="gridlines">
          <g v-for="tick in yTicks" :key="tick.y">
            <line x1="45" :y1="tick.y" x2="520" :y2="tick.y" stroke="#f1f5f9" stroke-width="1" stroke-dasharray="4 4" />
            <text x="35" :y="tick.y + 4" text-anchor="end" class="axis-y-text">{{ tick.val }}</text>
          </g>
        </g>

        <!-- Empty state when no data -->
        <g v-if="chartData.length === 0">
          <text x="270" y="115" text-anchor="middle" fill="#94a3b8" font-size="13" font-family="Quicksand, sans-serif">
            Chưa có dữ liệu tin nhắn
          </text>
        </g>

        <!-- Bars -->
        <g v-else class="bars-group">
          <g
            v-for="(item, idx) in chartData"
            :key="idx"
            class="bar-item"
            @mouseenter="hoveredIndex = idx"
            @mouseleave="hoveredIndex = null"
          >
            <!-- Background track (subtle) -->
            <rect
              :x="getBarX(idx)"
              y="20"
              :width="currentBarWidth"
              height="160"
              rx="6"
              fill="transparent"
            />

            <!-- Filled bar -->
            <rect
              :x="getBarX(idx)"
              :y="getBarY(item.count)"
              :width="currentBarWidth"
              :height="getBarHeight(item.count)"
              rx="4"
              class="bar-rect"
              :fill="hoveredIndex === idx ? '#2563eb' : '#3b82f6'"
            />

            <!-- X-axis label (T2, T3...) -->
            <text
              :x="getBarX(idx) + currentBarWidth / 2"
              y="200"
              text-anchor="middle"
              class="axis-x-text"
            >
              {{ item.label }}
            </text>

            <!-- Tooltip on hover -->
            <g v-if="hoveredIndex === idx">
              <rect
                :x="getBarX(idx) + currentBarWidth / 2 - 28"
                :y="Math.max(0, getBarY(item.count) - 26)"
                width="56"
                height="20"
                rx="5"
                fill="#0f172a"
              />
              <text
                :x="getBarX(idx) + currentBarWidth / 2"
                :y="Math.max(14, getBarY(item.count) - 12)"
                text-anchor="middle"
                fill="#ffffff"
                font-size="11"
                font-weight="700"
                font-family="Quicksand, sans-serif"
              >
                {{ item.count.toLocaleString('vi-VN') }}
              </text>
            </g>
          </g>
        </g>
      </svg>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'

const props = defineProps({
  data: {
    type: Array,
    default: () => [],
  },
  period: {
    type: Number,
    default: 7,
  },
})

defineEmits(['update:period'])

const hoveredIndex = ref(null)

const chartData = computed(() => props.data || [])

const totalFormatted = computed(() => {
  const sum = (props.data || []).reduce((acc, curr) => acc + (curr.count || 0), 0)
  if (sum >= 1000) {
    return `${(sum / 1000).toFixed(1).replace('.', ',')}K`
  }
  return String(sum)
})

const maxDataVal = computed(() => {
  const maxInList = Math.max(...(chartData.value || []).map((d) => d.count || 0), 0)
  if (maxInList <= 10) return 10
  if (maxInList <= 20) return 20
  if (maxInList <= 50) return 50
  if (maxInList <= 100) return 100
  if (maxInList <= 500) return 500
  if (maxInList <= 1000) return 1000
  const magnitude = Math.pow(10, Math.floor(Math.log10(maxInList)))
  return Math.ceil(maxInList / magnitude) * magnitude
})

const yTicks = computed(() => {
  const max = maxDataVal.value
  return [
    { y: 30, val: formatTick(max) },
    { y: 75, val: formatTick(Math.round(max * 0.75)) },
    { y: 120, val: formatTick(Math.round(max * 0.5)) },
    { y: 165, val: formatTick(Math.round(max * 0.25)) },
  ]
})

function formatTick(num) {
  if (num >= 1000000) return `${(num / 1000000).toFixed(1).replace('.0', '')}M`
  if (num >= 1000) return `${(num / 1000).toFixed(1).replace('.0', '')}K`
  return String(num)
}

const currentBarWidth = computed(() => (props.period === 30 ? 8 : 24))
const startX = 65
const chartAreaWidth = 440

function getBarX(idx) {
  const count = chartData.value.length || 7
  const step = chartAreaWidth / count
  return startX + idx * step + (step - currentBarWidth.value) / 2
}

function getBarHeight(val) {
  const max = maxDataVal.value || 10
  if (!val || val <= 0) return 4
  const h = (val / max) * 140
  return Math.max(6, Math.min(150, h))
}

function getBarY(val) {
  const h = getBarHeight(val)
  return 180 - h
}
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.chart-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.chart-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-chart {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #f5f3ff;
  display: flex;
  align-items: center;
  justify-content: center;
}

.chart-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 2px 0;
}

.chart-sub {
  font-size: 12px;
  color: #94a3b8;
  margin: 0;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.period-select {
  padding: 5px 10px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  background-color: #ffffff;
  outline: none;
  cursor: pointer;
}

.total-block {
  text-align: right;
}

.total-num {
  font-size: 18px;
  font-weight: 700;
  color: #1e293b;
  line-height: 1.1;
}

.total-label {
  font-size: 11px;
  color: #94a3b8;
  font-weight: 500;
}

.svg-container {
  width: 100%;
  height: 200px;
}

.bar-chart-svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.axis-y-text {
  font-size: 11px;
  fill: #94a3b8;
  font-weight: 600;
  font-family: 'Quicksand', sans-serif;
}

.axis-x-text {
  font-size: 11.5px;
  fill: #64748b;
  font-weight: 600;
  font-family: 'Quicksand', sans-serif;
}

.bar-rect {
  transition: all 0.2s ease;
  cursor: pointer;
}

.bar-rect:hover {
  opacity: 0.9;
}
</style>
