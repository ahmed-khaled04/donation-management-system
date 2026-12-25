"""Builds every class-diagram picture from ONE source: NGO_UML_class_diagram.mmd.

    python3 docs/class-diagram/build_diagrams.py

Needs Graphviz (`dot` and `neato`). It writes:
  * NGO_UML_class_diagram.dot          - the whole model in Graphviz form
  * 02-..13-*.dot/.svg/.png             - one diagram per pattern (same classes, same lines)
  * 08-state-machine.dot/.svg/.png     - UML state machine of the event lifecycle
  * NGO_UML_class_diagram.svg/.png     - the full diagram (via render_full_diagram.py)

Edit only the .mmd file, then run this script, so the pictures never drift apart.
"""
import html, os, re, subprocess

HERE = os.path.dirname(os.path.abspath(__file__))
MMD = os.path.join(HERE, "NGO_UML_class_diagram.mmd")
DOT = os.path.join(HERE, "NGO_UML_class_diagram.dot")

# namespace in the .mmd -> (cluster id, title, title colour, fill, header colour, border colour)
MODULES = {
    "Observer_Pattern": ("OBS", "OBSERVERS | OBSERVER", "#6f674a", "#fff8dc", "#f7e7a6", "#c0b481"),
    "Notifications_Strategy": ("NOTI", "NOTIFICATIONS | STRATEGY + ADAPTER", "#55676c", "#e6f6fa", "#bde5f0", "#93b2bb"),
    "People": ("PEOPLE", "PEOPLE | ROLES", "#54675b", "#e7f7ed", "#bce6cb", "#92b39e"),
    "Donations_FactoryMethod_Decorator": ("DON", "DONATIONS | FACTORY METHOD + DECORATOR", "#635e6d", "#f1ecfb", "#dcd1f4", "#aba3be"),
    "Events_FactoryMethod_Decorator_State": ("EVT", "EVENTS | FACTORY METHOD + DECORATOR + STATE", "#6f595d", "#fdebef", "#f7c6d0", "#c09aa2"),
    "Beneficiaries_Strategy": ("AID", "BENEFICIARIES | STRATEGY", "#70634c", "#fff3e0", "#f9ddaa", "#c2ac84"),
    "Volunteers": ("VOL", "VOLUNTEERS", "#665c6c", "#f3e9fa", "#e3cdf2", "#b19fbc"),
    "Lookups_CRUD": ("LOOK", "LOOKUP TABLES | CRUD", "#655b4c", "#f3efe8", "#e2d6c3", "#b3a58e"),
    "Views_MVC": ("VIEW", "VIEW | MVC + ADMIN PAGE", "#5d6570", "#eaf2ff", "#cfe2fb", "#a1b0c3"),
    "Controllers_MVC": ("CTRL", "CONTROLLER | MVC + ADMIN", "#706154", "#fff1e5", "#fad9bc", "#c3a992"),
    "Persistence_Singleton": ("PERS", "PERSISTENCE | DAO + SINGLETON", "#5f6265", "#f0f2f5", "#d5dae2", "#a6aab0"),
    "Dashboard_ActivityLog": ("ACT", "DASHBOARD | ACTIVITY LOG", "#62674a", "#f6f9e4", "#e3ecb8", "#b4bb92"),
    "Validation_Rules": ("VAL", "VALIDATION", "#585c70", "#eceefd", "#c9cff5", "#a0a5c4"),
    "Commands_Command": ("CMD", "COMMANDS | COMMAND", "#6e5a52", "#fdeee8", "#f6cdbd", "#c09a8c"),
    "Reports_TemplateMethod": ("RPT", "REPORTS | TEMPLATE METHOD", "#655770", "#f6ecf9", "#e4c8ef", "#b097bd"),
    "Security_Proxy": ("PROXY", "SECURITY | PROXY", "#6f5252", "#fdecec", "#f4c4c4", "#c09494"),
    "Admin_Facade": ("FAC", "ADMIN | FACADE", "#4f6470", "#e7f4fb", "#bfe1f2", "#8fb0c0"),
}
STEREO = {"Interface": "interface", "Abstract": "abstract", "enumeration": "enumeration", "Singleton": "singleton",
          "Adapter": "adapter", "External": "external library", "Invoker": "invoker", "Proxy": "proxy",
          "Facade": "facade"}
