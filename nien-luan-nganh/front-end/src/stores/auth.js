import { defineStore } from 'pinia'
import * as authApi from '@/api/auth.api'
import { initGlobalWebSocket, wsService } from '@/services/websocket'
import { isTokenExpired, onTokenRefreshed, refreshAccessToken } from '@/services/tokenService'
import { useChatStore } from '@/stores/chat'
import { useNotificationStore } from '@/stores/notification'

// Đăng ký callback khi TokenService làm mới token thành công -> Cập nhật Pinia state
onTokenRefreshed((newToken) => {
  try {
    const authStore = useAuthStore()
    if (authStore && newToken) {
      authStore.accessToken = newToken
    }
  } catch {
    // Bỏ qua nếu Pinia chưa được mount trong lifecycle khởi tạo ban đầu
  }
})

export const useAuthStore = defineStore('auth', {
  // ███████████████████████████████████████████████████████████████████████████
  // PHẦN 1: STATE & GETTERS (THÔNG TIN USER & TOKEN ĐĂNG NHẬP)
  // ███████████████████████████████████████████████████████████████████████████
  state: () => ({
    user: JSON.parse(localStorage.getItem('currentUser') || 'null'),
    accessToken: localStorage.getItem('accessToken'),
  }),

  getters: {
    isLoggedIn: (s) => !!s.accessToken || !!localStorage.getItem('refreshToken'),
    isAdmin: (s) => s.user?.role === 'ADMIN' || s.user?.role === 'SUPER_ADMIN',
    isSuperAdmin: (s) => s.user?.role === 'SUPER_ADMIN',
  },

  // ███████████████████████████████████████████████████████████████████████████
  // PHẦN 2: ACTIONS (LƯU PHIÊN, ĐĂNG NHẬP, ĐĂNG KÝ & ĐĂNG XUẤT)
  // ███████████████████████████████████████████████████████████████████████████
  actions: {
    saveSession(data) {
      if (!data) return
      const accessToken = data.accessToken
      const refreshToken = data.refreshToken
      if (accessToken) {
        localStorage.setItem('accessToken', accessToken)
        this.accessToken = accessToken
      }
      if (refreshToken) {
        localStorage.setItem('refreshToken', refreshToken)
      }
    },

    async initUser() {
      // 1. Kiểm tra nếu accessToken bị thiếu hoặc đã/sắp hết hạn (dưới 60s) nhưng còn refreshToken
      const hasRefreshToken = !!localStorage.getItem('refreshToken')
      if (hasRefreshToken && (!this.accessToken || isTokenExpired(this.accessToken, 60))) {
        try {
          console.log('[AuthStore] Access token sắp/đã hết hạn, tiến hành làm mới token...')
          const newToken = await refreshAccessToken()
          if (newToken) {
            this.accessToken = newToken
          }
        } catch (e) {
          console.warn('[AuthStore] Không thể tự động làm mới token trong initUser:', e)
        }
      }

      // 2. Tải thông tin người dùng nếu chưa có sẵn trong store
      if (this.accessToken && !this.user) {
        try {
          const freshUser = await authApi.getMe()
          if (freshUser) {
            this.user = freshUser
            localStorage.setItem('currentUser', JSON.stringify(this.user))
          }
        } catch (e) {
          console.warn('Lỗi lấy thông tin cá nhân:', e)
          if (e.response?.status === 401 || (e.response?.status === 403 && e.response?.data?.code === 1015)) {
            await this.logout()
          }
        }
      }

      // 3. Khởi tạo kết nối WebSocket STOMP toàn cục nếu chưa kết nối
      if (this.accessToken && !wsService.connected) {
        initGlobalWebSocket(this.accessToken)
      }
      return this.user
    },

    /**
     * Chủ động làm mới phiên làm việc hiện tại
     */
    async refreshSession() {
      try {
        const newToken = await refreshAccessToken()
        if (newToken) {
          this.accessToken = newToken
        }
        return newToken
      } catch (e) {
        console.error('[AuthStore] Lỗi refreshSession:', e)
        throw e
      }
    },

    async login(identifier, password) {
      const chatStore = useChatStore()
      chatStore.resetState()
      const notificationStore = useNotificationStore()
      notificationStore.resetState()
      const data = await authApi.login({ identifier, password })
      this.saveSession(data)
      this.user = data?.user ?? (await authApi.getMe())
      if (this.user) {
        localStorage.setItem('currentUser', JSON.stringify(this.user))
      }
      if (this.accessToken) {
        //Goi de ket noi WS
        initGlobalWebSocket(this.accessToken)
      }
    },

    async register(body) {
      const chatStore = useChatStore()
      chatStore.resetState()
      const notificationStore = useNotificationStore()
      notificationStore.resetState()
      const data = await authApi.register(body)
      this.saveSession(data)
      this.user = data?.user ?? (await authApi.getMe())
      if (this.user) {
        localStorage.setItem('currentUser', JSON.stringify(this.user))
      }
      if (this.accessToken) {
        initGlobalWebSocket(this.accessToken)
      }
    },

    async logout() {
      try {
        await authApi.logout(localStorage.getItem('refreshToken'))
      } catch { }
      wsService.disconnect()
      localStorage.clear()
      this.$reset()
      const chatStore = useChatStore()
      chatStore.resetState()
      const notificationStore = useNotificationStore()
      notificationStore.resetState()
    },
  },
})
