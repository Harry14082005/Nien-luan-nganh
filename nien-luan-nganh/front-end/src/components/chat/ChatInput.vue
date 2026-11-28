<script setup>
/**
 * =========================================================================
 * Component: ChatInput.vue
 * =========================================================================
 * - Thanh nhập liệu tin nhắn ở dưới cùng của khung chat.
 * - Hỗ trợ gửi tin nhắn bằng cách bấm Enter hoặc click vào nút PaperPlane.
 * - Tích hợp cơ chế Typing Indicator thông minh (Debounce):
 *   + Khi bắt đầu gõ ký tự đầu tiên -> gửi tín hiệu isTyping = true qua STOMP.
 *   + Nếu ngừng gõ sau 2.5 giây -> tự động gửi tín hiệu isTyping = false.
 *   + Khi bấm gửi tin nhắn -> hủy trạng thái gõ ngay lập tức để ẩn dấu nhấp nháy bên người nhận.
 */

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 1: IMPORT, PROPS/EMITS & KHỞI TẠO STATE
// █████████████████████████████████████████████████████████████████████████████
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue';
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome';
import EmojiPicker from 'vue3-emoji-picker';
import 'vue3-emoji-picker/css';
import { useChatStore, getReplySnippet } from '@/stores/chat';
import { useAuthStore } from '@/stores/auth';
import UserAvatar from '@/components/common/UserAvatar.vue';
import { resolveFileUrl } from '@/api/storage.api';
import { unblockUser } from '@/api/contacts.api';

const chatStore = useChatStore();
const authStore = useAuthStore();
const emit = defineEmits(['messageSent', 'openCreateReminder', 'openCreatePoll']);
const text = ref(''); // Nội dung văn bản đang soạn trong ô textarea
const drafts = ref({}); // Lưu trữ nội dung nháp riêng cho từng phòng chat: { [roomId]: string }
const textareaRef = ref(null); // Ref tới ô textarea để tự động focus
const imageInputRef = ref(null);
const fileInputRef = ref(null);
const showEmojiPicker = ref(false); // Trạng thái ẩn/hiện popup Emoji Picker
const showMoreMenu = ref(false); // [RESPONSIVE] Popup menu dấu + (Tạo lịch hẹn / Bình chọn)
const isUnblocking = ref(false);

// Ngưỡng tự động chuyển tin nhắn siêu dài thành tệp .md (mặc định > 200 từ)
const LONG_MESSAGE_WORD_LIMIT = 200;
const currentWordCount = computed(() => {
    const trimmed = text.value.trim();
    return trimmed ? trimmed.split(/\s+/).length : 0;
});
const isLongMessage = computed(() => currentWordCount.value > LONG_MESSAGE_WORD_LIMIT);

// Kiểm tra trạng thái bị chặn của phòng DIRECT hiện tại
const isBlockedByMe = computed(() => {
    return chatStore.activeRoom?.roomType === 'DIRECT' && Boolean(chatStore.activeRoom?.isBlockedByMe);
});

const isBlockedByOther = computed(() => {
    return chatStore.activeRoom?.roomType === 'DIRECT' && Boolean(chatStore.activeRoom?.isBlockedByOther);
});

// Xử lý mở khóa / gỡ block người dùng
const handleUnblock = async () => {
    const peerId = chatStore.activeRoom?.peerId;
    if (!peerId || isUnblocking.value) return;
    try {
        isUnblocking.value = true;
        await unblockUser(peerId);
        // Cập nhật lại store
        chatStore.updateRoomBlockStatus(chatStore.activeRoomId, {
            isBlockedByMe: false,
            isBlockedByOther: false
        });
        await chatStore.fetchRooms();
    } catch (err) {
        console.error('Lỗi khi bỏ chặn người dùng:', err);
    } finally {
        isUnblocking.value = false;
    }
};

// MẢNG LƯU TRỮ CÁC FILE/ẢNH ĐANG CHỜ GỬI (ĐÃ CHỌN)
const selectedFiles = ref([]);

let typingTimer = null; // Bộ đếm thời gian debounce phát hiện người dùng dừng gõ
let isCurrentlyTyping = false; // Cờ ghi nhận trạng thái đang gõ phím hiện tại

/**
 * Đóng / Mở popup chọn Emoji
 */
const toggleEmojiPicker = () => {
    showEmojiPicker.value = !showEmojiPicker.value;
};

/**
 * Xử lý khi người dùng chọn 1 Emoji:
 * Chèn emoji vào vị trí con trỏ chuột hiện tại của textarea
 */
const onSelectEmoji = (emoji) => {
    const el = textareaRef.value;
    if (!el) {
        text.value += emoji.i;
        handleInput();
        return;
    }
    const start = el.selectionStart ?? text.value.length;
    const end = el.selectionEnd ?? text.value.length;
    const val = text.value;
    text.value = val.substring(0, start) + emoji.i + val.substring(end);
    nextTick(() => {
        el.selectionStart = el.selectionEnd = start + emoji.i.length;
        el.focus();
    });
    handleInput();
};

/**
 * Đóng Emoji Picker khi bấm ra ngoài
 */
