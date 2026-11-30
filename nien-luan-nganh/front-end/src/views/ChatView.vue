<script setup>
/**
 * =========================================================================
 * View: ChatView.vue
 * =========================================================================
 * - PHẦN 1: KHỞI TẠO STORE, SIDEBAR PHẢI, TÌM KIẾM & MODAL (REMINDER / THÀNH VIÊN)
 * - PHẦN 2: TRẠNG THÁI ONLINE / OFFLINE, ĐỊNH DẠNG THỜI GIAN & GỘP BONG BÓNG CHAT
 * - PHẦN 3: THÔNG BÁO HỆ THỐNG, GHIM, CHỈNH SỬA, THU HỒI, TRẢ LỜI & LỊCH SỬ SỬA
 * - PHẦN 4: HỆ THỐNG TRẠNG THÁI ĐÃ GỬI / ĐÃ NHẬN / ĐÃ XEM (MESSAGE RECEIPTS)
 * - PHẦN 5: CUỘN KHUNG CHAT, PHÂN TRANG 2 CHIỀU & NHẢY TỚI TIN NHẮN (SCROLL & JUMP)
 * - PHẦN 6: VÒNG ĐỜI COMPONENT & WATCHERS ĐỒNG BỘ TỰ ĐỘNG (LIFECYCLE & WATCHERS)
 */
import { ref, computed, nextTick, watch, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useChatStore, formatSystemMessageText } from '@/stores/chat'
import { useAuthStore } from '@/stores/auth'
// [RESPONSIVE] Theo dõi breakpoint để chuyển đổi Master-Detail trên Mobile
import { useResponsive } from '@/composables/useResponsive'
import ChatHeader from '@/components/chat/ChatHeader.vue'
import PinnedMessage from '@/components/chat/PinnedMessage.vue'
import MessageList from '@/components/chat/MessageList.vue'
import MessageSearchSidebar from '@/components/chat/MessageSearchSidebar.vue'
import ChatInfoSidebar from '@/components/chat/ChatInfoSidebar.vue'
import FilePreviewSidebar from '@/components/chat/FilePreviewSidebar.vue'
import ChatInput from '@/components/chat/ChatInput.vue'
import NavigationSidebar from '@/components/common/NavigationSidebar.vue'
import ChatListSidebar from '@/components/chat/ChatListSidebar.vue'
import MessageHistoryModal from '@/components/chat/MessageHistoryModal.vue'
import AddMemberModal from '@/components/chat/AddMemberModal.vue'
import CreateReminderModal from '@/components/chat/CreateReminderModal.vue'
import CreatePollModal from '@/components/chat/CreatePollModal.vue'
import PollMessageCard from '@/components/chat/PollMessageCard.vue'
import PollDetailModal from '@/components/chat/PollDetailModal.vue'
import MediaLightboxModal from '@/components/chat/MediaLightboxModal.vue'
import ContactProfileCard from '@/components/contacts/ContactProfileCard.vue'
import { initGlobalWebSocket } from '@/services/websocket'
import { getRoomMembers } from '@/api/room.api'
import { http } from '@/api/http'
import UserAvatar from '@/components/common/UserAvatar.vue'
import { resolveFileUrl } from '@/api/storage.api';
import {
  scorePoll,
  detectPollFromConversation,
  isEligibleForPollButton,
  scoreReminder,
  isEligibleForReminderButton,
  detectReminderClustersFromConversation,
  resolveMessageAiIntents,
} from '@/utils/intent-detection'
import { enqueueAutoTranslate } from '@/utils/autoTranslateQueue'
import { generateThemeCssVars } from '@/constants/chatThemes'

// =============================================================================
// ███  PHẦN 1: KHỞI TẠO STORE, SIDEBAR PHẢI, TÌM KIẾM & MODAL (REMINDER)  █████
// =============================================================================

const chatStore = useChatStore()
const authStore = useAuthStore()
const route = useRoute()
const router = useRouter()

// Đồng bộ 2 chiều giữa URL (/chat/:roomId) và chatStore.activeRoomId
watch(
  () => chatStore.activeRoomId,
  (roomId) => {
    if (!roomId) return
    const targetPath = `/chat/${roomId}`
    if (route.path !== targetPath) {
      router.replace({ path: targetPath, query: route.query })
    }
  },
)

watch(
  () => route.params.roomId,
  (roomId) => {
    if (roomId && String(roomId) !== String(chatStore.activeRoomId)) {
      chatStore.selectRoom(roomId)
    }
  },
  { immediate: true },
)

// [AI OPTIMIZATION] Theo dõi tin nhắn mới tới trong phòng đang mở để tự động dịch realtime khi bật autoTranslate
const lastAutoTranslatedMsgId = ref(null)
watch(
  () => {
    const msgs = chatStore.messages
    return msgs?.length ? msgs[msgs.length - 1] : null
  },
  (latestMsg, prevMsg) => {
    if (!latestMsg || !prevMsg || latestMsg.messageId === prevMsg.messageId) return
    if (!authStore.user?.autoTranslate) return
    if (latestMsg.messageId === lastAutoTranslatedMsgId.value) return
    if (latestMsg.messageType && latestMsg.messageType !== 'TEXT') return
    if (latestMsg.isRevoked) return
    if (String(latestMsg.sender?.userId) === String(authStore.user?.userId)) return

    lastAutoTranslatedMsgId.value = latestMsg.messageId
    enqueueAutoTranslate({
      messageId: latestMsg.messageId,
      content: latestMsg.content,
      targetLang: authStore.user?.preferredLanguage || 'vi',
    })
  },
)

// [RESPONSIVE] Quản lý chuyển đổi Danh sách phòng <-> Khung chat trên Mobile
const { isMobile } = useResponsive()
const isMobileChatOpen = ref(false)

watch(
  () => chatStore.activeRoomId,
  (roomId) => {
    if (isMobile.value && roomId) {
      isMobileChatOpen.value = true
    }
  },
)

const handleMobileBackToList = () => {
  isMobileChatOpen.value = false
  isInfoSidebarOpen.value = false
  showSearchBar.value = false
  activePreviewFile.value = null
}

// [RESPONSIVE] Luôn mở khung chat trên Mobile khi bấm chọn phòng (fix lỗi bấm lại phòng cũ không mở)
const handleRoomSelected = () => {
  if (isMobile.value) {
    isInfoSidebarOpen.value = false
    isMobileChatOpen.value = true
  }
}

// [RESPONSIVE] Vuốt ngang xếp tầng 3 lớp thống nhất & mượt mà (ChatList -> ChatView -> InfoSidebar)
const swipeOffsetX = ref(0)
const infoSwipeOffsetX = ref(0)
const infoRevealOffsetX = ref(0) // Kéo từ phải sang trái để kéo dần InfoSidebar lớp 3 vào theo ngón tay
const isPeekingInfoSidebar = ref(false)
const isSwiping = ref(false)
let touchStartX = 0
let touchStartY = 0
let swipeLocked = false
let swipeIgnored = false

const handleChatTouchStart = (e) => {
  swipeIgnored = true
  // [RESPONSIVE] Tắt vuốt ngang khi đang mở Xem trước file (để người dùng vuốt ngang xem nội dung file bình thường)
  if (!isMobile.value || !isMobileChatOpen.value || activePreviewFile.value || !e.touches?.length) return
  // [RESPONSIVE] Tắt swipe xếp tầng khi đang mở bất kỳ popup/modal/emoji nào hoặc chạm vào vùng pending-files-bar / input
  if (
    document.querySelector('.emoji-picker-container, .modal-backdrop, .modal-overlay, .mobile-ctx-backdrop, .notification-popover-dropdown') ||
    e.target?.closest?.('.pending-files-bar, .emoji-picker-container, .more-actions-popover, .modal-backdrop, .modal-overlay, [role="dialog"], input[type="range"], .input_text, .chatInput-wrapper')
  ) {
    return
  }
  swipeIgnored = false
  touchStartX = e.touches[0].clientX
  touchStartY = e.touches[0].clientY
  swipeLocked = false
  isSwiping.value = false
  swipeOffsetX.value = 0
  infoSwipeOffsetX.value = 0
  infoRevealOffsetX.value = 0
  isPeekingInfoSidebar.value = false
}

const handleChatTouchMove = (e) => {
  if (swipeIgnored || !isMobile.value || !isMobileChatOpen.value || !e.touches?.length) return
  const dx = e.touches[0].clientX - touchStartX
  const dy = e.touches[0].clientY - touchStartY

  if (!swipeLocked) {
    if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 10) {
      return // Đang cuộn dọc tin nhắn -> bỏ qua swipe ngang
    }
    if (Math.abs(dx) > 14 && Math.abs(dx) > Math.abs(dy) * 1.2) {
      swipeLocked = true
      isSwiping.value = true
    } else {
      return
    }
  }

  const hasLayer3Open = isInfoSidebarOpen.value || Boolean(activePreviewFile.value) || showSearchBar.value

  if (hasLayer3Open) {
    // Lớp 3 (InfoSidebar / Search) đang mở: kéo sang phải để trượt đóng lớp 3, quay về ChatView lớp 2
    infoSwipeOffsetX.value = dx > 0 ? Math.min(dx * 0.9, window.innerWidth) : 0
    return
  }

  if (dx > 0) {
    // Lớp 2 (ChatView): kéo sang phải trượt lộ ChatList lớp 1
    isPeekingInfoSidebar.value = false
    infoRevealOffsetX.value = 0
    swipeOffsetX.value = Math.min(dx * 0.9, window.innerWidth)
  } else {
    // Kéo từ phải sang trái: hiện dần lớp 3 (InfoSidebar) trượt theo ngón tay với độ nặng dây thun nhẹ
    swipeOffsetX.value = 0
    isPeekingInfoSidebar.value = true
    infoRevealOffsetX.value = Math.max(dx * 0.82, -window.innerWidth)
  }
}

const handleChatTouchEnd = () => {
  if (!isSwiping.value) return
  const chatOffset = swipeOffsetX.value
  const infoOffset = infoSwipeOffsetX.value
  const revealOffset = infoRevealOffsetX.value
  isSwiping.value = false
  swipeOffsetX.value = 0
  infoSwipeOffsetX.value = 0
  infoRevealOffsetX.value = 0

  if (activePreviewFile.value) {
    if (infoOffset > 80) handleCloseFilePreview()
    return
  }
  if (showSearchBar.value) {
    if (infoOffset > 80) handleCloseSearch()
    return
  }
  if (isInfoSidebarOpen.value) {
    if (infoOffset > 80) isInfoSidebarOpen.value = false
    return
  }

  if (isPeekingInfoSidebar.value) {
    isPeekingInfoSidebar.value = false
    if (revealOffset < -85) {
      isInfoSidebarOpen.value = true
    }
    return
  }

  if (chatOffset > 85) {
    handleMobileBackToList()
  }
}

const mobileChatViewStyle = computed(() => {
  if (!isMobile.value || !isMobileChatOpen.value) return {}
  if (swipeOffsetX.value === 0) return {}
  return {
    transform: `translateX(${swipeOffsetX.value}px)`,
    transition: isSwiping.value ? 'none' : undefined,
  }
})

const mobileInfoSidebarStyle = computed(() => {
  if (!isMobile.value) return {}
  // Đang kéo từ phải sang trái để mở dần InfoSidebar
  if (isPeekingInfoSidebar.value && !isInfoSidebarOpen.value) {
    return {
      transform: `translateX(calc(100% + ${infoRevealOffsetX.value}px))`,
      transition: 'none',
      animation: 'none',
    }
  }
  const hasLayer3Open = isInfoSidebarOpen.value || showSearchBar.value
  if (!hasLayer3Open || infoSwipeOffsetX.value === 0) return {}
  return {
    transform: `translateX(${infoSwipeOffsetX.value}px)`,
    transition: isSwiping.value ? 'none' : undefined,
  }
})

// [RESPONSIVE] Trên Mobile, bấm kết quả trong tìm kiếm sẽ tự đóng trang tìm kiếm để hiện tin nhắn
const handleJumpFromSearch = (messageId) => {
  if (isMobile.value) {
    showSearchBar.value = false
  }
  handleScrollToMessage(messageId)
}

// Quản lý chủ đề giao diện (Theme & Wallpaper) cho phòng chat hiện tại
const currentRoomTheme = computed(() => {
  return chatStore.getRoomTheme(chatStore.activeRoomId)
})
const themeCssVars = computed(() => {
  return generateThemeCssVars(currentRoomTheme.value)
})

// Quản lý tìm kiếm tin nhắn trong phòng (In-Room Message Search)
const showSearchBar = ref(false)
const currentSearchKeyword = ref('')

// Quản lý thanh thông tin phòng chat bên phải (Chat Info Sidebar) & Modal Thêm thành viên / Tạo lịch hẹn
// [RESPONSIVE] Chỉ nhớ trạng thái mở InfoSidebar trên màn hình rộng (> 1200px), thu gọn tự đóng trước để không bóp khung chat
const isInfoSidebarOpen = ref(
  typeof window !== 'undefined' && window.innerWidth > 1200
    ? localStorage.getItem('isChatInfoSidebarOpen') === 'true'
    : false,
)

let lastWindowWidth = typeof window !== 'undefined' ? window.innerWidth : 1440
const handleWindowResizeCloseInfo = () => {
  if (typeof window === 'undefined') return
  const currentWidth = window.innerWidth
  // Chỉ tự đóng InfoSidebar khi chiều rộng thực sự thu nhỏ qua mốc 1200px (tránh bàn phím ảo mobile làm đóng sidebar)
  if (lastWindowWidth > 1200 && currentWidth <= 1200 && isInfoSidebarOpen.value) {
    isInfoSidebarOpen.value = false
  }
  lastWindowWidth = currentWidth
}
onMounted(() => window.addEventListener('resize', handleWindowResizeCloseInfo))
onUnmounted(() => window.removeEventListener('resize', handleWindowResizeCloseInfo))
const isNotificationMuted = ref(false)
const showAddMemberModal = ref(false)
const showCreateReminderModal = ref(false)
const showCreatePollModal = ref(false)

// State quản lý Gợi ý Poll & Reminder bằng AI
const pollPrefillData = ref(null)
const suggestingPollMessageId = ref(null) // ID tin nhắn đang loading gợi ý poll
const reminderPrefillData = ref(null)
const suggestingReminderMessageId = ref(null) // ID tin nhắn đang loading gợi ý lịch hẹn
const conversationClusterAnchorIds = ref(new Set()) // Lưu các anchorId từ phát hiện cụm hội thoại cho Poll
const pollCoveredIds = ref(new Set()) // Lưu các ID tin nhắn phụ trong cụm Poll
const reminderClusterAnchorIds = ref(new Set()) // Lưu các anchorId từ phát hiện cụm hội thoại cho Lịch hẹn
const reminderCoveredIds = ref(new Set()) // Lưu các ID tin nhắn phụ trong cụm Lịch hẹn
const aiSuggestionCache = new Map() // Cache gợi ý AI theo "POLL:msgId" hoặc "REMINDER:msgId"
const messageAiIntentCache = new Map() // Cache phân giải intent theo msgId để tránh re-calc khi re-render

// Quản lý Modal Xem chi tiết bình chọn (được nâng lên cấp ChatView để không bị unmount khi danh sách tin nhắn thay đổi)
const activeDetailPollId = ref(null)
const showPollDetailModal = ref(false)
const detailClosingPoll = ref(false)

// Quản lý Modal Xem hồ sơ thành viên khi click vào thẻ tag mention trong tin nhắn
const selectedUserProfile = ref(null)

// Quản lý Sidebar Xem trước & Chỉnh sửa nhanh Tệp tin bên phải (File Preview Drawer)
const activePreviewFile = ref(null)

const wasInfoSidebarOpenBeforePreview = ref(false)

const handleOpenFilePreview = (fileData) => {
  activePreviewFile.value = fileData
  // Ghi nhớ xem sidebar thông tin phòng chat có đang mở không để khôi phục khi đóng preview
  wasInfoSidebarOpenBeforePreview.value = isInfoSidebarOpen.value
  // Đóng các drawer khác để không đụng layout
  showSearchBar.value = false
  isInfoSidebarOpen.value = false
}

const handleCloseFilePreview = () => {
  activePreviewFile.value = null
  // Khôi phục lại trạng thái thanh info sidebar nếu trước đó người dùng đã mở
  if (wasInfoSidebarOpenBeforePreview.value) {
    isInfoSidebarOpen.value = true
    wasInfoSidebarOpenBeforePreview.value = false
  }
}

const handleFileResent = () => {
  nextTick(() => {
    scrollToBottom()
  })
}

const handleOpenUserProfile = ({ userId, username }) => {
  const roomId = chatStore.activeRoomId
  const members = (roomId && chatStore.roomMembersByRoom[String(roomId)]) || []
  const targetMember = members.find(
    (m) =>
      (userId && String(m.userId) === String(userId)) ||
      (username && (m.username === username || m.fullName === username))
  )

  const targetId = targetMember?.userId || userId
  const isMe = !!(authStore.user?.userId && targetId === authStore.user.userId)
  const isCreator = targetMember?.roomMemberRole === 'CREATOR'
  const isAdmin = targetMember?.roomMemberRole === 'ADMIN'

  selectedUserProfile.value = {
    id: targetId,
    name: targetMember?.username || targetMember?.fullName || username || 'Thành viên',
    role: isCreator
      ? 'Người tạo nhóm'
      : isAdmin
        ? 'Quản trị viên'
        : isMe
          ? 'Bạn (Thành viên)'
          : 'Thành viên',
    avatar: resolveFileUrl(targetMember?.avatarUrl || targetMember?.avatar || ''),
    online: targetMember?.status === 'ACTIVE' || targetMember?.isOnline || false,
    statusText: targetMember?.status === 'ACTIVE' ? 'Đang hoạt động' : 'Offline',
    bio: targetMember?.bio || targetMember?.description || 'Thành viên trong phòng trò chuyện.',
    isMe,
    isCreator,
    isAdmin,
    email: targetMember?.email || '',
    phone: targetMember?.phone || '',
    gender: targetMember?.gender || ''
  }
}

const closeUserProfile = () => {
  selectedUserProfile.value = null
}

