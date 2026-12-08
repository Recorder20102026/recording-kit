# Recording transcript: reservation-service locking investigation (IntelliJ IDEA + GitHub reference patch)

**Time limit: 59:59. Target: 45 min.** The last take ran 1:11:56, mostly because about 95 lines were typed by
hand. This version types about **35 short lines** in total. The workflow (phases, decision, outputs) is the same.

Each step has these parts:

* **DO**: what to click, or what to type. Mouse for menus, the Project tool window, gutter line numbers and
  toolbar buttons; keyboard only for code and terminal commands. **After every click, wait about one second
  before you speak or click again** (AutoQC flags clicks less than a second apart).
* **SAY**: the narration, to read aloud. Every SAY names the file, the line number and the class, method,
  key or number it talks about. The narration never says "this", "that", "it" or "here" for code.
* **📍**: before a SAY sentence: the file and line to put the cursor on **before** you read the sentence.
  Click the line number in the gutter, so the line is highlighted while you speak about it.
* **EXPECT**: what appears on screen. Numbers vary from run to run; the pass/fail pattern does not.

## Time checkpoints (look at the recorder clock)

| By | You should be at | If you are late |
|---|---|---|
| 08:00 | start of Phase 2 | read only the first bullet of 1.3 |
| 20:00 | start of Phase 3 | read only the first sentence of each 3.2 SAY |
| 36:00 | start of Phase 4 | skip 4.2 |
| 50:00 | Closing | skip 4.6, go straight to Closing |

## What is pasted and what is typed

**Pasted from the reference patch** (`https://github.com/Recorder20102026/recording-kit/tree/main/reference`):
the candidate locking structures `SlotBucket`, `Schema`, `LockingStrategy`, `PessimisticResourceLock`,
`SlotBucketFence` and `ReservationService`; `ReservationConfig`; `RetryPolicy` **with three gaps**; the
`LockingBenchmark` skeleton (`main`, `cluster`, `roundRobin`, and three **empty** methods); the `ADR-007` template.

**Typed on camera (✍️ T1–T8, about 35 lines):**

| ✍️ | Step | File | Lines replaced | What you type | Lines |
|---|---|---|---|---|---|
| T1 | 2.2 | `testkit/LockingBenchmark.java` | 76 | `checkConstraints`: one assertion per platform limit | 7 |
| T2 | 2.3 | `testkit/LockingBenchmark.java` | 71 | `burst`: the 20x burst loop | 6 |
| T3 | 2.4 | `testkit/LockingBenchmark.java` | 66 | `overlapRace`: the cross-pod race round and its counter | 9 |
| T4 | 2.5 | `scripts/benchmark.sh` | 11 | copy of `test.sh`, the word `TestRunner` → `LockingBenchmark` | 1 word |
| T5 | 3.1 | `service/SlotAvailabilityChecker.java` | 25–29 | half-open overlap predicate | 2 |
| T6 | 3.3 | `service/RetryPolicy.java` | 56, 45, 16 | full jitter, 503 + Retry-After, hard cap of 2 | 3 |
| T7 | 3.5 | `cluster/ServiceNode.java` | 31–33 | strategy wiring per pod | 5 |
| T8 | 3.6, 4.3 | `config/reservation.properties` | 21–27, then 22 | retry / jitter / Retry-After values; later `pessimistic` → `fenced` | 7 + 1 word |

**Type from the bottom of a file up** (T1 before T2 before T3, and inside `RetryPolicy.java` line 56 before 45
before 16). Then the line numbers in this transcript stay correct while you type.

**Mouse techniques**

* **Replace one line**: click its line number in the gutter (the whole line is selected), then type. Typing
  replaces the line, including its line break, so **press Return after the last line you type**.
