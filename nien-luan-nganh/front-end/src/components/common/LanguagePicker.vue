<script setup>
/**
 * [RESPONSIVE] Component chọn ngôn ngữ có tìm kiếm dùng chung (thay thế <select> mặc định)
 * Tái sử dụng phong cách popup chọn ngôn ngữ dịch tin nhắn, cỡ chữ lớn dễ đọc & dễ bấm
 */
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { SUPPORTED_LANGUAGES, formatLanguageLabel } from '@/constants/languages'

const props = defineProps({
  modelValue: {
    type: String,
    default: 'vi',
  },
  // Chế độ panelOnly: chỉ render phần ô tìm kiếm + danh sách (dùng trong popup dịch tin nhắn)
  panelOnly: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:modelValue'])

const isOpen = ref(false)
const search = ref('')
const pickerRef = ref(null)

const filteredLanguages = computed(() => {
  const q = search.value.trim().toLowerCase()
  if (!q) return SUPPORTED_LANGUAGES
  return SUPPORTED_LANGUAGES.filter(
    (l) => l.label.toLowerCase().includes(q) || l.code.toLowerCase().includes(q),
  )
})

function selectLang(code) {
  emit('update:modelValue', code)
  isOpen.value = false
  search.value = ''
}

function handleClickOutside(e) {
  if (isOpen.value && pickerRef.value && !pickerRef.value.contains(e.target)) {
    isOpen.value = false
  }
}

onMounted(() => document.addEventListener('click', handleClickOutside))
onUnmounted(() => document.removeEventListener('click', handleClickOutside))
</script>

<template>
  <div ref="pickerRef" class="lang-picker" :class="{ 'lang-picker--panel-only': panelOnly }">
    <button
      v-if="!panelOnly"
      type="button"
      class="lang-picker-trigger"
      @click.stop="isOpen = !isOpen"
    >
      <span>{{ formatLanguageLabel(modelValue) }}</span>
      <font-awesome-icon
        icon="chevron-down"
        class="lang-picker-chevron"
        :class="{ open: isOpen }"
      />
    </button>

    <div
      v-if="panelOnly || isOpen"
      :class="panelOnly ? 'lang-picker-panel' : 'lang-picker-dropdown'"
      @click.stop
    >
      <div class="lang-search-wrap">
        <font-awesome-icon icon="magnifying-glass" class="lang-search-icon" />
        <input
          v-model="search"
          type="text"
          class="lang-search-input"
          placeholder="Tìm ngôn ngữ..."
          spellcheck="false"
        />
      </div>

      <div class="lang-options-list">
        <button
          v-for="lang in filteredLanguages"
          :key="lang.code"
          type="button"
          class="lang-option-item"
          :class="{ active: lang.code === (modelValue || 'vi') }"
          @click="selectLang(lang.code)"
        >
          <span>{{ lang.label }} ({{ lang.code }})</span>
          <font-awesome-icon
            v-if="lang.code === (modelValue || 'vi')"
            icon="check"
            class="lang-check-icon"
          />
        </button>
        <div v-if="filteredLanguages.length === 0" class="lang-empty">
          Không tìm thấy ngôn ngữ phù hợp
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.lang-picker {
  position: relative;
  width: 100%;
  font-family: 'Quicksand', sans-serif;
}

.lang-picker-trigger {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border: 1px solid #d1d5db;
  border-radius: 10px;
  background: #ffffff;
  color: #1e293b;
  font-family: 'Quicksand', sans-serif;
  font-size: 14.5px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.lang-picker-trigger:hover {
  border-color: #3b82f6;
}

.lang-picker-chevron {
  font-size: 12px;
  color: #64748b;
  transition: transform 0.2s ease;
}

.lang-picker-chevron.open {
  transform: rotate(180deg);
}

.lang-picker-dropdown {
  position: absolute;
  bottom: calc(100% + 6px);
  left: 0;
  right: 0;
  z-index: 60;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  box-shadow: 0 14px 36px rgba(15, 23, 42, 0.18);
  padding: 8px;
}

.lang-search-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #f8fafc;
  margin-bottom: 6px;
}

.lang-search-icon {
  font-size: 13px;
  color: #94a3b8;
}

.lang-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #1e293b;
}

.lang-options-list {
  max-height: 220px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.lang-option-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 9px 12px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #1e293b;
  font-family: 'Quicksand', sans-serif;
  font-size: 14.5px;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.lang-option-item:hover {
  background: #f1f5f9;
}

.lang-option-item.active {
  background: #eff6ff;
  color: #2563eb;
  font-weight: 700;
}

.lang-check-icon {
  font-size: 13px;
  color: #2563eb;
}

.lang-empty {
  padding: 14px;
  text-align: center;
  font-size: 13.5px;
  color: #94a3b8;
}
</style>

