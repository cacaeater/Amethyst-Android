import struct
from cprefs import parse
def members(data):
    cp = parse(data); u = lambda k: cp[k][1]
    off = 10; n = struct.unpack('>H', data[8:10])[0]; i = 1
    # skip CP to find access/this/super
    while i < n:
        t = data[off]; off += 1
        if t == 1: l = struct.unpack('>H', data[off:off+2])[0]; off += 2+l
        elif t in (3,4): off += 4
        elif t in (5,6): off += 8; i += 1
        elif t in (7,8,16,19,20): off += 2
        elif t in (9,10,11,12,17,18): off += 4
        elif t == 15: off += 3
        i += 1
    acc, this, sup = struct.unpack('>HHH', data[off:off+6]); off += 6
    ni = struct.unpack('>H', data[off:off+2])[0]; off += 2 + 2*ni
    out = {'super': u(cp[sup][1]) if sup else None, 'F': {}, 'M': {}}
    for kind in ('F','M'):
        cnt = struct.unpack('>H', data[off:off+2])[0]; off += 2
        for _ in range(cnt):
            a, nm, ds, ac = struct.unpack('>HHHH', data[off:off+8]); off += 8
            for _ in range(ac):
                l = struct.unpack('>I', data[off+2:off+6])[0]; off += 6 + l
            out[kind][(u(nm), u(ds))] = a
    return out
