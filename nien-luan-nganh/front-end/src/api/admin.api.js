import { http } from './http'

/**
 * =============================================================================
 * API: ADMIN QUẢN TRỊ HỆ THỐNG
 * =============================================================================
 * Thiết kế theo chuẩn RESTful. Mỗi hàm gọi đến backend endpoint tương ứng.
 * Nếu backend chưa sẵn sàng (404/500/Network error), hàm sẽ fallback về
 * dữ liệu giả lập (mock data) chuẩn xác theo UI design, giúp frontend hoạt động
 * mượt mà ngay lập tức và tự động kết nối khi backend hoàn thiện.
 */

// Mock data cho Tổng quan
const MOCK_OVERVIEW_STATS = {
  totalUsers: '2.438',
  totalUsersTrend: '+12.8% so với tháng trước',
  todayMessages: '12.847',
  todayMessagesTrend: '+8.2% trong 24 giờ',
  activeUsers: '386',
  activeUsersSub: '15.8% tổng người dùng',
  apiUptime: '99,98%',
  apiUptimeSub: 'Ổn định trong 30 ngày',
}

const MOCK_RECENT_USERS = [
  { id: 1, name: 'Nguyễn Hoàng Nam', email: 'nam@bluespace.vn', role: 'SUPER_ADMIN', roleLabel: 'Super Admin', status: 'ACTIVE', statusLabel: 'Hoạt động', initials: 'HN' },
  { id: 2, name: 'Minh Anh', email: 'minhanh@bluespace.vn', role: 'MEMBER', roleLabel: 'Member', status: 'ACTIVE', statusLabel: 'Hoạt động', initials: 'MA' },
  { id: 3, name: 'Quang Huy', email: 'quanghuy@bluespace.vn', role: 'MEMBER', roleLabel: 'Member', status: 'ACTIVE', statusLabel: 'Hoạt động', initials: 'QH' },
  { id: 4, name: 'Linh Nguyễn', email: 'linhnguyen@bluespace.vn', role: 'MEMBER', roleLabel: 'Member', status: 'LOCKED', statusLabel: 'Đã khóa', initials: 'LN' },
  { id: 5, name: 'Bảo Phạm', email: 'baopham@bluespace.vn', role: 'ADMIN', roleLabel: 'Admin', status: 'ACTIVE', statusLabel: 'Hoạt động', initials: 'BP' },
]

const MOCK_MESSAGE_TRAFFIC_7D = [
  { label: 'T2', count: 11000 },
  { label: 'T3', count: 16000 },
  { label: 'T4', count: 12500 },
  { label: 'T5', count: 17500 },
  { label: 'T6', count: 15000 },
  { label: 'T7', count: 19500 },
  { label: 'CN', count: 18200 },
]

const MOCK_MESSAGE_TRAFFIC_30D = Array.from({ length: 30 }, (_, i) => ({
  label: `${i + 1}`,
  count: Math.floor(10000 + Math.random() * 12000),
}))

const MOCK_SYSTEM_ALERTS = [
  {
    id: 1,
    type: 'error',
    title: 'Tỷ lệ lỗi API tăng 2.4%',
    subtitle: 'Authentication · 8 phút trước',
    badge: 'Khẩn cấp',
  },
  {
    id: 2,
    type: 'warning',
    title: 'Đăng nhập bất thường được phát hiện',
    subtitle: 'IP mới từ Singapore · 24 phút trước',
    badge: 'Cảnh báo',
  },
  {
    id: 3,
    type: 'info',
    title: '2 báo cáo vi phạm mới',
    subtitle: 'Nội dung trò chuyện · 1 giờ trước',
    badge: 'Thông báo',
  },
]

const MOCK_API_STATUS = {
  isOnline: true,
  statusText: 'Trực tuyến',
  responseTime: '124 ms',
  callsToday: '1.28M',
  successRate: '99.97%',
}

