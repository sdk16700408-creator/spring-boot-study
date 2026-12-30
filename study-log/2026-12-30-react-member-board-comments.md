# 2026.12.30 - React 회원 관리, 게시판 페이징·상세 조회·댓글·삭제

어제 만든 AuthContext와 Axios 인터셉터를 바탕으로 오늘은 기존 Spring Boot 회원·게시판·댓글 API를 React 화면과 연결했다. 오전에는 비밀번호 변경, 회원 탈퇴와 라우팅을 다뤘고 오후에는 목록 조회부터 댓글 작성, 게시글 삭제까지 진행했다. 특히 서버에 데이터가 저장되는 것과 화면에 새 데이터가 표시되는 것이 별개의 일이라는 점을 실습을 통해 다시 확인했다.

이 기록은 수업 중 작성한 코드와 직접 확인한 화면을 기준으로 정리했다. 설명을 위한 예시와 아직 보완하지 않은 부분은 별도로 표시했다.

- [이전 수업 — React 회원가입·JWT 로그인과 인증 상태 관리](2026-12-29-react-jwt-auth-context.md)
- [백엔드 게시판 작성·업로드·페이징](2026-12-24-board-upload-pagination.md)
- [백엔드 게시글 수정·삭제와 댓글 API](2026-12-28-board-update-delete-comments.md)

## 1. 오전 — 회원 관리 화면과 라우팅

어제 구현한 회원가입, 로그인, 마이페이지에 비밀번호 변경과 회원 탈퇴 화면을 추가했다. 로그인 여부를 Header에서 확인해서 회원 메뉴와 비회원 메뉴를 구분하고, 인증이 필요한 경로는 PrivateRoute 내부에 배치했다. 경로가 존재하지 않을 때 보여 줄 NotFound 컴포넌트도 만들었다.

```jsx
<Routes>
  <Route element={<Layout />}>
    <Route path="/" element={<div style={{ height: "400px" }}>메인페이지</div>} />
    <Route path="/boards" element={<BoardList />} />
    <Route path="/boards/:boardNo" element={<BoardDetail />} />
    <Route path="/login" element={<Login />} />
    <Route path="/signup" element={<SignUp />} />

    <Route element={<PrivateRoute />}>
      <Route path="/mypage" element={<MyPage />} />
      <Route path="/password" element={<ChangePassword />} />
      <Route path="/delete" element={<DeleteAccount />} />
    </Route>
    <Route path="*" element={<NotFound />} />
  </Route>
</Routes>
```

NotFound를 연결할 때 파일명을 `NotFound..jsx`로 만들어서 import 경로를 찾지 못하는 오류가 났다. 파일명과 default import를 확인하고 수정했다. Header에서는 기존 조건부 렌더링과 새 조건을 함께 남겨 메뉴가 중복되기도 했다. 최종적으로 인증 확인 중이 아닐 때 user 상태에 맞춰 메뉴 하나만 표시하도록 했다.

로그인 버튼에 직접 `onClick={() => navi("/")}`를 연결하면 API 성공 여부와 관계없이 화면을 이동할 수 있다. 로그인 요청이 성공한 뒤 Context의 login을 실행하고 이동하도록 순서를 수정했다.

### 회원 API 함수

API 호출은 화면 코드가 아니라 기능별 API 모듈에 모아 두었다. 아래는 오늘 추가한 두 함수다.

```js
import { api } from "../../api/axios";

export const changePassword = (passwords) =>
  api.patch("/api/members", passwords);

export const deleteAccount = (password) =>
  api.delete("/api/members", { data: { password } });
```

Axios의 POST/PATCH는 두 번째 인자가 요청 body다. DELETE의 두 번째 인자는 설정 객체이므로 body를 전달하려면 data 속성에 담아야 한다. API 함수는 공통 api 인스턴스를 사용하고, 인증 헤더 처리는 요청 인터셉터에 맡긴다.

### 비밀번호 변경

현재 비밀번호와 변경할 비밀번호를 각각 State에 저장하고 form 제출 시 요청한다. 요청 중에는 버튼을 비활성화하고 성공·실패 메시지를 나누어 표시했다. 성공 시에는 입력값을 초기화했다.

