import { writeFileSync } from 'node:fs'
import { basename } from 'node:path'
import type { FullResult, Reporter, TestCase, TestResult } from '@playwright/test/reporter'

function escapeXml(value: string) {
  return value.replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
}

// 失敗時のメッセージ・DOM・添付ファイルには入力値が含まれるため、出力項目を限定する。
export default class DashboardReporter implements Reporter {
  private cases: string[] = []
  private failures = 0

  printsToStdio() {
    return true
  }

  onTestEnd(test: TestCase, result: TestResult) {
    const project = test.parent.project()!.name
    const location = result.error?.location ?? test.location
    const source = `${basename(location.file)}:${location.line}`
    const diagnostic = `${result.status} ${source}`
    console.log(`[E2E] ${project} ${test.title} ${diagnostic}`)
    const failed = result.status !== 'passed'
    if (failed) this.failures++
    const failure = failed ? `<failure message="${escapeXml(diagnostic)}"/>` : ''
    this.cases.push(`<testcase classname="${project}" name="${escapeXml(test.title)}" time="${result.duration / 1000}">${failure}</testcase>`)
  }

  async onEnd(result: FullResult) {
    const count = this.cases.length
    const xml = `<testsuite name="dashboard" tests="${count}" failures="${this.failures}" time="${result.duration / 1000}">
${this.cases.join('\n')}
</testsuite>\n`
    writeFileSync('target/playwright.xml', xml)
    if (this.failures || !count) return { status: 'failed' as const }
  }
}
