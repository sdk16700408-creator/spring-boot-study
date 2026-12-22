# 2026.12.22 Spring Security + JWT 로그인, 필터, 인가

어제는 회원가입과 아이디·비밀번호 인증까지 진행했고, 오늘은 인증에 성공한 사용자에게 JWT를 발급하고, 다음 요청에서 그 토큰을 검증해 회원 정보와 권한을 사용할 수 있도록 연결했다. 수업에서 실습한 코드와 확인한 결과를 정리한 기록이며 완성된 운영용 인증 모듈이나 개인 재구현 결과는 아니다.

## 1. 오전: 로그인 결과에서 토큰 발급까지

인증 흐름:

```text
POST /api/auth/login
  → AuthController (LoginRequestDto, @Valid)
  → AuthService
  → AuthenticationManager.authenticate(인증 요청 객체)
  → DaoAuthenticationProvider → UserDetailsServiceImpl → AuthMapper → Oracle
  → PasswordEncoder.matches(...)
  → Authentication → CustomUserDetails
  → TokenService → TokenUtil → JWT 문자열 2개
  → LoginResponseDto → HTTP 200 JSON
```

UsernamePasswordAuthenticationToken은 Spring Security의 인증 요청 또는 인증 결과를 담는 Java 객체다. 클라이언트에게 전달하는 JWT 문자열과는 다른 개념이다.

### TokenUtil: JWT 자체를 생성하는 기능

```java
@Slf4j
@Component
public class TokenUtil {
    @Value("${jwt.secret}")
    private String secretKey;
    private SecretKey key;

    @PostConstruct
    public void init() {
        byte[] arr = Base64.getDecoder().decode(secretKey);
        this.key = Keys.hmacShaKeyFor(arr);
    }

    public String getAccessToken(CustomUserDetails user) {
        return createToken(user, Duration.ofMinutes(15));
    }

    public String getRefreshToken(CustomUserDetails user) {
        return createToken(user, Duration.ofDays(1));
    }

    private String createToken(CustomUserDetails user, Duration duration) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(user.getUsername())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(duration)))
            .claim("memberName", user.getMemberName())
            .signWith(key)
            .compact();
    }

    public Claims parseJwt(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
```

- @Value는 설정값을 주입하고 @PostConstruct는 주입 후 키 객체를 준비한다. 비밀키의 실제 값은 기록하지 않았다. 환경변수 등으로 안전하게 관리하는 것은 이후 적용할 개선안이다.
- JWT는 Header.Payload.Signature 형태의 문자열이다. 서명은 변조 탐지를 위한 것으로 Payload를 암호화하는 기능이 아니다.
- subject는 현재 프로젝트에서는 회원 ID, issuedAt은 발급 시각, expiration은 만료 시각이다.
- Instant.now()는 현재 시각을 나타내는 객체를 반환한다. Date.from()은 라이브러리 메소드가 받는 Date 타입으로 변환한다.
- Jwts.builder()는 라이브러리의 정적 메소드이며 Lombok의 @Builder 애노테이션과는 구별한다. compact()가 최종 String을 반환한다.
- AccessToken은 15분, RefreshToken은 1일로 발급한다. RefreshToken의 저장, 재발급 엔드포인트, 로그아웃은 아직 구현하지 않았다.

### TokenService: 문자열 두 개를 묶어 반환

```java
@Service
@RequiredArgsConstructor
public class TokenService {
    private final TokenUtil tokenUtil;

    public Map<String, String> getTokens(CustomUserDetails user) {
        return Map.of("accessToken", tokenUtil.getAccessToken(user),
                      "refreshToken", tokenUtil.getRefreshToken(user));
    }
}
```

CustomUserDetails 타입의 user를 전달받아 TokenUtil의 메소드를 두 번 호출한다. 결과는 각 토큰의 이름과 문자열을 묶은 Map이다. 토큰 생성 로직을 서비스에 중복해 작성하지 않는다.

### LoginResponseDto, AuthService와 AuthController

```java
@Data
@Builder
public class LoginResponseDto {
    private String memberId;
    private String memberName;
    private String role;
    private String accessToken;
    private String refreshToken;
}
```

