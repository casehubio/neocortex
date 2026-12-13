# Closed-form results for 2026-12-13-habituation-experiment-protocol.md (sections 9 and 13).
# Arithmetic only: no pipeline, no model calls. First run after the protocol was committed (9cff36c).
# Run: python3 2026-12-13-habituation-closed-form.py   (standard library only; about half a minute)
# Published numbers: Yartsev, John & Ayduk 2026 (full text and supplement), Mutschler et al. 2016 (full text).
import math

HALF_LIFE_S = 1800.0
SCALE = 30.0
STUDIES = {
    "S1": {"neg": dict(base=24.8, sd=6.09, slope=-0.45, t=5.84), "pos": dict(base=19.98, sd=7.49, slope=-0.63, t=7.43)},
    "S2": {"neg": dict(base=18.42, sd=7.77, slope=-0.25, t=5.11), "pos": dict(base=10.21, sd=8.46, slope=-0.37, t=7.19)},
}
VAL = ("neg", "pos")


def band(x):
    se = abs(x["slope"]) / x["t"]
    return x["slope"] - 2 * se, x["slope"] + 2 * se


def ols(ys):
    n = len(ys)
    xs = range(1, n + 1)
    mx = (n + 1) / 2
    my = sum(ys) / n
    return sum((x - mx) * (y - my) for x, y in zip(xs, ys)) / sum((x - mx) ** 2 for x in xs)


def reps(k, gap_s, prior):
    """Effective repetitions at the (k+1)-th presentation of the habituation phase (k = 0..9)."""
    if prior:  # one earlier viewing, five minutes before the phase (Study 1 picture selection)
        if k == 0:
            return 1 * 0.5 ** (300.0 / HALF_LIFE_S)
        return (k + 1) * 0.5 ** (gap_s / HALF_LIFE_S)
    return k * 0.5 ** (gap_s / HALF_LIFE_S)


def share(law, p, intensity):
    """Share of the emotion lost per repetition."""
    if law in ("F0", "F3"):
        return p * (1.0 - min(1.0, max(0.0, intensity)))
    return p  # F1, F2


def series(law, p, first_rating, gap_s=10.0, prior=False, top=1.0, n=10):
    """Predicted ratings for presentations 1..n, given the published first rating."""
    if law == "F4":  # fixed amount per repetition, in rating points
        return [first_rating - p * (reps(k, gap_s, prior) - reps(0, gap_s, prior)) for k in range(n)]
    # fresh model intensity such that presentation 1 has the published first rating
    target = first_rating / SCALE * top
    lo, hi = target, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        if mid * (1 - share(law, p, mid)) ** reps(0, gap_s, prior) < target:
            lo = mid
        else:
            hi = mid
    fresh = (lo + hi) / 2 if prior else target
    s = share(law, p, fresh)
    return [SCALE / top * fresh * (1 - s) ** reps(k, gap_s, prior) for k in range(n)]


def slope_at(law, p, first_rating, **kw):
    return ols(series(law, p, first_rating, **kw))


def pop_slope(law, p, mean, sd, **kw):
    """Mean slope over a spread of first ratings: normal(mean, sd) cut to [1, 30]."""
    tot = w = 0.0
    for i in range(291):
        r = 1.0 + i * 0.1
        wt = math.exp(-0.5 * ((r - mean) / sd) ** 2)
        tot += wt * slope_at(law, p, r, **kw)
        w += wt
    return tot / w


def predict(law, p, x, spread, **kw):
    return pop_slope(law, p, x["base"], x["sd"], **kw) if spread else slope_at(law, p, x["base"], **kw)


def solve(f, target, lo, hi):
    # f is decreasing in the parameter (a larger parameter gives a steeper, more negative slope)
    for _ in range(80):
        mid = (lo + hi) / 2
        if f(mid) > target:
            lo = mid
        else:
            hi = mid
    return (lo + hi) / 2


def calibrate(law, study, spread, **kw):
    hi = 5.0 if law == "F4" else 0.999
    if law in ("F2", "F3", "F4"):
        return {v: solve(lambda p: predict(law, p, STUDIES[study][v], spread, **kw), STUDIES[study][v]["slope"], 0.0, hi) for v in VAL}
    best = None
    for i in range(1, 2000):
        p = i / 2000.0 * hi
        err = sum((predict(law, p, STUDIES[study][v], spread, **kw) - STUDIES[study][v]["slope"]) ** 2 for v in VAL)
        if best is None or err < best[0]:
            best = (err, p)
    return {v: best[1] for v in VAL}


