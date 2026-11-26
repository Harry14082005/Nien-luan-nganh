<script setup>
// █████████████████████████████████████████████████████████████████████████████
// PHẦN 1: IMPORT, EMITS & KHỞI TẠO STATE
// █████████████████████████████████████████████████████████████████████████████
import { ref, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getFriends } from '@/api/contacts.api'
import { getRoomInviteInfo } from '@/api/room.api'
import { useChatStore } from '@/stores/chat'
import UserAvatar from '@/components/common/UserAvatar.vue'
import { resolveFileUrl } from '@/api/storage.api'

const emit = defineEmits(['close'])
const router = useRouter()
const chatStore = useChatStore()

const activeTab = ref('direct') // 'direct' | 'group'
const searchKeyword = ref('')
const allFriends = ref([])
const users = ref([])
const loadingUsers = ref(false)
const submitting = ref(false)
const errorMsg = ref('')

// Dành cho Tham gia nhóm qua liên kết mời
const inviteLinkInput = ref('')
const joiningByLink = ref(false)

const handleJoinByLink = async () => {
  const raw = inviteLinkInput.value.trim()
  if (!raw || joiningByLink.value) return
  errorMsg.value = ''

  // Hỗ trợ cả dán nguyên link (vd: http://.../join/xyz123) hoặc chỉ dán mã code (xyz123)
  let code = raw
  if (raw.includes('/join/')) {
    const parts = raw.split('/join/')
    code = parts[parts.length - 1].split('?')[0].split('/')[0].trim()
  }

  if (!code) {
    errorMsg.value = 'Mã hoặc liên kết mời không hợp lệ'
    return
  }

  // Kiểm tra tính hợp lệ của mã mời với backend trước khi điều hướng
  joiningByLink.value = true
  try {
    await getRoomInviteInfo(code)
    emit('close')
    router.push(`/join/${code}`)
  } catch (err) {
    errorMsg.value = err?.response?.data?.message || 'Liên kết hoặc mã mời không hợp lệ hoặc nhóm không tồn tại.'
  } finally {
    joiningByLink.value = false
  }
}

// Dành cho Tạo nhóm
const groupName = ref('')
const selectedUsers = ref([]) // mảng các user object đã chọn

let debounceTimer = null

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 2: TẢI & TÌM KIẾM DANH SÁCH BẠN BÈ
// █████████████████████████████████████████████████████████████████████████████

const loadInitialFriends = async () => {
  loadingUsers.value = true
  errorMsg.value = ''
  try {
    const res = await getFriends({ page: 0, size: 500 })
    const list = Array.isArray(res) ? res : res?.content || []
    allFriends.value = list
      .map((item) => {
        const u = item.friend || item
        if (!u || !u.userId) return null
        const online =
          u.isOnline ||
          (u.lastSeenAt ? Date.now() - new Date(u.lastSeenAt).getTime() < 5 * 60 * 1000 : false)
        return {
          userId: u.userId,
          username: u.username || 'Người dùng',
          email: u.email || '',
          phoneNumber: u.phoneNumber || '',
          avatarUrl: u.avatarUrl || '',
          isOnline: Boolean(online),
        }
      })
      .filter(Boolean)

    applySearchFilter(searchKeyword.value)
  } catch (err) {
    console.error('Lỗi khi tải danh sách bạn bè:', err)
    errorMsg.value = 'Không thể tải danh sách bạn bè'
    allFriends.value = []
    users.value = []
  } finally {
    loadingUsers.value = false
  }
}

const applySearchFilter = (q) => {
  const trimmed = (q || '').trim().toLowerCase()
  if (!trimmed) {
    users.value = [...allFriends.value]
    return
  }
  users.value = allFriends.value.filter((u) => {
    const nameMatch = u.username && u.username.toLowerCase().includes(trimmed)
    const emailMatch = u.email && u.email.toLowerCase().includes(trimmed)
    const phoneMatch = u.phoneNumber && u.phoneNumber.toLowerCase().includes(trimmed)
    return nameMatch || emailMatch || phoneMatch
  })
}

