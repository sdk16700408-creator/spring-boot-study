# 2026.12.21 회원가입과 Spring Security 로그인 인증

오늘은 회원가입 기능에서 아이디 중복 검사와 비밀번호 해싱, 트랜잭션 처리를 배우고, Spring Security를 이용한 로그인 인증으로 넘어갔다. 이전 맛집 리뷰 등록처럼 Controller, Service, Mapper를 나눴지만 이번에는 인증을 직접 처리하지 않고 Spring Security에 맡기는 부분이 추가됐다.

처음 설명을 들을 때는 세션과 JWT, 인증 클래스 이름을 통째로 외우는 느낌이었다. 코드를 외우기보다 아이디와 비밀번호가 어느 객체에 들어가고 어떤 메소드에서 반환되는지 따라가며 정리하려고 한다.

## 회원가입 API와 객체의 책임

회원가입 주소는 POST /api/members이다. MemberDto에는 사용자가 입력하는 memberId, memberPwd, memberName만 둔다. ROLE_USER와 같은 권한은 사용자가 정하지 못하도록 도메인 객체 생성 시 서버에서 설정한다.

```java
@PostMapping
public ResponseEntity<Void> insertMember(@Valid @RequestBody MemberDto member) {
    memberService.insert(member);
    return ResponseEntity.status(201).build();
}
```

| 검사 또는 처리 | 담당하는 곳 | 이유 |
| --- | --- | --- |
| 필수 입력, 글자 수, 형식 검사 | Request DTO, @Valid | 요청값 자체의 유효성 검사 |
| 아이디 중복 검사 | Service, Mapper | DB 데이터를 조회해야 판단할 수 있음 |
| 비밀번호 해싱 | Service, PasswordEncoder | 스프링 빈을 이용하는 처리 |
| 신규 회원 ROLE_USER 설정 | Member.create() | 객체 생성 시 적용하는 도메인 규칙 |
| 회원 저장 | MemberMapper | SQL 실행 |

```java
@Transactional
public void insert(MemberDto member) {
    int count = memberMapper.countByMemberId(member.getMemberId());

    if (count > 0) {
        throw new DuplicateIdException("이미 존재하는 아이디 입니다.");
    }

    Member m = Member.create(
        member.getMemberId(),
        passwordEncoder.encode(member.getMemberPwd()),
        member.getMemberName()
    );

    int result = memberMapper.insertMember(m);
    if (result < 1) {
        throw new FailInsertMemberException("회원가입에 실패했습니다.");
    }
}
```

수업 코드의 실패 메시지만 의미에 맞게 정리했다. PasswordEncoder 빈은 BCryptPasswordEncoder를 반환하도록 설정했다. encode()는 평문 비밀번호를 복원 가능한 암호문으로 바꾸는 것이 아니라 단방향 해시를 만든다. 로그인에서는 encode()를 다시 호출해 문자열끼리 비교하는 것이 아니라 matches()로 확인한다.

```java
@Insert("INSERT INTO SEMI_MEMBER(MEMBER_ID, MEMBER_PWD, MEMBER_NAME, ROLE) "
      + "VALUES(#{memberId}, #{memberPwd}, #{memberName}, #{role})")
int insertMember(Member member);

@Select("SELECT COUNT(*) FROM SEMI_MEMBER WHERE MEMBER_ID = #{memberId} AND STATUS = 'N'")
int countByMemberId(String memberId);
```

처음에는 MemberMapper로 사용자 존재 여부를 먼저 확인한다. 최신 SQL은 ROLE 컬럼까지 INSERT한다. 실제 중복 가입을 확실히 막으려면 동시에 들어오는 요청까지 고려하여 DB의 UNIQUE 제약조건과 충돌 처리도 필요하다.

회원가입 흐름: JSON → MemberDto → MemberController → MemberService → Member.create() → MemberMapper → SEMI_MEMBER → 201 Created

## 예외 처리, AOP와 트랜잭션

@Transactional을 붙이지 않았을 때와 붙였을 때 INSERT 후 예외가 발생하면 DB 저장 결과가 달라지는 이유를 공부했다. 우리가 직접 commit()이나 rollback()을 호출하지 않더라도, Spring의 트랜잭션 관리자가 정상 종료 시 Commit하고 롤백 조건에 맞는 예외가 전파되면 Rollback한다.

```text
Controller
    ↓
Service 프록시 (AOP)
    ↓ 트랜잭션 시작
MemberService.insert()
    ↓
Mapper → Oracle
    ↓
정상 종료 → Commit
예외 전파 → Rollback (롤백 조건 충족 시)
```