```java
// AuthService: 수업에서 작성한 인증 결과 반환 메소드
public LoginResponseDto login(@Valid LoginRequestDto lrd) {
    Authentication auth = null;
    try {
        auth = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                lrd.getMemberId(), lrd.getMemberPwd()
            )
        );
    } catch (AuthenticationException e) {
        throw new CustomAuthenticationException(
            "아이디 또는 비밀번호가 일치하지 않습니다."
        );
    }
    CustomUserDetails user = (CustomUserDetails) auth.getPrincipal();
    Map<String, String> tokens = tokenService.getTokens(user);
    return LoginResponseDto.builder()
        .memberId(user.getUsername())
        .memberName(user.getMemberName())
        .role(user.getAuthorities().iterator().next().getAuthority())
        .accessToken(tokens.get("accessToken"))
        .refreshToken(tokens.get("refreshToken"))
        .build();
}
```

```java
// AuthController (@RequestMapping("/api/auth"))
@PostMapping("/login")
public ResponseEntity<?> login(@Valid @RequestBody LoginRequestDto lrd) {
    LoginResponseDto res = authservice.login(lrd);
    return ResponseEntity.ok(res);
}
```

### 실제 디버깅: accessToken이 null

처음에는 로그인 응답이 HTTP 200이었는데 accessToken만 null이고 refreshToken은 정상적으로 나왔다. TokenService가 Map을 만들 때 키를 "accessToekn"로 적었고 AuthService에서 "axxessToken"으로 꺼냈다. Map.get()에는 등록한 키와 동일한 문자열을 줘야 한다. 양쪽을 "accessToken"으로 수정한 뒤 두 토큰이 모두 발급되는 것을 Swagger에서 확인했다. DTO의 반환 타입도 void에서 LoginResponseDto로 수정했다.

## 2. 오후: 토큰 검증과 JWT 필터

로그인 이후에는 매 요청에 ID/비밀번호를 다시 보내는 대신 AccessToken을 Authorization 헤더에 함께 보낸다. JWT가 실제로 서버에서 발급되었고 만료되지 않았는지 확인한 후, subject로 회원을 조회하여 이번 요청의 인증 정보를 준비한다.

```text
GET /api/members/me
  Authorization: Bearer <AccessToken>
  → JwtFilter (OncePerRequestFilter)
  → TokenUtil.parseJwt() → Claims → getSubject()
  → UserDetailsService.loadUserByUsername()
  → AuthMapper → SEMI_MEMBER (STATUS = 'N')
  → CustomUserDetails
  → UsernamePasswordAuthenticationToken(user, null, authorities)
  → SecurityContextHolder.getContext().setAuthentication(...)
  → 다음 보안 필터 → AuthorizationFilter → Controller
```

### Swagger 설정

OpenApiConfig에서 HTTP bearer 인증 스키마를 추가했다. API 테스트에서 Authorize 버튼을 이용해 토큰을 헤더에 첨부할 수 있다. 이것은 문서 및 테스트 도구의 설정이며 서버에서 인증을 처리하는 기능 자체는 아니다.

```java
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .components(new Components()
                .addSecuritySchemes("bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
            .addSecurityItem(
                new SecurityRequirement().addList("bearerAuth"));
    }
}
```

