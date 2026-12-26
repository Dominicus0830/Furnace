#!/usr/bin/env python3
"""바닐라 실서버의 .mca 청크 하나를 featurespill 정답 파일로 쓰고, 그때 기록한 장식 순서를 찍는다(README.md).

  BLOCKS_JSON=<reports/blocks.json> python3 -I mca2fixture.py <시드> <청크 x> <청크 z> <서버 폴더> <정답 파일>
"""
import json
import os
import re
import struct
import sys
import zlib

BLOCKS = 384 * 256
MIN_SECTION = -4
SCALARS = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}


class Nbt:
    def __init__(self, data):
        self.data, self.pos = data, 0

    def take(self, fmt):
        value = struct.unpack_from(fmt, self.data, self.pos)
        self.pos += struct.calcsize(fmt)
        return value

    def text(self):
        size, = self.take(">H")
        self.pos += size
        return self.data[self.pos - size:self.pos].decode()

    def value(self, kind):
        if kind in SCALARS:
            return self.take(SCALARS[kind])[0]
        if kind == 8:
            return self.text()
        if kind == 9:
            inner, size = self.take(">bi")
            return [self.value(inner) for _ in range(size)]
        if kind == 10:
            out = {}
            while (inner := self.take(">b")[0]) != 0:
                name = self.text()
                out[name] = self.value(inner)
            return out
        size, = self.take(">i")                                  # 7 바이트·11 정수·12 롱 배열
        return self.take(f">{size}{ {7: 'b', 11: 'i', 12: 'q'}[kind]}")

    def root(self):
        self.take(">b")
        self.text()
        return self.value(10)


def read_chunk(server, cx, cz):
    with open(os.path.join(server, "world/region", f"r.{cx >> 5}.{cz >> 5}.mca"), "rb") as f:
        region = f.read()
    head = 4 * ((cx & 31) + (cz & 31) * 32)
    start = int.from_bytes(region[head:head + 3], "big") * 4096
    size = struct.unpack_from(">I", region, start)[0]
    return Nbt(zlib.decompress(region[start + 5:start + 4 + size])).root()


def key(name, props):
    return name, tuple(sorted(props.items()))


def state_ids(chunk, ids):
    grid = [0] * BLOCKS
    for section in chunk["sections"]:
        base = (section["Y"] - MIN_SECTION) * 4096
        if "block_states" not in section or not 0 <= base < BLOCKS:
            continue
        palette = [ids[key(e["Name"], e.get("Properties", {}))] for e in section["block_states"]["palette"]]
        words = section["block_states"].get("data")
        bits = max(4, (len(palette) - 1).bit_length())
        per_word = 64 // bits
        for i in range(4096):
            grid[base + i] = palette[words[i // per_word] >> bits * (i % per_word) & (1 << bits) - 1] if words else palette[0]
    return grid


def main():
    seed, cx, cz = map(int, sys.argv[1:4])
    server, target = sys.argv[4:6]
    with open(os.environ["BLOCKS_JSON"], encoding="utf-8") as f:
        ids = {key(name, s.get("properties", {})): s["id"] for name, block in json.load(f).items() for s in block["states"]}
    chunk = read_chunk(server, cx, cz)
    if chunk["Status"] != "minecraft:full":
        sys.exit(f"청크가 다 만들어지지 않았다: {chunk['Status']}")
    with open(target, "rb") as f:
        old = f.read()
    if struct.unpack("<qii", old[4:20]) != (seed, cx, cz):
        sys.exit("정답 파일의 시드·좌표가 다르다")
    grid = state_ids(chunk, ids)
    print("전 정답과 다른 칸:", sum(a != b for a, b in zip(struct.unpack(f"<{BLOCKS}H", old[20:]), grid)))
    with open(target, "wb") as f:
        f.write(old[:20] + struct.pack(f"<{BLOCKS}H", *grid))
    order = []
    with open(os.path.join(server, "deco.txt"), encoding="utf-8") as f:
        for line in f:
            if "minecraft:overworld" in line:
                x, z = map(int, re.search(r"\[(-?\d+), (-?\d+)]$", line.strip()).groups())
                if abs(x - cx) <= 3 and abs(z - cz) <= 3:
                    order.append(f"{x}, {z}")
    print("장식 순서:", ", ".join(order))


if __name__ == "__main__":
    main()