watch(searchKeyword, (newVal) => {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    applySearchFilter(newVal)
  }, 150)
})

onMounted(() => {
  loadInitialFriends()
})

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 3: BẮT ĐẦU CHAT 1-1 & TẠO NHÓM CHAT MỚI
// █████████████████████████████████████████████████████████████████████████████

// Bắt đầu chat 1-1
const handleStartDirect = async (user) => {
  if (submitting.value || !user?.userId) return
  submitting.value = true
  errorMsg.value = ''
  try {
    await chatStore.startDirectChat(user.userId)
    emit('close')
  } catch (err) {
    errorMsg.value = err?.response?.data?.message || 'Không thể tạo cuộc trò chuyện'
  } finally {
    submitting.value = false
  }
}

// Chọn / Bỏ chọn thành viên cho Nhóm
const isUserSelected = (userId) => {
  return selectedUsers.value.some((u) => u.userId === userId)
}

const toggleSelectUser = (user) => {
  const idx = selectedUsers.value.findIndex((u) => u.userId === user.userId)
  if (idx !== -1) {
    selectedUsers.value.splice(idx, 1)
  } else {
    selectedUsers.value.push(user)
  }
}

// Tạo nhóm chat
const handleCreateGroup = async () => {
  const name = groupName.value.trim()
  if (!name) {
    errorMsg.value = 'Vui lòng nhập tên nhóm chat'
    return
  }
  if (selectedUsers.value.length === 0) {
    errorMsg.value = 'Vui lòng chọn ít nhất 1 thành viên vào nhóm'
    return
  }

  submitting.value = true
  errorMsg.value = ''
  try {
    const memberIds = selectedUsers.value.map((u) => u.userId)
    await chatStore.createGroupChat({
      roomName: name,
      memberIds,
    })
    emit('close')
  } catch (err) {
    errorMsg.value = err?.response?.data?.message || 'Không thể tạo nhóm chat'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal-card">
      <!-- Header -->
      <div class="modal-header">
        <h3>Cuộc trò chuyện mới</h3>
        <button class="close-btn" @click="emit('close')">✕</button>
      </div>

      <!-- [RESPONSIVE] Ô dán link mời tham gia nhóm đặt trên cùng, nút tham gia dạng icon ở bên phải -->
      <div class="join-link-section">
        <div class="join-link-row">
          <div class="join-link-box">
            <font-awesome-icon icon="link" class="join-link-icon" />
            <input
              v-model="inviteLinkInput"
              type="text"
              class="join-link-input"
              placeholder="Dán link hoặc mã mời nhóm..."
              @keydown.enter.prevent="handleJoinByLink"
            />
          </div>
          <button
            type="button"
            class="join-link-icon-btn"
            :disabled="!inviteLinkInput.trim() || joiningByLink"
            title="Tham gia nhóm bằng liên kết"
            @click="handleJoinByLink"
          >
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4" />
              <polyline points="10 17 15 12 10 7" />
              <line x1="15" y1="12" x2="3" y2="12" />
            </svg>
          </button>
        </div>
      </div>

      <!-- Tabs -->
      <div class="modal-tabs">
        <button
          class="tab-btn"
          :class="{ active: activeTab === 'direct' }"
          @click="
            activeTab = 'direct';
            errorMsg = '';
          "
        >
          Nhắn tin 1-1
        </button>
        <button
          class="tab-btn"
          :class="{ active: activeTab === 'group' }"
          @click="
            activeTab = 'group';
            errorMsg = '';
          "
        >
          Tạo nhóm chat
        </button>
      </div>

      <!-- Nếu là Tạo nhóm: Ô nhập tên nhóm & danh sách đã chọn -->
      <div v-if="activeTab === 'group'" class="group-setup">
        <input
          v-model="groupName"
          type="text"
          class="text-input"
          placeholder="Nhập tên nhóm (VD: Nhóm Đồ Án KTPM)..."
        />
        <div v-if="selectedUsers.length > 0" class="selected-chips">
          <span v-for="u in selectedUsers" :key="u.userId" class="chip">
            {{ u.username || u.email }}
            <button type="button" class="chip-remove" @click="toggleSelectUser(u)">×</button>
          </span>
        </div>
      </div>

      <!-- Ô tìm kiếm người dùng -->
      <div class="search-section">
        <input
          v-model="searchKeyword"
          type="text"
          class="text-input"
          placeholder="Tìm kiếm bạn bè theo tên, email hoặc số điện thoại..."
        />
      </div>

      <div v-if="errorMsg" class="error-banner">{{ errorMsg }}</div>

      <!-- Danh sách kết quả người dùng (Bạn bè) -->
      <div class="user-list">
        <div v-if="loadingUsers" class="empty-state">Đang tải danh sách bạn bè...</div>
        <div v-else-if="allFriends.length === 0" class="empty-state">
          Bạn chưa có bạn bè nào trong danh bạ.
        </div>
        <div v-else-if="users.length === 0" class="empty-state">
          Không tìm thấy bạn bè nào phù hợp.
        </div>

        <template v-else>
          <div
            v-for="user in users"
            :key="user.userId"
            class="user-row"
            @click="activeTab === 'direct' ? handleStartDirect(user) : toggleSelectUser(user)"
          >
            <div class="user-avatar-wrap">
              <UserAvatar
                :name="user.username || user.email"
                :src="resolveFileUrl(user.avatarUrl)"
                :size="42"
                shape="squircle"
                radius="12px"
              />
              <span v-if="user.isOnline" class="online-dot"></span>
            </div>

            <div class="user-info">
              <div class="user-name">{{ user.username || 'Người dùng' }}</div>
              <div class="user-sub">{{ user.email || user.phoneNumber || '' }}</div>
            </div>

            <!-- Tab Nhắn tin 1-1 -->
            <div v-if="activeTab === 'direct'">
              <button
                class="action-btn"
                :disabled="submitting"
                @click.stop="handleStartDirect(user)"
              >
                {{ submitting ? 'Đang mở...' : 'Nhắn tin' }}
              </button>
            </div>

            <!-- Tab Tạo nhóm (Chọn nhiều) -->
            <div v-else>
              <input
                type="checkbox"
                class="user-checkbox"
                :checked="isUserSelected(user.userId)"
                @click.stop="toggleSelectUser(user)"
              />
            </div>
          </div>
        </template>
      </div>

      <!-- Footer cho Tạo nhóm -->
      <div v-if="activeTab === 'group'" class="modal-footer">
        <button class="cancel-btn" @click="emit('close')">Hủy</button>
        <button class="create-btn" :disabled="submitting" @click="handleCreateGroup">
          {{ submitting ? 'Đang tạo...' : `Tạo nhóm (${selectedUsers.length})` }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
  font-family: 'Quicksand', sans-serif;
}

.modal-card {
  width: 440px;
  max-width: 92vw;
  height: min(540px, 82dvh);
  max-height: 82dvh;
  background: #ffffff;
  border-radius: 16px;
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.18);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* [RESPONSIVE] Nút tham gia bằng link nằm bên ngoài bên phải & cố định chiều cao 2 tab */
.join-link-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.join-link-row .join-link-box {
  flex: 1;
  min-width: 0;
  height: 40px !important;
  box-sizing: border-box;
}

.join-link-icon-btn {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border: none;
  border-radius: 10px;
  background-color: #2563eb;
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background-color 0.15s ease, opacity 0.15s ease;
}

.join-link-icon-btn:hover:not(:disabled) {
  background-color: #1d4ed8;
}

.join-link-icon-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.user-list {
  flex: 1 1 0 !important;
  min-height: 0 !important;
  max-height: none !important;
  overflow-y: auto !important;
}

.modal-footer {
  flex-shrink: 0 !important;
  margin-top: auto;
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid #e6eaf2;
}

.modal-header h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: #1c2540;
}

.close-btn {
  background: none;
  border: none;
  font-size: 18px;
  color: #8f98ab;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 8px;
}

.close-btn:hover {
  background: #f3f6fd;
  color: #1c2540;
}

.modal-tabs {
  display: flex;
  gap: 8px;
  padding: 12px 20px 0;
}

.tab-btn {
  flex: 1;
  padding: 9px 12px;
  border: none;
  border-radius: 10px;
  background: #f3f6fd;
  color: #5b6785;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.15s;
}

.tab-btn.active {
  background: #4b7bec;
  color: #ffffff;
}

.group-setup {
  padding: 12px 20px 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

/* ==========================================
   Ô DÁN LINK MỜI THAM GIA NHÓM
   ========================================== */
.join-link-section {
  padding: 12px 20px 0;
}

.join-link-box {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #f8fafc;
  border: 1px dashed #cbd5e1;
  border-radius: 10px;
  padding: 6px 10px;
  transition: all 0.15s ease;
}

.join-link-box:focus-within {
  border-color: #3b82f6;
  background: #ffffff;
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.1);
}

.join-link-icon {
  color: #64748b;
  font-size: 13px;
  margin-left: 2px;
  flex-shrink: 0;
}

.join-link-input {
  flex: 1;
  min-width: 0;
  border: none;
  background: transparent;
  outline: none;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  color: #1e293b;
}

.join-link-btn {
  padding: 6px 12px;
  background: #2563eb;
  color: #ffffff;
  border: none;
  border-radius: 6px;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.15s ease;
  flex-shrink: 0;
}

.join-link-btn:hover:not(:disabled) {
  background: #1d4ed8;
}

.join-link-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.search-section {
  padding: 12px 20px;
}

.text-input {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 14px;
  border: 1px solid #dce2ef;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #1c2540;
  background: #f8f9fd;
  outline: none;
}

.text-input:focus {
  border-color: #4b7bec;
  background: #ffffff;
}

.selected-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 70px;
  overflow-y: auto;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  background: #e6edfd;
  color: #3b6fe0;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.chip-remove {
  border: none;
  background: none;
  color: #3b6fe0;
  font-size: 14px;
  cursor: pointer;
  padding: 0 2px;
}

