import { useChatStore } from '@/stores/chat'
import { useNotificationStore } from '@/stores/notification'
import { isTokenExpired, onTokenRefreshed, refreshAccessToken } from './tokenService'
import { useAuthStore } from '@/stores/auth'

// Hàm bảo vệ singleton: chỉ hiển thị thông báo khóa tài khoản đúng 1 lần duy nhất rồi chuyển trang
function handleAccountBanned(message) {
  if (window.__isBannedHandling) return
  window.__isBannedHandling = true

  try {
    if (wsService) wsService.disconnect()
  } catch { }
  try {
    localStorage.clear()
    sessionStorage.clear()
  } catch { }

  alert(message || 'Tài khoản của bạn đã bị khóa bởi quản trị viên.')
  window.location.href = '/login'
}

// Map lưu trữ các hàm hủy đăng ký (unsubscribe) theo từng phòng chat (key = roomId)
const roomUnsubscribers = new Map()

// Lưu trữ các hàm hủy đăng ký của kênh toàn cục (presence, notifications)
let globalUnsubscribers = []
let isGlobalSubscribed = false

// =============================================================================
// ██████████  PHẦN 1: NATIVE STOMP WEBSOCKET CLIENT (CORE ENGINE)  ████████████
// =============================================================================
/**
 * - Sử dụng WebSocket API chuẩn của trình duyệt (không phụ thuộc thư viện bên ngoài như stompjs hay sockjs-client).
 * - Kết nối trực tiếp vào Native WebSocket endpoint của Spring Boot: ws://localhost:8080/ws-raw
 * - Hỗ trợ xác thực qua Bearer JWT Token ở Header STOMP CONNECT frame.
 * - Tự động duy trì nhịp tim ping/pong (Heartbeat) định kỳ 10 giây để chống rớt mạng (Zombie Connection).
 * - Tự động kết nối lại (Auto-Reconnect) sau 2.5 giây khi phát hiện socket bị ngắt hoặc mạng lag.
 * - Tự động tái đăng ký toàn bộ các topic (/topic/room.*, /topic/users.presence) sau khi kết nối lại thành công.
 */
class NativeStompClient {
  constructor() {
    this.ws = null // Đối tượng WebSocket gốc của trình duyệt
    this.connected = false // Trạng thái đã handshake STOMP thành công (nhận CONNECTED frame)
    this.connecting = false // Cờ tránh tạo kết nối trùng lặp khi đang trong tiến trình kết nối
    this.shouldReconnect = true // Cờ cho phép tự động thử kết nối lại (sẽ tắt khi user chủ động logout)
    this.reconnectTimer = null // Bộ đếm thời gian cho việc tự động kết nối lại
    this.subscriptions = new Map() // Lưu trữ danh sách đăng ký topic: subId -> { destination, callback }
    this.subIdCounter = 0 // Bộ đếm tự tăng để tạo ID subscription duy nhất
    this.token = null // JWT Token dùng để xác thực người dùng
    this.heartbeatTimer = null // Bộ đếm gửi gói tin ping '\n' giữ kết nối
    this.onConnectedCallbacks = [] // Danh sách callback sẽ được gọi khi kết nối thành công
  }

  /**
   * Cập nhật token mới khi TokenService hoàn tất làm mới Access Token
   * @param {string} newToken Access token mới
   */
  updateToken(newToken) {
    if (newToken) {
      this.token = newToken
    }
  }

  // ---------------------------------------------------------------------------
  // [1.1] KẾT NỐI & TỰ ĐỘNG KẾT NỐI LẠI (CONNECT & AUTO-RECONNECT)
  // ---------------------------------------------------------------------------

