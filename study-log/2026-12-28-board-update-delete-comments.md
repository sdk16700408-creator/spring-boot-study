# 2026.12.28 - 게시글 수정·삭제, 댓글 작성·조회와 공개 API

이전 수업까지 구축한 회원 인증(JWT)과 게시글 작성·목록·상세 조회 기능을 확장했다. 수업 중 직접 공유한 코드, DBeaver 및 Postman 결과와 콘솔 로그를 기준으로 구현 순서와 오류 해결 과정을 기록한다. 개인 프로젝트는 별도 기록이므로 제외한다.

**사용 기술:** Java, Spring Boot, Spring Security, JWT, MyBatis(XML 및 어노테이션 Mapper), Oracle, Lombok, Jakarta Validation, MultipartFile, Collection/Stream, Postman.

## 1. 오늘의 목표와 구현 순서

| 순서 | 기능 | 핵심 질문 |
| --- | --- | --- |
| 1 | 게시글 수정 | 어떤 값을 받고, 누구의 글인지 어떻게 확인하는가? |
| 2 | 게시글 삭제 | 실제 삭제와 논리 삭제의 차이는 무엇인가? |
| 3 | 공통 검증 메소드 | 수정·삭제의 중복 검증을 어떻게 제거하는가? |
| 4 | 댓글 테이블 생성 | 게시글·회원과 댓글의 관계, DB 기본값은? |
| 5 | 댓글 작성 | 누가 무엇을 어느 게시글에 작성하는가? |
| 6 | 댓글 목록 조회 | DB 객체 목록을 외부 응답 DTO 목록으로 어떻게 변환하는가? |
| 7 | 공개 조회 설정 | GET은 비로그인 허용, 쓰기 요청은 인증 필수 |
| 8 | API 설계 비교 | 게시글과 댓글을 분리 조회할지 묶어서 반환할지? |

선생님의 핵심: 요구사항을 먼저 파악한다. 필요한 값 → 값의 출처 → 검증 → 데이터 조립 → SQL → 응답 순서로 생각한다. 처음 배우는 기능은 스스로 고민하고 오류도 추적해 본 뒤 AI를 활용한다. 돌아가는 코드를 읽고, 고치고, 이유와 흐름을 설명할 수 있어야 한다.

## 2. 게시글 수정 — Controller부터

기존 `BoardController`의 클래스 경로는 `/api/boards`다. 수정은 `PATCH /api/boards/{boardNo}`로 설계했다. 제목과 내용은 기존 BoardRequestDto를 재사용한다.

```java
@PatchMapping("/{boardNo}")
public ResponseEntity<Void> updateBoard(
        @Valid BoardRequestDto brd,
        @PathVariable(name = "boardNo") Long boardNo,
        @RequestParam(name = "file", required = false) MultipartFile file,
        @AuthenticationPrincipal CustomUserDetails user) {
    boardService.updateBoard(brd, boardNo, file, user);
    return ResponseEntity.ok().build();
}
```

| 필요한 값 | 어디에서 전달되는가? |
| --- | --- |
| 제목·내용 | form-data → BoardRequestDto |
| 게시글 번호 | URL의 경로 변수 → boardNo |
| 첨부파일 | form-data의 file (선택) → MultipartFile |
| 사용자 | JWT 인증의 principal → CustomUserDetails |

@PatchMapping은 수정 요청의 경로/HTTP 메소드를 연결한다. DTO의 @NotBlank 등은 @Valid가 검증한다. 파일과 텍스트를 함께 받으므로 이 수업에서는 @RequestBody를 사용하지 않고 multipart/form-data를 바인딩한다. @AuthenticationPrincipal은 직접 토큰을 검증하는 것이 아니라 앞서 준비된 SecurityContext의 principal을 꺼낸다. ResponseEntity는 HTTP 상태와 응답 본문을 구성하는 클래스이며 ResponseEntity<Void>는 반환 본문이 없는 응답을 표현한다. Service가 예외 없이 완료되면 200 OK를 반환한다. PATCH이지만 현재 기존 DTO의 두 @NotBlank 필드 때문에 제목과 내용 모두 필요하다.

## 3. Service — 존재 확인, 작성자 검증, 파일 저장, UPDATE

수업에서는 상세 조회 메소드를 재사용하여 게시글의 유효성을 검증했다.

```java
public BoardResponseDto findByBoardNo(Long boardNo) {
    return BoardResponseDto.from(
        boardMapper.findByBoardNo(boardNo)
            .orElseThrow(() -> new RuntimeException("잘못된 요청입니다."))
    );
}
```