ITALIC = {"Interface", "Abstract"}
# Mermaid cannot print {final}; these are drawn with it (the .mmd says so in a note).
titles = {}  # display names of generic classes, e.g. GenericDAO<T>
FINAL = {"ReportGenerator": {"generate", "header", "footer"}}

# One diagram per pattern: (file, subtitle, classes)
PATTERNS = [
    ("02-strategy", "Strategy pattern - notification channels and impact evaluation",
     "ThankYouObserver AttendeeNotificationObserver NotificationService NotificationStrategy EmailStrategy SmsStrategy "
     "SocialMediaStrategy Channel Message Person DistributionService Distribution ImpactEvaluator ImpactEvaluationStrategy "
     "FoodAidImpactStrategy EducationImpactStrategy ImpactReport BeneficiaryController"),
    ("03-observer", "Observer pattern - services, session and the activity log",
     "Subject Observer ReceiptObserver ThankYouObserver StatsObserver AttendeeNotificationObserver StockObserver ChangeEvent "
     "VolunteerNotificationObserver BeneficiaryNotificationObserver Assignment MessageController "
     "NotificationService Message Person Donor PersonService Session DonationService Donation Receipt EventService Event "
     "DistributionService Distribution Resource VolunteerService LookupController DashboardController ActivityLogService ActivityEntry"),
    ("04-decorator", "Decorator pattern - receipts and tickets",
     "ReceiptObserver Person DonationService Donation Receipt BasicReceipt ReceiptDecorator TaxInfoDecorator "
     "ThankYouNoteDecorator EventService Event Ticket BasicTicket TicketDecorator VipDecorator MealDecorator"),
    ("05-factory", "Factory Method pattern - each creator subclass decides which donation / event to create",
     "Donor DonationService DonationFactory OnlineDonationFactory CheckDonationFactory InKindDonationFactory Donation "
     "OnlineDonation CheckDonation InKindDonation EventService EventFactory FundraiserFactory WorkshopFactory OutreachFactory "
     "Event Fundraiser Workshop Outreach"),
    ("06-singleton", "Singleton pattern - the shared database connection",
     "PersonService DonationService EventService DistributionService VolunteerService EventController BeneficiaryController "
     "VolunteerController LookupController GenericDAO DatabaseManager ActivityLogService"),
    ("07-mvc-lookups", "MVC architecture and CRUD lookup tables",
     "Volunteer PersonService Session DonationService EventService DistributionService Resource Need VolunteerService Skill "
     "ResourceCategory View DonationView EventView BeneficiaryView VolunteerView PersonView LookupView MessageView DashboardView AdminView "
     "DonationController EventController BeneficiaryController VolunteerController PersonController LookupController "
     "MessageController DashboardController AdminController GenericDAO ActivityLogService ActivityEntry"),
    ("08-state", "State pattern - the event (context) delegates to its current state; every state knows its event",
     "Person Event Workshop EventStatus EventState PlannedState OngoingState CompletedState CancelledState EventService EventController"),
    ("09-adapter", "Adapter pattern - real e-mail and SMS providers (adaptees) behind NotificationStrategy (target)",
     "NotificationService NotificationStrategy EmailStrategy SmsStrategy SocialMediaStrategy EmailAdapter SmsAdapter "
     "SmtpMailClient SmsGatewayClient Message Channel Person"),
    ("10-proxy", "Proxy pattern - View is the subject, each window the real subject, ProtectedViewProxy the proxy",
     "View ProtectedViewProxy Session Person Role Admin Staff Donor Volunteer Beneficiary DashboardController AdminView "
     "DonationView LookupView"),
    ("11-command", "Command pattern - controllers (client) give commands to the invoker; services are the receivers",
     "Command CommandInvoker NoCommand MacroCommand ChangeEventDateCommand AssignVolunteerCommand LogHoursCommand "
     "RecordDistributionCommand CreateStaffCommand ImpactHubFacade EventService VolunteerService DistributionService "
     "EventController VolunteerController BeneficiaryController AdminController"),
    ("12-template-method", "Template Method pattern - one final skeleton for every report, with a hook",
     "ReportGenerator Note_ReportGenerator TaxStatementReport VolunteerHoursReport EventAttendanceReport ImpactSummaryReport "
     "Donor Donation Volunteer Assignment Event Ticket ImpactReport DonationService ImpactHubFacade"),
    ("13-facade-admin", "Facade pattern and the admin page - AdminController (client) talks only to the facade",
     "ImpactHubFacade AdminOverview PersonService DonationService EventService VolunteerService DistributionService "
     "ReportGenerator AdminView AdminController CommandInvoker Command CreateStaffCommand View Role Resource"),
]

