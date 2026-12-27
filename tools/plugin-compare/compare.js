// 같은 플러그인·같은 봇 각본을 Paper 와 Furnace 에서 돌려 관측 결과를 비교한다. 사용법은 README.md.
// node compare.js <각본.json...> --paper <paper.jar> --furnace <furnace.jar> --plugins <jar 폴더> --out <결과 폴더>
'use strict'
const fs = require('fs')
const os = require('os')
const path = require('path')
const { spawn } = require('child_process')
const mineflayer = require(require.resolve('mineflayer', { paths: [process.env.BOT_MODULES || __dirname] }))
const Vec3 = require(require.resolve('vec3', { paths: [process.env.BOT_MODULES || __dirname] }))
const { diffRuns } = require('./diff')

// 이 가지의 마인크래프트 판(봇 접속 기본값)
const MC = /^mc\.version=(.+)$/m.exec(fs.readFileSync(path.join(__dirname, '../../gradle/minecraft.properties'), 'utf8'))[1].trim()
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

function parseArgs (argv) {
  const opts = { scenarios: [], out: path.resolve('out'), cache: path.join(os.homedir(), '.cache', 'furnace-plugin-compare'), port: 25701, parallel: true }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    if (a === '--paper') opts.paper = path.resolve(argv[++i])
    else if (a === '--furnace') opts.furnace = path.resolve(argv[++i])
    else if (a === '--plugins') opts.plugins = path.resolve(argv[++i])
    else if (a === '--out') opts.out = path.resolve(argv[++i])
    else if (a === '--cache') opts.cache = path.resolve(argv[++i])
    else if (a === '--port') opts.port = Number(argv[++i])
    else if (a === '--serial') opts.parallel = false
    else opts.scenarios.push(path.resolve(a))
  }
  if (!opts.paper || !opts.plugins || !opts.scenarios.length) {
    console.error('사용: node compare.js <각본.json...> --paper paper.jar [--furnace furnace.jar] --plugins <폴더> [--out out] [--port 25701] [--serial]')
    process.exit(2)
  }
  return opts
}

class Server {
  constructor (side, jar, dir, port, record) {
    Object.assign(this, { side, jar, dir, port, record, buffer: '', lines: [] })
  }

  prepare (scenario, pluginDir, cacheDir) {
    fs.rmSync(this.dir, { recursive: true, force: true })
    fs.mkdirSync(path.join(this.dir, 'plugins'), { recursive: true })
    // 서버가 내려받는 라이브러리·바닐라 jar 는 실행마다 새로 받지 않는다(저장소 요청 제한에 걸리면 한쪽만 실패해 거짓 차이가 난다)
    const shared = this.side === 'paper' ? ['libraries', 'versions', 'cache'] : [path.join('plugins', '.libraries'), 'cache']
    for (const rel of shared) {
      const target = path.join(cacheDir, this.side, rel)
      fs.mkdirSync(target, { recursive: true })
      fs.symlinkSync(target, path.join(this.dir, rel), 'junction')
    }
    fs.writeFileSync(path.join(this.dir, 'eula.txt'), 'eula=true\n')
    const props = {
      'server-port': this.port,
      'online-mode': false,
      'enforce-secure-profile': false,
      'level-type': 'minecraft\\:flat',
      'level-seed': 12345,
      difficulty: 'peaceful',
      'spawn-protection': 0,
      'view-distance': 5,
      'simulation-distance': 5,
      'allow-flight': true,
      ...scenario.properties
    }
    fs.writeFileSync(path.join(this.dir, 'server.properties'),
      Object.entries(props).map(([k, v]) => `${k}=${v}`).join('\n') + '\n')
    for (const name of scenario.plugins) {
      fs.copyFileSync(path.join(pluginDir, name + '.jar'), path.join(this.dir, 'plugins', name + '.jar'))
    }
    for (const [file, text] of Object.entries(scenario.files || {})) {
      const target = path.join(this.dir, file)
      fs.mkdirSync(path.dirname(target), { recursive: true })
      fs.writeFileSync(target, Array.isArray(text) ? text.join('\n') + '\n' : text)
    }
  }