* **Replace several lines**: press on the first line number, drag to the last, release, type.
* **Point at a line while speaking (📍)**: click its line number once. Don't type afterwards.
* **Indentation**: if it drifts, select the block in the gutter ▸ menu **Code ▸ Auto-Indent Lines**.
* **Paste a new class from GitHub**: Chrome ▸ **Copy raw file** (two-squares icon, top right of the file
  view). IntelliJ ▸ right-click the target package ▸ **Paste**. IntelliJ creates the file with the right name.
* **Replace an existing file from GitHub**: double-click the file ▸ menu **Edit ▸ Select All** ▸ **Edit ▸ Paste**.

Paths below are short: `service/X.java` means `src/main/java/com/acme/reservations/service/X.java`, and
`testkit/X.java` means `src/test/java/com/acme/reservations/testkit/X.java`. Reference outputs from a real run
are in `recording-kit/expected-output/`.

---

## Opening (≈ 1 min)

**DO**: Nothing on screen yet but the desktop with Finder and `input 1.zip`.

**SAY**: "The goal: stop overlapping time-range double bookings in the reservation service, incident
INCIDENT-2291. The reservation service runs on several pods. My starting inputs are the reservation service
itself, `input 1.zip`, and the platform team's reference GitHub patch. The reference patch has two candidate
locking designs: a pessimistic lock on the resource row, and fenced slot-bucket locks. Two platform limits
decide between the two candidates: the DBA's `lock_timeout` of 50 milliseconds, and the SRE budget of at
most two retries per request with total retry amplification at or below 1.10x, under 20x concurrent demand on
hot slots. I'll build a race and 20x burst harness, run both candidates through the harness, and accept a
candidate only when the harness shows zero double bookings and both limits hold. The final check is the full
test suite: 27 out of 27 tests passing."

---

## PHASE 1: Extract, open, run the baseline (≈ 7 min)

### 1.1 Extract and open
**DO**: In Finder, double-click `input 1.zip`. IntelliJ menu **File ▸ Open…** → click the extracted
`input 1` folder → **Open** → **Trust Project**. In the Project tool window expand `src/main/java` and
`src/test/java`.

**SAY**: "The `input 1` project is plain Java with no Maven or Gradle; `scripts/build.sh` compiles the
project with `javac`. The package `service` holds `ReservationService`, and the package `db` models our
shared PostgreSQL primary with real row locks and a real `lock_timeout`. In `src/test/java` there are six
test suites and a `testkit` package: `LoadRunner` fires requests at the same instant, `Workloads` has the
hot-slot burst, `RunReport` collects the counters, `Invariants` finds double bookings and `Verdict` collects
assertions. My harness builds on the `testkit` classes."

### 1.2 The constraints and the config
**DO**: Double-click `testkit/Constraints.java`. Then double-click `config/reservation.properties`.

📍 `testkit/Constraints.java` lines 12–28
**SAY**: "`Constraints.java` holds the incident's hard limits: line 12, `LOCK_WAIT_BUDGET`, 50 milliseconds;
line 18, `MAX_RETRIES = 2`; line 22, `MAX_RETRY_AMPLIFICATION = 1.10`; line 25, `BURST_FACTOR = 20`; and line
28, `NODES = 3`. `Constraints.java` is what I'm measured against."

📍 `config/reservation.properties` line 23, then line 26
**SAY**: "`reservation.properties` is what I'm allowed to change. Line 23, `reservation.local.lock.enabled=true`,
is the RES-212 hotfix, a lock inside one JVM. Line 26, `retry.max.retries=5`, already breaks the two-retry rule."

### 1.3 Run the baseline suite
**DO**: Click the **Terminal** icon (bottom left) and type:
```bash
./scripts/test.sh | tee reports/baseline-tests.txt
```
**EXPECT**: `RESULT: 17 passed, 10 failed` and the 10 failures (`expected-output/1-baseline-tests.txt`).

