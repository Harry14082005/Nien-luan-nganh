<template>
  <div class="api-keys-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-key">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2">
            <path d="M21 2l-2 2m-1.5 1.5L14 9l-1.5-1.5-2 2 1.5 1.5L9 14l-5 5v3h3l5-5 3 3 2-2-1.5-1.5L19 13l3.5-3.5a5 5 0 0 0-7.07-7.07z"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Cấu hình dịch vụ tích hợp</h3>
          <p class="card-sub">Quản lý qua biến môi trường (chỉ xem)</p>
        </div>
      </div>
    </div>

    <!-- Services list -->
    <div class="keys-list">
      <div
        v-for="item in integrations"
        :key="item.id"
        class="key-row"
      >
        <div class="key-left">
          <div class="key-name">{{ item.name }}</div>
          <div class="key-secret">{{ item.source }}</div>
          <div
            v-if="testResults[item.id]"
            class="test-result"
            :class="testResults[item.id].ok ? 'is-ok' : 'is-fail'"
          >
            {{ testResults[item.id].message }}
          </div>
        </div>

        <div class="key-actions">
          <span
            v-if="testResults[item.id]"
            class="status-pill"
            :class="testResults[item.id].ok ? 'is-active' : 'is-error'"
          >
            {{ testResults[item.id].ok ? 'Hoạt động' : 'Lỗi kết nối' }}
          </span>
          <span v-else class="status-pill" :class="{ 'is-active': item.configured }">
            {{ item.configured ? 'Đã cấu hình' : 'Chưa cấu hình' }}
          </span>

          <button
            type="button"
            class="btn-test"
            :disabled="testingId === item.id"
            @click="handleTest(item.id)"
          >
            {{ testingId === item.id ? 'Đang kiểm tra...' : 'Kiểm tra' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { testAdminIntegration } from '@/api/admin.api'

defineProps({
  integrations: {
    type: Array,
    default: () => [
      { id: 'groq', name: 'Groq Cloud AI', source: 'Biến môi trường: ai.groq.api-key', configured: true },
      { id: 'cloudinary', name: 'Cloudinary Storage', source: 'Biến môi trường: cloudinary.*', configured: true },
      { id: 'smtp', name: 'Gmail SMTP', source: 'Biến môi trường: spring.mail.*', configured: true },
      { id: 'jwt', name: 'JWT Authentication', source: 'Biến môi trường: jwt.secret', configured: true },
    ],
  },
})

const testingId = ref(null)
const testResults = ref({})

const handleTest = async (serviceId) => {
  testingId.value = serviceId
  try {
    const res = await testAdminIntegration(serviceId)
    testResults.value = {
      ...testResults.value,
      [serviceId]: res,
    }
  } catch (err) {
    testResults.value = {
      ...testResults.value,
      [serviceId]: {
        service: serviceId,
        ok: false,
        message: err?.response?.data?.message || 'Không thể kiểm tra kết nối',
      },
    }
  } finally {
    testingId.value = null
  }
}
</script>

<style scoped>

.api-keys-card {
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

.icon-box-key {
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

.btn-create-key {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  background-color: #ffffff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-create-key:hover {
  background-color: #eff6ff;
  border-color: #93c5fd;
}

.plus-icon {
  font-size: 14px;
}

.keys-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.key-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  background-color: #ffffff;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
}

.key-name {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 2px;
}

.key-secret {
  font-size: 12px;
  color: #94a3b8;
  font-family: monospace;
}

.status-pill {
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  background: #f1f5f9;
  color: #64748b;
}

.status-pill.is-active {
  background: #ecfdf5;
  color: #059669;
  border: 1px solid #a7f3d0;
}

.status-pill.is-error {
  background: #fef2f2;
  color: #dc2626;
  border: 1px solid #fecaca;
}

.key-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.btn-test {
  padding: 5px 12px;
  border-radius: 9px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #334155;
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-test:hover:not(:disabled) {
  background: #f8fafc;
  border-color: #cbd5e1;
}

.btn-test:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.test-result {
  margin-top: 4px;
  font-size: 12px;
  font-weight: 600;
}

.test-result.is-ok {
  color: #059669;
}

.test-result.is-fail {
  color: #dc2626;
}

.btn-revoke-key:hover {
  background-color: #ffe4e6;
}

.empty-keys {
  padding: 24px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}
</style>
