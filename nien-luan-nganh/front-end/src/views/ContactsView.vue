<script setup>
// █████████████████████████████████████████████████████████████████████████████
// PHẦN 1: IMPORT, ROUTER & KHỞI TẠO STATE DANH BẠ
// █████████████████████████████████████████████████████████████████████████████
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'

import {
  getFriends,
  toContact,
  formatLastSeen,
  getFriendshipStatus,
  sendFriendRequest,
  cancelFriendRequest,
  blockUser,
  unblockUser,
  removeFriendship
} from '@/api/contacts.api'
import { getMe } from '@/api/auth.api'
import { getUserById } from '@/api/user.api'
import { http } from '@/api/http'
import { useChatStore } from '@/stores/chat'
import { useAuthStore } from '@/stores/auth'
import { initGlobalWebSocket, wsService } from '@/services/websocket'

const authStore = useAuthStore()
// [RESPONSIVE] Theo dõi breakpoint & vuốt xếp tầng quay lại trên Mobile
import { useResponsive, useMobileSwipeBack } from '@/composables/useResponsive'

const router = useRouter()
const route = useRoute()
const chatStore = useChatStore()
const { isMobile } = useResponsive()
const isMobileDetailOpen = ref(false)
const contactSwipe = useMobileSwipeBack(isMobile, isMobileDetailOpen, () => {
  isMobileDetailOpen.value = false
})
const startingChat = ref(false) // chặn bấm liên tục tạo phòng 2 lần

import NavigationSidebar from '@/components/common/NavigationSidebar.vue'
import ContactList from '@/components/contacts/ContactList.vue'
import ContactProfileCard from '@/components/contacts/ContactProfileCard.vue'
import ProfileInfoCard from '@/components/common/ProfileInfoCard.vue'
import UserAvatar from '@/components/common/UserAvatar.vue'
import { resolveFileUrl } from '@/api/storage.api'

const contacts = ref([])
const standaloneContact = ref(null)
const selectedContactId = ref(null)
const me = ref(null)
const loading = ref(false)
const errorMsg = ref('')

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 2: COMPUTED & TẢI DỮ LIỆU DANH BẠ / HỒ SƠ ĐANG CHỌN
// █████████████████████████████████████████████████████████████████████████████

// Đồng bộ trạng thái Đang hoạt động (online) realtime từ chatStore.rooms (WebSocket presence)
const liveContacts = computed(() => {
  return contacts.value.map((c) => {
    const directRoom = chatStore.rooms.find(
      (r) => r.roomType === 'DIRECT' && String(r.peerId) === String(c.id),
    )
    if (!directRoom) return c
    const isOnline = Boolean(directRoom.isOnline)
    return {
      ...c,
      online: isOnline,
      statusText: isOnline ? 'Đang hoạt động' : 'Ngoại tuyến',
    }
  })
})

const selectedContact = computed(() => {
  if (standaloneContact.value && standaloneContact.value.id === selectedContactId.value) {
    const directRoom = chatStore.rooms.find(
      (r) => r.roomType === 'DIRECT' && String(r.peerId) === String(standaloneContact.value.id),
    )
    if (directRoom) {
      const isOnline = Boolean(directRoom.isOnline)
      return {
        ...standaloneContact.value,
        online: isOnline,
        statusText: isOnline ? 'Đang hoạt động' : 'Ngoại tuyến',
      }
    }
    return standaloneContact.value
  }
  return liveContacts.value.find((c) => c.id === selectedContactId.value) || liveContacts.value[0]
})

const myInitials = computed(() => {
  const w = (me.value?.username || '').trim().split(/\s+/).filter(Boolean)
  if (!w.length) return '?'
  return (w.length === 1 ? w[0].slice(0, 2) : w[0][0] + w[w.length - 1][0]).toUpperCase()
})

// ─── Helper: Hợp nhất presenceMap của chatStore vào mảng contacts ───
const contactsWithPresence = computed(() => {
  return contacts.value.map((c) => {
    const presenceKey = String(c.id).toLowerCase()
    const p = chatStore.presenceMap[presenceKey]
    const isOnline = p ? p.isOnline : c.online
    const lastSeenAt = p ? p.lastSeenAt : c.lastSeenAt
    const statusText = isOnline ? 'Đang hoạt động' : formatLastSeen(lastSeenAt)
    return {
      ...c,
      online: isOnline,
      statusText,
      subtitle: statusText,
    }
  })
})

