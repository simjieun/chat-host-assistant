#!/bin/bash
# tdd-guard.sh 테스트. 실행: bash .claude/hooks/tdd-guard.test.sh

HOOK_DIR=$(cd "$(dirname "$0")" && pwd)
GUARD="$HOOK_DIR/tdd-guard.sh"
REPO=$(cd "$HOOK_DIR/../.." && pwd)

ROOT=$(mktemp -d)
trap 'rm -rf "$ROOT"' EXIT
MAIN="$ROOT/backend/src/main/java/com/example/backend"
TEST="$ROOT/backend/src/test/java/com/example/backend"
SRC="$ROOT/frontend/src"
mkdir -p "$MAIN/chat" "$TEST/chat" "$SRC/__tests__"

PASSED=0
FAILED=0

ok() { PASSED=$((PASSED + 1)); }
fail() { FAILED=$((FAILED + 1)); echo "실패: $1"; }

write_json() { jq -n --arg p "$1" --arg c "$2" '{tool_name: "Write", tool_input: {file_path: $p, content: $c}}'; }
edit_json() { jq -n --arg p "$1" --arg n "$2" '{tool_name: "Edit", tool_input: {file_path: $p, old_string: "x", new_string: $n}}'; }
bash_json() { jq -n --arg c "$1" '{tool_name: "Bash", tool_input: {command: $c}}'; }

# 사용: allows "설명" "입력 JSON"
allows() {
  local out status
  out=$(printf '%s' "$2" | bash "$GUARD" 2>&1)
  status=$?
  if [ "$status" -eq 0 ] && [ -z "$out" ]; then ok; else fail "$1 (통과해야 함, 종료 코드 $status) $out"; fi
}

# 사용: denies "설명" "입력 JSON" "안내에 들어갈 문구"
denies() {
  local out reason
  out=$(printf '%s' "$2" | bash "$GUARD" 2>&1)
  reason=$(printf '%s' "$out" | jq -r 'select(.hookSpecificOutput.hookEventName == "PreToolUse" and .hookSpecificOutput.permissionDecision == "deny") | .hookSpecificOutput.permissionDecisionReason' 2>/dev/null)
  case "$reason" in
    *"$3"*) ok ;;
    *) fail "$1 (막고 '$3'을 안내해야 함) $out" ;;
  esac
}

CLASS='public class Foo { int one() { return 1; } }'

# 백엔드
denies "테스트 없는 클래스" "$(write_json "$MAIN/Foo.java" "$CLASS")" "backend/src/test/java/com/example/backend/FooTest.java"
denies "이름에 test 글자가 든 클래스" "$(write_json "$MAIN/LatestMessage.java" "$CLASS")" "LatestMessageTest.java"
denies "Edit도 검사" "$(edit_json "$MAIN/Foo.java" "return 2;")" "FooTest.java"
allows "백엔드 테스트 파일" "$(write_json "$TEST/FooTest.java" "$CLASS")"
touch "$TEST/FooTest.java" "$TEST/BarTests.java" "$TEST/chat/DeepTest.java"
allows "XTest가 있는 클래스" "$(write_json "$MAIN/Foo.java" "$CLASS")"
allows "XTests가 있는 클래스" "$(write_json "$MAIN/Bar.java" "$CLASS")"
allows "하위 패키지의 짝 테스트" "$(write_json "$MAIN/chat/Deep.java" "$CLASS")"
denies "다른 패키지의 테스트는 짝이 아님" "$(write_json "$MAIN/Deep.java" "$CLASS")" "com/example/backend/DeepTest.java"
allows "Application 클래스" "$(write_json "$MAIN/BackendApplication.java" "$CLASS")"
allows "예외 클래스" "$(write_json "$MAIN/InvalidCsvException.java" "$CLASS")"

# record
RECORD='package com.example.backend;

import java.util.List;

// 값만 담는다; 로직은 없다.
public record Answer(String summary, List<String> topics) {

