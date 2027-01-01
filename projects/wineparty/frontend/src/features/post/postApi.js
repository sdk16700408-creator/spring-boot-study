import { api } from "../../api/axios";
export const getPosts = () => api.get("/api/posts").then(res=>res.data.data);
export const getPost = (postNo) => api.get(`/api/posts/${postNo}`).then(res=>res.data.data);
