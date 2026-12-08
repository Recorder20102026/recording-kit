# Recording transcript: reservation-service locking investigation (IntelliJ IDEA + GitHub reference patch)

**Time limit: 59:59. Target: 45 min.** The last take ran 1:11:56, mostly because about 95 lines were typed by
hand. This version types about **35 short lines** in total. The workflow (phases, decision, outputs) is the same.

Each step has three parts:

* **DO**: what to click, or what to type. Mouse for menus, the Project tool window, gutter line numbers and
  toolbar buttons; keyboard only for code and terminal commands. **After every click, wait about one second
  before you speak or click again** (AutoQC flags clicks less than a second apart).
* **SAY**: the narration, to read aloud. Keep it at this length: no extra tours of the code.
* **EXPECT**: what appears on screen. Numbers vary from run to run; the pass/fail pattern does not.

## Time checkpoints (look at the recorder clock)

| By | You should be at | If you are late |
|---|---|---|
| 08:00 | start of Phase 2 | shorten the 1.6 SAY to its first bullet |
| 20:00 | start of Phase 3 | read only the first sentence of each 3.2 SAY |
| 36:00 | start of Phase 4 | skip 4.2 |
| 50:00 | Closing | skip 4.6, go straight to Closing |

## What is pasted and what is typed

**Pasted from the reference patch** (`https://github.com/Recorder20102026/recording-kit/tree/main/reference`):
the candidate locking structures `SlotBucket`, `Schema`, `LockingStrategy`, `PessimisticResourceLock`,
`SlotBucketFence` and `ReservationService`; `ReservationConfig`; `RetryPolicy` **with three gaps**; the
`LockingBenchmark` skeleton (`main`, `cluster`, `roundRobin`, and three **empty** methods); the `ADR-007` template.

**Typed on camera (✍️ T1–T8, about 35 lines):**

| ✍️ | Step | File | What you type | Lines |
|---|---|---|---|---|
| T1 | 2.2 | `testkit/LockingBenchmark.java` | `checkConstraints`: one assertion per platform limit | 7 |
| T2 | 2.3 | `testkit/LockingBenchmark.java` | `burst`: the 20x burst loop | 6 |
| T3 | 2.4 | `testkit/LockingBenchmark.java` | `overlapRace`: the cross-pod race round and its counter | 9 |
| T4 | 2.5 | `scripts/benchmark.sh` | copy of `test.sh`, one word changed | 1 word |
| T5 | 3.1 | `service/SlotAvailabilityChecker.java` | half-open overlap predicate | 2 |
| T6 | 3.3 | `service/RetryPolicy.java` | hard cap of 2, 503 + Retry-After, full jitter | 3 |
| T7 | 3.5 | `cluster/ServiceNode.java` | strategy wiring per pod | 5 |
| T8 | 3.6, 4.3 | `config/reservation.properties` | retry / jitter / Retry-After values; later `pessimistic` → `fenced` | 7 + 1 word |

**Type from the bottom of a file up** (T1 before T2 before T3, and inside `RetryPolicy` line 56 before 45
before 16). Then the line numbers below stay correct while you type.

**Mouse techniques**

* **Replace one line**: click its line number in the gutter (the whole line is selected), then type. Typing
  replaces the line, including its line break, so **press Return after the last line you type**.
* **Replace several lines**: press on the first line number, drag to the last, release, type.
* **Indentation**: if it drifts, select the block in the gutter ▸ menu **Code ▸ Auto-Indent Lines**.
* **Paste a new class from GitHub**: Chrome ▸ **Copy raw file** (two-squares icon, top right of the file
  view). IntelliJ ▸ right-click the target package ▸ **Paste**. IntelliJ creates the file with the right name.
* **Replace an existing file from GitHub**: double-click the file ▸ menu **Edit ▸ Select All** ▸ **Edit ▸ Paste**.

Reference outputs from a real run are in `recording-kit/expected-output/`.

---

## Opening (≈ 1 min)

**DO**: Nothing on screen yet but the desktop with Finder and `input 1.zip`.

