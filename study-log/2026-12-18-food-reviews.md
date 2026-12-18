# 2026.12.18 부산 맛집 리뷰 등록과 조회

오늘은 어제 만든 맛집 상세 페이지에 리뷰를 등록하고 조회하는 기능을 추가했다. 공공 API에서 맛집 정보를 가져오는 것과 달리, 리뷰는 직접 만든 Oracle 테이블에 저장한다. 요청부터 DB까지 값이 어떻게 이동하는지 다시 따라가 보면서 복습하려고 한다.

## 리뷰 테이블

처음에는 맛집 번호, 리뷰 내용, 작성일만 만들었다가 리뷰마다 구분할 수 있는 번호가 필요해서 기본키와 시퀀스를 추가했다.

```sql
CREATE SEQUENCE SEQ_REVIEW_NO;

CREATE TABLE TB_REVIEW (
    REVIEW_NO NUMBER PRIMARY KEY,
    UC_SEQ NUMBER NOT NULL,
    REVIEW_CONTENT VARCHAR2(500) NOT NULL,
    CREATE_DATE DATE DEFAULT SYSDATE
);
```

| 컬럼 | 값을 정하는 곳 |
| --- | --- |
| REVIEW_NO | Oracle 시퀀스 |
| UC_SEQ | 요청 URL의 맛집 번호 |
| REVIEW_CONTENT | 사용자가 입력한 내용 |
| CREATE_DATE | DB의 SYSDATE |

## 등록 API와 객체 분리

같은 주소라도 POST는 등록, GET은 조회에 사용한다. 예를 들어 70번 맛집의 리뷰 주소는 `/foods/70/reviews`이다. 사용자가 직접 정하면 안 되는 리뷰 번호와 작성일은 요청 객체에 넣지 않았다.

```java
@Getter
@NoArgsConstructor
public class ReviewRequest {
    @NotBlank(message = "리뷰 내용은 필수 작성 요소입니다.")
    @Size(max = 166, message = "리뷰는 166자까지 작성할 수 있습니다.")
    private String reviewContent;
}
```

```java
@PostMapping
public ResponseEntity<Void> insertReview(
        @Valid @RequestBody ReviewRequest rr,
        @PathVariable("ucSeq") Long ucSeq) {
    reviewService.insertReview(ucSeq, rr);
    return ResponseEntity.status(HttpStatus.CREATED).body(null);
}
```

ReviewRequest는 요청 본문을 받고, Review는 저장에 사용할 값과 규칙을 가지며, ReviewResponse는 화면에 돌려줄 값을 담는다. Controller에 있는 @RequestMapping("/foods/{ucSeq}/reviews")에 @PostMapping이 연결된다.

## Builder와 객체 생성 책임

처음에는 Service에서 맛집 번호를 검사하고 Review 객체를 만들었다. 수업 중에 이 부분을 Review 클래스의 static 메소드로 옮겼다. 객체를 만드는 방법과 생성 시 확인할 규칙을 한곳에 두기 위해서다.

```java
public static Review create(Long ucSeq, String reviewContent) {
    if (ucSeq == null || ucSeq < 0) {
        throw new NegativeSeqException("맛집 번호가 올바르지 않습니다.");
    }

    return Review.builder()
                 .ucSeq(ucSeq)
                 .reviewContent(reviewContent)
                 .build();
}
```

```java
// ReviewService
public void insertReview(Long ucSeq, ReviewRequest rr) {
    reviewMapper.insertMapper(Review.create(ucSeq, rr.getReviewContent()));
}
```

`rr.getReviewContent()`로 문자열을 꺼내고, `Review.create()`로 Review 객체를 만들어 반환한다. 그 객체가 Mapper의 인자로 전달된다. @Builder는 Lombok이 빌더 코드를 생성해 주는 애노테이션이다. 필드 이름을 보면서 값을 지정할 수 있으며 마지막 build()에서 Review 객체를 만든다.

NegativeSeqException은 RuntimeException을 상속하며 GlobalExceptionHandler의 @ExceptionHandler에서 HTTP 400 응답으로 처리하도록 했다.

```java
// ReviewMapper
@Insert("INSERT INTO TB_REVIEW VALUES(SEQ_REVIEW_NO.NEXTVAL, #{ucSeq}, #{reviewContent}, SYSDATE)")
void insertMapper(Review review);
```

등록 시 흐름: JSON → ReviewRequest → Review → MyBatis → TB_REVIEW

## 리뷰 목록 조회

맛집 번호를 조건으로 리뷰를 조회하고 최신 리뷰 번호부터 정렬한다.

```sql
SELECT REVIEW_NO, UC_SEQ, REVIEW_CONTENT, CREATE_DATE
FROM TB_REVIEW
WHERE UC_SEQ = 70
ORDER BY REVIEW_NO DESC;
```