**SAY**, while scrolling the failures in the terminal with the mouse wheel:
* "`OverlappingIntervalTest.leftPartialOverlapRejected` and `enclosingIntervalRejected` get HTTP 201 instead
  of 409, even single-threaded: 09:30 to 10:30 is accepted against an existing 10:00 to 11:00 booking."
* "`MultiNodeConsistencyTest.sameSlotAcrossThreeNodes` gets three winners for one slot, one per pod, because
  the RES-212 lock lives in each pod's JVM."
* "`LockTimeoutRetryTest.stalledHolderBoundedWaiter` tries six times, takes about 400 milliseconds, and
  returns HTTP 500 instead of HTTP 503."

### 1.4 Confirm the root cause in the code
**DO**: Double-click `service/SlotAvailabilityChecker.java`. Drag in the gutter over lines 25–29.

📍 `service/SlotAvailabilityChecker.java` lines 25–29
**SAY**: "`SlotAvailabilityChecker.findConflict`, lines 25 to 29, only asks whether the new booking **starts**
inside an existing booking, so `findConflict` misses left-partial and enclosing overlaps. And
`findConflict` is a plain read, so two pods can both pass `findConflict` before either pod inserts. The lock
has to be in the shared database, not in the JVM."

### 1.5 Look at the reference patch
**DO**: Click Chrome → the tab `https://github.com/Recorder20102026/recording-kit/tree/main/reference` →
scroll `reference/README.md` to the *Files* table.

**SAY**: "The reference patch's *Files* table lists the large reusable blocks: the `LockingStrategy`
interface, `PessimisticResourceLock`, `SlotBucketFence` with `SlotBucket`, a `ReservationService` driven by a
`LockingStrategy`, a `RetryPolicy` with three gaps marked `TODO(service)`, and a `LockingBenchmark` skeleton
whose methods `overlapRace`, `burst` and `checkConstraints` are empty. I'll adapt the locking blocks. The
three harness methods, the retry cap, the jitter, the 503 and the pod wiring are specific to our reservation
service, so I write them myself, starting with the harness, because I want numbers before I pick a design."

---

## PHASE 2: Build the race / 20x burst harness (≈ 10 min)

### 2.1 Paste the skeleton
**DO**: Chrome → `reference/src/test/java/com/acme/reservations/testkit/LockingBenchmark.java` → **Copy raw
file**. IntelliJ → right-click the `testkit` package under `src/test/java` ▸ **Paste**.

📍 `testkit/LockingBenchmark.java` line 20 (`main`), then line 26 (`System.setProperty`)
**SAY**: "`LockingBenchmark.main`, line 20, runs each strategy name I pass, for example `pessimistic fenced`.
Line 26 sets the system property `reservation.locking.strategy` for each strategy name, and line 31 creates
one `Verdict` per strategy, which prints ACCEPT or REJECT."

📍 `testkit/LockingBenchmark.java` line 48 (`cluster`), then line 55 (`roundRobin`)
**SAY**: "Line 48, `cluster`, starts a fresh three-pod cluster for one config. Line 55, `roundRobin`, sends
request `i` to pod `i % 3`, like the load balancer, so every race crosses pods."

📍 `testkit/LockingBenchmark.java` lines 66, 71 and 76
**SAY**: "Lines 66, 71 and 76 are the empty bodies of `overlapRace`, `burst` and `checkConstraints`. I fill
the three bodies from the bottom up, starting with `checkConstraints` on line 76."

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
The seven lines are now lines **76–82** of `LockingBenchmark.java`.

**SAY**, one sentence per line, clicking the line number before each sentence:
* 📍 line 76: "Line 76: `double bookings` must be zero, counted on committed rows."
* 📍 lines 77–78: "Lines 77 and 78: no HTTP 500, which is an exception leaking to the client, and no HTTP
  503, which is a request that spent its whole retry budget."
* 📍 line 79: "Line 79: the longest single lock wait must stay within `Constraints.lockWaitLimitMillis()`, the
  50 millisecond `lock_timeout` plus 2 milliseconds for the thread to wake up."