### JwtFilter 수업 마지막 코드 (주석 및 인증값 로그 생략)

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {
    private final TokenUtil jwtUtil;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authorization =
            request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorization == null || !authorization.startsWith("Bearer")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring(7);
        try {
            Claims claims = jwtUtil.parseJwt(token);
            String username = claims.getSubject();

            UserDetails user =
                userDetailsService.loadUserByUsername(username);
            UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                    user, null, user.getAuthorities());
            authentication.setDetails(
                new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (ExpiredJwtException e) {
            response.setStatus(401);
            response.setContentType("application/json; charset=UTF-8");
            response.getWriter()
                .write("{\"code\":401,\"msg\":\"만료된 토큰입니다\"}");
            return;
        } catch (JwtException | UsernameNotFoundException e) {
            response.setStatus(401);
            response.setContentType("application/json; charset=UTF-8");
            response.getWriter()
                .write("{\"code\":401,\"msg\":\"유효하지 않은 토큰입니다\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
```

위의 startsWith("Bearer")와 substring(7)은 수업 코드 그대로다. 정확한 Bearer 형식과 빈 토큰 검사, Access/Refresh 용도 구분은 보완해야 한다. 주석에 남아 있던 실제 발급 JWT는 삭제했고 사용자 객체 전체를 출력하는 로그는 비밀번호 해시까지 노출할 수 있으므로 제외했다.

토큰이 없으면 바로 거절하는 것이 아니라 인증 정보 없이 다음 필터로 보낸다. 회원가입, 최초 로그인, Swagger처럼 인증 없이 허용되는 주소가 있기 때문이다. 보호 API인지 판단하는 것은 후속 인가 필터의 역할이다.

### 디버깅: 만료된 토큰인데 HTTP 200

처음에는 catch 블록에서 new ErrorResponse(...)만 작성하고 계속 filterChain.doFilter()를 호출했다. 객체를 생성하는 것만으로 HTTP 응답이 전송되거나 메소드 실행이 중단되지 않는다. 응답 상태와 JSON 본문을 직접 작성하고 return;으로 필터 처리를 종료하자 만료된 토큰을 첨부한 요청에서 HTTP 401을 확인했다.

JWT 필터는 DispatcherServlet 앞에 있으므로 필터에서 발생한 예외가 @RestControllerAdvice의 GlobalExceptionHandler로 자동 전달되지 않는다. 기존 전역 예외 처리기를 없앤 것이 아니라 서로 다른 위치에서 예외를 처리한다. 로그인 서비스에서 발생한 인증 예외는 기존 전역 처리 방식과 연결할 수 있다.

## 3. 인증 정보를 저장하고 컨트롤러에서 꺼내는 과정

```text
SecurityContextHolder
  └ SecurityContext
      └ Authentication
          ├ principal   : UserDetails (실제 CustomUserDetails)
          ├ credentials : null (JWT 검증 이후 비밀번호 재입력 없음)
          ├ authorities : DB에서 조회된 권한 목록
          └ details     : 요청 부가 정보
```

토큰의 서명이 유효하다고 현재 DB의 회원 상태나 권한까지 항상 최신이라는 의미는 아니다. 현재 구현에서는 토큰 subject로 회원을 다시 조회하며 활성 회원만 조회하도록 기존 AuthMapper의 STATUS 조건을 활용한다. 이번 요청에 인증 정보를 넣고 요청 종료 후 정리하는 것은 세션에 로그인 상태를 장기간 보관하는 것과 다르다.

```java
// 처음 사용한 방식
Authentication auth = SecurityContextHolder.getContext().getAuthentication();
CustomUserDetails user = (CustomUserDetails) auth.getPrincipal();
```

```java
// MemberController (@RequestMapping("/api/members"))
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

@AuthenticationPrincipal은 클라이언트가 보낸 JSON을 매핑하는 애노테이션이 아니다. 앞에서 준비한 Authentication의 principal을 꺼내 Controller 메소드에 전달한다. 비밀번호나 비밀번호 해시는 응답에 포함하지 않는다. Swagger에서 유효한 토큰으로 GET /api/members/me를 호출하여 회원 ID, 이름, 권한을 반환하는 HTTP 200 응답을 확인했다.

## 4. SecurityConfig와 인가(Authorization)

```java
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtFilter jwtFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http.formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(requests -> {
                requests.requestMatchers(HttpMethod.POST,
                    "/api/members", "/api/auth/login").permitAll();
                requests.requestMatchers("/swagger-ui/**", "/swagger-ui.html",
                    "/v3/api-docs/**").permitAll();
                requests.requestMatchers("/api/admin").hasAuthority("ROLE_ADMIN");
                requests.anyRequest().authenticated();
            })
            .exceptionHandling(e -> e.authenticationEntryPoint(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .sessionManagement(manager ->
                manager.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }
}
```

- formLogin, httpBasic을 끄고 수업에서 만든 JSON 로그인 API를 사용한다.
- permitAll()은 인가 규칙이지 JwtFilter를 생략하는 규칙이 아니다. 토큰이 첨부된 공개 API에서도 현재 필터가 만료된 토큰을 거절할 수 있다.
- addFilterBefore()는 UsernamePasswordAuthenticationFilter의 등록 위치를 기준으로 JWT 필터의 순서를 지정한다. 폼 로그인을 비활성화하면 해당 폼 로그인 필터 자체는 실행되지 않을 수 있다.
- 관련 필터 흐름은 JwtFilter → AnonymousAuthenticationFilter → ExceptionTranslationFilter → AuthorizationFilter → Controller로 이해했다. 예외 변환 필터는 뒤쪽 인가 처리에서 발생하는 예외를 처리한다. 실제 체인 전체를 나열한 것은 아니다.
- STATELESS로 설정했으므로 Spring Security가 HttpSession을 인증 상태의 저장소로 사용하지 않는다. 각 보호 요청에서 JWT 검증과 인증 정보 준비를 다시 수행한다.
- CSRF를 비활성화한 것은 수업의 Bearer 헤더 방식 기준이다. 쿠키로 인증 정보를 전송하는 방식 등을 추가하면 CSRF 방어를 다시 검토해야 한다.

| API | 규칙/예상 결과 |
| --- | --- |
| POST /api/members | permitAll |
| POST /api/auth/login | permitAll |
| Swagger 문서 | permitAll |
| GET /api/members/me | authenticated; 토큰 없이 요청하면 EntryPoint로 401 |
| /api/admin | ROLE_ADMIN 필요; 인증된 일반 회원은 403 |
| 그 외 | authenticated |

관리자 URL은 접근 규칙까지만 만들었다. 관리 기능 Controller의 별도 구현, 관리자 계정 테스트 및 401/403 전체 조합의 테스트는 이번 기록에서 확인하지 못했으므로 완료로 표시하지 않는다. "/api/admin"은 정확한 경로를 대상으로 하며 하위 API까지 보호할 경우 해당 경로 패턴을 추가로 검토해야 한다.

## 5. Spring Security와 JWT는 다른 역할

Spring Security는 경비원, JWT는 출입증에 비유할 수 있다. Spring Security + Session, 직접 구현한 JWT 인증, Spring Security + JWT가 모두 가능하다. 필터에서 JWT 검증 결과를 Spring Security의 Authentication으로 변환하므로 두 개념이 혼동되기 쉬웠다.

| 작업 | 역할 |
| --- | --- |
| 입력 형식 검사 | @Valid |
| 로그인 ID/비밀번호 검증 | Spring Security 인증 처리 |
| 토큰 위조·만료 검사 | JWT 라이브러리 |
| 인증 정보 보관 | SecurityContext |
| 관리자 권한 확인 | Spring Security 인가 처리 |
| 서비스 예외 응답 | GlobalExceptionHandler |
| 필터 예외 응답 | 필터에서 작성하거나 별도 보안 예외 처리 연결 |

Session은 서버 메모리 또는 공유 저장소에서 인증 상태를 보관할 수 있다. JWT는 클라이언트가 들고 다니면서 요청마다 검증되지만 재발급과 무효화 정책을 고려해야 한다. JWT라고 CORS나 로그아웃, 탈취 대응 문제가 사라지는 것은 아니다.

## 6. 수업 중 확인한 결과와 남은 작업

- [x] 로그인 성공 후 AccessToken/RefreshToken 발급 (Swagger HTTP 200)
- [x] accessToken null 문제 해결 (Map 키 오타)
- [x] JWT 검증 메소드와 필터 연결
- [x] 만료 토큰 요청에서 HTTP 401 JSON 응답 확인
- [x] JWT 인증 정보를 SecurityContext에 저장하고 /me에서 정보 조회 (HTTP 200)
- [x] SecurityConfig에서 공개 / 인증 / 관리자 권한 규칙 설정
- [ ] 토큰 형식/빈 토큰 처리와 Access/Refresh 용도 분리
- [ ] RefreshToken 안전한 저장, 재발급, 로그아웃 및 폐기 정책 구현
- [ ] 관리자 API 구현·권한별 요청, 헤더 누락, 변조 토큰 등 테스트 확대
- [ ] 민감한 로그 제거 및 비밀키 관리 방법 검토
- [ ] 새 프로젝트에서 직접 회원가입부터 로그인과 JWT 필터까지 재구현

## 7. 숙제와 복습 방향

선생님 숙제: 새 프로젝트에서 회원가입은 기존 코드를 활용하고, 로그인 Controller에서 요청값 확인 → Service 및 AuthenticationManager Bean 구성 → UserDetailsService 인터페이스 구현 및 loadUserByUsername 오버라이딩 → JWT 발급·검증과 필터 연결. 단계마다 요청 흐름을 종이에 그려 본다.

오늘은 토큰 코드가 조금씩 이해되었지만 여전히 클래스 생성, 인자 전달과 반환 타입을 따라가는 데 시간을 쓴다. 설정 문법을 외우기보다 한 단계씩 작성하고 모르는 부분을 참고해 스스로 설명할 수 있도록 복습한다. 실제로 작성하고 테스트한 것과 앞으로 할 개인 재구현을 분리해서 기록한다.

전체 소스 프로젝트가 아니라 수업 중 공유한 코드의 핵심 발췌 및 기술 정리다. 실제 비밀번호, 해시, 토큰, 비밀키, DB 접속 문자열 등의 값은 포함하지 않았다.
