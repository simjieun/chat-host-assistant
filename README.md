# 채팅방 방장 도우미

채팅방 CSV를 올리면 요약, 주요 주제, 방장이 할 일을 한 화면에 보여준다.

```
React(5173) ──CSV──> Spring(8080) ──SSH 터널(3001)──> VPS의 Open WebUI ──> Ollama
```

- 분석할 때 **대화 내용이 내 VPS로 전송된다.**
- 분석 결과는 저장되지 않는다. 새로고침하면 결과와 체크 표시가 사라진다.

## 필요한 것

- Java 21, Node.js
- Open WebUI와 Ollama가 켜져 있는 VPS, Open WebUI API 키

## 켜는 순서

터미널 세 개를 쓴다.

### 1. SSH 터널 (터미널 1)

```bash
ssh -N -L 3001:localhost:3000 사용자@VPS주소
```

아무 글자도 안 나오면 연결된 것이다. 분석하는 동안 켜 둔다.

### 2. API 키와 Spring (터미널 2)

```bash
read -rs OPEN_WEBUI_API_KEY && export OPEN_WEBUI_API_KEY
```

아무것도 안 보이는 상태에서 API 키를 붙여 넣고 Enter를 누른다. 키가 화면과 명령 기록에 남지 않는다. 같은 터미널에서 Spring을 켠다.

```bash
cd backend
./gradlew bootRun
```

### 3. 화면 (터미널 3)

```bash
cd frontend
npm install
npm run dev
```

브라우저에서 `http://localhost:5173`을 열고 CSV 파일을 고른 뒤 **분석하기**를 누른다.

## CSV 형식

- 첫 줄은 `Date,User,Message` 또는 `날짜,이름,메시지`
- 칸은 쉼표나 탭으로 나눈다. 쉼표나 줄바꿈이 들어간 메시지는 따옴표로 감싼다.
- UTF-8로 저장하고, 크기는 10MB 이하
- 오래된 메시지가 위에 오는 순서. 최근 메시지부터 `ollama.max-chars` 글자까지만 분석한다.

```csv
날짜,이름,메시지
2026-12-28 14:02:00,민수,회비 어디로 보내요?
2026-12-28 14:05:00,지우,"모임 장소도 알려주세요.
저는 처음이에요."
```

## 모델 바꾸기

`backend/src/main/resources/application.yml`의 `ollama.model`을 고치고 Spring을 다시 켠다. 분석하는 분량은 같은 파일의 `ollama.max-chars`다.

## 주의

- **Ollama 포트(11434)를 인터넷에 열지 않는다.** 인증이 없어 누구나 쓸 수 있게 된다. 접속은 SSH 터널로만 한다.
- API 키, 실제 대화 CSV, VPS 주소는 커밋하지 않는다.

## 테스트

```bash
cd backend && ./gradlew test
cd frontend && npm test && npm run build && npm run lint
```