// selectedContact cũng cần phản ánh presence realtime
const selectedContactWithPresence = computed(() => {
  const base = standaloneContact.value && standaloneContact.value.id === selectedContactId.value
    ? standaloneContact.value
    : contacts.value.find((c) => c.id === selectedContactId.value) || contacts.value[0]
  if (!base) return null
  const presenceKey = String(base.id).toLowerCase()
  const p = chatStore.presenceMap[presenceKey]
  const isOnline = p ? p.isOnline : base.online
  const lastSeenAt = p ? p.lastSeenAt : base.lastSeenAt
  const statusText = isOnline ? 'Đang hoạt động' : formatLastSeen(lastSeenAt)
  return {
    ...base,
    online: isOnline,
    statusText,
    subtitle: statusText,
  }
})

// ─── Gọi batch API để lấy trạng thái presence lần đầu cho toàn bộ bạn bè ───
async function loadPresenceBatch(friendList) {
  if (!friendList || friendList.length === 0) return
  const userIds = friendList.map((c) => c.id).filter(Boolean)
  if (userIds.length === 0) return
  try {
    const res = await http.post('/users/presence/batch', { userIds })
    const list = res.data?.data || res.data || []
    chatStore.setBatchPresence(list)
  } catch (err) {
    console.warn('[ContactsView] Không lấy được batch presence:', err)
  }
}

// Tải danh bạ (bạn bè đã ACCEPTED) + thông tin cá nhân
async function loadData() {
  loading.value = true
  errorMsg.value = ''
  try {
    const [res, profile] = await Promise.all([getFriends(), getMe()])

    const list = Array.isArray(res) ? res : res?.content || []
    contacts.value = list.map(toContact)
    me.value = profile

    // Lấy presence ban đầu cho tất cả bạn bè
    await loadPresenceBatch(contacts.value)

    const queryUserId = route.query.userId
    if (queryUserId) {
      const found = contacts.value.find((c) => c.id === queryUserId)
      if (found) {
        selectedContactId.value = found.id
      } else {
        try {
          const [u, rel] = await Promise.all([
            getUserById(queryUserId),
            getFriendshipStatus(queryUserId).catch(() => null)
          ])
          if (u) {
            standaloneContact.value = {
              id: u.userId,
              friendshipId: rel?.friendshipId || null,
              name: u.username,
              username: u.username,
              role: [u.phoneNumber, u.email].filter(Boolean).join(' - ') || 'Người dùng',
              avatar: resolveFileUrl(u.avatarUrl || ''),
              online: false,
              statusText: 'Ngoại tuyến',
              bio: u.description || '',
              description: u.description || '',
              gender: u.gender || '',
              preferredLanguage: u.preferredLanguage || '',
              isFriend: rel?.status === 'ACCEPTED',
              isPending: rel?.status === 'PENDING',
              isBlocked: rel?.status === 'BLOCKED' && rel?.direction === 'OUTGOING'
            }
            selectedContactId.value = u.userId
          }
        } catch (e) {
          console.error('Không tìm thấy thông tin người dùng query:', e)
        }
      }
    } else {
      // Giữ nguyên người đang chọn khi tải lại nếu còn tồn tại hoặc nếu đang ở standaloneContact
      if (standaloneContact.value && standaloneContact.value.id === selectedContactId.value) {
        // Giữ nguyên standaloneContact
      } else {
        const stillExists = contacts.value.some((c) => c.id === selectedContactId.value)
        if (!stillExists) selectedContactId.value = contacts.value[0]?.id ?? null
      }
    }
  } catch (e) {
    console.error('Lỗi tải danh bạ:', e)
    errorMsg.value = e.response?.data?.message || 'Không tải được danh bạ'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  initGlobalWebSocket()
  if (chatStore.rooms.length === 0) {
    chatStore.fetchRooms()
  }
  loadData()
})

function onSelectContact(contact) {
  standaloneContact.value = null
  selectedContactId.value = contact.id
  // [RESPONSIVE] Trên Mobile, chọn liên hệ sẽ mở màn hình chi tiết
  if (isMobile.value) {
    isMobileDetailOpen.value = true
  }
}

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 3: THAO TÁC KẾT BẠN, THU HỒI LỜI MỜI, CHẶN & NHẮN TIN
// █████████████████████████████████████████████████████████████████████████████

// Xử lý thêm / hủy lời mời / block / unblock bạn bè
async function handleAddFriend(contact) {
  if (!contact?.id) return
  try {
    const res = await sendFriendRequest(contact.id)
    if (standaloneContact.value && standaloneContact.value.id === contact.id) {
      standaloneContact.value.isPending = true
      standaloneContact.value.friendshipId = res?.friendshipId
    }
  } catch (err) {
    console.error('Lỗi kết bạn:', err)
  }
}