```jsx
const [memberPwd, setMemberPwd] = useState("");
const [updatePwd, setUpdatePwd] = useState("");
const [loading, setLoading] = useState(false);
const [message, setMessage] = useState("");
const [done, setDone] = useState("");

const handleSubmit = (e) => {
  e.preventDefault();
  setLoading(true);
  changePassword({ memberPwd, updatePwd })
    .then(() => {
      setMemberPwd("");
      setUpdatePwd("");
      setMessage("");
      setDone("비밀번호를 변경했습니다.");
    })
    .catch((err) => {
      setMessage(err.response.data.msg ?? "비밀번호 변경에 실패했습니다.");
      setDone("");
    })
    .finally(() => setLoading(false));
};

useEffect(() => {
  if (!done) return;
  const timer = setTimeout(() => setDone(""), 2000);
  return () => clearTimeout(timer);
}, [done]);
```

위 코드는 수업에서 확인한 처리 흐름을 모아 정리한 발췌다. `setTimeout`은 성공 안내를 잠시 보여 주기 위해 사용했고, Effect의 cleanup을 통해 타이머를 정리하는 방법도 배웠다. 실제 오류 응답의 속성명이 msg인지 message인지는 서버 응답 계약을 확인해야 한다. 네트워크 장애에서는 err.response가 없을 수 있다.

### 회원 탈퇴

```jsx
const handleSubmit = (e) => {
  e.preventDefault();
  if (!confirm("정말 탈퇴하시겠습니까?")) return;
  setLoading(true);

  deleteAccount(password)
    .then(() => {
      localStorage.removeItem("accessToken");
      localStorage.removeItem("refreshToken");
      window.location.replace("/");
    })
    .catch((err) => {
      setLoading(false);
      setMessage(err.response.data.msg);
    });
};

if (loading) {
  return <h1>회원 탈퇴 중입니다... 잠시만 기다려 주세요...</h1>;
}
```

탈퇴 여부를 confirm으로 다시 확인하고, 요청 중에는 기존 화면 대신 안내 문구를 반환했다. 성공하면 토큰 두 개를 지우고 메인 페이지로 이동하게 했다. `window.location.replace("/")`는 브라우저의 문서를 다시 로드하고 현재 방문 기록을 대체하는 동작이다. React Router의 navigate와 달리 React 메모리의 Context도 다시 초기화된다. 탈퇴 진행 화면은 확인했지만 최종 DB 상태까지 확인한 기록은 남아 있지 않다.

## 2. 오전 — JWT 인증과 State를 다시 이해하기

비밀번호 변경 요청에 아이디를 보내지 않는데 서버는 어떤 회원의 비밀번호를 바꾸는지 궁금했다. 지난 시간에 배운 Axios 인터셉터와 Spring Security를 연결해서 생각해 봤다.

```text
ChangePassword → memberApi → 공통 Axios 인스턴스
    → 요청 인터셉터: localStorage의 accessToken을 Authorization에 첨부
    → PATCH /api/members (현재 비밀번호, 변경 비밀번호)
    → Spring Security 필터 체인 / JWT 검증
    → 인증 객체를 SecurityContext에 저장
    → DispatcherServlet → Controller → Service → Mapper → DB
    → 결과 응답 → then / catch / finally → State 변경 → 화면 갱신
```

서버는 신뢰할 수 없는 요청 body의 작성자 아이디를 그대로 이용하는 것이 아니라 서명과 만료 등을 검증한 JWT에 근거해 현재 사용자를 식별해야 한다. 기존 수업의 UserDetails, UserDetailsService, Authentication, SecurityContext와 @AuthenticationPrincipal이 이 흐름에서 어떤 역할을 하는지 복습했다. 위의 흐름은 개념 정리이며 오늘 실제 백엔드 소스를 새로 검증한 것은 아니다. CORS preflight(OPTIONS)는 필요한 교차 출처 요청에 한해 발생한다.

### 데이터가 어디에 저장되는가

| 저장 위치 | 내용 | 새로고침 이후 |
| --- | --- | --- |
| Oracle DB | 회원, 게시글, 댓글 | 데이터 유지 |
| localStorage | 실습용 accessToken, refreshToken | 유지 |
| URL | 현재 게시글 번호와 경로 | 현재 주소 유지 |
| AuthContext | React에서 공유하는 user, check | 초기화 후 getMe로 복원 |
| 컴포넌트 State | 입력값, 목록, 로딩, 메시지 | 초기화 |

localStorage에 토큰이 있다는 것만으로 React 화면이 바뀌는 것은 아니다. State를 변경하면 React는 그 값에 맞는 화면을 다시 계산한다. 같은 값으로 갱신하면 렌더링을 생략할 수도 있다. State뿐만 아니라 Props와 Context도 렌더링에 영향을 준다. 렌더링과 브라우저 전체 새로고침은 구분해야 한다.

