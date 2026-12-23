# 2026.12.23 회원 관리 API 확장, JWT 필터 개선 및 객체지향 설계

전날 실습한 Spring Security + JWT 인증을 회원 정보 변경 기능에 연결했다. 수업에서 제공된 코드와 확인한 동작, 개인 숙제 진행 상황을 구분해서 기록한다. 운영 환경의 보안 검증이나 독립 구현 완료를 의미하지 않는다.

**사용 기술:** Java, Spring Boot, Spring Security, JWT(JJWT), MyBatis, Oracle, Jakarta Validation, Swagger/OpenAPI, Lombok.

## 1. 요청 처리 흐름 복습

```text
Client (Swagger / React)
  → 내장 Tomcat (HTTP 요청 수신)
  → Servlet Filter Chain / Spring Security Filter Chain
      → JwtFilter: 공개 API는 JWT 검증 생략
      → AuthorizationFilter: permitAll / authenticated / 권한 확인
  → DispatcherServlet
      → HandlerMapping / HandlerAdapter
      → ArgumentResolver, MessageConverter, 유효성 검사
  → Controller → Service → Mapper → Oracle
  ← 반환값 / HTTP 응답
```

서버 구동 시 main, 빈 등록과 의존성 주입이 이뤄지고, 개별 HTTP 요청 처리 시에는 준비된 객체를 사용한다. Controller 호출 전에는 인증 필터가 실행되며, @RequestBody는 JSON을 DTO로 변환하고 @AuthenticationPrincipal은 인증 객체의 principal을 컨트롤러 인자로 전달한다.

## 2. 회원가입·로그인·내 정보 조회의 데이터 흐름

| API | 입력 | 핵심 처리 | 응답 |
| --- | --- | --- | --- |
| POST /api/members | 회원가입 DTO | 중복 조회 → BCrypt 해싱 → Member 생성 → INSERT | 201 |
| POST /api/auth/login | 아이디·비밀번호 JSON | AuthenticationManager → 사용자 조회·비밀번호 대조 → JWT 생성 | 회원 정보 및 토큰 |
| GET /api/members/me | Authorization 헤더 | JWT 검증 → DB 회원 조회 → 인증 정보 구성 → principal 추출 | 200, 사용자 정보 JSON |

**로그인과 다음 보호 API 요청은 서로 독립적인 HTTP 요청이다.** 로그인 때 발급받은 Access Token을 다음 요청의 Authorization 헤더로 보내고, 현재 실습에서는 요청마다 DB에서 회원 정보를 다시 조회한다.

```text
로그인:
AuthController → AuthService
  → AuthenticationManager.authenticate()
  → DaoAuthenticationProvider
    → UserDetailsServiceImpl.loadUserByUsername()
      → AuthMapper → Oracle → Member
    ← CustomUserDetails
    → PasswordEncoder.matches(평문, 저장된 해시)
  ← Authentication (principal = CustomUserDetails)
  → TokenService → TokenUtil → JWT 문자열 2개
  → LoginResponseDto → JSON

내 정보 조회:
JWT 문자열 → TokenUtil.parseJwt() → Claims
  → getSubject() → String 회원 ID
  → UserDetailsService → AuthMapper → Oracle
  → CustomUserDetails → Authentication
  → SecurityContextHolder → AuthorizationFilter
  → DispatcherServlet → @AuthenticationPrincipal
  → MemberController.me() → JSON
```

## 3. 트러블슈팅: 공개 API도 만료 토큰 때문에 401

Swagger 로그인 요청에 이전에 등록한 만료된 Bearer 토큰이 포함되어 401 오류가 발생했다. 로그인은 permitAll로 설정했지만, 그보다 먼저 실행되는 커스텀 JwtFilter가 파싱 예외를 처리하고 응답을 끝냈기 때문이다.

처음에는 URI만 비교하여 /api/auth/login과 /api/members의 필터 실행을 생략했다. 그러나 회원가입 POST뿐 아니라 같은 URI의 비밀번호 변경 PATCH와 회원탈퇴 DELETE도 JWT 검증을 생략하게 되는 문제가 생겼다. 보호 API에는 인증 정보가 준비되어야 한다.

수업에서 수정한 코드:

```java
@Override
protected boolean shouldNotFilter(HttpServletRequest request)
        throws ServletException {
    return request.getRequestURI().equals("/api/auth/login")
        || ("POST".equals(request.getMethod())
            && request.getRequestURI().equals("/api/members"));
}
```

- true: 해당 JwtFilter의 doFilterInternal을 실행하지 않고 다음 필터로 이동한다. 전체 Security 필터 체인을 건너뛰는 것은 아니다.
- false: JWT가 존재하면 검증하고, 없으면 다음 필터로 넘겨 접근 규칙으로 판단한다.
- SecurityConfig는 회원가입과 로그인 POST에 permitAll을 적용하고, 그 외 보호 API에 authenticated를 적용한다.
- URI와 HTTP 메소드를 함께 고려해야 한다. 로그인 예외도 POST로 제한하고 Bearer 형식 검사를 강화하는 것은 후속 개선안이다.

