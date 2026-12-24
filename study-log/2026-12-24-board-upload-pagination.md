# 2026.12.24 게시판 작성·파일 업로드·페이징·상세 조회

전날 구현한 Spring Security + JWT 회원 인증을 게시판 기능에 연결했다. 수업 중 공유한 코드, 콘솔 및 Postman·DBeaver 화면을 바탕으로 작성 순서와 코드 개선 이유를 기록한다. 처음부터 완성 코드를 복사하기보다 각 단계에서 문제가 무엇인지 확인하고 직접 고쳐 보는 것이 복습 목표다.

**사용 기술:** Java, Spring Boot, Spring Security, JWT, MyBatis(XML Mapper), Oracle, Lombok, Jakarta Validation, MultipartFile, Java NIO, Postman.

## 1. 게시판 테이블과 첨부파일 설계

수업에서는 게시글당 첨부파일 0~1개를 지원하기 위해 SEMI_BOARD에 FILE_URL 컬럼을 두었다. 이미지 바이너리는 파일 시스템에, 이미지 접근 URL은 DB에 저장한다.

```sql
CREATE TABLE SEMI_BOARD (
    BOARD_NO NUMBER PRIMARY KEY,
    BOARD_TITLE VARCHAR2(100 CHAR) NOT NULL,
    BOARD_WRITER VARCHAR2(15 CHAR) NOT NULL REFERENCES SEMI_MEMBER,
    BOARD_CONTENT VARCHAR2(2000 CHAR) NOT NULL,
    FILE_URL VARCHAR2(100 CHAR),
    CREATE_DATE DATE DEFAULT SYSDATE NOT NULL,
    STATUS CHAR(1) DEFAULT 'N' NOT NULL
);
CREATE SEQUENCE SEMI_BNO NOCACHE;
SELECT * FROM SEMI_BOARD;
```

| 설계 | 장점 | 단점 |
| --- | --- | --- |
| 게시글 컬럼 | INSERT 한 번, 조회 단순, 코드 적음 | 첨부 메타데이터가 늘면 컬럼 추가, 다중 파일에는 구조 변경 필요 |
| 1:1 파일 테이블 | 첨부가 없으면 행도 없음, 파일 정보 분리 | 게시글과 파일 각각 INSERT, 조회 시 JOIN 필요 |
| 1:N 파일 테이블 | 여러 첨부파일 저장, 원본명·크기 등 확장 용이 | 관계·조회·삭제 처리 복잡, 추가 SQL 필요 |

1:N 관계에서 첨부가 없는 게시글도 조회하려면 LEFT JOIN을 사용하는 방법이 있다. NOCACHE는 시퀀스 캐시 정책이지 번호가 절대 건너뛰지 않는다는 보장은 아니다.

## 2. 업로드 설정과 패키지 생성

프로젝트 루트에 uploads 폴더를 만든다. 여기서는 src/main/resources/static과 달리 실행 중 업로드하는 파일이 저장되는 외부 디렉터리다.

```yaml
spring:
  mvc:
    static-path-pattern: /uploads/**
  web:
    resources:
      static-locations: file:uploads/
  servlet:
    multipart:
      max-file-size: 100MB
      max-request-size: 100MB
server:
  port: 8000
```

