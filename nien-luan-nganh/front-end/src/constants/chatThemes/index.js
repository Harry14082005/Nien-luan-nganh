import cyberCity from './customPresetThemes/cyberCity'
import starryNight from './customPresetThemes/starryNight'
import animeLandscape from './customPresetThemes/animeLandscape'
import cozyCoffee from './customPresetThemes/cozyCoffee'
import giuamotvannguoi from './customPresetThemes/giuamotvannguoi'
import pokemon_forest from './customPresetThemes/pokemon_forest'
import monetWaterLilies from './customPresetThemes/monetWaterLilies'
import levitanGoldenAutumn from './customPresetThemes/levitanGoldenAutumn'
import vanGoghStarryNight from './customPresetThemes/vanGoghStarryNight'
import hasuiKawase from './customPresetThemes/hasuiKawase'
import hoaSenMuon from './customPresetThemes/hoaSenMuon'
import hopperSundayMorning from './customPresetThemes/hopperSundayMorning'
/**
 * 1. THEME MẶC ĐỊNH CỦA HỆ THỐNG
 */
export const DEFAULT_THEME = {
  id: 'default',
  name: 'Mặc định Bluespace',
  type: 'color',
  preview: 'linear-gradient(135deg, #e0e7ff 0%, #dbeafe 100%)',
  background: '#f8f9fd',
  overlay: 'transparent',
  isDark: false,
  colors: {
    accent: '#4b7bec',
    accentGlow: 'rgba(75, 123, 236, 0.18)',
    sendBubbleBg: 'linear-gradient(135deg, #4b7bec, #2563eb)',
    sendBubbleText: '#ffffff',
    receiveBubbleBg: '#ffffff',
    receiveBubbleText: '#1e293b',
    receiveBubbleBorder: '#e6eaf2',
    inputBg: '#ffffff',
    inputBorder: '#e6eaf2',
    headerBg: 'rgba(255, 255, 255, 0.95)',
    headerText: '#1e293b'
  }
}

/**
 * 2. DANH SÁCH CHỦ ĐỀ GRADIENT PHỔ BIẾN
 */