* 📍 line 80: "Line 80: lock-timeout aborts per request at most 0.10. Every abort costs one retry, and a 1.10x
  amplification budget only leaves room for 0.10 extra attempts per request."
* 📍 lines 81–82: "Line 81: at most three attempts per request, the first attempt plus the two retries SRE
  allows. Line 82: total retry amplification at or below 1.10x, so a burst can't become a retry storm on the
  primary."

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
The six lines are now lines **71–76**.

**SAY**:
* 📍 line 73: "Line 73: `Workloads.hotSlotBurst(Constraints.BURST_FACTOR)` builds 20 identical requests for
  each of the six overlapping hot slots, plus one request per cold slot, 130 requests, shuffled by round."
* 📍 line 74: "Line 74: `LoadRunner.fireTogether` releases all 130 requests from one latch, through
  `roundRobin`, so the requests hit all three pods at once."
* 📍 line 75: "Line 75: round 0 is a warm-up and is not checked, because a cold JVM stretches lock hold times.
  Rounds 1 to 3 each run on a fresh cluster from line 72, and each round has to pass `checkConstraints` on
  its own."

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
The nine lines are now lines **66–74**. (The three methods end up at lines 65–75, 78–85 and 88–96.)

**SAY**:
* 📍 lines 66–67: "Lines 66 and 67: the `race` list is the incident in three intervals: 10:00 to 11:00, a
  right overlap 10:30 to 11:30, and a left overlap 09:30 to 10:30. `roundRobin` puts one request on each pod,
  and `fireTogether` on line 71 fires the three requests at the same instant. Only one request may win."
* 📍 line 69: "Line 69: a race is probabilistic, so `RACE_ROUNDS` runs 10 rounds, each on a fresh cluster."
* 📍 lines 72 and 74: "Line 72: `doubleBookedRounds` counts the rounds where `Invariants.doubleBookings`
  finds a double booking in the database. Line 74: the limit for `doubleBookedRounds` is zero."

### 2.5 ✍️ T4: `scripts/benchmark.sh`
**DO**: Project tool window: right-click `scripts/test.sh` ▸ **Copy** → right-click `scripts` ▸ **Paste** →
*New name* `benchmark.sh` → **OK**. In `benchmark.sh` line 11 double-click the word `TestRunner` and type
`LockingBenchmark`. In the terminal:
```bash
chmod +x scripts/benchmark.sh
```
📍 `scripts/benchmark.sh` line 11, then line 10
**SAY**: "`benchmark.sh` is a copy of `test.sh` with one change on line 11: the main class is
`LockingBenchmark` instead of `TestRunner`. Line 10 keeps the same fixed heap and parallel GC as
`test.sh`, so GC pauses stay out of the lock-wait numbers."

### 2.6 Measure the baseline
**DO**:
```bash
./scripts/benchmark.sh | tee reports/baseline-benchmark.txt
```
**EXPECT** (`expected-output/2-baseline-benchmark.txt`): `[build] OK  (36 main / 18 test sources)`;
`✘ overlap race ... expected 0, got 10`; each burst round `double bookings` 2–7 ✘, `lock timeouts=0`,
`max wait` ≈ 2–4 ms; `verdict: REJECT, 4 check(s) failed`.

**SAY**, with the terminal on the `overlap race` line, then on the first `db locks` line:
"The harness reproduces INCIDENT-2291 on demand: the `overlap race` line shows 10 out of 10 race rounds
double booking across three pods, and every burst round shows double bookings. The `db locks` line shows
lock waits of only a few milliseconds, because the baseline barely locks in the database at all. The
baseline verdict is REJECT with four failed checks, and both candidates have to beat the baseline."

---

## PHASE 3: Implement both candidates (≈ 12 min)

