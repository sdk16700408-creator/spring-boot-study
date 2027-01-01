import { useEffect,useState } from "react";
import { Link } from "react-router-dom";
import { getPosts } from "./postApi";
import { meetingInfo } from "./date";
import { errorMessage } from "../../api/axios";
export default function PostList(){
  const [posts,setPosts]=useState([]);
  const [loading,setLoading]=useState(true);
  const [error,setError]=useState("");
  useEffect(()=>{let active=true;getPosts().then(data=>{if(active)setPosts(data);})
    .catch(e=>{if(active)setError(errorMessage(e,"모임 공지를 불러오지 못했습니다."));})
    .finally(()=>{if(active)setLoading(false);});return()=>{active=false;};},[]);
  return <section className="container page"><h1>모임 공지</h1>
    {loading?<p>불러오는 중입니다.</p>:error?<p className="error" role="alert">{error}</p>:<><p className="muted">전체 {posts.length}건</p>
    <div className="post-list">{posts.length===0&&<p>등록된 모임 공지가 없습니다.</p>}{posts.map(post=>{
      const d=meetingInfo(post.meetingDate);return <Link key={post.postNo} to={`/posts/${post.postNo}`} className="post-row">
        <div className="date-block"><strong>{d.shortDate}</strong><span>{d.day}</span></div>
        <div className="post-row-content"><h3>{post.postTitle}</h3><p>{d.time}</p><p>{post.meetingLocation}</p></div><span className="arrow" aria-hidden="true">→</span>
      </Link>;})}</div></>}
  </section>;
}
