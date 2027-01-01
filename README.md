# 02. Spring Boot 공부

학원에서 Spring Boot와 React를 배우면서 작성한 학습 기록.

## 학습 기록

| 날짜 | 내용 |
| --- | --- |
| 2026.12.16 | [React와 Spring Boot 연동](study-log/2026-12-16-react-springboot.md) |
| 2026.12.17 | [부산 맛집 공공 API와 카카오맵](study-log/2026-12-17-public-api-kakao-map.md) |
| 2026.12.18 | [부산 맛집 리뷰 등록과 조회](study-log/2026-12-18-food-reviews.md) |
| 2026.12.21 | [회원가입과 Spring Security 로그인 인증](study-log/2026-12-21-member-auth-security.md) |
| 2026.12.22 | [JWT 로그인, 인증 필터, 인가](study-log/2026-12-22-jwt-auth-filter.md) |
| 2026.12.23 | [회원 관리 API 확장, JWT 필터 개선 및 SOLID](study-log/2026-12-23-member-management-solid.md) |
| 2026.12.24 | [게시판 작성, 파일 업로드, 페이징 및 상세 조회](study-log/2026-12-24-board-upload-pagination.md) |
| 2026.12.28 | [게시글 수정·삭제, 댓글 작성·조회와 공개 API](study-log/2026-12-28-board-update-delete-comments.md) |
| 2026.12.29 | [React 회원가입·JWT 로그인과 인증 상태 관리](study-log/2026-12-29-react-jwt-auth-context.md) |
| 2026.12.30 | [React 회원 관리, 게시판 페이징·상세 조회·댓글·삭제](study-log/2026-12-30-react-member-board-comments.md) |
| 2026.12.31 | [React 게시글 작성·수정, Spring AI와 Ollama 연동](study-log/2026-12-31-react-board-form-ollama.md) |
| 2027.01.01~02 | [즐거운 와인파티 개인 프로젝트 구현 및 검증](study-log/2027-01-01-wineparty-project.md) |

## 개인 프로젝트

- [즐거운 와인파티 — 모임 참여 의사 CRUD](projects/wineparty/README.md)
- [프로젝트 구조 학습 지도 4장](projects/wineparty/docs/README.md)

## 복습 중인 내용

- Spring Boot와 MyBatis를 이용한 회원 CRUD
- React의 useState, useEffect
- Axios 요청과 응답 처리
- CORS, @RequestBody, 유효성 검사
- 공공 API 호출, 맛집 상세 조회, 지도 출력
- 리뷰 등록 및 조회, 요청·응답 객체 분리, Builder와 Stream
- 회원가입, BCrypt 비밀번호 해싱, 도메인 규칙과 중복 검사
- 예외 처리, AOP, @Transactional의 Commit/Rollback
- Spring Security 로그인 인증, UserDetails, Session과 JWT 개념
- JWT 발급·검증, JwtFilter, SecurityContext, 인증과 인가, /me 조회
- 공개 API의 JWT 필터 제외 조건, Optional, 비밀번호 변경·회원탈퇴, DTO 검증
- SOLID, 인터페이스 의존과 동적 바인딩, 요청 데이터의 흐름 추적
- MultipartFile, Java NIO, UUID 파일명, 선택적 파일 첨부와 파일 저장 인터페이스
- MyBatis XML Mapper, Oracle 시퀀스 및 NULL 바인딩, OFFSET 페이징
- 목록·상세 조회 데이터 분리, 정적 팩토리 메소드 of/from, Optional 예외 처리
- PATCH/DELETE, 작성자 권한 검증, 논리 삭제, MyBatis 동적 SQL 및 @Param 바인딩
- 댓글의 1:N 관계, Oracle DEFAULT, DTO 목록 변환(Stream map), GET 공개 인가와 API 분리 설계

- Context API와 커스텀 훅, Axios 요청 인터셉터, 새로고침 시 인증 복원, PrivateRoute
- 비밀번호 변경·회원 탈퇴, React Router 동적 경로, 페이징과 배열 누적, Promise 비동기 응답
- Props로 댓글 영역 연결, map의 JSX 반환, POST 성공 후 Effect 재조회, 작성자 조건부 렌더링과 삭제 처리

- FormData와 첨부 파일, 작성·수정 공통 폼, POST/PATCH와 작성자 권한, /me 응답 키 디버깅
- Ollama와 Gemma3, Spring AI ChatClient/시스템 프롬프트, 단발 API의 무상태성, React AI 요청·로딩 처리와 YAML 디버깅

아직 혼자 코드를 작성할 때 막히는 부분이 많아서 수업 내용과 헷갈렸던 부분을 같이 기록하려고 한다.