HEADER = """digraph G {{
  graph [layout=dot, rankdir=LR, splines=true, overlap=false, compound=true, newrank=true,
         nodesep=0.45, ranksep=1.1, remincross=true, mclimit=4, pad=0.5, bgcolor="#fcfbf8", fontname="Helvetica,sans-Serif",
         labelloc=t, labeljust=l, style="rounded,filled", penwidth=2,
         label=<<FONT POINT-SIZE="30" COLOR="#263147"><B>UML Class Diagram</B></FONT><BR ALIGN="LEFT"/><FONT POINT-SIZE="17" COLOR="#6a7489">{sub}</FONT><BR ALIGN="LEFT"/> <BR ALIGN="LEFT"/>>];
  node [shape=plain, fontname="Helvetica,sans-Serif", fontsize=11];
  edge [fontname="Helvetica,sans-Serif", fontsize=10, fontcolor="#4a5468", penwidth=1.7, arrowsize=1.2];
"""
FULL_SUB = ("NGO Management System &#160;·&#160; MVC &#160;·&#160; Strategy &#160;·&#160; Observer &#160;·&#160; Decorator "
            "&#160;·&#160; Factory Method &#160;·&#160; Singleton &#160;·&#160; CRUD Lookup Tables &#160;·&#160; <B>Phase 2:</B> "
            "State &#160;·&#160; Adapter &#160;·&#160; Proxy &#160;·&#160; Command &#160;·&#160; Template Method &#160;·&#160; Facade")

EDGE_STYLE = {
    "<|..": 'dir="back", arrowtail="empty", color="#36425c", style="dashed"',   # realization
    "<|--": 'dir="back", arrowtail="empty", color="#36425c"',                   # inheritance
    "*--": 'dir="back", arrowtail="diamond", color="#36425c"',                  # composition
    "o-->": 'dir="both", arrowtail="odiamond", arrowhead="vee", color="#36425c"',
    "o--": 'dir="back", arrowtail="odiamond", color="#36425c"',                 # aggregation
    "-->": 'arrowhead="vee", color="#4d5b78"',                                  # association
    "..>": 'arrowhead="vee", color="#6b7690", style="dashed"',                  # dependency
    "--": 'arrowhead="none", color="#4d5b78"',                                  # link
    "..": 'arrowhead="none", color="#6b7690", style="dashed"',                  # note link
}
REL = re.compile(r'^\s*(\w+)\s+(?:"([^"]*)"\s+)?(<\|\.\.|<\|--|\*--|o-->|o--|-->|\.\.>|--)\s+(?:"([^"]*)"\s+)?(\w+)(?:\s*:\s*(.*))?$')


def generics(t):
    while "~" in t:
        t2 = re.sub(r"~([^~]*)~", r"<\1>", t, count=1)
        if t2 == t:
            break
        t = t2
    return t


def member(cls, line):
    """'+name(a: T) Ret*' -> ('+name(a: T): Ret', abstract?, static?)"""
    line = generics(line.strip())
    abstract = line.endswith("*")
    static = line.endswith("$")
    line = line.rstrip("*$").rstrip()
    if "(" in line:
        sig, ret = line[:line.rindex(")") + 1], line[line.rindex(")") + 1:].strip()
        line = f"{sig}: {ret}" if ret else sig
        name = re.match(r"[+\-#~]?(\w+)\(", sig).group(1)
        if name in FINAL.get(cls, ()):
            line += " {final}"
    return line, abstract, static


