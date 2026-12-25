// 비교 측정용 봇 무리. 프로세스 하나가 봇 여러 명을 몬다(run.py 가 여러 프로세스로 나눠 띄운다).
// 서버 종류를 가리지 않게 클라이언트에서 보이는 것만 잰다. 걷기는 실제 클라이언트처럼 "받은 청크 안으로만" 간다
// (받지 못한 청크 앞에서는 멈춰 기다린다 — 안 올라온 땅으로 걷는 것을 거절하는 서버가 있어 그대로 밀면 비교가 안 된다).
// 사용: node bots.js '<설정 JSON>'  /  표준 입력: measure(측정·걷기 시작) · reset(시야 받은 때 다시 재기) · report(결과 한 줄) · quit
'use strict';
const path = require('path');
const zlib = require('zlib');
const readline = require('readline');
const MODULES = process.env.BOT_MODULES || path.join(__dirname, '..', 'bot-test', 'node_modules');
const mc = require(path.join(MODULES, 'minecraft-protocol'));

const cfg = JSON.parse(process.argv[2]);
const { port = 25590, count, offset = 0, total = count, viewDistance = 10, speed = 5.6, mode = 'stand', joinMs = 100, version = '1.21.1' } = cfg;
// 청크 패킷 번호는 판마다 다르다
const MAP_CHUNK = Number(Object.entries(require(path.join(MODULES, 'minecraft-data'))(version).protocol.play.toClient.types.packet[1][0].type[1].mappings).find(e => e[1] === 'map_chunk')[0]);
const AIR = { onGround: false, flags: { onGround: false, hasHorizontalCollision: false } };   // 1.21.1 은 onGround, 1.21.3 은 flags 를 읽는다
const sleep = ms => new Promise(r => setTimeout(r, ms));
const now = () => Number(process.hrtime.bigint()) / 1e6;
const HEIGHT = new Map();           // 청크 → MOTION_BLOCKING 높이맵 원본(청크 검증·땅 높이)
const HASH = {};                    // 청크 → 높이맵 crc32 (서버끼리 지형이 같은지 비교)
let measuring = false, measureAt = 0, blockUpdates = 0, chunkBytes = 0;

function heightmapOf(buf) {
  try {
    let p = 1 + 8; if (buf[p++] !== 0x0a) return;
    for (;;) {
      const t = buf[p++]; if (t === 0) return;
      const nl = buf.readUInt16BE(p); p += 2; const name = buf.toString('utf8', p, p + nl); p += nl;
      if (t !== 12) return;
      const len = buf.readInt32BE(p); p += 4;
      if (name === 'MOTION_BLOCKING') {
        const key = buf.readInt32BE(1) + ',' + buf.readInt32BE(5), data = Buffer.from(buf.subarray(p, p + len * 8));
        HEIGHT.set(key, data); if (!(key in HASH)) HASH[key] = zlib.crc32 ? zlib.crc32(data) : crc32(data);
        return;
      }
      p += len * 8;
    }
  } catch (e) { /* 해석 실패한 청크는 높이·검증에서 빠진다 */ }
}
const CRC = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
function crc32(b) { let c = ~0; for (const x of b) c = CRC[(c ^ x) & 255] ^ (c >>> 8); return (~c) >>> 0; }

function groundAt(x, z) {
  const b = HEIGHT.get(Math.floor(x / 16) + ',' + Math.floor(z / 16)); if (!b) return null;
  const i = ((Math.floor(z) & 15) << 4) | (Math.floor(x) & 15), li = Math.floor(i / 7), off = (i % 7) * 9;
  const hi = b.readUInt32BE(li * 8), lo = b.readUInt32BE(li * 8 + 4);
  const v = off === 0 ? lo & 511 : off < 32 ? ((lo >>> off) | (hi << (32 - off))) & 511 : (hi >>> (off - 32)) & 511;
  return v - 64;
}

// 바닐라 ChunkTrackingView.isWithinDistance(includeOuter=true): 서버가 보내는 둥근 시야
function inView(dx, dz, vd) {
  const a = Math.max(0, Math.abs(dx) - 1), b = Math.max(0, Math.abs(dz) - 1);
  const major = Math.max(0, Math.max(a, b) - 1), minor = Math.min(a, b);
  return minor * minor + major * major < vd * vd;
}
const VIEW = [];
for (let dx = -viewDistance - 1; dx <= viewDistance + 1; dx++) for (let dz = -viewDistance - 1; dz <= viewDistance + 1; dz++) if (inView(dx, dz, viewDistance)) VIEW.push([dx, dz]);

