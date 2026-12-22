# Phase 2: Tobgi — Proxy and roles

## Access rules

| Window | Allowed roles |
| --- | --- |
| People, Donations, Events, Volunteers, Beneficiaries, Lookup tables | STAFF, ADMIN |
| Admin | ADMIN |
| Login and signup | Available while logged out |

Denied requests show a dashboard message without constructing the requested
management window. Login and signup remain separate from protected services.

## Implementation

- `Role` defines ADMIN, STAFF, DONOR, VOLUNTEER, BENEFICIARY.
  Each `Person` subtype returns its own role. `Staff` also stores a position.
- `Session.hasRole()` checks the current account, returns false when logged out,
  and does not treat ADMIN as STAFF implicitly. Allowlists name both roles when
  both should be permitted. Null logins are rejected without replacing an account.
- `ProtectedViewProxy` implements the same `View` interface as the real windows.
  It checks access before every `show()` and `showMessage()` call. Its supplier
  creates the real view only on the first permitted `show()`; later calls on that
  proxy reuse the view. Messages do not create a window. The allowlist is copied.
- `DashboardController.openService()` routes management suppliers through the
  proxy. The existing Admin proxy in `App` further restricts that page to ADMIN.
  Account changes close the previous account's open windows, including a direct
  switch between two logged-in accounts.
- `DistributionService.cancelDistribution()` was already merged in main
  (commits `428484b` and `136a307`). It deletes the distribution, restores its
  quantity using the latest saved stock, saves the resource, and notifies
  observers. Repeated cancellation is refused. This work preserves that code.

The role classes and initial proxy were already present in main. This branch
finishes dashboard enforcement, guards message forwarding, validates session
inputs, and adds regression tests rather than duplicating existing classes.

## Verification

The full suite passed: **205 tests, 0 failures, 0 errors, 0 skipped**.
Relevant coverage includes `ProtectedViewProxyTest`, `SessionRolesTest`,
`DashboardControllerTest`, and the existing `DistributionServiceTest`.

The available Maven runtime used JDK 23, so validation used:

```sh
mvn -q -Dmaven.compiler.release=23 -Djavafx.cachedir="$PWD/target/javafx" test
```

The project's Java 25 setting remains unchanged. On JDK 25, run `mvn -q test`.
JavaFX dashboard tests require a display; the successful run used desktop access.
This proxy protects desktop window entry points; it does not add role checks to
every service method.

## Quick demo

1. Log in as a donor and click Donations: access is denied.
2. Log in as the sample admin (`admin@impacthub.org`, password `1234`).
   Management services and Admin open.
3. Create a staff account from Admin, log out, and log in as that staff member.
   Management services open; Admin is denied.
4. Log out: open management windows close, and service access is denied.

For the pattern explanation: `View` is the subject, the management windows are
real subjects, and `ProtectedViewProxy` is both a protection proxy (role check)
and a virtual proxy (lazy creation). The supplier postpones construction until
authorized; the session supplies the current role at the time of each call.
