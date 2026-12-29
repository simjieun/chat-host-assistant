#!/bin/bash
# 커밋 전 검사를 한 번에 돌린다. 통과한 항목은 한 줄, 실패한 항목은 로그 끝부분만 보여준다.

cd "$(dirname "$0")/.." || exit 1
LOGS=$(mktemp -d)
trap 'rm -rf "$LOGS"' EXIT

backend_test() {
  cd backend && ./gradlew test --console=plain || return 1
  # 테스트마다 <testcase>가 하나씩 있다.
  echo "$(cat build/test-results/test/*.xml | grep -c '<testcase')개"
}
frontend_test() {
  cd frontend && NO_COLOR=1 npm test || return 1
}
frontend_build() { cd frontend && npm run build; }
frontend_lint() { cd frontend && npm run lint -- --deny-warnings; }
hook_test() {
  bash .claude/hooks/tdd-guard.test.sh && bash .githooks/pre-push.test.sh
}

# 로그에서 통과한 테스트 개수를 뽑는다. 없으면 빈칸이다.
count() {
  case "$1" in
    backend_test) tail -1 "$LOGS/$1" ;;
    frontend_test) sed -nE 's/^ *Tests .*[^0-9]([0-9]+) passed.*/\1개/p' "$LOGS/$1" ;;
    hook_test) awk '/^통과 /{n += $2} END {print n "개"}' "$LOGS/$1" ;;
  esac
}

NAMES=(backend_test frontend_test frontend_build frontend_lint hook_test)
LABELS=("백엔드 테스트" "프론트 테스트" "프론트 빌드" "프론트 린트" "훅 테스트")
PIDS=()
for name in "${NAMES[@]}"; do
  ("$name") > "$LOGS/$name" 2>&1 &
  PIDS+=($!)
done

failed=0
for i in "${!NAMES[@]}"; do
  if wait "${PIDS[$i]}"; then
    echo "통과  ${LABELS[$i]} $(count "${NAMES[$i]}")"
  else
    failed=1
    echo "실패  ${LABELS[$i]}"
    tail -40 "$LOGS/${NAMES[$i]}" | sed 's/^/    /'
  fi
done
exit $failed
