# 즐거운 와인파티 — 개인 소규모 프로젝트 (학원 semi / semi-web 기준 Gradle 버전)

승인된 기획서(2026.12.28)를 기준으로 만든 학습용 소스 초안. 
핵심: 모임 참여 의사 등록·조회·수정·삭제. 공지 작성, 관리자, 정원, 결제, 채팅, 모임 개최 자동 판단은 구현하지 않는다.

## 1. 먼저 이해할 전체 구조

```text
sql/
  01_schema.sql          테이블 3개, 시퀀스, PK/FK/UNIQUE/CHECK
  02_seed.sql            모임 공지 6개
  03_demo_data.sql       선택: 가상 회원 13명, 참여 의사 13건, 테스트 회원 1명
  04_verify.sql          JOIN, GROUP BY 조회 연습
backend/
  build.gradle
  settings.gradle
  gradlew / gradlew.bat
  gradle/wrapper/
  src/main/java/com/kh/wineparty/
    WinePartyApplication.java
    configuration/      SecurityConfig, OpenApiConfig, filter/JwtFilter
    exception/          ApiException, GlobalExceptionHandler
    common/response/    ApiResponse
    member/             controller, model/{dao,dto,service,vo}
    auth/               controller, model/{dao,dto,service,vo}
    token/              model/service/TokenService, util/TokenUtil
    post/               controller, model/{dao,dto,service,vo}
    comment/            controller, model/{dao,dto,service,vo}
  src/main/resources/
    application.yml
    mapper/post-mapper.xml
  src/test/java/.../CommentServiceTest.java
frontend/
  package.json, vite.config.js, index.html
  src/
    api/axios.js
    context/AuthContext.jsx
    components/layout/   Header, Layout, Footer
    features/member/    Login, SignUp, memberApi
    features/post/      Home, PostCard, PostList, PostDetail, postApi, date
    features/comment/   CommentSection, commentApi
    App.jsx, main.jsx, styles.css
```

## 2. DBeaver: Oracle 테이블 생성

**기존 학원 실습 DB에 무작정 실행하지 말 것. 프로젝트 전용 Oracle 사용자/스키마를 준비하고 접속 정보를 확인한다.**
기존 테이블을 DROP하는 코드는 넣지 않았다. 각 스크립트는 새 스키마에서 한 번만 실행한다.

1. 01_schema.sql 전체 실행 (TB_MEMBER, TB_POST, TB_COMMENT)
2. 02_seed.sql 전체 실행 (공지 6개)
3. 03_demo_data.sql은 선택. 실행하면 첫 공지에 참석 8, 불참 2, 미정 3이 생성된다.
4. 04_verify.sql에서 SELECT 결과 검증.

테스트 계정: **demo01 / WineDemo1234!** (03 실행 시에만 생성, 로컬 학습 전용). 다른 가상 회원은 무작위 비밀번호를 BCrypt 해싱해서 넣었다. 실제 서비스에 데모 계정이나 고정 비밀번호를 넣지 않는다. 03을 실행하지 않아도 직접 회원가입하여 테스트 가능.

관계: MEMBER 1:N COMMENT, POST 1:N COMMENT. COMMENT의 (POST_NO,MEMBER_NO) UNIQUE로 모임별 중복 등록 방지. ATTEND_STATUS는 Y/N/U만 허용. 참여 의사를 등록하지 않은 사용자에게는 COMMENT 행이 없으므로 어떤 상태에도 집계되지 않는다.

제출본 대비 변경: TB_POST의 MEETING_DATE(Oracle DATE, 날짜+시간), MEETING_LOCATION(VARCHAR2)를 추가. 나머지 테이블과 핵심 기능은 유지.

## 3. Spring Boot 실행 (Windows 기준)

Java 21 **JDK**가 필요하다. semi 원본의 Gradle 9.9.4 Wrapper를 사용하므로 별도 Gradle 설치는 필요하지 않다. 실제 첨부된 semi(1).zip의 build.gradle 기준으로 Spring Boot 4.1.4, dependency-management 1.1.7, MyBatis 4.1.0, springdoc 3.2.1, JJWT 0.12.3, ojdbc17을 사용한다. Spring AI/Ollama는 사용하지 않아 관련 의존성과 BOM만 제외했다.

