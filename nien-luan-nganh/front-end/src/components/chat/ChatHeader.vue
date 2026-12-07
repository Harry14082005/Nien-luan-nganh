<script setup>
import { computed } from 'vue'
import UserAvatar from '@/components/common/UserAvatar.vue'
import { resolveFileUrl } from '@/api/storage.api'

const props = defineProps({
    RoomName:{
        type:String,
        default:'Tên nhóm'
    },
    avatarUrl: {
        type: String,
        default: ''
    },
    StatusRoom:{
        type:String,
        default:'6 thành viên - 3 đang hoạt động'
    },
    isOnline: {
        type: Boolean,
        default: false
    },
    isSearching: {
        type: Boolean,
        default: false
    },
    isInfoOpen: {
        type: Boolean,
        default: false
    },
    // [RESPONSIVE] Hiển thị nút quay lại danh sách phòng trên Mobile
    showBack: {
        type: Boolean,
        default: false
    }
})

const emit = defineEmits(['toggleSearch', 'toggleInfo', 'back'])

const isUserOnline = computed(() => {
    return Boolean(props.isOnline || props.StatusRoom === 'Đang hoạt động')
})

const getInitials = (name) => {
    if (!name) return 'CS';
    const words = name.trim().split(/\s+/).filter(Boolean);
    if (!words.length) return 'CS';
    if (words.length === 1) return words[0].slice(0, 2).toUpperCase();
    return (words[0][0] + words[words.length - 1][0]).toUpperCase();
}
</script>
<template>
<div class="chatheader">
    <div class="left-header">
    <button
        v-if="showBack"
        type="button"
        class="mobile-back-btn"
        title="Quay lại danh sách phòng"
        @click="emit('back')"
    >
        <font-awesome-icon icon="chevron-left" />
    </button>
    <div class="header-avatar-box">
        <UserAvatar
            :name="RoomName"
            :src="resolveFileUrl(avatarUrl)"
            :size="40"
        />
    </div>
    <div class="info-group">
        <div class="RoomName">{{ RoomName }}</div>
        <div class="status-wrap">
            <span class="StatusRoom" :class="{ 'is-online-text': isUserOnline }">{{ StatusRoom }}</span>
            <span v-if="isUserOnline" class="online-dot" title="Đang trực tuyến"></span>
        </div>
    </div>
    </div>
    <div class="right-header">
        <div 
            class="header-icon-btn" 
            :class="{ 'is-active': isSearching }"
            title="Tìm kiếm tin nhắn trong đoạn chat (Ctrl+F)"
            @click="emit('toggleSearch')"
        >
            <font-awesome-icon icon="magnifying-glass" />
        </div>
        <div 
            class="header-icon-btn" 
            :class="{ 'is-active': isInfoOpen }"
            title="Thông tin hội thoại"
            @click="emit('toggleInfo')"
        >
            <font-awesome-icon icon="list" />
        </div>
    </div>
</div>

</template>
<style scoped>
.header-avatar-box {
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
}
.chatheader{
    display: flex;
    flex-shrink: 0;
    background-color: var(--chat-header-bg, #ffffff);
    width: 100%;
    height: 70px;
    min-height: 70px;
    border-bottom: 1px solid var(--chat-header-border, #e6eaf2);
    padding: 0 24px;
    box-sizing: border-box;
    align-items: center;
    justify-content: space-between;
    backdrop-filter: blur(12px);
    transition: background-color 0.25s ease, border-color 0.25s ease;
}
.left-header{
    display: flex;
    align-items: center;
}
.right-header{
    display: flex;
    align-items: center;
    gap: 8px;
    margin-right: 4px;
}
.header-icon-btn {
    width: 36px;
    height: 36px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 50%;
    cursor: pointer;
    color: var(--chat-header-icon-color, #475569);
    background-color: var(--chat-header-icon-bg, rgba(0, 0, 0, 0.05));
    border: 1px solid var(--chat-header-icon-border, rgba(0, 0, 0, 0.06));
    font-size: 15px;
    transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
    box-sizing: border-box;
}
.header-icon-btn:hover {
    color: var(--chat-theme-accent, #4b7bec) !important;
    background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
    border-color: var(--chat-theme-accent, #4b7bec) !important;
    transform: translateY(-1px);
    box-shadow: 0 2px 8px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.2));
}
.header-icon-btn.is-active {
    color: #ffffff !important;
    background-color: var(--chat-theme-accent, #4b7bec) !important;
    border-color: var(--chat-theme-accent, #4b7bec) !important;
    box-shadow: 0 2px 10px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.35));
}
.info-group{
    display: flex;
    flex-direction: column;
    font-family:"Quicksand", sans-serif; 
    margin-left: 12px;
    justify-content: center; 
}
.RoomName{
    display: flex;
    font-family:"Quicksand", sans-serif; 
    font-size: 17px;
    font-weight: 600;
    color: var(--chat-header-text, rgb(34, 52, 81));
    transition: color 0.25s ease;
}
.status-wrap{
    display: flex;
    align-items: center;
    gap: 6px;
}
.StatusRoom{
    font-size:14px;
    font-weight: 500;
    color: var(--chat-header-subtext, #475569);
    transition: color 0.25s ease;
}
.StatusRoom.is-online-text{
    color: #16a34a;
    font-weight: 600;
}
.online-dot {
    width: 10px;
    height: 10px;
    border-radius: 50%;
    background-color: #22c55e;
    flex-shrink: 0;
    box-shadow: 0 0 0 2px rgba(34, 197, 94, 0.25);
}

/* [RESPONSIVE] Nút quay lại đồng bộ 100% với .header-icon-btn & cộng hưởng theo Theme */
.mobile-back-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    margin-right: 8px;
    border-radius: 50%;
    color: var(--chat-header-icon-color, #475569);
    background-color: var(--chat-header-icon-bg, rgba(0, 0, 0, 0.05));
    border: 1px solid var(--chat-header-icon-border, rgba(0, 0, 0, 0.06));
    font-size: 15px;
    cursor: pointer;
    flex-shrink: 0;
    box-sizing: border-box;
    transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
}

.mobile-back-btn:hover,
.mobile-back-btn:active {
    color: var(--chat-theme-accent, #4b7bec) !important;
    background-color: var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.15)) !important;
    border-color: var(--chat-theme-accent, #4b7bec) !important;
    box-shadow: 0 2px 8px var(--chat-theme-accent-glow, rgba(75, 123, 236, 0.2));
}

@media (max-width: 767px) {
    .chatheader {
        height: 60px;
        min-height: 60px;
        padding: 0 12px;
    }

    .left-header {
        min-width: 0;
        flex: 1;
    }

    .info-group {
        min-width: 0;
        margin-left: 10px;
    }

    .RoomName {
        display: block;
        font-size: 15px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }

    .StatusRoom {
        font-size: 12px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
    }

    .right-header {
        flex-shrink: 0;
        margin-right: 0;
    }
}

</style>
