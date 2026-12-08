# reservation-service: locking investigation

| Path | What it is |
|---|---|
| `input 1.zip`, `input 1/` | Brownfield multi-pod reservation service (baseline; reproduces overlapping-interval double bookings). |
| `reference/` | Reference patch: candidate locking structures (`LockingStrategy`, pessimistic resource lock, fenced slot buckets), `ReservationService`, `ReservationConfig`, `RetryPolicy` with three gaps (retry cap, 503 + Retry-After, jitter), `LockingBenchmark` skeleton with three empty methods, ADR template. |
| `recording-kit/` | Recording script (`TRANSCRIPT.md`) and expected outputs. |

The harness methods (race round, burst loop, constraint assertions), the retry cap / jitter / 503, the retry and
timeout values and the pod integration are typed in the service itself, about 35 short lines in total
(see `recording-kit/TRANSCRIPT.md`).

Requirements: JDK 21+, no Maven or Gradle (`./scripts/build.sh`, `./scripts/test.sh`).
