<script setup>
import { ref, computed } from 'vue'
import { useChatStore } from '@/stores/chat'
import { http } from '@/api/http'
import { resolveFileUrl } from '@/api/storage.api'
import {
  DEFAULT_THEME,
  GRADIENT_THEMES,
  PRESET_IMAGE_THEMES,
  extractThemeFromImage
} from '@/constants/chatThemes'

const props = defineProps({
  roomId: {
    type: [String, Number],
    required: true
  },
  compact: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['view-all'])

const chatStore = useChatStore()
const fileInputRef = ref(null)
const isExtracting = ref(false)

const currentTheme = computed(() => {
  return chatStore.getRoomTheme(props.roomId)
})

// Chủ đề gợi ý thứ 3 ở chế độ compact (khác chủ đề đang chọn)
const alternateTheme = computed(() => {
  const allPresets = [...GRADIENT_THEMES, ...PRESET_IMAGE_THEMES]
  return allPresets.find((t) => t.id !== currentTheme.value?.id) || DEFAULT_THEME
})

const isCustomImageActive = computed(() => {
  return currentTheme.value?.type === 'custom_image'
})

const selectTheme = (theme) => {
  chatStore.setRoomTheme(props.roomId, theme)
}

const handleTriggerUpload = () => {
  fileInputRef.value?.click()
}

const handleFileChange = async (event) => {
  const file = event.target?.files?.[0]
  if (!file) return

  // Giới hạn dung lượng tối đa 10MB
  if (file.size > 10 * 1024 * 1024) {
    alert('Vui lòng chọn hình ảnh có dung lượng dưới 10MB')
    return
  }

  isExtracting.value = true
  try {
    // 1. Upload file ảnh lên server qua FileStorageService (giống cơ chế tải file/avatar)
    const formData = new FormData()
    formData.append('file', file)
    const uploadRes = await http.post(`/rooms/${props.roomId}/theme/image`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    const uploadedUrl = uploadRes.data?.data || uploadRes.data?.result || uploadRes.data

    // 2. Đọc ảnh cục bộ để trích xuất bảng màu chủ đạo, sau đó gán URL server (không lưu base64 vào DB)
    const dataUrl = await new Promise((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = (e) => resolve(e.target.result)
      reader.onerror = reject
      reader.readAsDataURL(file)
    })

    const customTheme = await extractThemeFromImage(dataUrl, 'Hình nền tùy chỉnh')
    customTheme.preview = uploadedUrl
    customTheme.thumbnail = uploadedUrl
    customTheme.rawBackgroundImage = uploadedUrl
    customTheme.backgroundImage = resolveFileUrl(uploadedUrl)

    await chatStore.setRoomTheme(props.roomId, customTheme)
  } catch (err) {
    console.error('Lỗi khi tải ảnh nền:', err)
    alert('Không thể tải ảnh nền lên máy chủ. Vui lòng thử lại!')
  } finally {
    isExtracting.value = false
    if (event.target) event.target.value = ''
  }
}

const handleResetDefault = () => {
  chatStore.resetRoomTheme(props.roomId)
}
</script>

<template>
  <!-- CHẾ ĐỘ THU GỌN (NGOÀI INFOSIDEBAR): CHỈ HIỆN 3 Ô (ĐANG CHỌN, TẢI ẢNH LÊN, 1 CHỦ ĐỀ KHÁC) + XEM TẤT CẢ -->
  <div v-if="compact" class="theme-selector-container theme-selector-compact">
    <div class="theme-grid">
      <!-- 1. Chủ đề đang chọn -->
      <div class="theme-item-wrapper" :title="currentTheme.name || 'Mặc định'">
        <div
          class="theme-card-square is-active"
          :class="currentTheme.backgroundImage ? 'image-card' : 'gradient-card'"
          :style="
            currentTheme.backgroundImage
              ? { backgroundImage: `url(${currentTheme.backgroundImage})` }
              : { background: currentTheme.preview || currentTheme.background || '#f8fafc' }
          "
        >
          <div class="active-badge">
            <font-awesome-icon icon="check" />
          </div>
          <div v-if="!currentTheme.backgroundImage" class="mini-bubble-preview">
            <div
              class="mini-bubble send"
              :style="{ background: currentTheme.colors?.sendBubbleBg || '#2563eb' }"
            ></div>
            <div
              class="mini-bubble recv"
              :style="{ background: currentTheme.colors?.receiveBubbleBg || '#ffffff' }"
            ></div>
          </div>
        </div>
        <span class="theme-name">{{ currentTheme.name || 'Mặc định' }}</span>
      </div>

      <!-- 2. Tự thêm (Tải ảnh lên) -->
      <div class="theme-item-wrapper" @click="handleTriggerUpload">
        <div
          class="theme-card-square upload-card"
          role="button"
          tabindex="0"
          title="Tải ảnh từ thiết bị của bạn làm hình nền"
        >
          <div class="upload-icon-circle">
            <font-awesome-icon :icon="isExtracting ? 'spinner' : 'cloud-arrow-up'" :spin="isExtracting" />
          </div>
          <span class="upload-label">{{ isExtracting ? 'Đang xử lý...' : 'Tải ảnh' }}</span>
        </div>
        <span class="theme-name">Tự thêm</span>
      </div>

      <!-- 3. Một chủ đề khác -->
      <div class="theme-item-wrapper" @click="selectTheme(alternateTheme)">
        <div
          class="theme-card-square"
          :class="alternateTheme.backgroundImage ? 'image-card' : 'gradient-card'"
          :style="
            alternateTheme.backgroundImage
              ? { backgroundImage: `url(${alternateTheme.backgroundImage})` }
              : { background: alternateTheme.preview || alternateTheme.background }
          "
        >
          <div v-if="!alternateTheme.backgroundImage" class="mini-bubble-preview">
            <div
              class="mini-bubble send"
              :style="{ background: alternateTheme.colors?.sendBubbleBg || '#2563eb' }"
            ></div>
            <div
              class="mini-bubble recv"
              :style="{ background: alternateTheme.colors?.receiveBubbleBg || '#ffffff' }"
            ></div>
          </div>
        </div>
        <span class="theme-name">{{ alternateTheme.name }}</span>
      </div>
    </div>

    <input
      ref="fileInputRef"
      type="file"
      accept="image/png, image/jpeg, image/jpg, image/webp"
      style="display: none"
      @change="handleFileChange"
    />

    <button
      type="button"
      class="btn-theme-view-all"
      @click="emit('view-all')"
    >
      Xem tất cả
    </button>
  </div>

  <!-- CHẾ ĐỘ ĐẦY ĐỦ (TRONG SUB-VIEW XEM TẤT CẢ) -->
  <div v-else class="theme-selector-container">
    <!-- 1. TÙY CHỌN ẢNH NỀN TỰ TẢI LÊN -->
    <div class="theme-group">
      <div class="theme-group-header">
        <span class="group-title">Hình nền tự chọn</span>
        <button
          v-if="currentTheme.id !== 'default'"
          type="button"
          class="btn-reset-theme"
          title="Khôi phục về giao diện mặc định"
          @click="handleResetDefault"
        >
          <font-awesome-icon icon="arrow-rotate-left" />
        </button>
      </div>

      <div class="custom-image-box">
        <!-- Nút tải ảnh lên -->
        <div
          class="theme-card-square upload-card"
          role="button"
          tabindex="0"
          title="Tải ảnh từ thiết bị của bạn làm hình nền"
          @click="handleTriggerUpload"
        >
          <div class="upload-icon-circle">
            <font-awesome-icon :icon="isExtracting ? 'spinner' : 'cloud-arrow-up'" :spin="isExtracting" />
          </div>
          <span class="upload-label">{{ isExtracting ? 'Đang trích màu...' : 'Tải ảnh lên' }}</span>
        </div>

        <!-- Preview ảnh custom đang chọn (nếu có) -->
        <div
          v-if="isCustomImageActive"
          class="theme-card-square custom-preview-card is-active"
          :style="{ backgroundImage: `url(${currentTheme.backgroundImage})` }"
        >
          <div class="active-badge">
            <font-awesome-icon icon="check" />
          </div>
          <div class="card-caption">Đang dùng</div>
        </div>

        <input
          ref="fileInputRef"
          type="file"
          accept="image/png, image/jpeg, image/jpg, image/webp"
          style="display: none"
          @change="handleFileChange"
        />
      </div>
    </div>

    <!-- 2. CHỦ ĐỀ MÀU GRADIENT TUYỆT ĐẸP -->
    <div class="theme-group">
      <div class="theme-group-header">
        <span class="group-title">Phối màu Gradient</span>
      </div>

      <div class="theme-grid">
        <div
          v-for="theme in GRADIENT_THEMES"
          :key="theme.id"
          class="theme-item-wrapper"
          @click="selectTheme(theme)"
        >
          <div
            class="theme-card-square gradient-card"
            :class="{ 'is-active': currentTheme.id === theme.id }"
            :style="{ background: theme.preview || theme.background }"
          >
            <!-- Badge tick chọn -->
            <div v-if="currentTheme.id === theme.id" class="active-badge">
              <font-awesome-icon icon="check" />
            </div>

            <!-- Mini chat bubble simulation bên trong ô vuông -->
            <div class="mini-bubble-preview">
              <div
                class="mini-bubble send"
                :style="{ background: theme.colors?.sendBubbleBg || '#2563eb' }"
              ></div>
              <div
                class="mini-bubble recv"
                :style="{ background: theme.colors?.receiveBubbleBg || '#ffffff' }"
              ></div>
            </div>
          </div>
          <span class="theme-name" :title="theme.name">{{ theme.name }}</span>
        </div>
      </div>
    </div>

    <!-- 3. CHỦ ĐỀ HÌNH ẢNH NGHỆ THUẬT (APP CUNG CẤP) -->
    <div class="theme-group">
      <div class="theme-group-header">
        <span class="group-title">Chủ đề hình ảnh nghệ thuật</span>
      </div>

      <div class="theme-grid">
        <div
          v-for="theme in PRESET_IMAGE_THEMES"
          :key="theme.id"
          class="theme-item-wrapper"
          @click="selectTheme(theme)"
        >
          <div
            class="theme-card-square image-card"
            :class="{ 'is-active': currentTheme.id === theme.id }"
            :style="{ backgroundImage: `url(${theme.thumbnail || theme.backgroundImage})` }"
          >
            <div class="card-overlay"></div>
            <!-- Badge tick chọn -->
            <div v-if="currentTheme.id === theme.id" class="active-badge">
              <font-awesome-icon icon="check" />
            </div>
          </div>
          <span class="theme-name" :title="theme.name">{{ theme.name }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.theme-selector-container {
  padding: 10px 14px 16px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.theme-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.theme-group-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.group-title {
  font-size: 12px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.5px;
  color: #64748b;
}

.btn-reset-theme {
  display: flex;
  align-items: center;
  gap: 5px;
  background: transparent;
  border: none;
  font-size: 11.5px;
  font-weight: 600;
  color: #4b7bec;
  cursor: pointer;
  padding: 2px 6px;
  border-radius: 6px;
  transition: all 0.15s ease;
}

.btn-reset-theme:hover {
  background-color: #eff6ff;
  color: #2563eb;
}

/* Lưới hiển thị các ô theme hình vuông bo góc */
.theme-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.custom-image-box {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.theme-item-wrapper {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  cursor: pointer;
  min-width: 0;
  width: 100%;
}

/* Ô hình vuông bo góc tiêu chuẩn */
.theme-card-square {
  width: 100%;
  aspect-ratio: 1 / 1;
  border-radius: 14px;
  position: relative;
  overflow: hidden;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.05);
  border: 2px solid transparent;
  transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
  background-size: cover;
  background-position: center;
}

.theme-card-square:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 14px rgba(0, 0, 0, 0.12);
}

/* Trạng thái được chọn (Active) */
.theme-card-square.is-active {
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.25), 0 6px 16px rgba(0, 0, 0, 0.1);
  transform: scale(0.97);
}

/* Badge tick tròn góc trên phải */
.active-badge {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background-color: #2563eb;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.25);
  z-index: 3;
}

/* Tên nhãn bên dưới ô theme */
.theme-name {
  font-size: 11px;
  font-weight: 600;
  color: #475569;
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  width: 100%;
}

/* Thẻ tải ảnh lên */
.upload-card {
  border: 2px dashed #cbd5e1;
  background-color: #f8fafc;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  cursor: pointer;
  color: #64748b;
}

.upload-card:hover {
  border-color: #3b82f6;
  background-color: #eff6ff;
  color: #2563eb;
}

.upload-icon-circle {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.04);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
}

.upload-label {
  font-size: 10.5px;
  font-weight: 600;
}

/* Thẻ preview ảnh custom */
.custom-preview-card {
  position: relative;
  background-size: cover;
  background-position: center;
}

.card-caption {
  position: absolute;
  bottom: 0;
  inset-inline: 0;
  background: rgba(0, 0, 0, 0.55);
  color: #ffffff;
  font-size: 9.5px;
  font-weight: 600;
  text-align: center;
  padding: 2px 0;
  backdrop-filter: blur(2px);
}

/* Mini bong bóng chat mô phỏng bên trong ô màu */
.mini-bubble-preview {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  gap: 5px;
  padding: 8px;
  pointer-events: none;
}

.mini-bubble {
  height: 9px;
  border-radius: 8px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.12);
}

.mini-bubble.send {
  width: 65%;
  align-self: flex-end;
  border-radius: 6px 2px 6px 6px;
}

.mini-bubble.recv {
  width: 55%;
  align-self: flex-start;
  border-radius: 2px 6px 6px 6px;
}

/* Thẻ hình ảnh nghệ thuật */
.image-card {
  position: relative;
}

.card-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(0, 0, 0, 0.05) 0%, rgba(0, 0, 0, 0.3) 100%);
  pointer-events: none;
}
.theme-selector-compact {
  gap: 10px;
  padding: 8px 14px 12px;
}

.btn-theme-view-all {
  width: 100%;
  padding: 9px 12px;
  border: none;
  border-radius: 10px;
  background-color: #f1f5f9;
  color: #334155;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.btn-theme-view-all:hover {
  background-color: #e2e8f0;
  color: #1e293b;
}

.btn-reset-theme {
  width: 28px;
  height: 28px;
  padding: 0;
  border-radius: 50%;
  justify-content: center;
}
</style>
