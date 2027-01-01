import { api } from "../../api/axios";
export const getComments = (postNo) => api.get(`/api/posts/${postNo}/comments`).then(res=>res.data.data);
export const createComment = (postNo,comment) => api.post(`/api/posts/${postNo}/comments`,comment);
export const updateComment = (commentNo,comment) => api.put(`/api/comments/${commentNo}`,comment);
export const deleteComment = (commentNo) => api.delete(`/api/comments/${commentNo}`);