## 3. 오후 — 게시글 목록 조회

공개 게시판 경로 /boards에 BoardList를 연결했다. 로그인 여부에 상관없이 목록을 볼 수 있고, 로그인 상태일 때만 게시글 쓰기 버튼을 보여 주었다. 오늘은 이 버튼의 작성 기능이나 페이지 이동은 연결하지 않았다.

처음에는 BoardList에서 Axios로 직접 서버를 호출해 응답을 콘솔에 찍어 봤다. 이후 API 모듈로 분리했고 res 전체가 아니라 res.data를 반환하게 했다. 화살표 함수 본문에 중괄호를 쓰면 return을 직접 작성해야 하는 차이도 확인했다.

```js
// src/features/board/boardApi.js — 오늘의 최종 API
import { api } from "../../api/axios";

// GET /api/boards?page=0
export const getBoards = (page) =>
  api.get("/api/boards", { params: { page } }).then((res) => res.data);

// GET /api/boards/4
export const getBoard = (boardNo) =>
  api.get(`/api/boards/${boardNo}`).then((res) => res.data);

// DELETE /api/boards/4
export const deleteBoard = (boardNo) =>
  api.delete(`/api/boards/${boardNo}`);
```

목록은 객체 배열이므로 map을 이용해 행을 만든다. key에는 각 게시글의 고유 번호 boardNo를 사용한다. boardsNo라고 잘못 쓴 속성명을 boardNo로 수정했다.

### 날짜 문자열 가공

서버 응답의 ISO 형태 날짜에서 T를 공백으로 바꾸고 분 단위까지 표시하도록 공통 함수로 분리했다.

```js
// src/util/formatDate.js
export const formatDate = (value) => {
  return value.replace("T", " ").slice(0, 16);
};
```

목록에서는 `formatDate(b.createDate).slice(0, 10)`으로 날짜까지만 출력하고 상세와 댓글에서는 분까지 표시했다. 날짜 문자열을 화면에 맞게 자르는 것이지 UTC를 한국 시간으로 변환하는 코드는 아니다. 댓글 시간이 실제 한국 시각보다 9시간 이르게 보였던 부분은 서버 직렬화와 시간대 설정까지 따로 확인할 필요가 있다. DB에서 TO_CHAR로 출력 형태를 지정하는 방법도 설명을 들었지만 적용 여부는 확인하지 못했다.

## 4. 페이징과 더 보기

서버에서 한 페이지당 게시글 5개를 받아왔다. 이후 더 보기 버튼을 누르면 page를 1씩 증가시키고 useEffect의 의존성 배열에 page를 넣어 다음 페이지를 조회했다. 새 배열만 저장하면 기존 글이 사라지기 때문에 spread 문법으로 이전 목록에 새 응답을 붙였다.

```jsx
// src/features/board/BoardList.jsx — 수업 중 마지막 공유본
import { useEffect, useState } from "react";
import { useAuth } from "../../context/AuthContext";
import { getBoards } from "./boardApi";
import { formatDate } from "../../util/formatDate";
import { Link } from "react-router-dom";

const BoardList = () => {
  const { user } = useAuth();
  const [boards, setBoards] = useState([]);
  const [page, setPage] = useState(0);
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(true);
  const [hasMore, setHasMore] = useState(false);

  useEffect(() => {
    getBoards(page)
      .then((res) => {
        setBoards(res);
        setBoards([...boards, ...res]);
        setHasMore(res.length === 5);
      })
      .catch((err) => {
        setMessage(err.response.body);
      })
      .finally(() => setLoading(false));
  }, [page]);

  if (loading) return <p>게시글을 불러오는 중입니다...</p>;

  const handleMore = () => {
    setLoading(true);
    setPage((page) => page + 1);
  };

  return (
    <>
      <h1>게시판</h1>
      <p>어서오세요~~ 게시글을 작성 해보세요~~</p>
      {user && <p><button>게시글 쓰기</button></p>}
      {boards.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>번호</th><th>제목</th><th>작성자</th><th>작성일</th>
            </tr>
          </thead>
          <tbody>
            {boards.map((b) => (
              <tr key={b.boardNo}>
                <td>{b.boardNo}</td>
                <td><Link to={`/boards/${b.boardNo}`}>{b.boardTitle}</Link></td>
                <td>{b.boardWriter}</td>
                <td>{formatDate(b.createDate).slice(0, 10)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {hasMore && (
        <p><button onClick={handleMore} disabled={loading}>더 보기</button></p>
      )}
    </>
  );
};
export default BoardList;
```

