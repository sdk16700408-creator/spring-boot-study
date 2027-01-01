import { Routes, Route, Link } from "react-router-dom";
import Layout from "./components/layout/Layout";
import Home from "./features/post/Home";
import PostList from "./features/post/PostList";
import PostDetail from "./features/post/PostDetail";
import Login from "./features/member/Login";
import SignUp from "./features/member/SignUp";
export default function App() {
  return (
    <Routes><Route element={<Layout />}>
      <Route path="/" element={<Home />} />
      <Route path="/posts" element={<PostList />} />
      <Route path="/posts/:postNo" element={<PostDetail />} />
      <Route path="/login" element={<Login />} />
      <Route path="/signup" element={<SignUp />} />
      <Route path="*" element={<section className="page"><h1>페이지를 찾을 수 없습니다.</h1><Link to="/">홈으로</Link></section>} />
    </Route></Routes>
  );
}