.error-banner {
  margin: 0 20px 8px;
  padding: 8px 12px;
  border-radius: 8px;
  background: #fee2e2;
  color: #dc2626;
  font-size: 13px;
  font-weight: 600;
}

.user-list {
  flex: 1;
  overflow-y: auto;
  padding: 4px 12px 12px;
  min-height: 220px;
  max-height: 320px;
}

.empty-state {
  text-align: center;
  color: #8f98ab;
  padding: 36px 12px;
  font-size: 14px;
}

.user-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.15s;
}

.user-row:hover {
  background: #f3f6fd;
}

.user-avatar-wrap {
  position: relative;
  flex-shrink: 0;
  display: inline-flex;
}

.user-info {
  flex: 1;
  min-width: 0;
}

.user-name {
  font-size: 15px;
  font-weight: 600;
  color: #1c2540;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-sub {
  font-size: 12px;
  color: #8f98ab;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.action-btn {
  padding: 6px 12px;
  border: none;
  border-radius: 8px;
  background: #e6edfd;
  color: #3b6fe0;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  font-size: 13px;
  cursor: pointer;
}

.action-btn:hover {
  background: #4b7bec;
  color: #ffffff;
}

.user-checkbox {
  width: 18px;
  height: 18px;
  accent-color: #4b7bec;
  cursor: pointer;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 20px;
  border-top: 1px solid #e6eaf2;
}

.cancel-btn {
  padding: 8px 16px;
  border: 1px solid #dce2ef;
  border-radius: 10px;
  background: #ffffff;
  color: #5b6785;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  cursor: pointer;
}

.create-btn {
  padding: 8px 18px;
  border: none;
  border-radius: 10px;
  background: #4b7bec;
  color: #ffffff;
  font-family: 'Quicksand', sans-serif;
  font-weight: 600;
  cursor: pointer;
}

.create-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>