AOP는 여러 기능에 공통으로 적용되는 관심사를 비즈니스 로직과 분리하는 방식이다. 프록시가 실제 Service 메소드 호출 전후를 감싸 트랜잭션을 관리하는 것이 이번 수업의 예이다.

| 구분 | 의미 |
| --- | --- |
| Checked Exception | 컴파일러가 catch 또는 throws 처리를 요구하는 예외 |
| Unchecked Exception | RuntimeException의 하위 예외 등, 해당 처리를 컴파일러가 강제하지 않는 예외 |
| NullPointerException | null인 참조로 메소드나 필드에 접근할 때 발생하는 RuntimeException |
| throw | 예외 객체를 실제로 던짐 |
| throws | 메소드 선언에서 전파 가능한 예외를 표시 |

DuplicateIdException과 FailInsertMemberException은 RuntimeException을 상속한다. Spring 트랜잭션의 기본 롤백 대상은 RuntimeException과 Error이며, Checked Exception은 필요하면 rollbackFor로 따로 지정한다. 예외를 내부에서 catch하여 삼키면 일반적으로 프록시까지 예외가 전파되지 않아 롤백되지 않을 수 있다. 기본 프록시 방식에서는 같은 객체 내부의 메소드 직접 호출도 @Transactional을 새로 적용하지 못할 수 있다.

GlobalExceptionHandler(@RestControllerAdvice)는 Controller에서 전파된 예외를 받아 ErrorResponse(code, msg, data) 형태의 HTTP 응답으로 바꾼다. 회원 중복은 수업 코드에서 400으로 처리하지만 409 Conflict도 적절한 선택이다. 트랜잭션의 롤백과 클라이언트에 표시할 HTTP 응답은 서로 다른 책임이다.

## 세션 방식에서 JWT 방식으로 넘어가는 이유

기존 세션 방식은 로그인에 성공한 사용자의 인증 정보를 서버의 HttpSession에 저장하고 브라우저에는 JSESSIONID 쿠키를 전달한다. 브라우저는 쿠키의 전송 조건이 맞는 요청에 식별자를 같이 보낸다.

```text
로그인 → Server A (세션 저장) → Set-Cookie: JSESSIONID
다음 요청 → Server B (같은 세션이 없으면 인증 상태를 알 수 없음)
```

서버 자체 메모리에만 세션을 두면 여러 인스턴스 사이에서 상태를 유지하는 문제가 생긴다. Sticky Session은 같은 사용자 요청을 같은 서버로 보내는 방법이지만 부하 불균형, 서버 장애, 배포 시 세션 유실 등의 문제가 남는다. 공유 세션 저장소를 사용하는 방법도 있다. 모바일 앱과 다른 origin의 SPA에서는 쿠키 저장 및 전송, CORS와 credentials 설정 등을 따로 고려해야 한다.

이번에 배운 토큰 기반 인증에서는 요청마다 토큰을 검증해 요청자를 확인하는 방향으로 생각한다. JWT는 JSON Claims를 전달하는 표준 형식이며 보통 Header, Payload, Signature의 세 부분을 사용한다. 서명은 위변조를 확인하는 것이지 내용을 숨기는 암호화 기능은 아니다.

| 구분 | 역할 |
| --- | --- |
| Access Token | 보호된 API 요청에 사용, 상대적으로 짧은 만료시간 |
| Refresh Token | Access Token 재발급에 사용, 상대적으로 긴 만료시간 |

토큰 탈취에 대비해 Access Token의 유효기간을 짧게 설정할 수 있지만, 자주 로그인해야 하는 불편을 줄이기 위해 Refresh Token을 사용한다. 재발급 토큰의 폐기 또는 회전 정책을 두고 로그아웃을 처리할 수 있다. 이미 발급된 Access Token은 별도의 무효화 정책이 없으면 만료 전까지 유효할 수 있다. 로그아웃과 토큰 폐기 정책 때문에 서버 상태가 전혀 필요 없다는 뜻은 아니다.

오늘은 JWT를 쓰는 이유와 두 토큰의 역할을 배웠다. JWT 생성, 검증 필터, 재발급 및 로그아웃은 아직 구현하지 않았다.

## 로그인 전용 DTO와 Controller

회원가입 DTO를 로그인에도 사용하면 이름을 보내지 않았는데 memberName의 @NotBlank 검사가 실행된다. 로그인에는 아이디와 비밀번호만 필요하므로 LoginRequestDto를 auth 패키지에 분리했다.

