#!/usr/bin/env python3
"""pycheck.py <programs> <result of PyCheck.kt>: runs the same programs with the real Python and shows each difference."""
import io, sys, contextlib
progs = open(sys.argv[1]).read().split("\n%%%\n"); mine = open(sys.argv[2]).read().split("\n%%%\n"); bad = 0
for k, (p, m) in enumerate(zip(progs, mine)):
    out = io.StringIO(); err = ""
    with contextlib.redirect_stdout(out):
        try: exec(compile(p, "p", "exec"), {"__name__": "p"})
        except Exception as e: err = "!" + type(e).__name__
    real = out.getvalue() + err
    if real != m: bad += 1; print(f"--- {k}\n{p}\n  python: {real!r}\n  app:    {m!r}")
print(len(progs), "programs,", bad, "differences"); assert len(progs) == len(mine)
