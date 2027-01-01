// Oracle DATE에서 반환되는 LocalDateTime은 시간대 없는 모임 현지 시간을 의미한다.
const weekdays=["일","월","화","수","목","금","토"];
export function meetingInfo(value) {
  if (!value) return {date:"",shortDate:"",day:"",time:""};
  const match=value.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/);
  if (!match) return {date:value,shortDate:value,day:"",time:""};
  const [,y,m,d,h,min]=match, hour=Number(h);
  const day=weekdays[new Date(Number(y),Number(m)-1,Number(d)).getDay()]+"요일";
  return {date:`${y}년 ${Number(m)}월 ${Number(d)}일 ${day}`,shortDate:`${m}.${d}`,day,
    time:`${hour>=12?"오후":"오전"} ${hour%12||12}시${min==="00"?"":` ${Number(min)}분`}`};
}
export const formatCreated = value => value?.slice(0,10).replaceAll("-",".") || "";
