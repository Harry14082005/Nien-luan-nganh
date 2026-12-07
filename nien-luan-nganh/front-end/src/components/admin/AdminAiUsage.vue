<template>
  <div class="ai-usage-card">
    <div class="card-header">
      <div class="header-left">
        <h3 class="card-title">Giám sát AI &amp; Chi phí (Groq)</h3>
        <span class="card-sub">Theo dõi token, ngân sách tháng và phát hiện người dùng spam</span>
      </div>
      <span class="budget-badge" :class="budgetBadgeClass">
        {{ budgetBadgeLabel }}
      </span>
    </div>

    <!-- 4 ô thống kê gọn -->
    <div class="metrics-grid">
      <div class="metric-box">
        <div class="metric-label">Token hôm nay</div>
        <div class="metric-value">{{ formatNumber(data.today.tokens) }}</div>
        <div class="metric-sub">{{ data.today.requests }} lượt gọi</div>
      </div>

      <div class="metric-box">
        <div class="metric-label">Token tháng này</div>
        <div class="metric-value">{{ formatNumber(data.month.tokens) }}</div>
        <div class="metric-sub">{{ data.month.requests }} lượt gọi</div>
      </div>

      <div class="metric-box">
        <div class="metric-label">Chi phí tháng</div>
        <div class="metric-value">${{ formatCost(data.month.costUsd) }}</div>
        <div class="metric-sub">Ngân sách: ${{ formatBudget(data.config.monthlyBudgetUsd) }}</div>
      </div>

      <div class="metric-box">
        <div class="metric-label">Mức sử dụng ngân sách</div>
        <div class="metric-value">{{ data.budgetPercent }}%</div>
        <div class="progress-track">
          <div
            class="progress-fill"
            :class="budgetBadgeClass"
            :style="{ width: Math.min(100, data.budgetPercent) + '%' }"
          />
        </div>
      </div>
    </div>

    <!-- Biểu đồ 30 ngày -->
    <div class="section-block">
      <div class="section-head">
        <span class="section-title">Token 30 ngày gần nhất</span>
      </div>
      <div class="chart-bars">
        <div
          v-for="(item, idx) in data.dailySeries"
          :key="item.date"
          class="bar-col"
          :title="`${item.date}: ${formatNumber(item.tokens)} tokens`"
        >
          <div class="bar-track">
            <div
              class="bar-fill"
              :style="{ height: getBarHeight(item.tokens) + '%' }"
            />
          </div>
          <span v-if="idx === 0 || idx === 14 || idx === 29" class="bar-label">
            {{ item.date }}
          </span>
        </div>
      </div>
    </div>

    <!-- Form cấu hình hạn mức -->
    <div class="section-block">
      <div class="section-head">
        <span class="section-title">Cấu hình hạn mức</span>
        <span v-if="configMessage" class="feedback-text" :class="{ 'is-error': configError }">
          {{ configMessage }}
        </span>
      </div>

      <form class="config-form" @submit.prevent="handleSaveConfig">
        <label class="field">
          <span>Token / user / ngày</span>
          <input
            v-model.number="form.dailyTokenLimitPerUser"
            type="number"
            min="1"
            required
          />
        </label>

        <label class="field">
          <span>Ngân sách tháng (USD)</span>
          <input
            v-model.number="form.monthlyBudgetUsd"
            type="number"
            min="0.01"
            step="0.01"
            required
          />
        </label>

        <label class="field">
          <span>Ngưỡng cảnh báo (%)</span>
          <input
            v-model.number="form.warningThresholdPercent"
            type="number"
            min="1"
            max="100"
            required
          />
        </label>

        <label class="toggle-field">
          <input v-model="form.allowBudgetOverride" type="checkbox" />
          <span>Nới tạm khi chạm 100%</span>
        </label>

        <button type="submit" class="btn-primary" :disabled="savingConfig">
          {{ savingConfig ? 'Đang lưu...' : 'Lưu hạn mức' }}
        </button>
      </form>
    </div>

    <!-- Top người dùng AI -->
    <div class="section-block">
      <div class="section-head">
        <span class="section-title">Top người dùng AI</span>
        <div class="range-tabs">
          <button
            v-for="opt in rangeOptions"
            :key="opt.value"
            type="button"
            class="range-btn"
            :class="{ 'is-active': selectedRange === opt.value }"
            @click="changeRange(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
      </div>

      <div v-if="data.topUsers.length === 0" class="empty-state">
        Chưa có dữ liệu sử dụng AI trong khoảng thời gian này.
      </div>

      <div v-else class="table-wrap">
        <table class="usage-table">
          <thead>
            <tr>
              <th>Người dùng</th>
              <th>Lượt gọi</th>
              <th>Token</th>
              <th>Chi phí</th>
              <th>Hạn mức riêng</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="u in data.topUsers" :key="u.userId">
              <td>
                <div class="user-name">{{ u.name }}</div>
                <div class="user-email">{{ u.email }}</div>
              </td>
              <td>{{ u.requests }}</td>
              <td>{{ formatNumber(u.tokens) }}</td>
              <td>${{ formatCost(u.costUsd) }}</td>
              <td>
                <span v-if="u.aiBlocked" class="tag-blocked">Đã khóa AI</span>
                <span v-else-if="u.customDailyTokenLimit">
                  {{ formatNumber(u.customDailyTokenLimit) }} / ngày
                </span>
                <span v-else class="muted">Mặc định</span>
              </td>
              <td class="actions-cell">
                <button
                  type="button"
                  class="btn-sm"
                  :class="u.aiBlocked ? 'is-unblock' : 'is-block'"
                  :disabled="updatingUserId === u.userId"
                  @click="toggleBlockUser(u)"
                >
                  {{ u.aiBlocked ? 'Mở AI' : 'Khóa AI' }}
                </button>
                <button
                  type="button"
                  class="btn-sm"
                  :disabled="updatingUserId === u.userId"
                  @click="editCustomLimit(u)"
                >
                  Đặt hạn mức
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  getAiUsageOverview,
  updateAiQuotaConfig,
  updateUserAiQuota,
} from '@/api/admin.api'

