/**
 * [AI OPTIMIZATION] Hàng đợi dịch realtime thông minh (Phễu lọc 4 lớp chống 429 & tiết kiệm quota)
 * - Lớp 1 (Client Filter): Bỏ qua tin của mình, tin hệ thống, URL/emoji/số, quá ngắn, và heuristic cùng ngôn ngữ.
 * - Lớp 2 (Client Cache): Đọc/ghi trực tiếp cache localStorage `bluespace_trans_${messageId}` để không dịch lại.
 * - Lớp 3 (Queue & Circuit Breaker): Dịch tuần tự từng tin (concurrency = 1, giãn cách 280ms),
 *   tự tạm nghỉ 45 giây nếu gặp 2 lỗi liên tiếp (429 / 1054).
 */
import { translateMessage } from '@/api/message.api'

const VIETNAMESE_DIACRITIC_REGEX =
  /[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]/i
const NON_LATIN_REGEX = /[\u3040-\u30ff\u3400-\u4dbf\u4e00-\u9fff\uac00-\ud7af\u0400-\u04ff\u0e00-\u0e7f]/
const URL_ONLY_REGEX = /^https?:\/\/\S+$/i

const queue = []
const queuedIds = new Set()
let isProcessing = false
let consecutiveErrors = 0
let cooldownUntil = 0

/**
 * Kiểm tra xem tin nhắn có thực sự cần gọi AI dịch hay không
 */
export function shouldAutoTranslate(content, targetLang = 'vi') {
  if (!content || typeof content !== 'string') return false
  const cleaned = content
    .replace(/@\S+/g, '') // bỏ @mention
    .replace(/https?:\/\/\S+/gi, '') // bỏ URL
    .trim()

  if (!cleaned || URL_ONLY_REGEX.test(content.trim())) return false

  // Bỏ qua nếu chỉ toàn số, dấu câu hoặc emoji (ít hơn 3 ký tự chữ cái)
  const letters = cleaned.match(/\p{L}/gu)
  if (!letters || letters.length < 3) return false

  const lang = String(targetLang || 'vi').toLowerCase()
  // Heuristic 1: Muốn dịch sang tiếng Việt mà câu đã có dấu tiếng Việt -> bỏ qua
  if (lang === 'vi' && VIETNAMESE_DIACRITIC_REGEX.test(cleaned)) {
    return false
  }
  // Heuristic 2: Muốn dịch sang tiếng Anh mà câu chỉ toàn ASCII không dấu, không CJK -> bỏ qua
  if (lang === 'en' && !VIETNAMESE_DIACRITIC_REGEX.test(cleaned) && !NON_LATIN_REGEX.test(cleaned)) {
    return false
  }

  return true
}

function hasCachedTranslation(messageId, targetLang) {
  try {
    const raw = localStorage.getItem(`bluespace_trans_${messageId}`)
    if (!raw) return false
    const parsed = JSON.parse(raw)
    return Boolean(parsed?.translatedText && parsed?.targetLanguage === targetLang)
  } catch {
    return false
  }
}

async function processQueue() {
  if (isProcessing || queue.length === 0) return
  if (Date.now() < cooldownUntil) {
    queue.length = 0
    queuedIds.clear()
    return
  }

  isProcessing = true
  while (queue.length > 0) {
    if (Date.now() < cooldownUntil) {
      queue.length = 0
      queuedIds.clear()
      break
    }

    const job = queue.shift()
    if (!job) continue
    queuedIds.delete(job.messageId)

    try {
      const res = await translateMessage(job.messageId, job.targetLang)
      const data = res?.data ?? res
      if (data?.translatedText) {
        const cachePayload = {
          translatedText: data.translatedText,
          showTranslation: true,
          currentTargetLang: data.targetLanguage || job.targetLang,
        }
        try {
          localStorage.setItem(`bluespace_trans_${job.messageId}`, JSON.stringify(cachePayload))
        } catch {
          // ignore storage quota errors
        }
        window.dispatchEvent(
          new CustomEvent('feam:auto-translated', {
            detail: { messageId: job.messageId, ...cachePayload },
          }),
        )
      }
      consecutiveErrors = 0
    } catch (err) {
      consecutiveErrors += 1
      console.warn('[AutoTranslate] Lỗi dịch tự động:', err?.response?.status || err?.message)
      if (consecutiveErrors >= 2 || err?.response?.status === 429) {
        cooldownUntil = Date.now() + 45000 // Tạm nghỉ 45 giây để bảo vệ quota Groq
        queue.length = 0
        queuedIds.clear()
        break
      }
    }

    // Giãn cách nhẹ 280ms giữa các request để không bị burst RPM
    if (queue.length > 0) {
      await new Promise((r) => setTimeout(r, 280))
    }
  }
  isProcessing = false
}

/**
 * Đưa tin nhắn mới vào hàng đợi dịch tự động
 */
export function enqueueAutoTranslate({ messageId, content, targetLang = 'vi' }) {
  if (!messageId || queuedIds.has(messageId)) return
  if (Date.now() < cooldownUntil) return
  if (typeof document !== 'undefined' && document.hidden) return
  if (hasCachedTranslation(messageId, targetLang)) return
  if (!shouldAutoTranslate(content, targetLang)) return

  queuedIds.add(messageId)
  queue.push({ messageId, targetLang })
  processQueue()
}