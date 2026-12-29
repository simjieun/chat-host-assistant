import { useState, type SubmitEvent } from 'react'
import { analyzeChat, type ActionItem, type AnalysisResult } from './api.ts'
import './App.css'

const PRIORITY_CLASSES: Record<string, string> = {
  높음: 'priority-high',
  보통: 'priority-medium',
  낮음: 'priority-low',
}

function App() {
  const [file, setFile] = useState<File | null>(null)
  const [result, setResult] = useState<AnalysisResult | null>(null)
  const [errorMessage, setErrorMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  async function handleSubmit(event: SubmitEvent) {
    event.preventDefault()
    if (!file) {
      return
    }
    // 결과를 지우면 체크박스도 함께 사라져 체크 표시가 초기화된다.
    setResult(null)
    setErrorMessage('')
    setIsLoading(true)
    try {
      setResult(await analyzeChat(file))
    } catch (error) {
      setErrorMessage((error as Error).message)
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <main>
      <h1>채팅방 방장 도우미</h1>
      <form onSubmit={handleSubmit}>
        <label htmlFor="csv-file">CSV 파일 선택</label>
        <input
          id="csv-file"
          type="file"
          accept=".csv"
          disabled={isLoading}
          onChange={(event) => setFile(event.target.files?.[0] ?? null)}
        />
        <button type="submit" disabled={!file || isLoading}>
          분석하기
        </button>
      </form>
      <p role="status">{isLoading && '분석 중입니다. 몇 분 걸릴 수 있어요.'}</p>
      {errorMessage && <p role="alert">{errorMessage}</p>}
      {result && <ResultView result={result} />}
    </main>
  )
}

function ResultView({ result }: { result: AnalysisResult }) {
  const { totalMessages, analyzedMessages, from, to, summary, topics, actionItems } = result
  return (
    <>
      <p className="range">
        전체 {totalMessages}개 중 최근 {analyzedMessages}개 분석 ({from} ~ {to})
      </p>
      <h2>요약</h2>
      <p>{summary}</p>
      <h2>주요 주제</h2>
      <ul className="topics">
        {topics.map((topic, index) => (
          <li key={index}>{topic}</li>
        ))}
      </ul>
      <h2>방장 액션 아이템</h2>
      {actionItems.length === 0 ? (
        <p>챙길 일이 없습니다.</p>
      ) : (
        <ul className="actions">
          {actionItems.map((item, index) => (
            <ActionItemRow key={index} item={item} />
          ))}
        </ul>
      )}
    </>
  )
}

function ActionItemRow({ item }: { item: ActionItem }) {
  const { title, priority, evidence } = item
  return (
    <li>
      <label>
        <input type="checkbox" />
        <span>
          {priority && (
            <>
              <span className={PRIORITY_CLASSES[priority]}>({priority})</span>{' '}
            </>
          )}
          {title}
        </span>
      </label>
      <p className="evidence">
        {evidence
          ? `근거: ${evidence.sender} "${evidence.text}" ${evidence.date}`
          : '근거 메시지를 찾지 못했습니다.'}
      </p>
    </li>
  )
}

export default App