  /**
   * Khởi tạo kết nối WebSocket STOMP tới Backend.
   * @param {string} token JWT Access Token
   * @param {Function} onConnected Callback thực thi khi kết nối thành công
   * @param {Function} onError Callback thực thi khi xảy ra lỗi kết nối
   */
  async connect(token, onConnected, onError) {
    if (token) {
      this.token = token
    } else if (!this.token) {
      this.token = localStorage.getItem('accessToken')
    }
    if (onConnected) {
      this.onConnectedCallbacks.push(onConnected)
    }

    // Nếu token đã hết hạn hoặc sắp hết hạn (trong vòng 30s), làm mới trước khi mở kết nối
    if (this.token && isTokenExpired(this.token, 30)) {
      try {
        console.log('🔄 [WebSocket] Token hết hạn trước khi connect, đang refresh...')
        const newToken = await refreshAccessToken()
        if (newToken) {
          this.token = newToken
        }
      } catch (err) {
        console.error('[WebSocket] Không thể làm mới token trước khi kết nối:', err)
        if (onError) onError(err)
        return
      }
    }

    // Nếu socket đã kết nối và đang ở trạng thái OPEN -> thực thi ngay callback và dừng lại
    if (this.connected && this.ws && this.ws.readyState === WebSocket.OPEN) {
      if (onConnected) onConnected()
      return
    }

    // Nếu đang trong quá trình kết nối -> chờ socket sẵn sàng, tránh tạo kết nối song song
    if (this.connecting && this.ws && this.ws.readyState === WebSocket.CONNECTING) {
      return
    }

    this.shouldReconnect = true
    clearTimeout(this.reconnectTimer)

    // Xác định đường dẫn WebSocket (Hỗ trợ cả môi trường Local, LAN IP và Cloudflare Tunnel)
    const rawUrl = import.meta.env.VITE_WS_URL || '/ws-raw'
    let wsUrl = ''
    if (rawUrl.startsWith('/') || !rawUrl.includes('://')) {
      const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
      wsUrl = `${proto}//${window.location.host}${rawUrl.startsWith('/') ? '' : '/'}${rawUrl}`
    } else {
      wsUrl = rawUrl.replace(/^http/, 'ws').replace(/\/ws$/, '/ws-raw')
    }

    console.log('[WebSocket] Đang kết nối tới:', wsUrl)
    this.connecting = true

    try {
      this.ws = new WebSocket(wsUrl)
    } catch (e) {
      console.error('[WebSocket] Lỗi khởi tạo WebSocket:', e)
      this.connecting = false
      this.scheduleReconnect()
      if (onError) onError(e)
      return
    }

    // 1. Khi socket TCP/HTTP Handshake mở thành công -> gửi STOMP CONNECT frame
    this.ws.onopen = async () => {
      console.log('[WebSocket] Socket đã mở, đang gửi STOMP CONNECT frame...')
      let tokenToSend = this.token || localStorage.getItem('accessToken')
      if (tokenToSend && isTokenExpired(tokenToSend, 10)) {
        try {
          console.log('🔄 [WebSocket] Token hết hạn ngay trước khi gửi STOMP CONNECT, đang refresh...')
          const refreshed = await refreshAccessToken()
          if (refreshed) {
            tokenToSend = refreshed
            this.token = refreshed
          }
        } catch (err) {
          console.error('[WebSocket] Lỗi làm mới token trước khi gửi CONNECT frame:', err)
        }
      }
      // Gửi frame STOMP CONNECT kèm Bearer Token và thỏa thuận heartbeat 10s
      const connectFrame = `CONNECT\naccept-version:1.2,1.1,1.0\nheart-beat:10000,10000\nAuthorization:Bearer ${tokenToSend}\n\n\0`
      this.ws.send(connectFrame)
    }

    // 2. Lắng nghe các frame STOMP phản hồi từ Message Broker
    this.ws.onmessage = (event) => {
      this.handleIncoming(event.data)
    }

    // 3. Xử lý khi có lỗi kết nối
    this.ws.onerror = (err) => {
      console.error('[WebSocket] Lỗi kết nối:', err)
      this.connecting = false
      if (onError) onError(err)
    }

    // 4. Xử lý khi socket bị đóng (do rớt mạng, reload trang hoặc server khởi động lại)
    this.ws.onclose = (evt) => {
      console.warn('[WebSocket] Đã ngắt kết nối (code:', evt.code, ', reason:', evt.reason || 'None', ')')
      this.connected = false
      this.connecting = false
      clearInterval(this.heartbeatTimer)

      // Tự động lên lịch kết nối lại nếu người dùng không chủ động đăng xuất
      if (this.shouldReconnect && (this.token || localStorage.getItem('refreshToken'))) {
        this.scheduleReconnect()
      }
    }
  }