def held_out(law, spread=False, **kw):
    rows, ok = [], True
    for cal, test in (("S1", "S2"), ("S2", "S1")):
        ps = calibrate(law, cal, spread, **kw)
        for v in VAL:
            x = STUDIES[test][v]
            pred = predict(law, ps[v], x, spread, **kw)
            lo, hi = band(x)
            inside = lo <= pred <= hi
            ok = ok and inside
            rows.append((cal, test, v, ps[v], pred, x["slope"], lo, hi, inside))
    return ok, rows


print("R1. Current law (F0) at the neutral rate 0.2: predicted slope, human slope, distance in SE")
for gap in (5.0, 10.0, 15.0):
    out = []
    for s in ("S1", "S2"):
        for v in VAL:
            x = STUDIES[s][v]
            pred = slope_at("F0", 0.2, x["base"], gap_s=gap)
            out.append(f"{s} {v} {pred:+.3f} (human {x['slope']:+.2f}, {abs(pred - x['slope']) / (abs(x['slope']) / x['t']):.1f} SE)")
    print(f"  gap {gap:>4.0f} s: " + "; ".join(out))
for top in (0.75, 0.5, 0.3):
    out = [f"{s} {v} {slope_at('F0', 0.2, STUDIES[s][v]['base'], top=top):+.3f}" for s in ("S1", "S2") for v in VAL]
    print(f"  top of the scale at intensity {top}: " + "; ".join(out))
out = [f"{s} {v} {pop_slope('F0', 0.2, STUDIES[s][v]['base'], STUDIES[s][v]['sd']):+.3f}" for s in ("S1", "S2") for v in VAL]
print("  over the published spread of first ratings: " + "; ".join(out))
out = [f"S1 {v} {slope_at('F0', 0.2, STUDIES['S1'][v]['base'], prior=True):+.3f}" for v in VAL]
print("  Study 1 with the earlier viewing counted: " + "; ".join(out))

print("\nR2. Held-out test (calibrate on one study, predict the other; pass = all four inside +-2 SE)")
for law in ("F0", "F1", "F2", "F3", "F4"):
    ok, rows = held_out(law)
    print(f"  {law}: {'PASS' if ok else 'fail'}")
    for cal, test, v, p, pred, hum, lo, hi, inside in rows:
        print(f"      {cal}->{test} {v}: parameter {p:.4f}  predicts {pred:+.3f}  human {hum:+.2f}  band {lo:+.3f}..{hi:+.3f}  {'inside' if inside else 'OUTSIDE'}")

print("\nR3. Robustness of R2 to the linking assumptions (PASS / fail, and how many of four inside)")
variants = [("gap 5 s", dict(gap_s=5.0), False), ("gap 15 s", dict(gap_s=15.0), False),
            ("earlier viewing counted", dict(prior=True), False),
            ("top of scale at 0.75", dict(top=0.75), False), ("top of scale at 0.5", dict(top=0.5), False),
            ("top of scale at 0.3", dict(top=0.3), False), ("spread of first ratings", dict(), True)]
for law in ("F0", "F1", "F2", "F3", "F4"):
    cells = []
    for name, kw, spread in variants:
        if law == "F4" and "top" in kw:
            continue
        ok, rows = held_out(law, spread, **kw)
        cells.append(f"{name}: {'PASS' if ok else 'fail'} ({sum(1 for r in rows if r[-1])}/4)")
    print(f"  {law}: " + "; ".join(cells))

print("\nR4. Direction check on B8 (Study 1; first rating +1 SD = 30.3, capped at the scale top 30; -1 SD = 14.47)")
print("    human: negative -0.54 (high) vs -0.28 (low); positive -1.33 (high) vs -0.28 (low)")
for law in ("F0", "F1", "F2", "F3", "F4"):
    ps = calibrate(law, "S1", False)
    cells = []
    for v in VAL:
        hi_s = slope_at(law, ps[v], 30.0)
        lo_s = slope_at(law, ps[v], 14.47)
        cells.append(f"{v}: high {hi_s:+.3f}, low {lo_s:+.3f} -> {'strong falls more (human direction)' if hi_s < lo_s - 1e-9 else ('equal' if abs(hi_s - lo_s) < 1e-9 else 'strong falls LESS (against B8)')}")
    print(f"  {law}: " + "; ".join(cells))
for top in (0.75, 0.5, 0.3):
    for law in ("F0", "F3"):
        ps = calibrate(law, "S1", False, top=top)
        cells = [f"{v}: high {slope_at(law, ps[v], 30.0, top=top):+.3f}, low {slope_at(law, ps[v], 14.47, top=top):+.3f}" for v in VAL]
        print(f"  {law}, top of scale at {top}: " + "; ".join(cells))