export const GRADIENT_THEMES = [
  DEFAULT_THEME,
  {
    id: 'gradient_sunset_glow',
    name: 'Hoàng hôn rực rỡ',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #ff7e5f 0%, #feb47b 100%)',
    background: 'linear-gradient(135deg, #ff7e5f 0%, #feb47b 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#ff5e62',
      accentGlow: 'rgba(255, 94, 98, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #ff5e62, #ff7e5f)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#1e293b',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(255, 94, 98, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#1e293b'
    }
  },
  {
    id: 'gradient_ocean_breeze',
    name: 'Đại dương xanh',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #00c6ff 0%, #0072ff 100%)',
    background: 'linear-gradient(135deg, #00c6ff 0%, #0072ff 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#0072ff',
      accentGlow: 'rgba(0, 114, 255, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #0072ff, #0056b3)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#0f172a',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(0, 114, 255, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#0f172a'
    }
  },
  {
    id: 'gradient_emerald_forest',
    name: 'Rừng ngọc bích',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #11998e 0%, #38ef7d 100%)',
    background: 'linear-gradient(135deg, #11998e 0%, #38ef7d 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#10b981',
      accentGlow: 'rgba(16, 185, 129, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #059669, #10b981)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#064e3b',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(16, 185, 129, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#064e3b'
    }
  },
  {
    id: 'gradient_neon_purple',
    name: 'Tím dạ quang',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #8a2387 0%, #e94057 50%, #f27121 100%)',
    background: 'linear-gradient(135deg, #8a2387 0%, #e94057 50%, #f27121 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#c084fc',
      accentGlow: 'rgba(192, 132, 252, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #9333ea, #7c3aed)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#1e1b4b',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(147, 51, 234, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#1e1b4b'
    }
  },
  {
    id: 'gradient_sakura_dream',
    name: 'Hoa anh đào',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #ff758c 0%, #ff7eb3 100%)',
    background: 'linear-gradient(135deg, #ff758c 0%, #ff7eb3 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#ec4899',
      accentGlow: 'rgba(236, 72, 153, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #f43f5e, #fb7185)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.95)',
      receiveBubbleText: '#4c0519',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.7)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(236, 72, 153, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#4c0519'
    }
  },
  {
    id: 'gradient_nordic_ice',
    name: 'Băng tuyết Bắc Âu',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #74ebd5 0%, #9face6 100%)',
    background: 'linear-gradient(135deg, #74ebd5 0%, #9face6 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#0284c7',
      accentGlow: 'rgba(2, 132, 199, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #0284c7, #38bdf8)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#0c4a6e',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(2, 132, 199, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#0c4a6e'
    }
  },
  {
    id: 'gradient_warm_amber',
    name: 'Nắng ấm hổ phách',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #f6d365 0%, #fda085 100%)',
    background: 'linear-gradient(135deg, #f6d365 0%, #fda085 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#ea580c',
      accentGlow: 'rgba(234, 88, 12, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #ea580c, #f97316)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#431407',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(234, 88, 12, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#431407'
    }
  },
  {
    id: 'gradient_midnight_nebula',
    name: 'Vũ trụ đêm sâu',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #0f172a 0%, #1e1b4b 50%, #312e81 100%)',
    background: 'linear-gradient(135deg, #0f172a 0%, #1e1b4b 50%, #312e81 100%)',
    overlay: 'transparent',
    isDark: true,
    colors: {
      accent: '#818cf8',
      accentGlow: 'rgba(129, 140, 248, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #6366f1, #4f46e5)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(30, 41, 59, 0.92)',
      receiveBubbleText: '#f8fafc',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.12)',
      inputBg: 'rgba(30, 41, 59, 0.88)',
      inputBorder: 'rgba(129, 140, 248, 0.3)',
      headerBg: 'rgba(15, 23, 42, 0.9)',
      headerText: '#f8fafc'
    }
  },
  {
    id: 'gradient_lavender_twilight',
    name: 'Oải hương hoàng hôn',
    type: 'gradient',
    preview: 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)',
    background: 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)',
    overlay: 'transparent',
    isDark: false,
    colors: {
      accent: '#a78bfa',
      accentGlow: 'rgba(167, 139, 250, 0.25)',
      sendBubbleBg: 'linear-gradient(135deg, #7c3aed, #6d28d9)',
      sendBubbleText: '#ffffff',
      receiveBubbleBg: 'rgba(255, 255, 255, 0.94)',
      receiveBubbleText: '#2e1065',
      receiveBubbleBorder: 'rgba(255, 255, 255, 0.6)',
      inputBg: 'rgba(255, 255, 255, 0.92)',
      inputBorder: 'rgba(124, 58, 237, 0.3)',
      headerBg: 'rgba(255, 255, 255, 0.9)',
      headerText: '#2e1065'
    }
  }
]

/**
 * 3. DANH SÁCH CHỦ ĐỀ HÌNH ẢNH NGHỆ THUẬT (APP CUNG CẤP)
 */
export const PRESET_IMAGE_THEMES = [
  cyberCity,
  starryNight,
  animeLandscape,
  cozyCoffee,
  giuamotvannguoi,
  pokemon_forest,
  monetWaterLilies,
  levitanGoldenAutumn,
  vanGoghStarryNight,
  hasuiKawase,
  hoaSenMuon,
  hopperSundayMorning
]

/**
 * TẤT CẢ CÁC THEME CÓ SẴN (GRADIENT + HÌNH ẢNH)
 */
export const ALL_PRESET_THEMES = [
  ...GRADIENT_THEMES,
  ...PRESET_IMAGE_THEMES
]

/**
 * Tìm Theme theo ID
 */
export function getThemeById(id) {
  if (!id) return DEFAULT_THEME
  const found = ALL_PRESET_THEMES.find((t) => t.id === id)
  return found || DEFAULT_THEME
}

/**
 * Hàm phân tích màu sắc chủ đạo từ ảnh người dùng tải lên qua Canvas
 * Tự động tạo bảng màu tương phản hài hòa
 */
