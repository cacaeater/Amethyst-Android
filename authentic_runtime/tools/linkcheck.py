import sys, struct, zipfile, os
sys.path.insert(0, os.path.dirname(__file__))
from cprefs import refs, parse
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
classes_dir, game_jar = sys.argv[1], sys.argv[2]
db = {}
for root, _, files in os.walk(classes_dir):
    for f in files:
        if f.endswith('.class'):
            p = os.path.join(root, f); name = os.path.relpath(p, classes_dir)[:-6].replace(os.sep, '/')
            db[name] = members(open(p,'rb').read())
allr = set()
with zipfile.ZipFile(game_jar) as z:
    for n in z.namelist():
        if n.endswith('.class'): allr |= refs(z.read(n), 'betacompat/')
leftover = set()
with zipfile.ZipFile(game_jar) as z:
    for n in z.namelist():
        if n.endswith('.class'): leftover |= refs(z.read(n), 'org/lwjgl/')
bad = 0
JAVA_INHERITED = {('getMessage','()Ljava/lang/String;'), ('printStackTrace','()V')}
for kind, cls, name, desc in sorted(allr):
    if cls not in db: print('MISSING CLASS', cls); bad += 1; continue
    if kind == 'C': continue
    c = db[cls]; table = c['F' if kind == 'F' else 'M']
    if (name, desc) in table: continue
    if kind == 'M' and (name, desc) in JAVA_INHERITED and c['super'].startswith('java/'): continue
    print('MISSING', kind, cls, name, desc); bad += 1
print('refs checked:', len(allr), 'problems:', bad, 'leftover org/lwjgl refs:', len(leftover))
