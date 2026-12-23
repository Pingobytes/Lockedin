#!/usr/bin/env python3
"""Makes app/src/main/assets/atlas.txt from two files:
  countries-110m.json (world-atlas; the borders are Natural Earth, public domain)
  countries.min.json  (countries-list: capital and continent)
Use: python3 -I tools/atlas.py countries-110m.json countries.min.json app/src/main/assets/atlas.txt

Line 1: the lines between countries. One line = a list of points, each point is the step from the last one, in 1/20 degree.
Other lines: code|name|capital|region|rings. A ring is a list of numbers of lines, "~" = from the end to the start. "@lon,lat" = a dot."""
import json, sys

topo = json.load(open(sys.argv[1])); info = json.load(open(sys.argv[2]))
K = 20
NAMES = {'W. Sahara': 'EH', 'United States of America': 'US', 'Dem. Rep. Congo': 'CD', 'Dominican Rep.': 'DO', 'Falkland Is.': 'FK', 'Timor-Leste': 'TL',
         "Côte d'Ivoire": 'CI', 'Central African Rep.': 'CF', 'Congo': 'CG', 'Eq. Guinea': 'GQ', 'eSwatini': 'SZ', 'Turkey': 'TR', 'Solomon Is.': 'SB', 'N. Cyprus': 'CY',
         'Somaliland': 'SO', 'Bosnia and Herz.': 'BA', 'Macedonia': 'MK', 'S. Sudan': 'SS'}
SKIP = {'Antarctica', 'Fr. S. Antarctic Lands'}
SHOW = {'TR': 'Turkey', 'CD': 'DR Congo', 'CG': 'Republic of the Congo', 'TL': 'Timor-Leste', 'CV': 'Cape Verde', 'ST': 'São Tomé and Príncipe', 'US': 'United States', 'MM': 'Myanmar', 'CZ': 'Czechia'}
CAPITAL = {'US': 'Washington, D.C.', 'SZ': 'Mbabane', 'KI': 'Tarawa', 'SM': 'San Marino', 'GQ': '', 'IL': '', 'PS': '', 'KZ': 'Astana', 'BI': 'Gitega', 'LK': 'Sri Jayawardenepura Kotte', 'BO': 'Sucre', 'BN': 'Bandar Seri Begawan',
           'NL': 'Amsterdam', 'ZA': 'Pretoria', 'UA': 'Kyiv', 'MD': 'Chișinău', 'AG': "St John's", 'GD': "St George's", 'TO': 'Nukuʻalofa', 'MN': 'Ulaanbaatar'}
REGION = {'AF': 'af', 'AS': 'as', 'EU': 'eu', 'NA': 'na', 'SA': 'sa', 'OC': 'oc'}
MOVE = {'CY': 'eu', 'TL': 'as', 'EG': 'af', 'RU': 'eu', 'TR': 'as', 'GE': 'as', 'AM': 'as', 'AZ': 'as'}
OWNER = {'GL': 'A part of Denmark', 'PR': 'A part of the United States', 'NC': 'A part of France', 'FK': 'A British territory. Argentina claims it', 'EH': 'An area that is in dispute'}
DOTS = {'AD': (1.52, 42.51), 'AG': (-61.8, 17.1), 'BB': (-59.55, 13.18), 'BH': (50.55, 26.07), 'CV': (-23.6, 15.1), 'DM': (-61.36, 15.42), 'FM': (158.2, 6.9), 'GD': (-61.68, 12.11), 'KI': (173.0, 1.4),
        'KM': (43.3, -11.7), 'KN': (-62.75, 17.33), 'LC': (-60.98, 13.9), 'LI': (9.55, 47.16), 'MC': (7.42, 43.74), 'MH': (171.2, 7.1), 'MT': (14.4, 35.9), 'MU': (57.55, -20.28), 'MV': (73.5, 4.2),
        'NR': (166.93, -0.53), 'PW': (134.55, 7.45), 'SC': (55.45, -4.65), 'SG': (103.82, 1.35), 'SM': (12.46, 43.94), 'ST': (6.6, 0.25), 'TO': (-175.2, -21.2), 'TV': (179.2, -8.52), 'VA': (12.45, 41.9),
        'VC': (-61.2, 13.25), 'WS': (-172.1, -13.8)}

