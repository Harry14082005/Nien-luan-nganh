<template>
  <div class="service-status-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-service">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#10b981" stroke-width="2">
            <rect x="2" y="3" width="20" height="4" rx="1"/>
            <rect x="2" y="10" width="20" height="4" rx="1"/>
            <rect x="2" y="17" width="20" height="4" rx="1"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Trạng thái dịch vụ</h3>
          <p class="card-sub">Theo dõi từng thành phần theo thời gian thực</p>
        </div>
      </div>

      <span class="badge-all-ok" :class="{ 'badge-degraded': !isAllOk }">
        <span :class="isAllOk ? 'dot-green' : 'dot-orange'"></span>
        {{ isAllOk ? 'Tất cả hoạt động' : 'Đang kiểm tra / Bảo trì' }}
      </span>
    </div>

    <!-- Table -->
    <div class="table-wrap">
      <table class="service-table">
        <colgroup>
          <col class="col-service" />
          <col class="col-status" />
          <col class="col-latency" />
          <col class="col-calls" />
          <col class="col-success" />
        </colgroup>
        <thead>
          <tr>
            <th class="th-service">DỊCH VỤ</th>
            <th class="th-status">TRẠNG THÁI</th>
            <th class="th-latency">PHẢN HỒI</th>
            <th class="th-calls">LƯỢT GỌI HÔM NAY</th>
            <th class="th-success">THÀNH CÔNG</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="service in displayServices" :key="service.name">
            <td class="cell-name font-bold td-service">{{ service.name }}</td>
            <td class="td-status">
              <span :class="service.status === 'ACTIVE' ? 'status-indicator-green' : 'status-indicator-orange'">
                <span :class="service.status === 'ACTIVE' ? 'dot-green' : 'dot-orange'"></span>
                {{ service.status === 'ACTIVE' ? 'Hoạt động' : 'Bảo trì' }}
              </span>
            </td>
            <td class="cell-num td-latency">{{ service.responseTime }} ms</td>
            <td class="cell-num td-calls">{{ service.callsToday }}</td>
            <td class="cell-num td-success">{{ service.successRate }}</td>
          </tr>
          <tr v-if="displayServices.length === 0">
            <td colspan="5" class="empty-state">Đang tải trạng thái dịch vụ...</td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  services: {
    type: Array,
    default: () => [],
  },
})

const displayServices = computed(() => props.services || [])

const isAllOk = computed(() => {
  return displayServices.value.length > 0 && displayServices.value.every((s) => s.status === 'ACTIVE')
})
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.service-status-card {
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
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-service {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #ecfdf5;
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

.badge-all-ok {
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

.dot-green {
  width: 6.5px;
  height: 6.5px;
  border-radius: 50%;
  background-color: #10b981;
}

.table-wrap {
  overflow-x: auto;
}

.service-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
}

.col-service {
  width: 30%;
}

.col-status {
  width: 22%;
}

.col-latency {
  width: 16%;
}

.col-calls {
  width: 16%;
}

.col-success {
  width: 16%;
}

.service-table th {
  padding: 12px 18px;
  font-size: 11px;
  font-weight: 700;
  color: #94a3b8;
  letter-spacing: 0.6px;
  border-bottom: 1px solid #f1f5f9;
  background-color: #fafbfd;
  text-align: left;
}

.service-table td {
  padding: 13px 18px;
  font-size: 13.5px;
  border-bottom: 1px solid #f8fafc;
  color: #475569;
  vertical-align: middle;
  text-align: left;
}

.th-service, .td-service {
  text-align: left;
}

.th-status, .td-status {
  text-align: left;
}

.th-latency, .td-latency {
  text-align: left;
}

.th-calls, .td-calls {
  text-align: left;
}

.th-success, .td-success {
  text-align: left;
}

.service-table tr:last-child td {
  border-bottom: none;
}

.cell-name {
  color: #1e293b;
  font-weight: 700;
}

.cell-num {
  font-weight: 600;
  color: #475569;
}

.status-indicator-green {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #10b981;
  font-weight: 600;
  font-size: 13px;
}

.status-indicator-orange {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #f59e0b;
  font-weight: 600;
  font-size: 13px;
}

.badge-degraded {
  background-color: #fef3c7;
  color: #d97706;
}

.dot-orange {
  width: 6.5px;
  height: 6.5px;
  border-radius: 50%;
  background-color: #f59e0b;
}

.empty-state {
  text-align: center;
  padding: 24px;
  color: #94a3b8;
  font-style: italic;
}
</style>
