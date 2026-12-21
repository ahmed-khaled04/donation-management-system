# Phase 2 — work split and commit plan (6 members)

Phase 2 items from the brief: **Command, Adapter, Facade, Template Method, State, Proxy, Admin pages, core module management, whole system working** (Iterator was cancelled).
We also align the Phase 1 patterns with the course: **Observer** (Lecture 4 names) and **Factory Method** (Lecture 6 / Labs 4–5).

Each person keeps the packages they owned in Phase 1, so nobody edits someone else's files without asking.
Everyone still has to understand **all** patterns: the oral is individual and covers all of them.

The diagrams are in `docs/class-diagram/`. The source is `NGO_UML_class_diagram.mmd`; after editing it, run `python3 docs/class-diagram/build_diagrams.py` to regenerate every picture.

---

## 1. Who owns which diagram and pattern

| Member | Phase 2 pattern(s) | Diagrams they own and explain | New / changed classes |
|---|---|---|---|
| **Sais** | Facade + Admin page + integration | `13-facade-admin`, `06-singleton`, `07-mvc-lookups`, full `NGO_UML_class_diagram` | `ImpactHubFacade`, `AdminOverview`, `AdminView`, `AdminController`, `App` wiring |
| **Khaled** | Adapter + Observer alignment | `09-adapter`, `03-observer` | `EmailAdapter`, `SmsAdapter`, `SmtpMailClient`, `SmsGatewayClient`; `Subject.registerObserver`, `-subject` in every observer |
| **Dahy** | Template Method + donation Factory Method | `12-template-method`, `05-factory` (donation half) | `ReportGenerator`, `TaxStatementReport`, `VolunteerHoursReport`, `EventAttendanceReport`, `ImpactSummaryReport`; abstract `DonationFactory` + `Online/Check/InKindDonationFactory` |
| **Seif** | State + event Factory Method | `08-state`, `08-state-machine`, `05-factory` (event half) | `EventState`, `PlannedState`, `OngoingState`, `CompletedState`, `CancelledState`; `Event` state fields; abstract `EventFactory` + `Fundraiser/Workshop/OutreachFactory`; `EventService.start/complete/cancelEvent`; `VolunteerService.unassign/removeHours` |
| **Yousef** | Command | `11-command`, `04-decorator` | `Command`, `CommandInvoker`, `NoCommand`, `MacroCommand`, `ChangeEventDateCommand`, `AssignVolunteerCommand`, `LogHoursCommand`, `RecordDistributionCommand`; `-invoker` + `undo()` in the Event/Volunteer/Beneficiary controllers |
| **Tobgi** | Proxy + roles | `10-proxy`, `02-strategy` | `ProtectedViewProxy`, `Role`, `Admin`, `Staff`, `Person.getRole()`, `Session.hasRole()`; `DistributionService.cancelDistribution` |

New packages: `impacthub.notification.adapters` (Khaled), `impacthub.report` (Dahy), `impacthub.event.state` (Seif), `impacthub.command` (Yousef), `impacthub.security` (Tobgi), `impacthub.admin` (Sais).

---

## 2. Order of work (dependencies)

```
Day 1  Sais     ── commits the updated diagrams (docs only)          ── merge first
Day 1  Khaled   ── Observer rename (touches every service: merge FAST, small PR)
Day 2+ Seif, Dahy, Tobgi, Khaled(adapter)  ── in parallel, each in own package
Day 4+ Yousef   ── Command (needs Seif's + Tobgi's undo receiver methods)
Day 5+ Sais     ── Facade + Admin page (needs reports, invoker, roles/proxy)
Last   Sais     ── integration, full test run, final diagram regeneration
```

Merge order into `main`: **Sais(docs) → Khaled(observer) → Seif / Dahy / Tobgi / Khaled(adapter) → Yousef → Sais(facade+admin) → Sais(integration)**.
Before every PR: `git pull --rebase origin main`, then `mvn -q test` must pass.

---

## 3. Branches and commits per member

Commit message style: `type(scope): what changed` — types `feat`, `refactor`, `test`, `docs`, `fix`.