	public record Action(String title) {
	}

}'
LOGIC_RECORD='public record Answer(String summary) {
	public Answer {
		if (summary == null) throw new IllegalArgumentException();
	}
}'
allows "메서드 없는 record" "$(write_json "$MAIN/Answer.java" "$RECORD")"
denies "로직 있는 record" "$(write_json "$MAIN/Answer.java" "$LOGIC_RECORD")" "AnswerTest.java"
printf '%s' "$RECORD" > "$MAIN/Answer.java"
allows "record 필드 수정" "$(edit_json "$MAIN/Answer.java" "String summary, int count")"
denies "record에 메서드 추가" "$(edit_json "$MAIN/Answer.java" "int size() { return topics.size(); }")" "AnswerTest.java"

# 다른 테스트가 검증하는 파일
denies "ApiExceptionHandler의 테스트가 없음" "$(write_json "$MAIN/ApiExceptionHandler.java" "$CLASS")" "AnalysisControllerTest.java"
denies "HttpClientConfig의 테스트가 없음" "$(write_json "$MAIN/HttpClientConfig.java" "$CLASS")" "OllamaHttpTest.java"
denies "api.ts의 테스트가 없음" "$(write_json "$SRC/api.ts" "x")" "frontend/src/App.test.tsx"
touch "$TEST/AnalysisControllerTest.java" "$TEST/OllamaHttpTest.java" "$SRC/App.test.tsx"
allows "ApiExceptionHandler" "$(write_json "$MAIN/ApiExceptionHandler.java" "$CLASS")"
allows "HttpClientConfig" "$(write_json "$MAIN/HttpClientConfig.java" "$CLASS")"
allows "api.ts" "$(write_json "$SRC/api.ts" "x")"

# 프론트엔드
denies "테스트 없는 컴포넌트" "$(write_json "$SRC/Upload.tsx" "x")" "frontend/src/Upload.test.tsx"
denies "테스트 없는 ts" "$(write_json "$SRC/format.ts" "x")" "frontend/src/format.test.ts"
denies "이름에 test 글자가 든 ts" "$(write_json "$SRC/latest.ts" "x")" "latest.test.ts"
touch "$SRC/Upload.test.tsx" "$SRC/format.spec.ts" "$SRC/__tests__/date.test.ts"
allows "test 파일이 있는 컴포넌트" "$(write_json "$SRC/Upload.tsx" "x")"
allows "spec 파일이 있는 ts" "$(write_json "$SRC/format.ts" "x")"
allows "__tests__에 테스트가 있는 ts" "$(write_json "$SRC/date.ts" "x")"
allows "프론트 테스트 파일" "$(write_json "$SRC/New.test.tsx" "x")"
allows "__tests__ 안의 파일" "$(write_json "$SRC/__tests__/helper.ts" "x")"
allows "main.tsx" "$(write_json "$SRC/main.tsx" "x")"
allows "타입 선언" "$(write_json "$SRC/vite-env.d.ts" "x")"

# 검사 대상이 아닌 파일
allows "CSS" "$(write_json "$SRC/App.css" "x")"
allows "vite 설정" "$(write_json "$ROOT/frontend/vite.config.ts" "x")"
allows "application.yml" "$(write_json "$ROOT/backend/src/main/resources/application.yml" "x")"
allows "문서" "$(write_json "$ROOT/README.md" "x")"
allows "파일 경로 없음" '{"tool_input": {}}'

# 공백이 든 경로
mkdir -p "$ROOT/my app/frontend/src"
denies "공백이 든 경로" "$(write_json "$ROOT/my app/frontend/src/a b.ts" "x")" "a b.test.ts"