const handleClickOutside = (e) => {
    if (showEmojiPicker.value) {
        const picker = document.querySelector('.emoji-picker-container');
        const triggerBtn = document.getElementById('faceLaugh');
        if (picker && !picker.contains(e.target) && triggerBtn && !triggerBtn.contains(e.target)) {
            showEmojiPicker.value = false;
        }
    }
    if (showMoreMenu.value) {
        const moreMenu = document.querySelector('.more-actions-wrapper');
        if (moreMenu && !moreMenu.contains(e.target)) {
            showMoreMenu.value = false;
        }
    }
};

/**
 * Lắng nghe phím Escape toàn cục để đóng Emoji Picker hoặc hủy Reply
 */
const handleGlobalKeydown = (e) => {
    if (e.key === 'Escape' || e.key === 'Esc') {
        if (showEmojiPicker.value) {
            showEmojiPicker.value = false;
            e.preventDefault();
            e.stopPropagation();
            textareaRef.value?.focus();
            return;
        }
        if (chatStore.replyingMessage) {
            chatStore.clearReplyingMessage();
            e.preventDefault();
        }
    }
};

onMounted(() => {
    document.addEventListener('click', handleClickOutside);
    window.addEventListener('keydown', handleGlobalKeydown);
});

onUnmounted(() => {
    document.removeEventListener('click', handleClickOutside);
    window.removeEventListener('keydown', handleGlobalKeydown);
});

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 2: TRẢ LỜI TIN NHẮN (REPLY) & CHUYỂN ĐỔI PHÒNG CHAT (DRAFTS)
// █████████████████████████████████████████████████████████████████████████████

/**
 * Kiểm tra xem tin nhắn đang được phản hồi có phải của chính mình hay không
 */
const isReplyingToMe = computed(() => {
    if (!chatStore.replyingMessage) return false;
    const currentUserId = authStore.user?.userId;
    const currentUsername = authStore.user?.username;
    const senderId = chatStore.replyingMessage.sender?.userId;
    const senderUsername = chatStore.replyingMessage.sender?.username;
    return (currentUserId && String(senderId) === String(currentUserId)) ||
           (currentUsername && senderUsername && currentUsername === senderUsername);
});

/**
 * Tự động focus vào ô textarea khi người dùng bấm Trả lời
 */
watch(
    () => chatStore.replyingMessage,
    (newVal) => {
        if (newVal) {
            nextTick(() => {
                textareaRef.value?.focus();
            });
        }
    }
);

/**
 * Theo dõi sự thay đổi phòng chat:
 * - Khi chuyển phòng -> hủy trạng thái Reply để tránh gửi nhầm repliedMessageId sang phòng khác
 * - Khi chuyển khỏi phòng A -> lưu nội dung đang gõ vào drafts của phòng A, tắt typing indicator
 * - Khi mở phòng B -> khôi phục nội dung nháp của phòng B (nếu có) hoặc để trống
 */
watch(
    () => chatStore.activeRoomId,
    (newRoomId, oldRoomId) => {
        // Hủy trạng thái reply và đóng emoji picker khi chuyển phòng
        chatStore.clearReplyingMessage();
        showEmojiPicker.value = false;

        // 1. Tắt trạng thái typing của phòng cũ nếu đang gõ dở
        if (isCurrentlyTyping) {
            clearTimeout(typingTimer);
            isCurrentlyTyping = false;
            chatStore.sendTypingStatus(false);
        }

        // 2. Lưu lại nội dung chưa gửi của phòng cũ
        if (oldRoomId) {
            drafts.value[String(oldRoomId)] = text.value;
        }

        // 3. Khôi phục lại nội dung nháp riêng của phòng mới
        if (newRoomId) {
            text.value = drafts.value[String(newRoomId)] || '';
        } else {
            text.value = '';
        }
    }
);

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 3: CHỌN & QUẢN LÝ ẢNH / VIDEO / TỆP ĐÍNH KÈM TRƯỚC KHI GỬI
// █████████████████████████████████████████████████████████████████████████████

const MAX_FILE_SIZE = 100 * 1024 * 1024; // 100 MB giới hạn dung lượng

//xử lý hiện hôp thoại khi click
const openImagePicker = () => {
    imageInputRef.value?.click();
};

const openFilePicker = () => {
    fileInputRef.value?.click();
};

// 2. KHI CHỌN ẢNH HOẶC VIDEO: Đưa vào mảng chờ (hỗ trợ chọn dồn)
const handleImageSelected = (event) => {
    const files = Array.from(event.target.files);
    if (files.length === 0) return;

    for (const file of files) {
        if (file.size > MAX_FILE_SIZE) {
            alert(`File "${file.name}" vượt quá dung lượng cho phép (tối đa 100MB). Vui lòng chọn file nhỏ hơn!`);
            continue;
        }
        const isVid = file.type?.startsWith('video/') || /\.(mp4|mov|webm|avi|mkv)$/i.test(file.name);
        selectedFiles.value.push({
            file,
            type: isVid ? 'VIDEO' : 'IMAGE',
            previewUrl: URL.createObjectURL(file), // Tạo link tạm để hiện thumbnail / preview
            name: file.name
        });
    }
    event.target.value = '';
    nextTick(() => {
        textareaRef.value?.focus();
    });
};

