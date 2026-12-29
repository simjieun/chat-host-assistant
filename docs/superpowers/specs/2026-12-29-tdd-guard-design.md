# TDD 가드 훅 설계

## 목적

Claude가 구현 코드를 쓰기 직전에 짝이 되는 테스트 파일이 있는지 확인하고, 없으면 막아서 테스트부터 쓰게 한다.

[원본 스크립트](https://github.com/jha0313/demo-project/blob/main/.claude/hooks/tdd-guard.sh)의 구조(stdin JSON 읽기, 예외 통과, `deny` 응답)를 가져오고 판정 규칙은 이 프로젝트에 맞게 새로 쓴다.

## 방식 비교

- **A. 테스트 파일이 있으면 통과 (선택):** 단순하고 리팩터링을 방해하지 않는다. 이미 테스트가 있는 파일에 새 테스트 없이 기능을 더해도 통과한다.
- **B. 테스트에 커밋 전 변경도 있어야 통과:** 더 엄격하지만 동작이 그대로인 리팩터링과 주석 수정도 막힌다.

## 규칙

| 대상 | 통과 조건 |
|---|---|
| `backend/src/main/java/**/X.java` | `src/test/java`의 같은 패키지에 `XTest.java` 또는 `XTests.java` |
| `frontend/src/**/X.ts(x)` | 같은 폴더나 `__tests__/`에 `X.test.ts(x)` 또는 `X.spec.ts(x)` |
| `ApiExceptionHandler` | `AnalysisControllerTest` |
| `HttpClientConfig` | `OllamaHttpTest` |
| `frontend/src/api.ts` | `App.test.tsx` |
| `*Application.java`, `*Exception.java`, 메서드 없는 `record`, `main.tsx`, `*.d.ts` | 항상 통과 |
| 그 밖(설정, 문서, CSS, 테스트) | 항상 통과 |

막을 때는 먼저 만들 테스트 파일 경로를 한국어로 알려준다.

## 파일

- `.claude/hooks/tdd-guard.sh`: 가드
- `.claude/hooks/tdd-guard.test.sh`: 가드 테스트
- `.claude/settings.json`: `PreToolUse`의 `Edit|Write|Bash`에 등록

## 하지 않는 것

- Bash로 구현 코드를 쓰는 명령은 짝 테스트를 확인하지 않고 막은 뒤 Edit이나 Write를 쓰게 한다. 명령의 글자만 보므로 드물게 놓치거나 잘못 막을 수 있다.
- 테스트를 실행하거나 실패 여부를 확인하지 않는다.
