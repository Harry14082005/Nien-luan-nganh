<template>
  <!-- Thanh tìm kiếm + nút Bộ lọc cho trang Users -->
  <div class="search-bar">
    <!-- Ô tìm kiếm với icon kính lúp -->
    <div class="search-input-wrapper">
      <span class="search-icon">🔍</span>
      <input
        class="search-input"
        type="text"
        :value="modelValue"
        placeholder="Tìm theo Tên, email, chức danh..."
        @input="$emit('update:modelValue', $event.target.value)"
        @keyup.enter="$emit('filter')"
      />
      <!-- Nút xóa nội dung khi có text -->
      <button
        v-if="modelValue"
        class="clear-btn"
        title="Xóa tìm kiếm"
        @click="$emit('update:modelValue', '')"
      >✕</button>
    </div>

    <!-- Nút Bộ lọc -->
    <button class="filter-btn" @click="$emit('filter')">
      <span class="filter-icon">⚙️</span>
      Bộ lọc
    </button>
  </div>
</template>

<script setup>
// Khai báo props và emits cho thanh tìm kiếm
defineProps({
  modelValue: {
    type: String,
    default: ''
  }
})

defineEmits(['update:modelValue', 'filter'])
</script>

<style scoped>
/* Wrapper thanh tìm kiếm */
.search-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  font-family: 'Quicksand', sans-serif;
}

/* Phần bọc input tìm kiếm */
.search-input-wrapper {
  position: relative;
  flex: 1;
  display: flex;
  align-items: center;
}

/* Icon kính lúp */
.search-icon {
  position: absolute;
  left: 14px;
  font-size: 16px;
  pointer-events: none;
  line-height: 1;
}

/* Input tìm kiếm */
.search-input {
  width: 100%;
  padding: 10px 40px 10px 44px;
  border: 1.5px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #1e293b;
  background: #fff;
  outline: none;
  transition: border-color 0.2s, box-shadow 0.2s;
}
.search-input::placeholder {
  color: #94a3b8;
}
.search-input:focus {
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}

/* Nút xóa tìm kiếm */
.clear-btn {
  position: absolute;
  right: 12px;
  background: none;
  border: none;
  color: #94a3b8;
  font-size: 14px;
  cursor: pointer;
  padding: 2px 4px;
  border-radius: 4px;
  line-height: 1;
  transition: color 0.15s;
}
.clear-btn:hover {
  color: #ef4444;
}

/* Nút Bộ lọc */
.filter-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 18px;
  border: 1.5px solid #2563eb;
  border-radius: 10px;
  background: #fff;
  color: #2563eb;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s, color 0.15s;
}
.filter-btn:hover {
  background: #2563eb;
  color: #fff;
}
.filter-icon {
  font-size: 15px;
}
</style>