### 3.1 ✍️ T5: fix the overlap predicate
**DO**: Double-click `service/SlotAvailabilityChecker.java`. Drag in the gutter from line **25** to line **29**
(`if (startsDuringExisting) {`) and type:
```java
            // Half-open overlap: catches left/right partial, contained, enclosing and identical intervals.
            if (existing.interval().overlaps(requested)) {
```
Menu **Code ▸ Optimize Imports** (removes the unused `import java.time.Instant;`). The new check is now on
line **25** of `SlotAvailabilityChecker.java`.

📍 `service/SlotAvailabilityChecker.java` line 25
**SAY**: "Both candidates re-check overlap with `findConflict`, so both candidates need a correct predicate.
Line 25 now calls `TimeInterval.overlaps`, which already exists in `domain/TimeInterval.java` at line 30:
the new booking starts before the existing booking ends, and ends after the existing booking starts.
Back-to-back bookings, such as 09:00 to 10:00 and 10:00 to 11:00, still pass."

### 3.2 Paste the candidate structures
**DO**: For each file: Chrome → open the file under `reference/src/main/java/com/acme/reservations/` →
**Copy raw file** → IntelliJ:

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

After pasting `PessimisticResourceLock.java`:

📍 `service/PessimisticResourceLock.java` line 40, then line 41
**SAY**: "Candidate one is `PessimisticResourceLock`. Line 40, `resources.lockById`, is a `SELECT FOR UPDATE`
on the parent resource row. Line 41 re-runs `findConflict` while the resource row is locked. The resource
row always exists and lives in the shared database, but every booking on the court queues on the one
resource row."

After pasting `SlotBucketFence.java`:

📍 `service/SlotBucketFence.java` line 64, then lines 66, 92 and 110
**SAY**: "Candidate two is `SlotBucketFence`. Line 64, `upsertAllForUpdate`, upserts and locks only the
15-minute `slot_bucket` rows the interval touches, sorted by `bucketKeys` on line 47, so there are no
deadlocks. Line 66 stops at the first bucket that already holds an overlapping booking. Upserting gives me a
row to lock even when the rival booking doesn't exist yet, and two overlapping intervals always share a
bucket. Line 92, `clash`, is the overlap check on the locked bucket rows, and line 110, `updateWhereVersion`,
is the version-guarded update: the fencing token."

After pasting `ReservationService.java`:

📍 `service/ReservationService.java` line 90, then lines 93, 109 and 113
**SAY**: "The new `ReservationService` doesn't care which candidate runs. Line 90, `locking.acquire`, takes
the candidate's locks; line 93, `lease.clash`, is the authoritative overlap check; line 109, `lease.claim`,
records the booking. Lines 113 and 115 put the card hold and the event into the outbox in the same
transaction, so a rollback leaves nothing behind."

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
* 📍 `RetryPolicy.java` line 56: "Line 56 is full jitter: `parkMicros` sleeps a random time between zero and
  `capMicros` from line 55. The baseline slept a fixed 10 milliseconds, so every loser came back at the same
  instant and collided again."
* 📍 `RetryPolicy.java` line 45: "Line 45: when the retry budget is spent, `execute` returns
  `ReservationResult.Busy` with `clientRetryAfter`. `api/HttpResponse.java`, line 30, turns `Busy` into HTTP
  503 with `retryAfterMs`, instead of leaking HTTP 500."
* 📍 `RetryPolicy.java` line 16, then line 24: "Line 16: `HARD_MAX_RETRIES = 2` is the SRE budget, a cap in
  code. Line 24, the constructor, clamps `maxRetries` with `Math.min(maxRetries, HARD_MAX_RETRIES)`, so
  `retry.max.retries=5` in the config can't cause a retry storm."
* 📍 `RetryPolicy.java` line 43: "Line 43 catches only `LockWaitTimeoutException` and
  `TransientDbException`. A 409 conflict is never retried: a 409 is a business answer, another customer owns
  the slot, and asking again 10 milliseconds later can't change the answer. Retrying a 409 would only add
  load on the primary during the burst."

