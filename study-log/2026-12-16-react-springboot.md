# 2026.12.16 React와 Spring Boot 연동

오늘은 기존에 만든 회원 CRUD API를 React 화면과 연결하는 실습을 했다. 아직 혼자 코드를 작성하기는 어려워서 전체 흐름부터 복습하려고 한다.

## React 상태 관리

일반 변수와 달리 useState의 setter를 호출하면 다시 렌더링할 수 있다. input의 value와 onChange를 연결하면 입력값을 state로 관리할 수 있다.

```jsx
const [humanName, setHumanName] = useState("");
<input value={humanName} onChange={(e) => setHumanName(e.target.value)} />
```

회원 목록에서는 useEffect의 의존성 배열을 []로 지정하여 마운트 후 조회하고 map으로 회원 정보를 출력했다.

## CORS와 Axios

React는 5173번, Spring Boot는 8010번 포트를 사용했다. fetch 요청에서 서버가 200을 반환했는데도 브라우저에서 CORS 오류가 발생했다. 서로 다른 Origin이기 때문이다. 수업에서는 @CrossOrigin("*")을 사용했다. 실제 서비스에서는 허용할 Origin을 제한하는 방법도 공부해야겠다.

```js
import axios from "axios";
const api = axios.create({ baseURL: "http://localhost:8010" });
export const getHumans = () => api.get("/humans").then(res => res.data.data);
export const getHuman = (humanNo) => api.get(`/humans/${humanNo}`).then(res => res.data.data);
export const createHuman = (human) => api.post("/humans", human);
```

Axios의 res.data는 응답 본문이고, 그 안의 data는 우리가 만든 ApiResponse의 데이터다.

## 회원 등록과 RequestBody

form의 onSubmit에서 preventDefault()로 기본 제출 동작을 막고 직접 Axios 요청을 보낸다.

```jsx
const human = { humanNo: humanNo, humanName: humanName, humanAge: humanAge };
createHuman(human).then((res) => {
  setMsg("회원 등록에 성공했습니다.");
  setHumanNo("");
  setHumanName("");
  setHumanAge("");
  setErrors([]);
});
```

기존 Controller에는 @RequestBody가 없었다. JSON은 요청 본문에 담겨 오므로 다음과 같이 수정했다.

```java
@PostMapping
public ResponseEntity<?> insertHuman(@Valid @RequestBody HumanDto human) {
    humanService.insertHuman(human);
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(null));
}
```

- @RequestParam: 쿼리스트링이나 폼 파라미터
- @PathVariable: URL 경로의 값
- @ModelAttribute: 요청 파라미터를 객체로 바인딩
- @RequestBody: 요청 본문을 객체 등으로 변환

```mermaid
flowchart TD
 A[React input] --> B[useState]
 B --> C[Axios POST JSON]
 C --> D[Tomcat / DispatcherServlet]
 D --> E[RequestBody / Jackson]
 E --> F[DTO 유효성 검사]
 F -->|성공| G[Controller / Service / Mapper]
 G --> H[Oracle DB]
 H --> I[201 응답 / then]
 F -->|실패| J[GlobalExceptionHandler]
 J --> K[오류 응답 / catch]
```

## 새로 배운 자바스크립트 문법

```js
const body = undefined;
console.log(body?.body); // undefined
console.log(body?.body ?? "요청을 처리하지 못했습니다.");
console.log(0 || 10); // 10
console.log(0 ?? 10); // 0
```

?.는 null이나 undefined에 대한 속성 접근을 안전하게 처리하고, ??는 null 또는 undefined일 때만 기본값을 사용한다. Object.values는 객체의 값들을 배열로 반환한다.

서버가 꺼져 있으면 err.response가 없을 수도 있다. 아래는 수업 문법을 적용한 복습용 예시이며 실제 최종 수업 코드와는 구분한다. 상세 오류 데이터가 객체라는 가정이다.

```js
.catch((err) => {
  const body = err.response?.data;
  setMsg(body?.message ?? "요청을 처리하지 못했습니다.");
  setErrors(Object.values(body?.data ?? {}));
});
```

## 복습할 부분

- [ ] useState와 DOM 변경 흐름 설명하기
- [ ] useEffect와 이벤트 핸들러 차이 이해하기
- [ ] Axios 응답 구조 구분하기
- [ ] RequestBody가 필요한 이유 설명하기
- [ ] 회원 등록을 혼자 다시 작성하고 정상/실패 요청 테스트하기
- [ ] 수정과 삭제 기능도 React에 연결하기

아직 React 문법이 익숙하지 않다. 사용자 입력부터 서버 요청, DB 처리, 응답과 화면 변경까지 전체 흐름을 먼저 이해해야겠다.

> KH 수업 실습 기반 학습 노트. AI의 정리 도움을 받았으며 실행 검증과 복습은 별도로 진행할 예정이다.