export function extractThemeFromImage(imageUrl, name = 'Hình nền tùy chỉnh') {
  return new Promise((resolve) => {
    const img = new Image()
    img.crossOrigin = 'Anonymous'
    img.onload = () => {
      try {
        const canvas = document.createElement('canvas')
        const ctx = canvas.getContext('2d')
        canvas.width = 50
        canvas.height = 50
        ctx.drawImage(img, 0, 0, 50, 50)
        const imgData = ctx.getImageData(0, 0, 50, 50).data

        let rTotal = 0, gTotal = 0, bTotal = 0, count = 0
        for (let i = 0; i < imgData.length; i += 4) {
          rTotal += imgData[i]
          gTotal += imgData[i + 1]
          bTotal += imgData[i + 2]
          count++
        }

        const avgR = Math.round(rTotal / count)
        const avgG = Math.round(gTotal / count)
        const avgB = Math.round(bTotal / count)

        // Tính độ sáng (Relative Luminance theo W3C)
        const luminance = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB) / 255
        const isDark = luminance < 0.5

        // Sinh màu accent tương phản với ảnh
        const accent = isDark
          ? `rgb(${Math.min(avgR + 90, 255)}, ${Math.min(avgG + 100, 255)}, ${Math.min(avgB + 120, 255)})`
          : `rgb(${Math.max(avgR - 80, 20)}, ${Math.max(avgG - 80, 20)}, ${Math.max(avgB - 60, 20)})`

        const customTheme = {
          id: 'custom_image_' + Date.now(),
          name,
          type: 'custom_image',
          preview: imageUrl,
          backgroundImage: imageUrl,
          overlay: isDark ? 'rgba(15, 23, 42, 0.4)' : 'rgba(255, 255, 255, 0.3)',
          isDark,
          colors: {
            accent,
            accentGlow: `${accent}40`,
            sendBubbleBg: `linear-gradient(135deg, ${accent}, ${isDark ? '#3b82f6' : '#1d4ed8'})`,
            sendBubbleText: '#ffffff',
            receiveBubbleBg: isDark ? 'rgba(30, 41, 59, 0.94)' : 'rgba(255, 255, 255, 0.95)',
            receiveBubbleText: isDark ? '#f8fafc' : '#0f172a',
            receiveBubbleBorder: isDark ? 'rgba(255, 255, 255, 0.15)' : 'rgba(255, 255, 255, 0.8)',
            inputBg: isDark ? 'rgba(30, 41, 59, 0.9)' : 'rgba(255, 255, 255, 0.94)',
            inputBorder: isDark ? 'rgba(255, 255, 255, 0.2)' : 'rgba(0, 0, 0, 0.15)',
            headerBg: isDark ? 'rgba(15, 23, 42, 0.9)' : 'rgba(255, 255, 255, 0.92)',
            headerText: isDark ? '#f8fafc' : '#0f172a'
          }
        }
        resolve(customTheme)
      } catch (e) {
        console.warn('Không thể trích xuất màu từ ảnh, dùng preset mặc định:', e)
        resolve({
          id: 'custom_image_' + Date.now(),
          name,
          type: 'custom_image',
          preview: imageUrl,
          backgroundImage: imageUrl,
          overlay: 'rgba(255, 255, 255, 0.25)',
          isDark: false,
          colors: { ...DEFAULT_THEME.colors }
        })
      }
    }
    img.onerror = () => {
      resolve({
        id: 'custom_image_' + Date.now(),
        name,
        type: 'custom_image',
        preview: imageUrl,
        backgroundImage: imageUrl,
        overlay: 'rgba(255, 255, 255, 0.25)',
        isDark: false,
        colors: { ...DEFAULT_THEME.colors }
      })
    }
    img.src = imageUrl
  })
}

/**
 * Hàm làm tối nhẹ màu hex/rgb để tạo màu nhấn trầm, sâu hơn cho icon/chữ trên nền sáng
 */
function darkenColor(colorStr, factor = 0.35) {
  if (!colorStr) return '#334155'
  let r = 0, g = 0, b = 0
  if (colorStr.startsWith('#')) {
    let hex = colorStr.replace('#', '')
    if (hex.length === 3) hex = hex.split('').map(x => x + x).join('')
    if (hex.length >= 6) {
      r = parseInt(hex.substring(0, 2), 16)
      g = parseInt(hex.substring(2, 4), 16)
      b = parseInt(hex.substring(4, 6), 16)
    }
  } else if (colorStr.startsWith('rgb')) {
    const match = colorStr.match(/\d+/g)
    if (match && match.length >= 3) {
      r = Number(match[0])
      g = Number(match[1])
      b = Number(match[2])
    }
  } else {
    return colorStr
  }
  // Giảm độ sáng (darken)
  r = Math.max(0, Math.floor(r * (1 - factor)))
  g = Math.max(0, Math.floor(g * (1 - factor)))
  b = Math.max(0, Math.floor(b * (1 - factor)))
  return `rgb(${r}, ${g}, ${b})`
}

