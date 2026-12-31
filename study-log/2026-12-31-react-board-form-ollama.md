# 2026.12.31 — React 게시글 작성·수정, Spring AI와 Ollama

## 1. 오늘 수업 흐름

- 오전: 어제 이어서 게시판의 작성·수정 화면과 API 연결을 구현했다.
- 오후: 원래 예정됐던 토큰 갱신 수업을 다음 주 월요일로 미루고 Ollama를 실습했다. Spring Boot에서 로컬 AI를 호출하고 React 화면까지 연결했다.
- 처음에는 코드를 눈으로만 이해하려고 했는데, 오늘은 직접 따라 치면서 이전에 배운 코드가 반복된다는 느낌을 받았다. 백문이 불여일타라는 말이 와닿았다.
- 기존 기록: [12/30 React 회원 관리와 게시판 댓글·삭제](2026-12-30-react-member-board-comments.md)

이 글의 코드에는 수업에서 실제 작성한 형태를 기본으로 남겼다. 보완 예시는 별도로 구분했다. 실제 DB 비밀번호, JWT 비밀키, 토큰 문자열, 강사 DB 접속정보는 기록하지 않았다.

## 2. 게시글 작성 화면부터 시작

어제 만든 BoardList, BoardDetail에 BoardForm을 추가했다. 제목과 내용은 문자열이지만, 첨부 이미지는 File 객체라서 따로 상태를 관리한다.

```jsx
const [boardTitle, setBoardTitle] = useState("");
const [boardContent, setBoardContent] = useState("");
const [file, setFile] = useState(null);
```

제목과 내용은 value와 onChange로 제어한다. 파일 입력은 일반 문자열과 다르게 e.target.files에서 File 객체를 꺼냈다.

```jsx
<input
  type="text"
  id="boardTitle"
  value={boardTitle}
  onChange={(e) => setBoardTitle(e.target.value)}
/>

<textarea
  id="boardContent"
  rows="8"
  value={boardContent}
  onChange={(e) => setBoardContent(e.target.value)}
/>

<input
  type="file"
  id="file"
  accept="image/*"
  onChange={(e) => setFile(e.target.files[0] ?? null)}
/>
```

- e.target.value: 문자열 입력값.
- e.target.files: 파일 목록(FileList).
- files[0] ?? null: 첫 번째 파일을 사용하고 선택된 파일이 없으면 null.
- accept="image/*": 파일 선택창의 이미지 선택 힌트이지 백엔드 파일 검증을 대체하지 않는다.
- 파일 입력의 value를 기존 서버 이미지 주소로 설정할 수 없다. 수정 화면에서는 기존 fileUrl과 새로 고른 file을 구분한다.

### FormData 사용

파일 첨부까지 전송하려고 이전 JSON 회원가입 API와 다른 형식인 multipart/form-data를 사용했다.

```js
const formData = new FormData();
formData.append("boardTitle", boardTitle);
formData.append("boardContent", boardContent);

if (file) {
  formData.append("file", file);
}
```

append의 첫 번째 인자는 서버에서 바인딩할 필드명이다. 처음 boardTItle처럼 대소문자를 잘못 입력했던 부분을 boardTitle로 수정했다. 작성자 ID를 입력값으로 넘기지 않고 기존 JWT 인증을 사용하는 서버 흐름과 연결한다. 브라우저에서 FormData를 Axios에 전달하면 보통 multipart 경계(boundary)를 자동 구성하므로 Content-Type을 무작정 수동으로 덮어쓰지 않는다.

## 3. boardApi.js — 게시판 CRUD 요청 정리

수업에서 사용한 파일 전체.

```js
import { api } from "../../api/axios";

// 목록: GET /api/boards?page=0
export const getBoards = (page) =>
  api.get("/api/boards", { params: { page } }).then((res) => res.data);

// 상세: GET /api/boards/4
export const getBoard = (boardNo) =>
  api.get(`/api/boards/${boardNo}`).then((res) => res.data);

// 삭제: DELETE /api/boards/4
export const deleteBoard = (boardNo) =>
  api.delete(`/api/boards/${boardNo}`);

// 작성: POST /api/boards (multipart/form-data)
export const createBoard = (formData) =>
  api.post("/api/boards", formData);

// 수정: PATCH /api/boards/4
export const updateBoard = (boardNo, formData) =>
  api.patch(`/api/boards/${boardNo}`, formData);
```

