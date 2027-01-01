import { Link } from "react-router-dom";
import { meetingInfo } from "./date";
export default function PostCard({post}){
  const date=meetingInfo(post.meetingDate);
  return <Link to={`/posts/${post.postNo}`} className="post-card">
    <span className="date-text">{date.shortDate} {date.day}</span>
    <h3>{post.postTitle}</h3><p>{date.time}</p><p>{post.meetingLocation}</p>
    <span className="card-end" aria-hidden="true">→</span>
  </Link>;
}
