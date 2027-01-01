import axios from "axios";
const API_URL = import.meta.env.VITE_API_URL || "http://localhost:8000";
export const api = axios.create({ baseURL: API_URL });
api.interceptors.request.use((config) => {
  const token = localStorage.getItem("accessToken");
  // 로그인/가입에는 이전 토큰을 첨부할 필요가 없다.
  const publicPost = config.method === "get" && /^\/api\/posts(?:\/\d+)?$/.test(config.url);
  if (token && !publicPost && !(config.method === "post" && ["/api/auth/login","/api/members"].includes(config.url))) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});
api.interceptors.response.use((res) => res, (error) => {
  // 로그인 실패 자체가 아닌, 기존 인증이 만료된 경우에만 로그인 상태를 초기화한다.
  if (error.response?.status === 401 && error.config?.headers?.Authorization) {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("refreshToken");
    window.dispatchEvent(new Event("wineparty:auth-expired"));
  }
  return Promise.reject(error);
});
export const errorMessage = (err, fallback = "요청을 처리하지 못했습니다.") =>
  err.response?.data?.msg || err.response?.data?.message || fallback;