Mapper는 STATUS = 'N' 이고 번호가 일치하는 게시글을 조회한다. Optional이 비어 있으면 예외가 발생하므로 없는 글이나 삭제된 글에 대한 후속 작업을 막는다. 로그인한 사용자와 게시글 작성자가 같지 않으면 CustomAuthenticationException을 발생시킨다. 화면에서 수정 버튼을 숨기는 것만으로는 직접 API 호출을 막을 수 없기에 서버에서 검증해야 한다.

파일 경로는 처음 if 블록 내부에서 선언했다가 블록 밖에서도 사용하기 위해 선언 위치를 변경했다.

```java
String filePath = null;
if (file != null) {
    filePath = fileService.store(file);
}
```

파일 없는 수정에서는 filePath가 null이다. 이 null이 DB의 기존 FILE_URL을 지우는 명령이 되지 않도록 뒤의 동적 SQL에서 조건 처리한다.

첫 구현에서는 Board.builder()로 게시글 번호, 제목, 내용, 파일 URL을 일일이 조립했다. 이후 기존 정적 팩토리 Board.of()로 변경했다. 해당 of()는 번호를 설정하지 않고 제목·내용·작성자·파일 URL을 묶으므로 수정 대상 boardNo는 Mapper에 별도 인자로 전달했다. 반환 타입이 void이므로 Mapper 호출 앞에 return을 붙이지 않는다.

```java
Board updateBoard = Board.of(brd, user.getUsername(), filePath);
boardMapper.updateBoard(updateBoard, boardNo);
```

## 4. Mapper와 동적 SQL — @Param 바인딩 오류 추적

```java
void updateBoard(@Param("board") Board updateBoard,
                 @Param("boardNo") Long boardNo);
```

처음 단일 Board 인자로 사용하던 #{boardTitle}, #{boardContent} 표기에서 두 개의 인자에 @Param을 붙인 형태로 바뀌었다. XML에서 접근하는 이름도 이에 맞춰야 한다.

```xml
<update id="updateBoard">
    UPDATE SEMI_BOARD
    SET BOARD_TITLE = #{board.boardTitle}
      , BOARD_CONTENT = #{board.boardContent}
    <if test="board.fileUrl != null">
      , FILE_URL = #{board.fileUrl}
    </if>
    WHERE BOARD_NO = #{boardNo}
      AND STATUS = 'N'
</update>
```

| 오류 및 상황 | 원인 | 수정 |
| --- | --- | --- |
| 500 / BindingException: Parameter 'boardTitle' not found | @Param("board")로 묶인 객체의 내부 필드에 곧바로 접근 | #{board.boardTitle}, #{board.boardContent} |
| 500 / BindingException: Parameter 'fileUrl' not found | SQL 파라미터는 고쳤지만 if test 조건식에 board 접두어가 빠짐 | test="board.fileUrl != null" |
| 파일을 보내지 않으면? | FILE_URL에 null을 대입하면 기존 링크를 잃을 수 있음 | 파일 URL이 null이 아닐 때만 SET 절에 포함 |

콘솔의 Available parameters [board, param1, boardNo, param2]를 통해 MyBatis가 인자를 어떤 이름으로 받는지 확인했다. @Param은 Java 객체를 변경하는 것이 아니라 SQL에서 접근할 이름을 지정한다. #{...}와 동적 SQL의 test 식은 모두 그 이름 구조에 맞게 접근해야 한다.

**실제 테스트(10:01경):** PATCH http://localhost:8000/api/boards/1, 작성자의 인증 토큰, Body → form-data의 boardTitle, boardContent, file. 처음에는 URL에 23을 사용했으나 최종 수정 대상은 1번으로 고쳤다. 로그인 사용자 조회 SELECT, 1번 활성 게시글 SELECT, UPDATE(제목·내용·FILE_URL 포함), Updates: 1을 콘솔에서 확인했고 DBeaver에서도 변경을 확인했다. 파일 없이 수정하는 경로는 SQL로 구현했으나 별도의 성공 테스트는 아직 확인하지 못했다.

## 5. 게시글 삭제 — 논리 삭제와 공통 검증 추출

삭제에 필요한 값은 게시글 번호와 로그인 사용자다. 제목·내용·첨부파일은 다시 받지 않는다.

```java
@DeleteMapping("/{boardNo}")
public ResponseEntity<Void> deleteByBoardNo(
        @PathVariable(name = "boardNo") Long boardNo,
        @AuthenticationPrincipal CustomUserDetails user) {
    boardService.deleteByBoardNo(boardNo, user);
    return ResponseEntity.noContent().build();
}
```

