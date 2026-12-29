#!/bin/bash
# 앱에 필요한 세 가지가 켜져 있는지 확인하고, 꺼진 것은 켜는 방법을 알려준다.

TUNNEL_URL=${TUNNEL_URL:-http://localhost:3001}
SPRING_URL=${SPRING_URL:-http://127.0.0.1:8080}
SCREEN_URL=${SCREEN_URL:-http://localhost:5173}

failed=0

# 사용: check "이름" "주소" "응답에 있어야 할 글자" "켜는 방법"
check() {
  if curl -fs -m 5 "$2" 2>/dev/null | grep -q "$3"; then
    echo "켜짐  $1"
  else
    failed=1
    echo "꺼짐  $1 ($2)"
    printf '%s\n' "$4" | sed 's/^/        /'
  fi
}

check "SSH 터널과 Open WebUI" "$TUNNEL_URL/health" '"status":true' \
  'Mac의 새 터미널에서 실행하고 켜 둔다. 아무 글자도 안 나오면 정상이다.
ssh -o ServerAliveInterval=30 -N -L 3001:localhost:3000 사용자@VPS주소'

check "Spring" "$SPRING_URL/api/hello" '방장님' \
  '첫 줄을 실행한 뒤 API 키를 붙여 넣고 Enter를 누른다. 키는 화면에 보이지 않는다.
read -rs OPEN_WEBUI_API_KEY && export OPEN_WEBUI_API_KEY
cd backend && ./gradlew bootRun'

check "화면" "$SCREEN_URL" '채팅방 방장 도우미' \
  'cd frontend && npm run dev'

echo "API 키가 맞는지는 확인하지 않는다. 틀리면 분석할 때 화면에 안내가 나온다."
exit $failed
