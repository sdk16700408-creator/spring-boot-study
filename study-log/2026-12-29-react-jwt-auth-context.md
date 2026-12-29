# 2026.12.29 - React 회원가입·JWT 로그인과 인증 상태 관리

어제까지 Spring Boot에서 회원, 게시글, 댓글 API를 만들었고 오늘은 React 화면에서 기존 회원 API를 호출해 봤다. Postman에서 로그인에 성공하는 것과 브라우저에서 로그인 상태를 유지하는 것은 생각보다 다른 문제였다. 선생님과 함께 코드를 작성하면서 그 차이를 하나씩 확인했다.

## 프로젝트 시작

VS Code 터미널에서 Vite 프로젝트를 만들고 React와 JavaScript를 선택했다. 서버와 클라이언트는 각각 8000번과 5173번 포트에서 실행했다.

```bash
npm create vite@latest semi-web
cd semi-web
npm install
npm install react-router-dom axios
npm run dev
```

기능별로 폴더를 나누었다. 처음에는 App에서 화면을 바로 출력하다가 BrowserRouter, Routes, Route를 사용해 경로를 설정했다. Header와 Footer는 Layout에서 공통으로 사용하고, Outlet 자리에 해당 경로의 페이지를 출력하도록 했다.

```text
semi-web/
├── .env
├── index.html
└── src/
    ├── api/axios.js
    ├── components/
    │   ├── common/PrivateRoute.jsx
    │   └── layout/
    │       ├── Header.jsx
    │       ├── Layout.jsx
    │       └── Footer.jsx
    ├── context/AuthContext.jsx
    ├── features/
    │   ├── board/
    │   ├── comment/
    │   └── member/
    │       ├── SignUp.jsx
    │       ├── Login.jsx
    │       ├── MyPage.jsx
    │       └── memberApi.js
    ├── App.jsx
    └── main.jsx
```

## 회원가입부터 연결

회원가입 화면에서는 입력값을 useState에 저장했다. input의 value와 onChange를 연결하고, form의 onSubmit에서 e.preventDefault()를 호출해 기본 폼 제출을 막았다. 입력한 값을 객체로 묶어 Axios에 전달하면 일반적인 JSON 요청으로 Spring Boot의 @RequestBody DTO에 전달된다.

```jsx
const [memberId, setMemberId] = useState("");
const [memberPwd, setMemberPwd] = useState("");
const [memberName, setMemberName] = useState("");

const [loading, setLoading] = useState(false);

const handleSubmit = (e) => {
  e.preventDefault();
  setLoading(true);

  signUp({ memberId, memberPwd, memberName })
    .then(() => alert("가입 추카추카"))
    .catch((err) => console.error(err.response.data))
    .finally(() => setLoading(false));
};
```

버튼에 `disabled={loading}`을 설정했다. 회원가입이 완료됐는지 모르고 버튼을 여러 번 눌렀는데, 이미 가입된 아이디라서 DuplicateIdException이 발생했다. 서버 로그에는 INSERT가 성공한 기록이 있었다. 요청 중에는 버튼을 비활성화하고 성공했을 때 알림을 띄우는 이유를 이때 체감했다. `.finally()`는 성공과 실패에 관계없이 버튼 상태를 되돌리는 데 사용했다.

성공 알림이 나오지 않았던 과정에서는 Promise 반환 여부와 `.finally()` 오타, 컴포넌트 파일명 등을 확인했다. Network에서 실제 POST 응답이 201인 것도 확인했다. 마지막에는 알림이 정상 표시됐지만 어떤 한 가지가 원인이었는지는 확정하지 못했다. 이름 길이가 8자를 넘었을 때는 서버 Validation 오류도 발생했다. 중복 제출을 막는 것과 서버의 중복 아이디 검증은 서로 다른 역할이다.

### CORS 설정

처음에는 서버가 실행되지 않아 연결에 실패했고, 그다음에는 브라우저에서 preflight 요청이 CORS 정책에 의해 차단됐다. 기존 SecurityConfig에 `.cors(Customizer.withDefaults())`를 연결하고 허용할 Origin, 메소드, 헤더를 설정했다.

```java
@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of(
        "http://localhost:5173", "http://localhost:5174"));
    configuration.setAllowedMethods(List.of(
        "POST", "GET", "PATCH", "DELETE", "PUT", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    configuration.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source =
        new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
}
```

