import { createRouter, createWebHistory } from 'vue-router'
import ChatView from '@/views/ChatView.vue'
import ContactsView from '@/views/ContactsView.vue'
import PrivateSpaceView from '@/views/PrivateSpaceView.vue'
import SettingsView from '@/views/SettingsView.vue'
import LoginView from '@/views/LoginView.vue'
import RegisterView from '@/views/RegisterView.vue'
import JoinGroupView from '@/views/JoinGroupView.vue'
import AdminView from '@/views/AdminView.vue'
import { useAuthStore } from '@/stores/auth'
import { initGlobalWebSocket, wsService } from '@/services/websocket'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      redirect: '/login',
    },
    {
      path: '/chat',
      name: 'chat',
      component: ChatView,
    },
    {
      path: '/contacts',
      name: 'contacts',
      component: ContactsView,
    },
    {
      path: '/private-space',
      name: 'private-space',
      component: PrivateSpaceView,
    },
    {
      path: '/settings',
      name: 'settings',
      component: SettingsView,
    },
    {
      path: '/admin',
      name: 'admin',
      component: AdminView,
      meta: { requiresAdmin: true },
    },
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { guestOnly: true },
    },
    {
      path: '/register',
      name: 'register',
      component: RegisterView,
      meta: { guestOnly: true },
    },
    {
      path: '/join/:inviteCode',
      name: 'join-group',
      component: JoinGroupView,
      meta: { allowPublic: true },
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  // Khởi tạo thông tin user nếu đã có token
  if (auth.isLoggedIn) {
    if (!auth.user) {
      await auth.initUser()
    } else {
      // Chạy ngầm cập nhật thông tin mới nhất (tên, role, trạng thái khóa)
      auth.initUser()
    }

    // Đảm bảo WebSocket luôn kết nối và lắng nghe sự kiện tài khoản
    if (auth.accessToken && !wsService.connected && !wsService.connecting) {
      initGlobalWebSocket(auth.accessToken)
    }
  }
  if (to.meta.allowPublic) {
    return true
  }

  const isAdmin = auth.user?.role === 'ADMIN' || auth.user?.role === 'SUPER_ADMIN'

  if (to.meta.guestOnly) {
    if (auth.isLoggedIn) {
      return isAdmin ? { name: 'admin' } : { name: 'chat' }
    }
    return true
  }

  if (!auth.isLoggedIn) {
    return { name: 'login' }
  }

  // Bảo vệ route /admin: chỉ cho phép ADMIN hoặc SUPER_ADMIN truy cập
  if (to.meta.requiresAdmin && !isAdmin) {
    return { name: 'chat' }
  }
})

export default router
