import { useEffect,useState } from "react";
import { Link,useLocation } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import { getComments,createComment,updateComment,deleteComment } from "./commentApi";
import { errorMessage } from "../../api/axios";
const labels={Y:"참석",N:"불참",U:"미정"};
export default function CommentSection({postNo}){
  const {user,check}=useAuth();
  const location=useLocation();
  const [data,setData]=useState(null);
  const [attendStatus,setAttendStatus]=useState("");
  const [commentContent,setCommentContent]=useState("");
  const [loading,setLoading]=useState(true);
  const [saving,setSaving]=useState(false);
  const [error,setError]=useState("");
  const [actionError,setActionError]=useState("");
  const [success,setSuccess]=useState("");
  const [refresh,setRefresh]=useState(0);
  const [expanded,setExpanded]=useState(false);
  // 사용자 또는 게시글이 바뀌거나 저장이 성공한 뒤 서버에서 현황을 다시 조회한다.
  useEffect(()=>{
    if(check)return;
    let active=true;
    // 서버 재조회 시작 시 이전 요청의 오류 및 로딩 상태를 초기화한다.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setLoading(true);setError("");
    getComments(postNo).then(result=>{
      if(!active)return;
      setData(result);
      const mine=result.comments.find(c=>c.mine);
      setAttendStatus(mine?.attendStatus||"");
      setCommentContent(mine?.commentContent||"");
    }).catch(e=>{if(active)setError(errorMessage(e,"참여 현황을 불러오지 못했습니다."));})
      .finally(()=>{if(active)setLoading(false);});
    return()=>{active=false;};
  },[postNo,user?.memberId,check,refresh]);

  const mine=user?data?.comments.find(c=>c.mine):null;
  const handleSubmit=e=>{
    e.preventDefault();if(!user||loading||saving)return;
    if(!attendStatus){setActionError("참여 여부를 선택해 주세요.");return;}
    setSaving(true);setActionError("");setSuccess("");
    const dto={attendStatus,commentContent:commentContent.trim()};
    const request=mine?updateComment(mine.commentNo,dto):createComment(postNo,dto);
    request.then(()=>{setSuccess(mine?"참여 의사를 수정했습니다.":"참여 의사를 등록했습니다.");setRefresh(n=>n+1);})
      .catch(e=>setActionError(errorMessage(e,"참여 의사를 저장하지 못했습니다."))).finally(()=>setSaving(false));
  };
  const handleDelete=()=>{
    if(!mine||saving||loading||!window.confirm("등록한 참여 의사를 삭제할까요?"))return;
    setSaving(true);setSuccess("");setActionError("");
    deleteComment(mine.commentNo).then(()=>{setSuccess("참여 의사를 삭제했습니다.");setRefresh(n=>n+1);})
      .catch(e=>setActionError(errorMessage(e,"참여 의사를 삭제하지 못했습니다."))).finally(()=>setSaving(false));
  };
  return <>
    <aside className="panel participation"><h2>모임 참여 현황</h2>
      {loading?<p className="muted">참여 현황 확인 중…</p>:error?<><p role="alert" className="error">{error}</p><button className="secondary" onClick={()=>setRefresh(n=>n+1)}>다시 조회</button></>:
        data&&<><div className="stats" aria-live="polite">
          <div className="stat yes">참석<strong>{data.yesCount}<small>명</small></strong></div>
          <div className="stat no">불참<strong>{data.noCount}<small>명</small></strong></div>
          <div className="stat undecided">미정<strong>{data.undecidedCount}<small>명</small></strong></div>
        </div><div className="participation-form"><h3>나의 참여 의사</h3>
          {!user?<div className="guest"><p>참여 의사를 등록하려면 로그인해 주세요.</p><Link className="button full" to="/login" state={{from:location.pathname}}>로그인</Link></div>:
            <form onSubmit={handleSubmit}>
              {mine&&<p className="muted">현재 등록 상태: {labels[mine.attendStatus]}</p>}
              <fieldset className="choices"><legend>참여 여부</legend>{Object.entries(labels).map(([key,label])=><label key={key} className={attendStatus===key?"selected":""}>
                <input type="radio" name="attendStatus" value={key} checked={attendStatus===key} onChange={e=>setAttendStatus(e.target.value)} required/>{label}</label>)}</fieldset>
              <label htmlFor="comment-content">한마디 (선택)</label><textarea id="comment-content" rows={3} maxLength={200} value={commentContent} onChange={e=>setCommentContent(e.target.value)}/>
              {actionError&&<p role="alert" className="error">{actionError}</p>}
              <button className="button full" disabled={saving||loading}>{saving?"처리 중…":mine?"참여 의사 수정":"참여 의사 등록"}</button>
              {mine&&<button className="secondary full" type="button" disabled={saving||loading} onClick={handleDelete}>내 참여 의사 삭제</button>}
            </form>}
        </div></>}
      {success&&<p className="success" role="status">{success}</p>}
    </aside>
    <section className="panel comment-list"><h2>참여 의사 목록 {!loading&&!error&&data&&<small>{data.comments.length}건</small>}</h2>
      {loading?<p className="muted">불러오는 중입니다.</p>:error?<p className="muted">참여 목록을 불러오지 못했습니다.</p>:data&&<>
        {data.comments.length===0?<p className="muted">아직 등록된 참여 의사가 없습니다.</p>:data.comments.slice(0,expanded?data.comments.length:4).map(c=>
          <div className="comment-row" key={c.commentNo}><div className="avatar" aria-hidden="true">{c.memberName.slice(0,1)}</div>
          <div className="comment-text"><strong>{c.memberName}{c.mine&&user?" (나)":""}</strong>{c.commentContent&&<p>{c.commentContent}</p>}</div><span className={`badge ${c.attendStatus}`}>{labels[c.attendStatus]}</span></div>)}
        {data.comments.length>4&&<button className="secondary full" onClick={()=>setExpanded(v=>!v)}>{expanded?"접기":"참여 의사 목록 더 보기"}</button>}
      </>}
    </section>
  </>;
}