학원과 같이 STS에서 File → Import → Gradle → Existing Gradle Project로 backend 폴더를 가져오고 Gradle JVM을 Java 21 JDK로 설정한다. IntelliJ에서도 동일 폴더를 Gradle 프로젝트로 열 수 있다. 또는 PowerShell에서 다음과 같이 실행한다.

```powershell
cd backend
# 아래 예시는 실제 DBeaver 프로젝트 사용자 정보로 변경
$env:DB_URL = "jdbc:oracle:thin:@localhost:1521/XEPDB1"
$env:DB_USERNAME = "프로젝트사용자"
$env:DB_PASSWORD = "프로젝트비밀번호"
# JWT 서명 비밀키를 랜덤 32바이트로 생성 (실제 값을 코드/Git에 넣지 않는다)
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
.\gradlew.bat bootRun
```

Oracle SID 방식 환경이면 DB_URL이 jdbc:oracle:thin:@localhost:1521:xe 등일 수 있다. DBeaver의 실제 연결 설정에 맞춘다.
IDE에서 실행한다면 위 환경변수를 Run Configuration에 입력한다. JWT key를 변경하고 서버를 재시작하면 기존 토큰은 더 이상 유효하지 않다.
Swagger: http://localhost:8000/swagger-ui/index.html

## 4. API 계약

| 기능 | Method | URL | 로그인 | 성공 |
|---|---|---|---|---|
| 회원가입 | POST | /api/members | X | 201 |
| 로그인 | POST | /api/auth/login | X | 200 |
| 공지 목록 | GET | /api/posts | X | 200 |
| 공지 상세 | GET | /api/posts/{postNo} | X | 200 |
| 참여 등록 | POST | /api/posts/{postNo}/comments | O | 201 |
| 참여 조회/집계 | GET | /api/posts/{postNo}/comments | X | 200 |
| 참여 수정 | PUT | /api/comments/{commentNo} | O | 204 |
| 참여 삭제 | DELETE | /api/comments/{commentNo} | O | 204 |
| 로그인 상태 복원(보조) | GET | /api/members/me | O | 200 |

마지막 /me는 수업 AuthContext의 새로고침 대응을 그대로 활용하기 위한 보조 인증 API. 제출본의 필수 8개 기능은 변경하지 않음. 회원 프로필 수정 기능 아님.

POST /api/members 예시: {"memberId":"example1","memberPwd":"Example1234!","memberName":"김민수"}
POST /api/auth/login 예시: {"memberId":"demo01","memberPwd":"WineDemo1234!"}
로그인 응답: {"memberId":"demo01","memberName":"김민수","role":"ROLE_USER","accessToken":"...","refreshToken":"..."}
참여 등록/수정 요청: {"attendStatus":"Y","commentContent":"참석하겠습니다."}
로그인 후 Swagger Authorize에 accessToken 값만 입력. JWT 필터가 인증한 회원 번호를 사용하며 클라이언트가 memberNo를 직접 보내지 않는다.

목록 및 상세 조회는 {code:200,msg:"조회 성공",data:...} 형태.
참여 현황 data는 {yesCount,noCount,undecidedCount,comments:[...]} 형식. 댓글의 mine은 로그인 회원 본인인지 서버에서 계산한 boolean. 공개 응답에는 회원 로그인 ID, 번호, 비밀번호를 넣지 않는다.

## 5. React 실행 (VS Code 터미널)

```powershell
cd frontend
npm ci
Copy-Item .env.example .env
npm run dev
```

Node.js 20.19 이상(20.x) 또는 22.12 이상을 사용한다. 첨부된 semi-web의 package.json 의존성 범위와 package-lock.json의 실제 설치 버전을 유지했다. React 19.3.1, Axios 1.23.0, React Router DOM 7.18.8, Vite 8.4.6, React 플러그인 6.4.0.