| 작업 | 메서드 | URL | 로그인 |
| --- | --- | --- | --- |
| 목록 | GET | /api/boards?page=0 | 불필요 |
| 상세 | GET | /api/boards/{boardNo} | 불필요 |
| 작성 | POST | /api/boards | 필요 |
| 수정 | PATCH | /api/boards/{boardNo} | 필요, 서버 작성자 검증 |
| 삭제 | DELETE | /api/boards/{boardNo} | 필요, 서버 작성자 검증 |

createBoard는 새 게시글을 생성하고 updateBoard는 특정 번호의 게시글을 수정한다. updateBoard를 export하지 않으면서 BoardForm에서 named import한다면 모듈 로딩부터 실패한다. 다른 경로로 PATCH를 보냈다면 별개이지만, createBoard의 POST만으로 기존 게시글이 수정되는 것으로 생각하면 안 된다. DBeaver에서 같은 행의 BOARD_NO 및 값이 변했는지, Network에서 실제 PATCH 요청을 보냈는지 같이 확인하는 것이 확실하다.

## 4. 화면 이동과 권한

BoardList에서는 로그인한 사용자에게만 작성 버튼을 표시했다. 처음 navigation()이라고 썼다가 useNavigate()로 수정했다.

```jsx
import { Link, useNavigate } from "react-router-dom";

const navi = useNavigate();

{user && (
  <p>
    <button onClick={() => navi("/boards/form")}>게시글 쓰기</button>
  </p>
)}
```

BoardDetail에서는 게시글 작성자와 로그인 사용자 ID를 비교해 수정·삭제 버튼을 렌더링했다. 수정 버튼의 이동 주소에 /form이 누락되어 있었던 것도 수정했다.

```jsx
const isMine = board.boardWriter === user?.memberId;

{isMine && (
  <p>
    <button onClick={() => navi(`/boards/${boardNo}/form`)}>
      수정하기
    </button>
    <button type="reset" onClick={handleDelete}>
      삭제
    </button>
  </p>
)}
```

버튼 숨김은 사용자 편의 기능이고 서버 인가를 대신할 수 없다. 사용자가 직접 URL을 입력하거나 PATCH/DELETE를 요청할 수 있으므로 서버에서 JWT 인증 및 작성자 확인을 해야 한다.

### App.jsx — 작성과 수정에 같은 컴포넌트 사용

최종 App.jsx에서는 오후 실습으로 첫 화면까지 Chat으로 변경했다.

```jsx
import { Route, Routes } from "react-router-dom";
import { Layout } from "./components/layout/Layout";
import { SignUp } from "./features/member/SignUp";
import { Login } from "./features/member/Login";
import { MyPage } from "./features/member/MyPage";
import { PrivateRoute } from "./components/common/PrivateRoute";
import ChangePassword from "./features/member/ChangePassword";
import NotFound from "./components/common/NotFound";
import DeleteAccount from "./features/member/DeleteAccount";
import BoardList from "./features/board/BoardList";
import BoardDetail from "./features/board/BoardDetail";
import BoardForm from "./features/board/BoardForm";
import Chat from "./features/chat/Chat";

function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Chat />} />
        <Route path="/boards" element={<BoardList />} />
        <Route path="/boards/:boardNo" element={<BoardDetail />} />
        <Route path="/login" element={<Login />} />
        <Route path="/signup" element={<SignUp />} />

        <Route element={<PrivateRoute />}>
          <Route path="/mypage" element={<MyPage />} />
          <Route path="/password" element={<ChangePassword />} />
          <Route path="/delete" element={<DeleteAccount />} />
          <Route path="/boards/form" element={<BoardForm />} />
          <Route path="/boards/:boardNo/form" element={<BoardForm />} />
        </Route>
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}

export default App;
```

위 예시에서는 원본의 사용하지 않는 useState import만 제거했다.

## 5. BoardForm.jsx — 작성·수정 공통 화면