  async start () {
    this.exited = false
    this.proc = spawn('java', ['-Xmx2G', '-Dterminal.ansi=false', '-Dterminal.jline=false', '-jar', this.jar, '--nogui'],
      { cwd: this.dir, stdio: ['pipe', 'pipe', 'pipe'] })
    const feed = chunk => {
      this.buffer += chunk.toString('utf8')
      let at
      while ((at = this.buffer.indexOf('\n')) >= 0) {
        const line = this.buffer.slice(0, at).replace(/\u001b\[[0-9;]*m/g, '').replace(/\r$/, '')
        this.buffer = this.buffer.slice(at + 1)
        this.lines.push(line)
        this.record.log(line)
      }
    }
    this.proc.stdout.on('data', feed)
    this.proc.stderr.on('data', feed)
    this.done = new Promise(resolve => this.proc.on('exit', code => { this.exited = true; resolve(code) }))
    const from = this.lines.length
    const deadline = Date.now() + 240000
    while (!this.lines.slice(from).some(l => /Done \(.*\)!|Done \(|완료 \(/.test(l))) {
      if (this.exited || Date.now() > deadline) throw new Error(`${this.side}: 서버가 켜지지 않음`)
      await sleep(250)
    }
    await sleep(2000)
  }

  console (command) { this.proc.stdin.write(command + '\n') }

  async stop () {
    if (!this.proc || this.exited) return
    this.console('stop')
    const timer = setTimeout(() => this.proc.kill('SIGKILL'), 40000)
    await this.done
    clearTimeout(timer)
  }
}

// 한 쪽(Paper 또는 Furnace) 실행에서 관측한 것. 각본 단계마다 칸 하나.
class Record {
  constructor () { this.steps = []; this.open('기동') }
  open (label) { this.current = { label, chat: [], actionbar: [], title: [], sound: [], block: {}, payload: [], log: [], error: [], state: null }; this.steps.push(this.current) }
  push (kind, value) { this.current[kind].push(value) }
  log (line) {
    if (/\b(ERROR|SEVERE|FATAL|WARN)\b|Exception|^\s+at |Caused by:/.test(line)) this.current.log.push(line)
  }
}

function text (component, bot) {
  if (component == null) return ''
  try {
    const ChatMessage = require(require.resolve('prismarine-chat', { paths: [process.env.BOT_MODULES || __dirname] }))(bot.registry)
    if (typeof component === 'object' && component.type && 'value' in component) return ChatMessage.fromNotch(component).toMotd()
    if (typeof component === 'string') {
      try { return new ChatMessage(JSON.parse(component)).toMotd() } catch { return component }
    }
    return new ChatMessage(component).toMotd()
  } catch { return JSON.stringify(component) }
}

function itemText (item, bot) {
  if (!item) return null
  const parts = [`${item.name}x${item.count}`]
  const tag = item.nbt ? require(require.resolve('prismarine-nbt', { paths: [process.env.BOT_MODULES || __dirname] })).simplify(item.nbt) : {}
  const display = tag.display || {}
  if (display.Name) parts.push('이름=' + text(display.Name, bot))
  if (display.Lore) parts.push('설명=' + display.Lore.map(l => text(l, bot)).join(' / '))
  const others = [...Object.keys(tag).filter(k => k !== 'display'), ...Object.keys(display).filter(k => k !== 'Name' && k !== 'Lore').map(k => 'display.' + k)].sort()
  if (others.length) parts.push('속성=' + others.join(','))
  return parts.join(' ')
}

const round = n => Math.round(n * 10) / 10

function snapshot (bot) {
  const state = {}
  const me = bot.entity
  state.self = `pos=${round(me.position.x)},${round(me.position.y)},${round(me.position.z)} gamemode=${bot.game.gameMode} health=${bot.health} food=${bot.food} xp=${bot.experience.level} vehicle=${bot.vehicle ? bot.vehicle.name : '-'} world=${bot.game.dimension}`
  state.entities = Object.values(bot.entities).filter(e => e !== me).map(e => {
    const meta = e.metadata || []
    const extra = []
    meta.forEach((v, i) => {
      if (i === 2 && v) extra.push('name=' + text(v, bot))
      if (i === 22 && e.name === 'text_display' && v) extra.push('text=' + JSON.stringify(text(v, bot)))
      if (i === 22 && e.name === 'item_display' && v && v.itemCount) extra.push('item=' + (bot.registry.items[v.itemId] || {}).name)
      if (i === 8 && e.name === 'item' && v && v.itemCount) extra.push('item=' + (bot.registry.items[v.itemId] || {}).name + 'x' + v.itemCount)
    })
    if (meta[0]) extra.push('flags=' + meta[0])
    if (meta[3]) extra.push('nameVisible')
    return `${e.username || e.name} @${round(e.position.x)},${round(e.position.y)},${round(e.position.z)} ${extra.join(' ')}`.trim()
  }).sort()
  // 발 둘레 5×4×5 칸의 블록 — 다른 버전 클라이언트에게 청크가 맞게 옮겨졌는지 본다
  const near = {}
  for (let x = -2; x <= 2; x++) for (let y = -2; y <= 1; y++) for (let z = -2; z <= 2; z++) { const b = bot.blockAt(me.position.floored().offset(x, y, z)); const n = b ? b.name : '없음'; near[n] = (near[n] || 0) + 1 }
  state.blocks = Object.entries(near).map(([n, c]) => `${n}x${c}`).sort()
  state.inventory = bot.inventory.slots.map((s, i) => s && `${i}: ${itemText(s, bot)}`).filter(Boolean)
  const w = bot.currentWindow
  state.window = w ? [`title=${text(w.title, bot)} type=${w.type}`, ...w.slots.slice(0, w.inventoryStart).map((s, i) => s && `${i}: ${itemText(s, bot)}`).filter(Boolean)] : []
  state.scoreboard = []
  for (const [slot, board] of Object.entries(bot.scoreboard)) {
    if (!board || !/^\d+$/.test(slot)) continue
    state.scoreboard.push(`slot=${slot} title=${text(board.title, bot)}`)
    for (const item of board.items) {
      const team = bot.teamMap[item.name]
      const shown = item.displayName ? text(item.displayName.json || item.displayName, bot) : item.name
      state.scoreboard.push(`  ${item.value} ${team ? text(team.prefix.json, bot) + shown + text(team.suffix.json, bot) : shown}`)
    }
  }
  state.teams = Object.values(bot.teams).map(t => `prefix=${text(t.prefix && t.prefix.json, bot)} suffix=${text(t.suffix && t.suffix.json, bot)} members=${[...(t.members || [])].sort().join(',')} color=${t.color} nametag=${t.nameTagVisibility} collision=${t.collisionRule}`).sort()
  state.tab = [
    'header=' + (bot.tablist.header ? bot.tablist.header.toMotd() : ''),
    'footer=' + (bot.tablist.footer ? bot.tablist.footer.toMotd() : ''),
    ...Object.values(bot.players).map(p => `player ${p.username} display=${p.displayName ? p.displayName.toMotd() : ''} gm=${p.gamemode}`).sort()
  ]
  state.bossbar = Object.values(bot.bossBars || {}).map(b => `${b.title.toMotd()} ${round(b.health)} ${b.color}`).sort()
  return state
}

async function connect (server, name, record, version = MC) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: server.port, username: name, version, plugins: { resource_pack: false }, hideErrors: true })
  bot.on('message', (msg, position) => { if (position !== 'game_info') record.push('chat', msg.toMotd()) })
  bot._client.on('action_bar', p => record.push('actionbar', text(p.text, bot)))
  bot._client.on('system_chat', p => { if (p.isActionBar) record.push('actionbar', text(p.content, bot)) })
  bot._client.on('set_title_text', p => record.push('title', 'title ' + text(p.text, bot)))
  bot._client.on('set_title_subtitle', p => record.push('title', 'subtitle ' + text(p.text, bot)))
  bot.on('soundEffectHeard', s => record.push('sound', s))
  bot.on('blockUpdate', (before, after) => { if (after && (!before || before.stateId !== after.stateId)) record.current.block[`${after.position.x},${after.position.y},${after.position.z}`] = `${after.name} ${JSON.stringify(after.getProperties())}` })
  bot._client.on('custom_payload', p => {
    if (p.channel === 'minecraft:brand') return
    const data = p.channel === 'minecraft:register' ? String(p.data).split(/[\0,]/).filter(Boolean).sort().join(' ') : `${p.data.length}바이트 ${p.data.toString('hex').slice(0, 96)}`
    record.push('payload', `${p.channel} ${data}`)
  })
  bot.on('kicked', reason => record.push('error', 'kicked ' + text(reason, bot)))
  bot.on('error', error => record.push('error', String(error.message)))
  bot.on('end', reason => { bot.gone = true; if (!bot.leaving) record.push('error', 'disconnected ' + reason) })
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(`${server.side}: ${name} 접속 시간 초과`)), 60000)
    bot.once('spawn', () => { clearTimeout(timer); resolve() })
    bot.once('end', reason => { clearTimeout(timer); reject(new Error(`${server.side}: ${name} 접속 끊김 ${reason}`)) })
  })
  return bot
}

