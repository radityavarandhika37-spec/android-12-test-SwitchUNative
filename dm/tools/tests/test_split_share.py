"""shader_split's share_copies: a shader that several files hold is kept once in memory (Metroid Prime 4: Beyond's phone split ran out of memory, GitHub issue #2).
No game files needed."""
import os
import sys
import unittest
from pathlib import Path
from unittest import mock

REPO = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPO / 'dm/gfx/tools'))
_had = os.environ.get('DM_GAME'); os.environ['DM_GAME'] = '01007BB017812000'   # shader_split loads a profile at import; other tests expect no default game
import shader_split as ss
if _had is None: del os.environ['DM_GAME']
else: os.environ['DM_GAME'] = _had


def result(rel, entries):   # scan_file's shape: (relative path, {key: (where, stage, control, code, meta)}, pairs, extra)
    return rel, dict(entries), set(), {}


class Share(unittest.TestCase):
    def test_copies_point_at_the_first(self):
        with mock.patch.object(ss, 'CANON', {}):
            a = result('a.pak', {'k1': ('a.pak#1', 'vs', bytes(b'C' * 64), bytes(b'K' * 32), ('sig', None, True))})
            b = result('b.pak', {'k1': ('b.pak#7', 'vs', bytes(bytearray(b'C' * 64)), bytes(bytearray(b'K' * 32)), ('sig', None, True)),
                                 'k2': ('b.pak#8', 'ps', b'D' * 8, b'L' * 8, ('sig2', None, True))})
            ss.share_copies([a]); ss.share_copies([b])
            e1, e2 = a[1]['k1'], b[1]['k1']
            self.assertIs(e2[2], e1[2]); self.assertIs(e2[3], e1[3])
            self.assertEqual(e2[:2], ('b.pak#7', 'vs')); self.assertEqual(e2[4], ('sig', None, True))   # where, stage and meta stay the file's own
            self.assertEqual(b[1]['k2'][2], b'D' * 8)

    def test_different_bytes_stay_apart(self):   # a key whose bytes differ is the split's red line to report, never hidden here
        with mock.patch.object(ss, 'CANON', {}):
            a = result('a', {'k': ('a', 'vs', b'C' * 4, b'K' * 4, ())})
            b = result('b', {'k': ('b', 'vs', b'X' * 4, b'K' * 4, ())})
            ss.share_copies([a, b])
            self.assertEqual(b[1]['k'][2], b'X' * 4)

    def test_other_shapes_pass(self):   # an unreadable file's result and odd values go through untouched
        with mock.patch.object(ss, 'CANON', {}):
            r = [('x', {}, set(), ('unreadable', 'why')), ('y', {'k': 'not an entry'}, set(), {})]
            self.assertIs(ss.share_copies(r), r)
            self.assertEqual(r[1][1]['k'], 'not an entry')


if __name__ == '__main__':
    unittest.main()