수업에서 마지막에 작성한 코드. 작성자 검사 후 return이 없는 부분까지 실습 당시의 형태로 남겨 둔다.

```jsx
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { createBoard, getBoard, updateBoard } from "./boardApi";
import { useAuth } from "../../context/AuthContext";

const BoardForm = () => {
  const [boardTitle, setBoardTitle] = useState("");
  const [boardContent, setBoardContent] = useState("");
  const [file, setFile] = useState(null);
  const navi = useNavigate();

  const { boardNo } = useParams();
  const editing = boardNo !== undefined;

  const [ready, setReady] = useState(!editing);
  const { user } = useAuth();
  const [fileUrl, setFileUrl] = useState("");

  useEffect(() => {
    if (!editing) {
      return;
    }

    getBoard(boardNo)
      .then((board) => {
        if (board.boardWriter !== user.memberId) {
          alert("내가 쓴 글만 수정할 수 있습니다.");
          navi("/boards");
        }
        setBoardTitle(board.boardTitle);
        setBoardContent(board.boardContent);
        setFileUrl(board.fileUrl ?? "");
        setReady(true);
      })
      .catch(() => {
        alert("잘못된 요청입니다.");
        navi("/boards");
      });
  }, [editing, boardNo]);

  const handleSubmit = (e) => {
    e.preventDefault();

    const formData = new FormData();
    formData.append("boardTitle", boardTitle);
    formData.append("boardContent", boardContent);

    if (file) {
      formData.append("file", file);
    }

    const request = editing
      ? updateBoard(boardNo, formData)
      : createBoard(formData);

    request
      .then(() => navi(editing ? `/boards/${boardNo}` : "/boards"))
      .catch((err) => {
        console.error(err.response);
      });
  };

  return (
    <>
      <h1>게시글 {editing ? "수정하기" : "작성하기"}</h1>

      {ready && (
        <form onSubmit={handleSubmit}>
          <label htmlFor="boardTitle">제목</label>
          <input
            type="text"
            id="boardTitle"
            value={boardTitle}
            onChange={(e) => setBoardTitle(e.target.value)}
          />

          <label htmlFor="boardContent">내용</label>
          <textarea
            id="boardContent"
            rows="8"
            value={boardContent}
            onChange={(e) => setBoardContent(e.target.value)}
          />

          <label htmlFor="file">첨부이미지</label>
          <input
            type="file"
            id="file"
            accept="image/*"
            onChange={(e) => setFile(e.target.files[0] ?? null)}
          />

          {fileUrl && (
            <figure>
              <img src={fileUrl} alt="원래 첨부 이미지" />
              <figcaption>원래 붙어있던거임~~</figcaption>
            </figure>
          )}

          <p>
            <button>{editing ? "수정하기" : "등록하기"}</button>
          </p>
        </form>
      )}
      <p>
        <Link to="/boards">목록으로 돌아가기</Link>
      </p>
    </>
  );
};

export default BoardForm;
```

### editing, ready, fileUrl

| 값 | 작성 화면 | 수정 화면 |
| --- | --- | --- |
| URL | /boards/form | /boards/29/form |
| boardNo | undefined | 문자열 "29" |
| editing | false | true |
| ready 초기값 | true | false |
| 데이터 요청 | 없음 | getBoard(boardNo) |
| 내용 | 비어 있음 | 기존 내용으로 초기화 |
| fileUrl | 빈 문자열 | 기존 첨부 주소 |
| 요청 | POST | PATCH |
| 성공 후 | /boards | /boards/29 |

editing은 URL에서 계산할 수 있으므로 굳이 useState로 관리하지 않는다. ready는 기존 데이터를 받기 전에는 폼을 숨기고 데이터를 채운 후 true로 변경한다. file과 fileUrl은 각각 새 파일과 기존 이미지 주소다. 파일을 새로 첨부하지 않았을 때 기존 첨부가 어떻게 보존되는지는 백엔드의 수정 정책에도 달려 있다.

### 문(statement)과 식(expression)

수업 중 if문과 삼항 연산자의 차이도 짚었다.

- if문은 조건에 따른 실행 흐름을 나타내는 문이다.
- 삼항 연산자는 조건에 따라 두 값 중 하나를 반환하는 식이다.
- JSX 중괄호 안에는 식을 넣을 수 있다.
- 공통 처리를 할 Promise를 변수 request에 담으면 then/catch를 중복 작성하지 않아도 된다.

