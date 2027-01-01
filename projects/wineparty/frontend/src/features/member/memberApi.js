import { api } from "../../api/axios";
export const signUp = (member) => api.post("/api/members", member);
export const login = (member) => api.post("/api/auth/login", member);
export const getMe = () => api.get("/api/members/me");