URL /uploads/** 요청을 uploads 폴더의 파일과 연결하는 설정과 실제 파일을 저장하는 코드는 서로 다른 일이다. 100MB 설정은 요청과 파일의 최대 용량에 관한 수업 설정이며 실서비스에서는 용량·개수·파일 종류 제한을 요구사항에 맞게 정한다.

최종 패키지 구성(새로 실습한 범위):

```text
src/main/java/com/kh/semi/
├── board/
│   ├── controller/BoardController.java
│   └── model/
│       ├── dao/BoardMapper.java
│       ├── dto/BoardRequestDto.java
│       ├── dto/BoardResponseDto.java
│       ├── service/BoardService.java
│       ├── vo/Board.java
│       └── vo/BoardSummary.java
├── file/
│   ├── FileService.java
│   └── LocalFileService.java
└── configuration/SecurityConfig.java

src/main/resources/
├── mapper/board-mapper.xml
└── application.yml
uploads/  (프로젝트 루트)
```

## 3. Controller와 Request DTO — 우선 요청값 확인

처음에는 BoardMapper의 인터페이스와 BoardService의 빈 save 메소드를 만든 후 Controller를 연결했다.

```java
@Data
@NoArgsConstructor
public class BoardRequestDto {
    @NotBlank
    private String boardTitle;
    @NotBlank
    private String boardContent;
}
```

```java
@PostMapping
public ResponseEntity<Void> insertBoard(
        @Valid BoardRequestDto brd,
        @AuthenticationPrincipal CustomUserDetails user,
        @RequestParam(name = "file", required = false) MultipartFile file) {
    log.info("게시글 정보 : {}, 파일정보 : {}, 사용자아이디 : {}",
            brd, file != null ? file.getOriginalFilename() : "첨부파일없음",
            user.getUsername()); // 수업 중 요청 확인용; 이후 주석 처리
    boardService.save(brd, file, user);
    return ResponseEntity.status(HttpStatus.CREATED).build();
}
```

텍스트는 BoardRequestDto에 바인딩되고 파일은 별도 MultipartFile 인자로 전달된다. JSON 요청만 받는 @RequestBody 방식과 달리 multipart/form-data로 전송한다. 작성자는 요청 폼이 아니라 JWT 인증으로 준비된 principal에서 추출한다.

Postman에서 먼저 POST /api/auth/login으로 발급받은 Access Token을 보호 API의 Authorization에 설정한 뒤 POST /api/boards의 Body → form-data를 구성했다.

| Key | Type | 값 예시 |
| --- | --- | --- |
| boardTitle | Text | 테스트 제목 |
| boardContent | Text | 테스트 내용 |
| file | File | 이미지 파일 (선택) |

처음에는 boardContent 키 오타 때문에 @NotBlank 검증 실패(400)가 발생했다. 키를 바로잡자 Controller 로그에 제목·내용·파일명이 들어왔다. 14:19경 201 Created를 반환했지만 이 시점에는 Service가 비어 있었으므로 DB 저장 또는 파일 저장 성공을 뜻하지 않았다. HTTP 응답과 실제 저장 상태를 별도로 확인해야 한다.

## 4. 파일 저장 책임 분리 — FileService

게시판 Service가 직접 디스크에 파일을 복사하지 않고 파일 저장 인터페이스에 의존하도록 했다. 전날 배운 DIP와 동적 바인딩을 실제 코드에 적용하는 사례다.

```java
public interface FileService {
    String store(MultipartFile file);
}
```

```java
@Slf4j
@Service
public class LocalFileService implements FileService {
    private final Path fileLocation;

    public LocalFileService() {
        this.fileLocation = Paths.get("uploads")
                                 .toAbsolutePath()
                                 .normalize();
    }

    @Override
    public String store(MultipartFile file) {
        return null; // 첫 단계
    }
}
```

- Paths.get: 문자열을 Path 객체로 변환한다.
- toAbsolutePath: 실행 위치 기준 절대 경로를 만든다.
- normalize: 경로 내부의 . 또는 .. 등을 문법적으로 정리한다. 실제 파일 생성이나 검증 기능은 아니다.
- 장점: BoardService가 구체 저장 방식에 덜 의존해 다른 저장소로 바꾸기 쉽다.
- 단점: 인터페이스와 구현 클래스 관리, 복수 구현체일 때 Bean 선택 및 설정이 필요하다.

## 5. 경로 생성 → 파일 복사 → 접근 URL 반환

먼저 원본 파일명으로 대상 Path를 만들었다. resolve까지는 파일이 저장되지 않는다.

```java
String originalFileName = file.getOriginalFilename();
Path targetLocation = this.fileLocation.resolve(originalFileName);
```

그 다음 실제 복사를 구현했다.

```java
try {
    Files.copy(file.getInputStream(), targetLocation,
               StandardCopyOption.REPLACE_EXISTING);
    return "http://localhost:8000/uploads/" + originalFileName;
} catch (IOException e) {
    e.printStackTrace();
    throw new RuntimeException("이상한 파일이다~~");
}
```

file.getInputStream()은 업로드된 파일 내용의 스트림, targetLocation은 저장 위치, REPLACE_EXISTING은 동일 경로의 파일을 덮어쓰는 옵션이다. 처음에는 catch에서 출력만 하고 null을 반환했으나 저장 실패를 정상 완료처럼 취급하지 않도록 예외를 발생시키는 코드로 변경했다.

BoardService에 private final FileService fileService를 추가하고 @RequiredArgsConstructor를 통해 주입받은 뒤 save에서 fileService.store(file)을 호출했다. 14:34경 실제 uploads 폴더에 이미지가 저장되고 STS에서 열리는 것을 확인했다. 그 전에 전송만 하고 저장을 구현하지 않았던 요청 데이터는 영구 저장되지 않는다. Multipart 임시 데이터는 요청 처리가 끝나면 정리될 수 있고, 참조가 사라진 Java 객체는 GC 대상이 된다. 원래 클라이언트 파일이 삭제되는 것은 아니다.

## 6. 동일 파일명이 덮어써지는 문제 — UUID 도입 및 URL 일치

원본명이 같은 파일을 여러 번 보내도 REPLACE_EXISTING 때문에 폴더에는 이미지 하나만 남았다. 15시 수업에서는 확장자를 유지하면서 UUID로 파일명을 변경했다.

```java
String originalFileName = file.getOriginalFilename();
String ext = originalFileName.substring(originalFileName.lastIndexOf("."));
String changeName = UUID.randomUUID() + ext;
Path targetLocation = this.fileLocation.resolve(changeName);
```

이렇게 하면 실제 저장 대상이 거의 고유한 이름으로 생성되어 같은 원본 이름을 반복 업로드해도 별도 파일로 저장할 수 있다. 수업 화면에서 UUID 이름의 파일이 늘어나는 것을 확인했다.

주의: 처음에는 targetLocation만 changeName으로 바꾸고 반환 URL은 originalFileName을 그대로 사용했다. 이 상태에서 DB에 저장한 URL이 실제 파일명과 일치하지 않았다. 16:20경 반환값도 수정했다.

```java
// 변경 전
return "http://localhost:8000/uploads/" + originalFileName;

// 변경 후
return "http://localhost:8000/uploads/" + changeName;
```

- 장점: 이름 충돌 가능성 감소, 파일별 링크 구분.
- 단점: UUID만으로는 원본명이 무엇인지 알기 어렵다. 원본명이 필요하면 메타데이터 저장 설계가 필요하다.
- 과거 DB에 기록된 원본명 URL은 코드 변경만으로 자동 복구되지 않는다. 새로 저장한 URL이 실제 파일을 여는지 재검증할 필요가 있다.

## 7. DB에 저장할 Board 객체 — Builder

RequestDto에는 제목과 내용만 있다. 인증된 작성자, 파일 URL까지 조합하여 DB 저장용 Board를 만들었다. Board 클래스의 필드 순서는 다음과 같다.

```java
@Value
@Builder
public class Board {
    private Long boardNo;
    private String boardTitle;
    private String boardWriter;
    private String boardContent;
    private String fileUrl;
    private LocalDateTime createDate;
    private String status;
}
```

처음 BoardService 안에서 filePath를 변수에 담고 Builder로 객체를 조립했다.

```java
String filePath = fileService.store(file);
Board board = Board.builder()
    .boardTitle(brd.getBoardTitle())
    .boardContent(brd.getBoardContent())
    .boardWriter(user.getUsername())
    .fileUrl(filePath)
    .build();
```

Builder는 필드 이름을 보고 조립할 수 있고 필요한 값만 설정하기 쉽지만, 필수 값이 누락되어도 컴파일이 되는 경우가 있다. 번호(시퀀스), 작성일과 상태(DB 기본값)는 이번 INSERT에서 DB가 채운다. @Value는 필드를 final로 만드는 등 불변 형태의 객체를 위한 Lombok 어노테이션이다.

## 8. 정적 팩토리 of()와 선택적 첨부 — Service 코드 개선

게시글을 만드는 규칙을 Service에서 Board 클래스로 옮겼다.

```java
public static Board of(BoardRequestDto board, String writer, String fileUrl) {
    return Board.builder()
        .boardTitle(board.getBoardTitle().trim())
        .boardContent(board.getBoardContent())
        .boardWriter(writer)
        .fileUrl(fileUrl)
        .build();
}
```

수업에서 설명한 명명 관례: create는 생성 강조, from은 하나의 객체를 다른 형태로 변환, of는 여러 값을 모아 생성. Java가 강제하는 문법 규칙은 아니다. 제목의 앞뒤 공백 제거처럼 생성 규칙을 한 곳에 모으는 효과가 있다.

파일이 선택 사항이므로 file이 없는 경우 저장 메소드를 호출하지 않도록 분리했다.

```java
private String storeIfPresent(MultipartFile file) {
    return file != null ? fileService.store(file) : null;
}
```

최종 저장 서비스:

```java
@Transactional
public void save(@Valid BoardRequestDto brd,
                 MultipartFile file, CustomUserDetails user) {
    boardMapper.save(Board.of(brd, user.getUsername(), storeIfPresent(file)));
}
```

실행 순서를 풀면 file 저장 여부 결정 → Board.of로 객체 조립 → Mapper 호출이다. 중간 변수를 사용하는 방식은 디버깅이 쉽고 중첩 호출은 업무 흐름이 간결해진다. 코드가 짧다고 무조건 좋은 것은 아니다. Board가 RequestDto에 의존하게 되는 점도 설계상 고려할 부분이다.

@Transactional은 DB 작업의 트랜잭션을 관리한다. 파일 시스템 복사까지 DB 롤백에 포함되지는 않으므로 INSERT 실패 후 남는 파일의 보상 삭제 등은 별도 개선 사항이다.

## 9. MyBatis의 XML Mapper 연결 — 게시글 INSERT

기존 어노테이션 SQL 방식과 달리 이번에는 resources/mapper/board-mapper.xml에 SQL을 작성했다. Java 인터페이스의 메소드와 XML의 namespace 및 id를 일치시킨다.

```java
@Mapper
public interface BoardMapper {
    void save(Board of);
}
```

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper
  PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
  "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.kh.semi.board.model.dao.BoardMapper">
    <insert id="save">
        INSERT INTO SEMI_BOARD (
            BOARD_NO, BOARD_TITLE, BOARD_CONTENT, BOARD_WRITER, FILE_URL
        ) VALUES (
            SEMI_BNO.NEXTVAL, #{boardTitle}, #{boardContent},
            #{boardWriter}, #{fileUrl}
        )
    </insert>
</mapper>
```

#{...}는 Board의 프로퍼티 값을 SQL 파라미터로 바인딩한다. 시퀀스 이름은 실제 생성한 SEMI_BNO를 사용한다(초기에 SEQ_SEMI_BNO라는 이름과 달랐던 부분 수정). Mapper 인터페이스는 호출 계약, XML은 실행할 SQL을 담당한다.

```yaml
mybatis:
  configuration:
    jdbc-type-for-null: VARCHAR
    map-underscore-to-camel-case: TRUE
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  mapper-locations: classpath:mapper/*.xml
  type-aliases-package: com.kh.semi.board.model.vo
```

mapper-locations를 추가하여 XML을 탐색하도록 설정했다. 16:07경 INSERT SQL과 Updates: 1 로그, DBeaver의 실제 게시글 행을 확인했다. 기존 jdbc-type-for-null: NULL 설정을 VARCHAR로 변경한 뒤 첨부파일이 없는 요청도 FILE_URL에 SQL NULL이 들어가는 것을 확인했다(16:14경). 문자열 "null"을 저장한다는 뜻은 아니다. 전역 설정 대신 #{fileUrl,jdbcType=VARCHAR}처럼 해당 파라미터에 타입을 명시하는 것도 후속 검토 사항이다. type-aliases-package는 뒤의 SELECT resultType에서 Board·BoardSummary라는 짧은 이름을 쓰기 위해 추가했다.

## 10. 더보기 방식 목록 조회 — 첫 단계와 OFFSET 페이징

목록은 한 번에 다 조회하지 않고 5개씩 내려준다. 처음에는 GET Controller와 Service에 임시 null 반환을 둔 뒤 Mapper를 연결해 조회 결과만 로그로 확인했다.

```java
@GetMapping
public ResponseEntity<List<?>> findAll(
        @RequestParam(name = "page", defaultValue = "0") int page) {
    boardService.findAll(page);
    return ResponseEntity.ok(null); // 수업 중간 단계
}
```

```java
// 중간 단계: 처음에는 Board 타입으로 받으려 했음
List<Board> boards = boardMapper.findAll(page * 5, 5);
```

| 요청 | offset | size | 결과 |
| --- | ---: | ---: | --- |
| /api/boards?page=0 | 0 | 5 | 최신 5개 |
| /api/boards?page=1 | 5 | 5 | 다음 5개 |
| /api/boards?page=2 | 10 | 5 | 다음 5개 |

ORDER BY BOARD_NO DESC로 최신 번호부터 정렬 후 offset만큼 건너뛰고 size만큼 조회한다. @Param 이름이 XML의 #{}와 일치해야 한다. 구현이 단순한 대신 새 게시글이 중간에 추가될 때 중복/누락 가능성이 있고 큰 offset에선 성능 비용이 늘 수 있어 커서 기반 페이징도 나중에 비교할 수 있다.

## 11. BoardSummary 분리 — 조회 데이터 모양을 맞추기

목록 SELECT는 번호·제목·작성자·작성일만 조회하지만 Board에는 7개 필드가 있고 @Value로 생성자를 사용하는 구조였다. 조회 컬럼과 생성자 매핑이 맞지 않는 문제를 생각하며 Board의 @Value를 잠시 @Data로 바꾸었다가 다시 @Value로 되돌리고 목록 전용 클래스를 생성했다.

```java
@Value
public class BoardSummary {
    private Long boardNo;
    private String boardTitle;
    private String boardWriter;
    private java.sql.Date createDate;
}
```

```java
List<BoardSummary> findAll(@Param("offset") int i,
                           @Param("size") int j);
```

```xml
<select id="findAll" resultType="BoardSummary">
    SELECT BOARD_NO, BOARD_TITLE, BOARD_WRITER, CREATE_DATE
    FROM SEMI_BOARD
    WHERE STATUS = 'N'
    ORDER BY BOARD_NO DESC
    OFFSET #{offset} ROW FETCH NEXT #{size} ROWS ONLY
</select>
```

초기 BOARD_WRITE 오타는 BOARD_WRITER로 수정했다. SELECT 컬럼 순서와 BoardSummary 필드 형태를 맞추고 불필요한 내용/파일 URL/상태는 목록에서 조회하지 않도록 했다. 수업에서는 java.sql.Date를 사용했기 때문에 목록에서는 날짜 중심으로 표현된다.

```java
// BoardService
public List<BoardSummary> findAll(int page) {
    return boardMapper.findAll(page * 5, 5);
}

// BoardController
@GetMapping
public ResponseEntity<List<BoardSummary>> findAll(
        @RequestParam(name = "page", defaultValue = "0") int page) {
    return ResponseEntity.ok(boardService.findAll(page));
}
```

수업의 핵심: DTO를 무조건 또 만드는 것이 아니라 조회 데이터와 외부 응답의 모양이 다를 때 필요에 맞게 분리한다. 목록처럼 조회한 모든 필드를 외부에 노출해도 문제가 없다면 그 객체를 직접 반환할 수 있다. 16:53경 콘솔에서 처음 5개(게시글 번호 23, 22, 21, 20, 19), Parameters: 0, 5, Total: 5 및 BoardSummary 객체 목록을 확인했다. 이후 Controller에서 null 대신 목록을 응답하도록 수정했지만 최종 JSON이나 다음 페이지 응답 화면은 별도로 확인하지 않았다.

## 12. GET 조회 권한을 인증 없이 허용

목록 조회 구현과 병행하여 게시판 읽기 및 정적 파일 GET을 공개하기 위해 기존 SecurityConfig에 조건을 추가했다.

```java
requests.requestMatchers(HttpMethod.GET, "/api/boards/**", "/uploads/**")
        .permitAll();
requests.anyRequest().authenticated();
```

처음 작성한 경로에서 빠진 슬래시를 수정했다. 게시글 작성 POST는 인증이 필요하다. permitAll은 인가 단계의 허용 규칙이며 JwtFilter 실행 자체를 생략하는 규칙은 아니다. 만료된 토큰이 포함되면 앞단 필터 구현에 따라 실패할 수 있으므로 공개 GET은 Postman의 No Auth 및 Body none 설정으로 별도 검증한다. 해당 검증 결과와 이미지 URL 접근 성공은 아직 확인하지 않았다.

## 13. 상세 조회 API — PathVariable로 게시글 번호 전달

GET /api/boards/1을 목록 페이징 용도로 보내면 당시 상세 경로가 없어서 404(No mapping)가 발생했다. 페이지 번호는 ?page=1, 상세 조회 번호는 /1이라는 URL 차이를 구분한다.

```java
@GetMapping("/{boardNo}")
public ResponseEntity<BoardResponseDto> findByBoardNo(
        @PathVariable(name = "boardNo") Long boardNo) {
    return ResponseEntity.ok(boardService.findByBoardNo(boardNo));
}
```

처음에는 응답 타입을 ResponseEntity<?>로 적고 Service 구현 후 BoardResponseDto로 구체화했다.

```java
Optional<Board> findByBoardNo(Long boardNo);
```

```xml
<select id="findByBoardNo" resultType="Board">
    SELECT BOARD_NO, BOARD_TITLE, BOARD_WRITER, BOARD_CONTENT,
           FILE_URL, CREATE_DATE, STATUS
    FROM SEMI_BOARD
    WHERE STATUS = 'N'
      AND BOARD_NO = #{boardNo}
</select>
```

목록은 4개 컬럼이 필요했지만 상세 조회에서는 전체 Board의 7개 필드에 대응하는 컬럼을 조회한다. 실제 데이터가 없을 수도 있으므로 Mapper의 반환 타입을 Optional<Board>로 변경했다.

## 14. Optional 처리와 상세 응답 DTO — from()

처음 Service에서는 Board board = boardMapper.findByBoardNo(boardNo) 형태였다. Optional 반환으로 변경한 뒤 orElseThrow를 추가했다.

```java
Board board = boardMapper.findByBoardNo(boardNo)
    .orElseThrow(() -> new RuntimeException("잘못된 요청입니다."));
```

값이 있으면 Board 객체를 꺼내고 없으면 예외를 발생시킨다. RuntimeException은 별도 처리 없이는 500이 될 수 있다. 존재하지 않는 게시글을 404 등 명확한 오류 응답으로 전환하는 것은 후속 과제다.

상세 응답에서는 내부 상태(status)를 제외하려고 BoardResponseDto를 만들었다. 처음 java.sql.Date였던 상세 DTO의 날짜 자료형을 Board와 같은 LocalDateTime으로 수정했다.

```java
@Data
@Builder
public class BoardResponseDto {
    private Long boardNo;
    private String boardTitle;
    private String boardContent;
    private String boardWriter;
    private String fileUrl;
    private LocalDateTime createDate;

    public static BoardResponseDto from(Board board) {
        return BoardResponseDto.builder()
            .boardNo(board.getBoardNo())
            .boardTitle(board.getBoardTitle())
            .boardContent(board.getBoardContent())
            .boardWriter(board.getBoardWriter())
            .fileUrl(board.getFileUrl())
            .createDate(board.getCreateDate())
            .build();
    }
}
```

처음 Builder에서 작성자 매핑을 빠뜨렸다. 필드가 선언돼 있더라도 Builder가 값을 자동으로 채우는 것은 아니므로 boardWriter가 null이 될 수 있었다. 마지막에 .boardWriter(board.getBoardWriter())를 추가했다. DB 값이 정상이라고 해도 객체 변환 구간에서 데이터가 빠질 수 있다는 사례이며, 컴파일 성공만으로 모든 필드가 응답에 들어간다고 보장되지 않는다.

```java
// 최종 BoardService
public BoardResponseDto findByBoardNo(Long boardNo) {
    return BoardResponseDto.from(
        boardMapper.findByBoardNo(boardNo)
            .orElseThrow(() -> new RuntimeException("잘못된 요청입니다."))
    );
}
```

중간 변수로 풀어 이해한다면 Optional 조회 → orElseThrow로 Board 추출 → BoardResponseDto.from(board) → return 순서다. 실제 수업의 최종 코드는 위처럼 중첩 호출로 간결하게 바뀌었다.

## 15. 오늘 만든 데이터 클래스와 HTTP 요청 흐름

| 클래스 | 주요 필드 | 책임 |
| --- | --- | --- |
| BoardRequestDto | 제목, 내용 | 작성 폼 입력 |
| Board | 번호, 제목, 작성자, 내용, URL, 작성일, 상태 | 전체 게시글 정보 |
| BoardSummary | 번호, 제목, 작성자, 작성일 | 목록 조회 결과 및 응답 |
| BoardResponseDto | 번호, 제목, 내용, 작성자, URL, 작성일 | 상세 API 응답 |

```text
게시글 작성:
POST /api/boards (Bearer Token + multipart)
→ Tomcat → JwtFilter / 인가 → DispatcherServlet
→ Controller: BoardRequestDto + MultipartFile + CustomUserDetails
→ Service: storeIfPresent(file) → FileService → LocalFileService
   → uploads에 UUID 파일 저장 → String URL 반환
→ Board.of(dto, writer, url) → Board
→ Mapper.save → XML INSERT → Oracle
→ 201 Created

목록 조회:
GET /api/boards?page=0
→ Controller → Service: page * 5, 5
→ Mapper.findAll → Oracle SELECT → List<BoardSummary>
→ ResponseEntity.ok → JSON 배열

상세 조회:
GET /api/boards/23
→ Controller: @PathVariable Long boardNo
→ Service → Mapper.findByBoardNo → Oracle SELECT
→ Optional<Board> → orElseThrow → Board
→ BoardResponseDto.from(board) → ResponseEntity.ok → JSON 객체
```

## 16. 테스트 결과와 수업 종료 시 상태

| 기능 | 확인 상태 |
| --- | --- |
| 제목·내용·첨부파일 요청 바인딩 | 확인 (오타 수정 후 로그) |
| 파일 복사 및 저장 | 확인 (14:34경 uploads 폴더에서 이미지 열기) |
| UUID 파일명 저장 | 확인 (변경된 이름 여러 개) |
| 게시글 INSERT | 확인 (Updates: 1 및 DBeaver) |
| 파일 미첨부 INSERT | 확인 (FILE_URL NULL 행) |
| 더보기 목록 첫 페이지 | 확인 (5개 조회, BoardSummary 로그) |
| 목록 조회 최종 JSON·두 번째 페이지 | 구현 후 추가 검증 필요 |
| 상세 조회 | Controller·Service·Mapper·DTO 구현; 실제 정상/없는 번호 응답 검증 필요 |
| 게시글 수정·삭제 | 미진행 |

마지막 스크린샷의 서버 콘솔에는 APPLICATION FAILED TO START / Port 8000 was already in use가 표시되었다. 코드가 틀렸다고 단정할 문제가 아니라 다른 프로세스의 포트 점유를 확인해야 한다. 기존 서버를 종료하고 하나만 실행한 뒤 Tomcat 시작 로그 및 최신 코드 반영 여부를 확인한다. 8000 포트 충돌이나 ECONNREFUSED가 먼저 해결되어야 Postman 재검증이 가능하다.

## 17. 다음 실습과 추가 개선 항목

아래는 수업에서 완료한 기능이 아니라 앞으로 검증하거나 개선할 사항이다.

- [ ] 서버 중복 실행 해결: 포트 8000 점유 확인 후 최신 프로젝트 실행.
- [ ] POST /api/boards: 유효한 토큰으로 첨부 있는 글/없는 글 각각 작성, DB 행과 파일명·URL 일치 확인.
- [ ] GET /api/boards?page=0, page=1: JSON 5개씩, 순서와 중복 확인. 마지막 페이지와 범위를 벗어나는 페이지의 응답 확인.
- [ ] GET /api/boards/23 (실제 존재하는 번호를 선택): 작성자가 포함된 JSON과 파일 URL 확인. 존재하지 않는 번호에도 요청해 예외 응답 확인.
- [ ] 공개 GET은 No Auth로 별도 테스트. 보호 POST는 인증 누락·만료 토큰 테스트.
- [ ] MultipartFile의 null/빈 파일, 확장자 없는 이름, 허용 파일 형식과 안전한 경로·스트림 종료, uploads 폴더 생성, 저장 실패 처리.
- [ ] 파일 URL의 localhost 하드코딩 제거와 이전 URL 데이터 수정 검토. 배포 환경에 맞는 저장소 접근 및 파일 권한 정책.
- [ ] DB INSERT 실패 후 파일 정리(보상 작업), 페이지 파라미터 음수/과도한 값 검증 및 더보기 종료 기준 검토.
- [ ] 업로드 URL 및 DB 스키마의 길이, 오류 응답 설계, 관련 테스트 추가.

복습 순서는 테이블 설계 → 업로드 설정 → 빈 Controller/Service → 요청값 확인 → FileService → 디스크 복사 → 파일명 충돌 → UUID → Builder → of() → 선택적 파일 처리 → XML INSERT 및 NULL → OFFSET → GET 권한 설정(목록 구현과 병행) → BoardSummary 및 목록 응답 → 상세 조회 → Optional → from() → 응답·DB 검증이다. 각 단계에서 데이터 타입과 객체가 생성·전달되는 위치, 변경 전후의 장점·단점을 직접 설명하는 것을 목표로 한다. 독립 구현이나 운영 환경 검증을 끝냈다는 의미는 아니다.

공개 저장소와 학습 문서에는 실제 JWT, 비밀키, DB 비밀번호, 비밀번호 해시, 개인 이미지 및 인증정보가 표시된 화면을 포함하지 않았다.