```java
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequestDto {
    @Pattern(regexp = "^[a-zA-Z0-9]*$")
    @Size(min = 5, max = 20)
    @NotBlank
    private String memberId;

    @Pattern(regexp = "^[a-zA-Z0-9]*$")
    @Size(min = 8, max = 13)
    @NotBlank
    private String memberPwd;
}
```

위 코드는 수업 제약조건을 발췌한 것이다. 수업 코드의 검증 메시지는 생략했다. @ToString으로 평문 비밀번호가 로그에 출력되지 않도록 해당 애노테이션을 생략하거나 필드를 제외하는 것이 좋다. 비밀번호 길이와 문자 정책 역시 실제 서비스에서는 별도로 설계해야 한다.

```java
// AuthController
@PostMapping("/login")
public ResponseEntity<?> login(@Valid @RequestBody LoginRequestDto lrd) {
    authservice.login(lrd);
    return ResponseEntity.ok(null);
}
```

@RequestMapping("/api/auth")와 합쳐서 최종 주소는 POST /api/auth/login이다. 현재 Controller는 인증 메소드를 호출하고 빈 응답을 반환하는 단계이다. JWT를 반환하는 코드는 아직 없다.

## AuthenticationManager에 실제 인증 맡기기

SecurityConfig에서 BCryptPasswordEncoder와 AuthenticationManager를 Bean으로 등록했다. 기본 폼 로그인과 HTTP Basic은 비활성화하고 직접 만든 JSON 로그인 API를 이용하는 구조로 진행했다.

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

@Bean
public AuthenticationManager authenticationManager(
        AuthenticationConfiguration authConfig) throws Exception {
    return authConfig.getAuthenticationManager();
}
```

AuthenticationManager는 인증 요청을 적절한 Provider에게 맡긴다. 일반적인 DB 기반 인증에서는 ProviderManager가 DaoAuthenticationProvider를 이용하고, Provider는 UserDetailsService로 회원을 찾은 후 PasswordEncoder.matches()로 비밀번호를 검사한다.

```text
[직접 작성한 코드]
AuthController → AuthService
    ↓ UsernamePasswordAuthenticationToken (입력 ID / PW)
[Spring Security]
AuthenticationManager → ProviderManager → DaoAuthenticationProvider
    ↓
[직접 작성한 코드]
UserDetailsServiceImpl → AuthMapper → SEMI_MEMBER
    ↑ Member 반환 → CustomUserDetails 변환
[Spring Security]
DaoAuthenticationProvider → PasswordEncoder.matches()
    ↓ 인증 성공 시 Authentication 반환
AuthService → auth.getPrincipal() → CustomUserDetails
```

UsernamePasswordAuthenticationToken은 여기서는 인증 요청에 아이디와 비밀번호를 담는 Java 객체이지 JWT 문자열이 아니다. 인증 후 반환되는 Authentication 또한 JWT가 아니다.

## 회원 조회와 CustomUserDetails 만들기

```java
@Mapper
public interface AuthMapper {
    @Select("""
        SELECT MEMBER_ID, MEMBER_PWD, MEMBER_NAME,
               ROLE, STATUS, CREATE_DATE
        FROM SEMI_MEMBER
        WHERE STATUS = 'N'
          AND MEMBER_ID = #{username}
        """)
    Member loadUser(String username);
}
```

username은 Spring Security에서 사용하는 사용자 식별자 이름이며 우리 프로젝트에서는 memberId에 대응한다. SQL의 MEMBER_ID는 DB 컬럼이고, MyBatis의 #{username}은 메소드에 전달된 값이다. 파라미터가 여러 개일 때처럼 이름을 명확히 지정하려면 @Param("username")을 붙일 수 있다.

```java
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {
    private final AuthMapper authMapper;

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {
        Member user = authMapper.loadUser(username);

        if (user == null) {
            throw new UsernameNotFoundException("회원 정보를 찾을 수 없습니다.");
        }

        return CustomUserDetails.builder()
            .username(user.getMemberId())
            .password(user.getMemberPwd())
            .memberName(user.getMemberName())
            .status(user.getStatus())
            .createDate(user.getCreateDate())
            .authorities(List.of(new SimpleGrantedAuthority(user.getRole())))
            .build();
    }
}
```

DB에서 조회한 Member는 우리 프로젝트의 객체이고 Spring Security가 요구하는 UserDetails 규격과는 다르다. CustomUserDetails에 UserDetails를 implements하고 @Value와 @Builder를 이용해 필요한 Getter와 객체 생성 코드를 작성했다. 로그인 정보가 없는 경우 null을 반환하지 않고 UsernameNotFoundException을 던진다.

DB의 ROLE_USER 문자열을 SimpleGrantedAuthority 객체로 바꾼 뒤 List.of()를 이용해 권한 목록으로 전달한다. 수업 중 만든 Collections.singletonList(authority) 역시 권한 하나를 담는 리스트를 만드는 방법이다. 별도 role 필드도 유지한다면 빌더에 .role(user.getRole())을 지정해야 한다. 현재 권한 검사는 authorities를 사용하도록 매핑했다.

## 인증 결과와 NullPointerException

AuthService에서 authenticate()가 성공하면 Authentication 객체를 반환한다. getPrincipal()로 인증된 사용자를 꺼내고 CustomUserDetails로 형변환하면 회원 이름 같은 추가 필드에 접근할 수 있다.

```java
// 인증 결과를 변수에 담는 형태 (디버깅 이후 정리 목표)
Authentication auth = authenticationManager.authenticate(
    new UsernamePasswordAuthenticationToken(
        lrd.getMemberId(),
        lrd.getMemberPwd()
    )
);