Mapper의 @Select에서는 고정된 70 대신 `#{ucSeq}`를 사용하고 `List<Review>`를 반환한다. DB에서 조회한 Review를 그대로 화면에 제공하지 않고 ReviewResponse로 변환했다. 날짜도 문자열로 바꿔 전달한다.

```java
// ReviewResponse
public static ReviewResponse from(Review review) {
    return new ReviewResponse(
        review.getReviewNo(),
        review.getReviewContent(),
        review.getCreateDate()
              .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    );
}
```

처음에는 for문에서 하나씩 꺼내 Response로 바꾸고 새 리스트에 add했다. 이후 Stream의 map을 이용하는 코드로 변경했다.

```java
// ReviewService
public List<ReviewResponse> selectReviewList(Long ucSeq) {
    return reviewMapper.selectReviewList(ucSeq)
            .stream()
            .map(review -> ReviewResponse.from(review))
            .toList();
}
```

```java
// ReviewController
@GetMapping
public List<ReviewResponse> selectReviewList(
        @PathVariable("ucSeq") Long ucSeq) {
    return reviewService.selectReviewList(ucSeq);
}
```

조회 시 흐름: TB_REVIEW → Review 목록 → ReviewResponse 목록 → JSON

## React에서 리뷰 등록 및 새로 조회하기

상세 페이지의 라우터 변수를 no에서 id로 통일했다. FoodDetail의 useParams()에서 맛집 번호를 가져오고 Reviews 컴포넌트에 props로 넘겼다. Controller에 @CrossOrigin(origins = "http://localhost:5173")도 추가했다.

```jsx
const { id } = useParams();
const [content, setContent] = useState("");
const [refresh, setResfresh] = useState(false);

const createReview = () => {
  if (content.trim() === "") {
    alert("댓글 내용을 입력해 주세요.");
    return;
  }

  axios.post(`http://localhost:8010/foods/${id}/reviews`, {
    reviewContent: content,
  }).then(() => {
    setContent("");
    setResfresh((refresh) => !refresh);
  });
};
```

```jsx
<input value={content ?? ""} onChange={(e) => setContent(e.target.value)} />
<button onClick={createReview}>작성하기</button>
<Reviews id={id} refresh={refresh} />
```

POST 요청의 JSON 속성 이름은 ReviewRequest의 필드 이름인 reviewContent와 맞춰야 한다. 등록 성공 후 입력값을 비우고 refresh 값을 반대로 변경했다.

```jsx
// Reviews.jsx
const [reviews, setReviews] = useState([]);
const id = props.id;

useEffect(() => {
  axios.get(`http://localhost:8010/foods/${id}/reviews`)
    .then((result) => setReviews([...result.data]));
}, [id, props.refresh]);
```

refresh가 false에서 true 또는 true에서 false로 바뀌면 자식 컴포넌트의 useEffect가 다시 실행된다. 전체 페이지를 새로고침하지 않아도 리뷰 목록에 대한 GET 요청을 다시 보낼 수 있다. 이번 GET 응답은 배열 자체이므로 result.data를 사용한다. reviews.map으로 표에 표시하고, 배열이 비어 있으면 댓글이 없다는 메시지를 보여준다.

## 실습 확인 및 복습할 부분

- [x] Swagger에서 리뷰 등록 요청(201 Created) 확인
- [x] Oracle에서 저장된 리뷰 조회 확인
- [ ] React에서 최종 등록 및 목록 갱신까지 다시 실행해 보기
- [ ] Java 생성자와 static 메소드, 인자 전달, 반환값 복습
- [ ] Request, 도메인 객체, Response를 왜 나누는지 직접 구현하며 확인
- [ ] Builder와 Stream의 map을 for문과 비교해 보기
- [ ] props, 상태 변경, useEffect의 재실행 과정을 연습

추가로 보완할 점은 리뷰 요청 실패 처리, 중복 등록 방지, 번호 0에 대한 검사다. 현재 Review.create()의 조건은 음수와 null만 막으며, 공개된 생성자나 빌더로 생성하면 create()의 검사도 거치지 않을 수 있다.

오늘은 단순히 기능을 추가하는 것뿐만 아니라 각 클래스가 자기 역할만 하도록 나누는 내용을 배웠다. 아직 메소드 호출과 객체 생성 과정에서 막히는 부분이 많다. 주말에는 회원 CRUD처럼 작은 기능부터 직접 만들어 보려고 한다.

수업 실습 기반 학습 노트. AI의 정리 도움을 받았으며 코드 일부를 발췌했다. 혼자 재구현하고 전체 화면 동작을 검증하는 것은 복습 과제로 남겨 둔다. 인증키는 제외했다.