http://localhost:5173 접속. 서버 8000번, 프론트 5173번. 실제 페이지는 DB 응답을 사용한다. 별도 목업 로그인 단축 버튼은 없다.
홈은 최근 게시글 3개, 공지 목록은 6개 전체, 상세는 작성일/모임일/시간/장소/본문 + 참여 현황과 등록·수정·삭제. 모바일에서는 두 열이 한 열로 바뀐다.

## 6. 발표 핵심 흐름 (참여 등록)

1. React CommentSection: 참석 여부와 한마디를 useState로 관리한다.
2. commentApi.createComment(postNo,dto) → Axios POST. 인터셉터가 Authorization: Bearer 헤더를 붙인다.
3. Spring Security JwtFilter가 서명·만료를 검사하고 AuthMapper에서 회원을 조회, CustomUserDetails를 SecurityContext에 등록한다.
4. Controller: URL에서 postNo, JSON에서 DTO, 인증 principal에서 memberNo를 받는다. @Valid가 DTO의 입력값을 검증한다.
5. Service: 모임 존재 확인 → 중복 참여 확인 → Comment.of로 VO 생성 → Mapper INSERT. UNIQUE 제약은 동시 등록도 방지한다.
6. 성공 시 HTTP 201. React가 GET을 다시 수행한다.
7. GET: Mapper가 회원과 참여 의사를 JOIN해 목록을 조회하고 GROUP BY로 상태별 COUNT를 구한다. Service가 DTO로 변환하고 없는 상태는 0으로 반환한다.
8. React는 응답을 상태에 저장하여 인원수와 목록을 갱신한다. 실제로 등록하거나 수정해야 DB 값이 바뀐다.

수정/삭제는 requireOwner로 공통 검증하고 UPDATE/DELETE WHERE 절에도 memberNo 조건을 넣는다.

SOLID: Controller(HTTP 요청), Service(업무 규칙), Mapper(SQL), DTO(입출력), VO(데이터), TokenService(토큰 묶음 발급), TokenUtil(토큰 생성·검증)에 책임을 분리. 실제 구현이 하나인 Service에 의미 없는 인터페이스를 추가하지 않았다. PasswordEncoder/UserDetailsService는 인터페이스에 의존. React는 공통 Axios, AuthContext, Layout을 재사용한다.

## 7. 필수 테스트 (실제 실행 후 체크)

- [ ] 가입 성공 201, 중복 가입 409, 비밀번호가 해시인지 DB 확인
- [ ] 정상 로그인 200, 틀린 비밀번호 401
- [ ] 비회원 공지 목록/상세/참여 현황 200
- [ ] 비회원 참여 등록 시 401
- [ ] 참석 등록 201 → 8명에서 9명으로 증가(데모 03 실행 가정)
- [ ] 같은 모임 중복 등록 409 (화면이 아닌 Swagger에서 직접 POST)
- [ ] 다른 상태로 수정 204 → 두 상태의 인원수 갱신
- [ ] 삭제 204 → 내 참여 의사가 없어지고 집계 감소
- [ ] 다른 회원 댓글 번호로 PUT/DELETE 호출 → 403
- [ ] 존재하지 않는 공지/참여 의사 번호 → 404
- [ ] 잘못된 상태 X, 누락된 상태 → 400
- [ ] 댓글 없는 모임 → 모두 0명
- [ ] 새로고침 시 로그인 상태 복원, 만료 토큰 401
- [ ] 홈 3개, 공지 6개, 상세 날짜와 장소 정확히 표시

.\gradlew.bat test: CommentService의 중복, 소유권, 빈 상태 집계, 본인 삭제 단위 테스트 5개 및 TokenUtil의 Access/Refresh 구분 테스트 2개 포함(총 7개). 실제 DB 통합 테스트는 별도로 해야 한다.

## 8. 수업 원본과의 비교 및 의도적 차이