위 코드는 중복된 setBoards와 오류 처리까지 당시 공유한 상태를 남긴 것이다. 선생님 화면에는 첫 번째 setBoards(res)가 빠져 있었다. 복습할 때는 아래처럼 함수형 갱신을 쓰는 것이 더 안전하다.

```jsx
setBoards((prev) => [...prev, ...res]);
```

예를 들어 page 0에서 5개를 받은 뒤 page 1에서 5개가 오면 10개가 된다. Network에서 page=0부터 page=4까지 응답 200을 확인했다.

- hasMore는 응답 5개를 받았을 때 다음 페이지가 있을 가능성을 판단하는 방식이다. 마지막 페이지가 정확히 5개라면 빈 페이지를 한 번 더 요청할 수 있다. 서버가 hasNext 또는 totalCount를 반환하면 더 정확하게 처리할 수 있다.
- 현재 loading 초기 반환 때문에 더 보기를 누를 때 기존 테이블도 잠시 사라진다. 초기 로딩과 추가 로딩을 구분하면 이전 목록을 유지할 수 있다.
- err.response.body가 아니라 일반 Axios 응답은 err.response.data를 사용한다. 저장한 message도 화면에 연결해야 한다.
- page가 올라간 후 요청에 실패하면 재시도 방식에 따라 페이지가 누락될 수 있다. 별도 취소·순서 제어 등은 추후 보완할 내용이다.
- boards를 의존성에 무조건 추가하면 setBoards가 다시 요청을 발생시키는 구조가 될 수 있다.

### 비동기 요청

선생님이 API 요청 아래에 날짜 가공 console.log를 추가했다. 요청을 먼저 작성했다고 응답을 받을 때까지 다음 코드가 멈추는 것은 아니다.

```js
getBoards(page).then((res) => console.log("서버 응답", res));
console.log("요청 등록 이후 바로 실행");
```

동기적으로 실행되는 아래 로그가 먼저 출력되고, Promise가 완료된 뒤 then 콜백이 실행된다. 네트워크 요청의 응답 순서는 요청 순서와 항상 같지 않기 때문에 오래된 응답이 새 화면을 덮는 상황도 생길 수 있다. 오늘은 이러한 예외가 있을 수 있다는 설명까지 들었고 실제 요청 취소나 race condition 방지는 구현하지 않았다.

## 5. 상세 페이지와 첨부파일 유형별 표시

목록 제목을 Link로 감싸 /boards/3처럼 게시글 번호를 포함한 경로로 이동하게 했다. App에는 /boards/:boardNo를 추가했다. BoardDetail에서 useParams로 boardNo를 받아 API에 넘기며, 주소가 달라지면 useEffect가 다시 실행된다.

board의 초기값은 null이고 응답을 받으면 객체로 저장한다. null인 동안 객체의 속성에 접근하면 오류가 생길 수 있으므로 early return으로 로딩 또는 오류 안내를 먼저 보여 준다. 수업에서 말한 '컷'은 이런 조건부 반환을 뜻했다.

첨부파일은 처음에 모두 img로 보여 주었는데 파일 유형에 따라 표시를 다르게 해야 했다. 확장자를 정규표현식 또는 split/pop/toLowerCase로 검사하는 두 방법을 배웠다.

```js
const isImage = (fileUrl) => /\.(jpg|png|gif|webp)$/i.test(fileUrl);

const isImageFile = function (fileUrl) {
  const ext = fileUrl.split(".").pop().toLowerCase();
  return ["jpg", "png", "gif", "webp"].includes(ext);
};
```

두 함수 모두 확장자 검사 예시이며 최종 화면에서는 첫 번째 함수만 호출했다. jpeg는 최종 실습 정규식에 없으므로 확장자 목록에 추가할 수 있다. URL 뒤에 검색 파라미터가 붙거나 확장자가 틀린 경우에는 단순 문자열 검사만으로 실제 파일 유형을 확인할 수 없다.

