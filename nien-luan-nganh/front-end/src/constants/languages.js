/**
 * Danh sách ngôn ngữ được hỗ trợ dùng chung cho toàn bộ ứng dụng
 * (Cài đặt ngôn ngữ ưa thích trong Hồ sơ cá nhân & Dịch tin nhắn AI)
 * Chỉ cần sửa 1 chỗ tại đây, mọi component dùng lại đều tự động đồng bộ.
 */
export const SUPPORTED_LANGUAGES = [
  { code: 'vi', label: 'Tiếng Việt' },
  { code: 'en', label: 'English' },
  { code: 'zh', label: '中文' },
  { code: 'ja', label: '日本語' },
  { code: 'ko', label: '한국어' },
  { code: 'fr', label: 'Français' },
  { code: 'de', label: 'Deutsch' },
  { code: 'es', label: 'Español' },
  { code: 'it', label: 'Italiano' },
  { code: 'pt', label: 'Português' },
  { code: 'ru', label: 'Русский' },
  { code: 'nl', label: 'Nederlands' },
  { code: 'pl', label: 'Polski' },
  { code: 'sv', label: 'Svenska' },
  { code: 'tr', label: 'Türkçe' },
  { code: 'uk', label: 'Українська' },
  { code: 'th', label: 'ไทย' },
  { code: 'id', label: 'Bahasa Indonesia' },
  { code: 'ms', label: 'Bahasa Melayu' },
  { code: 'fil', label: 'Filipino' },
  { code: 'lo', label: 'ພາສາລາວ' },
  { code: 'km', label: 'ភាសាខ្មែរ' },
  { code: 'my', label: 'မြန်မာ' },
  { code: 'hi', label: 'हिन्दी' },
  { code: 'ar', label: 'العربية' },
]

export function formatLanguageLabel(code) {
  const normalized = (code || 'vi').toLowerCase()
  const found = SUPPORTED_LANGUAGES.find((l) => l.code === normalized)
  return found ? `${found.label} (${found.code})` : normalized
}