  /**
   * Lên lịch tự động thử kết nối lại sau 2.5 giây.
   */
  scheduleReconnect() {
    clearTimeout(this.reconnectTimer)
    this.reconnectTimer = setTimeout(async () => {
      if (this.shouldReconnect && !this.connected && !this.connecting) {
        console.log('[WebSocket] 🔄 Tự động kết nối lại...')
        let tokenToUse = this.token || localStorage.getItem('accessToken')
        if (!tokenToUse || isTokenExpired(tokenToUse, 30)) {
          try {
            console.log('🔄 [WebSocket] Token hết hạn/thiếu khi reconnect, đang refresh...')
            const newToken = await refreshAccessToken()
            if (newToken) {
              tokenToUse = newToken
              this.token = newToken
            }
          } catch (err) {
            console.error('[WebSocket] Lỗi refresh token trong scheduleReconnect:', err)
            if (this.shouldReconnect && localStorage.getItem('refreshToken')) {
              this.scheduleReconnect()
            }
            return
          }
        }
        this.connect(tokenToUse)
      }
    }, 2500)
  }

  // ---------------------------------------------------------------------------
  // [1.2] BÓC TÁCH & ĐIỀU PHỐI GÓI TIN STOMP (INCOMING FRAME PARSER)
  // ---------------------------------------------------------------------------

  /**
   * Bóc tách và xử lý các frame dữ liệu STOMP gửi từ Broker:
   * - Frame CONNECTED: Báo hiệu xác thực và kết nối Message Broker thành công.
   * - Frame MESSAGE: Chứa nội dung tin nhắn gửi vào topic.
   */
  handleIncoming(raw) {
    if (!raw || !raw.trim()) return // Bỏ qua gói tin ping-pong rỗng (heartbeat)

    // Tách các frame phân tách bằng ký tự kết thúc '\0' (STOMP NUL byte)
    const frames = raw.split('\0')
    for (const rawFrame of frames) {
      const trimmedFrame = rawFrame.trimStart()
      if (!trimmedFrame) continue

      const lines = trimmedFrame.split(/\r?\n/)
      const command = lines[0].trim()

      // Gói tin xác thực thành công từ Spring Message Broker
      if (command === 'CONNECTED') {
        this.connected = true
        this.connecting = false
        console.log('✅ [WebSocket STOMP] Kết nối thành công!')

        // Tự động tái đăng ký lại toàn bộ các topic đã lưu trước đó
        this.subscriptions.forEach((sub, subId) => {
          this.sendSubscribeFrame(subId, sub.destination)
        })

        // Duy trì nhịp tim ping mỗi 10 giây (nhỏ hơn mốc 15s của backend để tránh timeout)
        clearInterval(this.heartbeatTimer)
        this.heartbeatTimer = setInterval(() => {
          if (this.ws && this.ws.readyState === WebSocket.OPEN) {
            this.ws.send('\n') // STOMP heartbeat ping byte
          }
        }, 10000)

        // Thực thi các callback đã đăng ký khi kết nối hoàn tất
        const callbacks = [...this.onConnectedCallbacks]
        this.onConnectedCallbacks = []
        callbacks.forEach((cb) => {
          try {
            cb()
          } catch (e) {
            console.error('[WebSocket] Lỗi callback onConnected:', e)
          }
        })
        continue
      }

      // Gói tin báo lỗi từ Spring STOMP Broker (ví dụ tài khoản bị khóa hoặc token hết hạn)
      if (command === 'ERROR') {
        const fullMsg = lines.join('\n')
        console.warn('⚠️ [WebSocket STOMP ERROR Frame]:', fullMsg)

        // 1. Xử lý khi tài khoản bị Admin khóa
        if (fullMsg.includes('USER_BANNED') || fullMsg.includes('bị khóa')) {
          handleAccountBanned('Tài khoản của bạn đã bị khóa bởi quản trị viên.')
          continue
        }

        // 2. Xử lý khi token hết hạn hoặc chưa xác thực
        if (
          trimmedFrame.includes('Unauthorized') ||
          trimmedFrame.includes('Token') ||
          trimmedFrame.includes('expired')
        ) {
          console.log('🔄 [WebSocket] Nhận ERROR do token không hợp lệ/hết hạn. Tiến hành làm mới token...')
          refreshAccessToken()
            .then((newToken) => {
              if (newToken) {
                this.token = newToken
              }
            })
            .catch((err) => {
              console.error('[WebSocket] Refresh token thất bại sau khi nhận frame ERROR:', err)
            })
        }
        continue
      }

      // Gói tin tin nhắn hoặc sự kiện đẩy từ server về topic
      if (command === 'MESSAGE') {
        let destination = ''
        let headerEndIdx = 1

        // Đọc các cặp header (destination, content-type, ...)
        for (let i = 1; i < lines.length; i++) {
          const line = lines[i].trim()
          if (line === '') {
            headerEndIdx = i + 1
            break
          }
          const colonIdx = line.indexOf(':')
          if (colonIdx !== -1) {
            const key = line.slice(0, colonIdx).trim()
            const val = line.slice(colonIdx + 1).trim()
            if (key === 'destination') destination = val
          }
        }

        // Bóc tách nội dung Payload (JSON)
        const bodyStr = lines.slice(headerEndIdx).join('\n').trim()
        let bodyData = bodyStr
        try {
          bodyData = JSON.parse(bodyStr)
        } catch {
          // Giữ nguyên chuỗi nếu không phải JSON
        }

        // Điều phối dữ liệu tới đúng hàm callback đã đăng ký topic này
        this.subscriptions.forEach((sub) => {
          if (sub.destination === destination) {
            try {
              sub.callback(bodyData)
            } catch (err) {
              console.error(`[WebSocket] Lỗi subscriber xử lý gói tin từ ${destination}:`, err)
            }
          }
        })
      }
    }
  }

