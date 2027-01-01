import { useState } from "react";
import { Link,useLocation,useNavigate } from "react-router-dom";
import { signUp } from "./memberApi";
import { errorMessage } from "../../api/axios";
export default function SignUp(){
  const [memberId,setMemberId]=useState("");
  const [memberPwd,setMemberPwd]=useState("");
  const [memberName,setMemberName]=useState("");
  const [loading,setLoading]=useState(false);
  const [error,setError]=useState("");
  const navigate=useNavigate(), location=useLocation();
  const handleSubmit=e=>{
    e.preventDefault();setError("");setLoading(true);
    signUp({memberId,memberPwd,memberName}).then(()=>navigate("/login",{replace:true,state:{joined:true,from:location.state?.from}}))
      .catch(err=>setError(errorMessage(err,"회원가입에 실패했습니다."))).finally(()=>setLoading(false));
  };
  return <section className="container page"><div className="panel auth-form"><h1>회원가입</h1>
    <form onSubmit={handleSubmit}>
      <label htmlFor="join-id">아이디</label><input id="join-id" autoComplete="username" value={memberId} onChange={e=>setMemberId(e.target.value)} required minLength={4} maxLength={30} pattern="[A-Za-z0-9_]{4,30}" placeholder="영문, 숫자, 밑줄 4~30자"/>
      <label htmlFor="join-pw">비밀번호</label><input id="join-pw" type="password" autoComplete="new-password" value={memberPwd} onChange={e=>setMemberPwd(e.target.value)} minLength={4} maxLength={50} required />
      <label htmlFor="join-name">이름 (닉네임)</label><input id="join-name" value={memberName} onChange={e=>setMemberName(e.target.value)} maxLength={20} required />
      {error&&<p role="alert" className="error">{error}</p>}
      <button className="button full" disabled={loading}>{loading?"가입 중…":"가입하기"}</button>
    </form><p className="form-foot">이미 회원인가요? <Link to="/login" state={{from:location.state?.from}}>로그인</Link></p>
  </div></section>;
}
