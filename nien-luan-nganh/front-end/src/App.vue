<script setup>
import { onMounted } from 'vue'
import { RouterView } from 'vue-router'
import NotificationToast from '@/components/common/NotificationToast.vue'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()

onMounted(() => {
  if (authStore.accessToken || localStorage.getItem('refreshToken')) {
    authStore.initUser()
  }
})
</script>

<template>
  <RouterView />
  <NotificationToast />
</template>

<style scoped></style>
