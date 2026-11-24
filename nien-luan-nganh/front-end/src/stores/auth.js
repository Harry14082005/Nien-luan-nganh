import { defineStore } from 'pinia'
import * as authApi from '@/api/auth.api'
import { initGlobalWebSocket, wsService } from '@/services/websocket'
import { useChatStore } from '@/stores/chat'
import { useNotificationStore } from '@/stores/notification'

export const useAuthStore = defineStore('auth', {
  // ███████████████████████████████████████████████████████████████████████████
  // PHẦN 1: STATE & GETTERS (THÔNG TIN USER & TOKEN ĐĂNG NHẬP)
  // ███████████████████████████████████████████████████████████████████████████
  state: () => ({
    user: JSON.parse(localStorage.getItem('currentUser') || 'null'),
    accessToken: localStorage.getItem('accessToken'),
  }),

  getters: {
    isLoggedIn: (s) => !!s.accessToken,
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
      if (this.accessToken) {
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
      return this.user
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
      } catch {}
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