const handleDirectMessageWithUser = async (contact) => {
  selectedUserProfile.value = null
  if (!contact?.id || contact.id === authStore.user?.userId) return
  await chatStore.startDirectChat(contact.id)
}

// =============================================================================
// THÔNG BÁO TIN NHẮN ĐƯỢC NHẮC TỚI CHƯA ĐỌC ("ĐÃ NHẮC TỚI BẠN")
// =============================================================================
const unreadMentionMessage = ref(null)

// Kiểm tra xem tin nhắn có nhắc tên chính mình (@all, @username hoặc mentionedUserIds)
const isMessageMentioningMe = (msg) => {
  if (!msg || isMyMessage(msg) || !msg.content) return false
  const lower = String(msg.content).toLowerCase()
  const myUname = authStore.user?.username?.toLowerCase()
  if (lower.includes('@all')) return true
  if (myUname && lower.includes(`@${myUname}`)) return true
  if (Array.isArray(msg.mentionedUserIds) && authStore.user?.userId && msg.mentionedUserIds.includes(authStore.user.userId)) {
    return true
  }
  return false
}

// Nhảy tới tin nhắn được tag gần nhất khi click vào popup
const handleJumpToMention = async () => {
  if (!unreadMentionMessage.value) return
  const targetId = unreadMentionMessage.value.messageId
  unreadMentionMessage.value = null
  await handleScrollToMessage(targetId)
}

// Đóng popup nhắc tên thủ công
const dismissMentionAlert = () => {
  unreadMentionMessage.value = null
}

const activeDetailPoll = computed(() => {
  if (!activeDetailPollId.value) return null
  const rId = String(chatStore.activeRoomId || '')
  const list = chatStore.pollsByRoom[rId] || []
  return list.find((p) => String(p.pollId) === String(activeDetailPollId.value)) || null
})

const handleOpenPollDetail = (poll) => {
  if (!poll?.pollId) return
  activeDetailPollId.value = poll.pollId
  showPollDetailModal.value = true
}

const handleDetailToggleOption = async (option) => {
  const poll = activeDetailPoll.value
  if (!poll || !poll.isActive || !option) return
  const pollId = poll.pollId
  const roomId = chatStore.activeRoomId
  if (!pollId || !roomId) return

  let wantedOptionIds = []
  const currentVotedIds = (poll.options || [])
    .filter((o) => o.votedByMe)
    .map((o) => o.pollOptionId)

  if (option.votedByMe) {
    wantedOptionIds = currentVotedIds.filter((id) => id !== option.pollOptionId)
  } else {
    wantedOptionIds = [...currentVotedIds, option.pollOptionId]
  }

  try {
    await chatStore.voteRoomPoll(roomId, pollId, wantedOptionIds)
  } catch (err) {
    console.error('Lỗi bỏ phiếu từ modal chi tiết:', err)
  }
}

const handleDetailAddOption = async (text) => {
  const poll = activeDetailPoll.value
  if (!poll || !poll.isActive || !text) return
  try {
    await chatStore.addOptionToRoomPoll(chatStore.activeRoomId, poll.pollId, text)
  } catch (err) {
    console.error('Lỗi thêm phương án từ modal chi tiết:', err)
  }
}

const handleDetailClosePoll = async () => {
  const poll = activeDetailPoll.value
  if (!poll || !poll.isActive) return
  if (!confirm('Bạn có chắc chắn muốn kết thúc cuộc bình chọn này không?')) return

  try {
    detailClosingPoll.value = true
    await chatStore.closeRoomPoll(chatStore.activeRoomId, poll.pollId)
  } catch (err) {
    console.error('Lỗi đóng poll từ modal chi tiết:', err)
  } finally {
    detailClosingPoll.value = false
  }
}

// Cờ xác định có sidebar bên phải nào đang mở hay không (Tìm kiếm, Thông tin phòng hoặc Xem trước tệp)
const isRightDrawerOpen = computed(() => Boolean(showSearchBar.value || isInfoSidebarOpen.value || activePreviewFile.value))

const handleOpenCreateReminder = async () => {
  if (!chatStore.activeRoomId) return
  if (chatStore.activeRoom?.roomType === 'GROUP' && chatStore.activeRoomMembers.length === 0) {
    await chatStore.fetchRoomMembers(chatStore.activeRoomId)
  }
  reminderPrefillData.value = null
  showCreateReminderModal.value = true
}

const handleOpenCreatePoll = () => {
  if (!chatStore.activeRoomId) return
  pollPrefillData.value = null
  showCreatePollModal.value = true
}

/// ---- XỬ LÝ AI CHO POLL ---- ///
// Tập hợp các messageId đã từng làm nguồn cho Poll (lấy từ dữ liệu liên kết nếu có)
const usedAsPollSourceSet = computed(() => {
  const rId = String(chatStore.activeRoomId || '')
  const polls = chatStore.pollsByRoom[rId] || []
  const set = new Set()
  polls.forEach((p) => {
    if (p.messageId) set.add(String(p.messageId))
    if (Array.isArray(p.sourceMessageIds)) {
      p.sourceMessageIds.forEach((id) => set.add(String(id)))
    }
  })
  return set
})

// Bộ nhớ đệm phân giải intent cho từng tin nhắn (tránh tính lại lặp đi lặp lại khi re-render)
const getResolvedAiIntentForMessage = (msg) => {
  if (!msg || !msg.messageId) return { showPoll: false, showReminder: false }
  const msgId = String(msg.messageId)
  if (messageAiIntentCache.has(msgId)) {
    return messageAiIntentCache.get(msgId)
  }

  const resolved = resolveMessageAiIntents({
    msg,
    isGroupRoom: chatStore.activeRoom?.roomType === 'GROUP',
    usedAsPollSourceSet: usedAsPollSourceSet.value,
    usedAsReminderSourceSet: null,
    pollClusterAnchorIds: conversationClusterAnchorIds.value,
    pollCoveredIds: pollCoveredIds.value,
    reminderClusterAnchorIds: reminderClusterAnchorIds.value,
    reminderCoveredIds: reminderCoveredIds.value,
  })

  messageAiIntentCache.set(msgId, resolved)
  return resolved
}

// Kiểm tra xem tin nhắn có nên hiển thị nút Tạo poll (tại hàng thời gian) hay không
const shouldShowPollButtonForMessage = (msg) => {
  // Tắt hoàn toàn bắt ý định (intent-detection) khi người dùng tắt gợi ý AI trong Cài đặt
  if (authStore.user?.aiSuggestionsEnabled === false) return false
  if (!msg || !msg.messageId || !msg.content) return false
  if (chatStore.activeRoom?.roomType === 'DIRECT') return false // Direct chat không có poll

  const msgId = String(msg.messageId)

  // 1. Kiểm tra điều kiện hợp lệ chung
  const eligible = isEligibleForPollButton(
    {
      type: msg.messageType,
      revoked: Boolean(msg.isRevoked),
      createdAt: msg.createdAt ? new Date(msg.createdAt).getTime() : Date.now(),
      id: msgId,
    },
    {
      usedAsPollSource: usedAsPollSourceSet.value,
    },
  )
  if (!eligible) return false

  // 2. Nếu nằm trong danh sách anchor của cụm hội thoại -> hiện nút
  if (conversationClusterAnchorIds.value.has(msgId)) {
    return true
  }

  // 3. Chấm điểm theo từng tin (cache lại kết quả)
  if (!messagePollScores.has(msgId)) {
    const res = scorePoll(msg.content)
    messagePollScores.set(msgId, res.shouldSuggest)
  }
  return messagePollScores.get(msgId)
}

// Bắt cụm hội thoại cho Poll và Lịch hẹn (Reminder) khi danh sách tin nhắn hoặc phòng thay đổi
watch(
  [() => chatStore.messages.length, () => chatStore.activeRoomId],
  () => {
    messageAiIntentCache.clear()

    // 1. Quét cụm hội thoại cho Poll (chỉ áp dụng phòng nhóm)
    if (chatStore.activeRoom?.roomType === 'GROUP' && (chatStore.messages?.length || 0) >= 3) {
      const normalizedMsgs = chatStore.messages.map((m) => ({
        id: String(m.messageId),
        senderId: String(m.sender?.userId || m.senderId || ''),
        text: m.content || '',
        createdAt: m.createdAt ? new Date(m.createdAt).getTime() : Date.now(),
        type: m.messageType || 'TEXT',
        revoked: Boolean(m.isRevoked),
      }))

      const cluster = detectPollFromConversation(normalizedMsgs)
      if (cluster && cluster.anchorId) {
        conversationClusterAnchorIds.value = new Set([String(cluster.anchorId)])
        if (cluster.coversIds && Array.isArray(cluster.coversIds)) {
          pollCoveredIds.value = new Set(cluster.coversIds.map(String))
        } else {
          pollCoveredIds.value = new Set()
        }
      } else {
        conversationClusterAnchorIds.value = new Set()
        pollCoveredIds.value = new Set()
      }
    } else {
      conversationClusterAnchorIds.value = new Set()
      pollCoveredIds.value = new Set()
    }

    // 2. Quét cụm hội thoại cho Lịch hẹn (Reminder)
    if (authStore.user?.aiSuggestionsEnabled === false) return
    if (chatStore.activeRoom?.roomType === 'DIRECT') return
    const rawList = chatStore.messages || []
    if (rawList.length >= 2) {
      const normalizedMsgs = rawList.map((m) => ({
        id: String(m.messageId),
        senderId: String(m.sender?.userId || m.senderId || ''),
        text: m.content || '',
        createdAt: m.createdAt ? new Date(m.createdAt).getTime() : Date.now(),
        type: m.messageType || 'TEXT',
        revoked: Boolean(m.isRevoked),
      }))

      const clusterRes = detectReminderClustersFromConversation(normalizedMsgs)
      reminderClusterAnchorIds.value = clusterRes.anchorIds || new Set()
      reminderCoveredIds.value = clusterRes.coveredIds || new Set()
    } else {
      reminderClusterAnchorIds.value = new Set()
      reminderCoveredIds.value = new Set()
    }
  },
  { immediate: true },
)

// Xử lý khi người dùng bấm nút Tạo poll từ tin nhắn (hoặc menu 3 chấm)
const handleSuggestPollFromMessage = async (messageId) => {
  if (!chatStore.activeRoomId || !messageId) return
  if (suggestingPollMessageId.value) return // Đang phân tích

  const cacheKey = `POLL:${messageId}`
  if (aiSuggestionCache.has(cacheKey)) {
    pollPrefillData.value = aiSuggestionCache.get(cacheKey)
    showCreatePollModal.value = true
    return
  }

  try {
    suggestingPollMessageId.value = messageId
    const res = await chatStore.suggestAiContent(chatStore.activeRoomId, 'POLL', messageId)

    if (res && res.found && res.data) {
      const dataToFill = {
        question: res.data.question || '',
        options: res.data.options || ['', ''],
        sourceMessageIds: res.sourceMessageIds || [messageId],
        isAiGenerated: true,
      }
      aiSuggestionCache.set(cacheKey, dataToFill)
      pollPrefillData.value = dataToFill
      showCreatePollModal.value = true
    } else {
      // AI không phát hiện đủ phương án -> mở modal với câu hỏi là nội dung tin nhắn để tạo thủ công
      const targetMsg = chatStore.messages.find((m) => String(m.messageId) === String(messageId))
      pollPrefillData.value = {
        question: targetMsg?.content ? targetMsg.content.slice(0, 100) : '',
        options: ['', ''],
        sourceMessageIds: [messageId],
        isAiGenerated: false,
      }
      showCreatePollModal.value = true
    }
  } catch (err) {
    console.error('Lỗi nhận diện bình chọn bằng AI:', err)
    const targetMsg = chatStore.messages.find((m) => String(m.messageId) === String(messageId))
    pollPrefillData.value = {
      question: targetMsg?.content ? targetMsg.content.slice(0, 100) : '',
      options: ['', ''],
      sourceMessageIds: [messageId],
      isAiGenerated: false,
    }
    showCreatePollModal.value = true
  } finally {
    suggestingPollMessageId.value = null
  }
}

/// ---- XỬ LÝ AI CHO LỊCH HẸN (REMINDER) ---- ///
const shouldShowReminderButtonForMessage = (msg) => {
  return getResolvedAiIntentForMessage(msg).showReminder
}

const handleSuggestReminderFromMessage = async (messageId) => {
  if (!chatStore.activeRoomId || !messageId) return
  if (suggestingReminderMessageId.value) return // Đang phân tích

  const cacheKey = `REMINDER:${messageId}`
  if (aiSuggestionCache.has(cacheKey)) {
    reminderPrefillData.value = aiSuggestionCache.get(cacheKey)
    if (chatStore.activeRoom?.roomType === 'GROUP' && chatStore.activeRoomMembers.length === 0) {
      await chatStore.fetchRoomMembers(chatStore.activeRoomId)
    }
    showCreateReminderModal.value = true
    return
  }

  try {
    suggestingReminderMessageId.value = String(messageId)
    const res = await chatStore.suggestAiContent(chatStore.activeRoomId, 'REMINDER', messageId)

    if (chatStore.activeRoom?.roomType === 'GROUP' && chatStore.activeRoomMembers.length === 0) {
      await chatStore.fetchRoomMembers(chatStore.activeRoomId)
    }

    if (res && res.found && res.data) {
      const dataToFill = {
        title: res.data.title || '',
        description: res.data.description || '',
        startAt: res.data.startAt || null,
        endAt: res.data.endAt || null,
        sourceMessageIds: res.sourceMessageIds || [messageId],
        isAiGenerated: true,
      }
      aiSuggestionCache.set(cacheKey, dataToFill)
      reminderPrefillData.value = dataToFill
      showCreateReminderModal.value = true
    } else {
      const targetMsg = chatStore.messages.find((m) => String(m.messageId) === String(messageId))
      reminderPrefillData.value = {
        title: targetMsg?.content ? targetMsg.content.slice(0, 50) : '',
        description: targetMsg?.content || '',
        startAt: null,
        endAt: null,
        sourceMessageIds: [messageId],
        isAiGenerated: false,
      }
      showCreateReminderModal.value = true
    }
  } catch (err) {
    console.error('Lỗi nhận diện lịch hẹn bằng AI:', err)
    const targetMsg = chatStore.messages.find((m) => String(m.messageId) === String(messageId))
    reminderPrefillData.value = {
      title: targetMsg?.content ? targetMsg.content.slice(0, 50) : '',
      description: targetMsg?.content || '',
      startAt: null,
      endAt: null,
      sourceMessageIds: [messageId],
      isAiGenerated: false,
    }
    showCreateReminderModal.value = true
  } finally {
    suggestingReminderMessageId.value = null
  }
}

// Quản lý trình xem ảnh / video toàn màn hình (Media Lightbox)
const showMediaLightbox = ref(false)
const lightboxMediaList = ref([])
const lightboxInitialIndex = ref(0)

/**
 * Mở xem ảnh / video toàn màn hình
 * @param {object} targetMedia { type: 'IMAGE'|'VIDEO', url: string }
 */
const handleOpenMediaPreview = (targetMedia) => {
  if (!targetMedia || !targetMedia.url) return

  // Tạm dừng mọi video đang phát trong khung chat trước khi mở Modal
  try {
    document.querySelectorAll('.chat-body video').forEach((v) => {
      if (!v.paused) {
        v.pause()
      }
    })
  } catch (e) {
    console.warn('Lỗi tạm dừng video ngoài khung chat:', e)
  }

  // Gom toàn bộ ảnh và video trong phòng thành danh sách xem liên tục và sắp xếp theo thời gian cũ -> mới (ASC)
  // để: Bấm Mũi tên Phải (Next) -> Sang ảnh/video mới hơn (mới nhất nằm cuối mảng)
  //     Bấm Mũi tên Trái (Prev) -> Xem lại ảnh/video cũ hơn
  const allMedia = [
    ...(roomMediaData.value?.images || []),
    ...(roomMediaData.value?.videos || []),
  ].sort((a, b) => {
    const tA = a.createdAt ? new Date(a.createdAt).getTime() : 0
    const tB = b.createdAt ? new Date(b.createdAt).getTime() : 0
    return tA - tB
  })

  // Tìm index của file được click (chuẩn hóa so sánh URL hoặc storage key)
  const targetUrl = String(targetMedia.url || '').trim()
  const cleanKey = (val) => String(val || '').split('?')[0].trim()

  let foundIdx = allMedia.findIndex((m) => {
    const mUrl = cleanKey(m.url || m.content)
    const tUrl = cleanKey(targetUrl)
    return mUrl === tUrl || mUrl.endsWith(tUrl) || tUrl.endsWith(mUrl)
  })

  if (foundIdx === -1) {
    // Nếu chưa có trong danh sách tổng hợp (ví dụ vừa gửi xong), thêm vào danh sách và chọn nó
    allMedia.push({
      url: targetUrl,
      type: targetMedia.type || 'IMAGE',
      name: 'Phương tiện',
      createdAt: new Date().toISOString(),
    })
    foundIdx = allMedia.length - 1
  }

  lightboxMediaList.value = allMedia
  lightboxInitialIndex.value = foundIdx
  showMediaLightbox.value = true
}

const refreshRoomMembers = async () => {
  if (!chatStore.activeRoomId) return
  await chatStore.fetchRoomMembers(chatStore.activeRoomId)
}

const handleToggleSearch = () => {
  showSearchBar.value = !showSearchBar.value
  if (showSearchBar.value) {
    isInfoSidebarOpen.value = false
    activePreviewFile.value = null
  } else {
    currentSearchKeyword.value = ''
  }
}

const handleCloseSearch = () => {
  showSearchBar.value = false
  currentSearchKeyword.value = ''
}

const handleUpdateSearchKeyword = (keyword) => {
  currentSearchKeyword.value = keyword
}

const handleToggleInfo = () => {
  isInfoSidebarOpen.value = !isInfoSidebarOpen.value
  localStorage.setItem('isChatInfoSidebarOpen', String(isInfoSidebarOpen.value))
  if (isInfoSidebarOpen.value) {
    showSearchBar.value = false
    activePreviewFile.value = null
    currentSearchKeyword.value = ''
    if (chatStore.activeRoomId) {
      chatStore.fetchRoomMembers(chatStore.activeRoomId)
      chatStore.fetchRoomMedia(chatStore.activeRoomId)
    }
  }
}

