#!/usr/bin/env python3
"""함수가 한 틱 안에 끝나는지·매 틱 도는 데이터 팩 값 재기용 데이터 팩 만들기.

python3 packs.py split|tick|cmdblock <서버>/world/datapacks/mb
  split    함수 앞뒤로 떨어지는 갑옷 거치대 높이와 게임 시간을 견준다 → -Dmb.split=900
  tick     매 틱 도는 데이터 팩 5개(두 region) → -Dmb.packs=400
  cmdblock 반복 명령 블록 100개(server.properties 의 enable-command-block=true) → -Dmb.packs=300
"""
import json, os, sys

mode, root = sys.argv[1], sys.argv[2]
FN, TAG = root + '/data/mb/function/', root + '/data/minecraft/tags/function/'


def write(name, lines):
    os.makedirs(os.path.dirname(FN + name), exist_ok=True)
    with open(FN + name + '.mcfunction', 'w') as f:
        f.write('\n'.join(lines) + '\n')


def tag(name, values):
    os.makedirs(TAG, exist_ok=True)
    with open(TAG + name + '.json', 'w') as f:
        json.dump({'values': values}, f)


def split():
    probe = '@e[type=armor_stand,tag=probe,limit=1] Pos[1] 1000'

    def case(name, body, x):
        write('s/' + name, [f'summon armor_stand {x} 200 {x} {{Tags:["probe"]}}', f'execute store result score #y0 mb run data get entity {probe}',
                            'execute store result score #g0 mb run time query gametime'] + body
              + ['execute store result score #g1 mb run time query gametime', f'execute store result score #y1 mb run data get entity {probe}',
                 f'scoreboard players add {name}_runs mb 1', f'execute unless score #y0 mb = #y1 mb run scoreboard players add {name}_moved mb 1',
                 f'execute unless score #g0 mb = #g1 mb run scoreboard players add {name}_time mb 1', 'scoreboard players operation #g1 mb -= #g0 mb',
                 f'scoreboard players operation {name}_maxticks mb > #g1 mb', 'kill @e[type=armor_stand,tag=probe]'])

    def blocks(n):
        return [f'setblock {i % 16} {100 + i // 256 % 32} {i // 16 % 16} {"stone" if i % 2 else "dirt"}' for i in range(n)]

    cases = {f'b{n}': (blocks(n), 8) for n in (5, 100, 1000, 10000)}
    cases['ent100'] = (['execute as @e[type=pig,tag=herd] at @s run tp @s ~ ~ ~'] * 100, 8)
    cases['two100'] = ([f'setblock {3200 * (i % 2) + i % 16} 100 {3200 * (i % 2) + i // 16} {"stone" if i % 3 else "dirt"}' for i in range(100)], 3200)
    cases['mix100'] = ([line for i in range(33) for line in (
        f'execute if block {i % 16} 100 1 stone run scoreboard players add #q mb 1',
        'execute store result score #q mb run data get entity @e[type=pig,tag=herd,limit=1] Pos[0]',
        f'setblock {i % 16} 101 2 {"stone" if i % 2 else "dirt"}')], 8)
    for name, (body, x) in cases.items():
        case(name, body, x)
    write('load', ['scoreboard objectives add mb dummy', 'scoreboard players set #t mb 0', 'scoreboard players set #6 mb 6', f'scoreboard players set #n mb {len(cases)}',
                   'forceload add 0 0 31 31', 'forceload add 3200 3200 3215 3215', 'gamerule commandBlockOutput false'])
    write('herd', [f'summon pig {4 + i % 4} 105 {4 + i // 4} {{Tags:["herd"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b}}' for i in range(10)])
    write('tick', ['scoreboard players add #t mb 1', 'execute if score #t mb matches 80 run function mb:herd', 'scoreboard players operation #m mb = #t mb',
                   'scoreboard players operation #m mb %= #6 mb', 'scoreboard players operation #c mb = #t mb', 'scoreboard players operation #c mb /= #6 mb',
                   'scoreboard players operation #c mb %= #n mb']
          + [f'execute if score #t mb matches 100.. if score #m mb matches 0 if score #c mb matches {i} run function mb:s/{n}' for i, n in enumerate(cases)])
    write('mobs', [f'summon villager {o + 1 + i % n} -60 {o + 1 + i // n % n} {{PersistenceRequired:1b}}' for o, n in ((0, 30), (3200, 15)) for i in range(400)])
    tag('tick', ['mb:tick'])