일부 게시글의 이미지가 깨져 alt 문구만 나왔다. Network에서 게시글 상세 API는 200이었는데 JPG 파일 요청은 `net::ERR_BLOCKED_BY_ORB`로 실패했다. 선생님 화면에서도 문제가 있었고 원본 파일 저장에 관한 설명을 들었다. 이후 3번 글의 이미지는 200 응답으로 정상 표시됐다. 따라서 상세 객체 조회와 이미지 요청은 분리해서 확인해야 한다. ORB 오류의 정확한 원인은 실제 파일 위치, 응답 Status, Content-Type과 Response를 확인하기 전에는 단정할 수 없다.

## 6. 댓글 조회 — 부모가 자식에게 Props 전달

댓글의 기능은 features/comment로 분리했다. BoardDetail이 boardNo를 CommentSection의 props로 넘기고, CommentSection은 전달받은 번호로 댓글을 조회한다. 댓글 기능이 많아지면 CommentList, CommentItem, CommentForm 등으로 더 나눌 수 있지만 오늘은 CommentSection 하나에서 처리했다.

```jsx
<CommentSection boardNo={boardNo} />
```

```js
// src/features/comment/commentApi.js
import { api } from "../../api/axios";

export const getComments = (boardNo) =>
  api.get("/api/comments", { params: { boardNo } }).then((res) => res.data);

export const createComment = (comment) =>
  api.post("/api/comments", comment);
```

CommentController가 게시글 번호를 요청 파라미터로 받기 때문에 GET /api/comments?boardNo=3 형태로 전달한다. 댓글 테이블의 REF_BOARD_NO는 게시글과의 관계를 나타낸다. DB에서 3번 게시글의 댓글 6개, 4번 게시글의 댓글 2개를 확인했다.

### 화면이 하얗게 나왔던 문제

처음 commentApi.js에서 api를 import하지 않은 상태로 사용했다. `import { api } from "../../api/axios";`를 추가하니 상세 화면과 댓글 개수가 정상적으로 나왔다. api가 정의되지 않은 상태라면 요청 이전에 ReferenceError가 발생하고 Promise 체인까지 도달하지 못할 수 있다. 당시 콘솔의 정확한 오류 문구는 별도로 확인하지 않았다. 작성 중 .err()라고 쓴 부분도 .catch()로 수정했다.

### 댓글 6개라고 나오는데 내용이 없던 문제

Network GET 응답은 200이었고 comments.length는 6이었다. DB와 API 호출에는 문제가 없었는데 아래 map 콜백에서 JSX를 반환하지 않았다.

```jsx
// 잘못 작성한 형태
{comments.map((c) => {
  <article><p>{c.commentContent}</p></article>;
})}
```

중괄호 함수 본문에는 return을 써야 한다. 소괄호와 암시적 반환을 사용해서 수정했다.

```jsx
{comments.map((c) => (
  <article key={c.commentNo}>
    <h3>{c.commentWriter}</h3>
    <p>{c.commentContent}</p>
    <small>{formatDate(c.createDate)}</small>
  </article>
))}
```

수정 후 댓글 작성자와 내용, 일시가 정상 출력되는 것을 확인했다. 이후 마지막 공유 코드에서는 h3에 commentNo를 표시했는데 작성자 이름을 표시하려면 commentWriter를 사용해야 한다. key에는 댓글 번호를 계속 사용한다.

## 7. 댓글 작성 — 로그인 조건, controlled input, POST 후 목록 갱신

useAuth로 user를 확인하고 로그인한 사용자에게만 댓글 쓰기 form을 보여 주었다. 비로그인 사용자에게는 로그인 경로를 안내한다. commentContent를 value/onChange로 연결하여 controlled input으로 만들고, loading으로 요청 중 제출 버튼을 막는다.

처음에는 POST /api/comments가 201로 성공했고 새로고침 후 댓글 개수가 6개에서 7개, 다시 8개로 증가했다. 그러나 POST 성공 직후 화면의 기존 comments 배열은 바뀌지 않았다. 입력창을 비워 주는 setCommentContent만 추가해도 목록은 갱신되지 않는다.

그래서 오늘은 flag라는 Boolean State를 추가하고, 저장에 성공했을 때 true/false를 반전시켜 Effect를 다시 실행하는 방법을 배웠다.