### 3.4 Build: the integration point shows up
**DO**:
```bash
./scripts/build.sh
```
**EXPECT**: `1 error` in `ServiceNode.java:31`, the constructor needs a `LockingStrategy`
(`expected-output/3a-build-after-paste.txt`).

**SAY**: "One compile error, in `cluster/ServiceNode.java` line 31: the new `ReservationService` constructor
needs a `LockingStrategy`, so each pod has to choose a locking strategy. The pod wiring is mine to write."

### 3.5 ✍️ T7: wire the strategy into each pod
**DO**: Double-click `cluster/ServiceNode.java`. Drag in the gutter from line **31** to line **33** and type:
```java
        SlotAvailabilityChecker availability = new SlotAvailabilityChecker(reservations);
        LockingStrategy locking = config.lockingStrategy().equals("fenced")
                ? new SlotBucketFence(config.slotBucketSize()) : new PessimisticResourceLock(resources, availability);
        this.service = new ReservationService(name, db, reservations, resources, outbox, availability,
                locking, RetryPolicy.fromConfig(config), metrics);
```
The five lines are now lines **31–35** of `ServiceNode.java`.

📍 `cluster/ServiceNode.java` lines 32–33, then lines 34–35
**SAY**: "Lines 32 and 33: each pod reads `reservation.locking.strategy`. The value `fenced` gives
`SlotBucketFence` with the configured bucket size, and any other value gives `PessimisticResourceLock`.
Lines 34 and 35 pass the chosen `locking` into `ReservationService`. The payment gateway and the event bus
no longer go into `ReservationService`; the outbox relay delivers payment holds and events after COMMIT."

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
📍 `config/reservation.properties` lines 22–27, then line 7
**SAY**: "`reservation.local.lock.enabled` is gone. Line 22 starts with `reservation.locking.strategy=pessimistic`,
the simpler candidate. Line 24: two retries. Lines 25 and 26: a jitter window of 2 to 20 milliseconds.
Line 27: a 200 millisecond Retry-After on the HTTP 503. Line 7, `db.lock.wait.timeout.ms=50`, stays as the
DBA set it."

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
**DO**: Scroll the terminal up to `▶ strategy: pessimistic` and its `20x burst, round 1` block, then down to
`▶ strategy: fenced`, then to the `RESULT` line.

**SAY** (say the decision while the comparison is on screen). Replace the numbers in *italics* with the
numbers on your own screen:
* At the two `overlap race` lines and the `double bookings` lines: "Both candidates are correct: zero double
  bookings in the overlap race and in every burst round, on three pods. So correctness doesn't decide
  between `pessimistic` and `fenced`."
* At `pessimistic`, `20x burst, round 1`, the `db locks` and `retries` lines: "`pessimistic` is rejected.
  Every booking on Centre Court, even a cold slot, queues on the one resource row. In round 1, *83* requests
  waited the full 50 milliseconds and were aborted by `lock_timeout`, *0.64* aborts per request against the
  0.10 allowed. Every abort becomes a retry, so retry amplification is *1.64x* against the 1.10x budget. The
  verdict line says REJECT, 6 checks failed."
* At `fenced`, `20x burst, round 1`: "`fenced` is accepted: zero lock timeouts, the worst lock wait well under
  50 milliseconds, one attempt per request and 1.00x amplification, because bookings at different times lock
  different `slot_bucket` rows. `fenced` has the same correctness as `pessimistic` and stays inside both
  limits."
* At the `RESULT` line: "`RESULT: accepted=[fenced]  rejected=[pessimistic]`. The decision is `fenced`."

### 4.2 (Only if you are ahead of the 36:00 checkpoint) Cross-check with the existing suite
**DO**:
```bash
./scripts/test.sh burst timeout
```
**EXPECT**: `RESULT: 6 passed, 1 failed`, `BurstContentionTest.lockWaitAndRetryBudget` on amplification ≈ 1.5x.