def parse():
    text = open(MMD).read()
    classes, order, ns_of, stereo, edges, notes = {}, [], {}, {}, [], {}
    titles.clear()
    ns = None
    lines = text.splitlines()
    i = 0
    while i < len(lines):
        l = lines[i].strip()
        m = re.match(r"namespace (\w+) \{", l)
        if m:
            ns = m.group(1); i += 1; continue
        m = re.match(r"class (\w+)(~\w+~)? \{", l)
        if m:
            name = m.group(1); members = []
            if m.group(2):
                titles[name] = name + generics(m.group(2))
            i += 1
            while lines[i].strip() != "}":
                if lines[i].strip() and not lines[i].strip().startswith("%%"):
                    members.append(lines[i].strip())
                i += 1
            classes[name] = members; order.append(name); ns_of[name] = ns
            i += 1; continue
        m = re.match(r"<<(\w+)>> (\w+)$", l)
        if m:
            stereo[m.group(2)] = m.group(1); i += 1; continue
        m = re.match(r'note for (\w+) "(.*)"$', l)
        if m:
            notes[m.group(1)] = m.group(2); i += 1; continue
        m = REL.match(l)
        if m:
            edges.append(m.groups())
        i += 1
    for a, _, _, _, b, _ in edges:
        for n in (a, b):
            assert n in classes, f"relationship names unknown class {n}"
    return classes, order, ns_of, stereo, edges, notes


def node_html(name, members, st, mod):
    _, _, _, _, head_col, border = mod
    head = ""
    if st:
        head += f'<FONT POINT-SIZE="9" COLOR="#55607a">«{STEREO.get(st, st.lower())}»</FONT><BR/>'
    t = f"<B>{html.escape(titles.get(name, name))}</B>"
    head += f"<I>{t}</I>" if st in ITALIC else t
    attrs, meths = [], []
    for raw in members:
        txt, abstract, static = member(name, raw)
        txt = html.escape(txt, quote=False)
        if static:
            txt = f"<U>{txt}</U>"
        if abstract:
            txt = f"<I>{txt}</I>"
        (meths if "(" in raw else attrs).append(txt + '<BR ALIGN="LEFT"/>')
    rows = f'<TR><TD BGCOLOR="{head_col}" STYLE="ROUNDED" CELLPADDING="4">{head}</TD></TR>'
    parts = [f'<TR><TD ALIGN="LEFT" BALIGN="LEFT">{"".join(b)}</TD></TR>' for b in (attrs, meths) if b]
    rows += "<HR/>".join(parts)
    return (f'    {name} [label=<<TABLE BORDER="1" CELLBORDER="0" CELLSPACING="1" CELLPADDING="3" STYLE="ROUNDED" '
            f'BGCOLOR="white" COLOR="{border}">{rows}</TABLE>>];')


def note_html(name, text):
    body = html.escape(text).replace("; ", ';<BR ALIGN="LEFT"/>')
    return (f'    Note_{name} [label=<<TABLE BORDER="0" CELLPADDING="6"><TR><TD ALIGN="LEFT" BALIGN="LEFT">'
            f'{body}</TD></TR></TABLE>>, shape="note", '
            f'style="filled", fillcolor="#fffbe6", color="#c9b458", fontsize="11"];')


def edge_line(e):
    a, ma, op, mb, b, lab = e
    lab = (lab or "").strip()
    if mb and mb != "1":
        lab = (lab + " " + ("*" if mb == "0..*" else mb)).strip()
    st = EDGE_STYLE[op] + (f', label="{lab}"' if lab else "")
    return f"  {a} -> {b} [{st}];"


