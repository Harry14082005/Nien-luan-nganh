<script setup>
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { sendProfileOtp, updateEmail, updatePhone, changePassword } from '@/api/user.api'
import DemoOtpToast from '@/components/common/DemoOtpToast.vue'

const props = defineProps({
  email: {
    type: String,
    default: '',
  },
  phoneNumber: {
    type: String,
    default: '',
  },
})

const emit = defineEmits(['close'])
const authStore = useAuthStore()

// Chế độ chỉnh sửa hiện tại: null | 'email' | 'phone' | 'password'
const activeForm = ref(null)
const loading = ref(false)
const errorMsg = ref('')
const successMsg = ref('')
const otpSent = ref(false)

const newEmail = ref('')
const newPhone = ref('')
const oldPassword = ref('')
const newPassword = ref('')
const confirmNewPassword = ref('')
const otpCode = ref('')

const demoToast = ref({ visible: false, channel: 'SMS_DEMO', target: '', code: '' })

function openForm(mode) {
  activeForm.value = mode
  errorMsg.value = ''
  successMsg.value = ''
  otpSent.value = false
  otpCode.value = ''
  newEmail.value = props.email || ''
  newPhone.value = props.phoneNumber || ''
  oldPassword.value = ''
  newPassword.value = ''
  confirmNewPassword.value = ''
}

function cancelForm() {
  activeForm.value = null
  errorMsg.value = ''
  otpSent.value = false
  otpCode.value = ''
}

async function handleSendOtp() {
  errorMsg.value = ''
  successMsg.value = ''
  let purpose = ''
  let target = null

  if (activeForm.value === 'email') {
    purpose = 'UPDATE_EMAIL'
    target = newEmail.value.trim()
    if (!target) {
      errorMsg.value = 'Vui lòng nhập địa chỉ email mới'
      return
    }
  } else if (activeForm.value === 'phone') {
    purpose = 'UPDATE_PHONE'
    target = newPhone.value.trim()
    if (!target) {
      errorMsg.value = 'Vui lòng nhập số điện thoại mới'
      return
    }
  } else if (activeForm.value === 'password') {
    purpose = 'CHANGE_PASSWORD'
    if (!oldPassword.value || !newPassword.value || !confirmNewPassword.value) {
      errorMsg.value = 'Vui lòng điền đầy đủ thông tin mật khẩu'
      return
    }
    if (newPassword.value.length < 6) {
      errorMsg.value = 'Mật khẩu mới phải từ 6 ký tự trở lên'
      return
    }
    if (newPassword.value !== confirmNewPassword.value) {
      errorMsg.value = 'Mật khẩu xác nhận không khớp'
      return
    }
    if (newPassword.value === oldPassword.value) {
      errorMsg.value = 'Mật khẩu mới không được trùng với mật khẩu hiện tại'
      return
    }
  }

  loading.value = true
  try {
    const res = await sendProfileOtp(
      purpose,
      target,
      activeForm.value === 'password' ? oldPassword.value : null,
    )
    otpSent.value = true
    if (res?.demoOtp) {
      demoToast.value = {
        visible: true,
        channel: res.channel || 'SMS_DEMO',
        target: res.maskedTarget || target || '',
        code: res.demoOtp,
      }
    }
  } catch (err) {
    errorMsg.value = err?.response?.data?.message || 'Không thể gửi mã OTP'
  } finally {
    loading.value = false
  }
}