수정과 삭제에서 게시글 존재 확인 및 작성자 확인이 중복되므로 이를 private validateUser()로 추출했다. 중간에 updateBoard에서 같은 메소드를 두 번 호출했지만 최종 코드에서는 한 번만 호출한다.

```java
// BoardService — 수업 종료 시 공유한 형태
public void updateBoard(@Valid BoardRequestDto brd, Long boardNo,
                        MultipartFile file, CustomUserDetails user) {
    validateUser(boardNo, user.getUsername());

    String filePath = null;
    if (file != null) {
        filePath = fileService.store(file);
    }

    Board updateBoard = Board.of(brd, user.getUsername(), filePath);
    boardMapper.updateBoard(updateBoard, boardNo);
}

public void deleteByBoardNo(Long boardNo, CustomUserDetails user) {
    validateUser(boardNo, user.getUsername());
    boardMapper.deleteByBoardNo(boardNo);
}

private void validateUser(Long boardNo, String username) {
    BoardResponseDto board = findByBoardNo(boardNo);
    if (!board.getBoardWriter().equals(username)) {
        throw new CustomAuthenticationException("잘못된 요청입니다.");
    }
}
```

```java
// BoardMapper
void deleteByBoardNo(Long boardNo);
```

```xml
<update id="deleteByBoardNo">
    UPDATE SEMI_BOARD
    SET STATUS = 'Y'
    WHERE BOARD_NO = #{boardNo}
</update>
```

최초 작성한 SET STATUS = 'N'은 기존 활성 상태를 그대로 유지하므로 'Y'로 수정했다. HTTP DELETE는 사용자의 삭제 의도를 표현한다. DB에서는 물리 DELETE 대신 UPDATE로 상태를 바꾸는 논리 삭제(soft delete)를 구현했기에 MyBatis XML 태그도 update다. 기존 목록·상세 쿼리가 STATUS = 'N'만 조회하므로 일반 조회에서 삭제된 게시글이 제외된다.

**실제 테스트(10:19경):** 포트 8000 중복 실행 문제를 해결하고 로그인 후 DELETE http://localhost:8000/api/boards/1 (Bearer Token, Body none)을 전송했다. 204 No Content, SELECT로 활성 글 조회, UPDATE SEMI_BOARD SET STATUS = 'Y', Updates: 1을 확인했다. SQL 성공 기록으로 논리 삭제가 이루어졌다고 판단했다. 삭제 이후 별도 GET 또는 DBeaver의 Y 상태 재조회는 추가 검증 사항이다.

## 6. 댓글 테이블 — 회원과 게시글의 관계

댓글은 누구나 작성하는 것이 아니라 인증된 회원이 특정 게시글에 작성하는 데이터다. 하나의 게시글에 여러 댓글이 달리는 1:N 관계를 REF_BOARD_NO 외래키로 연결한다. COMMENT_WRITER도 회원 테이블의 기본키를 참조한다.

```sql
CREATE TABLE SEMI_COMMENT (
    COMMENT_NO NUMBER PRIMARY KEY,
    COMMENT_WRITER VARCHAR2(15 CHAR) NOT NULL REFERENCES SEMI_MEMBER,
    COMMENT_CONTENT VARCHAR2(1000 CHAR) NOT NULL,
    CREATE_DATE DATE DEFAULT SYSDATE NOT NULL,
    STATUS CHAR(1) DEFAULT 'N' NOT NULL,
    REF_BOARD_NO NUMBER NOT NULL REFERENCES SEMI_BOARD
);

CREATE SEQUENCE SEQ_SCN NOCACHE;
```

10:46경 테이블과 시퀀스를 생성했다. 처음 CREATE_DATE를 CRATE_DATE로 잘못 작성해서 빈 실습 테이블과 시퀀스를 DROP한 뒤 위의 정의로 다시 만들었다. 일반적으로 데이터가 있는 테이블이라면 DROP은 데이터 손실이 발생할 수 있으므로 컬럼 이름 변경 등 안전한 마이그레이션을 검토한다. 테이블을 DROP한다고 독립 시퀀스까지 자동 삭제되는 것은 아니다.

```sql
-- 실제 실습에서 수행한 재생성 준비
DROP TABLE SEMI_COMMENT;
DROP SEQUENCE SEQ_SCN;
```

