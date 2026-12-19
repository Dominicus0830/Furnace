# 최소 bspatch(jbsdiff BSDIFF40 + bzip2 블록)
import sys, bz2, struct, io
def off(b):
    v = int.from_bytes(b, 'little')
    if v & (1<<63): v = -(v & ~(1<<63))
    return v
old = open(sys.argv[1],'rb').read(); p = open(sys.argv[2],'rb').read()
assert p[:8] == b'BSDIFF40', p[:8]
cl, dl, nl = off(p[8:16]), off(p[16:24]), off(p[24:32])
ctrl = bz2.decompress(p[32:32+cl]); diff = bz2.decompress(p[32+cl:32+cl+dl]); extra = bz2.decompress(p[32+cl+dl:])
out = bytearray(nl); op=0; np_=0; ci=0; di=0; ei=0
while np_ < nl:
    x, y, z = off(ctrl[ci:ci+8]), off(ctrl[ci+8:ci+16]), off(ctrl[ci+16:ci+24]); ci += 24
    d = diff[di:di+x]; di += x
    o = old[op:op+x]
    out[np_:np_+x] = bytes((a+b)&255 for a,b in zip(d, o.ljust(x, b'\0')))
    np_ += x; op += x
    out[np_:np_+y] = extra[ei:ei+y]; ei += y; np_ += y; op += z
open(sys.argv[3],'wb').write(out)