CustomUserDetails user = (CustomUserDetails) auth.getPrincipal();
log.info("로그인에 성공한 회원의 아이디 : {}, 이름 : {}",
         user.getUsername(), user.getMemberName());
```

수업 중 확인한 임시 디버깅 코드에서는 Authentication auth = null;로 선언하고 try 안에서 authenticate()를 호출했는데 반환값을 auth에 대입하지 않았다. 이 경우 인증에 성공하더라도 auth는 계속 null이다. 또한 실패 예외를 catch한 후 실행을 계속하면 auth.getPrincipal()에서 NullPointerException이 발생할 수 있다.

수정할 때는 반환값을 변수에 저장하고 인증 실패 시에는 성공 처리로 진행하지 않게 해야 한다. 일반적으로 인증 실패는 401, 인증된 사용자의 권한 부족은 403으로 구분하며, 현재 GlobalExceptionHandler에 로그인 실패 응답을 정리하는 일은 남아 있다.

## 인증과 인가

인증(Authentication)은 누구인지 확인하는 과정이다. 인가(Authorization)는 확인된 사용자가 해당 API나 기능을 사용할 수 있는지 판단하는 과정이다. 인증 성공과 관리자 권한 획득은 같은 의미가 아니다.

세션 기반 폼 로그인에서는 보안 필터가 인증을 처리하고 설정에 따라 SecurityContext를 세션에 저장한다. 이번 실습은 직접 만든 AuthController에서 authenticate()를 호출하는 방식이다. Authentication 결과를 얻는 것만으로 로그인 상태가 저장되거나 JWT가 발급되지는 않는다. 보안 필터와 접근 정책은 다음 단계에서 설정해야 한다. 수업용 SecurityConfig의 CSRF 비활성화 설정도 실제 서비스의 인증 방식과 쿠키 사용 여부에 맞게 다시 검토해야 한다.

## 실습 확인 및 복습할 부분

- [x] 회원가입 DTO, Controller, Service, Mapper 코드 작성
- [x] @Transactional과 예외 처리 방식 학습
- [x] 로그인 전용 DTO 및 AuthController/AuthService 작성
- [x] AuthMapper, UserDetailsServiceImpl, CustomUserDetails 작성
- [ ] 회원가입 성공, 중복 아이디, INSERT 후 강제 예외 상황을 각각 검증
- [ ] 올바른 비밀번호, 틀린 비밀번호, 없는 아이디로 로그인 검증
- [ ] authenticate()의 반환값과 getPrincipal()의 실제 객체 확인
- [ ] Checked/Unchecked Exception, null 참조, 인터페이스와 형변환 복습
- [ ] JWT 발급, 검증, Access/Refresh Token, 로그아웃 구현 및 테스트

이번 수업에서 가장 헷갈렸던 점은 메소드 호출 순서와 객체가 전달되는 과정이었다. 회원가입부터 먼저 직접 만들어 보고, 로그인은 AuthService에서 시작해서 DB 조회를 거쳐 어떤 객체가 돌아오는지 그림으로 설명하는 연습을 하려고 한다.

수업 실습 기반 학습 노트. AI의 정리 도움을 받았으며 코드 일부를 발췌하고 개선할 부분을 구분했다. 최종 동작과 JWT 구현은 아직 검증하지 않았다. 실제 비밀번호, 인증키, DB 접속 정보는 제외했다.