| 댓글 컬럼 | 누가 값을 정하는가? |
| --- | --- |
| COMMENT_NO | SQL에서 SEQ_SCN.NEXTVAL 호출 |
| COMMENT_WRITER | 서버 인증 객체에서 사용자 ID 추출 |
| COMMENT_CONTENT | 사용자가 입력 |
| CREATE_DATE | DB의 DEFAULT SYSDATE |
| STATUS | DB의 DEFAULT 'N' |
| REF_BOARD_NO | 클라이언트가 지정한 게시글 번호 |

시퀀스는 번호 생성만 담당한다. 작성 시간/상태는 시퀀스가 아니라 컬럼에 정의한 기본값이 채운다. 외래키는 참조 행의 존재 여부를 보장할 뿐 논리 삭제 여부를 판단하지 않는다.

게시글을 삭제하면 댓글도 함께 숨겨져야 한다는 요구사항을 논의했다. 기존 게시글 삭제는 STATUS를 UPDATE하는 방식이므로 물리 DELETE에 적용하는 ON DELETE CASCADE는 자동 실행되지 않는다. 현재 댓글 작성 및 조회 전에 BoardService.findByBoardNo()로 부모의 활성 상태를 확인하므로 삭제된 글에 댓글을 쓰거나 정상 조회하기 어렵게 하는 구조다. 댓글 행까지 STATUS='Y'로 바꾸는 연쇄 논리 삭제는 오늘 구현 확인되지 않았다.

## 7. 댓글 패키지·Bean 연결 및 요청 DTO

```text
com.kh.semi.comment/
├── controller/CommentController.java
└── model/
    ├── dao/CommentMapper.java
    ├── dto/CommentRequestDto.java
    ├── dto/CommentResponseDto.java
    ├── service/CommentService.java
    └── vo/Comment.java
```

처음 빈 CommentMapper 인터페이스를 만든 후 Service와 Controller에 필요한 의존성을 final 필드로 선언했다. @Mapper가 붙은 MyBatis 인터페이스는 런타임 프록시를 통해 구현되고, Spring이 Bean을 주입한다. 일반 클래스로도 DAO를 직접 구현할 수 있지만 이번 프로젝트는 Mapper 인터페이스 방식이다.

| 어노테이션 | 역할 |
| --- | --- |
| @Slf4j | Lombok이 log 필드 생성 |
| @Service | 서비스 Bean 등록 후보 |
| @RequiredArgsConstructor | final 등 필수 필드의 생성자 생성, 생성자 주입에 활용 |
| @RestController | HTTP 요청 처리 및 응답 본문 변환 |
| @RequestMapping | 클래스 공통 URL 지정 |
| @Mapper | MyBatis Mapper 인터페이스 등록 |

```java
@Data
public class CommentRequestDto {
    @NotBlank
    private String commentContent;
    @NotNull
    private Long refBoardNo;
}
```

처음 필드명이 refBoardNO였지만 refBoardNo로 정리했다. 이후 Java getter와 JSON 키가 일치한다. 댓글 내용과 게시글 번호만 클라이언트에게 받는다. @NotBlank는 null/빈 문자열/공백을 검증하고 @NotNull은 게시글 번호의 null을 막는다. 번호가 실제 존재하는지, 삭제되지 않았는지는 DB 조회가 필요하다. 1000자 제한의 @Size나 양수 검증은 오늘 코드에 추가하지 않았다.

## 8. 댓글 작성 Controller와 인증 객체의 흐름

```java
@Slf4j
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {
    private final CommentService commentService;

    @PostMapping
    public ResponseEntity<Void> save(
            @Valid @RequestBody CommentRequestDto crd,
            @AuthenticationPrincipal CustomUserDetails user) {
        commentService.save(crd, user);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
```

파일이 필요 없는 댓글은 JSON을 @RequestBody로 받는다. 작성자를 JSON으로 받으면 다른 사람의 ID를 보내는 문제가 생길 수 있어 인증 객체에서 가져온다.

```text
로그인 → Access Token 발급 → 클라이언트가 토큰 보관
댓글 작성 요청: Authorization Bearer + JSON
→ JwtFilter 등 Spring Security 필터 체인
→ 토큰 검증, 사용자 조회 및 인증 객체 준비
→ SecurityContext의 Authentication.principal
→ @AuthenticationPrincipal CustomUserDetails user
→ Controller에서 crd와 user를 Service에 전달
```

@AuthenticationPrincipal은 객체를 생성하거나 검증하는 명령이 아니라 인증된 principal을 메소드 인자로 해석하는 역할이다. JWT 기반 STATELESS 설정에서 요청마다 인증 정보를 준비할 수 있다. 모든 Java 클래스 또는 모든 메소드 호출마다 JWT 필터가 재실행되는 것은 아니다. Controller → Service → Mapper는 일반 메소드 호출이다. 실제 인증이 이루어진 상태에서 인가 정책과 개별 데이터의 작성자 권한을 구분해야 한다.

