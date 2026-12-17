# 2026.12.17 부산 맛집 공공 API와 카카오맵

오늘은 부산시 공공데이터를 이용해 맛집 목록과 상세 페이지를 만드는 실습을 했다. 회원 CRUD와 달리 DB 대신 외부 API에서 데이터를 받아왔다. 아직 혼자 작성하기는 어렵고 요청과 응답 흐름부터 다시 공부해야겠다.

## 외부 API 호출

Spring Boot의 FoodService에서 StringBuilder로 요청 주소를 만들고 URI로 변환한 뒤 RestTemplate으로 GET 요청을 보냈다.

```java
String res = new RestTemplate().getForObject(uri, String.class);
return res;
```

처음에는 서버 로그에 JSON이 찍혔는데 React에는 빈 응답이 왔다. Service에서 return null을 하고 있었기 때문이다. 콘솔에 출력하는 것과 값을 반환하는 것은 다르다는 점을 다시 복습해야겠다.

React → Axios → FoodController → FoodService → RestTemplate → 부산시 공공데이터 API

목록은 GET /foods?pageNo=1, 상세는 GET /foods/70 형태로 요청한다. Controller에서는 각각 @RequestParam과 @PathVariable로 값을 받는다. 상세 조회 시 외부 API에 UC_SEQ를 추가한다.

## 더 보기

```jsx
setFoods((f) => [...f, ...res.item]);
setPageNo((pageNo) => pageNo + 1);
```

처음에는 페이지를 교체하는 기능인 줄 알았다. 더 보기는 기존 목록을 유지하면서 새 목록을 추가하는 기능이다. 이전 상태를 바탕으로 다음 상태를 만들 때 함수형 setter를 사용한다. useEffect의 의존성에 pageNo를 넣고 로딩 중에는 disabled로 버튼을 막았다.

## 상세 조회

```jsx
// Foods.jsx
navi(`/foods/${food.UC_SEQ}`);

// App.jsx
<Route path="/foods/:no" element={<FoodDetail />} />

// FoodDetail.jsx
const { no } = useParams();
```

navi는 화면 주소를 변경하고 Axios는 서버에 요청한다. 상세 응답에서는 item 배열의 첫 번째 객체를 꺼낸다.

```js
export const getFood = (no) =>
  api.get(`/foods/${no}`).then((res) => res.data?.getFoodKr.item[0]);
```

useEffect에서 getFood(no)를 호출하고 결과가 있으면 setFood로 저장한다. 결과가 없거나 요청에 실패하면 안내 메시지를 출력한다.

## 카카오맵

FoodDetail에서 위도, 경도, 주소를 Props로 전달했다. index.html에 카카오맵 SDK를 추가하고 autoload=false를 설정했다.

```jsx
<KakaoMap lat={food.LAT} lng={food.LNG} address={food.ADDR1} />
```

```jsx
const mapBox = useRef(null);
// JSX에서 <div ref={mapBox}>로 연결
kakao.maps.load(() => {
  const position = new kakao.maps.LatLng(lat, lng);
  const map = new kakao.maps.Map(mapBox.current, {
    center: position,
    level: 3,
  });
  const marker = new kakao.maps.Marker({ position });
  marker.setMap(map);
});
```

useRef의 current를 통해 실제 DOM 요소에 접근한다. useState와 달리 current를 변경하는 것만으로는 다시 렌더링되지 않는다.

## 다시 공부할 부분

- [ ] Java와 JavaScript의 객체, 생성자, 함수, 반환값
- [ ] Bean 생성과 DI, Controller에서 Service로 값 전달
- [ ] HTTP 요청과 응답, JSON 구조, then과 catch
- [ ] useState, useEffect, Props, useRef 차이
- [ ] 목록부터 상세 조회와 지도 출력까지 혼자 다시 구현
- [ ] 지도 주소 props 오타(address/adress), 오류 메시지 처리, SDK 실행 확인

오늘 진도가 많아서 기초가 부족하다는 것을 느꼈다. 밤 10시 30분까지 자습하면서 새로운 진도보다 기본 개념을 먼저 복습할 예정이다.

수업 실습 기반 학습 노트. AI의 정리 도움을 받았으며 지도 실행 검증과 개인 재구현은 아직 남아 있다. 인증키는 기록에서 제외했다.
