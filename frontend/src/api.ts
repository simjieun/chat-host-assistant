// Spring의 POST /api/analysis가 돌려주는 모양

export type ChatMessage = {
  date: string
  sender: string
  text: string
}

export type ActionItem = {
  title: string
  // 보통 높음·보통·낮음이지만 AI 답이라 다른 값이나 null이 올 수 있다.
  priority: string | null
  evidence: ChatMessage | null
}

export type AnalysisResult = {
  totalMessages: number
  analyzedMessages: number
  from: string
  to: string
  summary: string
  topics: string[]
  actionItems: ActionItem[]
}

const CONNECTION_MESSAGE = '서버에 연결하지 못했습니다. Spring이 켜져 있는지 확인해 주세요.'

export async function analyzeChat(file: File): Promise<AnalysisResult> {
  const form = new FormData()
  form.append('file', file)

  let response: Response
  let body
  try {
    response = await fetch('/api/analysis', { method: 'POST', body: form })
    body = await response.json()
  } catch (cause) {
    // Spring이 꺼져 있으면 Vite 프록시가 본문 없는 5xx를 돌려줘 JSON 읽기가 실패한다.
    throw new Error(CONNECTION_MESSAGE, { cause })
  }

  if (!response.ok) {
    throw new Error(body?.message || CONNECTION_MESSAGE)
  }
  return body
}