  // ---------------------------------------------------------------------------
  // [1.3] ĐĂNG KÝ TOPIC, GỬI DỮ LIỆU & NGẮT KẾT NỐI (SUBSCRIBE / SEND / DISCONNECT)
  // ---------------------------------------------------------------------------

  /**
   * Gửi frame SUBSCRIBE theo đúng chuẩn giao thức STOMP 1.2
   */
  sendSubscribeFrame(subId, destination) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      const frame = `SUBSCRIBE\nid:${subId}\ndestination:${destination}\n\n\0`
      this.ws.send(frame)
    }
  }

  /**
   * Đăng ký lắng nghe một topic STOMP (ví dụ: /topic/room.{roomId}).
   * @param {string} destination Tên topic cần lắng nghe
   * @param {Function} callback Hàm xử lý khi có tin nhắn mới tới topic
   * @returns {Function} Hàm hủy đăng ký (unsubscribe)
   */
  subscribe(destination, callback) {
    const subId = `sub-${this.subIdCounter++}`
    this.subscriptions.set(subId, { destination, callback })

    if (this.connected) {
      this.sendSubscribeFrame(subId, destination)
    }

    return () => {
      this.subscriptions.delete(subId)
      if (this.connected && this.ws && this.ws.readyState === WebSocket.OPEN) {
        this.ws.send(`UNSUBSCRIBE\nid:${subId}\n\n\0`)
      }
    }
  }

  /**
   * Gửi frame SEND qua STOMP (ví dụ: gửi trạng thái gõ phím /app/chat.typing).
   * @param {string} destination Điểm đến (prefix /app/...)
   * @param {object|string} payload Dữ liệu gửi đi
   */
  send(destination, payload) {
    if (this.connected && this.ws && this.ws.readyState === WebSocket.OPEN) {
      const body = typeof payload === 'string' ? payload : JSON.stringify(payload)
      const frame = `SEND\ndestination:${destination}\ncontent-type:application/json\n\n${body}\0`
      this.ws.send(frame)
    } else {
      console.warn('[WebSocket] Chưa kết nối, không thể gửi tới:', destination)
    }
  }

  /**
   * Ngắt kết nối sạch sẽ khi người dùng chủ động Đăng xuất (Logout).
   * Hủy bỏ toàn bộ timer heartbeat và không tự động kết nối lại.
   */
  disconnect() {
    this.shouldReconnect = false
    clearTimeout(this.reconnectTimer)
    clearInterval(this.heartbeatTimer)
    if (this.ws) {
      try {
        this.ws.close()
      } catch { }
      this.ws = null
    }
    this.connected = false
    this.connecting = false
    this.subscriptions.clear()
    this.onConnectedCallbacks = []
    roomUnsubscribers.clear()
    globalUnsubscribers.forEach((unsub) => {
      try {
        unsub()
      } catch {}
    })
    globalUnsubscribers = []
    isGlobalSubscribed = false
  }
}

// Khởi tạo một phiên STOMP WebSocket dùng chung toàn hệ thống
export const wsService = new NativeStompClient()

// Đăng ký đồng bộ token mới từ TokenService vào WebSocket Client
onTokenRefreshed((newToken) => {
  wsService.updateToken(newToken)
})