const handleCloseInfo = () => {
  isInfoSidebarOpen.value = false
  localStorage.setItem('isChatInfoSidebarOpen', 'false')
}

const handleMuteNotification = async (isMuted) => {
  isNotificationMuted.value = isMuted
  const roomId = chatStore.activeRoomId
  if (!roomId) return
  try {
    await http.put(`/rooms/${roomId}/mute`, null, { params: { muted: isMuted } })
    const idx = chatStore.rooms.findIndex((r) => String(r.roomId) === String(roomId))
    if (idx !== -1) {
      chatStore.rooms[idx] = { ...chatStore.rooms[idx], isMuted, muted: isMuted }
    }
  } catch (err) {
    console.error('Lỗi cập nhật tắt/bật thông báo phòng:', err)
  }
}

const handleGlobalKeyDown = (e) => {
  if ((e.ctrlKey || e.metaKey) && (e.key === 'f' || e.key === 'F')) {
    e.preventDefault()
    isInfoSidebarOpen.value = false
    activePreviewFile.value = null
    showSearchBar.value = true
  } else if (e.key === 'Escape') {
    if (activePreviewFile.value) {
      handleCloseFilePreview()
    } else if (showSearchBar.value) {
      handleCloseSearch()
    } else if (isInfoSidebarOpen.value) {
      handleCloseInfo()
    }
  }
}

// Tổng hợp danh sách File phương tiện (Ảnh, Video, Tài liệu) từ Pinia Store (Toàn bộ trong phòng)
const roomMediaData = computed(() => {
  const storeMedia = chatStore.roomMedia
  if (
    storeMedia &&
    (storeMedia.images?.length > 0 || storeMedia.videos?.length > 0 || storeMedia.files?.length > 0)
  ) {
    return storeMedia
  }

  // Fallback từ các tin nhắn hiện có
  const images = []
  const videos = []
  const files = []

  ;(chatStore.messages || []).forEach((m) => {
    if (m.isRevoked) return
    const content = m.content || ''
    const isVid = m.messageType === 'VIDEO' || content.match(/\.(mp4|mov|webm|avi|mkv|m4v)$/i)
    const isImg = !isVid && (m.messageType === 'IMAGE' || content.match(/\.(jpg|jpeg|png|gif|webp|bmp|svg)$/i))

    if (isVid) {
      videos.push({
        id: m.messageId,
        url: m.content,
        name: 'Video',
        type: 'VIDEO',
        createdAt: m.createdAt,
      })
    } else if (isImg) {
      images.push({
        id: m.messageId,
        url: m.content,
        name: 'Hình ảnh',
        type: 'IMAGE',
        createdAt: m.createdAt,
      })
    } else if (m.messageType === 'FILE' || m.messageType === 'DOCUMENT') {
      files.push({
        id: m.messageId,
        url: m.content,
        name: m.content?.split('/').pop() || 'Tài liệu',
        size: 'Đính kèm',
        type: 'FILE',
        createdAt: m.createdAt,
      })
    }
  })

  const sortByDateDesc = (a, b) => {
    const tA = a.createdAt ? new Date(a.createdAt).getTime() : 0
    const tB = b.createdAt ? new Date(b.createdAt).getTime() : 0
    return tB - tA
  }
  images.sort(sortByDateDesc)
  videos.sort(sortByDateDesc)
  files.sort(sortByDateDesc)

  return { images, videos, files }
})

// =============================================================================
// ██  PHẦN 2: ONLINE/OFFLINE, ĐỊNH DẠNG THỜI GIAN & GỘP BONG BÓNG TIN NHẮN  ███
// =============================================================================

const ticker = ref(Date.now()) // Bộ đếm thời gian cập nhật lại thời gian offline mỗi 30 giây
let tickerTimer = null

/**
 * Chuẩn hóa URL hiển thị ảnh (Avatar hoặc hình ảnh đính kèm)
 */
const getImageUrl = (path) => {
  if (!path) return '';
  if (path.startsWith('http://') || path.startsWith('https://') || path.startsWith('blob:')) {
    return path;
  }
  return resolveFileUrl(path);
};

/**
 * Định dạng trạng thái hiện diện (Online / Offline / Thời gian offline)
 * - Nếu đang online: "Đang hoạt động"
 * - Nếu là nhóm: "Nhóm trò chuyện"
 * - Nếu offline dưới 1 phút: "Vừa mới truy cập"
 * - Nếu offline trên 1 phút: "Đã offline X phút trước" / "X giờ trước" / "X ngày trước"
 */
const formatPresenceStatus = (room) => {
  const _now = ticker.value // Kích hoạt tính phản ứng khi ticker nhảy
  if (!room) return ''
  if (room.roomType === 'GROUP') {
    return 'Nhóm trò chuyện'
  }
  if (room.isOnline) {
    return 'Đang hoạt động'
  }
  if (!room.lastSeenAt) {
    return 'Offline'
  }

  const lastSeen = new Date(room.lastSeenAt)
  if (isNaN(lastSeen.getTime())) {
    return 'Offline'
  }

  const diffMs = _now - lastSeen.getTime()
  const diffMinutes = Math.floor(diffMs / 60000)

  if (diffMinutes < 1) {
    return 'Vừa mới truy cập'
  }
  if (diffMinutes < 60) {
    return `Đã offline ${diffMinutes} phút trước`
  }
  const diffHours = Math.floor(diffMinutes / 60)
  if (diffHours < 24) {
    return `Đã offline ${diffHours} giờ trước`
  }
  const diffDays = Math.floor(diffHours / 24)
  return `Đã offline ${diffDays} ngày trước`
}

/**
 * Kiểm tra xem tin nhắn có phải do chính người dùng hiện tại gửi đi hay không
 * @param {object} msg Đối tượng tin nhắn (MessageResponse)
 */
const isMyMessage = (msg) => {
  if (!msg || !msg.sender) return false
  const currentUserId = authStore.user?.userId
  if (currentUserId && msg.sender.userId) {
    return String(msg.sender.userId) === String(currentUserId)
  }
  if (authStore.user?.username && msg.sender.username) {
    return msg.sender.username === authStore.user.username
  }
  return msg.sender.userId === 'me'
}

/**
 * Định dạng chuỗi thời gian tin nhắn dạng HH:mm (vd: 15:45)
 */
const formatTime = (isoString) => {
  if (!isoString) return ''
  try {
    const d = new Date(isoString)
    if (isNaN(d.getTime())) return ''
    const hours = String(d.getHours()).padStart(2, '0')
    const minutes = String(d.getMinutes()).padStart(2, '0')
    return `${hours}:${minutes}`
  } catch {
    return ''
  }
}

/**
 * Nhận diện tin nhắn SYSTEM dạng mốc thời gian cũ trong DB (vd: "14:35 05/11/2026")
 * để ẩn đi, tránh hiển thị trùng lặp với mốc thời gian tự động của Frontend.
 */
const isLegacyTimeLogMessage = (msg) => {
  if (!msg || msg.messageType !== 'SYSTEM') return false;
  const content = String(msg.content || '').trim();
  return /^\d{1,2}:\d{2}(\s+\d{1,2}\/\d{1,2}(\/\d{2,4})?)?$/.test(content);
};

/**
 * Định dạng mốc phân chia thời gian giữa các cuộc trò chuyện (Time Divider):
 * - Hôm nay: "Hôm nay, 14:35"
 * - Hôm qua: "Hôm qua, 14:35"
 * - Cùng năm: "14:35, 14/11"
 * - Khác năm: "14:35, 14/11/2025"
 */
const formatTimeDivider = (isoString) => {
  if (!isoString) return '';
  try {
    const d = new Date(isoString);
    if (isNaN(d.getTime())) return '';

    const now = new Date();
    const hours = String(d.getHours()).padStart(2, '0');
    const minutes = String(d.getMinutes()).padStart(2, '0');
    const timeStr = `${hours}:${minutes}`;

    const isToday = d.toDateString() === now.toDateString();
    if (isToday) {
      return `Hôm nay, ${timeStr}`;
    }

    const yesterday = new Date(now);
    yesterday.setDate(now.getDate() - 1);
    const isYesterday = d.toDateString() === yesterday.toDateString();
    if (isYesterday) {
      return `Hôm qua, ${timeStr}`;
    }

    const day = String(d.getDate()).padStart(2, '0');
    const month = String(d.getMonth() + 1).padStart(2, '0');
    const year = d.getFullYear();

    if (year === now.getFullYear()) {
      return `${timeStr}, ${day}/${month}`;
    }

    return `${timeStr}, ${day}/${month}/${year}`;
  } catch {
    return '';
  }
};

/**
 * Kiểm tra xem có nên hiển thị mốc phân chia thời gian (Time Divider) trước tin nhắn thứ idx hay không
 * Hiển thị khi:
 * 1. Là tin nhắn đầu tiên trong danh sách (idx === 0)
 * 2. Khoảng cách thời gian giữa tin hiện tại và tin hợp lệ liền trước >= 5 phút (300,000 ms)
 * 3. Hoặc chuyển sang ngày mới (khác ngày)
 */
const shouldShowTimeDivider = (idx) => {
  const current = chatStore.messages[idx];
  if (!current || !current.createdAt) return false;
  if (isLegacyTimeLogMessage(current)) return false;

  // Tìm tin nhắn hợp lệ liền trước (bỏ qua các tin nhắn time log cũ nếu có trong DB)
  let prev = null;
  for (let i = idx - 1; i >= 0; i--) {
    const msg = chatStore.messages[i];
    if (!isLegacyTimeLogMessage(msg)) {
      prev = msg;
      break;
    }
  }

  // Nếu không có tin nhắn hợp lệ nào trước đó -> đây là tin đầu tiên -> hiển thị mốc giờ
  if (!prev || !prev.createdAt) return true;

  const prevDate = new Date(prev.createdAt);
  const currDate = new Date(current.createdAt);
  const prevTime = prevDate.getTime();
  const currTime = currDate.getTime();

  if (isNaN(prevTime) || isNaN(currTime)) return false;

  // Nếu khác ngày -> luôn hiện mốc ngày mới
  if (prevDate.toDateString() !== currDate.toDateString()) {
    return true;
  }

  // Cùng ngày -> hiển thị nếu cách nhau >= 5 phút (5 * 60 * 1000 ms)
  return Math.abs(currTime - prevTime) >= 5 * 60 * 1000;
};

/**
 * Kiểm tra xem 2 tin nhắn có cùng người gửi hay không
 */
const isSameSender = (msg1, msg2) => {
  if (!msg1 || !msg2) return false
  const isMsg1Mine = isMyMessage(msg1)
  const isMsg2Mine = isMyMessage(msg2)
  if (isMsg1Mine !== isMsg2Mine) return false
  if (!isMsg1Mine) {
    const id1 = msg1.sender?.userId || msg1.sender?.username
    const id2 = msg2.sender?.userId || msg2.sender?.username
    return id1 === id2
  }
  return true
}

/**
 * Kiểm tra xem khoảng cách thời gian giữa 2 tin nhắn có trong vòng 2 phút hay không
 */
const isCloseInTime = (msg1, msg2) => {
  if (!msg1?.createdAt || !msg2?.createdAt) return false
  const t1 = new Date(msg1.createdAt).getTime()
  const t2 = new Date(msg2.createdAt).getTime()
  if (isNaN(t1) || isNaN(t2)) return false
  return Math.abs(t2 - t1) <= 2 * 60 * 1000
}

/**
 * Danh sách các loại tin nhắn thông thường cho phép gộp bubble bo góc (Whitelist)
 * Các loại Card tương tác độc lập (POLL, REMINDER, CALL_LOG...) và SYSTEM sẽ không nằm trong nhóm này.
 */
const MERGEABLE_TYPES = new Set(['TEXT', 'IMAGE', 'FILE', 'LINK'])

/**
 * Kiểm tra xem một tin nhắn có thuộc nhóm cho phép gộp bubble bo góc hay không
 */
const isMergeable = (msg) => {
  if (!msg || msg.isEvent) return false
  const type = msg.messageType || 'TEXT'
  return MERGEABLE_TYPES.has(type)
}

/**
 * Tin nhắn thứ idx có phải là tin nhắn liên tiếp (consecutive) tiếp nối tin trước đó không?
 */
const isConsecutiveMessage = (idx) => {
  if (idx <= 0) return false
  const current = chatStore.messages[idx]
  const prev = chatStore.messages[idx - 1]
  if (!isMergeable(current) || !isMergeable(prev)) return false
  return isSameSender(current, prev) && isCloseInTime(current, prev)
}

/**
 * Có hiển thị mốc thời gian ở tin nhắn thứ idx không?
 * Chỉ hiển thị ở tin nhắn cuối cùng của chuỗi tin nhắn liên tiếp (hoặc khi tin sau khác người gửi / cách > 2 phút / là thẻ Card hoặc SYSTEM)
 */
const shouldShowTime = (idx) => {
  const current = chatStore.messages[idx]
  if (!isMergeable(current)) return true
  if (idx >= chatStore.messages.length - 1) return true
  const next = chatStore.messages[idx + 1]
  if (!isMergeable(next)) return true
  return !isSameSender(current, next) || !isCloseInTime(current, next)
}

/**
 * Xác định vị trí của tin nhắn trong cụm tin nhắn liên tiếp (Messenger style bo góc):
 * - 'single': Tin nhắn đơn lẻ (hoặc tin nhắn dạng Card / SYSTEM không merge)
 * - 'first': Tin nhắn đầu tiên của cụm
 * - 'middle': Tin nhắn ở giữa cụm
 * - 'last': Tin nhắn cuối cùng của cụm (bao gồm khi tin kế tiếp là SYSTEM hoặc Card)
 */
const getGroupPosition = (idx) => {
  const current = chatStore.messages[idx]
  if (!isMergeable(current)) return 'single'

  const prev = idx > 0 ? chatStore.messages[idx - 1] : null
  const next = idx < chatStore.messages.length - 1 ? chatStore.messages[idx + 1] : null

  const hasPrev = isMergeable(prev) && isSameSender(current, prev) && isCloseInTime(current, prev)
  const hasNext = isMergeable(next) && isSameSender(current, next) && isCloseInTime(current, next)

  if (hasPrev && hasNext) return 'middle'
  if (hasPrev && !hasNext) return 'last'
  if (!hasPrev && hasNext) return 'first'
  return 'single'
}

// =============================================================================
// ███  PHẦN 3: THÔNG BÁO HỆ THỐNG, GHIM, SỬA, THU HỒI, TRẢ LỜI & LỊCH SỬ  ████
// =============================================================================

// Quản lý popup lịch sử chỉnh sửa tin nhắn
const showHistoryModal = ref(false)
const selectedHistoryList = ref([])
const historyCurrentContent = ref('')
const historySenderName = ref('')

/**
 * Lấy icon tương ứng cho loại tin nhắn hệ thống:
 * - Rời nhóm: 'right-from-bracket'
 * - Xóa thành viên: 'user-minus'
 * - Bật/tắt phê duyệt thành viên: 'user-shield'
 * - Thêm thành viên / Phê duyệt vào nhóm: 'user-plus'
 * - Bình chọn: 'chart-simple'
 * - Khóa bình chọn: 'lock'
 * - Ghim / Bỏ ghim tin nhắn: 'thumbtack'
 */
const getSystemMessageIcon = (msg) => {
  const content = msg?.content || ''
  if (content.includes('rời khỏi nhóm') || content.includes('rời nhóm')) {
    return 'right-from-bracket'
  }
  if (content.includes('đã xóa') || content.includes('xóa khỏi nhóm')) {
    return 'user-minus'
  }
  if (content.includes('phê duyệt thành viên mới') || content.includes('chế độ phê duyệt') || content.includes('chỉ định') || content.includes('gỡ quyền')) {
    return 'user-shield'
  }
  if (content.includes('thêm phương án') || content.includes('cuộc bình chọn') || content.includes('bình chọn')) {
    if (content.includes('đã khóa') || content.includes('đã khoá')) {
      return 'lock'
    }
    return 'chart-simple'
  }
  if (content.includes('phê duyệt') || content.includes('duyệt vào nhóm')) {
    return 'user-check'
  }
  if (content.includes('thêm') || content.includes('vào nhóm') || content.includes('tham gia nhóm') || content.includes('gia nhập')) {
    return 'user-plus'
  }
  if (content.includes('ghim') || content.includes('bỏ ghim')) {
    return 'thumbtack'
  }
  return 'circle-info'
}

// Kiểm tra tin nhắn POLL có phải là tin nhắn POLL mới nhất của cuộc bình chọn này hay không
const isLatestPollMessage = (msg) => {
  if (!msg || msg.messageType !== 'POLL') return false
  const p = chatStore.getPollForMessage(msg)
  if (!p) return true
  // Duyệt từ cuối messages lên, tin nhắn đầu tiên có type == 'POLL' khớp với poll này là tin nhắn mới nhất
  const msgs = chatStore.messages || []
  for (let i = msgs.length - 1; i >= 0; i--) {
    const m = msgs[i]
    if (m.messageType === 'POLL') {
      const targetP = chatStore.getPollForMessage(m)
      if (targetP && String(targetP.pollId) === String(p.pollId)) {
        return String(m.messageId) === String(msg.messageId)
      }
    }
  }
  return true
}

const getLatestPollMessageId = (msg) => {
  if (!msg || msg.messageType !== 'POLL') return null
  const p = chatStore.getPollForMessage(msg)
  if (!p) return msg.messageId
  const msgs = chatStore.messages || []
  for (let i = msgs.length - 1; i >= 0; i--) {
    const m = msgs[i]
    if (m.messageType === 'POLL') {
      const targetP = chatStore.getPollForMessage(m)
      if (targetP && String(targetP.pollId) === String(p.pollId)) {
        return m.messageId
      }
    }
  }
  return msg.messageId
}

const scrollToLatestPoll = (msg) => {
  const targetId = getLatestPollMessageId(msg)
  if (targetId) {
    handleScrollToMessage(targetId)
  }
}