const rangeOptions = [
  { value: 'today', label: 'Hôm nay' },
  { value: '7d', label: '7 ngày' },
  { value: 'month', label: 'Tháng này' },
]

const selectedRange = ref('today')
const savingConfig = ref(false)
const updatingUserId = ref(null)
const configMessage = ref('')
const configError = ref(false)

const data = ref({
  today: { requests: 0, tokens: 0, costUsd: 0 },
  month: { requests: 0, tokens: 0, costUsd: 0 },
  config: {
    dailyTokenLimitPerUser: 50000,
    monthlyBudgetUsd: 10,
    warningThresholdPercent: 80,
    allowBudgetOverride: false,
  },
  budgetPercent: 0,
  budgetStatus: 'NORMAL',
  dailySeries: [],
  topUsers: [],
})

const form = ref({
  dailyTokenLimitPerUser: 50000,
  monthlyBudgetUsd: 10,
  warningThresholdPercent: 80,
  allowBudgetOverride: false,
})

const maxDailyTokens = computed(() => {
  const max = Math.max(0, ...data.value.dailySeries.map((d) => Number(d.tokens) || 0))
  return max > 0 ? max : 1
})

const budgetBadgeClass = computed(() => {
  if (data.value.budgetStatus === 'EXCEEDED') return 'is-danger'
  if (data.value.budgetStatus === 'WARNING') return 'is-warn'
  return 'is-ok'
})

const budgetBadgeLabel = computed(() => {
  if (data.value.budgetStatus === 'EXCEEDED') return 'Vượt ngân sách'
  if (data.value.budgetStatus === 'WARNING') return 'Gần chạm ngưỡng'
  return 'Trong hạn mức'
})

function getBarHeight(tokens) {
  const val = Number(tokens) || 0
  if (val === 0) return 4
  return Math.max(8, Math.round((val / maxDailyTokens.value) * 100))
}

function formatNumber(n) {
  return Number(n || 0).toLocaleString('vi-VN')
}

function formatCost(n) {
  return Number(n || 0).toFixed(4)
}

function formatBudget(n) {
  return Number(n || 0).toFixed(2)
}

async function fetchUsage() {
  try {
    const res = await getAiUsageOverview(selectedRange.value)
    if (res) {
      data.value = res
      form.value = {
        dailyTokenLimitPerUser: res.config.dailyTokenLimitPerUser,
        monthlyBudgetUsd: Number(res.config.monthlyBudgetUsd),
        warningThresholdPercent: res.config.warningThresholdPercent,
        allowBudgetOverride: Boolean(res.config.allowBudgetOverride),
      }
    }
  } catch (err) {
    console.warn('Không tải được thống kê AI:', err)
  }
}

async function changeRange(range) {
  selectedRange.value = range
  await fetchUsage()
}

async function handleSaveConfig() {
  configMessage.value = ''
  configError.value = false

  if (
    form.value.dailyTokenLimitPerUser <= 0 ||
    form.value.monthlyBudgetUsd <= 0 ||
    form.value.warningThresholdPercent < 1 ||
    form.value.warningThresholdPercent > 100
  ) {
    configError.value = true
    configMessage.value = 'Giá trị hạn mức phải lớn hơn 0 (cảnh báo 1–100%).'
    return
  }

  savingConfig.value = true
  try {
    await updateAiQuotaConfig({ ...form.value })
    configMessage.value = 'Đã lưu cấu hình.'
    await fetchUsage()
  } catch (err) {
    configError.value = true
    configMessage.value = err?.response?.data?.message || 'Lưu thất bại.'
  } finally {
    savingConfig.value = false
  }
}

async function toggleBlockUser(user) {
  updatingUserId.value = user.userId
  try {
    await updateUserAiQuota(user.userId, { aiBlocked: !user.aiBlocked })
    await fetchUsage()
  } finally {
    updatingUserId.value = null
  }
}

