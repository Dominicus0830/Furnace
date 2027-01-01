// 장면 대조용 봇 한 명. run.py 가 표준 입력으로 JSON 명령을 한 줄씩 보내고, 결과를 "RES {…}" 한 줄로 받는다.
// mineflayer 를 쓰지 않는 까닭: 스스로 움직이거나(중력·조준) 패킷을 더 보내면 두 서버 비교가 흔들린다. 여기서는 시킨 패킷만 보낸다.
// 받은 패킷은 이름과 내용을 적되, 실행마다 달라지는 번호(엔티티 id·UUID·stateId·teleportId)는 이름표로 바꾼다.
'use strict'
const path = require('path')
const readline = require('readline')
const modules = process.env.BOT_MODULES || path.join(__dirname, '..', 'bot-test', 'node_modules')
const load = name => require(require.resolve(name, { paths: [modules] }))
const mc = load('minecraft-protocol')

// 전송 사정(청크·핑·통계)이나 접속 때 한 번 오는 큰 표. 블록·엔티티는 저장본에서 따로 견준다.
const NOISE = new Set(['keep_alive', 'ping', 'ping_response', 'update_time', 'map_chunk', 'update_light', 'chunk_batch_start',
  'chunk_batch_finished', 'chunk_biomes', 'unload_chunk', 'update_view_position', 'update_view_distance', 'bundle_delimiter',
  'player_info', 'playerlist_header', 'statistics', 'declare_commands', 'declare_recipes', 'tags', 'unlock_recipes', 'advancements',
  'custom_payload', 'server_data', 'set_ticking_state', 'step_tick', 'recipe_book_add', 'recipe_book_remove', 'recipe_book_settings'])
const ENTITY_FIELDS = new Set(['entityId', 'entityIds', 'passengers', 'vehicleId', 'holdingEntityId', 'attachedEntityId',
  'collectedEntityId', 'collectorEntityId', 'cameraId'])
const VOLATILE = { sound_effect: ['seed'], entity_sound_effect: ['seed'], window_items: ['stateId'], set_slot: ['stateId'], position: ['teleportId'] }
const FACES = { down: 0, up: 1, north: 2, south: 3, west: 4, east: 5 }
const replyDelay = Number(process.argv[2] || 0)   // 순간이동에 답하기까지 기다리는 밀리초(run.py --late-runs)
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

let client = null
let data = null
let self = { id: null, uuid: null, pos: { x: 0, y: 0, z: 0 }, yaw: 0, pitch: 0 }
let sequence = 0
let acked = 0
let windowState = { id: 0, stateId: 0 }
let ended = null
const aliases = new Map()   // 엔티티 id → 이름표
const spawned = new Map()   // 이름표 → { id, type, x, y, z }
let records = []

function aliasOf (id) {
  if (id === self.id) return 'self'
  return aliases.get(id) || (id === 0 ? 'none' : '?')
}