/**
 * Định dạng nội dung tin nhắn hệ thống (SYSTEM) thông qua hàm dùng chung của chatStore
 */
const formatSystemMessageContent = (msg) => {
  if (!msg) return ''
  return formatSystemMessageText(msg.content, {
    senderUserId: msg.sender?.userId,
    senderName: msg.sender?.username,
    actorUsername: msg.actorUsername,
    currentUser: authStore.user,
    isPreview: false,
  })
}

/**
 * Xử lý sự kiện Ghim hoặc Bỏ ghim tin nhắn bất kỳ từ danh sách tin nhắn
 * @param {string} messageId UUID của tin nhắn
 */
const handleTogglePin = async (messageId) => {
  if (!messageId) return
  const msg = chatStore.messages.find((m) => String(m.messageId) === String(messageId))
  if (msg?.isPinned) {
    await chatStore.unpinMessage(messageId)
  } else {
    await chatStore.pinMessage(messageId)
  }
}

const isGroupChangeSystemMessage = (msg) => {
  const content = msg?.content || ''
  return content.includes('đã đổi tên nhóm') || content.includes('đã thay đổi ảnh đại diện')
}

/**
 * Xử lý chỉnh sửa nội dung tin nhắn
 * @param {object} param0 { messageId, content }
 */
const handleEditMessage = async ({ messageId, content }) => {
  if (!messageId || !content) return
  await chatStore.editMessage(messageId, content)
}

/**
 * Xử lý thu hồi tin nhắn
 * @param {string} messageId UUID của tin nhắn
 */
const handleRevokeMessage = async (messageId) => {
  if (!messageId) return
  if (confirm('Bạn có chắc chắn muốn thu hồi tin nhắn này không?')) {
    await chatStore.revokeMessage(messageId)
  }
}

/**
 * Xử lý mở popup xem lịch sử chỉnh sửa tin nhắn
 * @param {object} param0 { messageId, content, sender }
 */
const handleViewHistory = async ({ messageId, content, sender }) => {
  if (!messageId) return
  historyCurrentContent.value = content || ''
  historySenderName.value = sender || 'Thành viên'
  selectedHistoryList.value = await chatStore.fetchMessageHistory(messageId)
  showHistoryModal.value = true
}

/**
 * Xử lý khi người dùng chọn Trả lời một tin nhắn
 * @param {object} message Đối tượng tin nhắn cần trả lời
 */
const handleReplyMessage = (message) => {
  chatStore.setReplyingMessage(message)
}



// =============================================================================
// ████  PHẦN 4: HỆ THỐNG TRẠNG THÁI ĐÃ GỬI / ĐÃ NHẬN / ĐÃ XEM (RECEIPTS)  █████
// =============================================================================

// Map tra cứu nhanh vị trí (index) của từng messageId trong danh sách messages hiện tại
const messageIndexById = computed(() => {
  const map = new Map()
  ;(chatStore.messages || []).forEach((m, index) => {
    if (m?.messageId) {
      map.set(String(m.messageId), index)
    }
  })
  return map
})

// Tìm ID của tin nhắn thực tế cuối cùng do chính mình gửi trong phòng
const lastMyMessageId = computed(() => {
  const list = chatStore.messages || []
  for (let i = list.length - 1; i >= 0; i--) {
    const m = list[i]
    if (
      m &&
      !m.isEvent &&
      m.messageType !== 'SYSTEM' &&
      !m.isRevoked &&
      isMyMessage(m) &&
      m.messageId
    ) {
      return String(m.messageId)
    }
  }
  return null
})

// Danh sách các thành viên khác trong phòng (không tính chính mình)
const otherRoomMembers = computed(() => {
  const myId = authStore.user?.userId
  return (chatStore.activeRoomMembers || []).filter(
    (m) => !myId || String(m.userId) !== String(myId),
  )
})

/**
 * Tính toán thông tin Receipt hiển thị dưới tin nhắn:
 * - Tin nhắn cuối cùng của mình: hiện 'SENT' (✓ Đã gửi) -> 'DELIVERED' (✓✓ Đã nhận) -> 'SEEN' (✓✓ Đã xem + Avatar stack)
 * - Tin nhắn trước đó: nếu có thành viên dừng mốc đọc (lastReadMessageId) ngay tại đó thì hiện Avatar nhỏ 'PARKED_SEEN'
 */
const getMessageReceiptInfo = (msg, idx) => {
  if (!msg || msg.isEvent || msg.messageType === 'SYSTEM' || msg.isRevoked || !msg.messageId) {
    return null
  }
  const msgIdStr = String(msg.messageId)
  const indexMap = messageIndexById.value
  const others = otherRoomMembers.value
  // Quyền riêng tư 2 chiều: nếu mình tắt "Hiển thị đã xem" thì cũng không thấy ai đã xem tin nhắn của mình
  const canShowReadReceipts = authStore.user?.readReceiptsEnabled !== false

  // Trường hợp 1: Đây là tin nhắn mới nhất do chính mình gửi
  if (lastMyMessageId.value && msgIdStr === lastMyMessageId.value) {
    if (String(msgIdStr).startsWith('mock-')) {
      return {
        type: 'SENT',
        seenUsers: [],
        tooltip: 'Đã gửi tin nhắn',
      }
    }

    const seenUsers = []
    const deliveredUsers = []

    others.forEach((member) => {
      const readId = member.lastReadMessageId ? String(member.lastReadMessageId) : null
      const delivId = member.lastDeliveredMessageId ? String(member.lastDeliveredMessageId) : null

      const readIdx = readId && indexMap.has(readId) ? indexMap.get(readId) : -1
      const delivIdx = delivId && indexMap.has(delivId) ? indexMap.get(delivId) : -1

      const hasRead = canShowReadReceipts && (readId === msgIdStr || readIdx >= idx)
      const hasDelivered = hasRead || delivId === msgIdStr || delivIdx >= idx

      if (hasRead) {
        seenUsers.push(member)
      } else if (hasDelivered) {
        deliveredUsers.push(member)
      }
    })

    if (seenUsers.length > 0) {
      const names = seenUsers.map((u) => u.username || 'Thành viên').join(', ')
      return {
        type: 'SEEN',
        seenUsers,
        tooltip: `Đã xem bởi ${names}`,
      }
    }

    if (deliveredUsers.length > 0) {
      const names = deliveredUsers.map((u) => u.username || 'Thành viên').join(', ')
      return {
        type: 'DELIVERED',
        seenUsers: [],
        tooltip: `Đã nhận bởi ${names}`,
      }
    }

    return {
      type: 'SENT',
      seenUsers: [],
      tooltip: 'Đã gửi thành công',
    }
  }

  // Trường hợp 2: Các tin nhắn cũ hơn của mình mà có người dừng mốc đọc ngay tại tin nhắn đó
  if (canShowReadReceipts && isMyMessage(msg) && others.length > 0) {
    const parkedReaders = others.filter(
      (member) => member.lastReadMessageId && String(member.lastReadMessageId) === msgIdStr,
    )
    if (parkedReaders.length > 0) {
      const names = parkedReaders.map((u) => u.username || 'Thành viên').join(', ')
      return {
        type: 'PARKED_SEEN',
        seenUsers: parkedReaders,
        tooltip: `Đã xem đến đây: ${names}`,
      }
    }
  }

  return null
}

// =============================================================================
// ██  PHẦN 5: CUỘN KHUNG CHAT, PHÂN TRANG 2 CHIỀU & NHẢY TỚI TIN NHẮN (SCROLL) █
// =============================================================================

const chatBodyRef = ref(null) // Tham chiếu tới vùng cuộn tin nhắn (.chat-body)
const isLoadingOlder = ref(false) // Cờ chặn scrollToBottom khi tải tin nhắn cũ
const isLoadingNewer = ref(false) // Cờ đang tải thêm tin nhắn mới hơn ở đáy
const showScrollBottomBtn = ref(false) // Trạng thái hiển thị nút cuộn xuống đáy
const isSmoothScrollingToBottom = ref(false) // Cờ hiệu ứng cuộn mượt về đáy tin nhắn mới nhất
const isJumpingToMessage = ref(false) // Khóa cuộn tự động khi đang nhảy tới tin nhắn ghim/reply/reminder
const isJumpingContextBadge = ref(false) // Hiển thị badge nhỏ khi đang tải ngữ cảnh tin nhắn ở xa
const highlightedMessageId = ref(null) // ID tin nhắn đang được nhấp nháy sáng

let previousLastMessageId = null // Lưu id của tin nhắn cuối cùng để phân biệt tải tin cũ vs tin nhắn mới
let scrollToBottomTimer1 = null
let scrollToBottomTimer2 = null
let jumpLockTimer = null
let jumpRecenterTimer = null
let highlightTimer = null

/**
 * Cuộn khung chat xuống sát đáy mượt mà và chuẩn xác sau khi DOM cập nhật
 * (Có nhịp chờ dự phòng 60ms và 180ms để đảm bảo các badge thông báo hệ thống và avatar render xong vẫn chạm sát đáy)
 */
const scrollToBottom = async () => {
  //Chan ngay neu dang trong qua trinh tai tin nhan cu hoac dang nhay toi tin nhan ghim
  if (
    isLoadingOlder.value ||
    chatStore.isLoadingOlder ||
    isJumpingToMessage.value ||
    chatStore.isJumpingToContext
  ) {
    return
  }
  
  //uy timer cu con dang xep hang cho chay => Ngan xung dot cac lan goi cuon
  if (scrollToBottomTimer1) clearTimeout(scrollToBottomTimer1)
  if (scrollToBottomTimer2) clearTimeout(scrollToBottomTimer2)

  await nextTick()
  if (
    chatBodyRef.value &&
    !isLoadingOlder.value &&
    !chatStore.isLoadingOlder &&
    !isJumpingToMessage.value &&
    !chatStore.isJumpingToContext
  ) {
    chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
  }
  scrollToBottomTimer1 = setTimeout(() => {
    if (
      chatBodyRef.value &&
      !isLoadingOlder.value &&
      !chatStore.isLoadingOlder &&
      !isJumpingToMessage.value &&
      !chatStore.isJumpingToContext
    ) {
      chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
    }
  }, 60)
  scrollToBottomTimer2 = setTimeout(() => {
    if (
      chatBodyRef.value &&
      !isLoadingOlder.value &&
      !chatStore.isLoadingOlder &&
      !isJumpingToMessage.value &&
      !chatStore.isJumpingToContext
    ) {
      chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
    }
  }, 180)
}

/**
 * Tự động cuộn khung chat xuống đáy khi vào phòng hoặc chuyển phòng
 * để luôn hiển thị thông tin / tin nhắn / thông báo sự kiện ghim mới nhất
 */
const scrollOrJumpToLatestActivity = async () => {
  await scrollToBottom()
}

/**
 * Căn giữa phần tử tin nhắn trong vùng cuộn .chat-body
 */
const centerElementInChatBody = (el, smooth = false) => {
  const container = chatBodyRef.value
  if (!container || !el) return
  const containerRect = container.getBoundingClientRect()
  const elRect = el.getBoundingClientRect()
  const currentScrollTop = container.scrollTop
  const offsetWithinContainer = elRect.top - containerRect.top + currentScrollTop
  const targetScrollTop = Math.max(
    0,
    offsetWithinContainer - container.clientHeight / 2 + elRect.height / 2,
  )

  if (smooth) {
    container.scrollTo({
      top: targetScrollTop,
      behavior: 'smooth',
    })
  } else {
    container.scrollTop = targetScrollTop
  }
}

/**
 * Cuộn mượt tới phần tử tin nhắn trong DOM và tạo hiệu ứng tô sáng hàng + nhún bong bóng (2.6 giây)
 */
const scrollToElement = (messageId, { instantCenter = false } = {}) => {
  const el = document.getElementById(`msg-${messageId}`)
  if (el) {
    if (instantCenter) {
      centerElementInChatBody(el, false)
      requestAnimationFrame(() => {
        const currentEl = document.getElementById(`msg-${messageId}`)
        if (currentEl) centerElementInChatBody(currentEl, false)
      })
      if (jumpRecenterTimer) clearTimeout(jumpRecenterTimer)
      jumpRecenterTimer = setTimeout(() => {
        const currentEl = document.getElementById(`msg-${messageId}`)
        if (currentEl) centerElementInChatBody(currentEl, false)
      }, 70)
    } else {
      centerElementInChatBody(el, true)
    }

    highlightedMessageId.value = String(messageId)

    // Reset animation nếu bấm liên tiếp vào cùng 1 tin nhắn
    el.classList.remove('highlight-msg')
    void el.offsetWidth
    el.classList.add('highlight-msg')

    if (highlightTimer) clearTimeout(highlightTimer)
    highlightTimer = setTimeout(() => {
      highlightedMessageId.value = null
      const currentEl = document.getElementById(`msg-${messageId}`)
      if (currentEl) currentEl.classList.remove('highlight-msg')
    }, 1500)
  }
}

/**
 * Nhảy tới tin nhắn ghim / reply / lịch hẹn:
 * 1. Nếu đã có trong danh sách hiển thị -> cuộn mượt tới vị trí chính giữa và nháy sáng
 * 2. Nếu chưa có (>20 tin đã tải) -> Gọi API lấy Cửa sổ ngữ cảnh 20 tin bao quanh tin đích,
 *    khóa sự kiện cuộn tự động để không bị khựng, căn giữa ngay lập tức và nháy sáng
 */
const handleScrollToMessage = async (pinnedId) => {
  if (!pinnedId) return

  // Hủy mọi timer cuộn xuống đáy đang chờ để tránh kéo ngược khung chat
  if (scrollToBottomTimer1) clearTimeout(scrollToBottomTimer1)
  if (scrollToBottomTimer2) clearTimeout(scrollToBottomTimer2)
  if (jumpLockTimer) clearTimeout(jumpLockTimer)
  if (jumpRecenterTimer) clearTimeout(jumpRecenterTimer)

  // Nếu là tin nhắn POLL: Tìm tin nhắn POLL mới nhất của cuộc bình chọn này để scroll & highlight trúng thẻ đang hiển thị
  let targetId = pinnedId
  const targetMsg = chatStore.messages.find((m) => String(m.messageId) === String(pinnedId))
  if (targetMsg && targetMsg.messageType === 'POLL') {
    const poll = chatStore.getPollForMessage(targetMsg)
    const pollId = poll?.pollId || targetMsg.pollId
    const question = poll?.question || targetMsg.content
    const msgs = chatStore.messages || []
    for (let i = msgs.length - 1; i >= 0; i--) {
      const m = msgs[i]
      if (m.messageType === 'POLL') {
        const mPoll = chatStore.getPollForMessage(m)
        const mPollId = mPoll?.pollId || m.pollId
        const mQuestion = mPoll?.question || m.content
        const isSame =
          (pollId && mPollId && String(mPollId) === String(pollId)) ||
          (question && mQuestion && question.trim() === mQuestion.trim())
        if (isSame) {
          targetId = m.messageId
          break
        }
      }
    }
  }

  isJumpingToMessage.value = true
  const exists = chatStore.messages.some((m) => String(m.messageId) === String(targetId))

  if (exists) {
    await nextTick()
    scrollToElement(targetId, { instantCenter: false })
    jumpLockTimer = setTimeout(() => {
      isJumpingToMessage.value = false
    }, 550)
  } else {
    isJumpingContextBadge.value = true
    try {
      const ok = await chatStore.jumpToPinnedMessageContext(targetId)
      if (ok) {
        await nextTick()
        scrollToElement(targetId, { instantCenter: true })
        showScrollBottomBtn.value = true
      }
    } finally {
      isJumpingContextBadge.value = false
      jumpLockTimer = setTimeout(() => {
        isJumpingToMessage.value = false
      }, 450)
    }
  }
}

/**
 * Xử lý cuộn tin nhắn hai chiều (Bi-directional Infinite Scroll):
 * - Cuộn sát đỉnh (<= 60px): Tải thêm tin cũ hơn (Prepend)
 * - Cuộn sát đáy (distanceFromBottom <= 60px) & còn tin mới hơn (hasMoreNewer): Tải thêm tin mới hơn (Append)
 * - Hiện nút mũi tên cuộn xuống khi đang xem đoạn tin ghim (isDetachedFromBottom / hasMoreNewer) HOẶC cách đáy > 150px
 */
const handleChatBodyScroll = async () => {
  const el = chatBodyRef.value
  if (!el) return

  const { scrollTop, scrollHeight, clientHeight } = el
  const distanceFromBottom = scrollHeight - (scrollTop + clientHeight)

  // 1. Chỉ cập nhật nút cuộn nếu không đang trong quá trình cuộn mượt về đáy (tránh nhấp nháy nút)
  if (!isSmoothScrollingToBottom.value) {
    showScrollBottomBtn.value = Boolean(
      chatStore.hasMoreNewer || chatStore.isDetachedFromBottom || distanceFromBottom > 150,
    )
  }

  // 2. Cuộn sát đỉnh (còn cách mép trên <= 120px) -> Tải tin cũ hơn (không chạy khi đang lướt về đáy hoặc đang nhảy tới tin ghim)
  if (
    !isSmoothScrollingToBottom.value &&
    !isJumpingToMessage.value &&
    !chatStore.isJumpingToContext &&
    scrollTop <= 120 &&
    chatStore.hasMoreOlder &&
    !chatStore.isLoadingOlder &&
    !chatStore.loadingMessages &&
    !isLoadingOlder.value
  ) {
    await loadMoreOlder()
  }

  // 3. Cuộn sát đáy (còn cách mép dưới <= 60px) VÀ đang còn tin mới hơn -> Tải tiếp tin mới
  if (
    !isSmoothScrollingToBottom.value &&
    !isJumpingToMessage.value &&
    !chatStore.isJumpingToContext &&
    distanceFromBottom <= 60 &&
    chatStore.hasMoreNewer &&
    !chatStore.isLoadingNewer &&
    !chatStore.loadingMessages &&
    !isLoadingNewer.value
  ) {
    await loadMoreNewer()
  }

  // 4. Nếu đang hiển thị popup nhắc tên ("Đã nhắc tới bạn"): khi người dùng cuộn tới tin nhắn đó hoặc chạm sát đáy -> Ẩn popup
  if (unreadMentionMessage.value) {
    if (distanceFromBottom <= 60) {
      unreadMentionMessage.value = null
    } else {
      const targetEl = document.getElementById(`msg-${unreadMentionMessage.value.messageId}`)
      if (targetEl) {
        const containerRect = el.getBoundingClientRect()
        const elRect = targetEl.getBoundingClientRect()
        if (elRect.bottom >= containerRect.top && elRect.top <= containerRect.bottom) {
          unreadMentionMessage.value = null
        }
      }
    }
  }
}

