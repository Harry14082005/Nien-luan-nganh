/**
 * [RESPONSIVE] Composable theo dõi breakpoint thiết bị (REQ-TU-01)
 * - isMobile: <= 767px (điện thoại, hỗ trợ từ 360px trở lên & xoay màn hình)
 * - isTablet: 768px - 1024px (máy tính bảng / màn hình vừa)
 */
import { ref, onMounted, onUnmounted } from 'vue'

export function useResponsive() {
  const isMobile = ref(false)
  const isTablet = ref(false)

  let mobileMq = null
  let tabletMq = null

  const update = () => {
    if (typeof window === 'undefined') return
    isMobile.value = window.matchMedia('(max-width: 767px)').matches
    isTablet.value = window.matchMedia('(min-width: 768px) and (max-width: 1024px)').matches
  }

  onMounted(() => {
    if (typeof window === 'undefined') return
    mobileMq = window.matchMedia('(max-width: 767px)')
    tabletMq = window.matchMedia('(min-width: 768px) and (max-width: 1024px)')
    update()
    mobileMq.addEventListener('change', update)
    tabletMq.addEventListener('change', update)
  })

  onUnmounted(() => {
    if (mobileMq) mobileMq.removeEventListener('change', update)
    if (tabletMq) tabletMq.removeEventListener('change', update)
  })

  return {
    isMobile,
    isTablet,
  }
}

/**
 * [RESPONSIVE] Helper vuốt sang phải xếp tầng (Swipe-Back) dùng chung cho Home & Contacts trên Mobile
 */
export function useMobileSwipeBack(isMobile, isDetailOpen, onBack) {
  const swipeOffsetX = ref(0)
  const isSwiping = ref(false)
  let startX = 0
  let startY = 0
  let locked = false

  const onTouchStart = (e) => {
    if (!isMobile.value || !isDetailOpen.value || !e.touches?.length) return
    startX = e.touches[0].clientX
    startY = e.touches[0].clientY
    locked = false
    isSwiping.value = false
    swipeOffsetX.value = 0
  }

  const onTouchMove = (e) => {
    if (!isMobile.value || !isDetailOpen.value || !e.touches?.length) return
    const dx = e.touches[0].clientX - startX
    const dy = e.touches[0].clientY - startY

    if (!locked) {
      if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 10) return
      if (dx > 14 && dx > Math.abs(dy) * 1.2) {
        locked = true
        isSwiping.value = true
      } else {
        return
      }
    }

    swipeOffsetX.value = dx > 0 ? Math.min(dx, window.innerWidth) : 0
  }

  const onTouchEnd = () => {
    if (!isSwiping.value) return
    const offset = swipeOffsetX.value
    isSwiping.value = false
    swipeOffsetX.value = 0
    if (offset > 85) {
      onBack()
    }
  }

  const detailStyle = () => {
    if (!isMobile.value || !isDetailOpen.value || swipeOffsetX.value === 0) return {}
    return {
      transform: `translateX(${swipeOffsetX.value}px)`,
      transition: isSwiping.value ? 'none' : undefined,
    }
  }

  return {
    isSwiping,
    onTouchStart,
    onTouchMove,
    onTouchEnd,
    detailStyle,
  }
}

