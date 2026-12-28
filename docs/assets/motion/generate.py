"""Generates the animated SVGs used by README.md.

Run from the repository root:  python docs/assets/motion/generate.py
Standard library only. Every asset is written twice, for GitHub's dark and light
themes, and README.md picks one with <picture> and prefers-color-scheme.
Animations use SMIL, which GitHub renders inside <img> without scripts.
"""
import math
import random
from pathlib import Path

OUT = Path(__file__).resolve().parent

THEMES = {
    "dark": {
        "ink": "#f0f6fc", "muted": "#30363d", "soft": "#8b949e", "line": "#3d444d",
        "gold": "#e3b341", "crimson": "#f85149", "paper": "#161b22", "beam": "#e3b341",
    },
    "light": {
        "ink": "#1f2328", "muted": "#d0d7de", "soft": "#59636e", "line": "#d1d9e0",
        "gold": "#9a6700", "crimson": "#cf222e", "paper": "#f6f8fa", "beam": "#bf8700",
    },
}

SERIF = "Georgia, 'Times New Roman', serif"
MONO = "ui-monospace, SFMono-Regular, Consolas, 'Liberation Mono', monospace"
EASE = ".45 0 .3 1"

# 5x7 dot font, only the letters the title needs.
GLYPHS = {
    "D": ["11110", "10001", "10001", "10001", "10001", "10001", "11110"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "U": ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "M": ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    " ": ["00000"] * 7,
}


def splines(n):
    return ";".join([EASE] * n)


def anim(attr, values, dur, key_times=None, spline=True, extra=""):
    values = ";".join(str(v) for v in values)
    count = values.count(";")
    times = key_times or ";".join(f"{i / count:.4g}" for i in range(count + 1))
    mode = f'calcMode="spline" keySplines="{splines(count)}"' if spline else ""
    return (f'<animate attributeName="{attr}" dur="{dur}s" repeatCount="indefinite" '
            f'keyTimes="{times}" values="{values}" {mode} {extra}/>')


def dots(points, r):
    """One path for many dots keeps the files small."""
    return "".join(f"M{x - r:.1f} {y:.1f}a{r} {r} 0 1 0 {2 * r} 0a{r} {r} 0 1 0 {-2 * r} 0" for x, y in points)


def svg(width, height, title, body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" '
            f'role="img" aria-label="{title}"><title>{title}</title>{body}</svg>\n')


def text(x, y, value, size, fill, family=MONO, anchor="middle", weight="400", spacing=0, extra=""):
    return (f'<text x="{x}" y="{y}" font-family="{family}" font-size="{size}" font-weight="{weight}" '
            f'letter-spacing="{spacing}" fill="{fill}" text-anchor="{anchor}" {extra}>{value}</text>')


# --------------------------------------------------------------------------- hero

def hero(c):
    w, h, pitch = 1200, 360, 12
    rnd = random.Random(7)
    word = "DEUSTO MURDER"
    cols = len(word) * 6 - 1
    left = (w - cols * pitch) / 2 + pitch / 2
    top = 92
    title, culprit = [], []
    for i, ch in enumerate(word):
        for row, bits in enumerate(GLYPHS[ch]):
            for col, bit in enumerate(bits):
                if bit == "1":
                    title.append((left + (i * 6 + col) * pitch, top + row * pitch))
    culprit = rnd.sample(title, 9)
    x0, x1 = left - pitch, left + cols * pitch
    y0, y1 = top - pitch, top + 7 * pitch

    def clear(x, y):
        return x0 <= x <= x1 and y0 <= y <= y1

    field = [(x + pitch / 2, y + pitch / 2)
             for y in range(0, h, pitch) for x in range(0, w, pitch)
             if rnd.random() < 0.16 and not clear(x + pitch / 2, y + pitch / 2)]

    dur = 16
    lens_x = [-260, 260, 560, 860, 1060, 1460, 1460, -260]
    lens_y = [150, 120, 170, 125, 160, 150, 150, 150]
    times = "0;.12;.24;.36;.46;.56;.98;1"
    lens = (anim("cx", lens_x, dur, times) + anim("cy", lens_y, dur, times))
    reveal_all = anim("opacity", [0, 0, 1, 1, 0, 0], dur, "0;.48;.58;.9;.97;1")
    sub_fade = anim("opacity", [0, 0, 1, 1, 0, 0], dur, "0;.54;.64;.9;.97;1")

    body = [
        f'<path fill="{c["muted"]}" d="{dots(field + title, 2.4)}"/>',
        f'<clipPath id="lens"><circle cx="-260" cy="150" r="90">{lens}</circle></clipPath>',
        f'<g clip-path="url(#lens)"><path fill="{c["soft"]}" d="{dots(field, 3)}"/>'
        f'<path fill="{c["ink"]}" d="{dots(title, 3.6)}"/>'
        f'<path fill="{c["crimson"]}" d="{dots(culprit, 3.8)}"/></g>',
        f'<g opacity="0">{reveal_all}<path fill="{c["ink"]}" d="{dots(title, 3.6)}"/>'
        f'<path fill="{c["crimson"]}" d="{dots(culprit, 3.8)}"/></g>',
        magnifier(c, lens_x, lens_y, times, dur),
        f'<g opacity="0">{sub_fade}'
        + text(600, 236, "UN ASESINATO · SEIS SOSPECHOSOS · UNA SOLA VERDAD", 17, c["soft"], spacing=4)
        + text(600, 272, "EXPEDIENTE 001 — UNIVERSIDAD DE DEUSTO", 13, c["gold"], spacing=6)
        + "</g>",
    ]
    return svg(w, h, "Una lupa recorre un campo de pruebas y revela el título Deusto Murder", "".join(body))


def magnifier(c, xs, ys, times, dur):
    """A magnifying glass: rim, glass glint and a handle, moved as one piece with the lens."""
    move = (f'<animateTransform attributeName="transform" type="translate" dur="{dur}s" repeatCount="indefinite" '
            f'calcMode="spline" keyTimes="{times}" keySplines="{splines(len(xs) - 1)}" '
            f'values="{";".join(f"{x} {y}" for x, y in zip(xs, ys))}"/>')
    r = 96
    a = math.radians(45)
    sx, sy = (r + 6) * math.cos(a), (r + 6) * math.sin(a)
    ex, ey = (r + 112) * math.cos(a), (r + 112) * math.sin(a)
    cx, cy = (r + 30) * math.cos(a), (r + 30) * math.sin(a)
    return (f'<g transform="translate({xs[0]} {ys[0]})">{move}'
            f'<line x1="{sx:.1f}" y1="{sy:.1f}" x2="{ex:.1f}" y2="{ey:.1f}" stroke="{c["gold"]}" '
            f'stroke-width="22" stroke-linecap="round"/>'
            f'<line x1="{sx:.1f}" y1="{sy:.1f}" x2="{ex:.1f}" y2="{ey:.1f}" stroke="{c["paper"]}" '
            f'stroke-width="8" stroke-linecap="round" stroke-opacity=".35" transform="translate(-4 -4)"/>'
            f'<line x1="{sx:.1f}" y1="{sy:.1f}" x2="{cx:.1f}" y2="{cy:.1f}" stroke="{c["soft"]}" '
            f'stroke-width="28" stroke-linecap="butt"/>'
            f'<circle r="{r}" fill="{c["beam"]}" fill-opacity=".07"/>'
            f'<circle r="{r}" fill="none" stroke="{c["gold"]}" stroke-width="12"/>'
            f'<circle r="{r - 8}" fill="none" stroke="{c["paper"]}" stroke-width="2" stroke-opacity=".5"/>'
            f'<path d="M-62 -38A72 72 0 0 1 -30 -66" fill="none" stroke="{c["ink"]}" stroke-width="5" '
            f'stroke-linecap="round" stroke-opacity=".55"/>'
            '</g>')


# ------------------------------------------------------------------- section headers

HEADERS = [
    ("case", "01", "El caso"),
    ("gameplay", "02", "La investigación"),
    ("evidence", "03", "Las pruebas"),
    ("architecture", "04", "Bajo la superficie"),
    ("install", "05", "Entra en la mansión"),
    ("roadmap", "06", "Asuntos pendientes"),
    ("team", "07", "Los investigadores"),
]


def header(c, number, label):
    w, h = 1200, 110
    draw = ('<animate attributeName="stroke-dashoffset" from="1060" to="0" dur="1.6s" begin=".2s" '
            f'fill="freeze" calcMode="spline" keyTimes="0;1" keySplines="{EASE}"/>')
    travel = ('<animateMotion path="M0 0H1060" dur="1.6s" begin=".2s" fill="freeze" calcMode="spline" '
              f'keyTimes="0;1" keyPoints="0;1" keySplines="{EASE}"/>')
    pulse = anim("r", [4, 7, 4], 3.2)
    body = [
        text(70, 58, number, 30, c["gold"], anchor="start", weight="700", spacing=2),
        text(140, 58, label, 34, c["ink"], family=SERIF, anchor="start"),
        f'<path d="M70 82H1130" stroke="{c["line"]}" stroke-width="2" stroke-dasharray="1060" '
        f'stroke-dashoffset="1060">{draw}</path>',
        f'<g transform="translate(70 82)"><circle r="4" fill="{c["crimson"]}">{pulse}</circle>{travel}</g>',
    ]
    return svg(w, h, f"{number} — {label}", "".join(body))


# ------------------------------------------------------------------------ the case

SUSPECTS = ["Garaizar", "Luka", "David", "Andrada", "Antal", "Bringas"]
WEAPONS = ["Machete", "Tiza", "Teclado", "Cable", "Silla", "Destornillador"]
ROOMS = ["CRAI", "Baños", "Cafetería", "Sala de máquinas", "Laboratorios", "DeustoTech",
         "Aula E208", "Decanato", "Polideportivo"]


def cycling_names(names, x, y, c, dur, stop):
    """Names flick through like a shuffled deck, then the card turns face down."""
    out = []
    slot = stop / (len(names) * 2)
    for i, name in enumerate(names * 2):
        start, end = i * slot / dur, (i + 1) * slot / dur
        values = "0;1;0;0" if i else "1;1;0;0"
        times = f"0;{start:.4f};{end:.4f};1" if i else f"0;{end:.4f};{end + .0001:.4f};1"
        out.append(f'<g opacity="0"><animate attributeName="opacity" dur="{dur}s" repeatCount="indefinite" '
                   f'calcMode="discrete" keyTimes="{times}" values="{values}"/>'
                   + text(x, y, name, 19, c["ink"], family=SERIF) + "</g>")
    return "".join(out)


def case(c):
    w, h, dur = 1200, 330, 12
    cards = [("SOSPECHOSO", SUSPECTS, 330), ("ARMA", WEAPONS, 600), ("HABITACIÓN", ROOMS, 870)]
    body = []
    shuffle_end = 3.6
    for i, (kind, names, cx) in enumerate(cards):
        to_env = [0, 0, 600 - cx + (i - 1) * 34, 600 - cx + (i - 1) * 34, 0]
        lift = [0, 0, 98 - abs(i - 1) * 6, 98 - abs(i - 1) * 6, 0]
        shrink = [1, 1, .38, .38, 1]
        times = "0;.42;.6;.94;1"
        move = (f'<animateTransform attributeName="transform" type="translate" dur="{dur}s" '
                f'repeatCount="indefinite" calcMode="spline" keyTimes="{times}" keySplines="{splines(4)}" '
                f'values="{";".join(f"{dx} {dy}" for dx, dy in zip(to_env, lift))}" additive="sum"/>'
                f'<animateTransform attributeName="transform" type="scale" dur="{dur}s" repeatCount="indefinite" '
                f'calcMode="spline" keyTimes="{times}" keySplines="{splines(4)}" '
                f'values="{";".join(str(s) for s in shrink)}" additive="sum"/>')
        back = anim("opacity", [0, 0, 1, 1, 0], dur, f"0;{shuffle_end / dur:.3f};{(shuffle_end + .5) / dur:.3f};.94;1")
        body.append(
            f'<g transform="translate({cx} 150)"><g>{move}'
            f'<rect x="-108" y="-78" width="216" height="156" rx="14" fill="{c["paper"]}" stroke="{c["line"]}" stroke-width="2"/>'
            + text(0, -42, kind, 13, c["gold"], spacing=4)
            + cycling_names(names, 0, 10, c, dur, shuffle_end)
            + f'<g opacity="0">{back}' + text(0, 18, "?", 46, c["crimson"], family=SERIF) + "</g>"
            + f'<path d="M-70 44H70" stroke="{c["line"]}" stroke-width="2"/>'
            + "</g></g>")
    seal = anim("opacity", [0, 0, 1, 1, 0], dur, "0;.6;.66;.94;1")
    stamp = anim("r", [0, 0, 22, 17, 17, 0], dur, "0;.6;.64;.68;.94;1")
    body.insert(0,
                f'<g opacity="0">{anim("opacity", [0, 0, 1, 1, 0], dur, "0;.36;.44;.94;1")}'
                f'<rect x="470" y="196" width="260" height="104" rx="10" fill="none" stroke="{c["soft"]}" stroke-width="2" stroke-dasharray="6 6"/>'
                + text(600, 322, "SOLUCIÓN SECRETA", 12, c["soft"], spacing=5) + "</g>")
    body.append(f'<g opacity="0">{seal}<circle cx="600" cy="248" r="17" fill="{c["crimson"]}">{stamp}</circle></g>')
    return svg(w, h, "Se baraja un sospechoso, un arma y una habitación y las tres cartas se guardan en el sobre de la solución secreta",
               "".join(body))


# --------------------------------------------------------------------- investigation

ACTS = [("I", "Preparación"), ("II", "Exploración"), ("III", "Deducción"), ("IV", "Acusación")]


def investigation(c):
    w, h, dur = 1200, 210, 10
    xs = [180, 460, 740, 1020]
    y = 92
    body = [f'<path d="M{xs[0]} {y}H{xs[-1]}" stroke="{c["line"]}" stroke-width="3"/>']
    # Times at which the token reaches each node; they match keyTimes of the walk below.
    arrivals = [0, .2, .47, .8]
    for k, ((roman, name), x) in enumerate(zip(ACTS, xs)):
        at = arrivals[k]
        light = anim("fill", [c["paper"], c["paper"], c["gold"], c["gold"], c["paper"]], dur,
                     f"0;{max(at - .001, 0):.3f};{at + .03:.3f};.94;1", spline=False)
        ink = anim("fill", [c["soft"], c["soft"], c["ink"], c["ink"], c["soft"]], dur,
                   f"0;{max(at - .001, 0):.3f};{at + .03:.3f};.94;1", spline=False)
        body.append(f'<circle cx="{x}" cy="{y}" r="30" fill="{c["paper"]}" stroke="{c["gold"]}" stroke-width="2.5">{light}</circle>')
        dark = anim("fill", [c["ink"], c["ink"], c["paper"], c["paper"], c["ink"]], dur,
                    f"0;{max(at - .001, 0):.3f};{at + .03:.3f};.94;1", spline=False)
        body.append(f'<text x="{x}" y="{y + 7}" font-family="{SERIF}" font-size="19" font-weight="700" '
                    f'fill="{c["ink"]}" text-anchor="middle">{dark}{roman}</text>')
        body.append(f'<text x="{x}" y="{y + 66}" font-family="{SERIF}" font-size="21" fill="{c["soft"]}" '
                    f'text-anchor="middle">{ink}{name}</text>')
    walk = (f'<animateMotion dur="{dur}s" repeatCount="indefinite" calcMode="spline" '
            f'path="M{xs[0]} {y}H{xs[-1]}" keyPoints="0;0;.3333;.3333;.6667;.6667;1;1;0" '
            f'keyTimes="0;.02;.2;.27;.47;.53;.8;.94;1" keySplines="{splines(8)}"/>')
    body.append(f'<g><circle r="9" fill="{c["crimson"]}"/>{walk}</g>')
    return svg(w, h, "Una ficha recorre los cuatro actos de la partida: preparación, exploración, deducción y acusación",
               "".join(body))


# ---------------------------------------------------------------------- architecture

def box(x, y, w, h, title, lines, c, accent):
    out = [f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="{c["paper"]}" stroke="{accent}" stroke-width="2"/>',
           text(x + 20, y + 32, title, 13, accent, anchor="start", weight="700", spacing=3)]
    for i, line in enumerate(lines):
        out.append(text(x + 20, y + 62 + i * 25, line, 15, c["ink"], anchor="start"))
    return "".join(out)


def architecture(c):
    w, h, dur = 1200, 480, 6
    body = []
    clients = [(40, 40), (40, 180), (40, 320)]
    for i, (x, y) in enumerate(clients):
        body.append(box(x, y, 260, 120, f"CLIENTE {i + 1}", ["Swing · InGameScreen", "Client · PacketWire"], c, c["soft"]))
    body.append(box(470, 120, 260, 240, "SERVIDOR", ["GameServer", "TurnClock", "AdminCommands", "ServersClientHandler", "Paquetes TCP"], c, c["gold"]))
    body.append(box(900, 40, 260, 190, "MOTOR DEL JUEGO", ["Game · GameState", "RoundManager", "DeckManager", "AccusationValidator"], c, c["crimson"]))
    body.append(box(900, 270, 260, 170, "PERSISTENCIA", ["DatabaseService", "rqlite JDBC", "Logros · Historial"], c, c["soft"]))
    paths = []
    for _, y in clients:
        paths.append(f"M300 {y + 60}C385 {y + 60} 385 240 470 240")
    paths += ["M730 200C815 200 815 135 900 135", "M730 290C815 290 815 355 900 355"]
    for i, p in enumerate(paths):
        body.append(f'<path d="{p}" fill="none" stroke="{c["line"]}" stroke-width="2"/>')
        for j, (col, reverse) in enumerate(((c["gold"], False), (c["crimson"], True))):
            begin = f"{(i * .7 + j * dur / 2) % dur:.2f}s"
            key = 'keyPoints="1;0" keyTimes="0;1"' if reverse else 'keyPoints="0;1" keyTimes="0;1"'
            fade = anim("opacity", [0, 1, 1, 0], dur / 2, "0;.1;.9;1", spline=False, extra=f'begin="{begin}"')
            body.append(f'<circle r="5" fill="{col}" opacity="0">{fade}'
                        f'<animateMotion dur="{dur / 2}s" begin="{begin}" repeatCount="indefinite" path="{p}" '
                        f'{key} calcMode="linear"/></circle>')
    return svg(w, h, "Tres clientes Swing intercambian paquetes TCP con el servidor, que usa el motor del juego y la persistencia",
               "".join(body))


# --------------------------------------------------------------------------- footer

def footer(c):
    w, h, dur = 1200, 200, 9
    scale = (f'<animateTransform attributeName="transform" type="scale" dur="{dur}s" repeatCount="indefinite" '
             f'calcMode="spline" keyTimes="0;.12;.2;.9;1" keySplines="{splines(4)}" values="1.9;1.9;1;1;1" additive="sum"/>')
    fade = anim("opacity", [0, 0, 1, 1, 0], dur, "0;.12;.18;.9;1")
    body = [
        f'<path d="M80 100H440M760 100H1120" stroke="{c["line"]}" stroke-width="2"/>',
        f'<g transform="translate(600 100) rotate(-6)"><g opacity="0">{fade}{scale}'
        f'<rect x="-150" y="-40" width="300" height="80" rx="6" fill="none" stroke="{c["crimson"]}" stroke-width="5"/>'
        + text(0, 13, "CASO CERRADO", 34, c["crimson"], weight="700", spacing=5) + "</g></g>",
        text(600, 178, "LA VERDAD SIGUE AHÍ FUERA — FIN DEL EXPEDIENTE", 13, c["soft"], spacing=5),
    ]
    return svg(w, h, "Un sello de caso cerrado cae sobre el expediente", "".join(body))


def main():
    for theme, colours in THEMES.items():
        files = {
            f"hero-{theme}.svg": hero(colours),
            f"case-{theme}.svg": case(colours),
            f"investigation-{theme}.svg": investigation(colours),
            f"architecture-{theme}.svg": architecture(colours),
            f"footer-{theme}.svg": footer(colours),
        }
        for key, number, label in HEADERS:
            files[f"header-{key}-{theme}.svg"] = header(colours, number, label)
        for name, content in files.items():
            (OUT / name).write_text(content, encoding="utf-8", newline="\n")
    print(f"Wrote {len(list(OUT.glob('*.svg')))} SVG files to {OUT}")


if __name__ == "__main__":
    main()
