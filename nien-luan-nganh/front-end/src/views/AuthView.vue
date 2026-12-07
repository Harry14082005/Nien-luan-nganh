<script setup>
/**
 * [RESPONSIVE] Component AuthView hợp nhất Đăng nhập & Đăng ký thành 1 form 2 trạng thái
 * - Giữ nguyên kích thước ngang (.auth-card) và logo feam. cố định góc trên bên trái (Tablet & Mobile)
 * - Trượt mượt thanh chọn tab (.tab-slider) + hiệu ứng morph (opacity + blur + height transition) giữa 2 form
 */
import { ref, computed, watch, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { sendAuthOtp, forgotPassword } from '@/api/auth.api'

import AuthSidebar from '@/components/common/AuthSidebar.vue'
import DemoOtpToast from '@/components/common/DemoOtpToast.vue'
import IconUser from '@/components/icons/IconUser.vue'
import IconMail from '@/components/icons/IconMail.vue'
import IconLock from '@/components/icons/IconLock.vue'
import IconEye from '@/components/icons/IconEye.vue'
import IconEyeOff from '@/components/icons/IconEyeOff.vue'
import IconArrowRight from '@/components/icons/IconArrowRight.vue'

window.__isBannedHandling = false

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

// Trạng thái hiện tại: 'login' | 'register'
const mode = ref(route.path === '/register' ? 'register' : 'login')
watch(
  () => route.path,
  (path) => {
    mode.value = path === '/register' ? 'register' : 'login'
    errorMessage.value = ''
  },
)

const isRegister = computed(() => mode.value === 'register')

function switchMode(targetMode) {
  if (mode.value === targetMode) return
  mode.value = targetMode
  errorMessage.value = ''
  const targetPath = targetMode === 'register' ? '/register' : '/login'
  if (route.path !== targetPath) {
    router.replace({ path: targetPath, query: route.query })
  }
}

// ===== State dùng chung / riêng cho Login & Register =====
const errorMessage = ref('')
const loading = ref(false)

// Login fields
const loginEmailOrPhone = ref('')
const loginPassword = ref('')
const rememberMe = ref(false)
const showLoginPassword = ref(false)

// Register fields
const fullName = ref('')
const gender = ref('male')
const regEmailOrPhone = ref('')
const regPassword = ref('')
const confirmPassword = ref('')
const showRegPassword = ref(false)
const showConfirmPassword = ref(false)

// ===== State OTP cho Đăng ký & Quên mật khẩu =====
const regOtpStep = ref(false)
const regOtpCode = ref('')
const regOtpChannel = ref('')
const regOtpMaskedTarget = ref('')
const regResendSec = ref(0)
let regResendTimer = null

const showForgotModal = ref(false)
const forgotStep = ref(1)
const forgotIdentifier = ref('')
const forgotOtpCode = ref('')
const forgotNewPassword = ref('')
const forgotConfirmPassword = ref('')
const forgotError = ref('')
const forgotSuccess = ref('')
const forgotLoading = ref(false)
const forgotMaskedTarget = ref('')
const forgotResendSec = ref(0)
let forgotTimer = null

const demoToast = ref({ visible: false, channel: 'SMS_DEMO', target: '', code: '', mode: 'register' })

function startRegTimer() {
  if (regResendTimer) clearInterval(regResendTimer)
  regResendSec.value = 30
  regResendTimer = setInterval(() => {
    regResendSec.value--
    if (regResendSec.value <= 0) {
      clearInterval(regResendTimer)
      regResendTimer = null
    }
  }, 1000)
}

function startForgotTimer() {
  if (forgotTimer) clearInterval(forgotTimer)
  forgotResendSec.value = 30
  forgotTimer = setInterval(() => {
    forgotResendSec.value--
    if (forgotResendSec.value <= 0) {
      clearInterval(forgotTimer)
      forgotTimer = null
    }
  }, 1000)
}

function openForgotModal() {
  forgotStep.value = 1
  forgotIdentifier.value = loginEmailOrPhone.value.trim()
  forgotOtpCode.value = ''
  forgotNewPassword.value = ''
  forgotConfirmPassword.value = ''
  forgotError.value = ''
  forgotSuccess.value = ''
  showForgotModal.value = true
}

async function handleSendForgotOtp() {
  forgotError.value = ''
  const target = forgotIdentifier.value.trim()
  if (!target) {
    forgotError.value = 'Vui lòng nhập Email hoặc Số điện thoại'
    return
  }
  forgotLoading.value = true
  try {
    const res = await sendAuthOtp(target, 'FORGOT_PASSWORD')
    forgotMaskedTarget.value = res?.maskedTarget || target
    forgotStep.value = 2
    startForgotTimer()
    if (res?.demoOtp) {
      demoToast.value = {
        visible: true,
        channel: res.channel || 'SMS_DEMO',
        target: res.maskedTarget || target,
        code: res.demoOtp,
        mode: 'forgot',
      }
    }
  } catch (err) {
    forgotError.value = err.response?.data?.message || 'Không thể gửi mã OTP'
  } finally {
    forgotLoading.value = false
  }
}

async function handleResetPassword() {
  forgotError.value = ''
  if (!forgotOtpCode.value.trim()) {
    forgotError.value = 'Vui lòng nhập mã OTP'
    return
  }
  if (forgotNewPassword.value.length < 6) {
    forgotError.value = 'Mật khẩu mới phải từ 6 ký tự trở lên'
    return
  }
  if (forgotNewPassword.value !== forgotConfirmPassword.value) {
    forgotError.value = 'Mật khẩu xác nhận không khớp'
    return
  }
  forgotLoading.value = true
  try {
    await forgotPassword({
      identifier: forgotIdentifier.value.trim(),
      otpCode: forgotOtpCode.value.trim(),
      newPassword: forgotNewPassword.value,
      confirmPassword: forgotConfirmPassword.value,
    })
    demoToast.value.visible = false
    forgotSuccess.value = 'Đặt lại mật khẩu thành công! Bạn có thể đăng nhập ngay.'
    setTimeout(() => {
      showForgotModal.value = false
    }, 1500)
  } catch (err) {
    forgotError.value = err.response?.data?.message || 'Không thể đặt lại mật khẩu'
  } finally {
    forgotLoading.value = false
  }
}

onUnmounted(() => {
  if (regResendTimer) clearInterval(regResendTimer)
  if (forgotTimer) clearInterval(forgotTimer)
})

// ===== Xử lý Đăng nhập =====
async function handleLogin() {
  errorMessage.value = ''
  if (!loginEmailOrPhone.value.trim() || !loginPassword.value) {
    errorMessage.value = 'Vui lòng nhập email/số điện thoại và mật khẩu'
    return
  }

  loading.value = true
  try {
    await auth.login(loginEmailOrPhone.value.trim(), loginPassword.value)
    const role = auth.user?.role
    if (role === 'ADMIN' || role === 'SUPER_ADMIN') {
      router.push('/admin')
    } else {
      const redirectUrl = route.query.redirect || '/chat'
      router.push(redirectUrl)
    }
  } catch (err) {
    console.error('Lỗi đăng nhập:', err)
    errorMessage.value =
      err.response?.data?.message ||
      err.message ||
      'Không thể kết nối tới máy chủ, vui lòng thử lại'
  } finally {
    loading.value = false
  }
}

// ===== Xử lý Đăng ký =====
function validateRegister() {
  const name = fullName.value.trim()
  if (name.length < 2 || name.length > 50) return 'Họ và tên phải từ 2 đến 50 ký tự'

  const identifier = regEmailOrPhone.value.trim().replace(/\s/g, '')
  if (!identifier) return 'Vui lòng nhập email hoặc số điện thoại'

  const emailRegex = /^[A-Za-z0-9]+([._%+-]?[A-Za-z0-9]+)*@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+$/
  const phoneRegex = /^\+?[0-9]{7,15}$/
  if (!emailRegex.test(identifier) && !phoneRegex.test(identifier)) {
    return 'Email hoặc số điện thoại không đúng định dạng'
  }

  if (regPassword.value.length < 6) return 'Mật khẩu phải có ít nhất 6 ký tự'
  if (regPassword.value !== confirmPassword.value) return 'Mật khẩu xác nhận không khớp'
  return ''
}

async function requestRegisterOtp() {
  errorMessage.value = validateRegister()
  if (errorMessage.value) return

  loading.value = true
  try {
    const res = await sendAuthOtp(regEmailOrPhone.value.trim(), 'REGISTER')
    regOtpChannel.value = res?.channel || 'EMAIL'
    regOtpMaskedTarget.value = res?.maskedTarget || regEmailOrPhone.value.trim()
    regOtpStep.value = true
    startRegTimer()
    if (res?.demoOtp) {
      demoToast.value = {
        visible: true,
        channel: res.channel || 'SMS_DEMO',
        target: res.maskedTarget || regEmailOrPhone.value.trim(),
        code: res.demoOtp,
        mode: 'register',
      }
    }
  } catch (err) {
    console.error('Lỗi gửi OTP đăng ký:', err)
    errorMessage.value =
      err.response?.data?.message || err.message || 'Không thể gửi mã OTP, vui lòng thử lại'
  } finally {
    loading.value = false
  }
}

async function handleRegister() {
  if (!regOtpStep.value) {
    await requestRegisterOtp()
    return
  }

  errorMessage.value = ''
  if (!regOtpCode.value.trim()) {
    errorMessage.value = 'Vui lòng nhập mã xác thực OTP'
    return
  }

  const body = {
    username: fullName.value.trim(),
    identifier: regEmailOrPhone.value.trim(),
    password: regPassword.value,
    confirmPassword: confirmPassword.value,
    gender: gender.value.toUpperCase(),
    preferredLanguage: 'vi',
    otpCode: regOtpCode.value.trim(),
  }

  loading.value = true
  try {
    await auth.register(body)
    demoToast.value.visible = false
    router.push('/chat')
  } catch (err) {
    console.error('Lỗi đăng ký:', err)
    errorMessage.value =
      err.response?.data?.message || err.message || 'Không thể kết nối tới máy chủ, vui lòng thử lại'
  } finally {
    loading.value = false
  }
}

// ===== [RESPONSIVE] Animation thay đổi chiều cao mượt cho container form (Morph Height) =====
const formStageRef = ref(null)

function onBeforeLeave(el) {
  if (!formStageRef.value) return
  formStageRef.value.style.height = `${el.offsetHeight}px`
}

function onEnter(el) {
  if (!formStageRef.value) return
  const targetHeight = el.scrollHeight
  requestAnimationFrame(() => {
    if (formStageRef.value) {
      formStageRef.value.style.height = `${targetHeight}px`
    }
  })
}

function onAfterEnter() {
  if (!formStageRef.value) return
  formStageRef.value.style.height = 'auto'
}
</script>

<template>
  <div class="auth-page">
    <AuthSidebar />

    <main class="auth-main">
      <div class="auth-card">
        <!-- [RESPONSIVE] Logo cố định góc trên bên trái trên Tablet & Mobile, không tham gia animation form -->
        <div class="auth-mobile-brand">feam.</div>

        <!-- Header văn bản (ẩn trên Mobile ở chế độ Đăng ký để gọn trong 1 trang) -->
        <div class="auth-header-texts" :class="{ 'hide-on-mobile-register': isRegister }">
          <p class="auth-label">{{ isRegister ? 'BẮT ĐẦU CÙNG FEAM' : 'CHÀO MỪNG TRỞ LẠI' }}</p>
          <h2 class="auth-title">{{ isRegister ? 'Tạo tài khoản' : 'Đăng nhập' }}</h2>
        </div>

        <!-- Thanh Tab có slider trượt mượt giữa 2 trạng thái -->
        <div class="auth-tabs" :class="{ 'is-register': isRegister }">
          <span class="tab-slider" aria-hidden="true"></span>
          <button
            id="tab-login"
            type="button"
            class="tab"
            :class="{ active: !isRegister }"
            @click="switchMode('login')"
          >
            Đăng nhập
          </button>
          <button
            id="tab-register"
            type="button"
            class="tab"
            :class="{ active: isRegister }"
            @click="switchMode('register')"
          >
            Đăng ký
          </button>
        </div>

        <!-- Container morph chiều cao + hiệu ứng blur/fade giữa 2 trạng thái form -->
        <div ref="formStageRef" class="auth-form-stage">
          <Transition
            name="form-morph"
            mode="out-in"
            @before-leave="onBeforeLeave"
            @enter="onEnter"
            @after-enter="onAfterEnter"
          >
            <!-- FORM 1: ĐĂNG NHẬP -->
            <form
              v-if="!isRegister"
              key="login"
              class="auth-form"
              @submit.prevent="handleLogin"
            >
              <div class="field-group">
                <label class="field-label">Email hoặc số điện thoại</label>
                <div class="input-wrapper">
                  <IconMail :size="16" class="input-icon" />
                  <input
                    id="login-email"
                    v-model="loginEmailOrPhone"
                    type="text"
                    class="auth-input"
                    placeholder="Email hoặc số điện thoại"
                  />
                </div>
              </div>

              <div class="field-group">
                <label class="field-label">Mật khẩu</label>
                <div class="input-wrapper">
                  <IconLock :size="16" class="input-icon" />
                  <input
                    id="login-password"
                    v-model="loginPassword"
                    :type="showLoginPassword ? 'text' : 'password'"
                    class="auth-input"
                    placeholder="Nhập mật khẩu"
                  />
                  <button
                    type="button"
                    class="toggle-pw"
                    @click="showLoginPassword = !showLoginPassword"
                  >
                    <IconEye v-if="!showLoginPassword" :size="16" />
                    <IconEyeOff v-else :size="16" />
                  </button>
                </div>
              </div>

              <div class="form-row">
                <label class="checkbox-label">
                  <input id="login-remember" v-model="rememberMe" type="checkbox" />
                  <span>Ghi nhớ đăng nhập</span>
                </label>
                <a href="#" class="forgot-link" @click.prevent="openForgotModal">Quên mật khẩu?</a>
              </div>

              <p v-if="errorMessage" class="form-error">{{ errorMessage }}</p>

              <button id="login-submit" type="submit" class="btn-primary" :disabled="loading">
                {{ loading ? 'Đang đăng nhập...' : 'Đăng nhập vào' }}
                <IconArrowRight v-if="!loading" :size="16" />
              </button>
            </form>

            <!-- FORM 2: ĐĂNG KÝ -->
            <form
              v-else
              key="register"
              class="auth-form"
              novalidate
              @submit.prevent="handleRegister"
            >
              <template v-if="!regOtpStep">
                <div class="field-group">
                  <label class="field-label">Họ và tên</label>
                  <div class="input-wrapper">
                    <IconUser :size="16" class="input-icon" />
                    <input
                      id="register-fullname"
                      v-model="fullName"
                      type="text"
                      class="auth-input"
                      placeholder="Tên người dùng"
                    />
                  </div>
                </div>

                <div class="field-group">
                  <label class="field-label">Giới tính</label>
                  <div class="gender-group">
                    <button
                      id="gender-male"
                      type="button"
                      :class="['gender-btn', { active: gender === 'male' }]"
                      @click="gender = 'male'"
                    >
                      Nam
                    </button>
                    <button
                      id="gender-female"
                      type="button"
                      :class="['gender-btn', { active: gender === 'female' }]"
                      @click="gender = 'female'"
                    >
                      Nữ
                    </button>
                  </div>
                </div>

                <div class="field-group">
                  <label class="field-label">Email hoặc số điện thoại</label>
                  <div class="input-wrapper">
                    <IconMail :size="16" class="input-icon" />
                    <input
                      id="register-email"
                      v-model="regEmailOrPhone"
                      type="text"
                      class="auth-input"
                      placeholder="Email hoặc số điện thoại"
                    />
                  </div>
                </div>

                <div class="field-group">
                  <label class="field-label">Mật khẩu</label>
                  <div class="input-wrapper">
                    <IconLock :size="16" class="input-icon" />
                    <input
                      id="register-password"
                      v-model="regPassword"
                      :type="showRegPassword ? 'text' : 'password'"
                      class="auth-input"
                      placeholder="Tối thiểu 6 ký tự"
                    />
                    <button
                      type="button"
                      class="toggle-pw"
                      @click="showRegPassword = !showRegPassword"
                    >
                      <IconEye v-if="!showRegPassword" :size="16" />
                      <IconEyeOff v-else :size="16" />
                    </button>
                  </div>
                </div>

                <div class="field-group">
                  <label class="field-label">Xác nhận mật khẩu</label>
                  <div class="input-wrapper">
                    <IconLock :size="16" class="input-icon" />
                    <input
                      id="register-confirm-password"
                      v-model="confirmPassword"
                      :type="showConfirmPassword ? 'text' : 'password'"
                      class="auth-input"
                      placeholder="Nhập lại mật khẩu"
                    />
                    <button
                      type="button"
                      class="toggle-pw"
                      @click="showConfirmPassword = !showConfirmPassword"
                    >
                      <IconEye v-if="!showConfirmPassword" :size="16" />
                      <IconEyeOff v-else :size="16" />
                    </button>
                  </div>
                </div>
              </template>

              <template v-else>
                <div class="otp-info-box">
                  <p class="otp-info-text">
                    Mã xác thực 6 số đã được gửi tới <strong>{{ regOtpMaskedTarget }}</strong>
                    <span v-if="regOtpChannel === 'SMS_DEMO'"> (Chế độ SMS Demo)</span>.
                  </p>
                </div>
                <div class="field-group">
                  <label class="field-label">Mã xác thực OTP</label>
                  <div class="input-wrapper">
                    <IconLock :size="16" class="input-icon" />
                    <input
                      id="register-otp"
                      v-model="regOtpCode"
                      type="text"
                      maxlength="6"
                      class="auth-input otp-input"
                      placeholder="Nhập 6 chữ số OTP"
                    />
                  </div>
                </div>
                <div class="otp-actions-row">
                  <button
                    type="button"
                    class="otp-link-btn"
                    @click="regOtpStep = false; errorMessage = ''"
                  >
                    ← Quay lại sửa thông tin
                  </button>
                  <button
                    type="button"
                    class="otp-link-btn"
                    :disabled="regResendSec > 0 || loading"
                    @click="requestRegisterOtp"
                  >
                    {{ regResendSec > 0 ? `Gửi lại (${regResendSec}s)` : 'Gửi lại mã OTP' }}
                  </button>
                </div>
              </template>

              <p v-if="errorMessage" class="form-error">{{ errorMessage }}</p>

              <button id="register-submit" type="submit" class="btn-primary" :disabled="loading">
                {{
                  loading
                    ? (regOtpStep ? 'Đang tạo tài khoản...' : 'Đang gửi mã OTP...')
                    : (regOtpStep ? 'Xác nhận & Tạo tài khoản' : 'Tiếp tục (Nhận mã OTP)')
                }}
                <IconArrowRight v-if="!loading" :size="16" />
              </button>
            </form>
          </Transition>
        </div>
      </div>
    </main>

    <!-- Modal Quên mật khẩu -->
    <div v-if="showForgotModal" class="forgot-backdrop" @click.self="showForgotModal = false">
      <div class="forgot-modal">
        <div class="forgot-modal-header">
          <h3>Quên mật khẩu</h3>
          <button type="button" class="forgot-close" @click="showForgotModal = false">✕</button>
        </div>

        <p v-if="forgotSuccess" class="forgot-success">{{ forgotSuccess }}</p>
        <template v-else>
          <div v-if="forgotStep === 1" class="forgot-body">
            <p class="forgot-desc">Nhập Email hoặc Số điện thoại đã đăng ký để nhận mã xác thực OTP.</p>
            <input
              v-model="forgotIdentifier"
              type="text"
              class="auth-input forgot-input"
              placeholder="Email hoặc số điện thoại"
            />
            <p v-if="forgotError" class="form-error">{{ forgotError }}</p>
            <button
              type="button"
              class="btn-primary"
              :disabled="forgotLoading"
              @click="handleSendForgotOtp"
            >
              {{ forgotLoading ? 'Đang gửi OTP...' : 'Gửi mã OTP' }}
            </button>
          </div>

          <div v-else class="forgot-body">
            <p class="forgot-desc">
              Mã OTP đã gửi tới <strong>{{ forgotMaskedTarget }}</strong>.
            </p>
            <input
              v-model="forgotOtpCode"
              type="text"
              maxlength="6"
              class="auth-input forgot-input otp-input"
              placeholder="Nhập 6 chữ số OTP"
            />
            <input
              v-model="forgotNewPassword"
              type="password"
              class="auth-input forgot-input"
              placeholder="Mật khẩu mới (tối thiểu 6 ký tự)"
            />
            <input
              v-model="forgotConfirmPassword"
              type="password"
              class="auth-input forgot-input"
              placeholder="Xác nhận mật khẩu mới"
            />
            <div class="otp-actions-row">
              <button type="button" class="otp-link-btn" @click="forgotStep = 1; forgotError = ''">
                ← Đổi Email/SĐT
              </button>
              <button
                type="button"
                class="otp-link-btn"
                :disabled="forgotResendSec > 0 || forgotLoading"
                @click="handleSendForgotOtp"
              >
                {{ forgotResendSec > 0 ? `Gửi lại (${forgotResendSec}s)` : 'Gửi lại OTP' }}
              </button>
            </div>
            <p v-if="forgotError" class="form-error">{{ forgotError }}</p>
            <button
              type="button"
              class="btn-primary"
              :disabled="forgotLoading"
              @click="handleResetPassword"
            >
              {{ forgotLoading ? 'Đang xử lý...' : 'Đặt lại mật khẩu' }}
            </button>
          </div>
        </template>
      </div>
    </div>

    <DemoOtpToast
      :visible="demoToast.visible"
      :channel="demoToast.channel"
      :target="demoToast.target"
      :code="demoToast.code"
      @close="demoToast.visible = false"
      @fill="(code) => {
        if (demoToast.mode === 'forgot') forgotOtpCode = code
        else regOtpCode = code
        demoToast.visible = false
      }"
    />
  </div>