```jsx
// src/features/comment/CommentSection.jsx — 수업 마지막 공유본
import { useEffect, useState } from "react";
import { createComment, getComments } from "./commentApi";
import { formatDate } from "../../util/formatDate";
import { useAuth } from "../../context/AuthContext";
import { Link } from "react-router-dom";

const CommentSection = ({ boardNo }) => {
  const { user } = useAuth();
  const [comments, setComments] = useState([]);
  const [commentContent, setCommentContent] = useState("");
  const [loading, setLoading] = useState(false);
  const [flag, setFlag] = useState(false);

  useEffect(() => {
    getComments(boardNo)
      .then((list) => setComments(list))
      .catch((err) => console.log(err.response));
  }, [boardNo, flag]);

  const handleSubmit = (e) => {
    e.preventDefault();
    setLoading(true);

    createComment({ commentContent, refBoardNo: boardNo })
      .then(() => {
        setCommentContent("");
        setFlag((flag) => !flag);
      })
      .catch((err) => console.log(err.response))
      .finally(() => setLoading(false));
  };

  return (
    <>
      <h2>댓글 {comments.length}개</h2>
      {user ? (
        <form onSubmit={handleSubmit}>
          <label htmlFor="commentContent">댓글 작성</label>
          <textarea
            style={{ resize: "none" }}
            id="commentContent"
            rows="3"
            value={commentContent}
            onChange={(e) => setCommentContent(e.target.value)}
          />
          <p><button disabled={loading}>작성하기</button></p>
        </form>
      ) : (
        <p>댓글을 작성하려면 <Link to="/login">로그인</Link>이 필요합니다.</p>
      )}
      <hr />
      {comments.map((c) => (
        <article key={c.commentNo}>
          <h3>{c.commentNo}</h3>
          <p style={{ whiteSpace: "pre-wrap" }}>{c.commentContent}</p>
          <small>{formatDate(c.createDate)}</small>
        </article>
      ))}
    </>
  );
};
export default CommentSection;
```

```text
작성 버튼 → onSubmit → preventDefault
   → POST /api/comments
   → 서버 저장 성공(201)
   → 입력값 초기화
   → flag 반전 → useEffect 재실행
   → GET /api/comments?boardNo=3
   → setComments(최신 목록)
   → 댓글 개수와 목록 재렌더링
```

flag를 반전하면 의존성 값이 달라지고 Effect가 다시 실행된다. flag 자체는 댓글의 데이터가 아니라 갱신을 요청하는 신호다. 새 코드를 적용한 후 8개에서 9개로 증가하고 입력창이 초기화된 화면을 확인했다. 스크린샷만으로 저장 직후 자동 갱신과 별도 새로고침을 완전히 구분하지는 못했으므로 실제 재현 테스트는 복습 항목으로 남긴다.

다른 방법으로는 POST 성공 후 getComments를 직접 호출하거나 서버가 새로 등록된 댓글 객체를 돌려주는 경우 기존 목록에 그 객체를 추가하는 방법이 있다. 예를 들어 아래는 복습용 대안이다.

```js
createComment({ commentContent, refBoardNo: boardNo })
  .then(() => {
    setCommentContent("");
    return getComments(boardNo);
  })
  .then((list) => setComments(list))
  .catch((err) => console.log(err.response))
  .finally(() => setLoading(false));
```

이 대안은 GET까지 완료된 뒤 finally를 실행한다. 현재 수업 flag 방식의 loading은 POST 체인이 완료되면 해제되므로 댓글 재조회 완료까지 기다린다는 보장은 없다. 댓글 공백·길이 검증, 실패 안내, 중복 제출 방지 강화도 복습할 부분이다.

## 8. 마지막 — 본인 게시글 삭제

상세 화면에서 게시글 작성자와 현재 로그인 사용자의 아이디를 비교했다. 본인 글일 때만 삭제 버튼을 보여 주고, confirm에서 취소하면 삭제 API를 호출하지 않는다.

