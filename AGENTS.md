# Vaadin-on-Kotlin Security Demo for Vaadin — AGENTS.md

## What this is

Demonstrates a secured Vaadin-on-Kotlin-based application. Uses [Vaadin Simple Security](https://github.com/mvysny/vaadin-simple-security)
library. Requires Java 21+.

## Promises

- **No Spring.** Access control comes from Vaadin Simple Security, the app from a Vaadin Boot `main()`; the demo exists to show both without Spring Security or a DI container.
- **Runs with nothing installed.** In-memory H2 seeded at startup, no external service: a clone plus `./gradlew run` is the whole setup.

## Design docs

| File | Owns | Loaded |
|---|---|---|
| `README.md` | the pitch, the seeded users and their roles, which role may open which route, the login flow | — |
| `AGENTS.md` (this) | promises, invariants, the module map, conventions, commands | every turn |
| doc comments | what one symbol does and why it is shaped so | at the symbol |

Every fact lives in exactly one of these; the others link to it.

## Invariants

- **Every `@Route` and every parent layout carries an access annotation** (`@PermitAll`, `@RolesAllowed`, `@AnonymousAllowed`). One without is denied to everyone; Vaadin 25 no longer lets a child route's annotation grant access through its layout.
- **`META-INF/services/com.vaadin.flow.server.VaadinServiceInitListener` names `AppServiceInitListener`.** Rename or move the class without that line and no route is access-checked, silently.
- **`LoginService` comes from `Session.loginService` only**, never a constructor. A fresh instance is not the session's, so its login is lost.
- **Table and column names in `db/migration/*.sql` match the ktorm `Table` names case-exactly** (`hashedPassword`). ktorm quotes identifiers, and the H2 URL's `DATABASE_TO_UPPER=FALSE` is what keeps H2 from upper-casing the DDL's.
- **`AppShell` is the one `AppShellConfigurator`; app-shell annotations (`@PWA`, `@Push`, `@Viewport`, …) go on it.** Vaadin refuses to start with a second implementor, or with such an annotation on any other class.
- **`src/main/resources/webapp/ROOT` stays.** Vaadin Boot finds the webapp folder by that marker and fails startup without it.
- **`settings.gradle.kts` keeps `rootProject.name = "vok-security-demo"`.** The `Procfile` starts `build/install/vok-security-demo/bin/vok-security-demo` and the Dockerfile unpacks `vok-security-demo.tar`; without the line, both names become the checkout folder's.

## Module map

- `com.vaadin.securitydemo` — the entry point `Main`, `Bootstrap` (data source, Flyway, seeded users; the app shell), the access-control hook `AppServiceInitListener`, `MainLayout`.
- `com.vaadin.securitydemo.security` — the login route, `LoginService`, the `User` entity and its `Users` table.
- `com.vaadin.securitydemo.welcome`, `.user`, `.admin` — one route each, gated per README.
- `src/main/resources/db/migration/` — Flyway migrations, run by `Bootstrap` at every start.
- `src/main/resources/webapp/` — static files from the context root; the `ROOT` marker.
- `src/main/frontend/` — `index.html`, the page Vite bootstraps; `generated/` is Vaadin's build output, gitignored.
- `src/test/kotlin` — Karibu tests mirroring the main packages, on the `AbstractAppTest` base.

## Conventions

- **Kotlin on JDK 21, Vaadin Flow on Vaadin Boot.** Embedded Jetty from `main()`; no servlet container to deploy into, no `web.xml`.
- **UI in Karibu-DSL:** a route or layout is a `KComposite` whose `ui { }` block builds the tree.
- **Persistence: ktorm through VoK-DB.** An entity is an `ActiveEntity` interface plus a `Table` object; queries run in `db { }`; a grid takes `Table.dataProvider` and ktorm-vaadin's filter components.
- **A schema change is a new `V<NN>__<Name>.sql`** in `db/migration/`; the database is in-memory, recreated on each start.
- **Roles are `ROLE_`-prefixed names, comma-separated in `users.roles`**, and `@RolesAllowed` spells them the same.
- **Dependency versions live in `gradle/libs.versions.toml`**; only the Kotlin plugin's sits in `build.gradle.kts`.
- **Tests: Karibu-Testing, no browser, never Jetty.** Extend `AbstractAppTest` (runs `Bootstrap` per class, `MockVaadin` per test); `login("user")` / `login("admin")` signs in a seeded user; a test reading an access-denied message branches on `isProductionMode`, since CI runs the tests in production mode, where the message is empty.
- **Logging: SLF4J to slf4j-simple**, levels in `src/main/resources/simplelogger.properties`; quiet a chatty dependency there by its logger name, never by raising the default level.
- **Hosted on [v-herd.app](https://mvysny.github.io/shepherd-traefik/user/)**, which builds the pushed commit with the Heroku Gradle buildpack and ignores the Dockerfile: `./gradlew stage` (the task name turns production mode on), then the `Procfile`'s `web:` line, on `$PORT` through `SERVER_PORT`; `system.properties` pins JDK 21. The Procfile's `-Xmx200m` fits the 256 MB memory limit set in the v-herd admin; change them together.

## Commands

```bash
./gradlew                                    # clean build (the configured default tasks), dev mode; `check` also runs design/verify_design_tripwires.sh
./gradlew run                                # the app on http://localhost:8080, dev mode
./gradlew test                               # all tests
./gradlew test --tests 'com.vaadin.securitydemo.admin.AdminRouteTest.User should not see AdminView'   # one test
./gradlew clean build -Pvaadin.productionMode   # production build, no vaadin-dev: build/distributions/vok-security-demo.zip, a runner script plus all jars
unzip build/distributions/vok-security-demo.zip && vok-security-demo/bin/vok-security-demo   # run the production build
./gradlew clean stage                        # v-herd.app's build: production mode, the app in build/install/vok-security-demo/
env SERVER_PORT=8080 JAVA_OPTS=-Xmx200m build/install/vok-security-demo/bin/vok-security-demo   # run it as the Procfile does
docker build -t test/vok-security-demo:latest .   # multi-stage: the builder stage runs the production build
docker run --rm -ti -p8080:8080 test/vok-security-demo
design/verify_design_tripwires.sh            # the doc-layer checks alone
```

CI (`.github/workflows/gradle.yml`, on push and PR): `./gradlew clean build -Pvaadin.productionMode` on JDK 21, Ubuntu and Windows, and the tripwire script in a job of its own.

## Skills this project follows

- **Component-oriented:** self-sufficient routes that query the database directly, no MVC layers; the `cop` skill has the rules.
- **Karibu-Testing:** browserless lookups, `_get` / `_expectOne`, the `karibu-testing-*` artifact matching the Vaadin version; the `karibu-testing` skill.
- **Vaadin Boot app:** views, services, styles, tests and persistence in a no-Spring Vaadin Boot app; the `vaadin-boot-app` skill.

## Maintenance of this file

Loaded every turn; cap 34 KB. Over it, in this order:
delete what has no home — status, history, class lists, what the code already says; trim
each line to its fact plus one clause and send the explanation home — why →
`design/decisions.md`, how across symbols → `design/architecture.md`, how in one symbol →
its doc comment, what upstream does → `design/research.md`; only then a module's own
`AGENTS.md`, peripheral modules first, never the core. Never paraphrase a lazy entry into a
line here. `design/verify_design_tripwires.sh` checks the cap and the cites.
