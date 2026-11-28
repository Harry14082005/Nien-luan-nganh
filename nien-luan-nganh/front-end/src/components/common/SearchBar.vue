<script setup>
// [RESPONSIVE] Component SearchBar dùng chung thống nhất cho Chat, Danh bạ & Tìm kiếm tin nhắn
defineProps({
  modelValue: {
    type: String,
    default: '',
  },
  placeholder: {
    type: String,
    default: 'Tìm kiếm...',
  },
})
defineEmits(['update:modelValue'])
</script>

<template>
  <div class="SearchBar">
    <font-awesome-icon class="search-icon" icon="magnifying-glass" />
    <input
      type="text"
      spellcheck="false"
      :placeholder="placeholder"
      :value="modelValue"
      @input="$emit('update:modelValue', $event.target.value)"
    />
  </div>
</template>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Google+Sans+Flex:opsz,wght@6..144,1..1000&family=Quicksand:wght@300..700&display=swap');

.SearchBar {
  display: flex;
  align-items: center;
  width: 100%;
  height: 40px;
  padding: 0 12px;
  box-sizing: border-box;
  border-radius: 12px;
  border: 1px solid #e6eaf2;
  background-color: #f8f9fd;
  font-family: 'Quicksand', sans-serif;
  transition: all 0.2s ease;
}

.SearchBar:focus-within {
  border-color: #3b82f6;
  background-color: #ffffff;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}

.search-icon {
  color: #94a3b8;
  font-size: 14px;
  margin-right: 10px;
  flex-shrink: 0;
}

.SearchBar input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: none;
  outline: none;
  background: transparent;
  font-family: 'Quicksand', sans-serif;
  font-size: 14px;
  color: #1e293b;
}

.SearchBar input::placeholder {
  color: #94a3b8;
}
</style>
