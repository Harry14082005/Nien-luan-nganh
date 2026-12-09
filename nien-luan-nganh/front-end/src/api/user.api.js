import { http } from './http'

const BASE_URL = import.meta.env.VITE_API_URL || '/api/v1'

/**
 * Tạo URL đầy đủ để load ảnh public từ storageKey / fileName.
 * @param {string} storageKey 
 */
export const getImageUrl = (storageKey) => {
  if (!storageKey) return ''
  if (storageKey.startsWith('http')) return storageKey

  // Nếu storageKey có dạng "avatars/filename.jpg", ta chỉ lấy phần tên file phía sau
  const fileName = storageKey.includes('/') ? storageKey.split('/').pop() : storageKey

  // Trỏ đúng vào endpoint @GetMapping("/{fileName:.+}") của Backend
  return `${BASE_URL}/files/${encodeURIComponent(fileName)}`
}

/**
 * Upload avatar mới cho người dùng hiện tại.
 * @param {File} file File ảnh cần upload
 * @returns {Promise<UserResponse>} Thông tin user sau khi cập nhật
 */
export const uploadAvatar = (file) => {
  const form = new FormData()
  form.append('file', file)
  return http
    .post('/users/me/avatar', form, { headers: { 'Content-Type': 'multipart/form-data' } })
    .then((res) => res.data?.data ?? res.data?.result ?? res.data)
}

/**
 * Cập nhật thông tin hồ sơ cá nhân (username, gender, description, preferredLanguage, avatarUrl).
 * @param {Object} data 
 * @returns {Promise<UserResponse>} Thông tin user sau khi cập nhật
 */
export const updateProfile = (data) => {
  return http
    .put('/users/me', data)
    .then((res) => res.data?.data ?? res.data?.result ?? res.data)
}


/**
 * Lấy thông tin chi tiết một người dùng theo userId.
 * @param {string} userId
 */
export const getUserById = (userId) => {
  return http.get(`/users/${userId}`).then((res) => res.data?.data ?? res.data)
}

/**
 * Tìm kiếm người dùng theo Tên hiển thị, Email hoặc Số điện thoại.
 * @param {string} q Từ khóa tìm kiếm
 * @param {number} page Trang hiện tại (mặc định 0)
 * @param {number} size Số lượng kết quả (mặc định 20)
 */
export const searchUsers = (q, page = 0, size = 20) => {
  return http
    .get('/users/search', { params: { q, page, size } })
    .then((res) => res.data?.data ?? res.data)
}

export const sendProfileOtp = (purpose, identifier = null, oldPassword = null) => {
  return http
    .post('/users/me/send-otp', { purpose, identifier, ...(oldPassword ? { oldPassword } : {}) })
    .then((res) => res.data?.data ?? res.data)
}

export const changePassword = (body) => {
  return http
    .put('/users/me/password', body)
    .then((res) => res.data?.data ?? res.data)
}

export const updateEmail = (body) => {
  return http
    .put('/users/me/email', body)
    .then((res) => res.data?.data ?? res.data)
}

export const updatePhone = (body) => {
  return http
    .put('/users/me/phone', body)
    .then((res) => res.data?.data ?? res.data)
}