</template>

<style scoped>

.auth-page {
  display: grid;
  grid-template-columns: 460px 1fr;
  min-height: 100dvh;
  font-family: 'Quicksand', sans-serif;
  background: #ffffff;
}

.auth-main {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
  overflow-y: auto;
}

/* Chiều rộng cố định, không co giãn ngang khi chuyển đổi trạng thái */
.auth-card {
  width: 100%;
  max-width: 400px;
}

.auth-label {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: #4263eb;
  margin: 0 0 6px;
}

.auth-title {
  font-size: 28px;
  font-weight: 700;
  color: #111827;
  margin: 0 0 24px;
}

/* ===== Thanh Tab & Slider trượt mượt ===== */
.auth-tabs {
  position: relative;
  display: grid;
  grid-template-columns: 1fr 1fr;
  background: #f3f4f6;
  border-radius: 10px;
  padding: 4px;
  margin-bottom: 24px;
}

.tab-slider {
  position: absolute;
  top: 4px;
  left: 4px;
  width: calc(50% - 4px);
  height: calc(100% - 8px);
  background: #ffffff;
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.08);
  transform: translateX(0);
  transition: transform 0.42s cubic-bezier(0.22, 1, 0.36, 1);
  z-index: 0;
}

.auth-tabs.is-register .tab-slider {
  transform: translateX(100%);
}