/**
 * Tải thêm tin nhắn cũ hơn và giữ nguyên vị trí cuộn không bị giật
 */
const loadMoreOlder = async () => {
  const el = chatBodyRef.value
  if (!el || chatStore.isLoadingOlder || !chatStore.hasMoreOlder) return

  const prevScrollHeight = el.scrollHeight // chieu cao khun chat truoc khi nap tin cu
  const prevScrollTop = el.scrollTop // Vi tri cuon hien tai cua nguoi dung
  isLoadingOlder.value = true

  const success = await chatStore.loadOlderMessages()
  if (success) {
    await nextTick()
    // Giữ nguyên vị trí cuộn hiện tại của người dùng sau khi prepend dữ liệu
    const scrollDiff = el.scrollHeight - prevScrollHeight
    el.scrollTop = prevScrollTop + scrollDiff
    requestAnimationFrame(() => {
      if (el) {
        el.scrollTop = prevScrollTop + (el.scrollHeight - prevScrollHeight)
      }
    })
  }

  setTimeout(() => {
    isLoadingOlder.value = false
  }, 250)
}

/**
 * Tải thêm tin nhắn mới hơn khi cuộn xuống đáy
 */
const loadMoreNewer = async () => {
  const el = chatBodyRef.value
  if (!el || chatStore.isLoadingNewer || !chatStore.hasMoreNewer) return

  isLoadingNewer.value = true
  await chatStore.loadNewerMessages()
  await nextTick()

  setTimeout(() => {
    isLoadingNewer.value = false
  }, 150)
}

/**
 * Bấm nút cuộn về mới nhất:
 * - Nếu đang ở khúc giữa lịch sử (isDetachedFromBottom hoặc hasMoreNewer) -> Tải lại 20 tin nhắn mới nhất
 * - Thực hiện cuộn lướt mượt mà (Smooth scroll), không bị nhảy bùm/đột ngột
 */
const scrollToLatestMessages = async () => {
  const el = chatBodyRef.value
  if (!el) return

  // 1. Kích hoạt cờ cuộn mượt và ẩn nút ngay để giao diện phản hồi tức thì
  isSmoothScrollingToBottom.value = true
  showScrollBottomBtn.value = false

  if (scrollToBottomTimer1) clearTimeout(scrollToBottomTimer1)
  if (scrollToBottomTimer2) clearTimeout(scrollToBottomTimer2)

  // 2. Nếu đang xem đoạn ngắt quãng (tin ghim từ xa) -> Tải lại ngữ cảnh mới nhất
  if (chatStore.isDetachedFromBottom || chatStore.hasMoreNewer) {
    chatStore.isDetachedFromBottom = false
    chatStore.hasMoreNewer = false
    await chatStore.fetchMessages(chatStore.activeRoomId)
    await nextTick()
  }

  // 3. Nếu khoảng cách cuộn quá xa (> 1800px), nhảy nhanh một nhịp lại gần đáy (cách đáy ~700px)
  // rồi cuộn lướt mượt mà nốt đoạn cuối để hiệu ứng cực kỳ êm ái, thanh thoát mà không phải chờ lâu
  const currentDistance = el.scrollHeight - (el.scrollTop + el.clientHeight)
  if (currentDistance > 1800) {
    el.scrollTop = el.scrollHeight - el.clientHeight - 700
  }

  // 4. Lướt mượt mà xuống chạm đáy
  el.scrollTo({
    top: el.scrollHeight,
    behavior: 'smooth',
  })

  // 5. Kết thúc hiệu ứng cuộn mượt sau 450ms và kiểm tra lại vị trí
  setTimeout(() => {
    isSmoothScrollingToBottom.value = false
    if (el) {
      const dist = el.scrollHeight - (el.scrollTop + el.clientHeight)
      showScrollBottomBtn.value = dist > 150
      // Đảm bảo chạm sát đáy 100% nếu có ảnh hoặc badge hệ thống nở ra
      if (dist > 0 && dist <= 150) {
        el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' })
      }
    }
  }, 450)
}

/**
 * Khi người dùng nhấn Enter hoặc click nút gửi tin nhắn:
 * - Nếu đang ở khúc giữa lịch sử (do lướt lên, tìm kiếm, bấm tin ghim) -> nạp lại đoạn tin nhắn mới nhất.
 * - Cuộn ngay lập tức xuống đáy cùng của khung chat.
 */
const handleMessageSent = async () => {
  if (chatStore.isDetachedFromBottom || chatStore.hasMoreNewer) {
    chatStore.isDetachedFromBottom = false
    chatStore.hasMoreNewer = false
    await chatStore.fetchMessages(chatStore.activeRoomId)
  }
  await nextTick()
  scrollToBottom()
  showScrollBottomBtn.value = false

  // Dự phòng khi tin nhắn được gắn vào DOM hoặc có độ trễ kết xuất
  setTimeout(() => {
    scrollToBottom()
  }, 80)
  setTimeout(() => {
    scrollToBottom()
  }, 250)
}

// =============================================================================
// ████  PHẦN 6: VÒNG ĐỜI COMPONENT & WATCHERS ĐỒNG BỘ TỰ ĐỘNG (LIFECYCLE)  ████
// =============================================================================

const handleNavigateFromQuery = async (query) => {
  const targetRoomId = query?.roomId ? String(query.roomId) : null
  const targetMessageId = query?.messageId ? String(query.messageId) : null
  const targetPollId = query?.pollId ? String(query.pollId) : null
  const targetReminderId = query?.reminderId ? String(query.reminderId) : null

  if (!targetRoomId) return false

  // [RESPONSIVE] Mở sẵn khung chat trên Mobile khi nhảy từ thông báo / poll / lịch hẹn
  if (isMobile.value) {
    isMobileChatOpen.value = true
  }

  // 1. Chuyển sang đúng phòng chat nếu chưa ở phòng đó
  if (String(chatStore.activeRoomId) !== targetRoomId) {
    await chatStore.selectRoom(targetRoomId)
  }

  // 2. Xác định messageId cần scroll & highlight
  let msgId = targetMessageId

  // Nếu chưa có messageId trực tiếp nhưng có pollId: tìm tin nhắn của poll đó
  if (!msgId && targetPollId) {
    const msgs = chatStore.messages || []
    for (let i = msgs.length - 1; i >= 0; i--) {
      const m = msgs[i]
      if (m.messageType === 'POLL') {
        const mPoll = chatStore.getPollForMessage(m)
        const mPollId = mPoll?.pollId || m.pollId
        if (mPollId && String(mPollId) === String(targetPollId)) {
          msgId = m.messageId
          break
        }
      }
    }
  }

  // Nếu chưa có messageId nhưng có reminderId: tìm tin nhắn của reminder đó
  if (!msgId && targetReminderId) {
    const msgs = chatStore.messages || []
    for (let i = msgs.length - 1; i >= 0; i--) {
      const m = msgs[i]
      if (
        (m.reminderId && String(m.reminderId) === String(targetReminderId)) ||
        (m.messageType === 'REMINDER' &&
          (m.reminder?.reminderId === targetReminderId ||
            String(m.content || '').includes(targetReminderId)))
      ) {
        msgId = m.messageId
        break
      }
    }
  }

  if (msgId) {
    isJumpingToMessage.value = true
    await nextTick()
    setTimeout(() => {
      handleScrollToMessage(msgId)
    }, 350)
    // Xóa query params sau khi đã điều hướng để không kẹt lại khi chuyển sang phòng chat khác
    router.replace({ path: route.path, query: {} })
    return true
  }

  // Xóa query params nếu chỉ truyền roomId
  router.replace({ path: route.path, query: {} })
  return false
}

onMounted(async () => {
  let jumped = false
  if (route.query?.roomId) {
    jumped = await handleNavigateFromQuery(route.query)
  }

  if (!jumped) {
    await scrollOrJumpToLatestActivity()
  }

  // Kích hoạt timer cập nhật trạng thái offline mỗi 30s
  tickerTimer = setInterval(() => {
    ticker.value = Date.now()
  }, 30000)

  // Lắng nghe phím tắt Ctrl+F / Cmd+F mở thanh tìm kiếm
  window.addEventListener('keydown', handleGlobalKeyDown)
})

onUnmounted(() => {
  if (tickerTimer) clearInterval(tickerTimer)
  window.removeEventListener('keydown', handleGlobalKeyDown)
})

watch(
  () => route.query,
  async (newQuery) => {
    if (newQuery?.roomId) {
      await handleNavigateFromQuery(newQuery)
    }
  },
  { deep: true },
)

// Tự động cuộn xuống đáy khi có tin nhắn mới được thêm vào (bỏ qua nếu đang tải tin cũ, tải tin mới hoặc đang xem khúc giữa)
watch(
  () => chatStore.messages,
  async (newMessages) => {
    if (!newMessages || newMessages.length === 0) {
      previousLastMessageId = null
      return
    }

    const currentLastMsg = newMessages[newMessages.length - 1]
    const currentLastMsgId = currentLastMsg?.messageId ? String(currentLastMsg.messageId) : null

    // 1. Lần đầu nạp danh sách tin nhắn phòng (từ 0 -> 20 tin dau tien) -> cuon xuong đáy (nếu không phải đang jump tới tin nhắn)
    if (!previousLastMessageId) {
      previousLastMessageId = currentLastMsgId
      // Nếu phòng có tin nhắn chưa đọc mà có tin nhắn nhắc tới mình -> bật popup để tiện nhảy tới xem
      const activeRoom = chatStore.activeRoom
      if (activeRoom && (activeRoom.hasUnread || (activeRoom.unreadCount && activeRoom.unreadCount > 0))) {
        const latestMention = [...newMessages].reverse().find((m) => isMessageMentioningMe(m))
        if (latestMention) {
          unreadMentionMessage.value = latestMention
        }
      }
      if (!isJumpingToMessage.value && !route.query?.messageId && !route.query?.pollId && !route.query?.reminderId) {
        await scrollOrJumpToLatestActivity()
      }
      return
    }

    // 2. Kiểm tra xem tin nhắn ở đáy mảng có thực sự thay đổi không (có tin nhắn MỚI được thêm vào cuối)
    const isNewMessageAtBottom = currentLastMsgId && currentLastMsgId !== previousLastMessageId
    previousLastMessageId = currentLastMsgId

    // Nếu đang nhảy tới ngữ cảnh tin nhắn ghim/reply ở xa hoặc đang xem khúc giữa lịch sử -> TUYỆT ĐỐI KHÔNG tự cuộn xuống đáy!
    if (
      isJumpingToMessage.value ||
      chatStore.isJumpingToContext ||
      chatStore.isDetachedFromBottom ||
      chatStore.isViewingOlderSegment ||
      isLoadingNewer.value ||
      chatStore.isLoadingNewer
    ) {
      return
    }

    // Nếu KHÔNG có tin nhắn mới ở đáy (tức là tin cũ được nạp thêm ở đỉnh hoặc cập nhật tin nhắn) HOẶC đang tải tin cũ -> TUYỆT ĐỐI KHÔNG cuộn xuống đáy!
    if (!isNewMessageAtBottom || isLoadingOlder.value || chatStore.isLoadingOlder) {
      return
    }

    // 3. Nếu tin nhắn mới nhất là do chính mình gửi đi -> LUÔN LUÔN cuộn xuống sát đáy
    if (currentLastMsg && isMyMessage(currentLastMsg)) {
      scrollToBottom()
      showScrollBottomBtn.value = false
      return
    }

    // 4. Nếu là tin nhắn mới do người khác gửi đến:
    const el = chatBodyRef.value
    const isUserNearBottom = el ? el.scrollHeight - el.scrollTop - el.clientHeight <= 150 : true

    //neu dang o đáy (cách <=150px) thì cuộn xuống
    if (
      isUserNearBottom &&
      !isLoadingNewer.value &&
      !chatStore.isLoadingNewer &&
      !chatStore.isDetachedFromBottom &&
      !chatStore.hasMoreNewer
    ) {
      scrollToBottom()
    } else {
      showScrollBottomBtn.value = true
      // Nếu có tin nhắn mới nhắc tới mình mà người dùng chưa cuộn xuống đọc -> Hiện popup "Đã nhắc tới bạn"
      if (currentLastMsg && isMessageMentioningMe(currentLastMsg)) {
        unreadMentionMessage.value = currentLastMsg
      }
    }
  },
  { deep: false },
)

// Khi chuyển đổi phòng chat: đóng tìm kiếm, đặt lại trạng thái cuộn và cuộn về cuối phòng
// (Dữ liệu tin nhắn, tin ghim, media, lịch hẹn, thành viên đã được chatStore.selectRoom tải sẵn)
watch(
  () => chatStore.activeRoomId,
  async () => {
    handleCloseSearch()
    previousLastMessageId = null
    showScrollBottomBtn.value = false
    unreadMentionMessage.value = null
    if (!isJumpingToMessage.value && !route.query?.messageId && !route.query?.pollId && !route.query?.reminderId) {
      await scrollOrJumpToLatestActivity()
    }
  },
)

// Không tự động cuộn khi người khác đang soạn tin nhắn để giữ nguyên vị trí đọc
</script>

