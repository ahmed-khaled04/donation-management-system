"""Draws the full class diagram (NGO_UML_class_diagram.dot) with a clean layout.

    python3 docs/class-diagram/render_full_diagram.py            (right-angle lines)
    python3 docs/class-diagram/render_full_diagram.py curved     (curved lines)

Needs Graphviz (`dot` and `neato`). Writes NGO_UML_class_diagram.svg and .png
next to this script. Edit the classes and relationships in the .dot file, then
run this script. Running plain `dot` on the .dot file gives the old tangled layout.

How the layout works:
  1. Every module (cluster) is placed as a compact block in a grid of rows, by
     layer: views, then controllers, then the Phase 2 modules, then the business
     modules, then the shared infrastructure (observers, notifications,
     persistence, validation).
  2. Only the lines inside a module are used to arrange it, so the lines between
     modules can't push the blocks apart.
  3. Positions are then frozen and every line is routed with right angles
     around the classes (neato -n2, splines=ortho).
  4. To keep the lines readable:
     - repeated "plumbing" lines (stores data, validates, raises, finds person,
       ...) are not drawn; a note box in the diagram says what they are;
     - classes that implement Subject / Observer outside the Observer module
       get a «subject» / «observer» tag instead of a long line;
     - every line has the colour of the module it starts from.
  The .dot file itself keeps every relationship.
"""
import json, os, re, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "NGO_UML_class_diagram.dot")
OUT = os.path.join(HERE, "NGO_UML_class_diagram")
ORTHO = "curved" not in sys.argv[1:]

# Rows of modules, top to bottom. Every cluster in the .dot must appear once.
ROWS = [
    ["cluster_VIEW", "cluster_PROXY"],
    ["cluster_CTRL", "cluster_ACT"],
    ["cluster_FAC", "cluster_CMD", "cluster_RPT"],
    ["cluster_PEOPLE", "cluster_DON", "cluster_EVT"],
    ["cluster_VOL", "cluster_AID", "cluster_LOOK"],
    ["cluster_OBS", "cluster_NOTI"],
    ["cluster_PERS", "cluster_VAL", "cluster_NOTE"],
]
# Invisible links inside a wide module so it wraps onto two lines.
WRAP = [("DonationController", "PersonController"), ("EventController", "LookupController"),
        ("VolunteerController", "DashboardController"), ("BeneficiaryController", "AdminController"),
        ("DonationView", "AdminView"), ("EventView", "DashboardView")]

# Line colour = colour of the module the line starts from.
LINE_COLOUR = {
    "cluster_VIEW": "#2f6db5", "cluster_PROXY": "#c0392b", "cluster_CTRL": "#d35400", "cluster_ACT": "#7d8c1f",
    "cluster_FAC": "#0b7fa8", "cluster_CMD": "#a0401f", "cluster_RPT": "#8e44ad", "cluster_PEOPLE": "#2e8b57",
    "cluster_DON": "#5b3fb0", "cluster_EVT": "#c2185b", "cluster_VOL": "#9b4fb0", "cluster_AID": "#c07a00",
    "cluster_LOOK": "#8d6e4a", "cluster_OBS": "#a68400", "cluster_NOTI": "#00838f", "cluster_PERS": "#5d6d7e",
    "cluster_VAL": "#4c56a8",
}

# Lines that repeat the same idea many times; listed in the note box instead.
HIDDEN_LABELS = {"stores data", "validates", "raises", "finds person", "finds by id", "finds actor",
                 "renames skills", "renames needs", "renames category"}
NOTE = [
    "Not drawn, to keep the lines readable (all are in the .dot file):",
    "• every service saves its objects through GenericDAO",
    "• services check their input with Validation",
    "• every «subject» raises a ChangeEvent to its observers",
    "• «subject» = implements Subject, «observer» = implements Observer",
    "• ActivityLogService observes every «subject»",
    "• controllers find people through PersonService and records by id through GenericDAO",
    "• LookupController renames skills, needs and categories inside Volunteer, Beneficiary, Need, Resource",
    "Each line has the colour of the module it starts from.",
]


def parse(attrs):
    return dict(re.findall(r'(\w+)="([^"]*)"', attrs))


def fmt(d):
    return ", ".join(f'{k}="{v}"' for k, v in d.items())


def add_tag(body, name, tag):
    """Put a «tag» above the class name in its header cell."""
    return re.sub(rf'(^    {name} \[label=<.*?STYLE="ROUNDED" CELLPADDING="4">)(?!<FONT)',
                  rf'\1<FONT POINT-SIZE="9" COLOR="#55607a">«{tag}»</FONT><BR/>', body, count=1, flags=re.M)