**SAY**: "The goal: stop overlapping time-range double bookings in a reservation service that runs on several
pods, incident INCIDENT-2291. My starting inputs are the service itself, `input 1.zip`, and the platform
team's reference GitHub patch, which has two candidate locking designs: a pessimistic lock on the resource
row, and fenced slot-bucket locks. Two platform limits decide between them: the DBA's `lock_timeout` of 50
milliseconds, and the SRE budget of at most two retries per request, with total retry amplification at or
below 1.10x, under 20x concurrent demand on hot slots. I'll build a race and 20x burst harness, run both
candidates through it, and accept a design only when it shows zero double bookings and stays inside both
limits. The final check is the full test suite passing, 27 out of 27."

---

## PHASE 1: Extract, open, run the baseline (≈ 7 min)

### 1.1 Extract and open
**DO**: In Finder, double-click `input 1.zip`. IntelliJ menu **File ▸ Open…** → click the extracted
`input 1` folder → **Open** → **Trust Project**. In the Project tool window expand `src/main/java` and
`src/test/java`.

**SAY**: "`input 1` is plain Java with no Maven or Gradle; `scripts/build.sh` compiles it with `javac`.
`service` holds `ReservationService`, and `db` models our shared PostgreSQL primary with real row locks and a
real `lock_timeout`. In `src/test/java` there are six test suites and a `testkit`: `LoadRunner` fires
requests at the same instant, `Workloads` has the hot-slot burst, `RunReport` collects the counters,
`Invariants` finds double bookings and `Verdict` collects assertions. My harness builds on those."

### 1.2 The constraints and the config
**DO**: Double-click `src/test/java/com/acme/reservations/testkit/Constraints.java`. Then double-click
`config/reservation.properties`.

**SAY**: "`Constraints.java` holds the incident's hard limits: `NODES = 3`, `LOCK_WAIT_BUDGET` 50
milliseconds, `MAX_RETRIES = 2`, `MAX_RETRY_AMPLIFICATION = 1.10` and `BURST_FACTOR = 20`. That's what I'm
measured against. `reservation.properties` is what I'm allowed to change, and today it has
`reservation.local.lock.enabled=true`, a lock inside one JVM, and `retry.max.retries=5`, which already
breaks the two-retry rule."

### 1.3 Run the baseline suite
**DO**: Click the **Terminal** icon (bottom left) and type:
```bash
./scripts/test.sh | tee reports/baseline-tests.txt
```
**EXPECT**: `RESULT: 17 passed, 10 failed` and the 10 failures (`expected-output/1-baseline-tests.txt`).

**SAY**, while scrolling the failures with the mouse wheel:
* "`leftPartialOverlapRejected` and `enclosingIntervalRejected` get 201 instead of 409, even single-threaded:
  09:30 to 10:30 is accepted against an existing 10:00 to 11:00."
* "`sameSlotAcrossThreeNodes` gets three winners for one slot, one per pod: the RES-212 lock lives in each
  pod's JVM."
* "`stalledHolderBoundedWaiter` tries six times, about 400 milliseconds, and returns HTTP 500 instead of a 503."

### 1.4 Confirm the root cause in the code
**DO**: Double-click `service/SlotAvailabilityChecker.java`, look at lines 25–29.

**SAY**: "`findConflict` only asks whether the new booking **starts** inside an existing one, so it misses
left-partial and enclosing overlaps. And it's a plain read, so two pods can both pass it before either one
inserts. The lock has to be in the shared database, not in the JVM."

### 1.5 Look at the reference patch
**DO**: Click Chrome → the tab `https://github.com/Recorder20102026/recording-kit/tree/main/reference` →
scroll `README.md` to the *Files* table.

**SAY**: "The reference patch has the large reusable blocks: the `LockingStrategy` interface,
`PessimisticResourceLock`, `SlotBucketFence` with `SlotBucket`, a `ReservationService` driven by a strategy,
a `RetryPolicy` with three gaps left for the service, and a `LockingBenchmark` skeleton whose race, burst and
assertion methods are empty. I'll adapt the locking blocks. The harness methods, the retry cap, the jitter,
the 503 and the pod wiring are specific to our service, so I write those myself, starting with the harness,
because I want numbers before I pick a design."

---

## PHASE 2: Build the race / 20x burst harness (≈ 10 min)

