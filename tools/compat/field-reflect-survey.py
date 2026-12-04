#!/usr/bin/env python3
# 필드 리다이렉트 리플렉션 길 조사(설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4.4 권장, PR D, 2026-12-04).
# 플러그인 jar 의 클래스 상수 풀만 읽어(바이트코드를 실행·디컴파일하지 않는다) 리다이렉트 필드에 닿을 수 있는 리플렉션 길을 센다:
#   - 걸개가 받는 길: Field.get*/set*, Lookup.findGetter/findSetter/unreflectGetter/unreflectSetter
#   - 거절하는 길: Lookup.findVarHandle/unreflectVarHandle
#   - 걸개가 닿지 않는 길: Unsafe.objectFieldOffset·Unsafe 필드 읽기/쓰기, Field::get* 메서드 참조(핸들 상수)
# 그리고 같은 클래스 상수 풀에 리다이렉트 필드 이름(문자열·필드 참조)이 있는지 — "그 필드에 쓰일 수 있는 자리"(같은 클래스에 둘 다 있을 때만 셈, 가정: 이름이
# 다른 클래스에서 건너오는 범용 도우미는 이름 열에 안 잡힌다).
#
# 사용: python3 -I field-reflect-survey.py <jar 폴더> [필드 이름 ...]   (기본 이름: hurtTime hurtDuration hurtMarked — Spigot 이름도 함께 주면 좋다)
# 결과: 표준 출력에 마크다운 표(플러그인별 개수 + 합계). jar 는 저장소에 넣지 않는다.
import os
import struct
import sys
import zipfile

HOOKED = {
    ('java/lang/reflect/Field', n) for n in (
        'get', 'getBoolean', 'getByte', 'getChar', 'getShort', 'getInt', 'getLong', 'getFloat', 'getDouble',
        'set', 'setBoolean', 'setByte', 'setChar', 'setShort', 'setInt', 'setFloat')
} | {('java/lang/invoke/MethodHandles$Lookup', n) for n in ('findGetter', 'findSetter', 'unreflectGetter', 'unreflectSetter')}
WIDE_SETS = {('java/lang/reflect/Field', n) for n in ('setLong', 'setDouble')}
REFUSED = {('java/lang/invoke/MethodHandles$Lookup', n) for n in ('findVarHandle', 'unreflectVarHandle')}
UNSAFE_CLASSES = {'sun/misc/Unsafe', 'jdk/internal/misc/Unsafe'}
UNSAFE_NAMES = {'objectFieldOffset', 'getInt', 'putInt', 'getBoolean', 'putBoolean', 'getIntVolatile', 'putIntVolatile', 'compareAndSwapInt', 'getAndSetInt'}


def constant_pool(b):
    """(메서드 참조 (클래스, 이름) 집합, 문자열·필드 이름 집합, 메서드 핸들이 가리키는 (클래스, 이름) 집합)."""
    if b[:4] != b'\xca\xfe\xba\xbe':
        return set(), set(), set()
    n = struct.unpack('>H', b[8:10])[0]
    i, k = 10, 1
    utf, cls, nat, refs, strings, handles = {}, {}, {}, [], [], []
    while k < n:
        t = b[i]
        if t == 1:
            ln = struct.unpack('>H', b[i + 1:i + 3])[0]
            utf[k] = b[i + 3:i + 3 + ln].decode('utf-8', 'replace')
            i += 3 + ln
        elif t in (3, 4):
            i += 5
        elif t in (5, 6):
            i += 9
            k += 1
        elif t == 7:
            cls[k] = struct.unpack('>H', b[i + 1:i + 3])[0]
            i += 3
        elif t == 8:
            strings.append(struct.unpack('>H', b[i + 1:i + 3])[0])
            i += 3
        elif t in (9, 10, 11):
            c, nt = struct.unpack('>HH', b[i + 1:i + 5])
            refs.append((t, k, c, nt))
            i += 5
        elif t == 12:
            nat[k] = struct.unpack('>HH', b[i + 1:i + 5])
            i += 5
        elif t == 15:
            kind, ref = struct.unpack('>BH', b[i + 1:i + 4])
            handles.append(ref)
            i += 4
        elif t == 16 or t == 19 or t == 20:
            i += 3
        elif t in (17, 18):
            i += 5
        else:
            return set(), set(), set()
        k += 1
    methods, names, by_index = set(), set(), {}
    for t, idx, c, nt in refs:
        owner = utf.get(cls.get(c), '')
        name = utf.get(nat.get(nt, (0, 0))[0], '')
        by_index[idx] = (owner, name)
        if t == 9:
            names.add(name)
        else:
            methods.add((owner, name))
    for s in strings:
        names.add(utf.get(s, ''))
    handled = {by_index[r] for r in handles if r in by_index}
    return methods, names, handled