const MOCK_USERS_LIST = [
  {
    id: 'u1',
    name: 'Minh Anh',
    email: 'minhanh@bluespace.vn',
    title: 'Product Designer',
    role: 'MEMBER',
    status: 'ACTIVE',
    joinedAt: '15 thg 3, 2025',
    lastActive: '5 phút trước',
    initials: 'MA',
  },
  {
    id: 'u2',
    name: 'Quang Huy',
    email: 'quanghuy@bluespace.vn',
    title: 'Frontend Developer',
    role: 'MEMBER',
    status: 'ACTIVE',
    joinedAt: '15 thg 3, 2025',
    lastActive: '18 phút trước',
    initials: 'QH',
  },
  {
    id: 'u3',
    name: 'Linh Nguyễn',
    email: 'linhnguyen@bluespace.vn',
    title: 'Marketing Lead',
    role: 'MEMBER',
    status: 'LOCKED',
    joinedAt: '08 thg 3, 2025',
    lastActive: '2 ngày trước',
    initials: 'LN',
  },
  {
    id: 'u4',
    name: 'Thảo Vũ',
    email: 'thaovu@bluespace.vn',
    title: 'Content Creator',
    role: 'MEMBER',
    status: 'ACTIVE',
    joinedAt: '26 thg 2, 2025',
    lastActive: 'Hôm qua',
    initials: 'TV',
  },
  {
    id: 'u5',
    name: 'An Trần',
    email: 'antran@bluespace.vn',
    title: 'UI Designer',
    role: 'MEMBER',
    status: 'ACTIVE',
    joinedAt: '21 thg 2, 2025',
    lastActive: '8 giờ trước',
    initials: 'AT',
  },
  {
    id: 'u6',
    name: 'Nguyễn Hoàng Nam',
    email: 'nam@bluespace.vn',
    title: 'System Architect',
    role: 'SUPER_ADMIN',
    status: 'ACTIVE',
    joinedAt: '01 thg 1, 2025',
    lastActive: 'Vừa xong',
    initials: 'HN',
  },
  {
    id: 'u7',
    name: 'Bảo Phạm',
    email: 'baopham@bluespace.vn',
    title: 'DevOps Engineer',
    role: 'ADMIN',
    status: 'ACTIVE',
    joinedAt: '10 thg 1, 2025',
    lastActive: '1 giờ trước',
    initials: 'BP',
  },
  {
    id: 'u8',
    name: 'Mai Phương',
    email: 'maiphuong@bluespace.vn',
    title: 'Security Specialist',
    role: 'ADMIN',
    status: 'ACTIVE',
    joinedAt: '12 thg 2, 2025',
    lastActive: '3 giờ trước',
    initials: 'MP',
  },
]

const MOCK_SERVICES = [
  { name: 'Chat Socket', status: 'ACTIVE', responseTime: 82, callsToday: '684K', successRate: '99.99%' },
  { name: 'Authentication', status: 'ACTIVE', responseTime: 156, callsToday: '328K', successRate: '99.92%' },
  { name: 'Media Storage', status: 'ACTIVE', responseTime: 134, callsToday: '266K', successRate: '99.98%' },
]

const MOCK_API_KEYS = [
  { id: 'key-1', name: 'Production', keyPreview: 'bs_live_••••••••7A2F', isActive: true, createdAt: '2025-01-10' },
  { id: 'key-2', name: 'Analytics', keyPreview: 'bs_read_••••••••91BC', isActive: true, createdAt: '2025-02-15' },
]

const MOCK_SYSTEM_CONFIG = {
  webhookUrl: 'https://api.bluespace.vn/hooks/events',
  rateLimit: 1200,
  allowSelfRegistration: true,
}