function register (p) {
  const info = data.entitiesArray.find(e => e.id === p.type)
  const type = info ? info.name : String(p.type)
  const at = v => Math.round(v * 10) / 10
  let alias = `${type}@${at(p.x)},${at(p.y)},${at(p.z)}`
  for (let n = 2; spawned.has(alias); n++) alias = alias.replace(/(#\d+)?$/, '#' + n)
  aliases.set(p.entityId, alias)
  spawned.set(alias, { id: p.entityId, type, x: p.x, y: p.y, z: p.z })
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

function scrub (value, key) {
  if (value === null || value === undefined) return null
  if (ENTITY_FIELDS.has(key)) return Array.isArray(value) ? value.map(aliasOf) : aliasOf(value)
  if (typeof value === 'bigint') return value.toString()
  if (typeof value === 'string') return UUID.test(value) && value !== self.uuid ? '<uuid>' : value
  if (Buffer.isBuffer(value)) return value.toString('hex')
  if (Array.isArray(value)) return value.map(v => scrub(v, ''))
  if (typeof value === 'object') {
    const out = {}
    for (const k of Object.keys(value).sort()) out[k] = scrub(value[k], k)
    return out
  }
  return value
}

function onPacket (params, meta) {
  if (meta.state !== 'play') return
  const name = meta.name
  if (name === 'login') self.id = params.entityId
  if (name === 'spawn_entity') register(params)
  if (name === 'acknowledge_player_digging') acked = Math.max(acked, params.sequenceId)
  if (name === 'open_window') windowState = { id: params.windowId, stateId: 0 }
  if (name === 'window_items' || name === 'set_slot') windowState.stateId = params.stateId
  if (name === 'position') {
    // 1.21.1 은 비트 수, 1.21.3 부터는 축 이름표({x, y, z, yaw, pitch, dx, …})로 온다
    const f = params.flags || 0
    const relative = (bit, axis) => typeof f === 'number' ? (f & bit) !== 0 : !!f[axis]
    self.pos = { x: (relative(1, 'x') ? self.pos.x : 0) + params.x, y: (relative(2, 'y') ? self.pos.y : 0) + params.y, z: (relative(4, 'z') ? self.pos.z : 0) + params.z }
    self.yaw = (relative(8, 'yaw') ? self.yaw : 0) + params.yaw
    self.pitch = (relative(16, 'pitch') ? self.pitch : 0) + params.pitch
    const at = { ...self.pos, yaw: self.yaw, pitch: self.pitch, ...ground(false) }
    const answer = () => { client.write('teleport_confirm', { teleportId: params.teleportId }); client.write('position_look', at) }
    if (replyDelay) setTimeout(answer, replyDelay); else answer()
  }
  if (name === 'chunk_batch_finished') client.write('chunk_batch_received', { chunksPerTick: 64 })
  if (NOISE.has(name)) return
  const clean = scrub(params, '')
  for (const key of VOLATILE[name] || []) if (key in clean) clean[key] = '<n>'
  if (name === 'spawn_entity') { clean.entityId = aliasOf(params.entityId); clean.objectUUID = '<uuid>' }
  records.push([name, JSON.stringify(clean)])
}

async function acknowledged (seq) {
  for (let i = 0; i < 100 && acked < seq; i++) await sleep(50)
  return acked >= seq
}

const xyz = a => ({ x: a[0], y: a[1], z: a[2] })
// 땅에 닿음: 1.21.1 은 onGround, 1.21.3 부터는 flags 안에 벽 부딪힘과 함께 보낸다(쓰지 않는 칸은 무시된다)
const ground = on => ({ onGround: on, flags: { onGround: on, hasHorizontalCollision: false } })

// minecraft-data 의 1.21.3 수레 걸음 패킷 정의가 틀려(vec3f·f32) 바닐라 형식(double 벡터, 1바이트 회전)으로 바로잡는다
function fixes (version) {
  if (version !== '1.21.3') return undefined
  const step = ['container', [{ name: 'position', type: 'vec3f64' }, { name: 'movement', type: 'vec3f64' }, { name: 'yaw', type: 'i8' }, { name: 'pitch', type: 'i8' }, { name: 'weight', type: 'f32' }]]
  return { '1.21': { play: { toClient: { types: { packet_move_minecart: ['container', [{ name: 'entityId', type: 'varint' }, { name: 'steps', type: ['array', { countType: 'varint', type: step }] }]] } } } } }
}

const OPS = {
  async join ({ port, name, version }) {
    data = load('minecraft-data')(version)
    client = mc.createClient({ host: '127.0.0.1', port, username: name, version, auth: 'offline', customPackets: fixes(version) })
    client.on('packet', (params, meta) => { try { onPacket(params, meta) } catch (e) { process.stderr.write(`${meta.name}: ${e.stack}\n`) } })
    client.on('error', e => { process.stderr.write(e.stack + '\n') })
    client.on('end', reason => { ended = String(reason) })
    client.on('success', p => { self.uuid = p.uuid })
    client.on('login', () => client.write('settings', { locale: 'en_us', viewDistance: 4, chatFlags: 0, chatColors: true, skinParts: 127, mainHand: 1, enableTextFiltering: false, enableServerListing: true, particleStatus: 'all' }))
    await new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('접속 시간 초과')), 60000)
      client.once('position', () => { clearTimeout(timer); resolve() })
      client.once('end', r => { clearTimeout(timer); reject(new Error('접속이 끊김: ' + r)) })
    })
    return { uuid: self.uuid }
  },

  // 지금까지 받은 패킷을 내고 비운다
  async take () {
    const out = records
    records = []
    return { packets: out, ended }
  },

  async use_on ({ pos, face = 'up', hand = 0, cursor = [0.5, 0.5, 0.5], inside = false }) {
    const seq = ++sequence
    client.write('block_place', { hand, location: xyz(pos), direction: FACES[face], cursorX: cursor[0], cursorY: cursor[1], cursorZ: cursor[2], insideBlock: inside, worldBorderHit: false, sequence: seq })
    return { ack: await acknowledged(seq) }
  },

  async dig ({ pos, face = 'up', finish = false }) {
    let seq = ++sequence
    client.write('block_dig', { status: 0, location: xyz(pos), face: FACES[face], sequence: seq })
    if (finish) {
      await acknowledged(seq)
      seq = ++sequence
      client.write('block_dig', { status: 2, location: xyz(pos), face: FACES[face], sequence: seq })
    }
    return { ack: await acknowledged(seq) }
  },

  async use_item ({ hand = 0, yaw = 0, pitch = 0 }) {
    const seq = ++sequence
    client.write('use_item', { hand, sequence: seq, rotation: { x: yaw, y: pitch } })
    return { ack: await acknowledged(seq) }
  },

  async held ({ slot }) { client.write('held_item_slot', { slotId: slot }); return {} },
  async look ({ yaw, pitch }) {
    self.yaw = yaw
    self.pitch = pitch
    client.write('look', { yaw, pitch, ...ground(true) })
    return {}
  },
  // 지금 자리에서 (dx, dy, dz) 만큼 걷는다
  async move ({ by, on = true }) {
    self.pos = { x: self.pos.x + by[0], y: self.pos.y + by[1], z: self.pos.z + by[2] }
    client.write('position', { ...self.pos, ...ground(on) })
    return {}
  },
  // 1.21.3: 누른 키(forward backward left right jump shift sprint)
  async input ({ keys = [] }) {
    client.write('player_input', { inputs: Object.fromEntries(keys.map(k => [k, true])) })
    return {}
  },
  // 조종하는 탈것을 (x, y, z) 로 옮긴다
  async vehicle ({ pos, yaw = 0, pitch = 0 }) {
    self.pos = xyz(pos)
    client.write('vehicle_move', { ...self.pos, yaw, pitch })
    return {}
  },
  async action ({ name }) { client.write('entity_action', { entityId: self.id, actionId: name, jumpBoost: 0 }); return {} },
  async swing ({ hand = 0 }) { client.write('arm_animation', { hand }); return {} },
  async command ({ command }) { client.write('chat_command', { command }); return {} },
  // 죽은 뒤 되살아나기 단추
  async respawn () { client.write('client_command', { actionId: 0 }); return {} },

  async sneak ({ on }) {
    client.write('entity_action', { entityId: self.id, actionId: on ? 'start_sneaking' : 'stop_sneaking', jumpBoost: 0 })
    return {}
  },

  // 쓰던 아이템을 놓는다(활·방패·먹다 말기)
  async release () { client.write('block_dig', { status: 5, location: xyz([0, 0, 0]), face: 0, sequence: 0 }); return {} },

  // 꾸러미의 고른 칸(1.21.3 부터). index -1 은 고르지 않음
  async select_bundle ({ slot, index }) { client.write('select_bundle_item', { slotId: slot, selectedItemIndex: index }); return {} },

  // 가장 가까운 그 종류 엔티티. mouse 0=상호작용, 1=공격
  async use_entity ({ type, mouse = 0, hand = 0, sneaking = false }) {
    const distance = e => (e.x - self.pos.x) ** 2 + (e.y - self.pos.y) ** 2 + (e.z - self.pos.z) ** 2
    const found = [...spawned.values()].filter(e => e.type === type).sort((a, b) => distance(a) - distance(b))[0]
    if (!found) throw new Error(`본 적 없는 엔티티: ${type}`)
    client.write('use_entity', { target: found.id, mouse, ...(mouse === 0 ? { hand } : {}), sneaking })
    return {}
  },

  // 바뀐 칸과 커서를 비워 보낸다 → 서버가 클릭을 처리하고 창 전체를 다시 보낸다(두 서버에 같은 방법)
  async click ({ slot, button = 0, mode = 0 }) {
    client.write('window_click', { windowId: windowState.id, stateId: windowState.stateId, slot, mouseButton: button, mode, changedSlots: [], cursorItem: { itemCount: 0 } })
    return {}
  },

  async close () { client.write('close_window', { windowId: windowState.id }); windowState = { id: 0, stateId: 0 }; return {} },

  async quit () { if (client) client.end(); setTimeout(() => process.exit(0), 300); return {} }
}

let chain = Promise.resolve()
readline.createInterface({ input: process.stdin }).on('line', line => {
  chain = chain.then(async () => {
    let request
    try {
      request = JSON.parse(line)
      const op = OPS[request.op]
      if (!op) throw new Error('모르는 봇 명령: ' + request.op)
      if (ended && request.op !== 'take' && request.op !== 'quit') throw new Error('접속이 끊김: ' + ended)
      process.stdout.write('RES ' + JSON.stringify({ ok: true, ...(await op(request)) }) + '\n')
    } catch (e) {
      process.stdout.write('RES ' + JSON.stringify({ ok: false, error: e.message }) + '\n')
    }
  })
}).on('close', () => process.exit(0))