처음에는 메소드 이름을 잘못 적었고 이후 수정했다. Network 탭에서 OPTIONS(preflight) 200, 실제 POST 201을 확인했다. 서버 로그에도 회원 INSERT 결과가 1로 나왔다. `allowCredentials`는 수업 설정에 포함됐지만 오늘 JWT는 쿠키가 아닌 localStorage에 저장했다.

## 로그인 요청과 토큰 저장

회원가입과 같은 방식으로 로그인 입력 폼을 만들었다. memberApi.js에 로그인 요청 함수를 추가하는 과정에서 주소를 `/api/auth/members`로 잘못 작성해 401 응답을 받았다. SecurityConfig에서 이미 허용한 경로는 `/api/auth/login`이었다. 실제 API 주소와 프론트의 요청 주소를 맞추자 로그인 응답을 받을 수 있었다.

수업 종료 시 회원 API 함수는 다음 세 가지다.

```javascript
import { api } from "../../api/axios";

export const signUp = (member) => api.post("/api/members", member);
export const login = (member) => api.post("/api/auth/login", member);
export const getMe = () => api.get("/api/members/me");
```

| 요청 | 응답 |
| --- | --- |
| POST /api/members | 201, 본문 없음 |
| POST /api/auth/login | 회원 정보, accessToken, refreshToken |
| GET /api/members/me | 인증된 회원의 ID, 이름, 권한 |

로그인 응답의 accessToken과 refreshToken을 localStorage에 저장하고 개발자 도구의 Application 탭에서 확인했다. localStorage는 페이지가 새로고침되어도 데이터가 남지만, React의 State는 새로 만들어진다는 차이가 이후 문제와 연결됐다.

수업에서는 localStorage, sessionStorage, 쿠키, 메모리 저장 방식을 비교했다. 이번 실습에서 둘 다 localStorage에 저장한 것은 새 저장 방식을 경험하기 위한 선택이다. 운영 서비스에서는 XSS로 JS에서 토큰을 읽을 수 있는 위험, HttpOnly 쿠키 사용 시 CSRF 등도 고려해야 한다. 오늘 구현이 모든 서비스에 적합하다고 결론 내리지는 않았다.

## 로그아웃을 눌러도 화면이 바뀌지 않았다

처음 Header는 `localStorage.getItem("accessToken")`의 결과만 보고 로그인 또는 로그아웃을 표시했다. 로그아웃할 때 두 토큰을 지웠고 실제 저장소는 비었는데 화면에는 여전히 로그아웃 메뉴가 남았다. 선생님이 페이지 이동 코드를 빼고 확인했던 문제다.

localStorage의 변경 자체는 React의 재렌더링을 일으키지 않는다. 화면에서 공통으로 사용할 로그인 정보를 State로 관리해야 한다는 것을 여기서 배웠다.

먼저 App에 `const [user, setUser] = useState(null)`을 선언했다. Login에는 setUser, Layout을 거쳐 Header에는 user와 setUser를 Props로 넘겼다. Login과 Header가 같은 상태를 쓸 수 있지만 중간 Layout까지 인증 정보를 전달해야 하는 불편함이 있었다.

그래서 이번에는 인증 상태를 AuthContext로 분리했다. App과 Layout에서 인증 관련 Props를 제거하고, 필요한 컴포넌트들이 useAuth()로 직접 값을 받는 구조다. Header와 Login에서 각각 토큰을 관리하는 코드도 AuthProvider로 옮겼다.

## Context API로 로그인 상태 공유

main.jsx에서 App 전체를 AuthProvider로 감싼다.

```jsx
createRoot(document.getElementById("root")).render(
  <BrowserRouter>
    <AuthProvider>
      <App />
    </AuthProvider>
  </BrowserRouter>,
);
```

AuthContext 내부에서는 회원 정보와 로그인·로그아웃 함수를 관리한다. React의 useContext를 매번 직접 호출하기보다 useAuth라는 커스텀 훅으로 꺼내 사용했다.

Login.jsx에서 API의 login 함수와 Context의 login 함수 이름이 같아 헷갈렸다. 처음에는 이름 충돌로 요청 함수가 아닌 상태 관리 함수를 호출할 수 있는 구조였고, export하지 않은 AuthContext를 import해서 화면이 백지로 나오기도 했다. 최종적으로 API 함수에 별칭을 붙였다.

