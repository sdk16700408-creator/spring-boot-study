import { Link, NavLink, useNavigate } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
export default function Header() {
  const {user,logout,check}=useAuth();
  const navigate=useNavigate();
  return <header className="site-header"><nav className="container nav">
    <Link className="brand" to="/">즐거운 와인파티</Link>
    <NavLink className="nav-link" to="/posts">모임 공지</NavLink>
    <div className="auth-nav">
      {check ? <span className="muted">확인 중…</span> : user ?
        <><span>{user.memberName}님</span><button className="secondary" onClick={()=>{logout();navigate("/");}}>로그아웃</button></> :
        <><Link className="nav-link" to="/login">로그인</Link><Link className="button" to="/signup">회원가입</Link></>}
    </div>
  </nav></header>;
}