### 2.1 Paste the skeleton
**DO**: Chrome → `reference/src/test/java/com/acme/reservations/testkit/LockingBenchmark.java` → **Copy raw
file**. IntelliJ → right-click the `testkit` package under `src/test/java` ▸ **Paste**. Scroll to line 47.

**SAY**: "The skeleton has `main`, which runs each strategy name I pass, for example `pessimistic fenced`, and
prints ACCEPT or REJECT from a `Verdict`; `cluster`, which starts a fresh three-pod cluster for one config;
and `roundRobin`, which sends request `i` to pod `i % 3`, like the load balancer, so every race crosses pods.
The three methods at the bottom are empty. I fill them, from the bottom up."

### 2.2 ✍️ T1: `checkConstraints`
**DO**: Click line number **76** (`// TODO(service): constraint assertions`) and type:
```java
        verdict.equal("double bookings", 0, r.doubleBookings())
                .equal("HTTP 500 responses", 0, r.serverErrors500())
                .equal("HTTP 503 responses", 0, r.busy503())
                .atMost("max single lock wait", Constraints.lockWaitLimitMillis(), r.db().maxLockWaitMillis(), " ms")
                .atMost("lock_timeout aborts per request", 0.10, (double) r.db().lockTimeouts() / r.requests(), "")
                .check("max attempts per request <= 3", r.maxAttemptsPerRequest() <= Constraints.MAX_ATTEMPTS, "got " + r.maxAttemptsPerRequest())
                .atMost("retry amplification", Constraints.MAX_RETRY_AMPLIFICATION, r.retryAmplification(), "x");
```
**SAY**, while typing, one sentence per line:
* "Double bookings must be zero, counted on committed rows."
* "No 500s, which is an exception leaking to the client, and no 503s, which is a request that spent its
  whole retry budget."
* "The longest single lock wait must stay within the 50 millisecond `lock_timeout`, plus 2 milliseconds for
  the thread to wake up."
* "Lock-timeout aborts per request at most 0.10: every abort costs one retry, and 1.10x amplification only
  leaves room for 0.10 extra attempts per request."
* "At most three attempts per request, the first plus the two retries SRE allows, and total amplification at
  or below 1.10x, so a burst can't become a retry storm on the primary."

### 2.3 ✍️ T2: `burst`
**DO**: Click line number **71** (`// TODO(service): burst loop`) and type:
```java
        for (int round = 0; round <= BURST_ROUNDS; round++) {
            Cluster cluster = cluster(config);
            List<CreateReservationRequest> requests = Workloads.hotSlotBurst(Constraints.BURST_FACTOR).all(round);
            LoadRunner.Run run = LoadRunner.fireTogether(roundRobin(cluster, requests));
            if (round > 0) checkConstraints(RunReport.of("20x burst, round " + round, cluster, run).print(), verdict);
        }
```
**SAY**: "`hotSlotBurst(BURST_FACTOR)` is 20 identical requests for each of six overlapping hot slots, plus
one per cold slot, 130 requests, shuffled by round. `fireTogether` releases them all from one latch. Round 0
is a warm-up and isn't checked, because a cold JVM stretches lock hold times. Rounds 1 to 3 each run on a
fresh cluster, and each one has to pass `checkConstraints` on its own."

### 2.4 ✍️ T3: `overlapRace`
**DO**: Click line number **66** (`// TODO(service): race workload + double-booking counter`) and type:
```java
        List<CreateReservationRequest> race = List.of(request(slot("10:00", "11:00")),
                request(slot("10:30", "11:30")), request(slot("09:30", "10:30")));
        int doubleBookedRounds = 0;
        for (int round = 1; round <= RACE_ROUNDS; round++) {
            Cluster cluster = cluster(config);
            LoadRunner.fireTogether(roundRobin(cluster, race));
            if (!Invariants.doubleBookings(cluster.db()).isEmpty()) doubleBookedRounds++;
        }
        verdict.equal("overlap race: rounds with a double booking", 0, doubleBookedRounds);
```
**SAY**: "The race is the incident in three intervals: 10:00 to 11:00, a right overlap 10:30 to 11:30, and a
left overlap 09:30 to 10:30, one per pod, at the same instant. Only one may win. A race is probabilistic, so
I run 10 rounds on fresh clusters, and `doubleBookedRounds` counts the rounds that end with a double booking
in the database. The limit is zero."