sx, sy = topo['transform']['scale']; tx, ty = topo['transform']['translate']
arcs = []
for a in topo['arcs']:
    x = y = 0; out = []
    for dx, dy in a:
        x += dx; y += dy
        p = (round((x * sx + tx) * K), round((y * sy + ty) * K))
        if not out or out[-1] != p: out.append(p)
    arcs.append(out)

code = {v['name']: k for k, v in info.items()}
rings = {}
for g in topo['objects']['countries']['geometries']:
    n = g['properties']['name']
    if n in SKIP: continue
    c = NAMES.get(n) or code[n]
    parts = g['arcs'] if g['type'] == 'MultiPolygon' else [g['arcs']]
    rings.setdefault(c, []).extend(r for p in parts for r in p)

def ends(i): a = arcs[i if i >= 0 else ~i]; return (a[0], a[-1]) if i >= 0 else (a[-1], a[0])
def join(rs):
    """Two areas become one: the lines between them go away, and the rest is put together again."""
    all_ = [i for r in rs for i in r]
    left = [i for i in all_ if ~i not in all_]; out = []
    while left:
        r = [left.pop(0)]
        while ends(r[-1])[1] != ends(r[0])[0]:
            k = next(j for j in left if ends(j)[0] == ends(r[-1])[1]); left.remove(k); r.append(k)
        out.append(r)
    return out
for c in ('CY', 'SO'): rings[c] = join(rings[c])
# Natural Earth draws Crimea as a part of Russia. The UN and most countries count it as Ukraine.
def inside(r, w, s_, e, n): return all(w * K <= x <= e * K and s_ * K <= y <= n * K for i in r for x, y in arcs[i if i >= 0 else ~i])
crimea = [r for r in rings['RU'] if inside(r, 32, 44, 37, 47)]; print('Crimea', crimea)
rings['RU'] = [r for r in rings['RU'] if r not in crimea]; rings['UA'] = join(rings['UA'] + crimea)

# An island that has no area any more after the rounding goes away.
def corners(r): return len({p for i in r for p in arcs[i if i >= 0 else ~i]})
for c in rings: rings[c] = [r for r in rings[c] if corners(r) >= 3]

used = sorted({i if i >= 0 else ~i for rs in rings.values() for r in rs for i in r})
new = {o: n for n, o in enumerate(used)}
def num(n):
    n = n << 1 if n >= 0 else ~(n << 1); s = ''
    while n >= 32: s += chr((32 | n & 31) + 40); n >>= 5
    return s + chr(n + 40)   # "(" to "g": no space, no quote, no line end
def line(a):
    s = ''; x = y = 0
    for p in a: s += num(p[0] - x) + num(p[1] - y); x, y = p
    return s
def ring(r): return ','.join(('' if i >= 0 else '~') + str(new[i if i >= 0 else ~i]) for i in r)

rows = []
for c in set(rings) | set(DOTS):
    v = info[c] if c in info else {'name': 'Kosovo', 'capital': 'Pristina', 'continent': 'EU'}
    name = SHOW.get(c, v['name']); cap = CAPITAL.get(c, v['capital'])
    if c in OWNER: cap = '!' + OWNER[c]
    where = MOVE.get(c, REGION[v['continent']])
    shape = '@%s,%s' % DOTS[c] if c in DOTS else ';'.join(ring(r) for r in rings[c])
    rows.append('|'.join((c, name, cap, where, shape)))
rows.sort(key=lambda r: r.split('|')[1])
open(sys.argv[3], 'w').write(' '.join(line(arcs[i]) for i in used) + '\n' + '\n'.join(rows) + '\n')
from collections import Counter
print(len(rows), 'areas', Counter(r.split('|')[3] for r in rows), sum(len(arcs[i]) for i in used), 'points')