추가로 AuthMapper의 단건 조회 반환 타입을 `Optional<Member>`로 바꾸고, UserDetailsServiceImpl에서 조회 결과가 없으면 orElseThrow로 UsernameNotFoundException을 발생시키도록 작성했다. 활성 회원만 조회하는 STATUS = 'N' 조건도 사용한다.

```java
Member user = authMapper.loadUser(username)
    .orElseThrow(() -> new UsernameNotFoundException("존재하지 않는 회원입니다."));
```

## 4. PATCH /api/members — 비밀번호 변경 (수업 구현)

기존 비밀번호와 새 비밀번호를 UpdatePasswordDto의 필드로 받아 @Valid로 입력 형식을 검증한다. 변경 대상 아이디는 요청 JSON에서 신뢰하지 않고 JWT 필터가 구성한 인증 정보에서 얻는다. 토큰이 탈취될 가능성을 고려하여 현재 비밀번호도 검증한다.

```java
@PatchMapping
public ResponseEntity<Void> changePassword(
        @RequestBody @Valid UpdatePasswordDto upd,
        @AuthenticationPrincipal CustomUserDetails user) {
    memberService.chagePassword(user, upd);
    return ResponseEntity.ok().build();
}
```

```java
@Transactional
public void chagePassword(CustomUserDetails user, UpdatePasswordDto upd) {
    String memberPwd = upd.getMemberPwd();
    String encodedPwd = user.getPassword();
    matchingPassword(memberPwd, encodedPwd);

    String newPassword = passwordEncoder.encode(upd.getUpdatePwd());
    memberMapper.changePassword(user.getUsername(), newPassword);
}
```

```java
@Update("UPDATE SEMI_MEMBER SET MEMBER_PWD = #{newPassword} "
      + "WHERE MEMBER_ID = #{username} AND STATUS = 'N'")
void changePassword(@Param("username") String username,
                    @Param("newPassword") String newPassword);
```

PasswordEncoder.matches(평문, 저장 해시)는 boolean을 반환한다. 불일치할 때 예외를 발생시키려면 !matches(...)를 사용한다. 새 비밀번호만 encode하여 저장한다. @Param 이름은 SQL의 #{} 플레이스홀더 이름과 맞춘다. @Transactional은 트랜잭션 경계를 제공하며, 일반적인 기본 롤백 대상은 전파된 RuntimeException 및 Error이다. 원래 수업 코드의 메소드명 chagePassword 오타는 호출 관계 설명을 위해 유지했다.

## 5. DELETE /api/members — 회원탈퇴 (수업 구현)

String, Map, DTO 세 가지 Body 처리 방식을 비교하고, 필드 단위 유효성 검증을 위해 PasswordDto + @Valid 방식을 선택했다.

```java
@DeleteMapping
public ResponseEntity<Void> deleteByPassword(
        @AuthenticationPrincipal CustomUserDetails user,
        @Valid @RequestBody PasswordDto password) {
    memberService.deleteByPassword(user, password.getPassword());
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
}
```

```java
public void deleteByPassword(CustomUserDetails user, String password) {
    matchingPassword(password, user.getPassword());
    memberMapper.deleteByPassword(user.getUsername());
}

private void matchingPassword(String rawPassword, String encodedPassword) {
    if (!passwordEncoder.matches(rawPassword, encodedPassword)) {
        throw new CustomAuthenticationException("비밀번호가 일치하지 않습니다.");
    }
}
```

```sql
UPDATE SEMI_MEMBER
   SET STATUS = 'Y'
 WHERE MEMBER_ID = #{username}
   AND STATUS = 'N'
```

DB에서 행을 물리적으로 삭제하지 않고 STATUS를 변경하는 soft delete 방식이다. 수업 중 DBeaver 화면에서 대상 회원의 STATUS가 'Y'로 바뀐 것을 확인했다. 기존 JWT 문자열 자체가 즉시 사라지지는 않지만, 이 실습의 보호 API는 매 요청에 활성 회원을 조회하기 때문에 탈퇴 회원 조회가 실패하면 인증을 거부한다. 토큰 폐기·재발급 정책은 별도의 과제다.

비밀번호 변경과 탈퇴에 중복된 비교 로직을 private void matchingPassword()로 추출했다. 성공하면 다음 문장으로 진행하고 실패하면 예외가 발생한다. 로그에 입력 비밀번호나 사용자 객체 전체를 출력하지 않도록 주의해야 한다.

## 6. SOLID와 동적 바인딩

