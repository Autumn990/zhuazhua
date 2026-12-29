import { onUnmounted, watch } from 'vue'

/** 弹窗通用交互：打开时锁定页面滚动并支持 ESC 关闭。 */
export function useModalBehavior(isOpen, onClose) {
  const onKey = (e) => {
    if (e.key === 'Escape') onClose()
  }
  watch(
    isOpen,
    (open) => {
      document.body.style.overflow = open ? 'hidden' : ''
      if (open) window.addEventListener('keydown', onKey)
      else window.removeEventListener('keydown', onKey)
    },
    { immediate: true },
  )
  onUnmounted(() => {
    document.body.style.overflow = ''
    window.removeEventListener('keydown', onKey)
  })
}
