#!/usr/bin/env python3
"""시험용 데이터 팩(setblock 65,536줄 stone·air, 섞은 블록 6,144줄 mix)을 만든다. 사용: functions.py <데이터 팩 폴더>"""
import os, sys
root = sys.argv[1]
out = os.path.join(root, 'data/mb/function')
os.makedirs(out, exist_ok=True)
open(os.path.join(root, 'pack.mcmeta'), 'w').write('{"pack":{"pack_format":48,"description":"mb"}}')
for m in ('stone', 'air'):
    open(f'{out}/{m}.mcfunction', 'w').write('\n'.join(f'setblock {x} {y} {z} {m}' for y in range(-40, -24) for z in range(64) for x in range(64)))
# MassBench.MIX·mix 와 같은 표·식
MIX = ('stone oak_fence cobblestone_wall sand oak_stairs[facing=north] redstone_wire torch water glass_pane air redstone_block powered_rail '
       'chest oak_leaves observer dirt grass_block iron_bars lever redstone_lamp').split()
def mix(x, y, z):
    u = lambda v: v & 0xffffffff
    return MIX[((u(x * 73856093) ^ u(y * 19349663) ^ u(z * 83492791)) >> 7) % len(MIX)]
open(f'{out}/mix.mcfunction', 'w').write('\n'.join(f'setblock {x} {y} {z} {mix(x, y, z)}' for y in range(-39, -33) for z in range(32) for x in range(32)))