async function act (step, ctx) {
  const bot = ctx.bots[step.bot || ctx.first]
  if (step.restart) {
    // 저장 뒤 다시 켠 모습을 본다: 봇이 나가고, 서버를 끄고, 다시 켜고, 같은 이름으로 들어온다
    const names = Object.keys(ctx.bots)
    for (const name of names) { ctx.bots[name].leaving = true; ctx.bots[name].quit(); delete ctx.bots[name] }
    await sleep(1000)
    await ctx.server.stop()
    await ctx.server.start()
    for (const name of names) ctx.bots[name] = await connect(ctx.server, name, ctx.record, ctx.version)
    await sleep(3000)
  } else if (step.ping) {
    // 서버 목록에 보이는 것(MOTD·인원·판)
    const protocol = require(require.resolve('minecraft-protocol', { paths: [process.env.BOT_MODULES || __dirname] }))
    const r = await protocol.ping({ host: '127.0.0.1', port: ctx.server.port, version: ctx.version || MC })
    ctx.record.push('chat', `[핑] motd=${text(r.description, bot)} players=${r.players && r.players.online}/${r.players && r.players.max} protocol=${r.version && r.version.protocol}`)
  } else if (step.console !== undefined) ctx.server.console(step.console)
  else if (step.chat !== undefined) bot.chat(step.chat)
  else if (step.register) bot._client.write('custom_payload', { channel: 'minecraft:register', data: Buffer.from(step.register.join('\0')) })
  else if (step.payload) bot._client.write('custom_payload', { channel: step.payload.channel, data: Buffer.from(step.payload.hex || '', 'hex') })
  else if (step.join) ctx.bots[step.join] = await connect(ctx.server, step.join, ctx.record, step.version)
  else if (step.quit) { const b = ctx.bots[step.quit]; b.leaving = true; b.quit(); delete ctx.bots[step.quit] }
  else if (step.move) {
    // 앞·뒤·옆 걷기(달리기·점프 포함)를 잠깐 누른다. 이동 검사 플러그인·영역 플러그인 시험용.
    const keys = [].concat(step.move)
    for (const key of keys) bot.setControlState(key, true)
    await sleep(step.ms || 1000)
    for (const key of keys) bot.setControlState(key, false)
  } else if (step.look) await bot.lookAt(new Vec3(...step.look), true)
  else if (step.dig) await bot.dig(bot.blockAt(new Vec3(...step.dig)), true)
  else if (step.place) await bot.placeBlock(bot.blockAt(new Vec3(...step.place)), new Vec3(0, 1, 0))
  else if (step.useBlock) await bot.activateBlock(bot.blockAt(new Vec3(...step.useBlock)), new Vec3(0, 1, 0))
  else if (step.useEntity) {
    const target = bot.nearestEntity(e => e.name === step.useEntity || e.username === step.useEntity)
    if (!target) ctx.record.push('error', '대상 없음 ' + step.useEntity)
    else if (step.attack) bot.attack(target)
    else await bot.activateEntity(target)
  } else if (step.useItem) { bot.activateItem(); await sleep(200); bot.deactivateItem() } else if (step.hold !== undefined) bot.setQuickBarSlot(step.hold)
  else if (step.click !== undefined) await clickSlot(bot, step.click)
  else if (step.close) { if (bot.currentWindow) bot.closeWindow(bot.currentWindow) } else if (step.sneak !== undefined) bot.setControlState('sneak', step.sneak)
  else if (step.complete !== undefined) {
    const found = await bot.tabComplete(step.complete, true, false, 8000)
    ctx.record.push('chat', `[자동완성 ${step.complete}] ` + found.map(m => m.match || m).sort().join(' '))
  }
}

