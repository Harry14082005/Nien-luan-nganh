import { http } from "./http";

export const register = (body) => http.post("/auth/register", body).then((r) => r.data.data ?? r.data.result ?? r.data);
export const login = (body) => http.post("/auth/login", body).then((r) => r.data.data ?? r.data.result ?? r.data);
export const sendAuthOtp = (identifier, purpose) =>
  http.post("/auth/send-otp", { identifier, purpose }).then((r) => r.data.data ?? r.data.result ?? r.data);
export const forgotPassword = (body) =>
  http.post("/auth/forgot-password", body).then((r) => r.data.data ?? r.data.result ?? r.data);
export const refreshToken = (refreshToken) => http.post("/auth/refresh", { refreshToken }).then((r) => r.data.data ?? r.data.result ?? r.data);
export const logout = (refreshToken) => http.post("/auth/logout", { refreshToken });
export const getMe = () => http.get("/users/me").then((r) => r.data.data ?? r.data.result ?? r.data);