const MOCK_ACTIVITY_LOGS = [
  {
    id: 'log-1',
    adminName: 'Nguyễn Hoàng Nam',
    adminRole: 'SUPER_ADMIN',
    initials: 'HN',
    actionText: 'Đã cấp quyền Admin cho Mai Phương',
    timeText: 'Hôm nay, 10:42',
    timestamp: '2025-03-15T10:42:00',
  },
  {
    id: 'log-2',
    adminName: 'Bảo Phạm',
    adminRole: 'ADMIN',
    initials: 'BP',
    actionText: 'Đã khóa tài khoản Linh Nguyễn',
    timeText: 'Hôm nay, 09:18',
    timestamp: '2025-03-15T09:18:00',
  },
  {
    id: 'log-3',
    adminName: 'Mai Phương',
    adminRole: 'ADMIN',
    initials: 'MP',
    actionText: 'Đã cập nhật Rate Limit API',
    timeText: 'Hôm qua, 16:05',
    timestamp: '2025-03-14T16:05:00',
  },
  {
    id: 'log-4',
    adminName: 'Nguyễn Hoàng Nam',
    adminRole: 'SUPER_ADMIN',
    initials: 'HN',
    actionText: 'Đã tạo API Key Production',
    timeText: 'Hôm qua, 11:34',
    timestamp: '2025-03-14T11:34:00',
  },
]

// ======================== EXPORTED FUNCTIONS ========================

/** 1. Thống kê tổng quan */
export const getAdminOverviewStats = async () => {
  try {
    const res = await http.get('/admin/overview/stats')
    return res.data?.data ?? res.data ?? MOCK_OVERVIEW_STATS
  } catch {
    return MOCK_OVERVIEW_STATS
  }
}

/** 2. Danh sách người dùng mới nhất */
export const getRecentUsers = async () => {
  try {
    const res = await http.get('/admin/overview/recent-users')
    return res.data?.data ?? res.data ?? MOCK_RECENT_USERS
  } catch {
    return MOCK_RECENT_USERS
  }
}

/** 3. Lưu lượng tin nhắn theo ngày (7 hoặc 30 ngày) */
export const getMessageTraffic = async (days = 7) => {
  try {
    const res = await http.get('/admin/overview/traffic', { params: { days } })
    return res.data?.data ?? res.data ?? []
  } catch {
    return []
  }
}

/** 4. Cảnh báo hệ thống */
export const getSystemAlerts = async () => {
  try {
    const res = await http.get('/admin/overview/alerts')
    return res.data?.data ?? res.data ?? MOCK_SYSTEM_ALERTS
  } catch {
    return MOCK_SYSTEM_ALERTS
  }
}

/** 5. Trạng thái API */
export const getApiStatus = async () => {
  try {
    const res = await http.get('/admin/overview/api-status')
    return res.data?.data ?? res.data ?? {}
  } catch {
    return {
      isOnline: false,
      statusText: 'Mất kết nối',
      responseTime: '-- ms',
      callsToday: '0',
      successRate: '0%',
    }
  }
}

/** 6. Danh sách người dùng & phân quyền */
export const getAdminUsers = async (params = {}) => {
  try {
    const res = await http.get('/admin/users', { params })
    return res.data?.data ?? res.data ?? MOCK_USERS_LIST
  } catch {
    let list = [...MOCK_USERS_LIST]
    if (params.role) {
      list = list.filter((u) => u.role === params.role)
    }
    if (params.search) {
      const q = params.search.toLowerCase().trim()
      list = list.filter(
        (u) =>
          u.name.toLowerCase().includes(q) ||
          u.email.toLowerCase().includes(q) ||
          (u.title && u.title.toLowerCase().includes(q)),
      )
    }
    return list
  }
}

/** 7. Tạo tài khoản người dùng mới */
export const createAdminUser = async (data) => {
  const res = await http.post('/admin/users', data)
  return res.data?.data ?? res.data
}

/** 8. Khóa / Mở khóa tài khoản */
export const toggleAdminUserLock = async (userId, currentStatus) => {
  const res = await http.put(`/admin/users/${userId}/status`, {
    status: currentStatus === 'LOCKED' ? 'ACTIVE' : 'LOCKED',
  })
  return res.data?.data ?? res.data
}

/** 9. Cập nhật thông tin người dùng */
export const updateAdminUser = async (userId, data) => {
  const res = await http.put(`/admin/users/${userId}`, data)
  return res.data?.data ?? res.data
}

/** 10. Cập nhật quyền người dùng */
export const updateAdminUserRole = async (userId, role) => {
  const res = await http.put(`/admin/users/${userId}/role`, { role })
  return res.data?.data ?? res.data
}

