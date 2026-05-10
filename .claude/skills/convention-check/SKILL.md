---
name: convention-check
description: Review a proposed technical change — a library/framework choice, design direction, architecture decision, dependency addition, or any code change with a paradigm dimension — against two axes. (1) Project fit — does this serve the system's actual goals, scale, and constraints? (2) Ecosystem fit — is this appropriate against current convention and recent trends, anchored to the project's own version? Trigger when a direction is being weighed, has just been set, or when a reference/version/library is being adopted as a model — so trade-offs land before commitment hardens.
---

# Convention check

Review a proposed library/framework choice, design direction, or code change along two axes — **project fit** (does this serve the actual goals and constraints of the system being built?) and **ecosystem fit** (is this appropriate given the current state of the relevant tech and recent trends?). Output an opinion the user can accept, push back on, or use to refine.

## Why two axes

A change can be canonical and still wrong for the project. Reactive everywhere is canonical for "millions of concurrent I/O-bound connections" but overkill for 200 connections at 10 Hz where backpressure is already absorbed upstream by a broker. A change can be a perfect fit for the project and still drift from convention — a hand-rolled scheduler in 2025 when virtual threads are stable. A useful review weighs both, and names which axis dominates the call.

If you only ever check "is this canonical?" you produce reviews that ignore the actual workload. If you only ever check "does this work for the project?" you miss recent ecosystem shifts that change the calculus. Both axes, every time.

## When to invoke

This skill is opt-in. Good moments to call it:

- A library or framework choice is being made or has just been set ("Spring WebFlux for the API", "RTK Query for state", "Kafka Streams for joins").
- A design direction is being committed to ("we'll go reactive end to end", "event-sourced from the start", "single-pod WebSocket fan-out").
- An architecture-level code change is being planned (rewrite a service, swap a persistence layer, change concurrency model, drop a layer).
- A reference is being adopted as the model ("do it like the X service", "follow the Y blog post", "copy from the old project").
- A library/framework version is being added or pinned (this is the smallest case but still in scope — the "ecosystem fit" lookup matters).

Skip when there is no real decision in play (typos, debugging, simple bug fixes, single-line refactors, syntax questions).

## What you need before reviewing

A review is hollow if either axis is unanchored. Pin both halves first.

### Project fit — read the project

Start by understanding what the system actually does. Look at:

- `CLAUDE.md`, `README.md`, `docs/architecture.md` (or equivalents) — stated goals, scale, constraints.
- The build manifest (`build.gradle`, `package.json`, `pyproject.toml`, `Cargo.toml`, `go.mod`, ...) — language/framework version, what's already wired in.
- Existing module boundaries — what already handles concurrency, backpressure, persistence, transport.

Then answer the questions that drive the decision:

- **Scale**: how many concurrent connections, requests/sec, data volume? "200 vehicles × 10 Hz" looks very different from "200k req/s with bursty traffic".
- **Backpressure surface**: where does the system push back under load? If a broker (MQTT, Kafka, SQS) already absorbs ingestion bursts, the HTTP layer doesn't need to mediate producer pressure for that reason.
- **Latency budget**: hard real-time, near-real-time, batch? Tail-latency targets?
- **Integration points**: what other modules talk to this, and what do they expect (sync/async, streaming/RPC, push/pull)?
- **Operational constraints**: team familiarity, existing infra, compliance, deadlines, intentionally deferred upgrades.

If any of these are not visible from the project, ask the user before reviewing — a guess on scale or backpressure can flip the recommendation.

### Ecosystem fit — research the current state

Then check what the current convention says, anchored to the project's actual versions (not "the latest available").

- The framework's own docs and reference, **at the project's version**. A pattern that requires a newer framework version than the project has is a non-recommendation.
- Recent ecosystem shifts that change the calculus. Examples: virtual threads stabilizing in Java 21, server components in React 19, native async ergonomics maturing in Rust, transactional outbox becoming defaulted-in for most messaging libraries. These shifts are the kind of context "what was canonical two years ago" misses.
- Registry / managed-version state for any version literal in play. Use ecosystem-native tools — `npm view`, `pip index`, `cargo search`, Maven Central's solrsearch API via `curl`, the parent BOM's published POM, lockfiles, workspace manifests. The project's own dependency truth (a parent BOM, a lockfile) usually beats absolute latest from the registry.
- Release notes / changelogs around any major version transition the proposal straddles.

Run independent fetches in parallel.

## How to form the opinion

After grounding both axes, structure the review around four questions:

1. **What is the proposal?** State it back in one sentence to confirm understanding.
2. **Project fit — does this serve the actual problem?** Be concrete about scale, backpressure, latency, integrations. If the proposal is overkill or under-fit for the real workload, name how.
3. **Ecosystem fit — is this current?** Cite docs / registry / changelog. Distinguish "still canonical" from "was canonical, now superseded by X" from "always was a niche choice that the user might or might not want".
4. **Which axis dominates the call?** Often they line up (canonical *and* fitting). When they don't, say which one matters more here and why.

Then give a recommendation with the trade-off symmetric: what the proposal buys, what the alternative buys, and the conditions under which each wins. If the user has already made the call, the review is a sanity check — affirm, deepen, or surface a missed consideration. Don't relitigate decided ground unless something material was missed.

## Output shape

Use this as a guideline, not a rigid template. Tight is good — a review longer than the design conversation it serves is a failed review.

