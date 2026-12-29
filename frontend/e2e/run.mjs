// 화면을 켜고 Chrome으로 업로드부터 결과까지 확인한다. scripts/e2e.sh가 켠다.
// 사용: node e2e/run.mjs 화면포트 Spring주소 결과폴더
import assert from 'node:assert/strict'
import { chromium } from 'playwright-core'
import { createServer } from 'vite'

const [, , port, springUrl, outputDir] = process.argv

const CSV = `날짜,이름,메시지
2026-12-28 14:02:00,민수,회비 어디로 보내요?
2026-12-28 14:05:00,지우,"모임 장소도 알려주세요.
저는 처음이에요."
`

function csvFile(text) {
  return { name: 'chat.csv', mimeType: 'text/csv', buffer: Buffer.from(text) }
}

const vite = await createServer({
  cacheDir: `${outputDir}/vite`, // 켜 둔 개발 서버의 캐시와 섞이지 않게 한다.
  logLevel: 'error',
  server: { port: Number(port), strictPort: true, proxy: { '/api': springUrl } },
})
let browser
try {
  await vite.listen()
  browser = await chromium.launch({ channel: 'chrome' })
  const page = await browser.newPage({ viewport: { width: 900, height: 900 } })
  page.setDefaultTimeout(10_000)
  const problems = []
  page.on('console', (message) => {
    const { url } = message.location()
    // 아이콘은 만들지 않았으므로 Chrome이 자동으로 찾다가 내는 404는 뺀다.
    if (['error', 'warning'].includes(message.type()) && !url.endsWith('/favicon.ico')) {
      problems.push(`${message.text()} ${url}`)
    }
  })
  page.on('pageerror', (error) => problems.push(String(error)))

  await page.goto(`http://localhost:${port}`)
  const fileInput = page.getByLabel('CSV 파일 선택')
  const submit = page.getByRole('button', { name: '분석하기' })
  const resultTitle = page.getByRole('heading', { name: '방장 액션 아이템' })

  // 정상 파일
  await fileInput.setInputFiles(csvFile(CSV))
  await submit.click()
  await page.getByText('분석 중입니다.').waitFor()
  await resultTitle.waitFor()
  const text = await page.locator('main').innerText()
  for (const expected of [
    '전체 2개 중 최근 2개 분석',
    '회비 계좌와 모임 장소를 묻는 대화입니다.',
    '회비 계좌 공지하기',
    '근거: 민수 "회비 어디로 보내요?"',
    '근거 메시지를 찾지 못했습니다.',
  ]) {
    assert.ok(text.includes(expected), `화면에 "${expected}"가 없습니다.\n${text}`)
  }
  console.log('통과  업로드와 분석 결과')

  // 좁은 화면
  await page.screenshot({ path: `${outputDir}/desktop.png`, fullPage: true })
  await page.setViewportSize({ width: 360, height: 740 })
  await page.screenshot({ path: `${outputDir}/mobile.png`, fullPage: true })
  const isOverflowing = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)
  assert.ok(!isOverflowing, '360px 너비에서 가로로 넘칩니다.')
  console.log('통과  360px 화면')
  assert.deepEqual(problems, [], '브라우저 콘솔에 오류가 있습니다.')

  // 잘못된 파일. 400 응답은 콘솔에도 오류로 남으므로 콘솔은 이 앞에서 확인했다.
  await fileInput.setInputFiles(csvFile('a,b,c\n1,2,3\n'))
  await submit.click()
  const alert = await page.getByRole('alert').innerText()
  assert.match(alert, /날짜,이름,메시지|Date,User,Message/)
  assert.equal(await resultTitle.count(), 0, '이전 결과가 남아 있습니다.')
  console.log('통과  잘못된 파일 안내')
} finally {
  await browser?.close()
  await vite.close()
}