**SAY**: "The existing `BurstContentionTest.lockWaitAndRetryBudget` agrees: with `pessimistic` configured,
`lockWaitAndRetryBudget` fails on retry amplification. And `LockTimeoutRetryTest.stalledHolderBoundedWaiter`
now passes: three attempts, then HTTP 503 with Retry-After."

### 4.3 ✍️ T8: finalize the winner
**DO**: In `config/reservation.properties` double-click the word `pessimistic` on line **22** and type `fenced`.

📍 `config/reservation.properties` line 22
**SAY**: "Line 22 is now `reservation.locking.strategy=fenced`, so production runs `SlotBucketFence`.
`PessimisticResourceLock` stays behind the same `LockingStrategy` interface as a measured fallback."

### 4.4 Record the decision
**DO**: Chrome → `reference/docs/adr/ADR-007-reservation-locking.md` → **Copy raw file**. IntelliJ →
right-click `docs` ▸ **New ▸ Directory** → `adr` → right-click `adr` ▸ **Paste** → name
`ADR-007-reservation-locking.md` → **OK**. Scroll to line 27, *Options measured*.

📍 `docs/adr/ADR-007-reservation-locking.md` lines 31–32, then line 41
**SAY**: "`ADR-007` records the five defects, and lines 31 and 32 compare both candidates with the ranges I
measured over several runs; the exact numbers of today's run are in `reports/candidates-benchmark.txt`.
Line 41, *Decision*, records `fenced`."

### 4.5 Full verification
**DO**:
```bash
./scripts/test.sh | tee reports/final-tests.txt
./scripts/benchmark.sh | tee reports/final-benchmark.txt
```
**EXPECT**: `RESULT: 27 passed, 0 failed` (`expected-output/4-final-tests.txt`); then `verdict: ACCEPT`,
`RESULT: accepted=[configured]  rejected=[]` (`expected-output/5-final-benchmark.txt`).

**SAY**, at the two `RESULT` lines: "`test.sh` shows 27 passed, 0 failed, including the ten tests that
failed at the start. `stalledHolderBoundedWaiter` now answers HTTP 503 with Retry-After after three attempts,
instead of HTTP 500 after six attempts. `benchmark.sh` with no arguments runs the configured strategy,
`fenced` from line 22 of `reservation.properties`, and the verdict is ACCEPT on every constraint."

### 4.6 Show the evidence
**DO**: In the Project tool window expand `reports/`.

**SAY**: "The `reports` folder holds `baseline-tests.txt`, `baseline-benchmark.txt`,
`candidates-benchmark.txt` with both candidates side by side, `final-tests.txt` and `final-benchmark.txt`."

---

## Closing (≈ 1 min)
**SAY**: "To sum up: the double bookings came from a wrong overlap predicate in
`SlotAvailabilityChecker.findConflict` and a check-then-insert race that a JVM-local lock can't stop across
pods. I built a race and 20x burst harness in `LockingBenchmark` on the existing testkit, adapted two
database-backed candidates from the reference patch, and wrote the retry cap of two, the jitter, the HTTP 503
with Retry-After and the pod wiring in `ServiceNode` myself. Both candidates were correct, but
`PessimisticResourceLock` broke the lock-timeout and retry budgets at 20x, so `fenced` is the production
strategy and all 27 tests pass.

How I verified the result: the same harness that reproduced the incident 10 out of 10 times now passes, the
six existing suites pass, and the decision held over repeated runs.

One real limit: the 15-minute bucket size in `slot.bucket.minutes` is a trade-off. Smaller buckets mean
more locks per booking; larger buckets make neighbouring bookings that don't overlap wait for each other,
and denser booking traffic would push lock waits toward the 50 millisecond limit. The `slot_bucket` table
also needs a nightly cleanup and a backfill before rollout. Next time I'd make the bucket size a benchmark
dimension from the start."