/**
 * Sinh biến CSS Variables để gắn trực tiếp lên style của khung chat
 */
export function generateThemeCssVars(theme) {
  if (!theme) theme = DEFAULT_THEME
  const c = theme.colors || DEFAULT_THEME.colors
  const isDark = Boolean(theme.isDark)

  const vars = {
    '--chat-theme-accent': c.accent || '#4b7bec',
    '--chat-theme-accent-dark': darkenColor(c.accent || '#4b7bec', 0.4),
    '--chat-theme-accent-glow': c.accentGlow || 'rgba(75, 123, 236, 0.25)',
    '--chat-send-bubble-bg': c.sendBubbleBg || '#4b7bec',
    '--chat-send-bubble-text': c.sendBubbleText || '#ffffff',
    '--chat-recv-bubble-bg': c.receiveBubbleBg || (isDark ? 'rgba(30, 41, 59, 0.94)' : '#ffffff'),
    '--chat-recv-bubble-text': c.receiveBubbleText || (isDark ? '#f8fafc' : '#1e293b'),
    '--chat-recv-bubble-border': c.receiveBubbleBorder || (isDark ? 'rgba(255, 255, 255, 0.12)' : '#e6eaf2'),
    '--chat-input-bg': c.inputBg || (isDark ? 'rgba(30, 41, 59, 0.9)' : '#ffffff'),
    '--chat-input-border': c.inputBorder || (isDark ? 'rgba(255, 255, 255, 0.15)' : '#e6eaf2'),
    '--chat-input-bar-bg': isDark ? 'rgba(15, 23, 42, 0.45)' : 'rgba(255, 255, 255, 0.45)',
    '--chat-input-bar-border': isDark ? 'rgba(255, 255, 255, 0.08)' : 'rgba(0, 0, 0, 0.06)',
    // Icon màu trong input: nếu ô input màu sáng thì icon màu xám đậm #64748b, nếu ô input tối thì màu sáng
    '--chat-input-icon-color': (() => {
      const inputBgStr = c.inputBg || ''
      const isLightInput = inputBgStr.includes('255, 255, 255') || inputBgStr.startsWith('#fff') || inputBgStr.startsWith('#ffffff') || (!isDark && !inputBgStr)
      return isLightInput ? '#64748b' : (isDark ? 'rgba(255, 255, 255, 0.72)' : '#64748b')
    })(),
    '--chat-header-bg': c.headerBg || (isDark ? 'rgba(15, 23, 42, 0.92)' : 'rgba(255, 255, 255, 0.92)'),
    '--chat-header-text': c.headerText || (isDark ? '#f8fafc' : '#0f172a'),
    '--chat-header-subtext': isDark ? 'rgba(241, 245, 249, 0.75)' : '#64748b',
    '--chat-header-border': isDark ? 'rgba(255, 255, 255, 0.1)' : '#e6eaf2',
    '--chat-header-icon-color': isDark ? '#f1f5f9' : '#475569',
    '--chat-header-icon-bg': isDark ? 'rgba(255, 255, 255, 0.14)' : 'rgba(0, 0, 0, 0.05)',
    '--chat-header-icon-border': isDark ? 'rgba(255, 255, 255, 0.2)' : 'rgba(0, 0, 0, 0.06)',
    '--chat-theme-overlay': theme.overlay || (isDark && theme.backgroundImage ? 'rgba(15, 23, 42, 0.45)' : 'transparent')
  }

  if (theme.backgroundImage) {
    vars['--chat-theme-bg'] = `url("${theme.backgroundImage}") center center / cover no-repeat fixed`
  } else if (theme.background) {
    vars['--chat-theme-bg'] = theme.background
  } else {
    vars['--chat-theme-bg'] = '#f8f9fd'
  }

  return vars
}
