#!/bin/bash
# VPS와 API 키 없이 가짜 AI, Spring, 화면을 켜고 Chrome으로 전체 흐름을 확인한다.
# 개발할 때 켜 둔 서버(3001, 8080, 5173)와 겹치지 않는 포트를 쓴다.

cd "$(dirname "$0")/.." || exit 1
AI_PORT=3901
SPRING_PORT=8082
SCREEN_PORT=5174
OUT=$(mktemp -d)

for port in $AI_PORT $SPRING_PORT $SCREEN_PORT; do
  if lsof -nP -iTCP:$port -sTCP:LISTEN >/dev/null; then
    echo "$port 포트를 이미 쓰고 있어 시작하지 않습니다. 확인: lsof -nP -iTCP:$port"
    exit 1
  fi
done

# 이 스크립트가 켠 것만 끈다.
PIDS=()
trap 'kill "${PIDS[@]}" 2>/dev/null; wait 2>/dev/null' EXIT

(cd backend && ./gradlew -q bootJar) || exit 1

node frontend/e2e/fake-ai.mjs $AI_PORT > "$OUT/ai.log" 2>&1 &
PIDS+=($!)
OPEN_WEBUI_API_KEY=dummy java -jar backend/build/libs/backend-0.0.1-SNAPSHOT.jar \
  --server.port=$SPRING_PORT --ollama.base-url=http://127.0.0.1:$AI_PORT/ollama > "$OUT/spring.log" 2>&1 &
PIDS+=($!)

for _ in $(seq 60); do
  curl -fs -o /dev/null http://127.0.0.1:$SPRING_PORT/api/hello && break
  sleep 0.5
done

(cd frontend && node e2e/run.mjs $SCREEN_PORT http://127.0.0.1:$SPRING_PORT "$OUT")
status=$?
if [ $status -ne 0 ]; then
  echo "--- Spring 로그"
  tail -20 "$OUT/spring.log"
fi
echo "화면 사진과 로그: $OUT"
exit $status
