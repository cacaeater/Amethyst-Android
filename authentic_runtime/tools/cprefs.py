import sys, struct, zipfile
def parse(data):
    off = 10; n = struct.unpack('>H', data[8:10])[0]; cp = [None]*n; i = 1
    while i < n:
        t = data[off]; off += 1
        if t == 1:
            l = struct.unpack('>H', data[off:off+2])[0]; cp[i] = (1, data[off+2:off+2+l].decode('utf8','replace')); off += 2+l
        elif t in (3,4): cp[i]=(t,); off += 4
        elif t in (5,6): cp[i]=(t,); off += 8; i += 1
        elif t in (7,8,16,19,20): cp[i]=(t, struct.unpack('>H', data[off:off+2])[0]); off += 2
        elif t in (9,10,11,12,17,18): cp[i]=(t,)+struct.unpack('>HH', data[off:off+4]); off += 4
        elif t == 15: cp[i]=(t,); off += 3
        else: raise Exception('tag %d'%t)
        i += 1
    return cp
def refs(data, prefix):
    cp = parse(data); u = lambda k: cp[k][1]
    out = set()
    for e in cp:
        if e and e[0] in (9,10,11):
            cls = u(cp[e[1]][1]); nt = cp[e[2]]
            if cls.startswith(prefix):
                out.add(({9:'F',10:'M',11:'I'}[e[0]], cls, u(nt[1]), u(nt[2])))
        if e and e[0] == 7 and u(e[1]).startswith(prefix):
            out.add(('C', u(e[1]), '', ''))
    return out
if __name__ == '__main__':
    jar, prefix = sys.argv[1], sys.argv[2]
    allr = set()
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            if n.endswith('.class'): allr |= refs(z.read(n), prefix)
    for r in sorted(allr, key=lambda r:(r[1], r[0], r[2], r[3])): print(*r)