### 2.5 ✍️ T4: `scripts/benchmark.sh`
**DO**: Project tool window: right-click `scripts/test.sh` ▸ **Copy** → right-click `scripts` ▸ **Paste** →
*New name* `benchmark.sh` → **OK**. On line 11 double-click the word `TestRunner` and type `LockingBenchmark`.
In the terminal:
```bash
chmod +x scripts/benchmark.sh
```
**SAY**: "`benchmark.sh` is `test.sh` with the main class changed to `LockingBenchmark`: same build, same
fixed heap and parallel GC, so GC pauses stay out of the lock-wait numbers."

### 2.6 Measure the baseline
**DO**:
```bash
./scripts/benchmark.sh | tee reports/baseline-benchmark.txt
```
**EXPECT** (`expected-output/2-baseline-benchmark.txt`): `[build] OK  (36 main / 18 test sources)`;
`✘ overlap race ... expected 0, got 10`; each burst round `double bookings` 2–7 ✘, `lock timeouts=0`,
`max wait` ≈ 2–4 ms; `verdict: REJECT, 4 check(s) failed`.

**SAY**: "The harness reproduces the incident on demand: 10 out of 10 race rounds double book across three
pods, and every burst round double books. Database lock waits are only a few milliseconds, because the
baseline barely locks in the database at all. That's what both candidates have to beat."

---

## PHASE 3: Implement both candidates (≈ 12 min)

### 3.1 ✍️ T5: fix the overlap predicate
**DO**: Double-click `service/SlotAvailabilityChecker.java`. Drag in the gutter from line **25** to line **29**
(`if (startsDuringExisting) {`) and type:
```java
            // Half-open overlap: catches left/right partial, contained, enclosing and identical intervals.
            if (existing.interval().overlaps(requested)) {
```
Menu **Code ▸ Optimize Imports**.

**SAY**: "Both candidates re-check overlap, so both need a correct predicate. `TimeInterval.overlaps` already
exists: start before the other's end, and end after the other's start. Back-to-back bookings still pass."

### 3.2 Paste the candidate structures
**DO**: For each file: Chrome → open it under `reference/src/main/java/com/acme/reservations/` → **Copy raw
file** → IntelliJ:

| Reference file | In IntelliJ |
|---|---|
| `persistence/SlotBucket.java` | right-click package `persistence` ▸ **Paste** |
| `persistence/Schema.java` | open `Schema.java` ▸ **Edit ▸ Select All** ▸ **Edit ▸ Paste** |
| `service/LockingStrategy.java` | right-click package `service` ▸ **Paste** |
| `service/PessimisticResourceLock.java` | right-click package `service` ▸ **Paste** |
| `service/SlotBucketFence.java` | right-click package `service` ▸ **Paste** |
| `service/ReservationService.java` | open `ReservationService.java` ▸ **Select All** ▸ **Paste** |
| `service/RetryPolicy.java` | open `RetryPolicy.java` ▸ **Select All** ▸ **Paste** |
| `config/ReservationConfig.java` | open `ReservationConfig.java` ▸ **Select All** ▸ **Paste** |

**SAY** at `PessimisticResourceLock`: "Candidate one: `SELECT FOR UPDATE` on the parent resource row, then the
overlap re-check under that lock. The row always exists and lives in the shared database, but every booking
on the court queues on that one row."

**SAY** at `SlotBucketFence`: "Candidate two: upsert and lock only the 15-minute `slot_bucket` rows the interval
touches, in ascending order so there are no deadlocks. Upserting gives me a row to lock even when the rival
booking doesn't exist yet, and two overlapping intervals always share a bucket. `claim` is a version-guarded
update, the fencing token."

**SAY** at `ReservationService`: "The new `ReservationService` doesn't care which candidate runs: the strategy
takes the locks, and the card hold and the event go into the outbox in the same transaction."