### Sais — `phase2/facade-admin`
1. `docs(diagram): align all patterns with the course and add Phase 2 patterns` (the diagram files + `build_diagrams.py` + this plan) — **on its own branch `phase2/diagrams`, merged first**
2. `feat(admin): add AdminOverview DTO`
3. `feat(admin): add ImpactHubFacade over the five services`
4. `feat(admin): add AdminView with overview, users, history and report tabs`
5. `feat(admin): add AdminController using the facade and the command invoker`
6. `feat(app): open the admin page through ProtectedViewProxy for ADMIN only`
7. `test(admin): facade overview, create staff and delete user`
8. `chore(integration): wire all Phase 2 modules in App and fix merge issues`
9. `docs(diagram): regenerate diagrams from the final code`

### Khaled — `phase2/observer-align` then `phase2/adapter`
1. `refactor(observer): rename addObserver to registerObserver in Subject and all subjects` — **small PR, merge on day 1**
2. `refactor(observer): concrete observers keep a subject reference and register in the constructor`
3. `feat(notification): add SmtpMailClient and SmsGatewayClient (adaptees)`
4. `feat(notification): add EmailAdapter and SmsAdapter implementing NotificationStrategy`
5. `refactor(notification): NotificationService registers the adapters for EMAIL and SMS`
6. `test(notification): adapters translate send() into the client calls`

### Dahy — `phase2/factory-method-donation` then `phase2/template-method`
1. `refactor(donation): make DonationFactory an abstract creator with createDonation()`
2. `feat(donation): add Online, Check and InKind donation factories`
3. `refactor(donation): DonationService picks the creator from its factories map`
4. `feat(report): add ReportGenerator with final generate(), header(), footer() and the includeSignature() hook`
5. `feat(report): add TaxStatementReport (overrides the hook)`
6. `feat(report): add VolunteerHoursReport, EventAttendanceReport, ImpactSummaryReport`
7. `refactor(donation): generateTaxStatement uses TaxStatementReport`
8. `test(report): each report follows the template order; factory method creates the right type`

### Seif — `phase2/state` then `phase2/factory-method-event`
1. `feat(event): add EventState interface (one method per action)`
2. `feat(event): add Planned, Ongoing, Completed and Cancelled states holding their Event`
3. `refactor(event): Event creates its four states, delegates actions to the current state, adds setState()`
4. `feat(event): add startEvent, completeEvent and cancelEvent to EventService and EventController`
5. `feat(volunteer): add unassign() and removeHours() for undo`
6. `refactor(event): make EventFactory an abstract creator with Fundraiser, Workshop and Outreach factories`
7. `test(event): allowed and refused actions in each state; transitions`

### Yousef — `phase2/command` (start after Seif #5 and Tobgi #4 are merged)
1. `feat(command): add Command interface and NoCommand`
2. `feat(command): add CommandInvoker with setCommand, executeCommand, undo and redo stacks`
3. `feat(command): add ChangeEventDateCommand and AssignVolunteerCommand`
4. `feat(command): add LogHoursCommand and RecordDistributionCommand`
5. `feat(command): add MacroCommand and VolunteerController.assignTeam()`
6. `feat(ui): add Undo buttons to the Event, Volunteer and Beneficiary views`
7. `test(command): execute/undo/redo for each command; macro undoes in reverse order`

### Tobgi — `phase2/proxy-roles`
1. `feat(people): add Role enum and Person.getRole()`
2. `feat(people): add Admin and Staff, and Session.hasRole()`
3. `feat(security): add ProtectedViewProxy (creates the real view only when allowed)`
4. `feat(beneficiary): add DistributionService.cancelDistribution() for undo`
5. `refactor(dashboard): DashboardController opens every window through the proxy`
6. `test(security): proxy blocks a donor, allows staff/admin, creates the view lazily`

---

## 4. Rules for the team
- One branch per item above; open a PR to `main`; one teammate reviews before merging.
- Only touch your own packages. If you need a method in someone else's class, ask them to add it (see the receiver methods for Seif and Tobgi).
- Never hand-edit the `.dot` / `.svg` / `.png` diagram files: edit the `.mmd` and run `build_diagrams.py`.
- Keep `mvn -q test` green before every push.