<template>
  <div class="app-container" :class="{ 'mobile-chat-open': isMobile && isMobileChatOpen }">
    <NavigationSidebar></NavigationSidebar>
    <div class="ChatListSidebar">
      <ChatListSidebar @room-selected="handleRoomSelected"></ChatListSidebar>
    </div>
    <div
      class="chat-view"
      :class="{ 'is-swiping': isSwiping }"
      :style="mobileChatViewStyle"
      @touchstart.passive="handleChatTouchStart"
      @touchmove.passive="handleChatTouchMove"
      @touchend="handleChatTouchEnd"
    >
      <div
        v-if="chatStore.activeRoomId && chatStore.activeRoom"
        class="chat-main-area"
        :class="{
          'has-custom-theme': currentRoomTheme?.id !== 'default',
          'has-custom-wallpaper': Boolean(currentRoomTheme?.backgroundImage),
          'is-dark-theme': Boolean(currentRoomTheme?.isDark)
        }"
        :style="themeCssVars"
      >
        <ChatHeader
          :RoomName="chatStore.activeRoom?.roomName || 'Cuộc trò chuyện'"
          :avatarUrl="chatStore.activeRoom?.roomAvatarURL || chatStore.activeRoom?.avatarUrl"
          :StatusRoom="chatStore.activeTypingText || formatPresenceStatus(chatStore.activeRoom)"
          :isOnline="chatStore.activeRoom?.roomType !== 'GROUP' && Boolean(chatStore.activeRoom?.isOnline)"
          :isSearching="showSearchBar"
          :isInfoOpen="isInfoSidebarOpen"
          :showBack="isMobile"
          @toggleSearch="handleToggleSearch"
          @toggleInfo="handleToggleInfo"
          @back="handleMobileBackToList"
        />
        <PinnedMessage @scrollToMessage="handleScrollToMessage" />

        <!-- Badge nổi thông báo khi đang tải ngữ cảnh tin nhắn ở xa (>20 tin) -->
        <Transition name="fade">
          <div
            v-if="isJumpingContextBadge || chatStore.isJumpingToContext"
            class="jumping-context-badge"
          >
            <div class="spinner-small jumping-spinner"></div>
            <span>Đang di chuyển tới tin nhắn...</span>
          </div>
        </Transition>

        <div class="chat-body" ref="chatBodyRef" @scroll="handleChatBodyScroll">
          <!-- 0. Thanh tải thêm tin nhắn cũ (Cursor-based Pagination limit: 20) -->
          <div v-if="chatStore.hasMoreOlder" class="load-more-container">
            <button
              v-if="!chatStore.isLoadingOlder"
              type="button"
              class="load-more-btn"
              @click="loadMoreOlder"
            >
              <font-awesome-icon icon="clock-rotate-left" class="load-more-icon" />
              <span>Tải thêm tin nhắn cũ hơn</span>
            </button>
            <div v-else class="loading-more-indicator">
              <div class="spinner-small"></div>
              <span>Đang tải tin nhắn cũ...</span>
            </div>
          </div>

          <div
            v-if="chatStore.loadingMessages"
            style="
              text-align: center;
              color: #a0aec0;
              margin-top: 20px;
              font-family: 'Quicksand', sans-serif;
            "
          >
            Đang tải tin nhắn...
          </div>
          <div
            v-else-if="chatStore.messages.length === 0"
            style="
              text-align: center;
              color: #a0aec0;
              margin-top: 40px;
              font-family: 'Quicksand', sans-serif;
            "
          >
            Chưa có tin nhắn nào. Hãy gửi lời chào đầu tiên! 👋
          </div>
          <template v-for="(msg, idx) in chatStore.messages" :key="msg.messageId">
            <!-- Mốc thời gian lớn giữa các đoạn hội thoại (>= 5 phút hoặc sang ngày mới) -->
            <div v-if="shouldShowTimeDivider(idx)" class="chat-time-divider-row">
              <span class="chat-time-divider-pill">{{ formatTimeDivider(msg.createdAt) }}</span>
            </div>

            <!-- 1. Sự kiện ghim tin nhắn hoặc thông báo hệ thống trong phòng chat (ẩn legacy time log nếu có) -->
            <div
              v-if="(msg.isEvent || msg.messageType === 'SYSTEM') && !isLegacyTimeLogMessage(msg)"
              :id="msg.messageId ? 'msg-' + msg.messageId : null"
              class="system-message-row chat-event-row"
            >
              <div class="system-message-badge chat-event-pill">
                <font-awesome-icon
                  v-if="!isGroupChangeSystemMessage(msg) && !String(msg?.content || '').toLowerCase().includes('chủ đề')"
                  :icon="getSystemMessageIcon(msg)"
                  class="event-pin-icon"
                />
                <span>{{ formatSystemMessageContent(msg) }}</span>
              </div>
            </div>

            <!-- 2. Thẻ bình chọn (POLL): Chặn toàn bộ tin nhắn POLL, chỉ hiển thị thẻ mới nhất căn giữa, thẻ cũ ẩn hoàn toàn -->
            <div
              v-else-if="msg.messageType === 'POLL'"
              :id="msg.messageId ? 'msg-' + msg.messageId : null"
              class="chat-poll-wrapper-row"
            >
              <div v-if="isLatestPollMessage(msg)" class="chat-poll-center-row">
                <PollMessageCard
                  :message="msg"
                  :poll="chatStore.getPollForMessage(msg)"
                  :current-user-id="authStore.user?.userId"
                  :can-manage-room="chatStore.canManageActiveRoom"
                  :is-highlighted="highlightedMessageId === String(msg.messageId)"
                  @open-detail="handleOpenPollDetail"
                />
              </div>
            </div>

            <!-- 3. Dòng tin nhắn thông thường -->
            <MessageList
              v-else-if="!isLegacyTimeLogMessage(msg)"
              :messageType="msg.messageType"
              :messageId="msg.messageId"
              :isPinned="!!msg.isPinned"
              :isRevoked="!!msg.isRevoked"
              :isEdited="!!msg.isEdited"
              :repliedMessage="msg.repliedMessage"
              :rawMessage="msg"
              :reactions="msg.reactions || []"
              :isConsecutive="isConsecutiveMessage(idx)"
              :groupPosition="getGroupPosition(idx)"
              :showTime="shouldShowTime(idx)"
              :Content_Message="msg.content"
              :searchKeyword="currentSearchKeyword"
              :Time="formatTime(msg.createdAt)"
              :Sender="isMyMessage(msg) ? '' : msg.sender?.username || 'Thành viên'"
              :Avatar="
                isMyMessage(msg) ? '' : getImageUrl(msg.sender?.avatar || msg.sender?.avatarUrl)
              "
              :variant="isMyMessage(msg) ? 'SendTo' : 'default'"
              :canManageRoom="chatStore.canManageActiveRoom"
              :showPollSuggestBtn="shouldShowPollButtonForMessage(msg)"
              :isSuggestingPoll="suggestingPollMessageId === String(msg.messageId)"
              :showReminderSuggestBtn="shouldShowReminderButtonForMessage(msg)"
              :isSuggestingReminder="suggestingReminderMessageId === String(msg.messageId)"
              @togglePin="handleTogglePin"
              @editMessage="handleEditMessage"
              @revokeMessage="handleRevokeMessage"
              @viewHistory="handleViewHistory"
              @replyMessage="handleReplyMessage"
              @scrollToMessage="handleScrollToMessage"
              @preview-media="handleOpenMediaPreview"
              @preview-file="handleOpenFilePreview"
              @suggestPoll="handleSuggestPollFromMessage"
              @suggestReminder="handleSuggestReminderFromMessage"
              @createReminder="handleOpenCreateReminder"
              @view-user-profile="handleOpenUserProfile"
            />

            <!-- 2.5. Thanh trạng thái Đã gửi / Đã nhận / Đã xem dưới tin nhắn của mình -->
            <div
              v-if="!isLegacyTimeLogMessage(msg) && getMessageReceiptInfo(msg, idx)"
              class="msg-receipt-row"
            >
              <Transition name="receipt-fade" mode="out-in">
                <!-- Trạng thái 1: ĐÃ XEM (SEEN / PARKED_SEEN) -> Chỉ hiển thị avatar nhỏ trần, không chữ, không viền -->
                <div
                  v-if="
                    getMessageReceiptInfo(msg, idx).type === 'SEEN' ||
                    getMessageReceiptInfo(msg, idx).type === 'PARKED_SEEN'
                  "
                  :key="
                    getMessageReceiptInfo(msg, idx).type +
                    '-' +
                    getMessageReceiptInfo(msg, idx).seenUsers.length
                  "
                  class="receipt-seen-avatars"
                  :title="getMessageReceiptInfo(msg, idx).tooltip"
                >
                  <div
                    v-for="reader in getMessageReceiptInfo(msg, idx).seenUsers.slice(0, 4)"
                    :key="reader.userId"
                    class="receipt-mini-avatar-wrap"
                    :title="`Đã xem: ${reader.username}`"
                  >
                    <UserAvatar
                      :name="reader.username || 'U'"
                      :src="getImageUrl(reader.avatarUrl)"
                      :size="16"
                      shape="circle"
                    />
                  </div>
                  <span
                    v-if="getMessageReceiptInfo(msg, idx).seenUsers.length > 4"
                    class="receipt-more-count"
                  >
                    +{{ getMessageReceiptInfo(msg, idx).seenUsers.length - 4 }}
                  </span>
                </div>

                <!-- Trạng thái 2: ĐÃ NHẬN (DELIVERED) -->
                <div
                  v-else-if="getMessageReceiptInfo(msg, idx).type === 'DELIVERED'"
                  key="delivered"
                  class="receipt-text-status receipt-text--delivered"
                  :title="getMessageReceiptInfo(msg, idx).tooltip"
                >
                  <font-awesome-icon icon="check-double" class="receipt-check-icon" />
                  <span>Đã nhận</span>
                </div>

                <!-- Trạng thái 3: ĐÃ GỬI (SENT) -->
                <div
                  v-else-if="getMessageReceiptInfo(msg, idx).type === 'SENT'"
                  key="sent"
                  class="receipt-text-status receipt-text--sent"
                  :title="getMessageReceiptInfo(msg, idx).tooltip"
                >
                  <font-awesome-icon icon="check" class="receipt-check-icon" />
                  <span>Đã gửi</span>
                </div>
              </Transition>
            </div>
          </template>

          <!-- Chỉ báo đang tải tin nhắn mới hơn khi cuộn xuống dưới (Bi-directional scroll) -->
          <div v-if="chatStore.isLoadingNewer" class="loading-newer-container">
            <div class="spinner-small"></div>
            <span>Đang tải tin nhắn mới hơn...</span>
          </div>
        </div>

        <!-- Trạng thái đang soạn tin nhắn (Typing indicator) cố định ngay phía trên khung nhập liệu -->
        <div v-if="chatStore.activeTypingText" class="floating-typing-bar">
          <span class="typing-text">{{ chatStore.activeTypingText }}</span>
          <span class="dots">
            <span class="dot"></span>
            <span class="dot"></span>
            <span class="dot"></span>
          </span>
        </div>

        <!-- Nút mũi tên nổi cuộn tới tin nhắn mới nhất khi vượt lên trên -->
        <transition name="fade">
          <button
            v-if="showScrollBottomBtn"
            type="button"
            class="scroll-bottom-btn"
            title="Cuộn tới tin nhắn mới nhất"
            @click="scrollToLatestMessages"
          >
            <font-awesome-icon icon="chevron-down" />
          </button>
        </transition>

        <!-- Popup Thông báo "Đã nhắc tới bạn" khi có tin nhắn chưa đọc nhắc tới mình -->
        <transition name="mention-popup-slide">
          <div
            v-if="unreadMentionMessage"
            class="mention-jump-pill"
            @click="handleJumpToMention"
            title="Nhảy tới tin nhắn được nhắc tới gần nhất"
          >
            <span class="mention-pill-icon">@</span>
            <div class="mention-pill-text-wrap">
              <span class="mention-pill-title">Đã nhắc tới bạn</span>
              <span v-if="unreadMentionMessage.sender?.username" class="mention-pill-sender">
                {{ unreadMentionMessage.sender?.username }}
              </span>
            </div>
            <font-awesome-icon icon="arrow-down" class="mention-pill-arrow" />
            <button
              type="button"
              class="mention-pill-close"
              title="Đóng thông báo"
              @click.stop="dismissMentionAlert"
            >
              <font-awesome-icon icon="x" />
            </button>
          </div>
        </transition>

        <ChatInput
          @messageSent="handleMessageSent"
          @openCreateReminder="handleOpenCreateReminder"
          @openCreatePoll="handleOpenCreatePoll"
        ></ChatInput>
      </div>

      <!-- Khung hiển thị khi chưa chọn phòng chat hoặc tài khoản mới chưa có cuộc trò chuyện nào -->
      <div v-else class="chat-empty-area">
        <div class="chat-empty-card">
          <div class="empty-icon-bubble">
            <font-awesome-icon icon="comment" class="empty-comment-icon" />
          </div>
          <h2 class="empty-title">Chào mừng đến với BlueSpace!</h2>
          <p class="empty-desc">
            Chọn một cuộc trò chuyện từ danh sách bên trái hoặc bấm nút <strong>+</strong> để bắt đầu trò chuyện mới.
          </p>
        </div>
      </div>

      <!-- Sidebar tìm kiếm tin nhắn bên phải (Search Drawer phong cách Telegram / Discord / Zalo) -->
      <Transition name="search-drawer">
        <MessageSearchSidebar
          v-if="showSearchBar"
          :style="mobileInfoSidebarStyle"
          :room-id="chatStore.activeRoomId"
          @close="handleCloseSearch"
          @jump-to-message="handleJumpFromSearch"
          @update-keyword="handleUpdateSearchKeyword"
        />
      </Transition>

      <!-- Sidebar Thông tin phòng chat bên phải (Chat Info Sidebar phong cách Zalo PC / Telegram) -->
      <Transition name="search-drawer">
        <ChatInfoSidebar
          v-if="isInfoSidebarOpen || isPeekingInfoSidebar"
          :class="{ 'has-custom-theme': currentRoomTheme?.id !== 'default' }"
          :style="[themeCssVars, mobileInfoSidebarStyle]"
          :room="chatStore.activeRoom || {}"
          :members="chatStore.activeRoomMembers"
          :media-data="roomMediaData"
          @close="handleCloseInfo"
          @toggle-notification="handleMuteNotification"
          @add-member="showAddMemberModal = true"
          @create-reminder="handleOpenCreateReminder"
          @create-poll="handleOpenCreatePoll"
          @jump-to-message="handleScrollToMessage"
          @members-updated="refreshRoomMembers"
          @preview-media="handleOpenMediaPreview"
          @preview-file="handleOpenFilePreview"
        />
      </Transition>

      <!-- Sidebar Xem trước và Chỉnh sửa File bên phải (File Preview & Quick Edit Drawer) -->
      <Transition name="search-drawer">
        <FilePreviewSidebar
          v-if="activePreviewFile"
          :file="activePreviewFile"
          :room-id="chatStore.activeRoomId"
          @close="handleCloseFilePreview"
          @file-resent="handleFileResent"
        />
      </Transition>
    </div>
  </div>

  <!-- Popup Modal tạo lịch hẹn / nhắc nhở mới -->
  <CreateReminderModal
    :is-open="showCreateReminderModal"
    :initial-data="reminderPrefillData"
    :room-id="String(chatStore.activeRoomId || '')"
    :room-type="chatStore.activeRoom?.roomType || 'DIRECT'"
    :room-name="chatStore.activeRoom?.roomName || ''"
    :members="chatStore.activeRoomMembers"
    :current-user-id="authStore.user?.userId"
    @close="showCreateReminderModal = false; reminderPrefillData = null"
    @created="handleMessageSent"
  />

  <!-- Popup Modal tạo bình chọn (Poll) mới -->
  <CreatePollModal
    :is-open="showCreatePollModal"
    :initial-data="pollPrefillData"
    :room-id="String(chatStore.activeRoomId || '')"
    @close="showCreatePollModal = false"
    @created="handleMessageSent"
  />

  <!-- Popup Modal xem chi tiết bình chọn (đặt tại ChatView để không bị gián đoạn hay đóng khi realtime update) -->
  <PollDetailModal
    :is-open="showPollDetailModal"
    :poll="activeDetailPoll"
    :current-user-id="authStore.user?.userId"
    :can-close="chatStore.canManageActiveRoom || activeDetailPoll?.createdById === authStore.user?.userId"
    :closing-poll="detailClosingPoll"
    @close="showPollDetailModal = false"
    @toggle-option="handleDetailToggleOption"
    @close-poll="handleDetailClosePoll"
    @add-option="handleDetailAddOption"
  />

  <!-- Popup Modal thêm thành viên vào nhóm chat -->
  <AddMemberModal
    :show="showAddMemberModal"
    :roomId="chatStore.activeRoomId || ''"
    :existingMembers="chatStore.activeRoomMembers"
    :canManage="chatStore.canManageActiveRoom"
    @close="showAddMemberModal = false"
    @member-added="refreshRoomMembers"
  />

  <!-- Popup Modal lịch sử các lần chỉnh sửa tin nhắn -->
  <MessageHistoryModal
    :show="showHistoryModal"
    :historyList="selectedHistoryList"
    :currentContent="historyCurrentContent"
    :senderName="historySenderName"
    @close="showHistoryModal = false"
  />

  <!-- Trình xem ảnh / video toàn màn hình (Media Lightbox) -->
  <MediaLightboxModal
    :show="showMediaLightbox"
    :mediaList="lightboxMediaList"
    :initialIndex="lightboxInitialIndex"
    @close="showMediaLightbox = false"
  />

  <!-- Popup xem hồ sơ thành viên khi click vào thẻ tag mention trong tin nhắn -->
  <Teleport to="body">
    <div
      v-if="selectedUserProfile"
      class="profile-modal-backdrop"
      @click.self="closeUserProfile"
    >
      <div class="profile-modal-card-wrap">
        <div class="profile-modal-top-actions">
          <button
            type="button"
            class="profile-action-btn profile-close-btn"
            title="Đóng (Esc)"
            @click="closeUserProfile"
          >
            <font-awesome-icon icon="x" />
          </button>
        </div>

        <ContactProfileCard
          :contact="selectedUserProfile"
          @message="handleDirectMessageWithUser"
        />
      </div>
    </div>
  </Teleport>