// click: 칸 번호, 또는 {slot, button, mode}(mode 1 = 시프트 클릭)
function clickSlot (bot, click) {
  const c = typeof click === 'object' ? click : { slot: click }
  return bot.clickWindow(c.slot, c.button || 0, c.mode || 0)
}

async function runSide (side, jar, scenario, opts, port) {
  const record = new Record()
  const dir = path.join(opts.out, scenario.name, side)
  const server = new Server(side, jar, dir, port, record)
  const first = 'Tester'
  const ctx = { server, record, bots: {}, first, version: scenario.version }
  try {
    server.prepare(scenario, opts.plugins, opts.cache)
    await server.start()
    record.open('준비')
    for (const command of ['gamerule doDaylightCycle false', 'gamerule doWeatherCycle false', 'gamerule doMobSpawning false', 'gamerule spawnRadius 0', 'gamerule randomTickSpeed 0', 'execute in minecraft:the_nether run gamerule randomTickSpeed 0', 'execute in minecraft:the_end run gamerule randomTickSpeed 0', 'setworldspawn 0 -60 0', ...(scenario.setup || [`op ${first}`])]) server.console(command)
    await sleep(1000)
    record.open('접속')
    ctx.bots[first] = await connect(server, first, record, scenario.version)
    await sleep(3000)
    server.console(`tp ${first} 0.5 -60 0.5 0 0`)
    await sleep(2000)
    record.current.state = snapshot(ctx.bots[first])
    for (const step of scenario.steps) {
      record.open(step.label || JSON.stringify(step))
      try {
        const limit = step.restart ? 320000 : 15000
        await Promise.race([act(step, ctx), sleep(limit).then(() => { throw new Error(limit / 1000 + '초 안에 끝나지 않음') })])
      } catch (error) { record.push('error', String(error.message)) }
      await sleep(step.wait || 1500)
      const bot = ctx.bots[step.bot || first]
      if (bot && !bot.gone && bot.entity) record.current.state = snapshot(bot)
    }
  } catch (error) {
    record.push('error', String(error.message))
  } finally {
    record.open('종료')
    for (const bot of Object.values(ctx.bots)) { bot.leaving = true; bot.quit() }
    await sleep(500)
    await server.stop()
  }
  fs.writeFileSync(path.join(opts.out, scenario.name, side + '.log'), server.lines.join('\n') + '\n')
  record.files = listFiles(path.join(dir, 'plugins'))
  fs.writeFileSync(path.join(opts.out, scenario.name, side + '.json'), JSON.stringify({ steps: record.steps, files: record.files }, null, 1))
  return record
}