.tab {
  position: relative;
  z-index: 1;
  padding: 10px;
  border: none;
  background: transparent;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  color: #6b7280;
  cursor: pointer;
  transition: color 0.3s ease;
}

.tab.active {
  color: #2563eb;
}

/* ===== Container Morphing Chiều Cao & Hiệu Ứng Blur/Fade ===== */
.auth-form-stage {
  overflow: hidden;
  transition: height 0.42s cubic-bezier(0.22, 1, 0.36, 1);
}

.form-morph-enter-active,
.form-morph-leave-active {
  transition:
    opacity 0.22s ease,
    filter 0.24s ease,
    transform 0.26s cubic-bezier(0.22, 1, 0.36, 1);
}

.form-morph-leave-to {
  opacity: 0;
  filter: blur(4px);
  transform: translateY(-6px);
}

.form-morph-enter-from {
  opacity: 0;
  filter: blur(4px);
  transform: translateY(8px);
}

.auth-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.field-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label {
  font-size: 13px;
  font-weight: 600;
  color: #374151;
}

.input-wrapper {
  position: relative;
  display: flex;
  align-items: center;
}

.input-icon {
  position: absolute;
  left: 14px;
  color: #9ca3af;
  pointer-events: none;
}

.auth-input {
  width: 100%;
  padding: 12px 40px 12px 40px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #f9fafb;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #111827;
  outline: none;
  transition: border-color 0.2s, background-color 0.2s, box-shadow 0.2s;
}

