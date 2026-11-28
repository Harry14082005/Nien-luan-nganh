<template>
  <div class="api-keys-card">
    <div class="card-header">
      <div class="header-left">
        <div class="icon-box-key">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2">
            <path d="M21 2l-2 2m-1.5 1.5L14 9l-1.5-1.5-2 2 1.5 1.5L9 14l-5 5v3h3l5-5 3 3 2-2-1.5-1.5L19 13l3.5-3.5a5 5 0 0 0-7.07-7.07z"/>
          </svg>
        </div>
        <div>
          <h3 class="card-title">API Keys</h3>
          <p class="card-sub">{{ apiKeys.length }} khóa đang hoạt động</p>
        </div>
      </div>

      <button type="button" class="btn-create-key" @click="$emit('create')">
        <span class="plus-icon">+</span>
        <span>Tạo khóa</span>
      </button>
    </div>

    <!-- Keys list -->
    <div class="keys-list">
      <div
        v-for="key in apiKeys"
        :key="key.id"
        class="key-row"
      >
        <div class="key-left">
          <div class="key-name">{{ key.name }}</div>
          <div class="key-secret">{{ key.keyPreview }}</div>
        </div>

        <button
          type="button"
          class="btn-revoke-key"
          @click="$emit('revoke', key.id)"
        >
          Thu hồi
        </button>
      </div>

      <div v-if="apiKeys.length === 0" class="empty-keys">
        Chưa có API Key nào được tạo.
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  apiKeys: {
    type: Array,
    default: () => [
      { id: 'key-1', name: 'Production', keyPreview: 'bs_live_••••••••7A2F', isActive: true },
      { id: 'key-2', name: 'Analytics', keyPreview: 'bs_read_••••••••91BC', isActive: true },
    ],
  },
})

defineEmits(['create', 'revoke'])
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.api-keys-card {
  background: #ffffff;
  border: 1px solid #eef2f7;
  border-radius: 18px;
  padding: 24px;
  font-family: 'Quicksand', sans-serif;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-box-key {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background-color: #eff6ff;
  display: flex;
  align-items: center;
  justify-content: center;
}

.card-title {
  font-size: 15px;
  font-weight: 700;
  color: #1e293b;
  margin: 0 0 2px 0;
}

.card-sub {
  font-size: 12px;
  color: #94a3b8;
  margin: 0;
}

.btn-create-key {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  background-color: #ffffff;
  color: #2563eb;
  border: 1px solid #bfdbfe;
  border-radius: 8px;
  font-family: 'Quicksand', sans-serif;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-create-key:hover {
  background-color: #eff6ff;
  border-color: #93c5fd;
}

.plus-icon {
  font-size: 14px;
}

.keys-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.key-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  background-color: #ffffff;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
}

.key-name {
  font-size: 13.5px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 2px;
}

.key-secret {
  font-size: 12px;
  color: #94a3b8;
  font-family: monospace;
}

.btn-revoke-key {
  padding: 5px 12px;
  background-color: #fff1f2;
  color: #e11d48;
  border: 1px solid #fecdd3;
  border-radius: 6px;
  font-family: 'Quicksand', sans-serif;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-revoke-key:hover {
  background-color: #ffe4e6;
}

.empty-keys {
  padding: 24px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}
</style>