// 3. KHI CHỌN FILE: Đưa vào mảng chờ
const handleFileSelected = (event) => {
    const files = Array.from(event.target.files);
    if (files.length === 0) return;

    for (const file of files) {
        if (file.size > MAX_FILE_SIZE) {
            alert(`File "${file.name}" vượt quá dung lượng cho phép (tối đa 100MB). Vui lòng chọn file nhỏ hơn!`);
            continue;
        }
        selectedFiles.value.push({
            file,
            type: 'FILE',
            name: file.name
        });
    }
    event.target.value = '';
    nextTick(() => {
        textareaRef.value?.focus();
    });
};

// 4. XÓA 1 FILE TRONG DANH SÁCH CHỜ (Bấm nút X ở tag)
const removeSelectedFile = (index) => {
    const item = selectedFiles.value[index];
    if (item && item.previewUrl) {
        URL.revokeObjectURL(item.previewUrl);
    }
    selectedFiles.value.splice(index, 1);
};

// =========================================================================
// PHẦN 3.5: TÍNH NĂNG NHẮC TÊN THÀNH VIÊN (@MENTION & @ALL)
// =========================================================================
const showMentionDropdown = ref(false);
const mentionQuery = ref('');
const mentionStartIndex = ref(-1);
const selectedMentionIndex = ref(0);
const mentionedUserIds = ref([]);
const isMentionAll = ref(false);

const isGroupRoom = computed(() => {
    return chatStore.activeRoom?.roomType === 'GROUP';
});

const activeMembers = computed(() => {
    const rId = chatStore.activeRoomId;
    if (!rId || !isGroupRoom.value) return [];
    const members = chatStore.roomMembersByRoom[String(rId)] || [];
    const myId = authStore.user?.userId;
    return members.filter((m) => {
        const st = m.status || m.roomMemberStatus || 'ACTIVE';
        return st === 'ACTIVE' && (!myId || String(m.userId) !== String(myId));
    });
});

const mentionCandidates = computed(() => {
    if (!isGroupRoom.value) return [];
    const q = mentionQuery.value.trim().toLowerCase();
    const list = [];

    // Tùy chọn @all (nhắc cả nhóm)
    if (!q || 'all'.includes(q) || 'tat ca'.includes(q) || 'tất cả'.includes(q)) {
        list.push({ isAll: true, username: 'all' });
    }

    for (const m of activeMembers.value) {
        const u = (m.username || '').toLowerCase();
        const f = (m.fullName || '').toLowerCase();
        if (!q || u.includes(q) || f.includes(q)) {
            list.push(m);
        }
    }
    return list;
});

const checkMentionTrigger = () => {
    if (!isGroupRoom.value || !textareaRef.value) {
        showMentionDropdown.value = false;
        return;
    }
    const cursorPos = textareaRef.value.selectionStart || 0;
    const textBefore = text.value.slice(0, cursorPos);
    const atIdx = textBefore.lastIndexOf('@');

    if (atIdx !== -1) {
        const isStartOrSpace = atIdx === 0 || /\s/.test(textBefore[atIdx - 1]);
        const query = textBefore.slice(atIdx + 1);
        if (isStartOrSpace && !/\s/.test(query)) {
            mentionQuery.value = query;
            mentionStartIndex.value = atIdx;
            showMentionDropdown.value = true;
            selectedMentionIndex.value = 0;
            return;
        }
    }
    showMentionDropdown.value = false;
};

const applyMention = (item) => {
    if (!item) return;
    const cursorPos = textareaRef.value?.selectionStart || (mentionStartIndex.value + 1 + mentionQuery.value.length);
    const before = text.value.slice(0, mentionStartIndex.value);
    const after = text.value.slice(cursorPos);
    // Chèn ký tự zero-width (\u200B) ngay sau @ để phân biệt tag được chọn thật sự từ danh sách với gõ tay
    const insertText = item.isAll ? '@\u200Ball ' : `@\u200B${item.username} `;
    text.value = before + insertText + after;

    if (item.isAll) {
        isMentionAll.value = true;
    } else if (item.userId) {
        if (!mentionedUserIds.value.includes(item.userId)) {
            mentionedUserIds.value.push(item.userId);
        }
    }

    showMentionDropdown.value = false;
    nextTick(() => {
        if (textareaRef.value) {
            textareaRef.value.focus();
            const newCursor = before.length + insertText.length;
            textareaRef.value.setSelectionRange(newCursor, newCursor);
        }
    });
};

const handleKeydown = (e) => {
    if (showMentionDropdown.value && mentionCandidates.value.length > 0) {
        if (e.key === 'ArrowDown') {
            e.preventDefault();
            selectedMentionIndex.value = (selectedMentionIndex.value + 1) % mentionCandidates.value.length;
            return;
        }
        if (e.key === 'ArrowUp') {
            e.preventDefault();
            selectedMentionIndex.value = (selectedMentionIndex.value - 1 + mentionCandidates.value.length) % mentionCandidates.value.length;
            return;
        }
        if (e.key === 'Enter' || e.key === 'Tab') {
            e.preventDefault();
            applyMention(mentionCandidates.value[selectedMentionIndex.value]);
            return;
        }
        if (e.key === 'Escape') {
            e.preventDefault();
            showMentionDropdown.value = false;
            return;
        }
    }

    if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault();
        handleSend();
        return;
    }

    if (e.key === 'Escape') {
        handleEsc();
        return;
    }
};