// =============================================================================
// ████  PHẦN 2: ĐĂNG KÝ CÁC KÊNH WEBSOCKET TOÀN CỤC & THEO TỪNG PHÒNG CHAT  ███
// =============================================================================

/**
 * Hàm khởi tạo và kết nối WebSocket toàn cục cho ứng dụng chat.
 * Tự động đăng ký lắng nghe sự kiện Online/Offline của bạn bè và các phòng chat.
 * @param {string} token JWT Access Token của tài khoản hiện tại
 */
export function initGlobalWebSocket(token) {
  if (!token) return

  wsService.connect(token, () => {
    const chatStore = useChatStore()
    const authStore = useAuthStore()

    // 0. Lắng nghe kênh riêng của tài khoản để nhận sự kiện khóa/mở khóa/cập nhật tên từ Admin
    let currentUserId = authStore.user?.userId || authStore.user?.id
    if (!currentUserId && token) {
      try {
        const payload = JSON.parse(atob(token.split('.')[1]))
        currentUserId = payload.sub
      } catch (e) { }
    }

    if (currentUserId) {
      wsService.subscribe(`/topic/users.${currentUserId}.status`, (event) => {
        console.log('🛡️ [Kênh cá nhân - Trạng thái tài khoản]:', event)
        if (!event) return

        if (event.action === 'LOCKED' || event.isBanned) {
          handleAccountBanned(event.message)
          return
        }

        if (event.action === 'PROFILE_UPDATED') {
          if (authStore.user) {
            if (event.username) authStore.user.username = event.username
            if (event.email !== undefined) authStore.user.email = event.email
            if (event.phoneNumber !== undefined) authStore.user.phoneNumber = event.phoneNumber
            if (event.role) authStore.user.role = event.role
            if (event.description !== undefined) authStore.user.description = event.description
            localStorage.setItem('currentUser', JSON.stringify(authStore.user))
          }
        }
      })
    }

    // Chỉ đăng ký các kênh toàn cục 1 lần duy nhất, tránh duplicate listener khi chuyển trang
    if (!isGlobalSubscribed) {
      isGlobalSubscribed = true

      // 1. Lắng nghe trạng thái Online / Offline & Cập nhật Avatar của bạn bè từ Broker: /topic/users.presence
      const unsubPresence = wsService.subscribe('/topic/users.presence', (presenceEvent) => {
        console.log('📡 [Event Presence/User]:', presenceEvent)
        if (presenceEvent && presenceEvent.userId) {
          // Kiểm tra xem sự kiện có nhắm vào chính tài khoản đang đăng nhập này không
          const myUserId = authStore.user?.userId || authStore.user?.id || currentUserId
          const isMe = myUserId && String(presenceEvent.userId).toLowerCase() === String(myUserId).toLowerCase()

          if (isMe) {
            if (presenceEvent.type === 'USER_LOCKED' || presenceEvent.action === 'LOCKED' || presenceEvent.isBanned === true) {
              console.warn('⛔ [Bị khóa]: Tài khoản của bạn đã bị Admin khóa!')
              handleAccountBanned(presenceEvent.message)
              return
            }
            if (presenceEvent.type === 'USER_PROFILE_UPDATED' || presenceEvent.action === 'PROFILE_UPDATED') {
              if (authStore.user) {
                if (presenceEvent.username) authStore.user.username = presenceEvent.username
                if (presenceEvent.avatarUrl) authStore.user.avatarUrl = presenceEvent.avatarUrl
                localStorage.setItem('currentUser', JSON.stringify(authStore.user))
              }
            }
          }

          if (presenceEvent.type === 'USER_AVATAR_UPDATED' && presenceEvent.avatarUrl) {
            chatStore.updateUserAvatar(presenceEvent.userId, presenceEvent.avatarUrl)
          } else if (presenceEvent.type === 'USER_PROFILE_UPDATED') {
            chatStore.updateUserProfile?.(presenceEvent.userId, presenceEvent)
          } else {
            const isOnline = presenceEvent.isOnline ?? presenceEvent.online ?? false
            chatStore.updatePresence(presenceEvent.userId, isOnline, presenceEvent.lastSeenAt)
          }
        }
      })

      // 2. Lắng nghe thông báo thời gian thực cá nhân (/user/queue/notifications)
      const unsubNotif = wsService.subscribe('/user/queue/notifications', (notification) => {
        console.log('🔔 [WebSocket Notification]:', notification)
        const notificationStore = useNotificationStore()
        notificationStore.handleIncomingNotification(notification)

        if (notification?.notificationType === 'ROOM_JOIN_APPROVED' || notification?.notificationType === 'ROOM_ADDED') {
          chatStore.fetchRooms()
        }
        if (notification?.notificationType === 'ROOM_JOIN_REQUEST') {
          chatStore.incrementPendingVersion()
        }
      })

      globalUnsubscribers.push(unsubPresence, unsubNotif)
    }

    // 3. Lắng nghe các phòng chat hiện có trong store để cập nhật tin nhắn mới
    if (Array.isArray(chatStore.rooms)) {
      chatStore.rooms.forEach((room) => {
        subscribeToRoom(room.roomId)
      })
    }
  })
}