```jsx
import { login as requestLogin } from "./memberApi";
import { useAuth } from "../../context/AuthContext";

// Login 컴포넌트 내부
const { login } = useAuth();

const handleSubmit = (e) => {
  e.preventDefault();
  requestLogin({ memberId, memberPwd })
    .then((res) => {
      login(res.data);
      navi("/");
    })
    .catch((err) => {
      setMessage(err.response?.data?.msg ?? "로그인에 실패했습니다.");
    });
};
```

`requestLogin()`은 HTTP 요청을 보내고, `login()`은 성공 응답을 전달받아 토큰 저장과 State 변경을 맡는다. 회원 정보는 user State에서 사용하되 비밀번호는 저장하지 않는다.

## 새로고침하면 토큰이 있는데도 로그인이 풀려 보였다

Context로 로그인과 로그아웃을 처리했지만 F5를 누르면 user는 null로 초기화된다. 토큰은 저장소에 남아 있는데 화면은 비로그인 상태로 표시됐다. 토큰 존재 여부만으로 회원 정보나 토큰 유효성을 판단할 수 없으므로, 저장된 토큰으로 기존 내 정보 조회 API를 호출하는 방향으로 진행했다.

먼저 Axios 요청 인터셉터를 작성했다. api 인스턴스로 요청을 보낼 때 accessToken을 찾아 Authorization 헤더에 붙인다.

```javascript
import axios from "axios";

const API_URL = import.meta.env.API_URL ?? "http://localhost:8000";
export const api = axios.create({ baseURL: API_URL });

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("accessToken");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});
```

여기서 처음 `return token`으로 작성했다가 `return config`로 수정했다. 토큰은 이미 헤더에 넣었으므로 이후 Axios가 실제 요청을 보내려면 URL, method, headers 등을 포함한 요청 설정 객체를 반환해야 한다. JWT 문자열만 반환하면 요청 설정이 사라진다. 백엔드의 JwtFilter는 전달된 Authorization 헤더를 읽어 인증을 처리한다.

환경 변수 이름은 당시 `.env`의 `API_URL`과 동일하게 적었다. 기본 Vite 설정은 `VITE_` 접두사가 붙은 환경 변수만 프론트 코드에 노출하므로, 현재 코드는 8000번 포트의 fallback으로 동작했다. 환경 변수 규칙에 맞춘 정리는 복습할 부분이다.

다음으로 useEffect에서 토큰이 있는지 검사하고 getMe() 응답으로 user를 복원했다. 토큰이 없으면 조회하지 않고, 조회에 실패하면 두 토큰을 제거하는 방식으로 작성했다. 이 시점부터 새로고침을 해도 회원 메뉴가 다시 나타났다.

## 마이페이지와 인증 확인 중 상태

처음에는 MyPage.jsx에서 h1으로 테스트 문구만 출력했다. App에 /mypage 라우트를 등록하고, 로그인할 때만 Header에서 마이페이지 메뉴가 나타나도록 했다. 하지만 주소창에 직접 경로를 입력하는 경우가 있으므로 PrivateRoute를 따로 만들었다.

```jsx
<Route element={<PrivateRoute />}>
  <Route path="/mypage" element={<MyPage />} />
</Route>
```

PrivateRoute는 user가 없으면 로그인 페이지로 이동하고, 있으면 Outlet으로 자식 페이지를 보여준다. 그런데 새로고침 직후에는 인증이 아직 끝나지 않아서 user가 잠시 null이다. 이를 비로그인과 구분하기 위해 check State를 추가했다.

아래는 수업 마지막에 작성한 AuthContext.jsx의 핵심 구조다. 주석을 정리했으며 기능은 그대로이다.

```jsx
import { createContext, useContext, useEffect, useState } from "react";
import { getMe } from "../features/member/memberApi";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [check, setCheck] = useState(
    localStorage.getItem("accessToken") !== null,
  );

  useEffect(() => {
    if (!localStorage.getItem("accessToken")) return;

    getMe()
      .then((res) => setUser(res.data))
      .catch(() => {
        localStorage.removeItem("accessToken");
        localStorage.removeItem("refreshToken");
      })
      .finally(() => setCheck(false));
  }, []);

  const login = (data) => {
    localStorage.setItem("accessToken", data.accessToken);
    localStorage.setItem("refreshToken", data.refreshToken);
    setUser({
      memberId: data.memberId,
      memberName: data.memberName,
      role: data.role,
    });
  };

  const logout = () => {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("refreshToken");
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, login, logout, check }}>
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
```

