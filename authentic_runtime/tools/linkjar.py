import sys, os, zipfile
sys.path.insert(0, os.path.dirname(__file__))
from cprefs import refs
from linkcheck_lib import members
classes_dir, prefix, jars = sys.argv[1], sys.argv[2], sys.argv[3:]
db = {}
for j in jars:
    with zipfile.ZipFile(j) as z:
        for n in z.namelist():
            if n.endswith('.class') and not n.startswith('META-INF'):
                db.setdefault(n[:-6], members(z.read(n)))
allr = set()
for root, _, fs in os.walk(classes_dir):
    for f in fs:
        if f.endswith('.class'): allr |= refs(open(os.path.join(root, f), 'rb').read(), prefix)
def find(cls, kind, name, desc):
    while cls in db:
        if (name, desc) in db[cls][kind]: return True
        cls = db[cls]['super']
    return False
bad = 0
for kind, cls, name, desc in sorted(allr):
    if cls not in db: print('MISSING CLASS', cls); bad += 1; continue
    if kind == 'C': continue
    if not find(cls, 'F' if kind == 'F' else 'M', name, desc):
        # interface callbacks: functional interface methods are on the I-type
        print('MISSING', kind, cls, name, desc); bad += 1
print('refs checked:', len(allr), 'problems:', bad)