.auth-input:focus {
  border-color: #4263eb;
  background: #ffffff;
  box-shadow: 0 0 0 3px rgba(66, 99, 235, 0.1);
}

.toggle-pw {
  position: absolute;
  right: 12px;
  border: none;
  background: transparent;
  color: #9ca3af;
  cursor: pointer;
  display: flex;
  align-items: center;
  padding: 4px;
}

.gender-group {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.gender-btn {
  padding: 11px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #ffffff;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  color: #4b5563;
  cursor: pointer;
  transition: all 0.2s ease;
}

.gender-btn.active {
  border-color: #4263eb;
  background: #eff6ff;
  color: #2563eb;
}

.form-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
}

.checkbox-label {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #4b5563;
  cursor: pointer;
}

.forgot-link {
  color: #4263eb;
  font-weight: 600;
  text-decoration: none;
}

.btn-primary {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 13px;
  background: #4263eb;
  color: #ffffff;
  border: none;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s, transform 0.1s;
  width: 100%;
}

.btn-primary:hover:not(:disabled) {
  background: #3451d1;
}

.btn-primary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.form-error {
  margin: 0;
  padding: 10px 14px;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 8px;
  color: #dc2626;
  font-size: 13px;
  font-weight: 500;
}

/* [RESPONSIVE] Tablet & Mobile (<= 1024px): ẩn AuthSidebar, giữ chiều rộng form cố định */
@media (max-width: 1024px) {
  .auth-page {
    grid-template-columns: 1fr;
  }

  .auth-page :deep(.auth-sidebar) {
    display: none;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): gom gọn padding dọc để form Đăng ký vừa khít 1 màn hình điện thoại */
@media (max-width: 767px) {
  .auth-main {
    padding: 56px 20px 16px;
  }

  .auth-title {
    font-size: 22px;
    margin-bottom: 12px;
  }

  .auth-tabs {
    margin-bottom: 12px;
  }

  .auth-form {
    gap: 10px;
  }

  .field-group {
    gap: 4px;
  }

  .field-label {
    font-size: 12.5px;
  }

  .auth-input {
    padding-top: 9px;
    padding-bottom: 9px;
    font-size: 13.5px;
  }

  .gender-btn {
    padding: 9px;
    font-size: 13.5px;
  }

  .btn-primary {
    padding: 11px;
    font-size: 14.5px;
  }
}

.otp-info-box {
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  border-radius: 10px;
  padding: 12px 14px;
}

.otp-info-text {
  margin: 0;
  font-size: 13.5px;
  color: #1e3a8a;
  line-height: 1.5;
}

.otp-input {
  letter-spacing: 4px;
  font-weight: 700;
}

.otp-actions-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.otp-link-btn {
  border: none;
  background: transparent;
  color: #2563eb;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  padding: 0;
}

.otp-link-btn:disabled {
  color: #94a3b8;
  cursor: not-allowed;
}

.forgot-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.5);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
  padding: 16px;
}

.forgot-modal {
  width: 100%;
  max-width: 400px;
  background: #ffffff;
  border-radius: 16px;
  padding: 22px 24px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.2);
}

.forgot-modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.forgot-modal-header h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #1e293b;
}

.forgot-close {
  border: none;
  background: transparent;
  font-size: 16px;
  color: #64748b;
  cursor: pointer;
}

.forgot-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.forgot-desc {
  margin: 0;
  font-size: 13.5px;
  color: #475569;
  line-height: 1.5;
}

.forgot-input {
  padding-left: 14px !important;
}

.forgot-success {
  margin: 8px 0 0;
  padding: 12px;
  border-radius: 10px;
  background: #ecfdf5;
  color: #15803d;
  font-size: 13.5px;
  font-weight: 600;
}
</style>