### 보완할 부분 (수업 이후 복습용)

- 권한이 없다고 알리고 이동한 뒤에는 return을 추가하여 그 아래 상태 업데이트가 계속되지 않도록 한다.
- 사용자 인증이 준비된 뒤 조회하는지 확인하고, Effect 의존성(user의 ID, navi) 및 boardNo 변경 시 초기화/요청 경합을 고려한다.
- 저장 버튼 연속 클릭을 방지하고 오류 안내를 추가한다.
- 새 파일을 선택했을 때의 미리보기, 첨부 삭제·보존 정책, 형식 및 크기 서버 검증을 보완한다.
- BoardList의 중복 setBoards는 함수형 업데이트로 정리할 수 있다.
- 기존 BoardDetail 삭제 시 실제 게시글 상태 대신 삭제 중 안내 객체를 넣었던 부분은 loading 상태 및 오류 메시지로 분리하는 편이 안전하다.

## 6. 오전 디버깅 — 새로고침 후 수정하기 버튼이 사라지는 문제

### 증상과 확인 과정

- 11:48 무렵 Network에서 게시글 작성 POST가 201을 반환하고 상세 GET 200, 첨부 이미지와 내용이 출력되는 것을 확인했다.
- 11:52 무렵 새 로그인 후 본인 글에 수정·삭제 버튼이 표시됐다. 이전 요청 중 /me 및 게시글 요청의 401도 보였으나 그 원인은 이 화면만으로 확정하지 못했다.
- 12시경 녹화에서 본인 게시글에 수정·삭제 버튼이 보이다가 F5 후 사라졌다. 로그인 메뉴 상태와 댓글 작성 영역, 로컬 저장소의 토큰 존재는 유지됐다.
- 버튼 둘 다 없어졌으므로 클릭 주소보다는 공통 조건인 isMine이 왜 false인지 의심했다.
- 강사님이 MemberController의 /me 응답 키에 memmberId 오타가 있었다고 말씀하시고 memberId로 수정했다.

수정된 코드의 핵심:

```java
@GetMapping("/me")
public ResponseEntity<?> me(
        @AuthenticationPrincipal CustomUserDetails user) {

    return ResponseEntity.ok(Map.of(
        "memberId", user.getUsername(),
        "memberName", user.getMemberName(),
        "role", user.getAuthorities().iterator().next().getAuthority()
    ));
}
```

로그인 직후 받은 사용자 값과 F5 후 /me에서 다시 받아온 사용자 값은 같은 계약을 가져야 한다. 응답 키가 memmberId라면 React가 읽는 user.memberId는 undefined가 된다. 결과적으로 board.boardWriter === user?.memberId가 false가 되어 버튼이 사라질 수 있다. 서버 응답과 프론트엔드 속성 이름이 정확히 일치해야 한다는 사례였다.

실제 오타 수정은 수업 중 전달받은 내용이다. 수정 후 동일한 F5 실험의 재확인 영상은 확보하지 않았다. 게시글 수정 요청 및 DB 변경도 코드 구현까지 확인했으며, 최종 PATCH 성공 시각이나 DBeaver 변경을 단정할 근거는 부족하다. POST 작성은 Network에서 성공을 확인했다.

## 7. 오후 — Ollama와 로컬 LLM

토큰 갱신 진도는 조퇴 인원이 많아 다음 주 월요일로 미뤘다. 대신 Ollama 실습을 진행했다.

Ollama는 컴퓨터에서 언어 모델을 실행하고 API로 호출할 수 있게 한다. 수업에서는 Gemma3 4B를 사용하도록 설정했다.

실습 중 강사님 터미널에 나타난 명령:

```bash
ollama pull gemma3:4b
ollama run gemma3:4b
```

추가 확인용 명령(복습):

```bash
ollama list
```

Windows 폴더에서 Git Bash를 직접 열거나 CMD/PowerShell을 이용할 수 있다. 강사 화면의 터미널 종류는 MSYS2 UCRT64였고, 특정 터미널 자체가 Ollama의 필수 조건은 아니다. 모델 저장 폴더와 실제 다운로드 위치는 환경 설정에 따라 다르다.