// █████████████████████████████████████████████████████████████████████████████
// PHẦN 4: SOẠN THẢO (TYPING INDICATOR) & GỬI TIN NHẮN
// █████████████████████████████████████████████████████████████████████████████

/**
 * Xử lý sự kiện khi người dùng gõ phím trong ô nhập tin nhắn
 */
const handleInput = () => {
    checkMentionTrigger();

    // Lưu lại nháp ngay lập tức cho phòng hiện tại
    if (chatStore.activeRoomId) {
        drafts.value[String(chatStore.activeRoomId)] = text.value;
    }

    if (text.value.trim().length > 0) {
        // Nếu trước đó chưa ở trạng thái gõ -> gửi tín hiệu bắt đầu gõ
        if (!isCurrentlyTyping) {
            isCurrentlyTyping = true;
            chatStore.sendTypingStatus(true);
        }

        // Gia hạn thêm 2.5s mỗi khi có phím mới được gõ
        clearTimeout(typingTimer);
        typingTimer = setTimeout(() => {
            isCurrentlyTyping = false;
            chatStore.sendTypingStatus(false);
        }, 2500);
    } else {
        // Nếu xóa sạch nội dung trong ô -> gửi tín hiệu dừng gõ ngay
        if (isCurrentlyTyping) {
            isCurrentlyTyping = false;
            clearTimeout(typingTimer);
            chatStore.sendTypingStatus(false);
        }
    }
};

/**
 * Xử lý gửi tin nhắn (bấm Enter hoặc click icon Gửi)
 */
const handleSend = async () => {
    const content = text.value.trim();
    const hasFiles = selectedFiles.value.length > 0;

    if (!content && !hasFiles) return;

    const roomId = chatStore.activeRoomId;
    const repliedMessageId = chatStore.replyingMessage?.messageId || null;

    if (!roomId) return;

    // Reset trạng thái ô nhập & file
    text.value = '';
    const filesToSend = [...selectedFiles.value];
    selectedFiles.value = [];

    if (chatStore.activeRoomId) {
        delete drafts.value[String(chatStore.activeRoomId)];
    }

    clearTimeout(typingTimer);
    if (isCurrentlyTyping) {
        isCurrentlyTyping = false;
        chatStore.sendTypingStatus(false);
    }

    emit('messageSent');
    showEmojiPicker.value = false;

    // Lọc lại các user được tag còn nằm trong nội dung thực tế (có dấu \u200B đánh dấu đã chọn từ popup)
    const finalMentionAll = content.includes('@\u200Ball');
    const finalMentionedUserIds = mentionedUserIds.value.filter((id) => {
        const u = activeMembers.value.find((m) => String(m.userId) === String(id));
        return u && content.includes(`@\u200B${u.username}`);
    });

    // Gửi text trước nếu có (truyền rõ ràng repliedMessageId, danh sách mention)
    if (content) {
        const wordCount = content.split(/\s+/).length;
        if (wordCount > LONG_MESSAGE_WORD_LIMIT) {
            const now = new Date();
            const dd = String(now.getDate()).padStart(2, '0');
            const mm = String(now.getMonth() + 1).padStart(2, '0');
            const yyyy = now.getFullYear();
            const hh = String(now.getHours()).padStart(2, '0');
            const min = String(now.getMinutes()).padStart(2, '0');
            const fileName = `tin-nhan-${dd}-${mm}-${yyyy}_${hh}h${min}.md`;
            const longTextFile = new File([content], fileName, {
                type: 'text/markdown;charset=utf-8',
            });
            await chatStore.sendFileMessage(roomId, longTextFile, repliedMessageId);
        } else {
            await chatStore.sendChatMessage(content, repliedMessageId, {
                mentionedUserIds: finalMentionedUserIds,
                mentionAll: finalMentionAll,
            });
        }
    }

    // Reset state mention
    mentionedUserIds.value = [];
    isMentionAll.value = false;
    showMentionDropdown.value = false;

    // Gửi lần lượt các file/ảnh/video trong hàng đợi
    for (const item of filesToSend) {
        try {
            if (item.type === 'IMAGE' || item.type === 'VIDEO') {
                await chatStore.sendImageMessage(roomId, item.file, repliedMessageId);
            } else {
                await chatStore.sendFileMessage(roomId, item.file, repliedMessageId);
            }
        } catch (err) {
            console.error('Gửi file thất bại:', item.name, err);
        }
    }

    // Đảm bảo dọn sạch trạng thái reply sau khi gửi
    chatStore.clearReplyingMessage();
};


const handleEsc = () => {
    if (showEmojiPicker.value) {
        showEmojiPicker.value = false;
        return;
    }
    chatStore.clearReplyingMessage();
};

