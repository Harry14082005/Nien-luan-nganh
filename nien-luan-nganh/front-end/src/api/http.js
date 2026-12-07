import axios from "axios";
import { refreshAccessToken } from "@/services/tokenService";

// Cau noi goi REST
export const http = axios.create({ baseURL: import.meta.env.VITE_API_URL || "/api/v1" });

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem("accessToken");
  if (token) cfg.headers.Authorization = `Bearer ${token}`;
  return cfg;
});

http.interceptors.response.use(
  (res) => res,
  async (err) => {
    const { response, config } = err;
    const isAuthCall =
      config?.url?.includes("/auth/login") ||
      config?.url?.includes("/auth/refresh") ||
      config?.url?.includes("/auth/register");

    // Xử lý lỗi khóa / vượt hạn mức AI (1060: bị khóa AI, 1061: hết hạn mức ngày, 1062: hết ngân sách hệ thống)
    const errCode = Number(response?.data?.code);
    if ([1060, 1061, 1062].includes(errCode)) {
      const msg = response?.data?.message || "Bạn không thể sử dụng tính năng AI lúc này";
      try {
        const { useNotificationStore } = await import("@/stores/notification");
        const notificationStore = useNotificationStore();
        notificationStore.showSystemToast("Hạn mức AI", msg);
      } catch {
        // Fallback nếu store chưa khởi tạo
      }
      return Promise.reject(err);
    }

    // 1. Xử lý tức thì khi tài khoản bị Admin khóa (403 USER_BANNED)
    if (
      response?.status === 403 &&
      ![1060, 1061, 1062].includes(errCode) &&
      (response?.data?.code === 1015 ||
        String(response?.data?.message || "").toLowerCase().includes("khóa") ||
        String(response?.data || "").includes("USER_BANNED"))
    ) {
      if (!window.__isBannedHandling) {
        window.__isBannedHandling = true;
        try {
          localStorage.clear();
          sessionStorage.clear();
        } catch { }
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
        // Tận dụng Promise Mutex trong tokenService để gom mọi request 401 đồng thời thành 1 lần gọi /auth/refresh
        const newAccessToken = await refreshAccessToken();
        if (newAccessToken) {
          config.headers.Authorization = `Bearer ${newAccessToken}`;
          return http(config);
        }
      } catch (refreshErr) {
        return Promise.reject(refreshErr);
      }
    }

    return Promise.reject(err);
  }
);