async function handleCancelFriendRequest(contact) {
  if (!contact?.id) return
  try {
    if (contact.friendshipId) {
      await cancelFriendRequest(contact.friendshipId)
    }
    if (standaloneContact.value && standaloneContact.value.id === contact.id) {
      standaloneContact.value.isPending = false
      standaloneContact.value.friendshipId = null
    }
  } catch (err) {
    console.error('Lỗi thu hồi lời mời:', err)
  }
}

async function handleBlock(contact) {
  const targetId = contact?.id ?? contact?.userId
  if (!targetId) return
  if (!confirm(`Chặn ${contact.name || 'người dùng này'}? Người này sẽ không thể gửi tin nhắn hay gọi cho bạn.`)) return
  try {
    await blockUser(targetId)

    // Đảm bảo đã tải danh sách phòng (phòng trường hợp mới mở trang Danh bạ chưa vào Chat)
    if (chatStore.rooms.length === 0) {
      await chatStore.fetchRooms()
    }

    // Tìm phòng chat 1-1 với người bị chặn và bật cờ isBlockedByMe
    const directRoom = chatStore.rooms.find(
      (r) => r.roomType === 'DIRECT' && String(r.peerId) === String(targetId),
    )
    if (directRoom) {
      chatStore.updateRoomBlockStatus(directRoom.roomId, {
        isBlockedByMe: true,
        isBlockedByOther: false,
      })
    }

    // Cập nhật người đang xem hiển thị trạng thái đã chặn
    standaloneContact.value = {
      ...(standaloneContact.value?.id === targetId ? standaloneContact.value : contact),
      isBlocked: true,
      isFriend: false,
      isPending: false,
    }
    selectedContactId.value = targetId
    await loadData()
  } catch (err) {
    console.error('Lỗi chặn người dùng:', err)
    alert(err?.response?.data?.message || 'Không chặn được người này')
  }
}

async function handleRemoveContact(contact) {
  if (!contact?.friendshipId) return
  if (!confirm(`Xóa ${contact.name} khỏi danh sách bạn bè?`)) return
  try {
    await removeFriendship(contact.friendshipId)
    isMobileDetailOpen.value = false
    await loadData()
  } catch (e) {
    console.error('Lỗi xóa bạn:', e)
    alert(e.response?.data?.message || 'Không xóa được bạn')
  }
}

async function handleUnblock(contact) {
  const targetId = contact?.id ?? contact?.userId
  if (!targetId) return
  try {
    await unblockUser(targetId)
    if (standaloneContact.value && standaloneContact.value.id === targetId) {
      standaloneContact.value.isBlocked = false
      standaloneContact.value.isFriend = false
    }
    await loadData()
  } catch (err) {
    console.error('Lỗi bỏ chặn:', err)
    alert(err?.response?.data?.message || 'Không thể bỏ chặn người dùng này')
  }
}

async function handleMessageContact(contact) {
  if (startingChat.value) return
  const userId = contact?.userId ?? contact?.id
  if (!userId) return

  startingChat.value = true
  errorMsg.value = ''
  try {
    // Backend tự lấy phòng 1-1 đã có hoặc tạo mới, store tự chọn phòng đó làm phòng đang mở
    const room = await chatStore.startDirectChat(userId)
    if (room?.roomId) {
      router.push('/chat')
    } else {
      errorMsg.value = 'Không mở được cuộc trò chuyện'
    }
  } catch (e) {
    console.error('Lỗi mở cuộc trò chuyện:', e)
    errorMsg.value = e.response?.data?.message || 'Không thể mở cuộc trò chuyện'
  } finally {
    startingChat.value = false
  }
}
</script>