| 원칙 | 수업에서 배운 핵심 |
| --- | --- |
| SRP | 변경 이유와 책임을 분리한다. TokenUtil은 토큰 생성·검증, TokenService는 발급 정책, AuthService는 인증 흐름을 담당한다. |
| OCP | 새로운 동작을 추가하기 쉬우면서 기존 코드를 불필요하게 수정하지 않도록 설계한다. |
| LSP | 하위 타입으로 대체해도 상위 타입의 행동 계약을 깨지 않는다. |
| ISP | 사용하는 기능에만 의존하도록 인터페이스를 분리한다. |
| DIP | 구체 구현보다 추상화에 의존한다. |

회원가입 뒤 이메일을 보내다가 문자 발송으로 요구사항이 바뀌는 예시에서, 알림 발송을 별도 책임으로 분리하고 인터페이스를 통해 구현체를 바꾸는 방식을 생각했다. 이메일·SMS 발송은 실제 구현하지 않은 설계 예시다.

실제 프로젝트에서는 MemberService가 PasswordEncoder 인터페이스 타입에 의존하고 SecurityConfig에서 BCryptPasswordEncoder 객체를 Bean으로 등록한다.

```java
private final PasswordEncoder passwordEncoder;

// SecurityConfig
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

```java
String newPassword = passwordEncoder.encode(upd.getUpdatePwd());
```

컴파일 시에는 참조변수 타입의 메소드 계약을 확인하고, 실행 시에는 실제 객체의 오버라이딩된 encode()가 호출된다(동적 바인딩). PasswordEncoder라는 추상화에 의존하면 호출 코드와 구현체를 분리할 수 있어 DIP와 OCP를 함께 이해하는 예시가 된다. 실제 해싱 알고리즘 교체 시 기존 저장 해시의 호환성도 고려해야 한다.

## 7. 개인 숙제 — POST/PATCH/GET 요청 흐름과 이름 변경 (진행 중)

- 회원 이름 변경: PATCH /api/members/name
- 요청 JSON: {"memberName": "새 이름"} 및 Authorization 헤더
- 회원 아이디는 @AuthenticationPrincipal CustomUserDetails에서 얻기
- UpdateNameDto 생성 및 @NotBlank, @Size(max = 8) 적용 (기존 DB 컬럼 길이 기준의 실습 설계)
- Controller와 Service의 changeName 메소드 작성 및 연결
- Swagger에서 새 PATCH 경로가 표시되는 것을 스크린샷으로 확인함
- Mapper UPDATE 연결 및 실제 DB 반영 테스트는 아직 확인하지 않음

```java
// 개인 실습에서 작성한 Controller 부분
@PatchMapping("/name")
public ResponseEntity<Void> changeName(
        @Valid @RequestBody UpdateNameDto upd,
        @AuthenticationPrincipal CustomUserDetails user) {
    memberService.changeName(user, upd);
    return ResponseEntity.ok().build();
}
```

Service에서 user.getUsername()과 upd.getMemberName()으로 String 두 개를 추출한다. 다음 단계에서 Mapper에게 두 값을 전달해 활성 회원의 MEMBER_NAME만 변경할 예정이다. Mapper 반환값을 확인하는 테스트와 GET /api/members/me 재조회도 남아 있다.

## 8. 확인 결과, 학습 회고 및 다음 단계

- [x] 수업에서 JWT 필터의 공개 API 제외 조건을 HTTP 메소드 기준으로 개선한 코드 확인
- [x] 비밀번호 변경·탈퇴의 DTO, Controller, Service, Mapper 수업 코드 정리
- [x] 탈퇴 후 STATUS = 'Y' DB 화면 확인
- [x] SOLID 및 동적 바인딩을 기존 인터페이스 의존 코드와 연결
- [x] 이름 변경 DTO, Controller, Service 작성 및 Swagger 경로 등록 확인
- [ ] 이름 변경 Mapper 연결, 유효성 실패/토큰 누락·만료/정상 토큰 테스트, DB 결과와 /me 검증
- [ ] 회원가입, 로그인, 내 정보 조회의 상세 실행 흐름을 각각 스스로 그림으로 재현
- [ ] UPDATE 영향 행 수 확인, 비밀번호 길이 정책 일관화, 민감정보 로깅 제거
- [ ] Access/Refresh 토큰 용도 검증, 로그아웃·재발급·폐기 정책 보완

백지에 요청 흐름을 그리면서 클래스 이름과 역할은 기억하지만 구체적인 호출 순서, 인자·매개변수·반환 타입, 데이터가 어느 객체에 들어가는지 설명하는 연습이 부족하다는 점을 확인했다. 앞으로 작은 기능을 직접 구현하고 매 단계에서 입력 → 처리 → 반환을 추적한 뒤 Swagger와 DB로 검증하고 구두 설명하는 방식으로 학습할 예정이다.

실제 회원 데이터, 비밀번호 및 해시, 토큰 문자열, 서명 비밀키는 보안을 위해 문서에 포함하지 않았다.