### 3.3 ✍️ T6: fill the three gaps in `RetryPolicy`
**DO**: In `RetryPolicy.java`, click line number **56**
(`throw new UnsupportedOperationException("TODO(service): full-jitter sleep");`) and type:
```java
        Latency.parkMicros(ThreadLocalRandom.current().nextLong(capMicros + 1));
```
Click line number **45** (`throw new UnsupportedOperationException("TODO(service): 503 + Retry-After …`) and type:
```java
                    return new ReservationResult.Busy("LOCK_CONTENTION: " + e.getMessage(), clientRetryAfter, n);
```
Click line number **16** (`// TODO(service): HARD_MAX_RETRIES`) and type:
```java
    public static final int HARD_MAX_RETRIES = 2;
```
**SAY**:
* "Full jitter: a random sleep between zero and the backoff cap. The baseline slept a fixed 10 milliseconds,
  so every loser came back at the same instant and collided again."
* "When the retry budget is spent, the service returns `Busy` with `clientRetryAfter`, which `HttpResponse`
  sends as HTTP 503 with Retry-After, instead of leaking a 500."
* "`HARD_MAX_RETRIES = 2` is the SRE budget, a cap in code: the constructor clamps whatever the config says,
  so `retry.max.retries=5` can't cause a retry storm."
* "Only `LockWaitTimeoutException` and transient errors are caught. A 409 conflict is never retried: it is a
  business answer, another customer owns the slot, and asking again 10 milliseconds later can't change that.
  It would only add load on the primary during the burst."

### 3.4 Build: the integration point shows up
**DO**:
```bash
./scripts/build.sh
```
**EXPECT**: `1 error` in `ServiceNode.java:31`, the constructor needs a `LockingStrategy`
(`expected-output/3a-build-after-paste.txt`).

**SAY**: "One compile error, in `ServiceNode`: each pod has to choose its locking strategy. That wiring is mine."

### 3.5 ✍️ T7: wire the strategy into each pod
**DO**: Double-click `cluster/ServiceNode.java`. Drag in the gutter from line **31** to line **33** and type:
```java
        SlotAvailabilityChecker availability = new SlotAvailabilityChecker(reservations);
        LockingStrategy locking = config.lockingStrategy().equals("fenced")
                ? new SlotBucketFence(config.slotBucketSize()) : new PessimisticResourceLock(resources, availability);
        this.service = new ReservationService(name, db, reservations, resources, outbox, availability,
                locking, RetryPolicy.fromConfig(config), metrics);
```
**SAY**: "Each pod reads `reservation.locking.strategy`: `fenced` gives `SlotBucketFence` with the configured
bucket size, anything else the pessimistic lock. Payment and events no longer go into the service; the
outbox relay delivers them after COMMIT."

### 3.6 ✍️ T8: retry and timeout values
**DO**: Double-click `config/reservation.properties`. Drag in the gutter from line **21** to line **27** (end
of file) and type:
```properties
# --- Reservation path (ADR-007) -------------------------------------------
reservation.locking.strategy=pessimistic
slot.bucket.minutes=15
retry.max.retries=2
retry.backoff.base.ms=2
retry.backoff.max.ms=20
retry.client.retry-after.ms=200
```
**SAY**: "The JVM-local lock flag is gone. Two retries, a jitter window of 2 to 20 milliseconds, and a 200
millisecond Retry-After on the 503. `db.lock.wait.timeout.ms` stays at 50. I start with `pessimistic`, the
simpler candidate."

### 3.7 Run both candidates
**DO**:
```bash
./scripts/benchmark.sh pessimistic fenced | tee reports/candidates-benchmark.txt
```
**EXPECT** (`expected-output/3-candidates-benchmark.txt`, a few seconds): `[build] OK  (40 main / 18 test sources)`.
* `pessimistic`: race ✔; each burst round double bookings 0, **lock timeouts ≈ 65–95**, max wait ≈ 50.2 ms,
  **amplification ≈ 1.5–1.7x**; ✘ `lock_timeout aborts per request` and ✘ `retry amplification` in every
  round; `verdict: REJECT, 6 check(s) failed`.
* `fenced`: race ✔; lock timeouts 0, max wait ≈ 10–35 ms, 1 attempt, 1.00x; `verdict: ACCEPT`.
* `RESULT: accepted=[fenced]  rejected=[pessimistic]`

---

## PHASE 4: Rule out pessimistic, finalize, verify (≈ 8 min)

