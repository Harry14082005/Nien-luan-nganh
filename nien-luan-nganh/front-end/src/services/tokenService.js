import axios from 'axios'

// Set lưu trữ các hàm callback khi token được làm mới thành công (để cập nhật AuthStore, wsService, v.v.)
const tokenRefreshedListeners = new Set()

// Promise dùng chung để tránh tình trạng nhiều request cùng lúc kích hoạt gọi /auth/refresh song song (Race Condition)
let refreshPromise = null

/**
 * Kiểm tra xem một chuỗi JWT Token đã hết hạn hay chưa (hoặc sắp hết hạn trong ngưỡng thresholdSeconds).
 * @param {string} token Chuỗi JWT
 * @param {number} thresholdSeconds Ngưỡng giây dự phòng (mặc định 30 giây)
 * @returns {boolean} true nếu token null, không hợp lệ hoặc đã hết hạn
 */
export function isTokenExpired(token, thresholdSeconds = 30) {
  if (!token || typeof token !== 'string') return true
  try {
    const parts = token.split('.')
    if (parts.length !== 3) return true
    // Giải mã Base64Url của JWT payload
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    )
    const payload = JSON.parse(jsonPayload)
    if (!payload.exp) return false
    const nowSeconds = Math.floor(Date.now() / 1000)
    return payload.exp - nowSeconds <= thresholdSeconds
  } catch {
    return true
  }
}

/**
 * Đăng ký callback nhận Access Token mới mỗi khi token được làm mới thành công.
 * @param {Function} callback (newAccessToken: string) => void
 * @returns {Function} Hàm hủy đăng ký
 */
export function onTokenRefreshed(callback) {
  if (typeof callback === 'function') {
    tokenRefreshedListeners.add(callback)
    return () => tokenRefreshedListeners.delete(callback)
  }
  return () => {}
}

/**
 * Phát sự kiện cho tất cả listeners khi có token mới
 */
function notifyTokenRefreshed(newToken) {
  tokenRefreshedListeners.forEach((listener) => {
    try {
      listener(newToken)
    } catch (e) {
      console.error('[TokenService] Lỗi listener tokenRefreshed:', e)
    }
  })
}

/**
 * Xử lý khi Refresh Token hết hạn hoặc không hợp lệ -> Đăng xuất và điều hướng về /login
 */
export function handleAuthFailure() {
  localStorage.clear()
  if (window.location.pathname !== '/login') {
    window.location.href = '/login'
  }
}

/**
 * Gọi API làm mới Access Token bằng Refresh Token một cách an toàn và tập trung.
 * Hỗ trợ Promise Mutex chống gọi trùng lặp song song.
 *
 * @returns {Promise<string>} Trả về accessToken mới
 */
export async function refreshAccessToken() {
  if (refreshPromise) {
    return refreshPromise
  }

  const refreshToken = localStorage.getItem('refreshToken')
  if (!refreshToken || isTokenExpired(refreshToken, 0)) {
    console.warn('[TokenService] Refresh Token không tồn tại hoặc đã hết hạn!')
    handleAuthFailure()
    throw new Error('Refresh Token expired or not found')
  }

  refreshPromise = (async () => {
    try {
      const apiUrl = import.meta.env.VITE_API_URL || '/api/v1'
      const { data } = await axios.post(`${apiUrl}/auth/refresh`, {
        refreshToken,
      })

      const res = data?.data ?? data?.result ?? data
      const newAccessToken = res?.accessToken
      const newRefreshToken = res?.refreshToken || refreshToken

      if (!newAccessToken) {
        throw new Error('Server không trả về accessToken mới')
      }

      // Lưu lại token mới vào localStorage
      localStorage.setItem('accessToken', newAccessToken)
      localStorage.setItem('refreshToken', newRefreshToken)

      console.log('🔄 [TokenService] Làm mới Access Token thành công!')

      // Thông báo cho tất cả các tầng (AuthStore, WebSocket, v.v.)
      notifyTokenRefreshed(newAccessToken)

      return newAccessToken
    } catch (err) {
      console.error('[TokenService] Thất bại khi làm mới Token:', err?.response?.data || err.message)
      // Nếu server trả về lỗi 400/401/403 tức refresh token không còn hợp lệ -> logout
      if (err?.response?.status === 401 || err?.response?.status === 400 || err?.response?.status === 403) {
        handleAuthFailure()
      }
      throw err
    } finally {
      refreshPromise = null
    }
  })()

  return refreshPromise
}
