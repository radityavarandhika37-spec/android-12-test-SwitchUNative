#!/usr/bin/env python3
"""The built-in cheats database (SWITCHU): community Atmosphère cheats for the games SwitchUNative supports, bundled in the app.

Source: HamletDuFromage/switch-cheats-db (https://github.com/HamletDuFromage/switch-cheats-db), a daily mirror of GBAtemp's cheat
collection; the gameplay codes only (contents.zip; the 60fps / resolution / graphics codes are left out: they fight the host's own
frame pacing and resolution). All credit goes to the authors of the cheat codes. The database has no licence file, so its codes are
not kept in this repository: this script makes the app's asset at build time, and the app updates it from the same source
(CheatsDb.java).

    python3 switchu/cheats_db.py            # download the latest release, write android/app/src/main/assets/cheats_db.zip
    python3 switchu/cheats_db.py --report   # also list, per supported game, whether its registered builds have cheats

Some builds the database does not cover come from elsewhere (EXTRA below: one file, at a fixed commit of its author's repository), and this
repository adds cheats of its own (switchu/cheats/<title ID>/<build>.txt), put in front of the file of that build. extra.tsv names those
files with a checksum: the app keeps them through an update of the database.

The asset holds VERSION (the database's release date), titles.txt (the supported title IDs: the app keeps only these when it updates)
and <title ID>/<build>.txt, a build being the first 16 hex digits of the main NSO's build ID, as Atmosphère names cheat files.
"""
import argparse, glob, io, os, re, sys, urllib.parse, urllib.request, zipfile, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = 'https://github.com/HamletDuFromage/switch-cheats-db/releases/latest/download/'
OUT = os.path.join(ROOT, 'android', 'app', 'src', 'main', 'assets', 'cheats_db.zip')
CACHE = os.path.expanduser('~/pn/work/cheatsdb')
NAME = re.compile(r'(?:contents/)?([0-9A-Fa-f]{16})/cheats/([0-9A-Fa-f]{16})\.txt$')

OWN = os.path.join(ROOT, 'switchu', 'cheats')
# (title, build, file URL, cheats left out: the resolution ones, which the host sets itself)
EXTRA = [
    # Tears of the Kingdom 1.4.3, by Arch9SK7 and the authors named there. Its "Restore Code" words were compared with the game's program: all 64 equal
    ('0100F2C0115B6000', '277178B7DBA1B6D4', 'https://raw.githubusercontent.com/Arch9SK7/MyNXCheats/04090eb3f6d9d7297672d53628766fd60c591d48/'
     + urllib.parse.quote('The Legend Of Zelda Tears Of The Kingdom/0100F2C0115B6000/cheats/277178B7DBA1B6D4.txt'), re.compile(r'(Handheld|Docked) \d+p')),
]


def without(text, drop):
    """A cheat file without the cheats whose name drop finds"""
    out, keep = [], True
    for l in text.splitlines():
        if re.match(r'[\[{]', l.strip()):
            keep = not drop.search(l)
        if keep:
            out.append(l.rstrip())
    return '\n'.join(out) + '\n'


def with_own(text, own):
    """own in front of the first cheat of text, behind its title line (the one with BID=)"""
    lines = text.splitlines()
    at = next((i + 1 for i, l in enumerate(lines) if 'BID=' in l), 0)
    return '\n'.join(lines[:at] + ([''] if at else []) + own.strip().splitlines() + [''] + lines[at:]).rstrip() + '\n'


def supported():
    """The title IDs of peanuts/release-titles.txt (the games the app lists as supported)"""
    with open(os.path.join(ROOT, 'peanuts', 'release-titles.txt')) as f:
        return sorted({l.split()[0].upper() for l in f if l.strip() and not l.startswith('#')})


def fetch(name, refresh, url=None):
    os.makedirs(CACHE, exist_ok=True)
    path = os.path.join(CACHE, name)
    if refresh or not os.path.exists(path):
        req = urllib.request.Request(url or SRC + name, headers={'User-Agent': 'switchunative-build'})
        with urllib.request.urlopen(req, timeout=120) as r, open(path + '.part', 'wb') as f:
            f.write(r.read())
        os.replace(path + '.part', path)
    with open(path, 'rb') as f:
        return f.read()


def registered_builds(tid):
    """The first 16 hex digits of every main build the game's profile registers (game.tsv build rows)"""
    out = set()
    p = os.path.join(ROOT, 'dm', 'games', tid, 'game.tsv')
    if os.path.exists(p):
        for l in open(p, encoding='utf-8'):
            if l.startswith('build\t'):
                for m in re.finditer(r'main=([0-9a-fA-F]{16})', l):
                    out.add(m.group(1).upper())
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--cached', action='store_true', help='use the last download instead of the latest release')
    ap.add_argument('--report', action='store_true')
    a = ap.parse_args()
    version = fetch('VERSION', not a.cached).decode().strip()
    src = zipfile.ZipFile(io.BytesIO(fetch('contents.zip', not a.cached)))
    sup = supported()
    files = {}
    for n in src.namelist():
        m = NAME.match(n)
        if m and m.group(1).upper() in sup:
            files[(m.group(1).upper(), m.group(2).upper())] = src.read(n)
    extra = set()
    for tid, bid, url, drop in EXTRA:
        if tid in sup and (tid, bid) not in files:
            files[(tid, bid)] = without(fetch(bid + '.txt', not a.cached, url).decode('utf-8', 'replace'), drop).encode()
            extra.add((tid, bid))
    for p in sorted(glob.glob(os.path.join(OWN, '*', '*.txt'))):
        tid, bid = os.path.basename(os.path.dirname(p)), os.path.basename(p)[:-4]
        with open(p, encoding='utf-8') as f:
            files[(tid, bid)] = with_own(files.get((tid, bid), b'').decode('utf-8', 'replace'), f.read()).encode()
        extra.add((tid, bid))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with zipfile.ZipFile(OUT + '.part', 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('VERSION', version + '\n')
        z.writestr('titles.txt', ''.join(t + '\n' for t in sup))
        z.writestr('extra.tsv', ''.join(f'{t}\t{b}\t{zlib.crc32(files[(t, b)]):08x}\n' for t, b in sorted(extra)))
        for (tid, bid), data in sorted(files.items()):
            z.writestr(f'{tid}/{bid}.txt', data)
    os.replace(OUT + '.part', OUT)
    titles = {t for t, _ in files}
    matched = sum(1 for t in sup if registered_builds(t) & {b for tt, b in files if tt == t})
    print(f'cheats database {version}: {len(files)} cheat files for {len(titles)} of {len(sup)} supported games '
          f'({matched} with a file for a build their profile registers), {os.path.getsize(OUT)} bytes -> {os.path.relpath(OUT, ROOT)}')
    if a.report:
        for t in sup:
            have = sorted(b for tt, b in files if tt == t); reg = registered_builds(t)
            print(f'{t}\t{len(have)} files\t{"match" if reg & set(have) else "-"}')


if __name__ == '__main__':
    sys.exit(main())
