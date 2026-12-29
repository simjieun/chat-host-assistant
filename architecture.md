# 구조

## 전체 흐름

```
React(5173) → Vite 프록시 /api → Spring(127.0.0.1:8080) → SSH 터널(localhost:3001) → VPS의 Open WebUI(/ollama/api/chat) → Ollama
```

API는 `POST /api/analysis`(multipart `file`) 하나가 중심이다. `AnalysisController` → `AnalysisService`(순서 결정) → `ChatCsvParser`(CSV 읽기), `OllamaClient`(AI 호출).

## 여러 파일에 걸친 약속

- **근거는 번호로만 받는다.** `OllamaClient`가 메시지에 `[1]`부터 번호를 붙여 보내고, AI는 `messageNumber`로 답하고, `AnalysisService`가 보낸 목록에서 실제 메시지를 찾아 붙인다. 없는 번호면 `evidence`는 `null`이다. AI가 근거를 지어내지 못하게 하려는 것이다.
- **파일 전체를 분석하지 않는다.** 뒤에서부터 `ollama.max-chars`(이름 + 본문 + 줄마다 10자)까지만 보낸다. `toNumberedLines`의 줄 모양을 바꾸면 `AnalysisService.LINE_OVERHEAD`도 맞춘다. `max-chars`를 늘릴 때는 `num-ctx`에 프롬프트, 대화, 답변(`num-predict`)이 모두 들어가는지 본다.
- **AI 답의 모양**을 바꾸면 `OllamaClient`의 `SYSTEM_PROMPT`, `ANSWER_SCHEMA`, `readAnswer` 검사와 `AiAnswer`, E2E의 가짜 답(`frontend/e2e/fake-ai.mjs`)을 함께 바꾼다. 화면에 주는 모양은 `AnalysisResult`와 `frontend/src/api.ts`의 타입이 짝이다.
- **오류 문구**는 `InvalidCsvException`(400)과 `OllamaException`(502)에 한국어로 담고, `ApiExceptionHandler`가 `{message}`로 바꾸면 화면이 그대로 보여준다.

## 이유가 있는 설정

- `HttpClientConfig`의 HTTP/1.1 고정: 기본값은 `Upgrade: h2c` 헤더를 붙이는데, 그러면 uvicorn(Open WebUI)이 요청 본문을 받지 못한다.
- `ANSWER_SCHEMA`의 `LinkedHashMap`: AI가 속성 순서대로 답을 쓰므로 순서가 바뀌는 `Map.of`를 쓰지 않는다.
- AI 호출 실패 로그에는 예외 종류와 상태 코드만 남긴다. 예외 메시지에는 대화나 API 키가 섞일 수 있다.
- `server.address: 127.0.0.1`: 로그인 기능이 없어 내 컴퓨터에서만 접속하게 한다.