async function editCustomLimit(user) {
  const current = user.customDailyTokenLimit ?? ''
  const input = window.prompt(
    `Nhập hạn mức token/ngày riêng cho ${user.name} (để trống để dùng mặc định):`,
    String(current),
  )
  if (input === null) return

  const trimmed = input.trim()
  if (trimmed !== '' && (!/^\d+$/.test(trimmed) || Number(trimmed) <= 0)) {
    window.alert('Vui lòng nhập số nguyên dương lớn hơn 0.')
    return
  }

  updatingUserId.value = user.userId
  try {
    await updateUserAiQuota(user.userId, {
      customDailyTokenLimit: trimmed === '' ? null : Number(trimmed),
    })
    await fetchUsage()
  } finally {
    updatingUserId.value = null
  }
}

onMounted(fetchUsage)
</script>

<style scoped>
.ai-usage-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 20px;
}

.card-title {
  margin: 0 0 4px;
  font-size: 16px;
  font-weight: 700;
  color: #1e293b;
}

.card-sub {
  font-size: 13px;
  color: #64748b;
}

.budget-badge {
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.budget-badge.is-ok {
  background: #ecfdf5;
  color: #059669;
  border: 1px solid #a7f3d0;
}

.budget-badge.is-warn {
  background: #fffbeb;
  color: #d97706;
  border: 1px solid #fde68a;
}

.budget-badge.is-danger {
  background: #fef2f2;
  color: #dc2626;
  border: 1px solid #fecaca;
}

.metrics-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 20px;
}

.metric-box {
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 12px;
  padding: 14px;
}

.metric-label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  margin-bottom: 6px;
}

.metric-value {
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
}

.metric-sub {
  font-size: 12px;
  color: #94a3b8;
  margin-top: 4px;
}

.progress-track {
  height: 6px;
  background: #e2e8f0;
  border-radius: 999px;
  overflow: hidden;
  margin-top: 8px;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.2s ease;
}

.progress-fill.is-ok {
  background: #10b981;
}

.progress-fill.is-warn {
  background: #f59e0b;
}

.progress-fill.is-danger {
  background: #ef4444;
}

.section-block {
  padding-top: 18px;
  margin-top: 18px;
  border-top: 1px solid #f1f5f9;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.section-title {
  font-size: 14px;
  font-weight: 700;
  color: #1e293b;
}

.chart-bars {
  display: grid;
  grid-template-columns: repeat(30, minmax(0, 1fr));
  gap: 4px;
  align-items: end;
  height: 110px;
  padding: 8px 4px 18px;
  position: relative;
}

.bar-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
  position: relative;
}

.bar-track {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: flex-end;
}

.bar-fill {
  width: 100%;
  background: #3b82f6;
  border-radius: 3px 3px 0 0;
  opacity: 0.85;
  transition: opacity 0.15s ease;
}

.bar-col:hover .bar-fill {
  opacity: 1;
}

.bar-label {
  position: absolute;
  bottom: -18px;
  font-size: 10px;
  color: #94a3b8;
  white-space: nowrap;
}

.config-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  min-width: 150px;
  flex: 1;
}

.field input {
  height: 36px;
  padding: 0 10px;
  border: 1px solid #cbd5e1;
  border-radius: 9px;
  font-family: inherit;
  font-size: 13px;
  color: #0f172a;
}

.toggle-field {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
  cursor: pointer;
}

.btn-primary {
  height: 36px;
  padding: 0 16px;
  border: none;
  border-radius: 9px;
  background: #2563eb;
  color: #ffffff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.btn-primary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.feedback-text {
  font-size: 12px;
  font-weight: 600;
  color: #059669;
}

.feedback-text.is-error {
  color: #dc2626;
}

.range-tabs {
  display: flex;
  gap: 6px;
}

.range-btn {
  padding: 4px 10px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #64748b;
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.range-btn.is-active {
  background: #eff6ff;
  border-color: #bfdbfe;
  color: #2563eb;
}

.table-wrap {
  overflow-x: auto;
}

.usage-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.usage-table th {
  text-align: left;
  padding: 10px 8px;
  font-size: 12px;
  font-weight: 700;
  color: #64748b;
  border-bottom: 1px solid #eef2f7;
}

.usage-table td {
  padding: 10px 8px;
  border-bottom: 1px solid #f8fafc;
  color: #1e293b;
}

.user-name {
  font-weight: 700;
}

.user-email {
  font-size: 11.5px;
  color: #94a3b8;
}

.tag-blocked {
  padding: 2px 8px;
  border-radius: 999px;
  background: #fef2f2;
  color: #dc2626;
  font-size: 11.5px;
  font-weight: 700;
}

.muted {
  color: #94a3b8;
}

.actions-cell {
  display: flex;
  gap: 6px;
}

.btn-sm {
  padding: 4px 10px;
  border-radius: 7px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #334155;
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

.btn-sm.is-block {
  color: #dc2626;
  border-color: #fecaca;
}

.btn-sm.is-unblock {
  color: #059669;
  border-color: #a7f3d0;
}

.empty-state {
  padding: 20px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}

@media (max-width: 900px) {
  .metrics-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>