print("\nR5. Constants by rule D2 (F2; share lost per repetition)")
consts = {}
for v in VAL:
    per = {s: calibrate("F2", s, False)[v] for s in ("S1", "S2")}
    gm = math.sqrt(per["S1"] * per["S2"])
    consts[v] = float(f"{gm:.2g}")
    print(f"  {v}: Study 1 {per['S1']:.4f}, Study 2 {per['S2']:.4f}, geometric mean {gm:.4f} -> {consts[v]}")
    for gap in (5.0, 15.0):
        per_g = {s: calibrate("F2", s, False, gap_s=gap)[v] for s in ("S1", "S2")}
        print(f"      at a gap of {gap:.0f} s: {per_g['S1']:.4f}, {per_g['S2']:.4f}, geometric mean {math.sqrt(per_g['S1'] * per_g['S2']):.4f}")
print("  F2 at these constants against the four mean slopes:")
for s in ("S1", "S2"):
    for v in VAL:
        x = STUDIES[s][v]
        pred = slope_at("F2", consts[v], x["base"])
        lo, hi = band(x)
        print(f"      {s} {v}: {pred:+.3f}  human {x['slope']:+.2f}  band {lo:+.3f}..{hi:+.3f}  {'inside' if lo <= pred <= hi else 'OUTSIDE'}")

print("\nR6. One presentation a minute, 30 presentations (Mutschler design); share of the first response left at the 30th")
for i0 in (0.3, 0.5, 0.7):
    n = reps(29, 60.0, False)
    print(f"  intensity {i0}: current law {100 * (1 - 0.2 * (1 - i0)) ** n:.1f}%   F2 negative {100 * (1 - consts['neg']) ** n:.1f}%   (human: no fall in rated unpleasantness)")
# block means, as analysed in the paper (six blocks of five)
for name, s in (("current law, intensity 0.5", 0.2 * 0.5), ("F2 negative", consts["neg"])):
    blocks = [sum((1 - s) ** reps(k, 60.0, False) for k in range(b * 5, b * 5 + 5)) / 5 for b in range(6)]
    print(f"  {name}: block means as a share of the first response " + ", ".join(f"{b:.2f}" for b in blocks))


# ---------------------------------------------------------------------------------------------------------------
# R3b. The "spread of first ratings" variant (LA5) again. The variant above cuts a normal curve to [1, 30], which
# moves its mean away from the published mean. LA5 asks for a spread WITH the published mean and SD; a Beta
# distribution on [0, 30] has both. Its shape is an assumption: the paper gives no distribution.
def cut_normal_mean(mean, sd):
    tot = w = 0.0
    for i in range(291):
        r = 1.0 + i * 0.1
        wt = math.exp(-0.5 * ((r - mean) / sd) ** 2)
        tot += wt * r
        w += wt
    return tot / w


def beta_weights(mean, sd, n=400):
    m = mean / SCALE
    k = m * (1 - m) / (sd / SCALE) ** 2 - 1
    a, b = m * k, (1 - m) * k
    pts = [(i + 0.5) / n for i in range(n)]
    ws = [p ** (a - 1) * (1 - p) ** (b - 1) for p in pts]
    tot = sum(ws)
    return a, b, [(SCALE * p, w / tot) for p, w in zip(pts, ws)]


def beta_predict(law, p, x, **kw):
    _, _, pw = beta_weights(x["base"], x["sd"])
    return sum(w * slope_at(law, p, max(r, 0.05), **kw) for r, w in pw)


def beta_calibrate(law, study):
    hi = 5.0 if law == "F4" else 0.999
    if law in ("F2", "F3", "F4"):
        return {v: solve(lambda p: beta_predict(law, p, STUDIES[study][v]), STUDIES[study][v]["slope"], 0.0, hi) for v in VAL}
    best = None
    for i in range(1, 400):
        p = i / 400.0 * 0.5
        err = sum((beta_predict(law, p, STUDIES[study][v]) - STUDIES[study][v]["slope"]) ** 2 for v in VAL)
        if best is None or err < best[0]:
            best = (err, p)
    return {v: best[1] for v in VAL}


print("\nR3b. Spread of first ratings (LA5), re-checked")
print("  mean first rating of the cut normal used above, against the published mean:")
for s in ("S1", "S2"):
    for v in VAL:
        x = STUDIES[s][v]
        print(f"      {s} {v}: published {x['base']:.2f}, cut normal {cut_normal_mean(x['base'], x['sd']):.2f}")