async function handleSubmitForm() {
  errorMsg.value = ''
  if (!otpCode.value.trim()) {
    errorMsg.value = 'Vui lòng nhập mã OTP'
    return
  }

  loading.value = true
  try {
    if (activeForm.value === 'email') {
      const updated = await updateEmail({
        email: newEmail.value.trim(),
        otpCode: otpCode.value.trim(),
      })
      if (authStore.user && updated) {
        authStore.user = { ...authStore.user, email: updated.email }
        localStorage.setItem('currentUser', JSON.stringify(authStore.user))
      }
      successMsg.value = 'Cập nhật email thành công!'
    } else if (activeForm.value === 'phone') {
      const updated = await updatePhone({
        phoneNumber: newPhone.value.trim(),
        otpCode: otpCode.value.trim(),
      })
      if (authStore.user && updated) {
        authStore.user = { ...authStore.user, phoneNumber: updated.phoneNumber }
        localStorage.setItem('currentUser', JSON.stringify(authStore.user))
      }
      successMsg.value = 'Cập nhật số điện thoại thành công!'
    } else if (activeForm.value === 'password') {
      await changePassword({
        oldPassword: oldPassword.value,
        newPassword: newPassword.value,
        confirmNewPassword: confirmNewPassword.value,
        otpCode: otpCode.value.trim(),
      })
      successMsg.value = 'Đổi mật khẩu thành công!'
    }
    demoToast.value.visible = false
    activeForm.value = null
    otpSent.value = false
    setTimeout(() => {
      successMsg.value = ''
    }, 3500)
  } catch (err) {
    errorMsg.value = err?.response?.data?.message || 'Xác thực OTP thất bại'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal-card">
      <!-- Header -->
      <div class="modal-header">
        <div class="header-left">
          <div class="icon-wrap">
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
              <path d="M7 11V7a5 5 0 0 1 10 0v4" />
            </svg>
          </div>
          <div>
            <h3>Thông tin xác thực</h3>
          </div>
        </div>
        <button class="close-btn" @click="emit('close')" title="Đóng">✕</button>
      </div>

      <!-- Thông báo thành công (hoặc lỗi chung khi không mở form con) -->
      <div v-if="successMsg" class="notice-toast notice-toast--success">
        <span>{{ successMsg }}</span>
      </div>
      <div v-if="errorMsg && !activeForm" class="notice-toast notice-toast--error">
        <span>{{ errorMsg }}</span>
      </div>

      <!-- Body / Các mục thông tin xác thực -->
      <div class="modal-body">
        <!-- Mục 1: Email -->
        <div class="credential-item">
          <div class="cred-left">
            <div class="cred-icon-badge blue">
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z" />
                <polyline points="22,6 12,13 2,6" />
              </svg>
            </div>
            <div class="cred-info">
              <div class="cred-label">Địa chỉ Email</div>
              <div class="cred-val">{{ authStore.user?.email || props.email || 'Chưa thiết lập email' }}</div>
            </div>
          </div>
          <button class="btn-mock" @click="openForm('email')">
            Thay đổi
          </button>
        </div>

        <div v-if="activeForm === 'email'" class="cred-edit-box">
          <input
            v-model="newEmail"
            type="email"
            class="cred-input"
            placeholder="Nhập địa chỉ email mới"
            :disabled="otpSent"
          />
          <input
            v-if="otpSent"
            v-model="otpCode"
            type="text"
            maxlength="6"
            class="cred-input"
            placeholder="Nhập 6 chữ số OTP gửi tới email mới"
          />
          <div v-if="errorMsg" class="notice-toast notice-toast--error notice-inline">
            <span>{{ errorMsg }}</span>
          </div>
          <div class="cred-edit-actions">
            <button type="button" class="btn-cancel-sm" :disabled="loading" @click="cancelForm">Hủy</button>
            <button
              v-if="!otpSent"
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSendOtp"
            >
              {{ loading ? 'Đang gửi...' : 'Gửi mã OTP' }}
            </button>
            <button
              v-else
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSubmitForm"
            >
              {{ loading ? 'Đang lưu...' : 'Xác nhận đổi Email' }}
            </button>
          </div>
        </div>

        <div class="cred-divider"></div>

        <!-- Mục 2: Số điện thoại -->
        <div class="credential-item">
          <div class="cred-left">
            <div class="cred-icon-badge green">
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path
                  d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"
                />
              </svg>
            </div>
            <div class="cred-info">
              <div class="cred-label">Số điện thoại</div>
              <div class="cred-val">{{ authStore.user?.phoneNumber || props.phoneNumber || 'Chưa liên kết số điện thoại' }}</div>
            </div>
          </div>
          <button class="btn-mock" @click="openForm('phone')">
            Thay đổi
          </button>
        </div>

        <div v-if="activeForm === 'phone'" class="cred-edit-box">
          <input
            v-model="newPhone"
            type="text"
            class="cred-input"
            placeholder="Nhập số điện thoại mới (VD: 0912345678)"
            :disabled="otpSent"
          />
          <input
            v-if="otpSent"
            v-model="otpCode"
            type="text"
            maxlength="6"
            class="cred-input"
            placeholder="Nhập 6 chữ số OTP (SMS Demo)"
          />
          <div v-if="errorMsg" class="notice-toast notice-toast--error notice-inline">
            <span>{{ errorMsg }}</span>
          </div>
          <div class="cred-edit-actions">
            <button type="button" class="btn-cancel-sm" :disabled="loading" @click="cancelForm">Hủy</button>
            <button
              v-if="!otpSent"
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSendOtp"
            >
              {{ loading ? 'Đang gửi...' : 'Gửi mã OTP' }}
            </button>
            <button
              v-else
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSubmitForm"
            >
              {{ loading ? 'Đang lưu...' : 'Xác nhận đổi SĐT' }}
            </button>
          </div>
        </div>

        <div class="cred-divider"></div>

        <!-- Mục 3: Mật khẩu -->
        <div class="credential-item">
          <div class="cred-left">
            <div class="cred-icon-badge purple">
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                <path d="M7 11V7a5 5 0 0 1 10 0v4" />
              </svg>
            </div>
            <div class="cred-info">
              <div class="cred-label">Mật khẩu đăng nhập</div>
              <div class="cred-val">••••••••••••</div>
            </div>
          </div>
          <button class="btn-mock" @click="openForm('password')">
            Thay đổi
          </button>
        </div>

        <div v-if="activeForm === 'password'" class="cred-edit-box">
          <input
            v-model="oldPassword"
            type="password"
            class="cred-input"
            placeholder="Mật khẩu hiện tại"
            :disabled="otpSent"
          />
          <input
            v-model="newPassword"
            type="password"
            class="cred-input"
            placeholder="Mật khẩu mới (tối thiểu 6 ký tự)"
            :disabled="otpSent"
          />
          <input
            v-model="confirmNewPassword"
            type="password"
            class="cred-input"
            placeholder="Xác nhận mật khẩu mới"
            :disabled="otpSent"
          />
          <input
            v-if="otpSent"
            v-model="otpCode"
            type="text"
            maxlength="6"
            class="cred-input"
            placeholder="Nhập 6 chữ số OTP"
          />
          <div v-if="errorMsg" class="notice-toast notice-toast--error notice-inline">
            <span>{{ errorMsg }}</span>
          </div>
          <div class="cred-edit-actions">
            <button type="button" class="btn-cancel-sm" :disabled="loading" @click="cancelForm">Hủy</button>
            <button
              v-if="!otpSent"
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSendOtp"
            >
              {{ loading ? 'Đang gửi...' : 'Gửi mã OTP' }}
            </button>
            <button
              v-else
              type="button"
              class="btn-save-sm"
              :disabled="loading"
              @click="handleSubmitForm"
            >
              {{ loading ? 'Đang lưu...' : 'Xác nhận đổi mật khẩu' }}
            </button>
          </div>
        </div>
      </div>

      <DemoOtpToast
        :visible="demoToast.visible"
        :channel="demoToast.channel"
        :target="demoToast.target"
        :code="demoToast.code"
        @close="demoToast.visible = false"
        @fill="(code) => { otpCode = code; demoToast.visible = false }"
      />

      <!-- Footer -->
      <div class="modal-footer">
        <span class="footnote"></span>
        <button class="btn-close-modal" @click="emit('close')">Đóng</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
  font-family: 'Quicksand', sans-serif;
  backdrop-filter: blur(3px);
}

.modal-card {
  width: 520px;
  max-width: 92vw;
  background: #ffffff;
  border-radius: 20px;
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.18);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  animation: modalFadeIn 0.2s ease-out;
}