```jsx
// src/features/board/BoardDetail.jsx — 마지막 수업 공유본
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { deleteBoard, getBoard } from "./boardApi";
import { formatDate } from "../../util/formatDate";
import CommentSection from "../comment/CommentSection";
import { useAuth } from "../../context/AuthContext";

const isImage = (fileUrl) => /\.(jpg|png|gif|webp)$/i.test(fileUrl);

const isImageFile = function (fileUrl) {
  const ext = fileUrl.split(".").pop().toLowerCase();
  return ["jpg", "png", "gif", "webp"].includes(ext);
};

const BoardDetail = () => {
  const { boardNo } = useParams();
  const [board, setBoard] = useState(null);
  const [message, setMessage] = useState("");
  const { user } = useAuth();
  const navi = useNavigate();

  useEffect(() => {
    getBoard(boardNo)
      .then((res) => setBoard(res))
      .catch((err) => setMessage(err.response.data.message));
  }, [boardNo]);

  if (board === null) {
    return (
      <>
        {message ? <p>{message}</p> : <p>게시글을 불러오는 중 입니다...</p>}
        <p><Link to="/boards">목록으로 돌아가기</Link></p>
      </>
    );
  }

  const isMine = board.boardWriter === user?.memberId;

  const handleDelete = () => {
    if (!confirm("이 글을 삭제하시겠습니까?")) return;

    setBoard({
      boardTitle: "게시글을 삭제 중입니다.",
      boardContent: "잠시만 기다려주세요...",
      boardWriter: "메롱",
      createDate: "언제 지워질지 모르겠지??",
    });

    deleteBoard(boardNo)
      .then(() => navi("/boards"))
      .catch((err) => setMessage(err.response.data.msg));
  };

  return (
    <>
      <h1>{board.boardTitle}</h1>
      <p>작성자: {board.boardWriter} / 작성일: {formatDate(board.createDate)}</p>
      {board.fileUrl && isImage(board.fileUrl) && (
        <figure><img src={board.fileUrl} alt="첨부 이미지" /></figure>
      )}
      {board.fileUrl && !isImage(board.fileUrl) && (
        <figure><a href={board.fileUrl}>첨부파일열기</a></figure>
      )}
      <p style={{ whiteSpace: "pre-line" }}>{board.boardContent}</p>
      <p><Link to="/boards">목록으로 돌아가기</Link></p>
      {isMine && (
        <p><button type="reset" onClick={handleDelete}>삭제</button></p>
      )}
      <CommentSection boardNo={boardNo} />
    </>
  );
};
export default BoardDetail;
```

삭제 진행 화면을 만들려고 setBoard에 제목과 내용만 전달하는 실습을 했다. 그런데 useState의 setter는 객체를 부분 수정하는 것이 아니라 객체 전체를 교체한다. createDate가 없어지면 formatDate(undefined)에서 replace 호출 오류가 생길 수 있다. 선생님은 임시 작성자와 날짜 문자열을 추가해 해당 오류를 피하고 화면을 전환하는 예시를 보여 주셨다.

이후 DELETE API가 성공하면 /boards로 이동한다. 목록 컴포넌트가 새로 마운트되면서 useEffect로 게시글을 다시 조회하므로 별도 flag를 추가할 필요가 없다.

다만 UI의 isMine만으로 다른 사용자의 삭제 요청을 막을 수는 없다. 버튼을 숨겨도 API를 직접 호출할 수 있으므로 기존 백엔드의 작성자 권한 확인이 반드시 필요하다. 댓글 삭제는 오늘 만든 기능이 아니다. 게시글과 관련 댓글의 삭제 방식은 백엔드 정책에 따른다.

### 복습용 개선안 — 삭제 중 상태를 별도로 관리하기

기존 board를 임시 객체로 덮어쓰면 삭제 실패 시 원래 데이터를 잃고, setMessage를 실행하더라도 board가 null일 때만 메시지를 보여 주므로 실제로 오류가 보이지 않는다. 별도의 deleting State를 두는 것이 더 명확하다. 아래는 **수업에서 구현한 최종본이 아닌 보완 제안**이다.

```jsx
// 모든 훅을 early return보다 앞에 선언
const [deleting, setDeleting] = useState(false);

// 기존 board를 유지한 상태로 요청 처리
const handleDelete = () => {
  if (deleting || !confirm("이 글을 삭제하시겠습니까?")) return;
  setDeleting(true);
  setMessage("");
  deleteBoard(boardNo)
    .then(() => navi("/boards"))
    .catch((err) => {
      setMessage(err.response?.data?.msg ?? "게시글 삭제에 실패했습니다.");
    })
    .finally(() => setDeleting(false));
};

// JSX에서 message를 표시하고 삭제 버튼의 disabled에 deleting 연결
```

오늘 작성한 실제 삭제 처리 코드까지는 확인했다. DELETE 응답과 목록에서 글이 사라지는지, 다른 사용자가 직접 삭제 API를 호출했을 때 서버가 거부하는지에 대한 테스트 결과는 아직 확인하지 않았다.

## 9. 기타 오류와 확인 방법

