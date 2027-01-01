import { useEffect,useState } from "react";
import { Link,useParams } from "react-router-dom";
import { getPost } from "./postApi";
import { meetingInfo,formatCreated } from "./date";
import { errorMessage } from "../../api/axios";
import CommentSection from "../comment/CommentSection";
export default function PostDetail(){
  const {postNo}=useParams();
  const [post,setPost]=useState(null);
  const [error,setError]=useState("");
  const [loading,setLoading]=useState(true);
  useEffect(()=>{
    let active=true;
    // 모임 번호 변경 시 이전 게시글과 오류를 비우고 새 요청을 표시한다.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setLoading(true);setError("");setPost(null);
    getPost(postNo).then(data=>{if(active)setPost(data);}).catch(e=>{if(active)setError(errorMessage(e,"모임 공지를 불러오지 못했습니다."));})
      .finally(()=>{if(active)setLoading(false);});return()=>{active=false;};
  },[postNo]);
  if(loading)return <section className="container page">불러오는 중입니다.</section>;
  if(error||!post)return <section className="container page"><p className="error">{error||"존재하지 않는 모임입니다."}</p><Link to="/posts">목록으로</Link></section>;
  const d=meetingInfo(post.meetingDate);
  return <section className="container page"><Link className="back" to="/posts">← 모임 공지 목록</Link>
    <div className="detail-grid">
      <article className="panel post-detail"><h1>{post.postTitle}</h1><p className="muted">작성일 {formatCreated(post.createdAt)}</p>
        <dl className="meeting-info"><dt>모임 날짜</dt><dd>{d.date}</dd><dt>모임 시간</dt><dd>{d.time}</dd><dt>모임 장소</dt><dd>{post.meetingLocation}</dd></dl>
        <h2>모임 안내</h2><p className="post-body">{post.postContent}</p>
      </article>
      <CommentSection key={postNo} postNo={postNo}/>
    </div>
  </section>;
}
