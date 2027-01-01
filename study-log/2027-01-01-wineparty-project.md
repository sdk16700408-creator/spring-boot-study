# 2027.01.01~02 — 즐거운 와인파티 개인 프로젝트 구현 및 검증

## 오늘의 목표와 현재 수준
학원에서 배운 semi(Spring Boot)와 semi-web(React)의 회원가입·인증·게시판·댓글 구조를 복습하며, 모임 참여 의사 관리 CRUD를 응용한다. 기능을 많이 추가하는 것보다 승인된 기획 범위의 구현 및 이해를 우선한다. 구현은 AI의 도움을 많이 받았으며, 아직 기존 학원 코드와 개인 프로젝트 코드를 독립적으로 설명하거나 작성하는 수준은 아니다. 남은 일정은 흐름 이해, 예외 검증, 발표 연습에 집중한다.

## 오늘 실제로 한 일
- Maven 버전은 보존하고 학원 semi/semi-web의 최신 구성에 맞춘 Gradle 기반 프로젝트를 준비했다.
- DBeaver: 기존 HOSPITAL 스키마와 분리한 WINEPARTY 사용자를 생성하고 Oracle 21c XE(XEPDB1)에 접속했다. 01_schema → 02_seed → 03_demo_data → 04_verify 순서로 SQL을 실행했다.
- STS: Java 21 / Gradle / Spring Boot 서버를 8000번 포트에서 실행했다. DB 접속 정보는 로컬에서만 설정했다.
- Swagger: 공지 목록 6건(200), 101번 상세(200), 없는 9999번 공지(404), 참여 현황 8명 참석·2명 불참·3명 미정(200)을 확인했다.
- VS Code: 기존 semi-web을 보존하고 별도 frontend 폴더를 열어 npm ci / npm run dev를 실행했다.
- 실제 웹사이트에서 회원가입·로그인·참여 등록, 수정·삭제를 직접 확인했다. DBeaver SELECT와 JOIN으로 새 회원과 101번 모임의 참석(Y) 행이 실제 저장된 것도 확인했다.
- SQL/React/Spring Boot/전체 요청 흐름 학습용 구조도를 작성했다.

## 승인된 기획서 대비
필수 기능(회원가입, 로그인, 공지 목록·상세, 참여 의사 CRUD 및 상태별 집계)은 유지했다. 실제 참가 확정, 정원 제한, 결제, 채팅을 추가하지 않았다. 공지 자체의 작성·수정·삭제는 시간이 남으면 만드는 선택 기능으로 미구현 상태다.
- TB_POST에 MEETING_DATE와 MEETING_LOCATION을 분리: 목록과 상세에서 날짜·시간·장소를 쉽게 표시하고 추후 정렬에 활용할 수 있다.
- GET /api/members/me 추가: 새로고침 후 인증 상태 복원을 위한 보조 API.
- 동일 회원의 동일 모임 참여를 UNIQUE(POST_NO,MEMBER_NO)로 보장한다.
- 추가 기능보다 기존 범위를 보완한다.

## 구현 구조
- React: main.jsx → BrowserRouter → AuthProvider → App → Layout/Outlet → 각 기능 컴포넌트.
- API: commentApi.js / memberApi.js / postApi.js → axios.js (인터셉터) → REST API.
- Spring Boot: SecurityFilterChain/JwtFilter → DispatcherServlet → Controller → Service → Mapper → Oracle.
- DB: TB_MEMBER(회원), TB_POST(모임), TB_COMMENT(참여 의사). 회원·공지와 참여 의사는 각각 1:N.
- 쿼리: JOIN으로 회원명 조회, GROUP BY ATTEND_STATUS + COUNT(*)로 인원 집계.
- 요청 DTO는 Validation으로 검사한다. JWT를 검증한 인증 객체에서 회원 번호를 얻고 클라이언트의 회원 번호 입력을 신뢰하지 않는다.
- 등록 201, 수정/삭제 204(빈 본문), 조회 200 JSON. 성공 후 refresh 상태를 변경하고 useEffect로 참여 목록·집계를 다시 조회한다.

## 검증 현황
| 항목 | 결과 |
| --- | --- |
| 서버 시작, Swagger, DB 연결 | 확인 |
| 공지 목록·상세·404 | 확인 |
| 참여 현황 조회 및 집계 | 확인 |
| 회원가입·로그인·참여 등록 및 DB 저장 | 직접 확인 |
| 참여 수정·삭제·재등록 | 사용자 직접 테스트 성공 보고 |
| 중복 등록, 타인 수정·삭제, 미인증 요청, JWT 만료 | 코드 구현됨; 독립 테스트 필요 |
| 학원 PC에서 실행 | 미검증 |

## 남은 과제
- 1/2: SQL 자료형·제약조건·JOIN, 패키지 구조, 공지 조회, 회원가입 이해.
- 1/3: Spring Security·JWT, React useState/useEffect/useContext, Axios, 참여 CRUD 및 예외 처리 추적.
- 1/4: 환경 이전 점검, 5분 발표 및 꼬리 질문 연습.
- 1/5: 최종 발표.

## 보안과 한계
이 프로젝트는 로컬 교육용이다. 실제 DB 계정·비밀번호, JWT 서명키, 개인 테스트 회원 정보, 실행 캡처는 저장소에 올리지 않는다. 소스의 application.yml은 환경변수 참조 형태를 유지한다. SQL의 가상 회원과 데모 로그인 정보는 교육용 fixture이며 실제 배포 금지. JWT refresh token은 발급·저장하지만 재발급 API/서버 측 폐기 기능은 아직 없다. 코드 작성에 AI 도움을 받았음을 숨기지 않으며, 모든 기능을 혼자 설계·구현할 수 있다고 주장하지 않는다.

[와인파티 프로젝트 소스](../projects/wineparty/README.md)

[구조 학습용 다이어그램 4장](../projects/wineparty/docs/README.md)