<template>
  <div class="app-container" :class="{ 'mobile-detail-open': isMobile && isMobileDetailOpen }">
    <!-- Cột 1: Navigation Sidebar -->
    <NavigationSidebar current-page="contactList" />

    <!-- Cột 2: Danh sách liên hệ -->
    <div class="ContactListSidebar">
      <ContactList
        :contacts="liveContacts"
        :selected-id="selectedContactId"
        @select="onSelectContact"
        @refresh="loadData"
        @block="handleBlock"
      />
    </div>

    <!-- Cột 3: Chi tiết liên hệ -->
    <div
      class="contacts-view"
      :class="{ 'is-swiping': contactSwipe.isSwiping.value }"
      :style="contactSwipe.detailStyle()"
      @touchstart.passive="contactSwipe.onTouchStart"
      @touchmove.passive="contactSwipe.onTouchMove"
      @touchend="contactSwipe.onTouchEnd"
    >
      <!-- Header / Topbar -->
      <div class="contacts-topbar">
        <!-- [RESPONSIVE] Nút quay lại danh sách liên hệ trên Mobile -->
        <button
          v-if="isMobile"
          type="button"
          class="mobile-back-btn"
          @click="isMobileDetailOpen = false"
        >
          <font-awesome-icon icon="chevron-left" />
          <span>Danh bạ</span>
        </button>
        <div class="topbar-actions">
        </div>
      </div>

      <!-- Main Body Content -->
      <div class="contacts-body">
        <!-- Title & Introduction Section -->
        <p v-if="loading" class="state-msg">Đang tải danh bạ...</p>
        <p v-if="errorMsg" class="state-msg state-error">{{ errorMsg }}</p>

        <!-- Contact Profile Card & Thông tin cá nhân -->
        <div class="card-display-area">
          <template v-if="selectedContact">
            <ContactProfileCard
              :contact="selectedContact"
              @message="handleMessageContact"
              @add-friend="handleAddFriend"
              @cancel-friend-request="handleCancelFriendRequest"
              @unblock="handleUnblock"
              @block="handleBlock"
              @remove="handleRemoveContact"
            />
            <ProfileInfoCard :user="selectedContact" />
          </template>
          <p v-else-if="!loading && !errorMsg" class="state-msg">
            Bạn chưa có liên hệ nào. Bấm dấu + để thêm bạn bè.
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>

.app-container {
  display: grid;
  grid-template-columns: 80px 370px 1fr;
  width: 100%;
  height: 100vh;
  overflow: hidden;
  font-family: 'Quicksand', sans-serif;
}

.ContactListSidebar {
  height: 100%;
  overflow: hidden;
}

.contacts-view {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #f8f9fd;
  border-left: 1px solid #e6eaf2;
  overflow-y: auto;
}

/* Topbar */
.contacts-topbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 0 40px;
  height: 70px;
  background-color: #ffffff;
  border-bottom: 1px solid #e6eaf2;
  flex-shrink: 0;
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}

.user-avatar-badge {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  background-color: #4b88f6;
  color: #ffffff;
  border-radius: 12px;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  transition: transform 0.2s ease;
}

.user-avatar-badge:hover {
  transform: scale(1.05);
}

/* Body Content */
.contacts-body {
  flex: 1;
  padding: 36px 48px;
  display: flex;
  flex-direction: column;
}

.card-display-area {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  margin-top: 20px;
}

.state-msg {
  font-size: 14px;
  color: #64748b;
  margin: 0 0 16px 0;
}

.state-error {
  color: #dc2626;
}

/* [RESPONSIVE] Nút quay lại trên Mobile */
.mobile-back-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border: none;
  border-radius: 10px;
  background-color: #f1f5f9;
  color: #1e293b;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
}

/* [RESPONSIVE] Tablet (768px - 1024px): thu nhỏ danh sách liên hệ bên trái */
@media (max-width: 1024px) {
  .app-container {
    grid-template-columns: var(--nav-width-tablet, 68px) var(--list-width-tablet, 270px) 1fr;
  }

  .contacts-body {
    padding: 24px 20px;
  }
}

/* [RESPONSIVE] Mobile (<= 767px): Master-Detail xếp tầng + vuốt phải quay lại + Bottom Navigation Bar */
@media (max-width: 767px) {
  .app-container {
    position: relative;
    grid-template-columns: 1fr;
    height: 100dvh;
    padding-bottom: var(--nav-height-mobile, 58px);
  }

  .ContactListSidebar {
    position: absolute;
    inset: 0 0 var(--nav-height-mobile, 58px) 0;
    z-index: 1;
  }

  .contacts-view {
    position: absolute;
    inset: 0 0 var(--nav-height-mobile, 58px) 0;
    height: auto;
    z-index: 5;
    border-left: none;
    transform: translateX(100%);
    pointer-events: none;
    box-shadow: -8px 0 28px rgba(15, 23, 42, 0.16);
    transition: transform 0.26s cubic-bezier(0.25, 1, 0.5, 1);
    will-change: transform;
  }

  .app-container.mobile-detail-open .contacts-view {
    transform: translateX(0);
    pointer-events: auto;
  }

  .contacts-view.is-swiping {
    transition: none;
  }

  .contacts-topbar {
    justify-content: space-between;
    padding: 0 12px;
    height: 52px;
  }

  .contacts-body {
    padding: 10px 12px 16px;
  }

  .card-display-area {
    margin-top: 0;
    gap: 10px;
  }
}
</style>