/** 11. Xóa người dùng */
export const deleteAdminUser = async (userId) => {
  const res = await http.delete(`/admin/users/${userId}`)
  return res.data?.data ?? res.data
}

export const resetAdminUserPassword = async (userId) => {
  const res = await http.post(`/admin/users/${userId}/reset-password`)
  return res.data?.data ?? res.data
}

/** 11. Trạng thái dịch vụ (Cấu hình) */
export const getServicesStatus = async () => {
  try {
    const res = await http.get('/admin/config/services')
    return res.data?.data ?? res.data ?? []
  } catch {
    return []
  }
}

/** 12. Danh sách API Keys */
export const getApiKeys = async () => {
  try {
    const res = await http.get('/admin/config/api-keys')
    return res.data?.data ?? res.data ?? MOCK_API_KEYS
  } catch {
    return MOCK_API_KEYS
  }
}

/** 13. Tạo API Key */
export const createApiKey = async (name) => {
  try {
    const res = await http.post('/admin/config/api-keys', { name })
    return res.data?.data ?? res.data
  } catch {
    const newKey = {
      id: `key-${Date.now()}`,
      name: name || 'Khóa mới',
      keyPreview: `bs_key_••••••••${Math.random().toString(36).slice(-4).toUpperCase()}`,
      isActive: true,
      createdAt: new Date().toISOString().slice(0, 10),
    }
    MOCK_API_KEYS.push(newKey)
    return newKey
  }
}

/** 14. Thu hồi API Key */
export const revokeApiKey = async (keyId) => {
  try {
    const res = await http.delete(`/admin/config/api-keys/${keyId}`)
    return res.data?.data ?? res.data
  } catch {
    const idx = MOCK_API_KEYS.findIndex((k) => k.id === keyId)
    if (idx !== -1) {
      MOCK_API_KEYS.splice(idx, 1)
    }
    return { success: true }
  }
}

/** 15. Cấu hình hệ thống (Webhooks, Rate Limit, Tự đăng ký) */
export const getSystemConfig = async () => {
  try {
    const res = await http.get('/admin/config')
    return res.data?.data ?? res.data ?? MOCK_SYSTEM_CONFIG
  } catch {
    return { ...MOCK_SYSTEM_CONFIG }
  }
}

export const saveSystemConfig = async (configData) => {
  try {
    const res = await http.put('/admin/config', configData)
    return res.data?.data ?? res.data
  } catch {
    Object.assign(MOCK_SYSTEM_CONFIG, configData)
    return { ...MOCK_SYSTEM_CONFIG }
  }
}

/** 16. Nhật ký hoạt động (Bảo mật & nhật ký) */
export const getActivityLogs = async (filterAdmin = '') => {
  try {
    const params = {}
    if (filterAdmin && filterAdmin !== 'ALL') {
      params.admin = filterAdmin
    }
    const res = await http.get('/admin/security/logs', { params })
    return res.data?.data ?? res.data ?? []
  } catch (err) {
    console.warn('Lỗi tải nhật ký hoạt động từ backend:', err)
    return []
  }
}

/** 17. Kiểm tra kết nối dịch vụ tích hợp (Groq, Cloudinary, SMTP, JWT) */
export const testAdminIntegration = async (service) => {
  const res = await http.post('/admin/integrations/test', null, {
    params: { service },
  })
  return res.data?.data ?? res.data
}

/** 18. Thống kê sử dụng AI & Chi phí Groq */
export const getAiUsageOverview = async (range = 'today') => {
  const res = await http.get('/admin/ai/usage', { params: { range } })
  return res.data?.data ?? res.data
}

/** 19. Cập nhật cấu hình hạn mức & ngân sách AI */
export const updateAiQuotaConfig = async (payload) => {
  const res = await http.put('/admin/ai/config', payload)
  return res.data?.data ?? res.data
}

/** 20. Khóa / Mở khóa hoặc đặt hạn mức riêng AI cho người dùng */
export const updateUserAiQuota = async (userId, payload) => {
  const res = await http.put(`/admin/ai/users/${userId}`, payload)
  return res.data?.data ?? res.data
}
