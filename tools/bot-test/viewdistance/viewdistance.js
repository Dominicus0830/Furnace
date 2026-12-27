// 월드별·플레이어별 시야 거리를 Paper 와 Furnace 실서버에서 견준다: 봇이 실제로 받아 들고 있는 청크, 불러온 범위, 엔티티·블록 틱 범위.
// node viewdistance.js --paper <paper.jar> --furnace <furnace.jar> --probe <probe.jar> --out <폴더> [--port 25731] [--only 10,11] [--libraries <Furnace plugins/.libraries 폴더>]
'use strict'
const fs = require('fs')
const path = require('path')
const { spawn } = require('child_process')
const mc = require(require.resolve('minecraft-protocol', { paths: [process.env.BOT_MODULES || path.join(__dirname, '..')] }))

const opts = { port: 25731 }
for (let i = 2; i < process.argv.length; i += 2) opts[process.argv[i].slice(2)] = process.argv[i + 1]
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const VERSION = /^mc\.version=(.+)$/m.exec(fs.readFileSync(path.join(__dirname, '../../../gradle/minecraft.properties'), 'utf8'))[1].trim()

// 단계: 콘솔 명령(vd …)·클라이언트 렌더 거리 → 가만해질 때까지 기다린 뒤 잰다
const FAR = 1000
const STEPS = [
  { name: '서버 값(시야 8, 시뮬 6)', run: [`vd tp Bot world ${FAR} 0`] },
  { name: '플레이어 시야 12', run: ['vd pv Bot 12'] },
  { name: '플레이어 시야 4', settle: true, run: ['vd pv Bot 4'] },
  { name: '플레이어 시야 4, 시뮬 3', settle: true, run: ['vd pt Bot 3'] },
  { name: '플레이어 시뮬 11', run: ['vd pv Bot -1', 'vd pt Bot 11'] },
  { name: '플레이어 보내기 5', settle: true, run: ['vd pt Bot 6', 'vd ps Bot 5'] },
  { name: '모두 풀기', run: ['vd ps Bot -1'] },
  { name: '월드 시야 5', settle: true, run: ['vd wv world 5'] },
  { name: '월드 시야 5, 시뮬 3(플레이어 시뮬 6)', run: ['vd wt world 3'] },
  { name: '월드 시야 10, 시뮬 4', run: ['vd wv world 10', 'vd wt world 4', 'vd pt Bot 4'] },
  { name: '네더로(설정 파일 시야 5, 시뮬 4)', settle: true, run: [`vd tp Bot world_nether ${FAR} 0`] },
  { name: '네더에서 플레이어 시야 9', settle: true, run: ['vd pv Bot 9'] },
  { name: '오버월드로 돌아옴(플레이어 시야 9)', settle: true, run: [`vd tp Bot world ${FAR} 0`] },
  { name: '클라이언트 렌더 거리 4', run: ['vd pv Bot -1'], client: 4 },
  { name: '클라이언트 32, 월드 보내기 5', run: ['vd ws world 5'], client: 32 }
]

class Side {
  constructor (name, jar, port) { Object.assign(this, { name, jar, port, lines: [], results: [] }) }