def read_entry(z, name):
    """항목 바이트. 겹친 항목 검사("Overlapped entries", Python 3.12+ — 일부 shade·재압축 jar)에 걸리면 그 검사만 끄고 다시 읽는다(JVM·jar 도구는 읽는다)."""
    try:
        return z.read(name)
    except zipfile.BadZipFile as ex:
        if 'Overlapped' not in str(ex):
            raise
        info = z.getinfo(name)
        if hasattr(info, '_end_offset'):
            info._end_offset = None
        return z.read(info)


def survey(jar, fields):
    row = dict(hooked=0, wide=0, refused=0, unsafe=0, mref=0, risky_unsafe=0, risky_refused=0, risky_mref=0, classes=0, unread=0)
    try:
        z = zipfile.ZipFile(jar)
    except Exception:   # 망가진 jar 하나로 전체를 멈추지 않는다
        return None
    with z:
        for e in z.namelist():
            if not e.endswith('.class') or e.startswith('META-INF/versions/'):
                continue
            try:
                # zipfile 은 겹친 항목(일부 shade jar — "Overlapped entries")을 거부한다. 그 항목만 세고 넘어간다(JVM 은 읽는다 — 셈이 그만큼 적을 수 있다)
                data = read_entry(z, e)
                methods, names, handled = constant_pool(data)
            except Exception:
                row['unread'] += 1
                continue
            row['classes'] += 1
            named = bool(fields & names)
            h = len(methods & HOOKED)
            w = len(methods & WIDE_SETS)
            r = len(methods & REFUSED)
            u = sum(1 for o, n in methods if o in UNSAFE_CLASSES and n in UNSAFE_NAMES)
            m = len(handled & (HOOKED | WIDE_SETS))
            row['hooked'] += h > 0
            row['wide'] += w > 0
            row['refused'] += r > 0
            row['unsafe'] += u > 0
            row['mref'] += m > 0
            if named:
                row['risky_unsafe'] += u > 0
                row['risky_refused'] += r > 0
                row['risky_mref'] += m > 0
    return row


def main(root, fields):
    jars = sorted(f for f in os.listdir(root) if f.endswith('.jar'))
    cols = ['classes', 'hooked', 'wide', 'refused', 'unsafe', 'mref', 'risky_unsafe', 'risky_refused', 'risky_mref', 'unread']
    print('| 플러그인 | 클래스 | 걸개 길 | setLong·setDouble | VarHandle(거절) | Unsafe | Field::get* 참조 | 이름+Unsafe | 이름+VarHandle | 이름+참조 | 못 읽은 항목 |')
    print('|---|' + '---:|' * len(cols))
    total = {c: 0 for c in cols}
    with_any = {c: 0 for c in cols}
    for j in jars:
        row = survey(os.path.join(root, j), fields)
        if row is None:
            print(f'| {j} | (읽을 수 없음) |' + ' |' * (len(cols) - 1))
            continue
        for c in cols:
            total[c] += row[c]
            with_any[c] += row[c] > 0
        print(f'| {j} | ' + ' | '.join(str(row[c]) for c in cols) + ' |')
    print('| **합계(클래스 수)** | ' + ' | '.join(str(total[c]) for c in cols) + ' |')
    print('| **그 길이 있는 플러그인 수** | ' + ' | '.join(str(with_any[c]) for c in cols) + ' |')
    print(f'\n표본 {len(jars)}개 jar, 필드 이름 {sorted(fields)}. 셈은 "그 참조가 상수 풀에 있는 클래스 수"(호출 횟수 아님).')


if __name__ == '__main__':
    if len(sys.argv) < 2:
        print(__doc__ or 'usage: field-reflect-survey.py <jar folder> [field names...]')
        sys.exit(2)
    main(sys.argv[1], set(sys.argv[2:]) or {'hurtTime', 'hurtDuration', 'hurtMarked'})
