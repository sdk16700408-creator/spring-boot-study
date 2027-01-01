import { useEffect,useState } from "react";
import { Link } from "react-router-dom";
import { getPosts } from "./postApi";
import PostCard from "./PostCard";
import { errorMessage } from "../../api/axios";
import hero from "../../assets/wine-hero.jpg";
export default function Home(){
  const [posts,setPosts]=useState([]);
  const [loading,setLoading]=useState(true);
  const [error,setError]=useState("");
  useEffect(()=>{let active=true;getPosts().then(data=>{if(active)setPosts(data);})
    .catch(e=>{if(active)setError(errorMessage(e,"모임 공지를 불러오지 못했습니다."));})
    .finally(()=>{if(active)setLoading(false);});return()=>{active=false;};},[]);
  return <>
    <section className="hero" style={{backgroundImage:`linear-gradient(90deg,rgba(35,18,25,.94),rgba(35,18,25,.30)),url(${hero})`}}>
      <div className="container hero-inner"><h1>좋은 와인, 좋은 사람.<br/>함께하는 즐거운 시간.</h1>
      <p>와인 모임 일정을 확인하고 참여 의사를 남겨 보세요.</p><Link className="hero-button" to="/posts">모임 공지 보러가기 →</Link></div>
    </section>
    <section className="container recent"><h2>최근 모임 공지</h2>
      {loading?<p>불러오는 중입니다.</p>: error?<p className="error" role="alert">{error}</p>:posts.length===0?<p>등록된 모임 공지가 없습니다.</p>:
      <div className="post-grid">{posts.slice(0,3).map(post=><PostCard key={post.postNo} post={post}/>)}</div>}
    </section></>;
}