  async start () {
    this.dir = path.join(path.resolve(opts.out), this.name)
    fs.mkdirSync(path.join(this.dir, 'plugins'), { recursive: true })
    fs.writeFileSync(path.join(this.dir, 'eula.txt'), 'eula=true\n')
    fs.writeFileSync(path.join(this.dir, 'server.properties'), [`server-port=${this.port}`, 'online-mode=false', 'enforce-secure-profile=false',
      'level-type=minecraft\\:flat', 'level-seed=12345', 'difficulty=peaceful', 'view-distance=8', 'simulation-distance=6', 'allow-flight=true', 'gamemode=creative'].join('\n') + '\n')
    // 같은 월드별 값: Paper 는 spigot.yml, Furnace 는 furnace.properties
    if (this.name === 'paper') fs.writeFileSync(path.join(this.dir, 'spigot.yml'), 'world-settings:\n  world_nether:\n    view-distance: 5\n    simulation-distance: 4\n')
    else fs.writeFileSync(path.join(this.dir, 'furnace.properties'), 'view-distance.world_nether=5\nsimulation-distance.world_nether=4\n')
    // 라이브러리를 실행마다 새로 받지 않게(Maven Central 이 429 를 주면 플러그인 어댑터가 깨진다)
    if (opts.libraries && this.name === 'furnace') fs.symlinkSync(path.resolve(opts.libraries), path.join(this.dir, 'plugins', '.libraries'))
    fs.copyFileSync(opts.probe, path.join(this.dir, 'plugins', 'probe.jar'))
    this.proc = spawn('java', ['-Xmx3G', '-Dterminal.ansi=false', '-Dterminal.jline=false', '-jar', path.resolve(this.jar), '--nogui'], { cwd: this.dir })
    this.gone = new Promise(resolve => this.proc.on('exit', resolve))
    let buffer = ''
    const log = fs.createWriteStream(path.join(this.dir, 'console.log'))
    const feed = d => {
      log.write(d)
      buffer += d
      let at
      while ((at = buffer.indexOf('\n')) >= 0) { this.lines.push(buffer.slice(0, at)); buffer = buffer.slice(at + 1) }
    }
    this.proc.stdout.on('data', feed)
    this.proc.stderr.on('data', feed)
    await this.line(/Done \(/, 240000)
  }

  async line (re, ms, from = 0) {
    for (const end = Date.now() + ms; Date.now() < end; await sleep(100)) {
      const hit = this.lines.slice(from).find(l => re.test(l))
      if (hit) return hit
      if (this.proc.exitCode !== null) throw new Error(this.name + ': 서버가 꺼졌다')
    }
    throw new Error(`${this.name}: ${re} 를 못 봤다`)
  }

  join () {
    const c = this.client = mc.createClient({ host: '127.0.0.1', port: this.port, username: 'Bot', version: VERSION, auth: 'offline' })
    this.held = new Set()
    this.touched = Date.now()
    c.on('error', e => console.error(this.name, e.message))
    c.on('kick_disconnect', p => console.error(this.name, 'kick', p.reason))
    c.on('login', p => { this.radius = p.viewDistance; this.sim = p.simulationDistance; this.loginRadius = [p.viewDistance, p.simulationDistance]; this.render(32) })
    c.on('update_view_distance', p => { this.radius = p.viewDistance })
    c.on('simulation_distance', p => { this.sim = p.distance })
    c.on('respawn', () => this.held.clear())
    c.on('update_view_position', p => { this.center = [p.chunkX, p.chunkZ] })
    c.on('map_chunk', p => { this.held.add(p.x + ',' + p.z); this.touched = Date.now() })
    c.on('unload_chunk', p => { this.held.delete(p.chunkX + ',' + p.chunkZ); this.touched = Date.now() })
    c.on('position', p => {
      c.write('teleport_confirm', { teleportId: p.teleportId })
      c.write('position_look', { x: p.x, y: p.y, z: p.z, yaw: 0, pitch: 0, onGround: false })
    })
    return new Promise(resolve => c.once('position', resolve))
  }

  render (n) {
    this.client.write('settings', { locale: 'en_us', viewDistance: n, chatFlags: 0, chatColors: true, skinParts: 127, mainHand: 1, enableTextFiltering: false, enableServerListing: true })
  }

  /** 받은 청크 모양: 개수, 가운데에서 +x 끝, 가운데 기준 목록(순서 없는 비교용). */
  shape () {
    const [cx, cz] = this.center
    const rel = [...this.held].map(k => k.split(',').map(Number)).map(([x, z]) => [x - cx, z - cz])
    return { count: rel.length, reach: Math.max(...rel.filter(r => r[1] === 0).map(r => r[0])), set: rel.map(String).sort().join(' ') }
  }

  async run () {
    await this.start()
    await this.join()
    for (const step of STEPS) {
      const only = opts.only && opts.only.split(',').map(Number)
      if (only && !only.includes(STEPS.indexOf(step))) { this.results.push(null); continue }
      if (step.client) this.render(step.client)
      for (const cmd of step.run) { this.proc.stdin.write(cmd + '\n'); await sleep(200) }
      await sleep(2500)
      while (Date.now() - this.touched < 2500) await sleep(200)
      if (step.settle) await sleep(12000)   // 안 쓰는 청크를 내리거나(Paper 10초, Furnace 5초 유예) 네더를 새로 만들기까지
      const from = this.lines.length
      this.proc.stdin.write(`vd measure Bot ${this.results.length}\n`)
      const m = JSON.parse((await this.line(/VD \{/, 30000, from)).replace(/^.*VD (?=\{)/, ''))
      this.results.push({ step: step.name, radius: this.radius, sim: this.sim, ...this.shape(), ...m })
      console.log(this.name, step.name)
    }
    this.client.end()
    this.proc.stdin.write('stop\n')
    await this.gone
  }
}

async function main () {
  const sides = [new Side('paper', opts.paper, Number(opts.port)), new Side('furnace', opts.furnace, Number(opts.port) + 1)]
  await Promise.all(sides.map(s => s.run()))
  const show = r => `받음 ${r.count}개(+x ${r.reach}) 반경 ${r.radius}/${r.sim} | 불러옴 +x ${r.loaded}, ${r.chunks}개 | 엔티티 틱 ${r.entity} 블록 틱 ${r.block} | P ${r.P} W ${r.W} S ${r.S}`
  let out = ''
  STEPS.forEach((s, i) => {
    const [a, b] = sides.map(x => x.results[i])
    if (!a) return
    out += `\n[${i}] ${s.name}  ${a.set === b.set ? '받은 청크 같음' : '받은 청크 다름'}\n  Paper   ${show(a)}\n  Furnace ${show(b)}\n`
  })
  fs.writeFileSync(path.join(opts.out, 'result.txt'), out)
  console.log(out)
}

main().then(() => process.exit(0), e => { console.error(e); process.exit(1) })