</script>
<template>
  <div class="chatInput-wrapper">
    <!-- Popup Bảng chọn Emoji nổi phía trên ô nhập liệu -->
    <transition name="popover-fade">
      <div v-if="showEmojiPicker" class="emoji-picker-container" @click.stop>
        <EmojiPicker
          :native="true"
          :hide-group-names="false"
          :display-recent="true"
          @select="onSelectEmoji"
        />
      </div>
    </transition>

    <!-- Popup gợi ý nhắc tên (@mention / @all) nổi lên phía trên, không làm dãn nền thanh input -->
    <div v-if="showMentionDropdown && mentionCandidates.length > 0" class="mention-dropdown">
      <div class="mention-dropdown-header">
        <span class="mention-dropdown-title">Gợi ý thành viên</span>
        <span class="mention-hint">Nhấn ↑↓ để chọn, Enter để chèn</span>
      </div>
      <div class="mention-list">
        <div
          v-for="(item, idx) in mentionCandidates"
          :key="item.isAll ? 'all' : item.userId"
          class="mention-item"
          :class="{ 'is-selected': selectedMentionIndex === idx }"
          @mouseenter="selectedMentionIndex = idx"
          @mousedown.prevent="applyMention(item)"
        >
          <!-- Nếu là @all -->
          <template v-if="item.isAll">
            <div class="mention-avatar-all">
              <font-awesome-icon icon="users" />
            </div>
            <div class="mention-info">
              <div class="mention-name">
                <strong>@all</strong>
                <span class="mention-subname">Tất cả mọi người</span>
              </div>
              <div class="mention-role-pill">Nhắc cả nhóm</div>
            </div>
          </template>

          <!-- Nếu là thành viên cụ thể -->
          <template v-else>
            <UserAvatar
              :name="item.username || 'Thành viên'"
              :src="resolveFileUrl(item.avatarUrl)"
              :size="28"
            />
            <div class="mention-info">
              <div class="mention-name">
                <strong>@{{ item.username }}</strong>
                <span v-if="item.fullName" class="mention-subname">{{ item.fullName }}</span>
              </div>
              <div v-if="item.roomMemberRole === 'ADMIN'" class="mention-admin-pill">Admin</div>
            </div>
          </template>
        </div>
      </div>
    </div>

    <div class="chatInput">
      <!-- Banner thông báo thành viên chưa được duyệt -->
      <div v-if="chatStore.iAmPendingInActiveRoom" class="pending-member-banner">
        <font-awesome-icon icon="clock" class="pending-banner-icon" />
        <span>Bạn chưa được duyệt vào nhóm này. Vui lòng chờ quản trị viên phê duyệt.</span>
      </div>

      <!-- Thanh xem trước phản hồi tin nhắn (Reply Banner) -->
      <div v-if="chatStore.replyingMessage" class="reply-banner">
        <div class="reply-banner-left">
          <font-awesome-icon icon="reply" class="reply-banner-icon" />
          <div class="reply-banner-info">
            <div class="reply-banner-title">
              {{ isReplyingToMe ? 'Đang trả lời chính bạn' : `Đang trả lời @${chatStore.replyingMessage.sender?.username || 'Thành viên'}` }}
            </div>
            <div class="reply-banner-snippet">
              {{ getReplySnippet(chatStore.replyingMessage) }}
            </div>
          </div>
        </div>
        <button
          type="button"
          class="reply-banner-close-btn"
          title="Hủy trả lời (Esc)"
          @click="chatStore.clearReplyingMessage"
        >
          <font-awesome-icon icon="x" />
        </button>
      </div>

      <!-- VÙNG HIỂN THỊ CÁC TAG THUMBNAIL ĐANG CHỜ GỬI -->
      <div v-if="selectedFiles.length > 0" class="pending-files-bar">
        <div v-for="(item, index) in selectedFiles" :key="index" class="pending-file-tag">
          <div v-if="item.type === 'IMAGE'" class="pending-tag-thumb">
            <img :src="item.previewUrl" alt="preview" />
          </div>
          <div v-else-if="item.type === 'VIDEO'" class="pending-tag-thumb pending-tag-video">
            <video :src="item.previewUrl" muted></video>
            <font-awesome-icon icon="video" class="pending-video-badge" />
          </div>
          <div v-else class="pending-tag-file-icon">
            <font-awesome-icon icon="file-lines" />
          </div>
          <span class="pending-tag-name" :title="item.name">{{ item.name }}</span>

          <button type="button" class="pending-tag-remove" @click="removeSelectedFile(index)" title="Xóa">
            <font-awesome-icon icon="x" />
          </button>
        </div>
      </div>

      <!-- 1. Trạng thái: Người dùng hiện tại đã chặn người này -->
      <div v-if="isBlockedByMe" class="blocked-bar blocked-by-me">
        <font-awesome-icon icon="ban" class="blocked-icon" />
        <span class="blocked-text">Bạn đã chặn người dùng này. Bỏ chặn để tiếp tục trò chuyện.</span>
        <button
          type="button"
          class="btn-unblock-action"
          :disabled="isUnblocking"
          @click="handleUnblock"
        >
          <font-awesome-icon v-if="isUnblocking" icon="spinner" spin />
          <font-awesome-icon v-else icon="unlock" />
          <span>{{ isUnblocking ? 'Đang mở khóa...' : 'Bỏ chặn' }}</span>
        </button>
      </div>

      <!-- 2. Trạng thái: Người dùng hiện tại bị người kia chặn -->
      <div v-else-if="isBlockedByOther" class="blocked-bar blocked-by-other">
        <font-awesome-icon icon="circle-exclamation" class="blocked-icon" />
        <span class="blocked-text">Rất tiếc, bạn hiện không thể gửi tin nhắn cho người dùng này.</span>
      </div>

      <!-- 3. Trạng thái bình thường: Cho phép nhập tin nhắn -->
      <div v-else class="input_area">
        <!-- [RESPONSIVE] Nút dấu + nằm bên trong khung input (trái nhất), gom File, Lịch hẹn, Bình chọn -->
        <div class="more-actions-wrapper">
          <font-awesome-icon
            class="icon_input"
            :class="{ active: showMoreMenu }"
            icon="plus"
            title="Thêm tiện ích"
            @click.stop="showMoreMenu = !showMoreMenu"
          />

          <div v-if="showMoreMenu" class="more-actions-popover" @click.stop>
            <button
              type="button"
              class="more-action-item"
              @click="showMoreMenu = false; openFilePicker()"
            >
              <font-awesome-icon icon="paperclip" class="more-action-icon" />
              <span>Gửi file đính kèm</span>
            </button>
            <button
              type="button"
              class="more-action-item"
              @click="showMoreMenu = false; emit('openCreateReminder')"
            >
              <font-awesome-icon icon="calendar-plus" class="more-action-icon" />
              <span>Tạo lời nhắc</span>
            </button>
            <button
              v-if="chatStore.activeRoom?.roomType === 'GROUP'"
              type="button"
              class="more-action-item"
              @click="showMoreMenu = false; emit('openCreatePoll')"
            >
              <font-awesome-icon icon="chart-simple" class="more-action-icon" />
              <span>Tạo bình chọn</span>
            </button>
          </div>
        </div>

        <font-awesome-icon
            class="icon_input"
            id="image"
            :icon="['fas', 'image']"
            @click="openImagePicker"
        />

        <font-awesome-icon
            class="icon_input"
            :class="{ active: showEmojiPicker }"
            id="faceLaugh"
            icon="face-laugh-squint"
            title="Chọn biểu cảm"
            @click.stop="toggleEmojiPicker"
        />

        <textarea
            ref="textareaRef"
            v-model="text"
            placeholder="Nhập tin nhắn..."
            spellcheck="false"
            rows="1"
            @input="handleInput"
            @keydown="handleKeydown"
        ></textarea>
        <font-awesome-icon
            id="paperPlane"
            icon="paper-plane"
            style="cursor: pointer;"
            @click="handleSend"
        />
      </div>
    </div>

    <input
        id="hiddenImageInput"
        ref="imageInputRef"
        type="file"
        accept="image/*,video/*"
        multiple
        style="display: none;"
        @change="handleImageSelected"
    />
    <input
        id="hiddenFileInput"
        ref="fileInputRef"
        type="file"
        multiple
        style="display: none;"
        @change="handleFileSelected"
    />
  </div>