## 8. Spring AI 설정 — application.yml

처음 작성해 정상 답변까지 받은 설정:

```yaml
spring:
  ai:
    model:
      chat: ollama
    ollama:
      chat:
        options:
          model: gemma3:4b
```

이후 강사 화면을 보고 설정 구조를 아래와 같이 맞췄다. 실제 최종 학습 파일은 이 구조이며, 들여쓰기를 바로잡은 뒤 프론트엔드에서 다시 200 응답을 받았다.

```yaml
spring:
  application:
    name: study

  datasource:
    url: jdbc:oracle:thin:@127.0.0.1:1521/XEPDB1
    driver-class-name: oracle.jdbc.driver.OracleDriver
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}

  mvc:
    static-path-pattern: /uploads/**

  web:
    resources:
      static-locations: file:uploads/

  servlet:
    multipart:
      max-file-size: 100MB
      max-request-size: 100MB

  ai:
    ollama:
      chat:
        model: gemma3:4b

server:
  port: 8000

mybatis:
  configuration:
    jdbc-type-for-null: VARCHAR
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  mapper-locations: classpath:mapper/*.xml
  type-aliases-package: com.kh.semi.board.model.vo

jwt:
  secret: ${JWT_SECRET}
```

공개 기록용으로 DB 사용자명·비밀번호·JWT 비밀키를 환경변수로 치환했다. 실제 실행 환경에 해당 변수가 필요하다.

