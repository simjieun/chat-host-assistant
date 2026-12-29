// 가짜 Open WebUI. AI 대신 늘 같은 답을 준다. scripts/e2e.sh가 켠다.
import { createServer } from 'node:http'

// 답의 모양은 backend의 AiAnswer와 같아야 한다.
const ANSWER = {
  summary: '회비 계좌와 모임 장소를 묻는 대화입니다.',
  topics: ['회비', '모임 장소'],
  actions: [
    { title: '회비 계좌 공지하기', priority: '높음', messageNumber: 1 },
    { title: '근거 없는 일', priority: '낮음', messageNumber: 99 },
  ],
}

const server = createServer(async (request, response) => {
  let body = ''
  for await (const chunk of request) {
    body += chunk
  }
  const isChat = request.method === 'POST' && request.url === '/ollama/api/chat'
  // Spring이 본문을 제대로 보냈는지도 본다.
  if (!isChat || !body.includes('[1] 민수: 회비 어디로 보내요?')) {
    response.writeHead(400).end()
    return
  }
  // "분석 중" 화면을 볼 수 있게 조금 늦게 답한다.
  setTimeout(() => {
    response.writeHead(200, { 'Content-Type': 'application/json' })
    response.end(JSON.stringify({ message: { role: 'assistant', content: JSON.stringify(ANSWER) } }))
  }, 1000)
})

server.listen(Number(process.argv[2]), '127.0.0.1')