</template>

<style scoped>
.chatInput-wrapper {
  position: relative;
  width: 100%;
}

/* ── Banner thành viên chưa được duyệt ── */
.pending-member-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 20px;
  background: linear-gradient(135deg, #fef3c7 0%, #fde68a 100%);
  border-top: 1px solid #fbbf24;
  color: #92400e;
  font-size: 13.5px;
  font-weight: 600;
  font-family: 'Quicksand', sans-serif;
}

.pending-banner-icon {
  font-size: 15px;
  color: #d97706;
  flex-shrink: 0;
}

.emoji-picker-container {
  position: absolute;
  bottom: calc(100% + 10px);
  left: 20px;
  z-index: 1000;
  border-radius: 1rem;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  box-shadow: 0 16px 40px -8px rgba(15, 37, 71, 0.22);
  overflow: hidden;
}

/* Đẩy cụm Skin tone cách mép phải thoáng hơn */
:deep(.v3-emoji-picker .v3-footer .v3-tone) {
  display: inline-flex !important;
  align-items: center !important;
  gap: 6px;
  margin-right: 0px !important;
  white-space: nowrap;
}

/* Giữ chữ "Skin tone" không bị rớt dòng */
:deep(.v3-emoji-picker .v3-footer .v3-tone .v3-text) {
  white-space: nowrap;
}

/* Làm tròn nút / icon tone ở footer */
:deep(.v3-emoji-picker .v3-footer .v3-tone .v3-icon),
:deep(.v3-emoji-picker .v3-footer .v3-tone .v3-icon span) {
  width: 20px !important;
  height: 20px !important;
  min-width: 20px;
  padding: 0;
  border-radius: 50% !important;
  display: inline-flex !important;
  align-items: center !important;
  justify-content: center !important;
}

/* Danh sách các ô skin tone tròn khi xổ ra */
:deep(.v3-skin-tones) {
  display: flex !important;
  align-items: center !important;
  justify-content: flex-end !important;
  gap: 6px;
  margin-right: 12px;
}

:deep(.v3-skin-tones .v3-skin-tone),
:deep(.v3-skin-tones .v3-skin-tone span) {
  width: 20px !important;
  height: 20px !important;
  border-radius: 50% !important;
  margin: 0 !important;
  border: 1.5px solid #ffffff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.25);
  transition: transform 0.15s ease;
}