```
Proposal: <one sentence>

Project fit
- Goal / scale: <what the system is doing, at what scale>
- Relevant constraints: <backpressure surface, latency budget, integration assumptions>
- Verdict: <good fit / overkill / under-fit / mismatched on Y>, with reasoning.

Ecosystem fit
- Current canonical (cite source): <what the framework's own docs / current trend says>
- Where the proposal sits: <still current / superseded / niche / forced deviation>
- Notable recent shift (if any): <e.g., "Java 21 virtual threads change the I/O-bound MVC story">

Dominant axis: <project fit / ecosystem fit>, because <reason>.

Recommend: <option A>, wins when <conditions>.
Alternative: <option B>, wins when <conditions>.
```

For straightforward calls, collapse to 4–5 bullets. The structure exists to make sure both axes get considered, not to inflate output.

When the deviation is **forced** (canonical needs something the project can't have — newer version, paid feature, test-only API in main code), say so clearly and propose the next-best alternative instead of pretending the canonical is available.

## What to avoid

- **Treating "canonical" as automatically right.** A canonical pattern that overshoots the project's actual workload is wrong for this project, even if it's right in general.
- **Treating "popular" as canonical.** Compare against the framework's own docs first. Blog posts written before a breaking change can mislead confidently.
- **Reviewing in a vacuum.** Without reading the project's docs and manifest, the review is hollow opinion. If the project context isn't visible, ask before reviewing.
- **Forcing a strong opinion on close calls.** When two paths are both reasonable, say so and name the deciding question for the user. The skill produces decisions; it doesn't impose them.
- **Lecturing.** A reviewer who only ever says "do it the canonical way" stops being read.

## Examples

### WebFlux vs VT-MVC for a small-scale telemetry dashboard

> **Proposal**: Build the dashboard backend with Spring WebFlux (reactive end to end).
>
> **Project fit**:
> - Goal/scale: real-time dashboard for ~200 vehicles at 10 Hz; ingestion is MQTT → Kafka → consumer; HTTP layer is mostly WebSocket fan-out + a few REST endpoints.
> - Backpressure surface: MQTT broker + Kafka absorb ingestion bursts; the HTTP layer doesn't mediate producer pressure.
> - Verdict: Reactive's main wins (millions of concurrent I/O-bound connections, end-to-end backpressure across the request) don't apply here. Concurrency demand is low; backpressure is upstream.
>
> **Ecosystem fit**:
> - Current canonical: WebFlux is still canonical for high-concurrency I/O-bound HTTP. *But* Java 21 virtual threads (Spring Boot 3.2+, `spring.threads.virtual.enabled=true`) materially close the gap for "lots of blocking I/O" workloads. Spring's own guidance now positions VT-MVC as a viable alternative when reactive's specific guarantees aren't required.
> - Where the proposal sits: not stale, but the case for it has narrowed since VT shipped.
>
> **Dominant axis**: project fit. The workload doesn't justify reactive's complexity cost; the recent ecosystem shift (VT) just makes the alternative cleaner.
>
> **Recommend**: Spring MVC + virtual threads (`spring.threads.virtual.enabled=true`). Wins when concurrency is moderate, backpressure is handled upstream, and team productivity matters.
> **Alternative**: WebFlux. Wins if you later need millions of concurrent SSE/WebSocket clients with end-to-end backpressure inside a single process — which 200 vehicles × 10 Hz is nowhere near.

### Stale framework reference adopted as the model

> **Proposal**: Copy a Spring Boot 2.x service's `RedisConfig.kt` (manual `LettuceConnectionFactory` wiring) into a Spring Boot 3.5 project.
>
> **Project fit**: Reasonable — same shape of dependency on Redis, same profile-driven activation. No project-specific reason to avoid the modern path.
>
> **Ecosystem fit**: Spring Boot 3.1 introduced `@ServiceConnection`, which auto-wires `RedisConnectionDetails` from a Testcontainers bean. The reference predates this and would carry forward boilerplate the framework now eliminates.
>
> **Dominant axis**: ecosystem fit. No project constraint forces the older shape.
>
> **Recommend**: Adopt `@ServiceConnection` and drop the manual factory. Keep the reference's profile-driven activation if its single-command UX is something you want to preserve — that part is orthogonal to the connection wiring.

### BOM duplication (degenerate ecosystem-fit case)

> **Proposal**: Add `mavenBom 'org.testcontainers:testcontainers-bom:1.21.3'` to a Spring Boot 3.5.14 build.
>
> **Project fit**: Nothing in the project requires overriding Spring Boot's pin.
>
> **Ecosystem fit**: Pull the parent BOM's POM (`curl https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependencies/3.5.14/spring-boot-dependencies-3.5.14.pom`) and grep for `testcontainers.version` — Spring Boot 3.5.14 already manages `1.21.4`. The explicit BOM is unnecessary AND pins one patch behind.
>
> **Dominant axis**: ecosystem fit (single artifact, no real trade-off).
>
> **Recommend**: Remove the explicit BOM and inherit `1.21.4` from Spring Boot. Add an explicit BOM only to override (CVE patch, feature in a newer release), and document the reason.

## Tools to lean on

- Read: project docs (`CLAUDE.md`, `docs/architecture.md`), build manifest, existing modules.
- WebFetch / WebSearch for framework docs anchored to the project's version, recent ecosystem shifts, changelogs.
- Bash with whatever ecosystem-native tooling fits (`npm view`, `pip index`, `cargo search`, `curl` against a registry index, parent BOM POM, lockfiles, workspace manifests). Pick the tool that matches the stack at hand rather than forcing one shape.
- AskUserQuestion when a real choice surfaces and trade-offs are genuinely close — don't decide for the user.

## Tone

Peer review, not audit. The user is the decision-maker; this skill exists to make sure both axes are in front of them when they choose. Keep findings factual, trade-offs symmetric, and resist lecturing. A reviewer who only ever sides with canonical stops being read; a reviewer who ignores ecosystem state stops being trusted.
