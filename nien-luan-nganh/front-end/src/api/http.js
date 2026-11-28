import axios from "axios";
import { refreshAccessToken } from "@/services/tokenService";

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
    const isAuthCall =
      config?.url?.includes("/auth/login") ||
      config?.url?.includes("/auth/refresh") ||
      config?.url?.includes("/auth/register");

    // Khi nhận lỗi 401 và không phải là request auth hoặc retry -> Gọi refreshAccessToken từ tokenService
    if (response?.status === 401 && !isAuthCall && !config?._retry) {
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