[Spring AI 1.0 Ollama Chat 공식 문서](https://docs.spring.io/spring-ai/reference/1.0/api/chat/ollama-chat.html)에는 spring.ai.model.chat 및 spring.ai.ollama.chat.options.model 속성이 명시되어 있다. Ollama 주소 기본값은 http://localhost:11434다. 강사님 설정과 문서 속성 차이는 build.gradle의 Spring AI 버전 및 설정 바인딩을 확인해야 한다. 실제 AI 응답이 성공했다는 사실만으로 속성이 정확히 적용되어 선택한 모델이 구동됐다고 단정하지 않는다. 실제 모델은 로그, Ollama 모델 목록/실행 상태 등으로 추가 확인 가능한 부분이다.

### YAML 들여쓰기 오류

선생님 코드를 따라 바꾸는 도중 ai: 블록이 servlet 내부처럼 너무 오른쪽에 위치하여 빨간 줄이 발생했다. ai는 spring 내부에서 servlet, mvc, web과 같은 계층이다.

| 키 | 공백 수 |
| --- | ---: |
| spring | 0 |
| ai | 2 |
| ollama | 4 |
| chat | 6 |
| model | 8 |
| server | 0 |

YAML은 Java의 중괄호와 달리 들여쓰기가 구조를 의미한다. 2칸은 일관된 작성 관례이며, 핵심은 같은 계층의 들여쓰기 일치다. 탭을 들여쓰기에 사용하지 않는다. 전체 YAML의 계층을 공백으로 재정렬하고 빨간 줄이 사라지는 것을 확인했다. 그 후 17:20 무렵 React 요청 200을 확인했다.

## 9. AiController.java — 로컬 모델에 질문하기

최초에는 Controller의 생성자에서 ChatClient.Builder를 받아 직접 생성했다.

```java
private final ChatClient chatClient;

public AiController(ChatClient.Builder builder) {
    this.chatClient = builder.build();
}

@GetMapping
public String chat(@RequestParam(name = "query") String query) {
    return chatClient.prompt()
                     .user(query)
                     .call()
                     .content();
}
```

GET /api/chat?query=안녕 요청의 query를 @RequestParam으로 받아 AI에 전달한다.

- prompt(): 새 프롬프트 시작.
- user(query): 사용자 메시지 추가.
- call(): 응답을 기다리는 호출.
- content(): 응답의 텍스트 내용 반환.

Swagger에서 실제 요청을 보내 응답 200과 한국어 답변을 확인했다(15:27).

## 10. Stateless 실험 — 대화를 왜 잊어버리는가?

Swagger에서 먼저 AI에게 새로운 이름을 지정한 뒤, 두 번째 요청으로 이름을 물었다. 첫 요청에서는 새 이름을 받아들였지만 두 번째 응답에서는 자신을 Gemma라고 답했다. 두 요청 모두 200이었다.

현재 Controller는 매번 prompt().user(query)로 현재 질문만 보내므로 이전 대화가 전달되지 않는다.

반면 강사님이 ollama run gemma3:4b로 연속 대화하는 모습을 보여주셨다. 대화형 CLI는 이전 대화 맥락을 함께 관리할 수 있으므로 API의 단발 요청과 다른 결과가 나올 수 있다.

Spring Security의 STATELESS는 인증을 HTTP 세션에 저장하지 않는 설정이다. AI의 대화 기억 여부는 별개의 문제다. Spring Boot가 세션 인증을 사용하지 않아도 대화 기록은 별도의 저장소에서 관리할 수 있다.

## 11. AiConfig.java — 시스템 프롬프트를 Bean에 기본 적용

처음에는 Controller 내부 .system()으로 말투 설정을 넣었다가, AI 설정을 Configuration 클래스로 분리했다.

실제 개인 실습에서는 소개팅에 나온 30세 여성의 성격과 가치관, 운동, 행복에 대한 생각, 자녀 계획 등의 설정을 입력했다. 아래는 실습 코드의 구조와 설정이다.

```java
package com.kh.semi.configuration;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem("""
                너는 이제부터 소개팅에 나온 30살 여성이야.

                [꼭 지켜야할 규칙]
                - 너는 진취적인 여성으로서 자신의 가치관이 확실히 많은 남성에게 호감을 느껴.
                - 너는 자녀 계획은 있지만 그것은 상대 남성의 능력이랑 성향에 따라 시기를 합리적으로 조율하려고해.
                - 너는 운동과 활동적인 것을 좋아해.
                - 너는 행복에대해 항상 스스로 질문하고 어떤 것이 행복한것인가를 생각해.
                - 너는 가끔 충동적이야.
                """).build();
    }
}
```

강사님은 학습 도우미, 독특한 말투의 등장인물 등 시스템 프롬프트를 바꾸는 사례를 보여주셨다.

최종 Controller:

```java
package com.kh.semi.ai.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class AiController {

    private final ChatClient chatClient;

    @GetMapping
    public String chat(@RequestParam(name = "query") String query) {
        return chatClient.prompt()
                         .user(query)
                         .call()
                         .content();
    }
}
```

@Configuration의 @Bean에서 ChatClient를 생성하고, @RequiredArgsConstructor가 final 필드를 받는 생성자를 만들어 Controller에 주입한다. 예전에 배운 IoC, DI, Bean을 실제 AI 기능에 적용했다. 시스템 프롬프트는 매 요청의 기본 지침이지만 대화 기억을 자동 제공하지 않는다.

## 12. SecurityConfig와 JwtFilter — 공개 채팅 API

기존 GET 공개 API 규칙에 /api/chat을 추가했다.

```java
requests.requestMatchers(
    HttpMethod.GET,
    "/api/boards/**",
    "/uploads/**",
    "/api/comments",
    "/api/chat"
).permitAll();

requests.anyRequest().authenticated();
```

현재 SecurityConfig는 폼 로그인·HTTP Basic·CSRF를 비활성화하고, CORS를 설정하며, STATELESS 및 JwtFilter를 사용한다. 공개 여부와 별개로 JwtFilter는 요청을 먼저 처리할 수 있다.

JwtFilter의 기존 shouldNotFilter는 로그인과 POST 회원가입만 제외한다. Authorization 헤더가 없으면 다음 필터로 넘기지만, 헤더가 있는 경우 토큰을 검증한다. 만료된 토큰 또는 유효하지 않은 토큰은 401로 응답하고 return한다. Axios는 저장소에 accessToken이 있으면 모든 요청에 Bearer 토큰을 붙인다.

따라서 /api/chat이 permitAll이라도 오래된 토큰이 붙어서 들어오면 커스텀 필터에서 차단될 수 있다. 요청 헤더 및 401 응답 내용을 확인해야 원인을 확정할 수 있다. 인증 없이 호출하는 채팅이라면 인증이 불필요한 요청에 토큰을 보내지 않는 방법, 또는 공개 API 필터 정책을 검토할 수 있다. 단, 보호된 API의 토큰 검증을 무조건 생략하는 방식은 피해야 한다.

실습에서는 비로그인 채팅을 허용했지만 실제 서비스에서는 호출 비용과 자원 고갈 방지를 위한 인증·요청량 제한·입력 길이 제한이 필요하다.

## 13. React Chat.jsx — 내 화면에서 AI 질문하기

파일을 만든 뒤 App.jsx의 /를 Chat 컴포넌트로 연결했다. 처음에는 상태 변수의 setLoading 이름을 serLoading으로 잘못 썼다가 수정했다. 그다음 로딩 메시지, API 요청 및 console.log를 차례로 추가했다. 응답 확인 후 res.data를 답변 상태에 넣고 입력창을 비우고 finally에서 로딩을 종료했다.

최종 수업 코드:

```jsx
import { useState } from "react";
import { api } from "../../api/axios";

const Chat = () => {
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(false);
  const [answer, setAnswer] = useState("");

  const handleSubmit = (e) => {
    e.preventDefault();

    setLoading(true);
    setAnswer("답변을 만들어 내고 있어요. 기다려 주시면 감사하옵니다.");

    api
      .get("/api/chat", { params: { query } })
      .then((res) => {
        setAnswer(res.data);
        setQuery("");
      })
      .finally(() => {
        setLoading(false);
      });
  };

  return (
    <>
      <h1>학습 도우미 사용하기</h1>

      <form onSubmit={handleSubmit}>
        <label htmlFor="query">질문을 입력하세요</label>
        <textarea
          id="query"
          rows="5"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        ></textarea>

        <p>
          <button disabled={loading}>질문하기</button>
        </p>
      </form>

      <p style={{ whiteSpace: "pre-line" }}>답변: {answer}</p>
    </>
  );
};

export default Chat;
```

| 상태 | 역할 |
| --- | --- |
| query | 질문 입력 |
| loading | 요청 진행 여부 |
| answer | 대기 메시지와 실제 답변 |

React Vite 개발 서버(5173) → Axios(GET /api/chat) → Spring Boot(8000) → JwtFilter/인가 → AiController → ChatClient → Ollama(11434) → 모델 → 응답 텍스트 → res.data → setAnswer → 리렌더링.

disabled={loading}으로 중복 질문을 막고, finally는 성공·실패 모두에서 실행된다. whiteSpace: "pre-line"은 응답에 포함된 줄바꿈을 표시한다.

보완 예시(수업 최종 코드에는 미적용):

```jsx
if (loading || !query.trim()) return;

setLoading(true);
setAnswer("답변을 생성 중입니다.");

api.get("/api/chat", { params: { query } })
  .then((res) => {
    setAnswer(res.data);
    setQuery("");
  })
  .catch((err) => {
    console.error(err);
    setAnswer("답변 생성에 실패했습니다.");
  })
  .finally(() => setLoading(false));
```

현재 최종 코드에 catch가 없어서 오류 발생 시 버튼은 다시 활성화되지만 answer에는 대기 메시지가 남을 수 있다. 실서비스에서는 오류 유형별 메시지, 요청 취소, 질문 길이 제한, API 타임아웃과 민감한 질문이 URL에 기록되는 점을 고려한 POST 전환 등이 필요하다.

## 14. 오후 디버깅 및 동작 확인

| 시각(한국시간) | 확인된 내용 | 판단 |
| --- | --- | --- |
| 15:27 | Swagger 질문 200, 새 이름 지정 후 다음 질문에서 잊음 | 단발 요청 비교 성공 |
| 15:29 | 강사님의 Ollama CLI 연속 대화 | CLI 맥락 관리 비교 |
| 17:03 | React /me 200, chat 401 | 인증 실패; 만료 토큰 가능성, 원인 미확정 |
| 17:07 | /me 및 chat (failed), 0.0 kB | HTTP 응답 미수신; 연결 상태 확인 필요, 정확한 오류 미확정 |
| 17:11 | base-url 명시 제거 및 실행 환경 변경 뒤 React chat 200, 52.71초 | AI 응답 및 캐릭터 설정, 입력창 초기화와 버튼 복구 확인 |
| 17:14~17:17 | 강사 YAML 구조 비교, 중첩 들여쓰기 빨간 줄 수정 | YAML 편집 오류 해결 |
| 17:20 | 최종 구조로 비로그인 React chat 200, 31.59초 | 화면 답변 출력 재확인 |

17:11 및 17:20 응답 시간의 차이는 질문, 답변 길이, 모델이 이미 로딩됐는지 등 조건이 다르므로 최적화 효과라고 단정할 수 없다.
base-url을 지우고 정상화된 것은 실제 관찰이지만 기본 주소가 동일하므로 그것 하나만 원인이라고 판단하지 않는다. 서버 재시작, 토큰 상태 등도 함께 바뀌었을 가능성이 있다.

오류 확인 순서:
1. STS Console에서 Spring Boot 실행 및 8000번 확인.
2. Swagger 접속 및 AI API 직접 테스트.
3. Ollama 실행과 모델 목록 확인.
4. React Network에서 실제 HTTP 상태 코드와 응답 내용 확인.
5. 401이면 Authorization 헤더, JwtFilter의 만료/유효성 처리 확인.
6. 실패 원인을 제거한 뒤 같은 조건으로 다시 요청.

## 15. AI 캐릭터 채팅 서비스와 연결해서 복습

원래 관심 있던 AI 캐릭터 채팅 서비스와 연결해서 생각해 보니, 오늘은 단일 캐릭터의 시스템 프롬프트를 설정하고 사용자 질문에 맞는 답변을 표시하는 출발점이었다. 기존 회원·게시판 CRUD에서 배운 기술도 나중에 캐릭터 프로필 및 대화 기록을 관리하는 데 재사용할 수 있다.

| 기능 | 수업 진행 상태 |
| --- | --- |
| 캐릭터 성격/말투 기본 설정 | 구현 및 응답 반영 확인 |
| 현재 질문 전송·응답 출력 | 200 확인 |
| 여러 턴의 기록 관리 | 미구현 |
| 사용자별 Conversation ID | 미구현 |
| 대화 이력 DB 저장 | 미구현 |
| 응답 스트리밍 | 미구현 |
| 캐릭터별 동적 프롬프트 관리 | 미구현 |

나중에 해볼 수 있는 것: 캐릭터 정보를 DB로 조회해 시스템 프롬프트를 선택하고, 사용자별 대화방 및 최근 대화 기록을 분리해 전달하는 구조. 대화가 길어지면 컨텍스트 윈도우, 요약, 기록 검색 등을 고려할 수 있다. 실제 서비스의 내부 구현이나 맥락 소실 원인은 외부 사용 화면만 보고 단정할 수 없다.

## 16. 오늘 남은 복습과 다음 일정

- [x] 게시글 작성 FormData/POST 및 첨부 동작 확인
- [x] 게시글 수정 공통 화면과 PATCH 코드 작성
- [ ] PATCH 요청·동일 DB 행 변경 및 /me 오타 수정 후 F5 재검증
- [x] Spring AI, Ollama 연결 및 Swagger 응답 확인
- [x] 시스템 프롬프트, IoC와 DI, 공개 GET API
- [x] React AI 응답 200 및 최종 YAML 들여쓰기 해결
- [ ] Chat 오류 처리, 빈 입력 방지, 실제 모델 확인
- [ ] JWT 토큰 갱신 및 Rotation

다음 주 월요일(2027.01.04): 토큰 갱신 진도 예정. 오늘 배운 401 원인 분석과 이어진다. Access Token 만료와 Refresh Token 재발급, Axios 응답 처리의 구체 구현 범위는 수업에서 확인한다.
2027.01.05(화): 평가 예정. 이후 라즈베리파이, 세미 프로젝트 예정.

올해 마지막 수업에서 게시판과 AI 화면까지 이어서 만들어 보니까, 수업 시간마다 등장했던 useState, useEffect, 이벤트, Axios, Controller, Bean 같은 것들이 따로 배우는 개념이 아니라 하나의 서비스로 연결되는 과정이라는 게 조금씩 보이기 시작했다.