# Bash로 소스 파일을 쓰면 짝 테스트가 있어도 막는다.
USE_EDIT="Edit이나 Write"
denies "cat으로 쓰기" "$(bash_json "cat > frontend/src/App.tsx <<'E'
x
E")" "$USE_EDIT"
denies "cd 뒤의 상대 경로" "$(bash_json 'cd backend/src/main/java/com/example/backend; cat > Foo.java <<E')" "Foo.java"
denies "변수 경로" "$(bash_json 'cat > "$M"/Foo.java <<E')" "$USE_EDIT"
denies "공백 없는 이어 쓰기" "$(bash_json 'echo x >>src/api.ts')" "$USE_EDIT"
denies "tee" "$(bash_json 'echo x | tee -a src/api.ts')" "$USE_EDIT"
denies "저장소 안의 절대 경로" "$(bash_json "cat > $REPO/frontend/src/App.tsx <<E")" "$USE_EDIT"
denies "sed -i" "$(bash_json "cd frontend && sed -i '' 's/a/b/' src/App.tsx")" "$USE_EDIT"
denies "perl -pi" "$(bash_json "perl -pi -e 's/a/b/' frontend/src/App.tsx")" "$USE_EDIT"
denies "python open" "$(bash_json "python3 - <<'E'
p='backend/src/main/java/com/example/backend/Foo.java'
s=open(p).read()
open(p,'w').write(s)
E")" "$USE_EDIT"
denies "python write_text" "$(bash_json "python3 -c \"Path('frontend/src/api.ts').write_text('x')\"")" "$USE_EDIT"
denies "node writeFileSync" "$(bash_json "node -e \"fs.writeFileSync('frontend/src/api.ts', 'x')\"")" "$USE_EDIT"

allows "Bash로 백엔드 테스트 쓰기" "$(bash_json 'cat > src/test/java/com/example/backend/FooTest.java <<E')"
allows "Bash로 프론트 테스트 쓰기" "$(bash_json 'cat > frontend/src/App.test.tsx <<E')"
allows "Bash로 프론트 테스트 고치기" "$(bash_json "sed -i '' 's/a/b/' frontend/src/App.test.tsx")"
allows "저장소 밖에 쓰기" "$(bash_json 'cat > /private/tmp/x/App.tsx <<E')"
allows "저장소 밖 고치기" "$(bash_json "sed -i '' 's/a/b/' /private/tmp/x/frontend/src/App.tsx")"
allows "CSS 고치기" "$(bash_json "sed -i '' 's/a/b/' frontend/src/App.css")"
allows "문서 고치기" "$(bash_json "sed -i '' 's/a/b/' README.md")"
allows "소스 읽기" "$(bash_json "sed -n 1,20p frontend/src/App.tsx; grep -rni x backend/src/main/java 2>&1 | head > /dev/null")"
allows "python으로 읽기" "$(bash_json "python3 -c \"print(open('frontend/src/App.tsx').read())\"")"
allows "소스 되돌리기" "$(bash_json 'git checkout -- frontend/src/App.tsx && git restore backend/src/main/java')"
allows "gradle과 npm" "$(bash_json "cd backend && ./gradlew test --tests '*FooTest' 2>&1 | tail -5; cd ../frontend && npx vitest run src/App.test.tsx > /private/tmp/out.log")"
allows "화살표가 든 커밋 메시지" "$(bash_json 'git commit -m "이름 변경 Main.tsx -> App.tsx"')"

# jq가 없으면 조용히 넘어가지 않고 알린다(종료 코드 1은 막지 않는 오류).
out=$(PATH=/nonexistent "$BASH" "$GUARD" </dev/null 2>&1)
status=$?
case "$status:$out" in
  1:*jq*) ok ;;
  *) fail "jq가 없을 때 안내 (종료 코드 $status) $out" ;;
esac

# 지금 저장소의 구현 파일은 모두 고칠 수 있어야 한다.
while IFS= read -r file; do
  allows "저장소 파일 $file" "$(edit_json "$REPO/$file" "")"
done < <(git -C "$REPO" ls-files backend/src/main frontend/src)

echo "통과 $PASSED, 실패 $FAILED"
[ "$FAILED" -eq 0 ]
