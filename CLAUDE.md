# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

채팅방 CSV를 올리면 요약, 주요 주제, 방장이 할 일을 보여주는 앱이다. Java Spring을 기초부터 배우려고 만든 MVP라서 코드를 짧고 읽기 쉽게 유지한다. DB는 쓰지 않는다. 코드 주석과 화면 문구는 한국어로 쓴다.

## 명령

```bash
# 저장소 루트
scripts/check.sh     # 커밋 전 전체 검사(테스트, 빌드, 린트, 훅 테스트). 실패한 항목만 로그가 나온다
scripts/e2e.sh       # VPS 없이 가짜 AI와 Chrome으로 업로드부터 결과까지 확인
scripts/doctor.sh    # 터널, Spring, 화면 중 꺼진 것과 켜는 방법

# backend/ (Java 21, Spring Boot 4)
./gradlew bootRun
./gradlew test
./gradlew test --tests '*AnalysisServiceTest'              # 클래스 하나
./gradlew test --tests '*AnalysisServiceTest.메서드이름'     # 테스트 하나

# frontend/ (Node 24.15 이상)
npm run dev
npm test
npx vitest run src/App.test.tsx -t '테스트 이름 일부'        # 테스트 하나
npm run build    # 타입 검사(tsc -b) 포함
npm run lint     # oxlint
```

실제 AI까지 쓰려면 SSH 터널과 `OPEN_WEBUI_API_KEY` 환경 변수가 필요하다(순서는 README). 테스트에는 둘 다 필요 없다.

## 구조

전체 흐름, 함께 바꿔야 하는 파일, 이유가 있는 설정은 아래 문서에 있다. 구조가 바뀌면 이 문서도 고친다.

@architecture.md

## Spring Boot 4에서 달라진 위치

- Jackson: `tools.jackson.*`
- `@WebMvcTest`: `org.springframework.boot.webmvc.test.autoconfigure`
- `@RestClientTest`: `org.springframework.boot.restclient.test.autoconfigure`

## 저장소 규칙

- 구현 코드는 Bash가 아니라 Edit이나 Write로 고친다. 그래야 TDD 가드(`.claude/hooks/tdd-guard.sh`)가 짝 테스트를 확인한다.
- 원격 저장소가 공개다. 실제 대화와 닉네임, VPS 주소, API 키를 코드, 테스트, 문서에 넣지 않는다. 테스트 대화는 지어낸 것을 쓴다.
- Ollama 포트(11434)를 인터넷에 열지 않는다. 접속은 SSH 터널로만 한다.
- 설계와 계획 문서는 `docs/superpowers/`에 있다.
