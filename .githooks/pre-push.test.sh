#!/bin/bash
# pre-push 테스트. 실행: bash .githooks/pre-push.test.sh
# 임시 저장소에서 실제로 git push를 해 본다.

HOOKS=$(cd "$(dirname "$0")" && pwd)
ROOT=$(mktemp -d)
trap 'rm -rf "$ROOT"' EXIT

PASSED=0
FAILED=0
ok() { PASSED=$((PASSED + 1)); }
fail() { FAILED=$((FAILED + 1)); echo "실패: $1"; }

# 기본 브랜치는 지울 수 없으므로, main 삭제도 시험하려고 다른 이름을 쓴다.
git init -q --bare -b unused "$ROOT/remote.git"
git init -q "$ROOT/work"
cd "$ROOT/work" || exit 1
git config user.name tester
git config user.email tester@localhost
git config commit.gpgsign false
git config core.hooksPath "$HOOKS"
git remote add origin "$ROOT/remote.git"

# 사용: commit "파일 내용" ["커밋 메시지"]
commit() {
  printf '%s\n' "$1" > note.txt
  git add note.txt
  git commit -q -m "${2:-메모 수정}"
}

push() { git push -q origin HEAD:refs/heads/main 2>&1; }

# 막힌 커밋은 다음 검사에 남지 않게 지운다.
undo() { git reset -q --hard origin/main; }

# 사용: allows "설명"
allows() {
  local out
  if out=$(push); then ok; else fail "$1 (통과해야 함) $out"; fi
}

# 사용: denies "설명" "출력에 들어갈 문구"
denies() {
  local out
  if out=$(push); then fail "$1 (막아야 함)"; return; fi
  case "$out" in
    *"$2"*) ok ;;
    *) fail "$1 ('$2'을 보여줘야 함) $out" ;;
  esac
  undo
}

# 이 파일도 push되므로 걸리는 값은 나눠서 쓴다.
IP="203.0.113"".7"
EMAIL="minsu@""example.com"
KEY="sk-""abcdefghij0123456789"
HOME_PATH="/Users""/minsu/app"

commit "처음"
allows "새 브랜치의 깨끗한 커밋"

commit "서버는 $IP 입니다"
denies "IP" "note.txt: 서버는 $IP"
commit "문의 $EMAIL"
denies "이메일" "$EMAIL"
commit "key=$KEY"
denies "API 키" "$KEY"
commit "경로 $HOME_PATH"
denies "사용자 폴더 경로" "$HOME_PATH"
commit "127.0.0.1 대신 $IP"
denies "허용된 IP와 같은 줄의 다른 IP" "$IP"
commit "메모" "$IP 서버로 변경"
denies "커밋 메시지" "$IP"

commit "서버 $IP"
commit "서버 주소 지움"
denies "중간 커밋에만 있던 값" "$IP"

commit "127.0.0.1:8080, 0.0.0.0, task-1234567890abcdefghij, 버전 1.14.1, 사용자@VPS주소"
allows "개인정보가 아닌 값"
commit "서명" "메모 추가

Co-Authored-By: Claude <noreply@""anthropic.com>"
allows "커밋 서명의 noreply 주소"

commit "별명은 푸른고래"
allows "비공개 단어 파일이 없으면 일반 패턴만 검사"
printf '\n푸른고래\n\n' > .private-words
commit "푸른고래 님 안녕하세요"
denies "비공개 단어" "푸른고래"
commit "다른 이야기"
allows "비공개 단어 파일의 빈 줄은 무시"

if git push -q origin :refs/heads/main 2>/dev/null; then ok; else fail "브랜치 삭제는 통과해야 함"; fi

echo "통과 $PASSED, 실패 $FAILED"
[ "$FAILED" -eq 0 ]