| 현상 | 확인 또는 조치 |
| --- | --- |
| NotFound import 오류 | 파일명에 점이 중복된 부분, export/import 방식 확인 |
| 로그인 메뉴 중복 | Header에 남은 기존 조건부 렌더링 제거 |
| 버튼을 눌러도 예상한 처리가 안 됨 | disabled 철자, onSubmit에 실제 함수가 연결됐는지 확인 |
| API 함수가 결과를 넘기지 않음 | 화살표 함수의 return 확인 |
| 댓글 화면 흰색 | commentApi의 api import 추가, catch 철자 확인 |
| 댓글 수만 표시 | map 콜백에서 JSX 반환, 고유 key 지정 |
| 특정 JPG 깨짐 | 상세 GET과 이미지 요청 구분, ORB 오류의 실제 응답 조사 필요 |
| stylesheet URL 관련 빨간 Issues 배지 | Console 오류와 Issues 구분, Network CSS 요청 확인 필요. index.html과 index.css import 구조에서 명확한 문법 오류는 발견하지 못함 |

개발자 도구에서는 Network의 Fetch/XHR 필터로 API를 찾아 Headers, Payload, Response/Preview에서 실제 요청과 응답을 확인했다. Console에는 에러가 없더라도 Issues에 스타일시트 요청 문제가 표시될 수 있다. Pretendard와 Maru Buri 일부 폰트 요청은 성공했지만 실패한 정확한 스타일시트 URL은 확인하지 못했다.

## 10. 수업 종료 시점 — 실제 진도와 남은 부분

| 기능 | 오늘 확인한 상태 |
| --- | --- |
| 비밀번호 변경 화면/API | 구현 코드 기록 |
| 회원 탈퇴 화면/API | 구현 및 진행 화면 확인, 최종 결과 미확인 |
| 공개 게시글 목록·더 보기 | 조회 및 여러 페이지 요청 200 확인 |
| 게시글 상세 | 상세 화면 확인 |
| 파일 유형별 표시 | 정상 이미지와 깨진 이미지 확인, 특정 파일 문제 미해결 |
| 댓글 조회 | 3번 글의 6개 댓글 내용까지 표시 확인 |
| 댓글 등록 | POST 201 및 새 목록 확인 |
| 댓글 목록 갱신 | flag 방식 구현, 최신 개수 및 입력 초기화 화면 확인 |
| 본인 게시글 삭제 | React 코드 작성 완료, 삭제 결과·권한 거절 테스트 필요 |
| 게시글 작성·수정 화면 | 기존 백엔드 API와 별개로 React 화면은 아직 미구현 |
| 댓글 수정·삭제 | 오늘 구현하지 않음 |
| React 첨부파일 업로드 | 아직 구현하지 않음 |

## 11. 복습 및 개인 프로젝트에서 활용할 부분

오늘은 페이지 이동, HTTP 요청, 입력값 관리, 목록 갱신, 작성자 확인을 계속 반복했다. 코드가 길어져서 정신없이 따라 치기도 했지만 큰 틀은 비슷했다. 특히 댓글이 DB에 저장됐는데 화면에서는 개수가 그대로였던 문제와 map의 return을 빠뜨려 댓글이 보이지 않았던 문제는 직접 경험해서 기억에 남는다.

- [ ] API 모듈과 컴포넌트의 역할을 보지 않고 설명하기
- [ ] 입력 → onSubmit → API → then/catch/finally → State → 화면 흐름 다시 작성하기
- [ ] 목록 조회와 추가 페이지 조회를 처음부터 구현하기
- [ ] URL 파라미터로 상세와 댓글을 조회하기
- [ ] 댓글 POST 성공 후 flag 방식과 직접 재조회 방식 비교하기
- [ ] 게시글 삭제 성공·실패 및 다른 사용자 권한 거절 검증하기
- [ ] 단순 날짜 문자열 가공과 시간대 변환 구분하기
- [ ] 미구현 게시글 작성·수정과 React 파일 업로드 이어서 연습하기

개인 프로젝트 '와인파티 커뮤니티'의 공지사항 목록, 상세 조회, 참여 댓글을 구현할 때 오늘 실습의 구조를 활용할 수 있다. 사용자 입력을 State로 관리하고, 로그인 여부에 따라 작성 UI를 표시하며, 서버의 인가 검증은 별도로 유지해야 한다. 아직 직접 구현하지 않은 기능을 완료라고 생각하지 말고 작은 기능 하나부터 코드 없이 흐름을 설명할 수 있는지 확인해 봐야겠다.
