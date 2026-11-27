<script setup>
defineProps({
  show: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['close'])

const onClose = () => {
  emit('close')
}
</script>

<template>
  <div v-if="show" class="modal-backdrop" @click.self="onClose">
    <div class="modal-box">
      <!-- Header -->
      <div class="modal-header">
        <div class="header-icon-wrap">
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
        </div>
        <div>
          <h2 class="modal-title">Cài đặt Feam lên thiết bị</h2>
          <p class="modal-subtitle">Trải nghiệm ứng dụng nhanh hơn, mượt hơn và dùng như ứng dụng gốc</p>
        </div>
        <button class="btn-close" @click="onClose">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
        </button>
      </div>

      <!-- Body / Guide list -->
      <div class="modal-body">
        <div class="guide-item">
          <div class="guide-badge">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <rect x="2" y="3" width="20" height="14" rx="2" ry="2" />
              <line x1="8" y1="21" x2="16" y2="21" />
              <line x1="12" y1="17" x2="12" y2="21" />
            </svg>
          </div>
          <div class="guide-content">
            <h4>Máy tính (Chrome / Edge)</h4>
            <p>Nhấp vào biểu tượng <strong>Cài đặt</strong> (mũi tên tải xuống hoặc dấu <strong>+</strong>) trên góc phải thanh địa chỉ trình duyệt, sau đó chọn <strong>Cài đặt</strong>.</p>
          </div>
        </div>

        <div class="guide-item">
          <div class="guide-badge android">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <rect x="5" y="2" width="14" height="20" rx="2" ry="2" />
              <line x1="12" y1="18" x2="12.01" y2="18" />
            </svg>
          </div>
          <div class="guide-content">
            <h4>Điện thoại Android (Chrome)</h4>
            <p>Nhấp vào nút menu <strong>(3 chấm)</strong> ở góc trên bên phải, chọn <strong>Cài đặt ứng dụng</strong> hoặc <strong>Thêm vào Màn hình chính</strong>.</p>
          </div>
        </div>

        <div class="guide-item">
          <div class="guide-badge ios">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8" />
              <polyline points="16 6 12 2 8 6" />
              <line x1="12" y1="2" x2="12" y2="15" />
            </svg>
          </div>
          <div class="guide-content">
            <h4>iPhone / iPad (Safari)</h4>
            <p>Nhấn vào biểu tượng <strong>Chia sẻ (Share)</strong> ở thanh công cụ phía dưới Safari, cuộn xuống và chọn <strong>Thêm vào MH chính (Add to Home Screen)</strong>.</p>
          </div>
        </div>
      </div>

      <!-- Footer -->
      <div class="modal-footer">
        <button class="btn-confirm" @click="onClose">Đã hiểu</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background-color: rgba(15, 23, 42, 0.45);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
  padding: 16px;
  animation: fadeIn 0.2s ease-out;
}

.modal-box {
  background: #ffffff;
  border-radius: 20px;
  max-width: 520px;
  width: 100%;
  box-shadow: 0 20px 40px -12px rgba(0, 0, 0, 0.2);
  overflow: hidden;
  animation: slideUp 0.25s cubic-bezier(0.16, 1, 0.3, 1);
}

.modal-header {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px 24px;
  border-bottom: 1px solid #f1f5f9;
  position: relative;
}

.header-icon-wrap {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background-color: #eff6ff;
  color: #2563eb;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.modal-title {
  font-size: 1.125rem;
  font-weight: 700;
  color: #0f172a;
  margin: 0;
}

.modal-subtitle {
  font-size: 0.8125rem;
  color: #64748b;
  margin: 2px 0 0 0;
}

.btn-close {
  position: absolute;
  top: 18px;
  right: 18px;
  background: transparent;
  border: none;
  color: #94a3b8;
  cursor: pointer;
  padding: 6px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s;
}

.btn-close:hover {
  background: #f1f5f9;
  color: #334155;
}

.modal-body {
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.guide-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background-color: #f8fafc;
  border: 1px solid #f1f5f9;
}

.guide-badge {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #dbeafe;
  color: #2563eb;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.guide-badge.android {
  background-color: #dcfce7;
  color: #16a34a;
}

.guide-badge.ios {
  background-color: #ede9fe;
  color: #7c3aed;
}

.guide-content h4 {
  font-size: 0.9375rem;
  font-weight: 600;
  color: #1e293b;
  margin: 0 0 4px 0;
}

.guide-content p {
  font-size: 0.8125rem;
  color: #475569;
  line-height: 1.45;
  margin: 0;
}

.modal-footer {
  padding: 16px 24px;
  background-color: #f8fafc;
  border-top: 1px solid #f1f5f9;
  display: flex;
  justify-content: flex-end;
}

.btn-confirm {
  padding: 10px 24px;
  background-color: #2563eb;
  color: #ffffff;
  border: none;
  border-radius: 10px;
  font-weight: 600;
  font-size: 0.875rem;
  cursor: pointer;
  transition: background-color 0.15s;
}

.btn-confirm:hover {
  background-color: #1d4ed8;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

@keyframes slideUp {
  from { opacity: 0; transform: translateY(12px) scale(0.98); }
  to { opacity: 1; transform: translateY(0) scale(1); }
}
</style>
