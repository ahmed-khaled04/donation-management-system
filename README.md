# Impact Hub: NGO Management System

CSE336 Software Design Patterns, Phase 2. Java 25 · JavaFX 21 · SQLite · Maven

- Requirements and design: [docs/T25-SRS.pdf](docs/T25-SRS.pdf) (source: `docs/srs/SRS.html`)
- Class diagram: [docs/class-diagram/](docs/class-diagram/)

## Run

Requires a **JDK 25 or newer**. The Maven Wrapper downloads Maven and the
project dependencies on the first run, so an internet connection is needed.

**macOS:** double-click `start-app.command`. It starts the JavaFX desktop
application and locates Homebrew Java even when launched from Finder. Keep
the terminal window open while using the app.

**Terminal:**

```bash
cd "/path/to/donation-management-system"
./mvnw javafx:run   # opens the desktop app; creates impacthub.db on first run
```

On Windows, use `mvnw.cmd javafx:run`. If Maven is already installed,
`mvn javafx:run` also works. In an IDE, import `pom.xml` as a Maven project
and run the `javafx:run` Maven goal.

To run the existing tests:

```bash
./mvnw test
```

Tests use `target/test.db`, separately from your application data.

On the dashboard, click **Log in**. Sample accounts use password `1234`:
`sara@mail.com`, `omar@mail.com` (donors), `ali@mail.com`, `mona@mail.com`
(volunteers), `fatma@mail.com`, `hassan@mail.com` (beneficiaries) and
`admin@impacthub.org` (admin, added to any database that has no admin).
Log in as `admin@impacthub.org` to open management services. The admin can
create staff accounts from **Admin**. Staff and admins can open **People**,
**Donations**, **Events**, **Volunteers**, **Beneficiaries**, **Messages** and **Lookup tables**.
Only an admin can open **Admin** (overview, users and staff accounts, reports,
undo/redo). Donor, volunteer, and beneficiary accounts cannot open management
windows. See [Proxy and roles](docs/phase2-proxy-roles.md).

Notifications and receipts are printed in the terminal. Application records
are saved in `impacthub.db` in this project folder. To reset the sample data,
close the app and delete that database file.

## Packages

| Package | Owner |
|---|---|
| `persistence`, `people`, `lookup` | Sais (@saifeldinsais) |
| `observer`, `notification` | Khaled (@ahmed-khaled04) |
| `donation`, `notification.channels` | Dahy (@Mohamed-Dahy) |
| `event`, `volunteer` (service, assignment, controller) | Seif (@seif-elden) |
| `donation.receipt`, `event.ticket`, `volunteer` (view, certificate) | Yousef (@YoussifSameh2004) |
| `beneficiary` | Tobgi (@tob-git) |
| `admin` (Phase 2: Facade, admin page), Messages window | Sais (@saifeldinsais) |
| `notification.adapters` (Phase 2: Adapter) | Khaled (@ahmed-khaled04) |
| `report` (Phase 2: Template Method) | Dahy (@Mohamed-Dahy) |
| `event.state` (Phase 2: State) | Seif (@seif-elden) |
| `command` (Phase 2: Command) | Yousef (@YoussifSameh2004) |
| `security` and roles (Phase 2: Proxy) | Tobgi (@tob-git) |