:deep(.v3-skin-tones .v3-skin-tone:hover) {
  transform: scale(1.2);
}
.popover-fade-enter-active,
.popover-fade-leave-active {
  transition: opacity 0.18s ease, transform 0.18s cubic-bezier(0.16, 1, 0.3, 1);
}

.popover-fade-enter-from,
.popover-fade-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.96);
}

.chatInput {
  font-family: 'Quicksand', sans-serif;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
  width: 100%;
  box-sizing: border-box;
  padding: 10px 20px 10px 20px;
  background-color: var(--chat-input-bar-bg, transparent);
  border-top: 1px solid var(--chat-input-bar-border, rgba(0, 0, 0, 0.06));
  gap: 8px;
  backdrop-filter: blur(8px);
  transition: background-color 0.25s ease, border-color 0.25s ease;
}

.reply-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background-color: #f1f5f9;
  border-left: 3.5px solid #4b7bec;
  border-radius: 8px;
  padding: 6px 12px;
  font-size: 13px;
  animation: slideDown 0.18s ease-out;
}

.reply-banner-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.reply-banner-icon {
  color: #4b7bec;
  font-size: 13px;
  flex-shrink: 0;
}

.reply-banner-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
  line-height: 1.3;
}

.reply-banner-title {
  font-weight: 700;
  color: #334155;
  font-size: 12px;
}

.reply-banner-snippet {
  color: #64748b;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.reply-banner-close-btn {
  background: transparent;
  border: none;
  cursor: pointer;
  color: #94a3b8;
  font-size: 13px;
  padding: 4px 6px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s ease;
  flex-shrink: 0;
  margin-left: 8px;
}

.reply-banner-close-btn:hover {
  color: #e02424;
  background-color: #fee2e2;
}

@keyframes slideDown {
  from {
    opacity: 0;
    transform: translateY(-6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.input_area {
  display: flex;
  align-items: center;
  background-color: #f8f9fd;
  padding: 5px 12px;
  width: 100%;
  border-radius: 1.5rem;
  border: 1px solid #e6eaf2;
  gap: 6px;
  color: #94a3b8;
  box-sizing: border-box;
  transition: all 0.2s ease;
}

/* Thanh hiển thị trạng thái bị chặn / chặn người khác */
.blocked-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  width: 100%;
  padding: 12px 18px;
  border-radius: 1.25rem;
  font-size: 13.5px;
  font-weight: 500;
  box-sizing: border-box;
  animation: slideDown 0.18s ease-out;
}

.blocked-by-me {
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  color: #475569;
}

.blocked-by-other {
  background-color: #fef2f2;
  border: 1px solid #fee2e2;
  color: #ef4444;
}

.blocked-icon {
  font-size: 15px;
  flex-shrink: 0;
}

.blocked-text {
  flex: 1;
  text-align: center;
  line-height: 1.4;
}

.btn-unblock-action {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  border-radius: 9999px;
  border: none;
  background-color: #2563eb;
  color: #ffffff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s ease;
  flex-shrink: 0;
}

.btn-unblock-action:hover:not(:disabled) {
  background-color: #1d4ed8;
  transform: translateY(-1px);
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.25);
}

.btn-unblock-action:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.input_area:focus-within {
  border-color: #4b7bec;
  background-color: #ffffff;
  box-shadow: 0 0 0 3px rgba(75, 123, 236, 0.1);
}

.input_area textarea {
  flex: 1;
  resize: none;
  border: none;
  background-color: transparent;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #1e293b;
  line-height: 1.4;
  max-height: 100px;
  overflow-y: auto;
  padding: 4px 6px;
  outline: none;
}

.input_area textarea::placeholder {
  color: #94a3b8;
  font-size: 14px;
}

.icon_input {
  font-size: 15px;
  color: #94a3b8;
  padding: 6px;
  cursor: pointer;
  border-radius: 50%;
  transition: all 0.15s ease;
  flex-shrink: 0;
}

.icon_input:hover,
.icon_input.active {
  color: #4b7bec;
  background-color: #e6edfd;
}

#paperPlane {
  font-size: 15px;
  color: #94a3b8;
  padding: 6px;
  cursor: pointer;
  border-radius: 50%;
  transition: all 0.15s ease;
  flex-shrink: 0;
}

#paperPlane:hover {
  background-color: #e6edfd;
  color: #4b7bec;
}

.input_area textarea:focus + #paperPlane,
.input_area textarea:not(:placeholder-shown) + #paperPlane {
  color: #4b7bec;
}

.pending-files-bar {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 4px 2px;
  max-height: 90px;
  scrollbar-width: thin;
}

.pending-file-tag {
  display: flex;
  align-items: center;
  gap: 6px;
  background: #f1f5f9;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 4px 8px;
  position: relative;
  flex-shrink: 0;
  max-width: 180px;
}

.pending-tag-thumb {
  width: 36px;
  height: 36px;
  border-radius: 4px;
  overflow: hidden;
  background: #e2e8f0;
  flex-shrink: 0;
}

.pending-tag-thumb img,
.pending-tag-thumb video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.pending-tag-video {
  position: relative;
}