// 플러그인이 남긴 파일. 작은 글 파일은 내용까지 둔다.
function listFiles (root) {
  const out = {}
  const walk = dir => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name)
      const rel = path.relative(root, full)
      if (entry.isSymbolicLink()) continue
      if (entry.isDirectory()) {
        if (!/^(\.paper-remapped|\.libraries|libs|libraries|cache|\.cache|logs|bStats|PluginMetrics|spark)$/i.test(entry.name)) walk(full)
      } else if (!entry.name.endsWith('.jar')) {
        const small = /\.(yml|yaml|json|txt|properties|conf|csv)$/i.test(entry.name) && fs.statSync(full).size < 20000
        out[rel] = small ? fs.readFileSync(full, 'utf8') : null
      }
    }
  }
  walk(root)
  return out
}

async function main () {
  const opts = parseArgs(process.argv.slice(2))
  let index = 0
  for (const file of opts.scenarios) {
    const scenario = JSON.parse(fs.readFileSync(file, 'utf8'))
    fs.mkdirSync(path.join(opts.out, scenario.name), { recursive: true })
    const port = opts.port + 2 * index++
    const run = (side, jar, p) => runSide(side, jar, scenario, opts, p)
    if (!opts.furnace) {   // Paper 쪽만 미리 돌려 각본이 이 판에서 도는지 본다
      const paper = await run('paper', opts.paper, port)
      console.log(`${scenario.name}: Paper 만 돌림, 오류 ${paper.steps.flatMap(st => st.error).length}개 → ${path.join(opts.out, scenario.name, 'paper.json')}`)
      continue
    }
    let paper, furnace
    if (opts.parallel) [paper, furnace] = await Promise.all([run('paper', opts.paper, port), run('furnace', opts.furnace, port + 1)])
    else { paper = await run('paper', opts.paper, port); furnace = await run('furnace', opts.furnace, port + 1) }
    const report = diffRuns(scenario.name, paper, furnace)
    fs.writeFileSync(path.join(opts.out, scenario.name, 'diff.txt'), report.text)
    for (const [side, run] of [['Paper', paper], ['Furnace', furnace]]) {
      const failed = run.steps.flatMap(st => st.log).filter(l => /Could not (prepare|download)|HTTP 429/.test(l))
      if (failed.length) console.log(`${scenario.name}: 주의 — ${side} 가 라이브러리를 못 받았다. 결과를 믿지 말고 다시 돌린다: ${failed[0].slice(0, 200)}`)
    }
    console.log(`${scenario.name}: 다른 곳 ${report.count}개 → ${path.join(opts.out, scenario.name, 'diff.txt')}`)
  }
  process.exit(0)
}

main().catch(error => { console.error(error); process.exit(1) })
