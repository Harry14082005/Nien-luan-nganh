import axios from "axios";
// Cau noi goi REST
export const http = axios.create({ baseURL: import.meta.env.VITE_API_URL });

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem("accessToken");
  if (token) cfg.headers.Authorization = `Bearer ${token}`;
  return cfg;
});

http.interceptors.response.use(
  (res) => res,
  async (err) => {
    const { response, config } = err;
    const isAuthCall = config?.url?.startsWith("/auth/");

    // Xử lý tức thì khi tài khoản bị Admin khóa
    if (response?.status === 403 && (response?.data?.code === 1015 || String(response?.data?.message || '').toLowerCase().includes("khóa") || String(response?.data || '').includes("USER_BANNED"))) {
      if (!window.__isBannedHandling) {
        window.__isBannedHandling = true;
        try {
          localStorage.clear();
          sessionStorage.clear();
        } catch {}
        alert(response.data?.message || "Tài khoản của bạn đã bị khóa bởi quản trị viên.");
        location.href = "/login";
      }
      return Promise.reject(err);
    }

    // V1: Xử lý lỗi vượt giới hạn tần suất (HTTP 429 Too Many Requests / code 1075)
    if (response?.status === 429 || response?.data?.code === 1075) {
      const msg = response?.data?.message || "Bạn gửi quá nhanh, vui lòng thử lại sau";
      try {
        const { useNotificationStore } = await import("@/stores/notification");
        const notificationStore = useNotificationStore();
        notificationStore.showSystemToast("Giới hạn tần suất", msg);
      } catch {
        // Fallback nếu store chưa khởi tạo
      }
      return Promise.reject(err);
    }

    if (response?.status === 401 && !isAuthCall && !config._retry) {
      config._retry = true;
      try {
        const { data } = await axios.post(`${import.meta.env.VITE_API_URL}/auth/refresh`, {
          refreshToken: localStorage.getItem("refreshToken"),
        });
        const newAccessToken = data.data?.accessToken ?? data.result?.accessToken ?? data.accessToken;
        localStorage.setItem("accessToken", newAccessToken);
        return http(config);
      } catch {
        localStorage.clear();
        location.href = "/login";
      }
    }
    return Promise.reject(err);
  }
);