## 9. Comment VO와 정적 팩토리 of()

```java
@Value
@Builder
public class Comment {
    private Long commentNo;
    private String commentWriter;
    private String commentContent;
    private java.sql.Date createDate;
    private String status;
    private Long refBoardNo;

    public static Comment of(String commentWriter, String commentContent,
                             Long boardNo) {
        return Comment.builder()
            .commentContent(commentContent)
            .commentWriter(commentWriter)
            .refBoardNo(boardNo)
            .build();
    }
}
```

DB에 저장할 형태를 만들되, DB가 생성할 번호·날짜·상태까지 자바에서 미리 채울 필요는 없다. @Builder로 세 값을 이름을 지정해 조립한다. of()는 여러 입력을 받아 Comment 객체를 생성하는 정적 팩토리 메소드다. @Value는 final 필드와 getter 등 불변 객체 구현을 위한 Lombok 기능을 제공한다. Java의 java.sql.Date는 날짜 중심 타입이므로 작성 시각 의미까지 명확히 표현할 필요가 있다면 LocalDateTime 등으로 통일하는 것도 추후 검토할 만하다.

## 10. CommentService.save() — 기존 게시글 검증 재사용

```java
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentMapper commentMapper;
    private final BoardService boardService;

    public void save(CommentRequestDto crd, CustomUserDetails user) {
        Long boardNo = crd.getRefBoardNo();
        boardService.findByBoardNo(boardNo);

        Comment comment = Comment.of(
            user.getUsername(), crd.getCommentContent(), boardNo
        );
        commentMapper.save(comment);
    }
}
```

처음에는 작성자와 게시글 번호를 변수에 담아 어떤 값이 필요한지 파악했다. 기존 BoardService를 주입받아 활성 게시글 존재 확인을 재사용했다. findByBoardNo()의 반환값을 사용하지 않더라도 없거나 삭제된 게시글이면 예외를 던지므로 검증 목적으로 호출할 수 있다. 댓글을 쓰는 사람이 게시글 작성자와 같을 필요는 없다.

## 11. 댓글 INSERT와 ORA-00947 오류

이번에는 XML이 아닌 MyBatis 어노테이션으로 SQL을 작성했다.

```java
// 초기 오류 코드
@Insert("INSERT INTO SEMI_COMMENT VALUES(SEQ_SCN.NEXTVAL, #{commentWriter}, DEFAULT, DEFAULT, #{refBoardNo})")
void save(Comment comment);
```

12:08경 Postman에서 500 오류가 발생했다. 긴 스택트레이스의 Spring Security 필터 부분만 보면 인증 문제로 오해할 수 있지만 실제 Postman 응답에는 Oracle ORA-00947(값의 수가 충분하지 않음)이 표시되었다. 테이블 컬럼 6개인데 INSERT VALUES에 5개만 전달했다. COMMENT_CONTENT가 빠져 있었다.

```java
@Mapper
public interface CommentMapper {
    @Insert("INSERT INTO SEMI_COMMENT VALUES(SEQ_SCN.NEXTVAL, #{commentWriter}, #{commentContent}, DEFAULT, DEFAULT, #{refBoardNo})")
    void save(Comment comment);
}
```

DB 컬럼 순서대로 번호·작성자·내용·작성일 기본값·상태 기본값·참조 게시글 번호가 전달된다. 컬럼명을 명시하지 않은 INSERT는 순서에 의존하므로 추후 컬럼명을 직접 명시하는 방식이 유지보수에 유리하다.

**실제 테스트(12:10경):** POST http://localhost:8000/api/comments, 작성자 Bearer Token, Body → raw → JSON.

```json
{
  "commentContent": "테스트 댓글",
  "refBoardNo": 3
}
```

예시 내용은 임의의 테스트 문자열로 바꿨다. 실제 응답은 201 Created, 콘솔에서 활성 3번 게시글 SELECT, INSERT 및 Updates: 1, DBeaver에서 댓글 1번의 작성자·내용·작성일·상태 N이 확인되었다. 이후 12:14경 여러 댓글을 등록하여 전체 8개 행을 확인했으며 3번과 4번 게시글 등에 댓글을 연결했다.

## 12. 댓글 목록 조회 — RequestParam을 선택한 이유

