import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import { login as requestLogin } from "./memberApi";
import { errorMessage } from "../../api/axios";
export default function Login() {
  const [memberId,setMemberId]=useState("");
  const [memberPwd,setMemberPwd]=useState("");
  const [loading,setLoading]=useState(false);
  const [error,setError]=useState("");
  const {login}=useAuth();
  const location=useLocation(), navigate=useNavigate();
  const from=location.state?.from;
  const destination=typeof from==="string" && /^\/posts\/\d+$/.test(from) ? from : "/";
  const handleSubmit=(e)=>{
    e.preventDefault();setLoading(true);setError("");
    requestLogin({memberId,memberPwd}).then(res=>{
      login(res.data);navigate(destination,{replace:true});
    }).catch(err=>setError(errorMessage(err,"로그인에 실패했습니다."))).finally(()=>setLoading(false));
  };
  return <section className="container page"><div className="panel auth-form"><h1>로그인</h1>
    {location.state?.joined&&<p className="success">회원가입이 완료되었습니다. 로그인해 주세요.</p>}
    <form onSubmit={handleSubmit}>
      <label htmlFor="login-id">아이디</label><input id="login-id" value={memberId} onChange={e=>setMemberId(e.target.value)} autoComplete="username" maxLength={30} required />
      <label htmlFor="login-pw">비밀번호</label><input id="login-pw" type="password" value={memberPwd} onChange={e=>setMemberPwd(e.target.value)} autoComplete="current-password" required maxLength={50}/>
      {error&&<p role="alert" className="error">{error}</p>}
      <button className="button full" disabled={loading}>{loading?"로그인 중…":"로그인"}</button>
    </form><p className="form-foot">아직 회원이 아니신가요? <Link to="/signup" state={{from:destination}}>회원가입</Link></p>
  </div></section>;
}