.pending-video-badge {
  position: absolute;
  bottom: 2px;
  right: 2px;
  font-size: 10px;
  color: #ffffff;
  background: rgba(0, 0, 0, 0.6);
  border-radius: 2px;
  padding: 1px 2px;
}

.pending-tag-file-icon {
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #2563eb;
  background: #e0e7ff;
  border-radius: 4px;
  font-size: 14px;
  flex-shrink: 0;
}

.pending-tag-name {
  font-size: 12px;
  color: #334155;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100px;
}

.pending-tag-remove {
  background: rgba(0, 0, 0, 0.1);
  border: none;
  border-radius: 50%;
  width: 18px;
  height: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 10px;
  color: #475569;
  transition: all 0.15s;
  flex-shrink: 0;
}

.pending-tag-remove:hover {
  background: #ef4444;
  color: white;
}

/* =========================================================================
   POPUP GỢI Ý NHẮC TÊN (@MENTION / @ALL)
   ========================================================================= */
.chatInput-wrapper {
  position: relative;
  width: 100%;
}

.mention-dropdown {
  position: absolute;
  bottom: calc(100% + 8px);
  left: 20px;
  right: 20px;
  z-index: 100;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.16), 0 2px 8px rgba(0, 0, 0, 0.04);
  overflow: hidden;
  max-height: 230px;
  display: flex;
  flex-direction: column;
  animation: slideUpFade 0.15s ease-out;
}

@keyframes slideUpFade {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.mention-dropdown-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px 6px;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
  font-size: 11px;
}

.mention-dropdown-title {
  font-weight: 700;
  color: #475569;
}

.mention-hint {
  color: #94a3b8;
  font-size: 10.5px;
}

.mention-list {
  overflow-y: auto;
  max-height: 190px;
  padding: 4px;
}

.mention-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.12s ease;
}

.mention-item:hover,
.mention-item.is-selected {
  background: #eff6ff;
}

.mention-avatar-all {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #dbeafe;
  color: #2563eb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  flex-shrink: 0;
}

.mention-info {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.mention-name {
  display: flex;
  align-items: baseline;
  gap: 6px;
  font-size: 13px;
  color: #1e293b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mention-subname {
  font-size: 11.5px;
  color: #64748b;
  font-weight: 500;
}

.mention-role-pill {
  font-size: 10.5px;
  font-weight: 600;
  color: #d97706;
  background: #fef3c7;
  padding: 2px 6px;
  border-radius: 6px;
  white-space: nowrap;
}

.mention-admin-pill {
  font-size: 10.5px;
  font-weight: 600;
  color: #2563eb;
  background: #eff6ff;
  padding: 2px 6px;
  border-radius: 6px;
  white-space: nowrap;
}

/* [RESPONSIVE] Thanh nhập liệu có nút dấu + bên ngoài (góc trái) gom Lịch hẹn & Bình chọn */
.input_row_outer {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
}

.input_row_outer .input_area {
  flex: 1;
  min-width: 0;
}

.more-actions-wrapper {
  position: relative;
  flex-shrink: 0;
}

.btn-more-actions {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  border: 1px solid #e2e8f0;
  background-color: #f8fafc;
  color: #475569;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-more-actions:hover,
.btn-more-actions.active {
  background-color: #eff6ff;
  border-color: #bfdbfe;
  color: #2563eb;
}

.btn-more-actions.active {
  transform: rotate(45deg);
}

.more-actions-popover {
  position: absolute;
  bottom: calc(100% + 10px);
  left: 0;
  min-width: 210px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.14);
  padding: 6px;
  z-index: 60;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.more-action-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 9px 12px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: #1e293b;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.more-action-item:hover {
  background-color: #f1f5f9;
  color: #2563eb;
}

.more-action-icon {
  width: 16px;
  color: #2563eb;
}

/* [RESPONSIVE] Đảm bảo hover các icon trong khung input là hình tròn đều (không bị elip) */
.input_area .icon_input,
.input_area #paperPlane {
  width: 34px;
  height: 34px;
  padding: 8px;
  box-sizing: border-box;
  border-radius: 50%;
  flex-shrink: 0;
}

/* [RESPONSIVE] Fix khung input trên Mobile không bị xổ thanh cuộn dọc & gọn gàng */
@media (max-width: 767px) {
  .chatInput {
    padding: 5px 10px 5px 10px !important;
  }

  .input_row_outer {
    gap: 6px;
  }

  .btn-more-actions {
    width: 34px;
    height: 34px;
    font-size: 14px;
  }

  .input_area {
    padding: 6px 10px !important;
    gap: 6px !important;
  }

  .input_area textarea {
    overflow-y: hidden !important;
    scrollbar-width: none;
    min-height: 22px;
    line-height: 1.4;
    padding: 4px 2px !important;
    font-size: 14px !important;
  }

  .input_area textarea::-webkit-scrollbar {
    display: none;
  }
}

.long-message-banner {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border-radius: 8px;
  background-color: #eff6ff;
  border-left: 3.5px solid #2563eb;
  color: #1e3a8a;
  font-size: 12.5px;
  font-weight: 500;
}

.long-msg-icon {
  color: #2563eb;
  flex-shrink: 0;
}
</style>