조회할 대상은 하나의 댓글 번호가 아니라 특정 게시글에 속한 댓글들의 집합이다. 현재 클래스 경로가 /api/comments이므로 GET /api/comments?boardNo=3으로 필터를 제공했다. @PathVariable이 기술적으로 불가능한 것은 아니다. 예를 들어 GET /api/boards/3/comments도 자연스러운 계층형 경로다. 반면 /api/comments/3은 댓글 3번 단건을 의미하는 것으로 오해할 수 있다.

```java
@GetMapping
public ResponseEntity<List<CommentResponseDto>> findByBoardNo(
        @RequestParam(name = "boardNo") Long boardNo) {
    List<CommentResponseDto> comments =
        commentService.findByBoardNo(boardNo);
    return ResponseEntity.ok(comments);
}
```

처음 ResponseEntity<List<?>> 및 ok(null)로 시작했고, 응답 DTO와 Service를 만든 후 타입과 반환값을 확정했다. 댓글이 여러 개이므로 List<CommentResponseDto>이며 ResponseEntity<Void>와 달리 실제 응답 데이터가 포함된다.

## 13. CommentMapper.findByBoardNo() — 조회 결과 매핑

```java
@Select("""
    SELECT COMMENT_NO, COMMENT_WRITER, COMMENT_CONTENT,
           CREATE_DATE, STATUS, REF_BOARD_NO
    FROM SEMI_COMMENT
    WHERE STATUS = 'N'
      AND REF_BOARD_NO = #{boardNo}
    ORDER BY CREATE_DATE DESC
    """)
List<Comment> findByBoardNo(Long boardNo);
```

Java text block으로 SQL 가독성을 높였다. 게시글 번호와 댓글의 활성 상태를 조건으로 최신 작성일 순서로 조회한다. MyBatis는 조회 컬럼을 Comment 객체에 매핑하고 List<Comment>를 반환한다. 현재는 Comment의 모든 필드를 SELECT한다. 같은 초에 작성된 댓글의 안정적인 정렬이 필요하면 COMMENT_NO DESC를 보조 정렬로 추가할 수 있다(미적용).

## 14. CommentResponseDto.from() — 외부에 보낼 데이터 가공

```java
@Data
@Builder
public class CommentResponseDto {
    private Long commentNo;
    private String commentContent;
    private String commentWriter;
    private java.sql.Date createDate;

    public static CommentResponseDto from(Comment comment) {
        return CommentResponseDto.builder()
            .commentNo(comment.getCommentNo())
            .commentContent(comment.getCommentContent())
            .commentWriter(comment.getCommentWriter())
            .createDate(comment.getCreateDate())
            .build();
    }
}
```

처음 DTO 필드명 commentContetn, commetnWriter 오타를 고친 후 Builder와 from()을 추가했다. CommentResponseDto는 댓글을 작성했을 때만 쓰는 DTO가 아니라 댓글 조회 결과를 프론트엔드에 전달하는 데이터 모양이다. 내부 STATUS·REF_BOARD_NO는 현재 응답에서 제외한다. from()은 Comment를 강제 형변환하지 않고 필요한 값을 읽어 새로운 CommentResponseDto 객체를 생성한다.

DTO를 규칙 때문에 무조건 만드는 것이 아니라 입력, 내부 저장 및 조회, 외부 응답에 필요한 정보가 서로 다를 때 구분한다.

## 15. Service의 반복문 → Stream 리팩토링

중간에는 List<Comment>를 조회한 뒤 새 리스트를 생성하고 반복문으로 댓글을 하나씩 응답 객체로 변환했다.

```java
// 수업 중간 단계 (마지막 return null은 아직 미완성이었음)
List<Comment> c = commentMapper.findByBoardNo(boardNo);
List<CommentResponseDto> comments = new ArrayList();
for (int i = 0; i < c.size(); i++) {
    CommentResponseDto crd = CommentResponseDto.from(c.get(i));
    comments.add(crd);
}
// 완성하려면 return comments;
// new ArrayList<>()로 제네릭을 명시하는 것이 권장된다.
```

이를 Stream으로 바꾸어 직접 반환했다.

```java
public List<CommentResponseDto> findByBoardNo(Long boardNo) {
    boardService.findByBoardNo(boardNo);

    return commentMapper.findByBoardNo(boardNo)
        .stream()
        .map(CommentResponseDto::from)
        .toList();
}
```

```text
List<Comment>             DB 조회 객체 목록
      ↓ stream()
Stream<Comment>           원소 단위 처리 흐름
      ↓ map(CommentResponseDto::from)
Stream<CommentResponseDto>  각 원소를 응답 DTO로 변환
      ↓ toList()
List<CommentResponseDto>   API 반환용 목록
```