function fill(st) {
  if (st.x === null) return 0;
  const cx = Math.floor(st.x / 16), cz = Math.floor(st.z / 16); let n = 0;
  for (const [dx, dz] of VIEW) if (st.have.has((cx + dx) + ',' + (cz + dz))) n++;
  return n / VIEW.length;
}

function makeBot(i) {
  const g = offset + i, name = 'b' + g;
  const st = { name, g, have: new Set(), x: null, y: 0, z: null, joinAt: now(), fullAt: null, firstChunkAt: null, chunks: 0, seq: 0, sent: new Map(), acks: [], corr: 0, stall: 0, walk: 0, fillSamples: [], kicked: null };
  const c = mc.createClient({ host: '127.0.0.1', port, username: name, version, auth: 'offline' });
  st.c = c;
  const patch = () => {      // 청크 본문은 풀지 않는다(봇이 병목이 되지 않게)
    const d = c.deserializer; if (!d || d.__fast) return; d.__fast = true;
    const orig = d.parsePacketBuffer.bind(d);
    d.parsePacketBuffer = buf => (c.state === 'play' && buf[0] === MAP_CHUNK)
      ? (heightmapOf(buf), { data: { name: 'map_chunk', params: { x: buf.readInt32BE(1), z: buf.readInt32BE(5), size: buf.length } }, metadata: { size: buf.length }, buffer: buf })
      : orig(buf);
  };
  c.on('state', s => { if (s === 'play') setImmediate(patch); });
  c.on('login', () => { patch(); c.write('settings', { locale: 'en_us', viewDistance, chatFlags: 0, chatColors: true, skinParts: 127, mainHand: 1, enableTextFiltering: false, enableServerListing: true, particleStatus: 'all' }); st.logged = true; });
  c.on('position', p => {
    const g = p.flags, f = typeof g === 'number' ? g : g ? (g.x ? 1 : 0) | (g.y ? 2 : 0) | (g.z ? 4 : 0) : 0;   // 1.21.3 부터 이름 붙은 깃발
    st.x = (f & 1) ? (st.x || 0) + p.x : p.x; st.y = (f & 2) ? st.y + p.y : p.y; st.z = (f & 4) ? (st.z || 0) + p.z : p.z;
    if (measuring) st.corr++;
    try { c.write('teleport_confirm', { teleportId: p.teleportId }); c.write('position_look', { x: st.x, y: st.y, z: st.z, yaw: p.yaw, pitch: p.pitch, ...AIR }); } catch (e) { /* 끊긴 봇 */ }
  });
  c.on('map_chunk', d => { st.have.add(d.x + ',' + d.z); if (!st.firstChunkAt) st.firstChunkAt = now(); if (measuring) { st.chunks++; chunkBytes += d.size || 0; } });
  c.on('unload_chunk', d => st.have.delete(d.chunkX + ',' + d.chunkZ));
  c.on('chunk_batch_finished', () => c.write('chunk_batch_received', { chunksPerTick: 64 }));
  c.on('acknowledge_player_digging', d => { const t = now(); for (const [seq, at] of st.sent) if (seq <= d.sequenceId) { if (measuring) st.acks.push(t - at); st.sent.delete(seq); } });
  c.on('block_change', () => { if (measuring) blockUpdates++; });
  c.on('multi_block_change', d => { if (measuring) blockUpdates += (d.records || []).length; });
  c.on('kick_disconnect', r => { st.kicked = JSON.stringify(r).slice(0, 200); });
  c.on('error', e => { st.err = e.message; });
  c.on('end', () => { st.ended = true; });
  return st;
}

const bots = [];
const lag = [];
let lastTick = now(), cpu0 = null;

function step() {
  const t = now(), dt = t - lastTick; lastTick = t;
  if (measuring) lag.push(Math.max(0, dt - 50));
  if (!measuring || mode !== 'walk') return;
  for (const s of bots) {
    if (s.x === null || s.ended) continue;
    const angle = 2 * Math.PI * s.g / total, ux = Math.cos(angle), uz = Math.sin(angle);
    const d = speed * Math.min(dt, 250) / 1000, nx = s.x + ux * d, nz = s.z + uz * d;
    // 앞 16블록까지의 청크를 받았을 때만 나아간다
    const ok = [0, 8, 16].every(k => s.have.has(Math.floor((nx + ux * k) / 16) + ',' + Math.floor((nz + uz * k) / 16)));
    s.walk += dt;
    if (ok) {
      let h = null;
      // 몸통(폭 0.6)이 걸치는 칸과 앞 6블록에서 가장 높은 곳(낮게 잡으면 블록에 박혀 서버가 되돌린다)
      for (const k of [-1, 0, 2, 4, 6]) for (const ox of [-0.4, 0.4]) for (const oz of [-0.4, 0.4]) {
        const gr = groundAt(nx + ux * k + ox, nz + uz * k + oz); if (gr !== null && (h === null || gr > h)) h = gr;
      }
      const target = h === null ? s.y : h + 0.1;
      s.y = Math.abs(target - s.y) > 1.5 ? s.y + Math.sign(target - s.y) * 1.5 : target;
      s.x = nx; s.z = nz;
    } else s.stall += dt;
    try { s.c.write('position', { x: s.x, y: s.y, z: s.z, ...AIR }); } catch (e) { /* 끊긴 봇 */ }
  }
}

