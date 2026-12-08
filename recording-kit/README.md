# Recording kit: reservation-service locking investigation

| Path | What it is |
|---|---|
| `../input 1.zip` | Baseline project (bugs included). Extract it fresh before every take. |
| `../input 1/` | The same baseline, browsable on GitHub. |
| `../reference/` | **Reference GitHub patch** shown on camera: locking structures, `ReservationConfig`, `RetryPolicy` with three gaps, `LockingBenchmark` skeleton with three empty methods (see `reference/README.md`). |
| `TRANSCRIPT.md` | Step-by-step script: **DO** / **SAY** / **EXPECT**, with the ✍️ T1–T8 code you type by hand, a 📍 file + line pointer before every SAY that talks about code, and time checkpoints. |
| `expected-output/` | Real outputs from a dry run of every phase. |

## Time limit

Hard limit **59:59**; the last take ran 1:11:56. Typing is now about **35 short lines** (it was about 95), and
the transcript targets about 45 minutes. Watch the checkpoints at the top of `TRANSCRIPT.md`.

## Pasted vs. typed

* **Pasted from `reference/`**: `SlotBucket`, `Schema`, `LockingStrategy`, `PessimisticResourceLock`,
  `SlotBucketFence`, `ReservationService`, `ReservationConfig`, `RetryPolicy` (with gaps), the
  `LockingBenchmark` skeleton (`main`, `cluster`, `roundRobin`) and `ADR-007`.
* **Typed on camera**:
  * **Harness**: `checkConstraints` (T1, 7 lines), the burst loop `burst` (T2, 6 lines), the race round
    `overlapRace` (T3, 9 lines), and `benchmark.sh` from `test.sh` (T4, one word).
  * **Retry wiring**: `HARD_MAX_RETRIES = 2`, the 503 + Retry-After return, and the full-jitter sleep in
    `RetryPolicy` (T6, 3 lines), plus the values in `reservation.properties` (T8).
  * **Integration**: the overlap predicate (T5, 2 lines) and the `ServiceNode` strategy wiring (T7, 5 lines).
* Every typed step was replayed against a fresh `input 1.zip`. The project builds, the candidate benchmark gave
  `accepted=[fenced]  rejected=[pessimistic]` on 5 out of 5 runs, and the final suite gives 27 passed, 0 failed.

## Pre-flight checklist (before you hit record)

1. **Disable the AI agent plugin in IntelliJ** (*Settings ▸ Plugins*, untick it, restart). No AI panel may be
   visible at any point.
2. **Microphone**: move it closer and do a 10-second test recording. Your voice should be clearly louder than
   in the last take.
3. IntelliJ: editor and terminal font 16+ pt; SDK 21+ (*File ▸ Project Structure*).
4. IntelliJ: *Settings ▸ Editor ▸ General ▸ Smart Keys*: untick *Insert paired brackets* and *Insert pair
   quote*, so typed code doesn't get doubled `)` `}` `"`.
5. Chrome: open `https://github.com/Recorder20102026/recording-kit/tree/main/reference` in one tab. Keep
   `TRANSCRIPT.md` on a second screen or printed, **not** in the recorded Chrome window.
6. One silent dry run of `./scripts/test.sh` in the IntelliJ terminal, so macOS doesn't show permission dialogs.
7. Extract `input 1.zip` into a fresh folder for the take.
8. **Pace**: click, wait one second, then speak or click again.
9. A mistake in typed code: right-click the file ▸ **Local History ▸ Show History**, revert to the entry before
   the edit, type it again.

## Submission fields

* **Inputs**: `input 1.zip` (the service) **and** `input 2.zip`, a zip of the `reference/` folder (the
  reference patch). Both go in `Deliverables.zip`, and both are named in *Starting input*.
* **Final note** (fill it in, adjusting it if anything differs):
  > Input 1 (`input 1.zip`) is the brownfield reservation-service. Input 2 (`input 2.zip`) is the reference
  > patch from https://github.com/Recorder20102026/recording-kit/tree/main/reference: the candidate locking
  > structures, `ReservationService`, `ReservationConfig`, a `RetryPolicy` with three gaps and a
  > `LockingBenchmark` skeleton with three empty methods. [State here whether any part of the reference
  > patch was generated with AI before recording.] The harness methods, the retry cap / jitter / 503, the pod
  > wiring, the predicate fix and the config values were typed on camera.
* **Metadata Topology**: IntelliJ IDEA (JetBrains suite) and Google Chrome. Leave out Finder.

## Expected results

| Step | Command | Result |
|---|---|---|
| 1.3 | `./scripts/test.sh` | **17 passed, 10 failed** (same 10 every run) |
| 2.6 | `./scripts/benchmark.sh` | baseline: race 10/10 rounds double book, every burst round double books; **REJECT, 4 check(s) failed** |
| 3.4 | `./scripts/build.sh` after pasting | **1 error** in `ServiceNode.java:31` (constructor needs a `LockingStrategy`) |
| 3.7 | `./scripts/benchmark.sh pessimistic fenced` | `pessimistic` **REJECT, 6 check(s) failed** (65–95 lock timeouts/round, 1.5–1.7x); `fenced` **ACCEPT** |
| 4.2 | `./scripts/test.sh burst timeout` (optional) | 6 passed, 1 failed (`lockWaitAndRetryBudget`) |
| 4.5 | `./scripts/test.sh` + `./scripts/benchmark.sh` (fenced) | **27 passed, 0 failed**; `verdict: ACCEPT` |