/**
 * Đăng ký lắng nghe các sự kiện diễn ra trong một phòng chat cụ thể:
 * 1. /topic/room.{roomId}: Tin nhắn mới, tin nhắn được ghim/bỏ ghim, thông báo hệ thống...
 * 2. /topic/room.{roomId}.typing: Trạng thái đang soạn tin nhắn của đối phương.
 * 3. /topic/room.{roomId}.reactions: Thả / gỡ cảm xúc trên tin nhắn.
 * 4. /topic/room.{roomId}.reminder: Sự kiện REMINDER (tạo mới, phản hồi RSVP, hủy lịch, đến giờ hẹn).
 * 5. /topic/room.{roomId}.receipts: Sự kiện Đã nhận / Đã xem tin nhắn.
 * @param {string} roomId Khóa chính UUID của phòng chat
 */
export function subscribeToRoom(roomId) {
  if (!roomId || ['1', '2', '3'].includes(String(roomId)) || roomUnsubscribers.has(String(roomId))) {
    return
  }

  const chatStore = useChatStore()
  const key = String(roomId)

  // [KÊNH 1] TIN NHẮN MỚI & SỰ KIỆN HỆ THỐNG (/topic/room.{roomId})
  const unsubMsg = wsService.subscribe(`/topic/room.${key}`, (message) => {
    console.log(`🔔 [Tin nhắn mới phòng ${key}]:`, message)
    chatStore.handleNewMessage(message)
  })

  // [KÊNH 2] TRẠNG THÁI ĐANG GÕ PHÍM (/topic/room.{roomId}.typing)
  const unsubTyping = wsService.subscribe(`/topic/room.${key}.typing`, (typingEvent) => {
    console.log(`✍️ [Typing event phòng ${key}]:`, typingEvent)
    chatStore.handleTypingEvent(typingEvent)
  })

  // [KÊNH 3] CẢM XÚC TIN NHẮN (/topic/room.{roomId}.reactions)
  const unsubReaction = wsService.subscribe(`/topic/room.${key}.reactions`, (reactionEvent) => {
    console.log(`❤️ [Reaction event phòng ${key}]:`, reactionEvent)
    chatStore.handleReactionEvent(reactionEvent)
  })

  // [KÊNH 4] LỊCH HẸN & NHẮC NHỞ - REMINDER (/topic/room.{roomId}.reminder)
  const unsubReminder = wsService.subscribe(`/topic/room.${key}.reminder`, (reminderEvent) => {
    console.log(`📅 [Reminder event phòng ${key}]:`, reminderEvent)
    chatStore.handleReminderEvent(reminderEvent)
  })

  // [KÊNH 4.5] BÌNH CHỌN - POLL (/topic/room.{roomId}.poll)
  const unsubPoll = wsService.subscribe(`/topic/room.${key}.poll`, (pollEvent) => {
    console.log(`📊 [Poll event phòng ${key}]:`, pollEvent)
    chatStore.handlePollEvent(pollEvent)
  })

  // [KÊNH 5] TRẠNG THÁI ĐÃ NHẬN / ĐÃ XEM (/topic/room.{roomId}.receipts)
  const unsubReceipts = wsService.subscribe(`/topic/room.${key}.receipts`, (receiptEvent) => {
    chatStore.handleReceiptEvent(receiptEvent)
  })

  // Lưu lại hàm unsubscribe để dọn dẹp khi rời phòng hoặc đổi tài khoản
  roomUnsubscribers.set(key, () => {
    unsubMsg()
    unsubTyping()
    unsubReaction()
    unsubReminder()
    unsubPoll()
    unsubReceipts()
  })
}
