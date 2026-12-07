<script setup>
defineProps({
  visible: { type: Boolean, default: false },
  channel: { type: String, default: 'SMS_DEMO' },
  target: { type: String, default: '' },
  code: { type: String, default: '' },
})

const emit = defineEmits(['close', 'fill'])
</script>

<template>
  <Teleport to="body">
    <transition name="sms-slide">
      <div v-if="visible && code" class="demo-otp-toast" role="status">
        <div class="demo-otp-header">
          <span class="demo-otp-badge">
            {{ channel === 'SMS_DEMO' ? '📱 SMS (Chế độ Demo)' : '✉️ Email (Chế độ Demo)' }}
          </span>
          <button type="button" class="demo-otp-close" title="Đóng" @click="emit('close')">✕</button>
        </div>
        <p class="demo-otp-body">
          Mã xác thực Feam gửi tới <strong>{{ target }}</strong> là:
          <span class="demo-otp-code">{{ code }}</span>
        </p>
        <div class="demo-otp-actions">
          <button type="button" class="demo-otp-fill-btn" @click="emit('fill', code)">
            Điền nhanh mã này
          </button>
        </div>
      </div>
    </transition>
  </Teleport>
</template>

<style scoped>
.demo-otp-toast {
  position: fixed;
  top: 20px;
  right: 20px;
  z-index: 999999;
  width: 340px;
  max-width: calc(100vw - 32px);
  background: #0f172a;
  color: #f8fafc;
  border-radius: 14px;
  padding: 14px 16px;
  box-shadow: 0 18px 40px -10px rgba(15, 23, 42, 0.45);
  border: 1px solid rgba(148, 163, 184, 0.25);
  font-family: 'Quicksand', sans-serif;
}

.demo-otp-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.demo-otp-badge {
  font-size: 12px;
  font-weight: 700;
  color: #38bdf8;
}

.demo-otp-close {
  border: none;
  background: transparent;
  color: #94a3b8;
  cursor: pointer;
  font-size: 13px;
  padding: 2px 6px;
}

.demo-otp-close:hover {
  color: #ffffff;
}

.demo-otp-body {
  margin: 0 0 10px;
  font-size: 13.5px;
  line-height: 1.5;
  color: #e2e8f0;
}

.demo-otp-code {
  display: inline-block;
  margin-left: 4px;
  padding: 2px 8px;
  border-radius: 6px;
  background: #1e293b;
  color: #4ade80;
  font-weight: 700;
  letter-spacing: 2px;
  font-size: 15px;
}

.demo-otp-actions {
  display: flex;
  justify-content: flex-end;
}

.demo-otp-fill-btn {
  border: none;
  background: #2563eb;
  color: #ffffff;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  padding: 6px 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s ease;
}

.demo-otp-fill-btn:hover {
  background: #1d4ed8;
}

.sms-slide-enter-active,
.sms-slide-leave-active {
  transition: all 0.25s ease;
}

.sms-slide-enter-from,
.sms-slide-leave-to {
  opacity: 0;
  transform: translateY(-12px);
}
</style>
