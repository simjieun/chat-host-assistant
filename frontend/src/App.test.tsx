import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from './App.tsx'

const LOADING_MESSAGE = '분석 중입니다. 몇 분 걸릴 수 있어요.'
const CONNECTION_MESSAGE = '서버에 연결하지 못했습니다. Spring이 켜져 있는지 확인해 주세요.'

const RESULT = {
  totalMessages: 3,
  analyzedMessages: 2,
  from: '2026-12-28 14:02:00',
  to: '2026-12-28 15:10:00',
  summary: '회비와 모임 장소를 이야기했습니다.',
  topics: ['회비', '모임 장소'],
  actionItems: [
    {
      title: '회비 계좌 공지하기',
      priority: '높음',
      evidence: { date: '2026-12-28 14:02:00', sender: '민수', text: '회비 어디로 보내요?' },
    },
  ],
}

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  fetchMock.mockReset()
})

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

function fileInput() {
  return screen.getByLabelText<HTMLInputElement>('CSV 파일 선택')
}

function analyzeButton() {
  return screen.getByRole<HTMLButtonElement>('button', { name: '분석하기' })
}

function csvFile(name = 'chat.csv') {
  return new File(['Date,User,Message'], name, { type: 'text/csv' })
}

async function renderAndAnalyze() {
  const user = userEvent.setup()
  render(<App />)
  await user.upload(fileInput(), csvFile())
  await user.click(analyzeButton())
  return user
}

test('파일을 고르기 전에는 분석하기 버튼을 누를 수 없다', async () => {
  const user = userEvent.setup()
  render(<App />)
  expect(analyzeButton().disabled).toBe(true)

  await user.upload(fileInput(), csvFile())

  expect(analyzeButton().disabled).toBe(false)
})

test(`분석하는 동안 버튼이 잠기고 "${LOADING_MESSAGE}"가 보인다`, async () => {
  let respond!: (response: Response) => void
  fetchMock.mockReturnValue(new Promise<Response>((resolve) => (respond = resolve)))

  await renderAndAnalyze()

  expect(analyzeButton().disabled).toBe(true)
  expect(fileInput().disabled).toBe(true)
  expect(screen.getByRole('status').textContent).toBe(LOADING_MESSAGE)

  respond(jsonResponse(RESULT))

  await screen.findByText(RESULT.summary)
  expect(analyzeButton().disabled).toBe(false)
  expect(fileInput().disabled).toBe(false)
  expect(screen.getByRole('status').textContent).toBe('')
})

test('요약, 주제, 할 일, 우선순위, 근거 메시지가 보인다', async () => {
  fetchMock.mockResolvedValue(jsonResponse(RESULT))

  await renderAndAnalyze()

  expect(await screen.findByText(RESULT.summary)).toBeTruthy()
  expect(screen.getByText('회비')).toBeTruthy()
  expect(screen.getByText('모임 장소')).toBeTruthy()
  expect(screen.getByRole('checkbox', { name: '(높음) 회비 계좌 공지하기' })).toBeTruthy()
  expect(screen.getByText('근거: 민수 "회비 어디로 보내요?" 2026-12-28 14:02:00')).toBeTruthy()

  const [url, init] = fetchMock.mock.calls[0]
  expect(url).toBe('/api/analysis')
  expect(init?.method).toBe('POST')
  expect(((init!.body as FormData).get('file') as File).name).toBe('chat.csv')
})

test('"전체 3개 중 최근 2개 분석 (시작 날짜 ~ 끝 날짜)"가 보인다', async () => {
  fetchMock.mockResolvedValue(jsonResponse(RESULT))

  await renderAndAnalyze()

  expect(
    await screen.findByText('전체 3개 중 최근 2개 분석 (2026-12-28 14:02:00 ~ 2026-12-28 15:10:00)'),
  ).toBeTruthy()
})

test('할 일을 체크할 수 있다', async () => {
  fetchMock.mockResolvedValue(jsonResponse(RESULT))
  const user = await renderAndAnalyze()
  const checkbox = await screen.findByRole<HTMLInputElement>('checkbox')
  expect(checkbox.checked).toBe(false)

  await user.click(screen.getByText('회비 계좌 공지하기', { exact: false }))

  expect(checkbox.checked).toBe(true)
})