</template>
<style scoped>
.ChatListSidebar {
  height: 100vh;
  max-height: 100vh;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.chat-view {
  position: relative;
  display: flex;
  flex-direction: row;
  height: 100vh;
  max-height: 100vh;
  min-height: 0;
  overflow: hidden;
  background-color: #f8f9fd;
  border-right: 1px solid #e6eaf2;
  border-left: 1px solid #e6eaf2;
}

.chat-main-area {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
  height: 100%;
  position: relative;
  overflow: hidden;
  background: var(--chat-theme-bg, #f8f9fd);
  background-size: cover;
  background-position: center center;
  background-repeat: no-repeat;
  background-attachment: fixed;
  transition: background 0.3s ease;
}

.chat-main-area::before {
  content: '';
  position: absolute;
  inset: 0;
  background: var(--chat-theme-overlay, transparent);
  pointer-events: none;
  z-index: 0;
  transition: background 0.3s ease;
}

.chat-main-area > * {
  position: relative;
  z-index: 1;
}

.chat-main-area .chat-body {
  background: transparent !important;
}

/* =========================================================================
   THEME STYLES CHO KHUNG CHAT (GRADIENT & WALLPAPER & CONTRAST)
   ========================================================================= */
/* Header themed */
.chat-main-area :deep(.chatheader) {
  background-color: var(--chat-header-bg, rgba(255, 255, 255, 0.95)) !important;
  backdrop-filter: blur(12px);
  transition: background-color 0.25s ease;
}

.chat-main-area.is-dark-theme :deep(.RoomName) {
  color: var(--chat-header-text, #f8fafc) !important;
}

.chat-main-area.is-dark-theme :deep(.StatusRoom) {
  color: var(--chat-header-subtext, rgba(255, 255, 255, 0.75)) !important;
}

/* Sent message bubble themed */
.chat-main-area :deep(.message--SendTo) {
  background: var(--chat-send-bubble-bg, #4b7bec) !important;
  color: var(--chat-send-bubble-text, #ffffff) !important;
  border: none !important;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.12);
}

/* Received message bubble themed */
.chat-main-area.has-custom-wallpaper :deep(.message:not(.message--SendTo)),
.chat-main-area.is-dark-theme :deep(.message:not(.message--SendTo)) {
  background: var(--chat-recv-bubble-bg, #ffffff) !important;
  color: var(--chat-recv-bubble-text, #1e293b) !important;
  border-color: var(--chat-recv-bubble-border, #e6eaf2) !important;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
}

/* Reply quote */
.chat-main-area :deep(.message-bubble-group--default .replied-quote-box) {
  border-left-color: var(--chat-theme-accent, #4b7bec);
}

.chat-main-area :deep(.replied-user-name) {
  color: var(--chat-theme-accent, #4b7bec);
}

/* Input area themed */
.chat-main-area :deep(.input_area) {
  background-color: var(--chat-input-bg, #ffffff) !important;
  border-color: var(--chat-input-border, #e6eaf2) !important;
  backdrop-filter: blur(12px);
  transition: all 0.25s ease;
}

.chat-main-area :deep(.input_area:focus-within) {
  border-color: var(--chat-theme-accent, #4b7bec) !important;
  box-shadow: 0 0 0 3px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
}

.chat-main-area :deep(#paperPlane) {
  color: var(--chat-theme-accent, #4b7bec) !important;
}

.chat-main-area :deep(#paperPlane:hover) {
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.18)) !important;
}

.chat-main-area :deep(.icon_input:hover),
.chat-main-area :deep(.icon_input.active) {
  color: var(--chat-theme-accent, #4b7bec) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.18)) !important;
}

/* Áp dụng --chat-input-icon-color cho tất cả theme có custom theme
   (bao gồm cả 2 theme tím: isDark=false hoặc inputBg sáng) */
.chat-main-area.has-custom-theme :deep(.icon_input) {
  color: var(--chat-input-icon-color, #64748b) !important;
}

.chat-main-area.has-custom-theme :deep(#paperPlane) {
  color: var(--chat-theme-accent, #4b7bec) !important;
}

/* Đảm bảo chữ trong ô textarea đọc rõ nếu inputBg sáng */
.chat-main-area.has-custom-theme :deep(.input_area textarea) {
  color: #1e293b !important;
}
.chat-main-area.has-custom-theme :deep(.input_area textarea::placeholder) {
  color: #94a3b8 !important;
}
.chat-main-area.is-dark-theme :deep(.input_area textarea) {
  color: #f8fafc !important;
}
.chat-main-area.is-dark-theme :deep(.input_area textarea::placeholder) {
  color: rgba(255, 255, 255, 0.5) !important;
}

/* Sender name, Time, Receipt & System Event Pill on themed backgrounds */
.chat-main-area.has-custom-theme :deep(.sender) {
  display: inline-block;
  width: fit-content;
  padding: 2px 9px;
  margin-bottom: 4px;
  border-radius: 10px;
  font-size: 11.5px;
  font-weight: 700;
  /* Mặc định trên nền sáng: màu chủ đạo có tone sẫm màu của theme */
  color: var(--chat-theme-accent-dark, #0f172a) !important;
  background-color: rgba(255, 255, 255, 0.75);
  border: 1px solid rgba(255, 255, 255, 0.6);
  backdrop-filter: blur(6px);
  text-shadow: none;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
}

.chat-main-area.is-dark-theme :deep(.sender) {
  color: #ffffff !important;
  background-color: rgba(15, 23, 42, 0.45);
  border: 1px solid rgba(255, 255, 255, 0.12);
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.25);
}

.chat-main-area.has-custom-theme :deep(.time),
.chat-main-area.has-custom-theme :deep(.edited-badge) {
  color: #ffffff !important;
  background-color: rgba(15, 23, 42, 0.32);
  padding: 1px 7px;
  border-radius: 8px;
  backdrop-filter: blur(4px);
  font-weight: 600;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.2);
}

.chat-main-area.has-custom-theme :deep(.receipt-text-status) {
  color: #ffffff !important;
  background-color: rgba(15, 23, 42, 0.34);
  padding: 2px 8px;
  border-radius: 10px;
  backdrop-filter: blur(4px);
}

.chat-main-area.has-custom-theme :deep(.chat-event-pill) {
  background-color: rgba(255, 255, 255, 0.88) !important;
  color: #1e293b !important;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 14px;
  padding: 4px 14px;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.08);
  backdrop-filter: blur(8px);
}

/* Icon thông báo hệ thống chuyển sang màu chủ đạo trầm/tối của theme để dễ nhìn, không chói gắt */
.chat-main-area.has-custom-theme :deep(.event-pin-icon) {
  color: var(--chat-theme-accent-dark, var(--chat-theme-accent, #1d4ed8)) !important;
}

.chat-main-area.is-dark-theme :deep(.event-pin-icon) {
  color: var(--chat-theme-accent, #93c5fd) !important;
}

.chat-main-area.is-dark-theme :deep(.chat-event-pill) {
  background-color: rgba(15, 23, 42, 0.72) !important;
  color: #f1f5f9 !important;
  border: 1px solid rgba(255, 255, 255, 0.14);
}

/* Date Divider Pill themed */
.chat-main-area.has-custom-theme :deep(.chat-time-divider-pill) {
  background-color: rgba(255, 255, 255, 0.88) !important;
  color: #1e293b !important;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.08);
  backdrop-filter: blur(8px);
}

.chat-main-area.is-dark-theme :deep(.chat-time-divider-pill) {
  background-color: rgba(15, 23, 42, 0.72) !important;
  color: #cbd5e1 !important;
  border: 1px solid rgba(255, 255, 255, 0.12) !important;
}

/* Scroll bottom button themed */
.chat-main-area :deep(.scroll-bottom-btn),
.scroll-bottom-btn {
  background-color: var(--chat-theme-accent, #4b7bec) !important;
  color: #ffffff !important;
  border: 1px solid rgba(255, 255, 255, 0.25) !important;
  box-shadow: 0 4px 14px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.35)) !important;
}

/* =========================================================================
   ĐỒNG BỘ MÀU NỔI THEME CHO PINNED MESSAGE, LỊCH HẸN & BÌNH CHỌN
   Chuyển các thành phần có màu xanh chủ đạo mặc định sang var(--chat-theme-accent)
   ========================================================================= */

/* 1. Tin nhắn đã ghim (PinnedMessage) */
.chat-main-area.has-custom-theme :deep(.pinned-container) {
  position: relative !important;
  z-index: 100 !important;
  background: var(--chat-header-bg, rgba(255, 255, 255, 0.95)) !important;
  border-bottom: 1px solid var(--chat-header-border, rgba(0, 0, 0, 0.08)) !important;
  backdrop-filter: blur(12px);
}
.chat-main-area.is-dark-theme :deep(.pinned-container) {
  border-bottom-color: rgba(255, 255, 255, 0.1) !important;
}
.chat-main-area.has-custom-theme :deep(.pinned-container .chatheader) {
  background-color: transparent !important;
}
.chat-main-area.has-custom-theme :deep(.pin-icon-badge) {
  background: var(--chat-theme-accent, #4b7bec) !important;
  box-shadow: 0 2px 8px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.28)) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-label-title) {
  color: var(--chat-theme-accent, #4b7bec) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-count-badge) {
  color: var(--chat-theme-accent, #4b7bec) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
  border-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.3)) !important;
}

/* Nút bấm & badge số ghim trên thanh ghim */
.chat-main-area.has-custom-theme :deep(.pin-extra-circle) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.16)) !important;
  border-color: var(--chat-theme-accent, #93c5fd) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-extra-circle:hover) {
  color: #ffffff !important;
  background-color: var(--chat-theme-accent, #2563eb) !important;
  border-color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-action-btn--active) {
  background-color: var(--chat-theme-accent, #2563eb) !important;
  border-color: var(--chat-theme-accent, #2563eb) !important;
  color: #ffffff !important;
  box-shadow: 0 2px 6px var(--chat-theme-accent-glow, rgba(37, 99, 235, 0.3)) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-action-btn:hover) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
  border-color: var(--chat-theme-accent, #93c5fd) !important;
  background-color: var(--chat-theme-accent-glow, #eff6ff) !important;
}
.chat-main-area.has-custom-theme :deep(.pin-action-btn--unpin:hover) {
  color: #dc2626 !important;
  border-color: #fca5a5 !important;
  background-color: #fef2f2 !important;
}

/* Dropdown danh sách tin nhắn đã ghim */
.chat-main-area :deep(.pinned-dropdown) {
  z-index: 25 !important;
}
.chat-main-area.has-custom-theme :deep(.pinned-dropdown) {
  border-color: var(--chat-header-border, #dbe4f3) !important;
  box-shadow: 0 16px 36px rgba(15, 37, 71, 0.16), 0 2px 10px rgba(15, 37, 71, 0.06) !important;
}
.chat-main-area.has-custom-theme :deep(.dropdown-thumbtack-circle) {
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.18)) !important;
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.dropdown-count-pill) {
  color: var(--chat-theme-accent, #2563eb) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
  border-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.3)) !important;
}
.chat-main-area.has-custom-theme :deep(.dropdown-collapse-btn) {
  color: var(--chat-theme-accent, #3b66d4) !important;
}
.chat-main-area.has-custom-theme :deep(.dropdown-collapse-btn:hover) {
  background-color: var(--chat-theme-accent-glow, #eff6ff) !important;
  border-color: var(--chat-theme-accent, #93c5fd) !important;
}
.chat-main-area.has-custom-theme :deep(.item-badge) {
  color: var(--chat-theme-accent, #4b7bec) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
}
.chat-main-area.has-custom-theme :deep(.item-badge-active) {
  background-color: var(--chat-theme-accent, #2563eb) !important;
  color: #ffffff !important;
  box-shadow: 0 2px 6px var(--chat-theme-accent-glow, rgba(37, 99, 235, 0.28)) !important;
}
.chat-main-area.has-custom-theme :deep(.dropdown-item-active) {
  background: linear-gradient(90deg, var(--chat-theme-accent-glow, rgba(37, 99, 235, 0.12)) 0%, rgba(255, 255, 255, 0.8) 100%) !important;
  border-left-color: var(--chat-theme-accent, #2563eb) !important;
  border-color: var(--chat-theme-accent-glow, #bfdbfe) !important;
}
.chat-main-area.has-custom-theme :deep(.active-viewing-pill) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
  background-color: var(--chat-theme-accent-glow, #dbeafe) !important;
  border-color: var(--chat-theme-accent-glow, #bfdbfe) !important;
}

/* Nội dung văn bản và tên người gửi trong thanh ghim */
.chat-main-area.is-dark-theme :deep(.pin-sender-name),
.chat-main-area.is-dark-theme :deep(.pin-text-content),
.chat-main-area.is-dark-theme :deep(.pin-colon) {
  color: #f1f5f9 !important;
}
.chat-main-area.is-dark-theme :deep(.pin-text-content) {
  color: #cbd5e1 !important;
}
.chat-main-area.is-dark-theme :deep(.left-header:hover) {
  background-color: rgba(255, 255, 255, 0.08) !important;
}
.chat-main-area.is-dark-theme :deep(.pin-action-btn) {
  background-color: rgba(255, 255, 255, 0.12) !important;
  border-color: rgba(255, 255, 255, 0.18) !important;
  color: #f1f5f9 !important;
}
.chat-main-area.is-dark-theme :deep(.pin-action-btn:hover) {
  background-color: rgba(255, 255, 255, 0.22) !important;
}
.chat-main-area.is-dark-theme :deep(.pin-action-btn--close:hover) {
  background-color: #ef4444 !important;
  border-color: #ef4444 !important;
  color: #ffffff !important;
}
.chat-main-area.is-dark-theme :deep(.pinned-dropdown) {
  background-color: #1e293b !important;
  border-color: rgba(255, 255, 255, 0.12) !important;
  box-shadow: 0 16px 36px rgba(0, 0, 0, 0.45) !important;
}
.chat-main-area.is-dark-theme :deep(.dropdown-header) {
  background: #0f172a !important;
  border-bottom-color: rgba(255, 255, 255, 0.1) !important;
}
.chat-main-area.is-dark-theme :deep(.dropdown-title),
.chat-main-area.is-dark-theme :deep(.item-sender) {
  color: #f8fafc !important;
}
.chat-main-area.is-dark-theme :deep(.item-content) {
  color: #cbd5e1 !important;
}
.chat-main-area.is-dark-theme :deep(.dropdown-item:hover) {
  background-color: rgba(255, 255, 255, 0.06) !important;
}
.chat-main-area.is-dark-theme :deep(.dropdown-item-active) {
  background: linear-gradient(90deg, var(--chat-theme-accent-glow, rgba(37, 99, 235, 0.2)) 0%, rgba(30, 41, 59, 0.9) 100%) !important;
  border-left-color: var(--chat-theme-accent, #2563eb) !important;
}

/* 2. Lịch hẹn & Nhắc hẹn (ReminderMessageCard) */
.chat-main-area.has-custom-theme :deep(.rem-leaf-month) {
  background: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.rem-leaf-day) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.rem-time-row) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.rem-banner-left) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
}
.chat-main-area.has-custom-theme :deep(.count-ok) {
  color: var(--chat-theme-accent, #059669) !important;
}
.chat-main-area.has-custom-theme :deep(.rem-rsvp-counts),
.chat-main-area.has-custom-theme :deep(.rem-rsvp-summary:hover .rem-rsvp-counts) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.btn-view-detail) {
  color: var(--chat-theme-accent, #2563eb) !important;
}

/* 3. Cuộc bình chọn (PollMessageCard) */
.chat-main-area.has-custom-theme :deep(.poll-banner-left) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
}
.chat-main-area.has-custom-theme :deep(.poll-question:hover) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.poll-status-pill:not(.pill-closed)) {
  color: var(--chat-theme-accent, #1d4ed8) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
}
.chat-main-area.has-custom-theme :deep(.option-checkbox.checked) {
  background: var(--chat-theme-accent, #2563eb) !important;
  border-color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.poll-option-row--selected) {
  border-color: var(--chat-theme-accent, #3b82f6) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.12)) !important;
}
.chat-main-area.has-custom-theme :deep(.poll-progress-bg--voted) {
  background: var(--chat-theme-accent, #bfdbfe) !important;
  opacity: 0.25 !important;
}
.chat-main-area.has-custom-theme :deep(.btn-confirm-add) {
  background: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.btn-trigger-add) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.btn-view-all-opts) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.poll-voter-summary-inline:hover),
.chat-main-area.has-custom-theme :deep(.poll-voter-summary-bar:hover .poll-voter-counts) {
  color: var(--chat-theme-accent, #2563eb) !important;
}
.chat-main-area.has-custom-theme :deep(.btn-poll-detail),
.chat-main-area.has-custom-theme :deep(.btn-detail-link) {
  color: var(--chat-theme-accent, #2563eb) !important;
}

/* 4. Thanh công cụ thao tác khi hover vào tin nhắn (Message hover action toolbar) */
.chat-main-area.has-custom-theme :deep(.message-actions) {
  background: rgba(255, 255, 255, 0.92) !important;
  backdrop-filter: blur(8px);
  padding: 2px 5px !important;
  border-radius: 999px !important;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.12), 0 0 0 1px rgba(255, 255, 255, 0.6) !important;
  gap: 3px !important;
}

.chat-main-area.is-dark-theme :deep(.message-actions) {
  background: rgba(30, 41, 59, 0.88) !important;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.3), 0 0 0 1px rgba(255, 255, 255, 0.12) !important;
}

/* Mobile: nút dịch hình tròn bằng chiều cao tin nhắn 1 dòng, nền mờ nhẹ hòa vào theme */
@media (max-width: 767px) {
  .chat-main-area.has-custom-theme :deep(.message-actions) {
    background: rgba(255, 255, 255, 0.42) !important;
    backdrop-filter: blur(6px);
    -webkit-backdrop-filter: blur(6px);
    padding: 0 !important;
    width: 26px !important;
    height: 26px !important;
    border-radius: 50% !important;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08) !important;
  }

  .chat-main-area.is-dark-theme :deep(.message-actions) {
    background: rgba(15, 23, 42, 0.42) !important;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.22) !important;
  }

  .system-message-badge.chat-event-pill {
    font-size: 11px !important;
    padding: 4px 10px !important;
    line-height: 1.35 !important;
  }
}

/* Icon khi chưa hover: có màu tương phản rõ ràng (#475569 trên nền sáng, #cbd5e1 trên nền tối) */
.chat-main-area.has-custom-theme :deep(.action-btn) {
  color: #475569 !important;
  transition: all 0.15s ease;
}

.chat-main-area.is-dark-theme :deep(.action-btn) {
  color: #cbd5e1 !important;
}

/* Khi hover từng icon: đổi sang màu theme nổi bật */
.chat-main-area.has-custom-theme :deep(.action-btn:hover),
.chat-main-area.has-custom-theme :deep(.action-btn.active) {
  color: var(--chat-theme-accent, #4b7bec) !important;
  background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.18)) !important;
}

.chat-main-area.has-custom-theme :deep(.pin-btn.is-pinned) {
  color: var(--chat-theme-accent, #4b7bec) !important;
}

/* =========================================================================
   5. ĐỒNG BỘ MÀU XANH Ở CHAT INFO SIDEBAR THEO THEME
   ========================================================================= */
.chat-info-sidebar.has-custom-theme {
  --sidebar-accent: var(--chat-theme-accent, #2563eb);
  --sidebar-accent-glow: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15));
}
.chat-info-sidebar.has-custom-theme .subview-header-left:hover .btn-back,
.chat-info-sidebar.has-custom-theme .subview-header-left:hover .subview-title h3 {
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .btn-back:hover {
  background-color: var(--sidebar-accent-glow) !important;
}
.chat-info-sidebar.has-custom-theme .room-name-inline-input {
  border-color: var(--sidebar-accent) !important;
  box-shadow: 0 0 0 2px var(--sidebar-accent-glow) !important;
}
.chat-info-sidebar.has-custom-theme .edit-mini-btn.btn-save {
  background-color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .quick-action-item.active .quick-action-circle {
  background-color: var(--sidebar-accent-glow) !important;
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .quick-action-item.active .quick-action-label {
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .subview-member-search-box:focus-within {
  border-color: var(--sidebar-accent) !important;
  box-shadow: 0 0 0 3px var(--sidebar-accent-glow) !important;
}
.chat-info-sidebar.has-custom-theme .rem-mini-month {
  background: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .rem-mini-day {
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .file-action-btn:hover {
  background-color: var(--sidebar-accent-glow) !important;
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .pending-count-pill,
.chat-info-sidebar.has-custom-theme .pending-box-badge {
  background-color: var(--sidebar-accent-glow) !important;
  color: var(--sidebar-accent) !important;
  border-color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .btn-approve-pending,
.chat-info-sidebar.has-custom-theme .btn-approve-icon {
  background-color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme .btn-member-more:hover {
  background-color: var(--sidebar-accent-glow) !important;
  color: var(--sidebar-accent) !important;
}
.chat-info-sidebar.has-custom-theme input[type="checkbox"]:checked {
  accent-color: var(--sidebar-accent) !important;
}

.chat-empty-area {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: #f8f9fd;
  padding: 40px 20px;
}

.chat-empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  max-width: 440px;
  background: #ffffff;
  padding: 48px 36px;
  border-radius: 24px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.04);
  border: 1px solid #eef2f6;
}

.empty-icon-bubble {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: linear-gradient(135deg, #e0e7ff 0%, #dbeafe 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 20px;
}

.empty-comment-icon {
  font-size: 32px;
  color: #4b7bec;
}

.empty-title {
  font-family: 'Quicksand', sans-serif;
  font-size: 20px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 10px;
}

.empty-desc {
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #64748b;
  line-height: 1.6;
}

.chat-body {
  flex: 1 1 0;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 16px 24px;
}

.chat-body::-webkit-scrollbar {
  width: 6px;
}

.chat-body::-webkit-scrollbar-track {
  background: transparent;
}

.chat-body::-webkit-scrollbar-thumb {
  background-color: #cbd5e1;
  border-radius: 4px;
}

.chat-body::-webkit-scrollbar-thumb:hover {
  background-color: #94a3b8;
}
.app-container {
  display: grid;
  grid-template-columns: 80px 370px 1fr;
  width: 100%;
  height: 100dvh;
  overflow: hidden;
  font-family: 'Quicksand', sans-serif;
}

/* [RESPONSIVE] Màn hình vừa (<= 1200px): InfoSidebar nổi dạng overlay để không bóp méo khung chat */
@media (max-width: 1200px) {
  .chat-view :deep(.chat-info-sidebar),
  .chat-view :deep(.search-sidebar),
  .chat-view :deep(.file-preview-sidebar) {
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    z-index: 150 !important;
    box-shadow: -4px 0 20px rgba(15, 23, 42, 0.14);
  }
}

/* [RESPONSIVE] Tablet (768px - 1024px): thu nhỏ thanh danh sách phòng bên trái & mở full FilePreviewSidebar */
@media (max-width: 1024px) {
  .app-container {
    grid-template-columns: var(--nav-width-tablet, 68px) var(--list-width-tablet, 270px) 1fr;
  }

  .chat-view :deep(.file-preview-sidebar) {
    position: fixed !important;
    inset: 0 !important;
    width: 100vw !important;
    max-width: 100vw !important;
    z-index: 200 !important;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): Master-Detail xếp tầng đàn hồi + Bottom Navigation Bar */
@media (max-width: 767px) {
  .app-container {
    position: relative;
    grid-template-columns: 1fr;
    height: 100dvh;
    padding-bottom: var(--nav-height-mobile, 58px);
  }

  .ChatListSidebar {
    position: absolute;
    inset: 0 0 var(--nav-height-mobile, 58px) 0;
    z-index: 1;
    height: auto;
    max-height: none;
    border-left: none;
    border-right: none;
  }

  .ChatListSidebar :deep(.ChatListSidebar) {
    height: 100% !important;
    max-height: 100% !important;
  }

  .ChatListSidebar :deep(.ChatList) {
    flex: 1 1 0 !important;
    height: auto !important;
    max-height: none !important;
  }

  .chat-view {
    position: absolute;
    inset: 0;
    z-index: 5;
    height: 100%;
    max-height: 100%;
    border-left: none;
    border-right: none;
    transform: translateX(100%);
    pointer-events: none;
    box-shadow: -8px 0 28px rgba(15, 23, 42, 0.16);
    transition: transform 0.26s cubic-bezier(0.25, 1, 0.5, 1);
    will-change: transform;
  }

  .app-container.mobile-chat-open {
    padding-bottom: 0;
  }

  /* [RESPONSIVE] Ẩn thanh điều hướng dưới cùng khi đang mở khung chat trên Mobile */
  .app-container.mobile-chat-open :deep(.sidebar) {
    display: none !important;
  }

  .app-container.mobile-chat-open .chat-view {
    transform: translateX(0);
    pointer-events: auto;
  }

  .chat-view.is-swiping {
    transition: none;
  }

  .chat-body {
    padding: 10px 8px;
  }

  .chat-view :deep(.search-sidebar .search-sidebar-inner) {
    height: 100% !important;
    min-height: 0 !important;
    display: flex !important;
    flex-direction: column !important;
  }

  .chat-view :deep(.search-sidebar .search-results-list) {
    flex: 1 1 0 !important;
    min-height: 0 !important;
    overflow-y: auto !important;
    -webkit-overflow-scrolling: touch;
    touch-action: pan-y;
  }

  /* [RESPONSIVE] Lớp 3 (z-index: 150): ChatInfoSidebar nằm trên toàn bộ thành phần khung chat (kể cả ghim & nút cuộn) */
  .chat-view :deep(.chat-info-sidebar),
  .chat-view :deep(.search-sidebar),
  .chat-view :deep(.file-preview-sidebar) {
    position: absolute;
    inset: 0;
    z-index: 150 !important;
    width: 100% !important;
    max-width: 100% !important;
    box-shadow: -8px 0 28px rgba(15, 23, 42, 0.2);
    transition: transform 0.26s cubic-bezier(0.25, 1, 0.5, 1);
    animation: mobileLayerSlideIn 0.26s cubic-bezier(0.25, 1, 0.5, 1);
    will-change: transform;
  }
}

@keyframes mobileLayerSlideIn {
  from {
    transform: translateX(100%);
  }
  to {
    transform: translateX(0);
  }
}
.input_text {
  flex-shrink: 0;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: white;
}

.chat-time-divider-row {
  display: flex;
  justify-content: center;
  align-items: center;
  margin: 16px 0 10px;
  width: 100%;
  user-select: none;
}

.chat-time-divider-pill {
  display: inline-block;
  padding: 4px 14px;
  background-color: rgba(226, 232, 240, 0.7);
  color: #64748b;
  border-radius: 12px;
  font-size: 11.5px;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  letter-spacing: 0.2px;
}

.chat-event-row {
  display: flex;
  justify-content: center;
  align-items: center;
  margin: 12px 0 8px;
  width: 100%;
}

.chat-event-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 14px;
  /* background-color: #f1f5f9; */
  color: #64748b;
  /* border: 1px solid #e2e8f0; */
  /* border-radius: 20px; */
  font-size: 12px;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  /* box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04); */
}

.poll-system-pill {
  cursor: pointer;
  background-color: #f8fafc;
  border: 1px dashed #cbd5e1;
  border-radius: 16px;
  padding: 4px 14px;
  transition: all 0.2s ease;
}

.poll-system-pill:hover {
  background-color: #eff6ff;
  border-color: #93c5fd;
  color: #2563eb;
  transform: translateY(-1px);
}

.poll-system-pill .poll-link-action {
  color: #2563eb;
  font-weight: 700;
  text-decoration: underline;
  text-underline-offset: 2px;
  margin-left: 2px;
}

.poll-system-pill strong {
  color: #1e293b;
  font-weight: 700;
}

.event-pin-icon {
  color: #4b7bec;
  font-size: 11px;
}

.floating-typing-bar {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 14px;
  margin: 0 0 4px 24px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12px;
  color: #4b7bec;
  font-weight: 600;
  width: fit-content;
  align-self: flex-start;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.04);
}

.typing-text {
  font-weight: 500;
}

.dots {
  display: inline-flex;
  align-items: center;
  gap: 3px;
}

.dot {
  width: 5px;
  height: 5px;
  background-color: #4b7bec;
  border-radius: 50%;
  display: inline-block;
  animation: typingBounce 1.4s infinite ease-in-out both;
}

.dot:nth-child(1) {
  animation-delay: -0.32s;
}

.dot:nth-child(2) {
  animation-delay: -0.16s;
}

@keyframes typingBounce {
  0%,
  80%,
  100% {
    transform: scale(0.6);
    opacity: 0.4;
  }
  40% {
    transform: scale(1.1);
    opacity: 1;
  }
}

.chat-sidebar-wrapper {
  height: 100%;
  overflow: hidden;
}

/* =========================================================================
   RIGHT DRAWER CONTAINER (PUSH DRAWER - CHUẨN ZALO PC)
   - Trượt đẩy mượt mà từ 0 -> 340px, khung chat co lại nhịp nhàng
   - Chuyển đổi nội dung giữa Tìm kiếm và Thông tin ngay tại chỗ (Cross-fade)
   ========================================================================= */
.right-drawer-container {
  display: flex;
  height: 100%;
  width: 0;
  min-width: 0;
  max-width: 340px;
  flex-shrink: 0;
  background-color: #ffffff;
  border-left: 1px solid transparent;
  overflow: hidden;
  transition:
    width 0.28s cubic-bezier(0.2, 0, 0, 1),
    border-color 0.2s ease;
  will-change: width;
  z-index: 25;
}

.right-drawer-container--open {
  width: 340px;
  min-width: 340px;
  border-left-color: #e2e8f0;
}

/* Cross-fade mượt mà khi hoán đổi giữa Tìm kiếm và Thông tin hội thoại */
.sidebar-fade-enter-active,
.sidebar-fade-leave-active {
  transition:
    opacity 0.18s cubic-bezier(0.2, 0, 0, 1),
    transform 0.18s cubic-bezier(0.2, 0, 0, 1);
  width: 340px;
  flex-shrink: 0;
}

.sidebar-fade-enter-from {
  opacity: 0;
  transform: translateX(14px);
}

.sidebar-fade-leave-to {
  opacity: 0;
  transform: translateX(-14px);
}


.load-more-container {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 10px 0 16px;
  width: 100%;
}

.load-more-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 16px;
  background-color: #ffffff;
  border: 1px solid #dbeafe;
  border-radius: 20px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  color: #3b82f6;
  cursor: pointer;
  box-shadow: 0 1px 4px rgba(59, 130, 246, 0.08);
  transition: all 0.2s ease;
}

.load-more-btn:hover {
  background-color: #eff6ff;
  border-color: #bfdbfe;
  color: #2563eb;
  transform: translateY(-1px);
  box-shadow: 0 2px 6px rgba(59, 130, 246, 0.15);
}

.load-more-icon {
  font-size: 12px;
}

.loading-more-indicator {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  background-color: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 20px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12px;
  font-weight: 600;
  color: #64748b;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
}

.loading-newer-container {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 8px;
  padding: 10px 0;
  width: 100%;
  color: #64748b;
  font-size: 12px;
  font-weight: 600;
  font-family: 'Quicksand', sans-serif;
}

.spinner-small {
  width: 12px;
  height: 12px;
  border: 2px solid #e2e8f0;
  border-top-color: #3b82f6;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.chat-input-wrapper {
  flex-shrink: 0;
  background-color: #ffffff;
  border-top: 1px solid #e6eaf2;
  padding: 12px 10px;
}

.scroll-bottom-btn {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  bottom: 92px;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background-color: #ffffff;
  color: #3b82f6;
  border: 1px solid #dbeafe;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.15);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 15px;
  z-index: 30;
  transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
}

.scroll-bottom-btn:hover {
  background-color: #3b82f6;
  color: #ffffff;
  border-color: #3b82f6;
  transform: translateX(-50%) translateY(-2px);
  box-shadow: 0 6px 20px rgba(59, 130, 246, 0.38);
}

.fade-enter-active,
.fade-leave-active {
  transition:
    opacity 0.22s ease,
    transform 0.22s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
  transform: translateX(-50%) translateY(10px);
}

.jumping-context-badge {
  position: absolute;
  top: 118px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 25;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 16px;
  border-radius: 999px;
  background: rgba(30, 64, 175, 0.92);
  color: #ffffff;
  font-family: 'Quicksand', sans-serif;
  font-size: 12.5px;
  font-weight: 700;
  box-shadow: 0 6px 20px rgba(37, 99, 235, 0.32);
  pointer-events: none;
}

.jumping-spinner {
  border-color: rgba(255, 255, 255, 0.35);
  border-top-color: #ffffff;
}

/* =========================================================================
   THANH TRẠNG THÁI ĐÃ GỬI / ĐÃ NHẬN / ĐÃ XEM (CĂN THẲNG MÉP PHẢI TIN NHẮN)
   ========================================================================= */
.msg-receipt-row {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  width: 100%;
  padding: 2px 0 4px 0;
  margin-top: 0;
  user-select: none;
}

/* ĐÃ GỬI / ĐÃ NHẬN: Nhãn chữ gọn nhẹ, không khung viền thô */
.receipt-text-status {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 1px 2px;
  font-family: 'Quicksand', sans-serif;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.2;
  cursor: default;
}

.receipt-text--sent {
  color: #94a3b8;
}

.receipt-text--delivered {
  color: #64748b;
}

.receipt-check-icon {
  font-size: 10px;
}

/* ĐÃ XEM: Chỉ hiện avatar nhỏ trần dưới mép phải tin nhắn, không chữ, không viền, đè lên 1/4 (-4px) */
.receipt-seen-avatars {
  display: inline-flex;
  align-items: center;
  justify-content: flex-end;
  padding: 0;
  margin: 0;
  background: transparent;
  border: none;
}

.receipt-mini-avatar-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  border: none;
  box-shadow: none;
  background: transparent;
  margin-left: -4px;
  transition: transform 0.18s ease;
  animation: popInReceiptAvatar 0.22s cubic-bezier(0.34, 1.56, 0.64, 1);
}

.receipt-mini-avatar-wrap:first-child {
  margin-left: 0;
}

.receipt-mini-avatar-wrap:hover {
  transform: scale(1.15) translateY(-1px);
  z-index: 3;
}

.receipt-more-count {
  margin-left: 2px;
  font-family: 'Quicksand', sans-serif;
  color: #64748b;
  font-size: 10.5px;
  font-weight: 700;
}

@keyframes popInReceiptAvatar {
  0% {
    opacity: 0;
    transform: scale(0.6);
  }
  100% {
    opacity: 1;
    transform: scale(1);
  }
}

.receipt-fade-enter-active,
.receipt-fade-leave-active {
  transition: all 0.16s ease;
}

.receipt-fade-enter-from,
.receipt-fade-leave-to {
  opacity: 0;
  transform: translateY(2px);
}

/* Khối hiển thị thẻ bình chọn căn giữa 100% dòng chat */
.chat-poll-center-row {
  display: flex;
  justify-content: center;
  align-items: center;
  width: 100%;
  padding: 8px 0;
  box-sizing: border-box;
}

.chat-poll-center-row:empty {
  display: none !important;
  padding: 0 !important;
  margin: 0 !important;
}

/* Hiệu ứng focus / highlight khi nhảy tới thẻ Poll */
.chat-poll-wrapper-row.highlight-msg {
  position: relative;
  z-index: 15;
  border-radius: 20px;
  animation: rowElectricHighlight 1.5s cubic-bezier(0.22, 1, 0.36, 1);
}

.chat-poll-wrapper-row.highlight-msg :deep(.poll-card) {
  animation: pollCardElectricBounce 1.5s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes pollCardElectricBounce {
  0% {
    transform: scale(1);
  }
  22% {
    transform: scale(1.03) translateY(-3px);
    box-shadow:
      0 0 0 2.5px #ffffff,
      0 0 0 5px #2563eb,
      0 14px 30px rgba(37, 99, 235, 0.45);
  }
  60% {
    transform: scale(1);
    box-shadow:
      0 0 0 2px #ffffff,
      0 0 0 3.5px rgba(37, 99, 235, 0.35),
      0 6px 18px rgba(37, 99, 235, 0.2);
  }
  100% {
    transform: scale(1);
    box-shadow: 0 3px 12px rgba(15, 23, 42, 0.06);
  }
}

@keyframes rowElectricHighlight {
  0% {
    background-color: rgba(37, 99, 235, 0);
  }
  20% {
    background-color: rgba(37, 99, 235, 0.16);
    box-shadow: 0 0 0 8px rgba(37, 99, 235, 0.16);
  }
  50% {
    background-color: rgba(37, 99, 235, 0.08);
    box-shadow: 0 0 0 8px rgba(37, 99, 235, 0.08);
  }
  100% {
    background-color: rgba(37, 99, 235, 0);
    box-shadow: 0 0 0 8px rgba(37, 99, 235, 0);
  }
}

/* =========================================================================
   POPUP XEM HỒ SƠ THÀNH VIÊN TỪ THẺ TAG MENTION
   ========================================================================= */
.profile-modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
  padding: 20px;
  animation: modalFadeIn 0.2s ease-out;
}

.profile-modal-card-wrap {
  position: relative;
  max-width: 500px;
  width: 100%;
  display: flex;
  justify-content: center;
  animation: modalScaleUp 0.25s cubic-bezier(0.16, 1, 0.3, 1);
}

.profile-modal-card-wrap :deep(.profile-card) {
  width: 100% !important;
  max-width: 500px;
  box-shadow: 0 20px 40px -15px rgba(0, 0, 0, 0.25), 0 0 0 1px rgba(0, 0, 0, 0.05);
}

.profile-modal-top-actions {
  position: absolute;
  top: 14px;
  right: 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  z-index: 50;
}

.profile-action-btn {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  border: none;
  background: rgba(255, 255, 255, 0.92);
  color: #64748b;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.12);
  transition: all 0.18s cubic-bezier(0.16, 1, 0.3, 1);
  font-size: 14px;
}

.profile-action-btn:hover {
  background: #ffffff;
  color: #0f172a;
  transform: scale(1.08);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.16);
}

@keyframes modalFadeIn {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes modalScaleUp {
  from {
    opacity: 0;
    transform: scale(0.95) translateY(8px);
  }
  to {
    opacity: 1;
    transform: scale(1) translateY(0);
  }
}

/* =========================================================================
   POPUP THÔNG BÁO "ĐÃ NHẮC TỚI BẠN" (MENTION JUMP PILL)
   ========================================================================= */
.mention-jump-pill {
  position: absolute;
  bottom: 92px;
  right: 24px;
  z-index: 35;
  display: flex;
  align-items: center;
  gap: 8px;
  background: #ffffff;
  border: 1.5px solid #3b82f6;
  border-radius: 9999px;
  padding: 6px 12px 6px 8px;
  box-shadow: 0 10px 25px -4px rgba(37, 99, 235, 0.28), 0 2px 8px rgba(0, 0, 0, 0.06);
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
  user-select: none;
}

.mention-jump-pill:hover {
  transform: translateY(-2px);
  background: #f0f7ff;
  border-color: #2563eb;
  box-shadow: 0 14px 30px -4px rgba(37, 99, 235, 0.38), 0 4px 10px rgba(0, 0, 0, 0.08);
}

.mention-pill-icon {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #3b82f6;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}

.mention-pill-text-wrap {
  display: flex;
  flex-direction: column;
  text-align: left;
  line-height: 1.2;
}

.mention-pill-title {
  font-size: 12.5px;
  font-weight: 700;
  color: #1e3a8a;
}

.mention-pill-sender {
  font-size: 11px;
  color: #64748b;
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mention-pill-arrow {
  color: #3b82f6;
  font-size: 11px;
  margin-left: 2px;
  animation: bounceDown 1.2s infinite;
}

.mention-pill-close {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: none;
  background: #f1f5f9;
  color: #94a3b8;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 9px;
  margin-left: 2px;
  transition: all 0.15s ease;
  flex-shrink: 0;
}

.mention-pill-close:hover {
  background: #e2e8f0;
  color: #ef4444;
}

@keyframes bounceDown {
  0%, 100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(3px);
  }
}

.mention-popup-slide-enter-active,
.mention-popup-slide-leave-active {
  transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
}

.mention-popup-slide-enter-from,
.mention-popup-slide-leave-to {
  opacity: 0;
  transform: translateY(14px) scale(0.92);
}
</style>
