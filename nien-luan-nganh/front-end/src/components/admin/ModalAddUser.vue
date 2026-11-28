<template>
  <div v-if="show" class="modal-overlay" @click.self="$emit('close')">
    <div class="modal-card">
      <div class="modal-header">
        <h3 class="modal-title">{{ isEditing ? 'Chỉnh sửa tài khoản' : 'Thêm tài khoản mới' }}</h3>
        <button type="button" class="btn-close" @click="$emit('close')">✕</button>
      </div>

      <form class="modal-form" @submit.prevent="handleSubmit">
        <div class="form-group">
          <label class="form-label">Họ và tên *</label>
          <input
            v-model="formData.name"
            type="text"
            required
            class="form-input"
            placeholder="Ví dụ: Nguyễn Văn A"
          />
        </div>

        <div class="form-group">
          <label class="form-label">Email tài khoản *</label>
          <input
            v-model="formData.email"
            type="email"
            required
            class="form-input"
            placeholder="name@bluespace.vn"
          />
        </div>

        <div class="form-group">
          <label class="form-label">Chức danh / Vị trí</label>
          <input
            v-model="formData.title"
            type="text"
            class="form-input"
            placeholder="Ví dụ: Product Designer"
          />
        </div>

        <div class="form-group">
          <label class="form-label">Vai trò hệ thống</label>
          <select v-model="formData.role" class="form-select">
            <option value="MEMBER">Member (Thành viên)</option>
            <option value="ADMIN">Admin (Quản trị viên)</option>
            <option value="SUPER_ADMIN">Super Admin (Quản trị cấp cao)</option>
          </select>
        </div>

        <div v-if="!isEditing" class="form-group">
          <label class="form-label">Mật khẩu khởi tạo</label>
          <input
            v-model="formData.password"
            type="password"
            class="form-input"
            placeholder="Mặc định: 123456"
          />
        </div>

        <div class="modal-actions">
          <button type="button" class="btn-cancel" @click="$emit('close')">Hủy bỏ</button>
          <button type="submit" class="btn-submit" :disabled="submitting">
            {{ submitting ? 'Đang lưu...' : (isEditing ? 'Lưu thay đổi' : 'Tạo tài khoản') }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { reactive, watch, ref } from 'vue'

const props = defineProps({
  show: {
    type: Boolean,
    default: false,
  },
  initialData: {
    type: Object,
    default: () => null,
  },
})

const emit = defineEmits(['close', 'save'])

const isEditing = ref(false)
const submitting = ref(false)

const formData = reactive({
  name: '',
  email: '',
  title: '',
  role: 'MEMBER',
  password: '',
})

watch(
  () => props.initialData,
  (val) => {
    if (val) {
      isEditing.value = true
      formData.name = val.name || ''
      formData.email = val.email || ''
      formData.title = val.title || ''
      formData.role = val.role || 'MEMBER'
      formData.password = ''
    } else {
      isEditing.value = false
      formData.name = ''
      formData.email = ''
      formData.title = ''
      formData.role = 'MEMBER'
      formData.password = ''
    }
  },
  { immediate: true },
)

function handleSubmit() {
  if (!formData.name || !formData.email) return
  submitting.value = true
  emit('save', {
    name: formData.name.trim(),
    email: formData.email.trim(),
    title: formData.title?.trim() || 'Thành viên',
    role: formData.role || 'MEMBER',
    password: formData.password?.trim() || '123456',
  })
  setTimeout(() => {
    submitting.value = false
  }, 300)
}
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Quicksand:wght@500;600;700&display=swap');

.modal-overlay {
  position: fixed;
  inset: 0;
  background-color: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
  font-family: 'Quicksand', sans-serif;
  backdrop-filter: blur(2px);
  padding: 16px;
}

.modal-card {
  background-color: #ffffff;
  border-radius: 20px;
  width: 100%;
  max-width: 460px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.15);
  overflow: hidden;
  animation: modalIn 0.2s cubic-bezier(0.16, 1, 0.3, 1);
}

@keyframes modalIn {
  from {
    opacity: 0;
    transform: scale(0.96) translateY(8px);
  }
  to {
    opacity: 1;
    transform: scale(1) translateY(0);
  }
}

.modal-header {
  padding: 20px 24px;
  border-bottom: 1px solid #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.modal-title {
  font-size: 17px;
  font-weight: 700;
  color: #1e293b;
  margin: 0;
}

.btn-close {
  background: none;
  border: none;
  color: #94a3b8;
  font-size: 16px;
  cursor: pointer;
  padding: 4px;
  border-radius: 6px;
  transition: color 0.15s;
}

.btn-close:hover {
  color: #1e293b;
}

.modal-form {
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-label {
  font-size: 12.5px;
  font-weight: 600;
  color: #475569;
}

.form-input,
.form-select {
  width: 100%;
  padding: 10px 14px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  color: #1e293b;
  background-color: #ffffff;
  outline: none;
  box-sizing: border-box;
  transition: border-color 0.15s;
}

.form-input:focus,
.form-select:focus {
  border-color: #2563eb;
}

.modal-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 10px;
}

.btn-cancel {
  padding: 9px 18px;
  background-color: #ffffff;
  color: #64748b;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.btn-cancel:hover {
  background-color: #f8fafc;
}

.btn-submit {
  padding: 9px 20px;
  background-color: #2563eb;
  color: #ffffff;
  border: none;
  border-radius: 10px;
  font-family: 'Quicksand', sans-serif;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.15s;
}

.btn-submit:hover {
  background-color: #1d4ed8;
}

.btn-submit:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
