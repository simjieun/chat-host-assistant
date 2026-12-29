#!/bin/bash
# TDD 가드 — PreToolUse[Edit|Write] 훅
# 구현 코드를 쓰기 전에 짝이 되는 테스트 파일이 있는지 보고, 없으면 막는다.
# 규칙을 바꾸면 tdd-guard.test.sh도 고친다.

if ! command -v jq >/dev/null; then
  echo "TDD 가드: jq가 없어 검사하지 못했습니다. brew install jq로 설치해 주세요." >&2
  exit 1
fi

INPUT=$(cat)
FILE=$(printf '%s' "$INPUT" | jq -r '.tool_input.file_path // empty')

# 첫 번째 인자는 먼저 만들 테스트 파일이다.
deny() {
  jq -n --arg reason "TDD 가드: '${FILE##*/}'의 테스트가 없습니다. 구현 코드보다 테스트를 먼저 작성하세요. 만들 파일: $1" '{
    hookSpecificOutput: {
      hookEventName: "PreToolUse",
      permissionDecision: "deny",
      permissionDecisionReason: $reason
    }
  }'
  exit 0
}

# 인자로 받은 파일이 하나라도 있으면 통과시키고, 없으면 첫 번째 파일을 안내하며 막는다.
require_any() {
  local candidate
  for candidate in "$@"; do
    [ -f "$candidate" ] && exit 0
  done
  deny "$1"
}

# 메서드가 없는 record인지 본다. package, import, 주석을 빼고도 세미콜론이 있으면 로직이 있는 것이다.
is_plain_record() {
  local code
  code=$(printf '%s' "$INPUT" | jq -r '.tool_input | .content // .new_string // empty')
  # Edit은 바꿀 조각만 오므로 지금 파일 내용도 함께 본다.
  if [ "$(printf '%s' "$INPUT" | jq -r '.tool_input | has("content")')" = false ] && [ -f "$FILE" ]; then
    code="$code
$(cat "$FILE")"
  fi
  code=$(printf '%s\n' "$code" | sed -E -e 's://.*$::' -e '/^[[:space:]]*(package|import)[[:space:]]/d')
  printf '%s\n' "$code" | grep -qE "record[[:space:]]+$1[[:space:]]*[(<]" || return 1
  case "$code" in
    *';'*) return 1 ;;
  esac
}

check_backend() {
  local name test_dir
  name=$(basename "$FILE" .java)
  # 같은 패키지의 테스트 폴더
  test_dir="${FILE%%/backend/src/main/java/*}/backend/src/test/java/${FILE#*/backend/src/main/java/}"
  test_dir=$(dirname "$test_dir")

  case "$name" in
    *Application | *Exception) exit 0 ;;
    # 이름은 다르지만 이 테스트가 검증한다.
    ApiExceptionHandler) require_any "$test_dir/AnalysisControllerTest.java" ;;
    HttpClientConfig) require_any "$test_dir/OllamaHttpTest.java" ;;
  esac

  is_plain_record "$name" && exit 0
  require_any "$test_dir/${name}Test.java" "$test_dir/${name}Tests.java"
}

check_frontend() {
  local dir file ext name
  dir=$(dirname "$FILE")
  file=$(basename "$FILE")
  ext="${file##*.}"
  name="${file%.*}"

  case "$FILE" in
    *.test.ts | *.test.tsx | *.spec.ts | *.spec.tsx | */__tests__/*) exit 0 ;;
    *.d.ts | */frontend/src/main.tsx) exit 0 ;;
    # 화면 테스트가 fetch만 가짜로 바꿔 함께 검증한다.
    */frontend/src/api.ts) require_any "$dir/App.test.tsx" ;;
  esac

  require_any \
    "$dir/$name.test.$ext" "$dir/$name.test.ts" "$dir/$name.test.tsx" \
    "$dir/$name.spec.ts" "$dir/$name.spec.tsx" \
    "$dir/__tests__/$name.test.ts" "$dir/__tests__/$name.test.tsx" \
    "$dir/__tests__/$name.spec.ts" "$dir/__tests__/$name.spec.tsx"
}

case "$FILE" in
  */backend/src/main/java/*.java) check_backend ;;
  */frontend/src/*.ts | */frontend/src/*.tsx) check_frontend ;;
esac

exit 0
