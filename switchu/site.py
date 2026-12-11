#!/usr/bin/env python3
"""SwitchUNative's site (GitHub Pages): site/index.html with its {{…}} fields filled from the repository, the compatibility page (switchu/compat.py)
under compat/, and the README's pictures under media/. .github/workflows/site.yml runs it on every push to main that touches what it reads.

    python3 switchu/site.py <out folder>      # e.g. _site; open <out>/index.html to look at it
"""
import html
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import compat  # noqa: E402

ROOT = compat.ROOT
REPO = compat.OURS
RELEASE = REPO + "/releases"   # newest first, pre-releases too


def card(g):
    """A game SwitchUNative added: its icon (Nlib by title ID), name, what was done, how it plays"""
    tags = []
    if g["status"] == "playable":
        tags.append('<span class="pill good">Plays</span>')
    else:
        tags.append('<span class="pill">In progress</span>')
    if g["fps"] >= 90:
        tags.append('<span class="pill acc">Up to %d fps</span>' % g["fps"])
    elif g["fps"]:
        tags.append('<span class="pill">%d fps</span>' % g["fps"])
    tweak = g["tweak"]
    if len(tweak) > 150:
        tweak = tweak[:147].rsplit(" ", 1)[0] + "…"
    return ('      <a class="game" href="%s"><div class="ic" style="background-image:url(\'https://api.nlib.cc/nx/%s/icon/256/256\')">%s</div>'
            '<div><h3>%s</h3><p>%s</p>%s</div></a>') % (html.escape(g["notes"]), g["id"], html.escape(g["name"][:1]), html.escape(g["name"]), html.escape(tweak), "".join(tags))


def strip(games):
    """Two rows of game icons that slide past; each row is written twice so the loop has no seam"""
    games = [g for g in games if g["id"].upper().endswith("000")]  # sub-titles have no icon of their own
    rows = [games[0::2], games[1::2]]
    out = []
    for r in rows:
        tiles = "".join('<div class="t" style="background-image:url(\'https://api.nlib.cc/nx/%s/icon/256/256\')" title="%s"></div>' % (g["id"], html.escape(g["name"])) for g in r)
        out.append('    <div class="row">%s%s</div>' % (tiles, tiles))
    return "\n".join(out)


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    out = sys.argv[1]
    data = compat.build()
    games = data["games"]
    ours = [g for g in games if g["ours"]]
    ours.sort(key=lambda g: (g["status"] != "playable", g["name"].lower()))
    fields = {
        "{{APP}}": data.get("app", ""), "{{SU}}": open(os.path.join(ROOT, "switchu", "VERSION"), encoding="utf-8").read().strip(), "{{REPO}}": REPO, "{{RELEASE}}": RELEASE, "{{UPDATED}}": data["generated"],
        "{{PLAYABLE}}": str(sum(1 for g in games if g["status"] == "playable")), "{{TOTAL}}": str(len(games)),
        "{{OURS}}": str(len(ours)), "{{OURS_CARDS}}": "\n".join(card(g) for g in ours),
        "{{STRIP}}": strip([g for g in games if g["status"] == "playable"]),
    }
    page = open(os.path.join(ROOT, "site", "index.html"), encoding="utf-8").read()
    for k, v in fields.items():
        page = page.replace(k, v)
    if "{{" in page:
        sys.exit("site/index.html: a field is left unfilled: " + page[page.index("{{"):page.index("{{") + 30])
    if os.path.isdir(out):
        shutil.rmtree(out)
    os.makedirs(os.path.join(out, "compat"))
    open(os.path.join(out, "index.html"), "w", encoding="utf-8").write(page)
    open(os.path.join(out, "compat", "index.html"), "w", encoding="utf-8").write(compat.render(data))
    shutil.copytree(os.path.join(ROOT, "switchu", "media"), os.path.join(out, "media"))
    open(os.path.join(out, ".nojekyll"), "w").close()
    print("wrote %s: %d games (%d SwitchUNative's), %d pictures" % (out, len(games), len(ours), len(os.listdir(os.path.join(out, "media")))))


if __name__ == "__main__":
    main()
