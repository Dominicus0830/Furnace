// 두 실행 기록을 단계별로 견준다. 실행마다 달라지는 값(시각·UUID·걸린 시간)은 지우고 비교한다.
'use strict'

function normalize (line) {
  return String(line)
    .replace(/^\[\d\d:\d\d:\d\d[^\]]*\](:)?\s*/, '')
    .replace(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/gi, '<uuid>')
    .replace(/\b\d{1,2}:\d\d(:\d\d)?\b/g, '<time>')
    .replace(/\b\d{4}-\d\d-\d\d\b/g, '<date>')
    .replace(/\b\d+(\.\d+)? ?(ms|µs)\b/g, '<dur>')
    .replace(/@[0-9a-f]{6,8}\b/g, '@<hash>')
}

// a 에만 있는 줄과 b 에만 있는 줄(개수까지 센다)
function multisetDiff (a, b) {
  const rest = b.map(normalize)
  const onlyA = []
  for (const line of a.map(normalize)) {
    const at = rest.indexOf(line)
    if (at >= 0) rest.splice(at, 1)
    else onlyA.push(line)
  }
  return [onlyA, rest]
}

function diffRuns (name, paper, furnace) {
  const out = [`# ${name}  (- Paper 에만, + Furnace 에만)`]
  let count = 0
  const section = (title, a, b) => {
    const [onlyA, onlyB] = multisetDiff(a, b)
    if (!onlyA.length && !onlyB.length) return []
    count++
    const cut = list => list.length > 25 ? [...list.slice(0, 25), `… ${list.length - 25}줄 더`] : list
    return [`  [${title}]`, ...cut(onlyA).map(l => '  - ' + l), ...cut(onlyB).map(l => '  + ' + l)]
  }
  const length = Math.max(paper.steps.length, furnace.steps.length)
  const seen = {}
  for (let i = 0; i < length; i++) {
    const p = paper.steps[i]
    const f = furnace.steps[i]
    if (!p || !f) { out.push(`\n## ${(p || f).label}: ${p ? 'Furnace' : 'Paper'} 에는 이 단계가 없음`); count++; continue }
    const lines = []
    for (const kind of ['chat', 'actionbar', 'title', 'error']) lines.push(...section(kind, p[kind], f[kind]))
    lines.push(...section('payload', p.payload, f.payload))
    lines.push(...section('sound', [...new Set(p.sound)], [...new Set(f.sound)]))
    const blocks = s => Object.entries(s.block).map(([k, v]) => `${k} ${v}`)
    // 기동·접속 단계의 블록 갱신은 청크 전송 차이라 보지 않는다
    if (i > 2) lines.push(...section('block', blocks(p), blocks(f)))
    if (i <= 2) {
      const bad = s => s.log.filter(l => /ERROR|SEVERE|Exception/.test(l))
      lines.push(...section('log(오류)', bad(p), bad(f)))
    } else lines.push(...section('log', p.log, f.log))
    if (p.state && f.state) {
      for (const key of Object.keys(p.state)) {
        // 앞 단계와 같은 상태 차이는 한 번만 보고한다
        const value = s => [].concat(s.state[key] || [])
        const [a, b] = multisetDiff(value(p), value(f))
        const signature = JSON.stringify([a.sort(), b.sort()])
        if (seen[key] === signature) continue
        seen[key] = signature
        lines.push(...section(key, value(p), value(f)))
      }
    } else if (p.state || f.state) lines.push(`  [state] ${p.state ? 'Furnace' : 'Paper'} 상태 없음`)
    if (lines.length) out.push(`\n## ${p.label}`, ...lines)
  }
  const files = run => Object.keys(run.files)
  const fileLines = section('files', files(paper), files(furnace))
  for (const file of files(paper)) {
    const a = paper.files[file]
    const b = furnace.files[file]
    if (a != null && b != null) fileLines.push(...section('파일 ' + file, a.split('\n').filter(l => !/^\s*#/.test(l)), b.split('\n').filter(l => !/^\s*#/.test(l))))
  }
  if (fileLines.length) out.push('\n## 저장된 파일', ...fileLines)
  return { text: out.join('\n') + '\n', count }
}

module.exports = { diffRuns, normalize, multisetDiff }