```jsx
import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";

export function PrivateRoute() {
  const { user, check } = useAuth();

  if (check) {
    return <p>로그인 상태를 확인 중입니다.</p>;
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  return <Outlet />;
}
```

check가 true인 상태에서는 회원 정보 조회를 기다린다. 성공 또는 실패 여부가 정해지면 finally에서 false로 변경한다. PrivateRoute에서는 이 조건을 user 검사보다 앞에 두었다. 순서를 바꾸면 로그인 중인 사용자가 새로고침했을 때 로그인 페이지로 보내질 수 있다.

프론트에서 접근을 제한하는 것과 백엔드에서 API 권한을 검증하는 것은 다르다. PrivateRoute는 화면 전환을 관리하고 실제 데이터 접근 권한은 기존 Spring Security와 JWT 인증으로 확인해야 한다.

## 마지막 테스트 (17:35경)

수업이 끝날 무렵 브라우저에서 기능을 한 번 더 연결해서 테스트하고 화면을 녹화했다.

- 새 계정으로 회원가입을 진행하고 가입 성공 알림을 확인했다.
- 가입한 계정으로 로그인하자 localStorage에 두 토큰이 생기고 메인으로 이동했다.
- F5를 반복해서 눌러도 토큰이 유지되고 회원 메뉴가 다시 나타났다.
- 마이페이지에 들어가 `하이~` 테스트 화면을 확인했다.
- 마이페이지에서 새로고침하니 `로그인 상태를 확인 중입니다.`가 잠깐 표시된 뒤 원래 페이지로 돌아왔다.
- 마이페이지에서 로그아웃하자 AccessToken과 RefreshToken이 사라졌고 로그인 페이지로 이동했다.

이 테스트에서는 실제 발급된 토큰 값이나 비밀번호는 기록하지 않는다. 정상 흐름은 확인했지만 만료 토큰이나 네트워크 장애 등 모든 예외 상황을 검증한 것은 아니다.

## 남은 부분

- RefreshToken은 저장했지만 AccessToken 만료 시 자동 재발급은 아직 구현하지 않았다.
- 로그아웃 시 클라이언트의 토큰만 지운다. 서버에 로그아웃 요청을 보내고 토큰을 무효화하는 기능은 아직 연결하지 않았다.
- 현재 내 정보 조회의 catch는 네트워크 오류도 인증 실패와 동일하게 처리해 토큰을 삭제한다. 오류 종류를 나눌 필요가 있다.
- Header는 check를 기다리지 않고 user를 기준으로 메뉴를 표시하므로 새로고침 직후 비로그인 메뉴가 잠깐 나타날 수 있다.
- 로그인 버튼에 남아 있는 중복 페이지 이동과 SignUp 파일명 대소문자도 정리할 부분이다. 이번 기록에서는 수업 코드에 없던 구현을 완료했다고 표시하지 않았다.
- 마이페이지는 접근 제어 테스트 화면까지 만들었다. 실제 회원 정보 출력이나 수정은 별도 작업이다.

## 느낀 점

오늘 아침에 배운 내용을 스스로 설명해 보려고 했을 때 큰 흐름은 기억났는데, 어떤 파일에 어떤 문법을 써야 하는지는 잘 기억나지 않았다. LocalStorage와 State를 처음에는 비슷하게 생각했지만 로그아웃 시 화면이 바뀌지 않는 것을 직접 보니 차이를 이해하기 쉬웠다. 중간에 오타나 함수 이름 때문에 화면이 안 나오는 경우도 많았다.

복습은 완성된 AuthContext를 통째로 외우기보다 회원가입부터 로그인, 토큰 저장, 상태 공유, 새로고침 복원, 접근 제한 순서로 다시 만들면서 할 예정이다. 개인 프로젝트에서도 이 구조를 사용해 볼 수 있을 것 같다. 다만 이번 실습은 선생님 설명을 따라 구현한 것이므로 혼자서 같은 흐름을 설명하고 구현할 수 있는지 다시 확인해야겠다.