test('새로 분석하면 이전 결과와 체크 표시를 지운다', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(RESULT))
  const user = await renderAndAnalyze()
  await user.click(await screen.findByRole('checkbox'))

  await user.upload(fileInput(), csvFile('next.csv'))
  expect(screen.getByText(RESULT.summary)).toBeTruthy()

  let respond!: (response: Response) => void
  fetchMock.mockReturnValue(new Promise<Response>((resolve) => (respond = resolve)))
  await user.click(analyzeButton())
  expect(screen.queryByText(RESULT.summary)).toBeNull()

  respond(jsonResponse(RESULT))
  expect((await screen.findByRole<HTMLInputElement>('checkbox')).checked).toBe(false)
})

test('할 일이 없으면 "챙길 일이 없습니다."가 보인다', async () => {
  fetchMock.mockResolvedValue(jsonResponse({ ...RESULT, actionItems: [] }))

  await renderAndAnalyze()

  expect(await screen.findByText('챙길 일이 없습니다.')).toBeTruthy()
  expect(screen.queryByRole('checkbox')).toBeNull()
})

test('근거가 없으면 "근거 메시지를 찾지 못했습니다."가 보인다', async () => {
  const actionItems = [{ title: '장소 정하기', priority: '보통', evidence: null }]
  fetchMock.mockResolvedValue(jsonResponse({ ...RESULT, actionItems }))

  await renderAndAnalyze()

  expect(await screen.findByText('근거 메시지를 찾지 못했습니다.')).toBeTruthy()
})

test('우선순위가 낯선 값이거나 없어도 할 일이 보인다', async () => {
  const actionItems = [
    { title: '장소 정하기', priority: '긴급', evidence: null },
    { title: '시간 정하기', priority: null, evidence: null },
  ]
  fetchMock.mockResolvedValue(jsonResponse({ ...RESULT, actionItems }))

  await renderAndAnalyze()

  expect(await screen.findByRole('checkbox', { name: '(긴급) 장소 정하기' })).toBeTruthy()
  expect(screen.getByRole('checkbox', { name: '시간 정하기' })).toBeTruthy()
})

test('근거의 줄바꿈은 남기고 HTML은 글자 그대로 보여준다', async () => {
  const evidence = { date: '2026-12-28', sender: '지우', text: '첫 줄\n<b>둘째 줄</b>' }
  const actionItems = [{ title: '답하기', priority: '낮음', evidence }]
  fetchMock.mockResolvedValue(jsonResponse({ ...RESULT, actionItems }))

  await renderAndAnalyze()

  const quote = await screen.findByText(/첫 줄/)
  expect(quote.textContent).toBe('근거: 지우 "첫 줄\n<b>둘째 줄</b>" 2026-12-28')
  expect(quote.querySelector('b')).toBeNull()
})

test('실패하면 서버가 보낸 문구가 보이고 다시 분석할 수 있다', async () => {
  const message = 'AI 답변을 읽지 못했습니다. 다시 시도해 주세요.'
  fetchMock.mockResolvedValueOnce(jsonResponse({ message }, 502))
  fetchMock.mockResolvedValueOnce(jsonResponse(RESULT))

  const user = await renderAndAnalyze()

  expect((await screen.findByRole('alert')).textContent).toBe(message)
  await user.click(analyzeButton())
  expect(await screen.findByText(RESULT.summary)).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
})

test.each([
  ['본문이 빈 5xx', () => Promise.resolve(new Response(null, { status: 502 }))],
  ['message가 없는 500', () => Promise.resolve(jsonResponse({ status: 500 }, 500))],
  ['요청 자체가 실패', () => Promise.reject(new TypeError('Failed to fetch'))],
])('%s이면 서버에 연결하지 못했다는 문구가 보인다', async (_name, respond) => {
  fetchMock.mockImplementation(respond)

  await renderAndAnalyze()

  expect((await screen.findByRole('alert')).textContent).toBe(CONNECTION_MESSAGE)
})