def packs(command_blocks):
    setup = []
    for o in (0, 3200):
        setup += [f'fill {o} 90 {o} {o + 47} 90 {o + 47} stone', f'summon cow {o + 20} 91 {o + 20} {{Age:-2000000,Tags:["clock{o}"],PersistenceRequired:1b}}']
        setup += [f'summon armor_stand {o + 4 + i * 3} 91 {o + 4} {{Tags:["spin"],NoGravity:1b}}' for i in range(10)]
        setup += [f'summon marker {o + 4 + i * 3} 91 {o + 8} {{Tags:["mk"]}}' for i in range(10)]
        for i in range(50 if command_blocks else 0):
            c = [f'setblock {o + i % 16} 95 {o + i // 16 + 20} stone', 'execute as @e[type=armor_stand,tag=spin] at @s run tp @s ~ ~ ~ ~5 ~', 'scoreboard players add #z mb 1',
                 f'execute if block {o + i % 16} 90 {o + i // 16 + 20} stone run scoreboard players add #y mb 1', 'function mb:p/score'][i % 5]
            setup.append(f'setblock {o + i % 16 * 2} 92 {o + 30 + i // 16 * 2} repeating_command_block{{auto:1b,Command:"{c}"}}')
    write('setup', setup)
    write('load', ['scoreboard objectives add mb dummy', 'forceload add 0 0 47 47', 'forceload add 3200 3200 3247 3247', 'gamerule commandBlockOutput false',
                   'gamerule doMobSpawning false', 'schedule function mb:setup 60t'])
    write('mobs', [f'summon villager {o + 2 + i % 22 * 2} 91 {o + 2 + i // 22 * 2} {{PersistenceRequired:1b}}' for o in (0, 3200) for i in range(400)])
    write('p/spin', ['execute as @e[type=armor_stand,tag=spin] at @s run tp @s ~ ~ ~ ~5 ~'])
    write('p/items', ['execute as @e[type=marker,tag=mk] at @s if block ~ ~-1 ~ stone run scoreboard players add @s mb 1',
                      'execute as @e[type=marker,tag=mk] at @s run particle flame ~ ~1 ~', 'kill @e[type=item,tag=trash]'])
    write('p/score', ['scoreboard players add #a mb 1'] + ['scoreboard players operation #b mb += #a mb', 'execute if score #b mb matches 1000.. run scoreboard players set #b mb 0'] * 15)
    write('p/clock', ['execute store result score #t mb run time query gametime', 'scoreboard players set #20 mb 20', 'scoreboard players operation #t mb %= #20 mb',
                      'execute if score #t mb matches 0 run fill 10 91 40 14 93 44 stone', 'execute if score #t mb matches 10 run fill 10 91 40 14 93 44 air',
                      'setblock 3210 91 3240 redstone_block', 'setblock 3210 91 3240 stone'])
    write('p/near', ['execute at @e[type=armor_stand,tag=spin,limit=1] as @e[type=cow,distance=..64,limit=5,sort=nearest] run scoreboard players add @s mb 1',
                     'execute as @e[type=cow,limit=1] store result score @s mb run data get entity @s Pos[0]'])
    tag('tick', [] if command_blocks else ['mb:p/spin', 'mb:p/items', 'mb:p/score', 'mb:p/clock', 'mb:p/near'])


tag('load', ['mb:load'])
split() if mode == 'split' else packs(mode == 'cmdblock')
with open(root + '/pack.mcmeta', 'w') as f:
    json.dump({'pack': {'pack_format': 48, 'description': 'mb'}}, f)