def build_dot(sub, keep, classes, order, ns_of, stereo, edges, notes):
    out = [HEADER.format(sub=sub).rstrip("\n")]
    for nsname, mod in MODULES.items():
        names = [n for n in order if ns_of[n] == nsname and n in keep]
        note_names = [n for n in notes if ns_of[n] == nsname and f"Note_{n}" in keep]
        if not names and not note_names:
            continue
        cid, title, lc, fill, head, _ = mod
        out.append(f"  subgraph cluster_{cid} {{")
        out.append(f'    label=<<FONT POINT-SIZE="15" COLOR="{lc}"><B>{title}</B></FONT>>; '
                   f'fillcolor="{fill}"; color="{head}"; margin=14;')
        out += [node_html(n, classes[n], stereo.get(n), mod) for n in names]
        out += [note_html(n, notes[n]) for n in note_names]
        out.append("  }")
    for e in edges:
        if e[0] in keep and e[4] in keep:
            out.append(edge_line(e))
    for n in notes:
        if n in keep and f"Note_{n}" in keep:
            out.append(f'  {n} -> Note_{n} [{EDGE_STYLE[".."]}];')
    out.append("}")
    return "\n".join(out) + "\n"


STATE_MACHINE = """digraph SM {
  graph [rankdir=LR, bgcolor="#fcfbf8", pad=0.5, nodesep=0.8, ranksep=1.2, fontname="Helvetica,sans-Serif",
         labelloc=t, labeljust=l,
         label=<<FONT POINT-SIZE="30" COLOR="#263147"><B>UML State Machine</B></FONT><BR ALIGN="LEFT"/><FONT POINT-SIZE="17" COLOR="#6a7489">Event lifecycle - each state is one State-pattern class (PlannedState, OngoingState, CompletedState, CancelledState)</FONT><BR ALIGN="LEFT"/> <BR ALIGN="LEFT"/>>];
  node [shape=box, style="rounded,filled", fillcolor="#fdebef", color="#c09aa2", penwidth=2, fontname="Helvetica,sans-Serif", fontsize=13];
  edge [fontname="Helvetica,sans-Serif", fontsize=11, color="#4d5b78", fontcolor="#4a5468", penwidth=1.7, arrowhead=vee];
  start [shape=circle, label="", width=0.3, height=0.3, style=filled, fillcolor="#263147", color="#263147"];
  end1 [shape=doublecircle, label="", width=0.25, height=0.25, style=filled, fillcolor="#263147", color="#263147"];
  Planned [label=<<B>Planned</B><BR/><FONT POINT-SIZE="10">register() / sellTicket() (until full)<BR/>changeDate()</FONT>>];
  Ongoing [label=<<B>Ongoing</B><BR/><FONT POINT-SIZE="10">markAttendance()</FONT>>];
  Completed [label=<<B>Completed</B><BR/><FONT POINT-SIZE="10">everything refused</FONT>>];
  Cancelled [label=<<B>Cancelled</B><BR/><FONT POINT-SIZE="10">everything refused</FONT>>];
  start -> Planned [label="createEvent()"];
  Planned -> Ongoing [label="start()"];
  Planned -> Cancelled [label="cancel()"];
  Ongoing -> Completed [label="complete()"];
  Ongoing -> Cancelled [label="cancel()"];
  Completed -> end1;
  Cancelled -> end1;
}
"""


def render(path):
    base = path[:-4]
    subprocess.run(["dot", "-Tsvg", path, "-o", base + ".svg"], check=True)
    subprocess.run(["dot", "-Tpng", "-Gdpi=150", path, "-o", base + ".png"], check=True)


def main():
    model = parse()
    classes, order, ns_of, stereo, edges, notes = model
    unknown = set(ns_of.values()) - set(MODULES)
    assert not unknown, f"add these namespaces to MODULES: {unknown}"
    everything = set(order) | {f"Note_{n}" for n in notes}
    open(DOT, "w").write(build_dot(FULL_SUB, everything, *model))
    for fname, sub, names in PATTERNS:
        keep = set(names.split())
        missing = {n for n in keep if n not in classes and not n.startswith("Note_")}
        assert not missing, f"{fname}: unknown classes {missing}"
        path = os.path.join(HERE, fname + ".dot")
        open(path, "w").write(build_dot(html.escape(sub), keep, *model))
        render(path)
    sm = os.path.join(HERE, "08-state-machine.dot")
    open(sm, "w").write(STATE_MACHINE)
    render(sm)
    subprocess.run(["python3", os.path.join(HERE, "render_full_diagram.py")], check=True)
    print(f"{len(order)} classes, {len(edges)} relationships, {len(PATTERNS)} pattern diagrams + state machine")


if __name__ == "__main__":
    main()