CommentResponseDto::from은 comment -> CommentResponseDto.from(comment)와 같은 메소드 참조다. map은 각 댓글을 변환하는 중간 연산이고 toList()가 최종 연산으로 목록을 만든다. Stream.toList() 반환 리스트는 수정할 수 없는 리스트다. 처음 이해할 때는 for문으로 원리를 추적하고, 다음에 Stream으로 간결하게 표현하는 방식으로 복습한다. 최종 코드에서 ArrayList import는 사용하지 않으므로 정리할 수 있다.

## 16. SecurityConfig — 댓글 GET만 비로그인 허용

기존 공개 게시글·파일 GET 조건에 /api/comments를 추가했다.

```java
requests.requestMatchers(
    HttpMethod.GET,
    "/api/boards/**",
    "/uploads/**",
    "/api/comments"
).permitAll();

requests.anyRequest().authenticated();
```

기존 회원가입·로그인 공개, 관리자 권한 조건, Swagger·error 허용, 상태를 저장하지 않는 세션 정책, JWT 필터 등록은 유지된다. 위 설정은 HTTP GET 조회의 인가 규칙이며, 앞단 JwtFilter 자체를 생략하는 규칙은 아니다. 토큰 없는 요청을 필터가 정상 통과시키는 구현이 필요하다. POST /api/comments는 위 GET 규칙과 매칭되지 않아 인증이 필요하다.

**실제 테스트(12:42경):** GET http://localhost:8000/api/comments?boardNo=3, 200 OK, 응답 JSON에 번호·내용·작성자·작성일이 포함되었다. 콘솔은 활성 게시글 SELECT 1행과 댓글 SELECT 6행을 보여 준다. 댓글 번호 6부터 1까지 최신순으로 반환했다. 인증 사용자 SELECT가 나타나지 않는 공개 GET 테스트 결과와 일치한다. 별도 인증 헤더 실패 케이스까지 모두 확인한 것은 아니다.

## 17. 수업 마지막 논의 — 게시글과 댓글을 함께 가져오는 방법

선생님이 API 요청 두 번과 MyBatis 결과 매핑 활용 중 어느 방식이 좋은지 질문했다. 다음 비교는 논의 내용을 이해하기 위한 정리이며 JOIN + ResultMap으로 실제 수정하지 않았다.

| 항목 | API 분리 (현재 방식) | 한 API + JOIN/ResultMap |
| --- | --- | --- |
| 프론트 요청 | GET /api/boards/3 + GET /api/comments?boardNo=3 | 예: GET /api/boards/3 |
| 응답 | 게시글 객체와 댓글 배열 각각 | 게시글 객체 안 comments 리스트 |
| 장점 | 독립 호출, 댓글 갱신·페이징 용이 | 한 요청으로 상세 화면 구성 가능 |
| 고려 사항 | 요청과 응답을 각각 관리 | JOIN 결과의 반복 행, 매핑·페이징 복잡도 |

JOIN 시 게시글 하나에 댓글 여러 개가 있으면 게시글 컬럼이 각 댓글 행마다 반복된다. MyBatis resultMap의 collection을 활용해 부모 식별자 기준으로 묶어 자식 리스트를 구성할 수 있다. 댓글 없는 게시글까지 조회하려면 LEFT JOIN과 조건 위치를 고려해야 한다. 한 API 안에서 별도의 두 SELECT를 실행하여 Service에서 조립하는 대안도 있다. HTTP 호출 횟수, DB SQL 실행 횟수, 응답 크기, 캐시와 페이지 처리 요구는 구분해야 한다. 현재 댓글 GET 하나만 보내도 존재 확인 SELECT와 댓글 SELECT가 각각 실행된다. 어떤 설계가 항상 더 빠르다고 단정할 수 없다.

## 18. 최종 API 흐름과 확인 상태

```text
PATCH /api/boards/1
→ Controller: DTO + boardNo + file + user
→ Service: validateUser → 파일 저장(선택) → Board.of
→ Mapper/XML: 조건부 FILE_URL UPDATE
→ 200 OK

DELETE /api/boards/1
→ Controller: boardNo + user
→ Service: validateUser
→ Mapper/XML: STATUS='Y' UPDATE
→ 204 No Content

POST /api/comments
→ Controller: @RequestBody DTO + 인증 user
→ Service: 부모 게시글 존재 확인 → Comment.of
→ Mapper: INSERT, 번호는 시퀀스/나머지 기본값 DB 이용
→ 201 Created

GET /api/comments?boardNo=3
→ 공개 GET → Controller: boardNo
→ Service: 부모 확인 → Mapper SELECT
→ List<Comment> → map(from) → List<CommentResponseDto>
→ 200 OK (JSON 배열)
```