- 참조 원본: 사용자가 첨부한 semi(1).zip 및 semi-web.zip. 원본 파일 자체는 변경하지 않았다.
- com.kh.wineparty의 도메인별 controller/model/{dao,dto,service,vo}, configuration/filter, exception, token으로 학원 구성에 맞췄다.
- 공지는 수업의 BoardMapper 방식(XML)을 적용하고 참여/회원 SQL은 어노테이션 Mapper를 사용한다. MyBatis Optional과 orElseThrow를 인증 및 단건 조회에 활용한다.
- TokenService와 TokenUtil을 나누고 AccessToken(15분), RefreshToken(1일)을 발급한다. 학원과 유사하게 React AuthContext에서 두 토큰을 저장·삭제한다. RefreshToken을 일반 인증에 쓸 수 없도록 JWT type을 구분한다. 재발급 API는 이번 범위에서 제외하여 AccessToken이 만료되면 재로그인한다. 서버 토큰 폐기 기능은 없다.
- /me 와 로그인 응답 모두 memberId, memberName, role 키를 일치시킨다. 회원 ROLE 컬럼이나 계정 상태 컬럼을 새로 추가하지 않는다. 서버에서 ROLE_USER를 부여한다.
- 승인된 기존 API 경로, PUT 수정, TB_MEMBER의 MEMBER_NO PK와 TB_COMMENT의 외래키/UNIQUE, 실제 DELETE는 유지한다. 수업의 MEMBER_ID PK, PATCH, 논리 삭제와 다른 이유는 기존 DB 설계 및 참여 재등록 정책 때문이다.
- VO의 setter/no-args, ApiResponse 공통 포맷, ApiException은 기존 와인파티 방식 유지. 업무 규칙과 HTTP 상태 코드가 바뀌지 않게 하기 위한 선택이다.
- JWT 필터는 SecurityFilterChain에 한 번만 등록한다. 인증 실패는 401, 다른 사람 참여 의사 수정/삭제는 403. JWT secret과 DB 환경변수는 학원 ZIP에서 복사하지 않는다.
- 공지 작성/수정/삭제, 첨부파일, Spring AI/Ollama, 관리자, 회원 관리, 모임 개최 자동 판단은 제외한다.
- 현황 집계와 목록은 두 SELECT를 사용하므로 동시 변경 시 짧은 불일치 가능성이 있다.
- 수업과 같이 useAuth를 AuthContext 파일에서 내보내고 useEffect에서 요청 상태를 초기화하도록 유지했다. 최신 ESLint의 해당 세 줄에만 예외 주석을 썼다(전체 규칙 비활성화 아님).
- SQL 스크립트의 실제 Oracle 연동, Swagger 및 브라우저 통합 시연은 로컬 환경에서 따로 검증해야 한다.

## 9. 빌드 검증

- 프론트엔드: semi-web의 lockfile로 npm ci 성공, npm run lint 성공(위 예외 주석 적용), npm run build 성공.
- 백엔드: 학원 원본과 같은 Gradle 9.9.4 Wrapper 파일과 Java 21 toolchain 설정을 적용했다. 공식 Gradle 9.9.4 배포본의 SHA256 검증 및 완전한 Java 21 JDK 확보에 성공했다. 하지만 제작 환경에서 Spring Boot 4.1.4 Gradle 플러그인 의존성을 해석하지 못하여 컴파일 전 단계에서 중단됐다. 실제 컴파일/테스트 7개/bootJar 검증은 미완료. 학원과 동일한 인터넷 연결 및 캐시가 있는 환경에서 실행해야 한다. 버전을 임의 변경하지 않았다.
- 기존 Maven/Gradle ZIP은 별도 보존하고 이 버전만 새로 제작했다.


## 개발 기록 및 학습 자료

제작 환경에서 백엔드 빌드가 중단됐던 이후, 1월 1~2일 실제 Windows PC의 STS에서 서버 실행, Swagger, Oracle 연동 및 React의 정상 CRUD 흐름을 직접 확인했다. 학원 PC 실행 및 예외 요청 테스트는 남아 있다.

- [개인 프로젝트 학습 기록](dev-log/2027-01-01-02.md)
- [SQL · React · Spring Boot · 전체 요청 흐름 구조도](docs/README.md)

공개 저장소에는 실제 로컬 설정을 포함하지 않았다. 학원과 같은 IDE 실행 방식을 유지하려면 프로젝트 전용 DB 접속 정보와 JWT 비밀키를 자신의 로컬 STS 실행 환경에 입력한다. 직접 작성한 개인 설정값은 Git에 커밋하지 않는다.