@keyframes modalFadeIn {
  from {
    opacity: 0;
    transform: translateY(8px) scale(0.98);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20px 24px;
  border-bottom: 1px solid #f1f5f9;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-wrap {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background-color: #eff6ff;
  color: #2563eb;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.modal-header h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #1e293b;
}

.header-desc {
  margin: 2px 0 0 0;
  font-size: 12px;
  color: #64748b;
}

.close-btn {
  background: none;
  border: none;
  font-size: 18px;
  color: #94a3b8;
  cursor: pointer;
  padding: 6px 10px;
  border-radius: 8px;
  transition: all 0.15s ease;
}

.close-btn:hover {
  background: #f1f5f9;
  color: #1e293b;
}

.notice-toast {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 14px 24px 0;
  padding: 10px 14px;
  border-radius: 10px;
  background-color: #eff6ff;
  color: #2563eb;
  font-size: 13px;
  font-weight: 600;
  border: 1px solid #bfdbfe;
}

.modal-body {
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.credential-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
}

.cred-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.cred-icon-badge {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.cred-icon-badge.blue {
  background-color: #eff6ff;
  color: #2563eb;
}

.cred-icon-badge.green {
  background-color: #ecfdf5;
  color: #059669;
}

.cred-icon-badge.purple {
  background-color: #f5f3ff;
  color: #7c3aed;
}

.cred-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.cred-label {
  font-size: 12px;
  color: #64748b;
  font-weight: 600;
}

.cred-val {
  font-size: 14px;
  font-weight: 700;
  color: #1e293b;
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.btn-mock {
  padding: 7px 14px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background-color: #ffffff;
  color: #2563eb;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s ease;
  white-space: nowrap;
  flex-shrink: 0;
}

.btn-mock:hover {
  background-color: #eff6ff;
  border-color: #bfdbfe;
}

.cred-divider {
  height: 1px;
  background-color: #f1f5f9;
}

.modal-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 24px;
  background-color: #f8fafc;
  border-top: 1px solid #f1f5f9;
}

.footnote {
  font-size: 12px;
  color: #94a3b8;
}

.btn-close-modal {
  padding: 8px 18px;
  background-color: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  color: #475569;
  cursor: pointer;
  transition: all 0.15s;
}

.btn-close-modal:hover {
  background-color: #f1f5f9;
}

.notice-toast--success {
  background-color: #ecfdf5;
  color: #15803d;
  border-color: #bbf7d0;
}

.notice-toast--error {
  background-color: #fff1f2;
  color: #be123c;
  border-color: #fecdd3;
}

.notice-toast.notice-inline {
  margin: 0;
  width: 100%;
  box-sizing: border-box;
}

.cred-edit-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 14px;
  margin-top: 8px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
}

.cred-input {
  width: 100%;
  padding: 9px 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  font-family: inherit;
  font-size: 13.5px;
  color: #1e293b;
  background: #ffffff;
  outline: none;
}

.cred-input:focus {
  border-color: #2563eb;
}

.cred-edit-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 4px;
}

.btn-cancel-sm {
  padding: 7px 14px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #475569;
  border-radius: 8px;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.btn-save-sm {
  padding: 7px 14px;
  border: none;
  background: #2563eb;
  color: #ffffff;
  border-radius: 8px;
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}

.btn-save-sm:disabled,
.btn-cancel-sm:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>