| 검증 사항 | 수업 종료 상태 |
| --- | --- |
| 수정: 제목·내용·첨부파일 변경 | 확인: UPDATE 1행, 변경값 확인 |
| 삭제: 1번 게시글 논리 삭제 | 확인: 204 및 UPDATE 1행 |
| 댓글 작성 | 확인: 201 및 INSERT 1행, DBeaver 확인 |
| 여러 댓글 등록 | 확인: 전체 8개 행 |
| 특정 게시글 댓글 조회 | 확인: 200 및 3번 게시글 댓글 6개 |
| 비로그인 댓글 GET | 공개 규칙 적용 후 조회 성공 로그 확인 |
| 댓글 수정·삭제 API | 수업에서 구현 확인되지 않음 |
| 게시글 삭제에 따른 댓글 행의 연쇄 상태 변경 | 미구현/추가 설계 |
| JOIN + ResultMap 통합 조회 | 비교 논의, 미구현 |

## 19. 다음 복습 및 추가 검증 (아직 완료하지 않은 사항)

- [ ] 아무 데이터 없이 Controller부터 수정·삭제 흐름을 직접 작성해 보기.
- [ ] 남의 글 수정·삭제 요청 거절, 없는 글/이미 삭제된 글 수정·삭제 거절을 Postman으로 확인.
- [ ] 빈 제목 또는 공백 요청 400, 누락된 댓글 내용·게시글 번호, 존재하지 않는 부모, 삭제된 부모에 대한 댓글 요청 테스트.
- [ ] 파일 없이 수정해도 기존 URL이 유지되는지 확인. 빈 MultipartFile 처리, 기존 파일·실패 후 고아 파일 정리 검토.
- [ ] 비인증 POST 댓글, 비인증 수정·삭제 요청의 거절 확인. 만료 토큰과 No Auth를 구분.
- [ ] 오류 응답을 명확히 설계: 유효성 오류 400, 인증 없음 401, 권한 없음 403, 없는 게시글 404 등. 현재 예외 클래스 및 전역 핸들러가 정확히 어떤 상태를 반환하는지 확인.
- [ ] UPDATE 결과 행 수 확인과 필요 시 조건에 작성자·활성 상태를 포함하여 동시 요청 시 검증 누락 방지. 논리 삭제가 댓글에 미치는 영향 및 트랜잭션 설계 검토.
- [ ] 댓글 길이 제한, 날짜 타입, 정렬 보조키, 페이지네이션, 조회용 SQL과 데이터 모델을 비교.
- [ ] ResultMap을 직접 구현해 분리 API 방식과 비교하는 실습.

## 20. 10분 복습 — 스스로 설명하기

1. Controller에서 게시글 수정에 필요한 네 종류의 매개변수와 그 출처를 말한다.
2. @AuthenticationPrincipal이 토큰을 직접 검증하지 않는 이유를 설명한다.
3. validateUser()를 private 메소드로 분리한 이유와 내부의 두 검사 항목을 설명한다.
4. boardMapper.updateBoard(updateBoard, boardNo)에서 XML의 board.boardTitle과 boardNo가 각각 어디에서 오는지 설명한다.
5. 파일을 보내지 않았을 때 FILE_URL이 유지되는 원리를 설명한다.
6. DELETE 요청에서 왜 SQL UPDATE를 실행하는가? 게시글의 STATUS를 바꾸면 댓글에 어떤 영향이 있는가?
7. 댓글 테이블의 여섯 필드에서 Java가 준비하는 값과 DB가 준비하는 값을 구분한다.
8. ORA-00947과 BindingException을 각각 어떻게 찾고 해결했는가?
9. Comment.of()와 CommentResponseDto.from()의 입력·출력과 사용 위치를 설명한다.
10. List<Comment>를 for문과 Stream으로 List<CommentResponseDto>로 바꾸고, GET만 공개한다는 보안 규칙의 의미를 설명한다.

목표는 오늘의 코드를 보지 않고 한 번에 완성하는 것보다는 단계별 요구사항과 데이터 흐름을 설명하고 점차 스스로 구현하는 능력을 기르는 것이다. 수업 중 공유된 로그·화면을 기준으로 확인한 사실과 후속 제안은 구분했다. 실제 토큰, 비밀키, DB 비밀번호, 비밀번호 해시 및 개인 이미지·스크린샷은 기록에 첨부하지 않았다.