### 4.1 Read the result out loud, with the reason
**DO**: Scroll the terminal up to the first `pessimistic` burst round, then down to `fenced` and the `RESULT` line.

**SAY** (say it while the table is on screen, this is the decision):
* "Both candidates are correct: zero double bookings in the race and in every burst round on three pods. So
  correctness doesn't decide."
* "`pessimistic` is rejected. Every booking on Centre Court, even a cold slot, queues on one row. Here 83
  requests in this round waited the full 50 milliseconds and were aborted by `lock_timeout`, 0.64 aborts per
  request against 0.10 allowed. Every abort becomes a retry, so amplification is 1.64x against the 1.10x
  budget." *(read the numbers from your own screen)*
* "`fenced` is accepted: zero lock timeouts, the worst wait well under 50 milliseconds, one attempt per
  request, 1.00x, because bookings at different times lock different bucket rows. Same correctness, inside
  both limits. So the decision is `fenced`."

### 4.2 (Only if you are ahead of the 36:00 checkpoint) Cross-check with the existing suite
**DO**:
```bash
./scripts/test.sh burst timeout
```
**EXPECT**: `RESULT: 6 passed, 1 failed`, `BurstContentionTest.lockWaitAndRetryBudget` on amplification ≈ 1.5x.

**SAY**: "The existing `BurstContentionTest` agrees: with `pessimistic` it fails on retry amplification. And
`stalledHolderBoundedWaiter` now passes: three attempts, then a 503 with Retry-After."

### 4.3 ✍️ T8: finalize the winner
**DO**: In `config/reservation.properties` double-click the word `pessimistic` on line 22 and type `fenced`.

**SAY**: "Production runs `fenced`. `PessimisticResourceLock` stays behind the same interface as a measured fallback."

### 4.4 Record the decision
**DO**: Chrome → `reference/docs/adr/ADR-007-reservation-locking.md` → **Copy raw file**. IntelliJ →
right-click `docs` ▸ **New ▸ Directory** → `adr` → right-click `adr` ▸ **Paste** → name
`ADR-007-reservation-locking.md` → **OK**. Scroll to *Options measured*.

**SAY**: "`ADR-007` records the five defects, both candidates with the ranges I measured over several runs,
this run's exact numbers are in `reports/candidates-benchmark.txt`, and the decision for `fenced`."

### 4.5 Full verification
**DO**:
```bash
./scripts/test.sh | tee reports/final-tests.txt
./scripts/benchmark.sh | tee reports/final-benchmark.txt
```
**EXPECT**: `RESULT: 27 passed, 0 failed` (`expected-output/4-final-tests.txt`); then `verdict: ACCEPT`,
`RESULT: accepted=[configured]  rejected=[]` (`expected-output/5-final-benchmark.txt`).

**SAY**: "27 passed, 0 failed, including the ten that failed at the start. `stalledHolderBoundedWaiter` now
answers 503 with Retry-After after three attempts instead of 500 after six. And the benchmark with no
arguments runs the configured strategy, `fenced`, and passes every constraint."

### 4.6 Show the evidence
**DO**: In the Project tool window expand `reports/`.

**SAY**: "`reports/` holds the baseline, both candidates side by side, and the final run."

---

## Closing (≈ 1 min)
**SAY**: "To sum up: the double bookings came from a wrong overlap predicate and a check-then-insert race that a
JVM-local lock can't stop across pods. I built a race and 20x burst harness on the existing testkit, adapted
two database-backed candidates from the reference patch, and wrote the retry cap of two, the jitter, the 503
with Retry-After and the pod wiring myself. Both candidates were correct, but the pessimistic lock broke the
lock-timeout and retry budgets at 20x, so `fenced` is the production strategy and all 27 tests pass.

How I verified it: the same harness that reproduced the incident 10 out of 10 times now passes, the existing
six suites pass, and the decision holds over repeated runs.

One real limit: the 15-minute bucket size is a trade-off. Smaller buckets mean more locks per booking; larger
ones make neighbouring bookings that don't overlap wait for each other, and that would push lock waits toward
the 50 millisecond limit if booking traffic got denser. The buckets also need a nightly cleanup and a backfill
before rollout. Next time I'd add the bucket size as a benchmark dimension from the start."