def main():
    src = open(SRC).read()
    header = src[:src.index("  subgraph ")]
    clusters = {m.group(1): m.group(2)
                for m in re.finditer(r"  subgraph (cluster_\w+) \{\n(.*?)\n  \}\n", src, re.S)}
    edges = re.findall(r"^  (\w+) -> (\w+) \[(.*)\];$", src, re.M)
    members, node_cluster = {}, {}
    for c, body in clusters.items():
        members[c] = re.findall(r"^    (\w+) \[label=", body, re.M)
        for n in members[c]:
            node_cluster[n] = c

    # «subject» / «observer» tags replace the long realization lines
    tags = {}
    for a, b, _ in edges:
        if a in ("Subject", "Observer") and node_cluster[b] != "cluster_OBS":
            tags.setdefault(b, []).append(a.lower())
    for n, t in tags.items():
        c = node_cluster[n]
        clusters[c] = add_tag(clusters[c], n, ", ".join(sorted(t, reverse=True)))

    # note box listing what is not drawn
    note_rows = "".join(f'<TR><TD ALIGN="LEFT">{"<B>" + l + "</B>" if i in (0, len(NOTE) - 1) else l}</TD></TR>'
                        for i, l in enumerate(NOTE))
    clusters["cluster_NOTE"] = (
        '    label=<<FONT POINT-SIZE="15" COLOR="#5f6265"><B>HOW TO READ THIS DIAGRAM</B></FONT>>; '
        'fillcolor="#ffffff"; color="#d5dae2"; margin=14;\n'
        f'    ReadingNote [label=<<TABLE BORDER="0" CELLSPACING="2" CELLPADDING="2">{note_rows}</TABLE>>, fontsize="13"];')
    members["cluster_NOTE"] = ["ReadingNote"]
    node_cluster["ReadingNote"] = "cluster_NOTE"

    missing = set(clusters) ^ set(sum(ROWS, []))
    assert not missing, f"add these modules to ROWS: {missing}"

    head = (header.replace("rankdir=LR", "rankdir=TB")
                  .replace("nodesep=0.45, ranksep=1.1",
                           # wider spacing trips a Graphviz bug in right-angle routing
                           "nodesep=1.0, ranksep=1.2" if ORTHO else "nodesep=1.1, ranksep=1.3")
                  .replace("mclimit=4", "mclimit=8"))
    head = head.replace('edge [fontname="Helvetica,sans-Serif", fontsize=10, fontcolor="#4a5468", penwidth=1.7, arrowsize=1.2]',
                        'edge [fontname="Helvetica,sans-Serif", fontsize=12, penwidth=2.4, arrowsize=1.4]')
    cluster_txt = [f"  subgraph {c} {{\n{clusters[c]}\n  }}" for row in ROWS for c in row]

    layout_edges, drawn = [], []
    for r in range(len(ROWS) - 1):            # spacer node stacks row r+1 under row r
        layout_edges.append(f'  row{r} [shape=point, style=invis, width=0, height=0, label=""];')
        layout_edges += [f"  {n} -> row{r} [style=invis, weight=0];" for c in ROWS[r] for n in members[c]]
        layout_edges += [f"  row{r} -> {n} [style=invis, weight=0];" for c in ROWS[r + 1] for n in members[c]]
    layout_edges += [f"  {a} -> {b} [style=invis, weight=5];" for a, b in WRAP
                     if a in node_cluster and b in node_cluster]
    hidden = 0
    for a, b, attrs in edges:
        d = parse(attrs)
        inside = node_cluster[a] == node_cluster[b]
        if d.get("label") in HIDDEN_LABELS or (a in ("Subject", "Observer") and not inside) \
                or (a == "ActivityLogService" and d.get("label") == "observes"):
            hidden += 1
            continue
        col = LINE_COLOUR[node_cluster[a]]
        d["color"] = col
        d["fontcolor"] = col
        if inside:
            layout_edges.append(f"  {a} -> {b} [{fmt(d)}, weight=4];")
        if ORTHO and "label" in d:
            d["xlabel"] = d.pop("label")
        drawn.append(f"  {a} -> {b} [{fmt(d)}];")

    with tempfile.TemporaryDirectory() as tmp:
        base = "\n".join([head.rstrip("\n")] + cluster_txt + layout_edges + ["}"])
        j = json.loads(subprocess.run(["dot", "-Tjson"], input=base, capture_output=True, text=True,
                                      check=True).stdout)
        pos, bb = {}, {}
        for o in j["objects"]:
            if o["name"].startswith("cluster_"):
                bb[o["name"]] = o["bb"]
            elif "pos" in o:
                pos[o["name"]] = o["pos"]

        out = [head.rstrip("\n").replace("graph [layout=dot,", f'graph [bb="{j["bb"]}",' + ('' if ORTHO else ' sep="+12", esep="+8",'))
                  .replace("splines=true", "splines=ortho" if ORTHO else "splines=true")]
        for row in ROWS:
            for c in row:
                body = re.sub(r"^    (\w+) \[label=", lambda m: f'    {m.group(1)} [pos="{pos[m.group(1)]}", label=',
                              clusters[c], flags=re.M)
                out.append(f"  subgraph {c} {{\n    bb=\"{bb[c]}\";\n{body}\n  }}")
        out += drawn + ["}"]
        final = os.path.join(tmp, "final.dot")
        open(final, "w").write("\n".join(out) + "\n")
        if os.environ.get("KEEP_DOT"):
            open(os.environ["KEEP_DOT"], "w").write("\n".join(out) + "\n")
        subprocess.run(["neato", "-n2", "-Tsvg", final, "-o", OUT + ".svg"], check=True)
        subprocess.run(["neato", "-n2", "-Tpng", "-Gdpi=150", final, "-o", OUT + ".png"], check=True)
    print(f"wrote {OUT}.svg and .png  ({len(drawn)} lines drawn, {hidden} plumbing lines listed in the note)")


if __name__ == "__main__":
    main()
