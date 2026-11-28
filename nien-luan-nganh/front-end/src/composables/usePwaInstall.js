import { ref } from 'vue'

const deferredPrompt = ref(null)
const isInstalled = ref(false)

if (typeof window !== 'undefined') {
  // Kiểm tra xem app có đang chạy ở chế độ standalone (đã cài đặt) không
  if (
    window.matchMedia('(display-mode: standalone)').matches ||
    window.navigator.standalone === true
  ) {
    isInstalled.value = true
  }

  window.addEventListener('beforeinstallprompt', (e) => {
    // Ngăn chặn prompt mặc định của browser để hiển thị nút cài đặt chủ động
    e.preventDefault()
    deferredPrompt.value = e
  })

  window.addEventListener('appinstalled', () => {
    isInstalled.value = true
    deferredPrompt.value = null
    console.log('🎉 [Feam PWA]: Ứng dụng đã được cài đặt thành công!')
  })
}

export function usePwaInstall() {
  const canInstall = ref(Boolean(deferredPrompt.value))

  const installApp = async () => {
    if (!deferredPrompt.value) return false
    deferredPrompt.value.prompt()
    const { outcome } = await deferredPrompt.value.userChoice
    if (outcome === 'accepted') {
      isInstalled.value = true
      deferredPrompt.value = null
      return true
    }
    return false
  }

  return {
    deferredPrompt,
    isInstalled,
    installApp
  }
}
