<template>
  <div class="webhooks-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-webhook">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#7c3aed" stroke-width="2">
            <path d="M18 16.98h-5.99c-1.1 0-1.95.94-2.48 1.9A4 4 0 0 1 2 17c0-2.21 1.79-4 4-4h.1A5.002 5.002 0 0 1 16 9.13"/>
            <circle cx="18" cy="17" r="3"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">Webhooks & giới hạn</h3>
          <p class="card-sub">Tích hợp và bảo vệ API</p>
        </div>
      </div>
    </div>

    <!-- Form Fields -->
    <div class="form-body">
      <div class="form-group">
        <label class="form-label">Webhook URL</label>
        <input
          v-model="form.webhookUrl"
          type="text"
          class="form-input"
          placeholder="https://api.bluespace.vn/hooks/..."
        />
      </div>

      <div class="form-group">
        <label class="form-label">Rate Limit</label>
        <div class="rate-limit-input-group">
          <input
            v-model.number="form.rateLimit"
            type="number"
            class="form-input rate-input"
          />
          <span class="unit-addon">requests / phút</span>
        </div>
      </div>

      <!-- Submit button -->
      <button
        type="button"
        class="btn-save-changes"
        :disabled="saving"
        @click="handleSave"
      >
        <span v-if="saving">Đang lưu...</span>
        <span v-else-if="savedSuccess">✓ Đã lưu thay đổi</span>
        <span v-else>Lưu thay đổi</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, watch } from 'vue'

const props = defineProps({
  initialConfig: {
    type: Object,
    default: () => ({
      webhookUrl: 'https://api.bluespace.vn/hooks/events',
      rateLimit: 1200,
    }),
  },
})

const emit = defineEmits(['save'])

const form = reactive({
  webhookUrl: props.initialConfig.webhookUrl || '',
  rateLimit: props.initialConfig.rateLimit || 1200,
})

watch(
  () => props.initialConfig,
  (newVal) => {
    if (newVal) {
      form.webhookUrl = newVal.webhookUrl || ''
      form.rateLimit = newVal.rateLimit || 1200
    }
  },
  { deep: true },
)

const saving = ref(false)
const savedSuccess = ref(false)

async function handleSave() {
  saving.value = true
  emit('save', { ...form })
  setTimeout(() => {
    saving.value = false
    savedSuccess.value = true
    setTimeout(() => {
      savedSuccess.value = false
    }, 2500)
  }, 400)
}
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.webhooks-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.card-header {
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-webhook {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #f5f3ff;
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

.form-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-label {
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
}

.form-input {
  width: 100%;
  padding: 9px 14px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  color: #1e293b;
  outline: none;
  transition: border-color 0.15s;
  box-sizing: border-box;
}

.form-input:focus {
  border-color: #2563eb;
}

.rate-limit-input-group {
  display: flex;
  align-items: center;
}

.rate-input {
  max-width: 120px;
  border-top-right-radius: 0;
  border-bottom-right-radius: 0;
}

.unit-addon {
  display: inline-flex;
  align-items: center;
  padding: 9px 14px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-left: none;
  border-top-right-radius: 8px;
  border-bottom-right-radius: 8px;
  font-size: 13px;
  color: #64748b;
  white-space: nowrap;
}

.btn-save-changes {
  align-self: flex-start;
  margin-top: 6px;
  padding: 8px 18px;
  background-color: #ffffff;
  color: #1e293b;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-save-changes:hover {
  background-color: #f8fafc;
  border-color: #94a3b8;
}

.btn-save-changes:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