ok, rows = held_out("F2", True)
print("  F2 under the cut normal, row by row:")
for cal, test, v, p, pred, hum, lo, hi, inside in rows:
    print(f"      {cal}->{test} {v}: parameter {p:.4f} predicts {pred:+.4f} (band {lo:+.4f}..{hi:+.4f}) {'inside' if inside else 'OUTSIDE'}")
print("  Beta distribution with the published mean and SD:")
for s in ("S1", "S2"):
    for v in VAL:
        x = STUDIES[s][v]
        a, b, pw = beta_weights(x["base"], x["sd"], 3000)
        mean = sum(r * w for r, w in pw)
        sd = math.sqrt(sum((r - mean) ** 2 * w for r, w in pw))
        print(f"      {s} {v}: a {a:.2f}, b {b:.2f}; numeric mean {mean:.2f} (published {x['base']:.2f}), SD {sd:.2f} (published {x['sd']:.2f})")
print("  current law at rate 0.2, mean slope over the Beta spread:")
for s in ("S1", "S2"):
    for v in VAL:
        x = STUDIES[s][v]
        pred = beta_predict("F0", 0.2, x)
        print(f"      {s} {v}: {pred:+.3f}  human {x['slope']:+.2f}  ({abs(pred - x['slope']) / (abs(x['slope']) / x['t']):.1f} SE)")
for law in ("F0", "F2", "F3"):
    out, ok = [], True
    for cal, test in (("S1", "S2"), ("S2", "S1")):
        ps = beta_calibrate(law, cal)
        for v in VAL:
            x = STUDIES[test][v]
            pred = beta_predict(law, ps[v], x)
            lo, hi = band(x)
            inside = lo <= pred <= hi
            ok = ok and inside
            out.append(f"{cal}->{test} {v}: parameter {ps[v]:.4f} predicts {pred:+.3f} (human {x['slope']:+.2f}, band {lo:+.3f}..{hi:+.3f}) {'inside' if inside else 'OUTSIDE'}")
    print(f"  {law} under the Beta spread: {'PASS' if ok else 'fail'}")
    for r in out:
        print("      " + r)

# ---------------------------------------------------------------------------------------------------------------
print("\nR7. Extra digits")
se = lambda x: abs(x["slope"]) / x["t"]
for law in ("F1", "F2"):
    ok, rows = held_out(law)
    for cal, test, v, p, pred, hum, lo, hi, inside in rows:
        print(f"  {law} {cal}->{test} {v}: predicts {pred:+.4f}, human {hum:+.2f}, distance {abs(pred - hum) / se(STUDIES[test][v]):.2f} SE, band {lo:+.4f}..{hi:+.4f}")
for s in ("S1", "S2"):
    for v in VAL:
        x = STUDIES[s][v]
        pred = slope_at("F2", consts[v], x["base"])
        print(f"  F2 at the D2 constants, {s} {v}: {pred:+.4f}, human {x['slope']:+.2f}, distance {abs(pred - x['slope']) / se(x):.2f} SE")
for v in VAL:
    x = STUDIES["S1"][v]
    pred = slope_at("F0", 0.2, x["base"], prior=True)
    print(f"  current law, Study 1 {v}, earlier viewing counted: {pred:+.3f}, distance {abs(pred - x['slope']) / se(x):.2f} SE")
for name, s in (("F2 negative", consts["neg"]), ("F2 positive", consts["pos"]), ("current law at intensity 0.3", 0.2 * 0.7),
                ("current law at intensity 0.5", 0.2 * 0.5), ("current law at intensity 0.8", 0.2 * 0.2)):
    print(f"  {name}: share lost per repetition {s:.3f}; left at the 10th presentation {100 * (1 - s) ** 9:.0f}%, at the 30th {100 * (1 - s) ** 29:.0f}%")
for s in ("S1", "S2"):
    p = calibrate("F1", s, False)["neg"]
    print(f"  F1 calibrated on {s} (share {p:.4f}): negative {slope_at('F1', p, STUDIES[s]['neg']['base']):+.3f}, positive {slope_at('F1', p, STUDIES[s]['pos']['base']):+.3f}"
          f"  (human {STUDIES[s]['neg']['slope']}, {STUDIES[s]['pos']['slope']})")
for name, rate in (("conservative, rate 0.1", 0.1), ("measured, rate 0.2", 0.2), ("bold, rate 0.3", 0.3)):
    print(f"  {name}: negative share {consts['neg'] * rate / 0.2:.4f}, positive share {consts['pos'] * rate / 0.2:.4f}")