function probe(s) {     // 빈손 use_item → 서버가 그 플레이어 구역의 틱 끝에 ack 를 보낸다(클릭 반응 시간)
  if (!s.logged || s.ended || s.x === null) return;
  s.seq++; s.sent.set(s.seq, now());
  try { s.c.write('use_item', { hand: 0, sequence: s.seq, rotation: { x: 0, y: 0 } }); } catch (e) { /* 끊긴 봇 */ }
}

const pct = (a, q) => a.length ? +a[Math.min(a.length - 1, Math.floor(q * a.length))].toFixed(1) : null;

function report() {
  const t = now(), elapsed = measureAt ? (t - measureAt) / 1000 : 0;
  const acks = [];
  for (const s of bots) { acks.push(...s.acks); for (const at of s.sent.values()) if (at >= measureAt && t - at > 2000) acks.push(t - at); }
  acks.sort((a, b) => a - b); const l = [...lag].sort((a, b) => a - b);
  const cpu = cpu0 ? process.cpuUsage(cpu0) : { user: 0, system: 0 };
  return {
    bots: bots.length, elapsed, alive: bots.filter(s => s.logged && !s.ended).length, kicked: bots.map(s => s.kicked).filter(Boolean).slice(0, 3),
    joinMs: bots.map(s => s.fullAt === null ? null : s.fullAt - s.joinAt),
    chunks: bots.reduce((a, s) => a + s.chunks, 0), chunkBytes,
    fill: bots.map(s => s.fillSamples.length ? s.fillSamples.reduce((a, b) => a + b, 0) / s.fillSamples.length : fill(s)),
    dist: bots.map(s => s.x0 === undefined || s.x === null ? 0 : Math.hypot(s.x - s.x0, s.z - s.z0)), stall: bots.map(s => s.walk ? s.stall / s.walk : 0), corrections: bots.reduce((a, s) => a + s.corr, 0),
    acks: acks.map(v => +v.toFixed(1)), blockUpdates,
    botCpuPct: elapsed ? +((cpu.user + cpu.system) / 1e4 / elapsed).toFixed(1) : 0, loopLagP99: pct(l, 0.99),
    hash: HASH,
  };
}

(async () => {
  setInterval(step, 50);
  setInterval(() => { for (const s of bots) { if (s.fullAt === null && s.x !== null && fill(s) >= 1) s.fullAt = now(); } }, 100);
  setInterval(() => { if (measuring) for (const s of bots) if (s.x !== null) s.fillSamples.push(fill(s)); }, 1000);
  const rl = readline.createInterface({ input: process.stdin });
  rl.on('line', line => {
    const cmd = line.trim();
    if (cmd === 'measure') {
      measuring = true; measureAt = now(); lastTick = now(); cpu0 = process.cpuUsage(); blockUpdates = 0; chunkBytes = 0; lag.length = 0;
      for (const s of bots) { s.acks = []; s.sent.clear(); s.chunks = 0; s.corr = 0; s.x0 = s.x; s.z0 = s.z; s.stall = 0; s.walk = 0; s.fillSamples = []; try { s.c.write('abilities', { flags: 2 }); } catch (e) { /* 끊긴 봇 */ } }
      let k = 0;          // 봇마다 0.5초에 한 번, 시각을 흩어서(Furnace 의 limits.use-window-ms=300 보다 드물게)
      setInterval(() => { const n = bots.length; for (let i = k % 10; i < n; i += 10) probe(bots[i]); k++; }, 50);
      console.log('MEASURING');
    } else if (cmd === 'reset') {       // 순간이동 뒤: 시야를 다 받은 때를 다시 잰다
      for (const s of bots) { s.fullAt = null; s.joinAt = now(); }
    } else if (cmd === 'report') {
      console.log('RESULT ' + JSON.stringify(report()));
    } else if (cmd === 'quit') {
      for (const s of bots) s.c.end(); setTimeout(() => process.exit(0), 500);
    }
  });
  rl.on('close', () => process.exit(0));
  for (let i = 0; i < count; i++) { bots.push(makeBot(i)); await sleep(joinMs); }
  console.log('SPAWNED');
})();
