package com.acme.reservations.testkit;

import com.acme.reservations.cluster.*;
import com.acme.reservations.config.ReservationConfig;
import com.acme.reservations.domain.*;

import java.util.*;

import static com.acme.reservations.testkit.Fixtures.*;

/** Race / 20x burst harness for candidate locking strategies: ./scripts/benchmark.sh pessimistic fenced */
public final class LockingBenchmark {

    static final int RACE_ROUNDS = 10;
    static final int BURST_ROUNDS = 3;

    private LockingBenchmark() {
    }

    public static void main(String[] args) {
        List<String> strategies = args.length == 0 ? List.of("configured") : List.of(args);
        List<String> accepted = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        for (String strategy : strategies) {
            if (!strategy.equals("configured")) {
                System.setProperty("reservation.locking.strategy", strategy);
            }
            ReservationConfig config = ReservationConfig.load();
            System.out.println();
            System.out.println("▶ strategy: " + strategy);
            Verdict verdict = new Verdict();
            overlapRace(config, verdict);
            burst(config, verdict);
            try {
                verdict.assertAll();
                accepted.add(strategy);
                System.out.println("   verdict: ACCEPT");
            } catch (AssertionError e) {
                rejected.add(strategy);
                System.out.println("   verdict: REJECT, " + e.getMessage().split(":")[0]);
            }
        }
        System.out.println();
        System.out.println("RESULT: accepted=" + accepted + "  rejected=" + rejected);
    }

    /** A fresh 3-pod cluster for one strategy (Fixtures.cluster caches the config file once per JVM). */
    static Cluster cluster(ReservationConfig config) {
        return Cluster.start(config, Constraints.NODES)
                .withResource(Resource.active(HOT_COURT, "Centre Court", 4_000))
                .withResource(Resource.active(OTHER_COURT, "Court 2", 3_000));
    }

    /** Request i goes to pod i % pods, like the load balancer's round robin, so every race crosses pods. */
    static List<LoadRunner.Submission> roundRobin(Cluster cluster, List<CreateReservationRequest> requests) {
        List<LoadRunner.Submission> submissions = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            ServiceNode node = cluster.node(i % cluster.nodes().size());
            submissions.add(new LoadRunner.Submission(requests.get(i), node.name(), node.controller()::postReservation));
        }
        return submissions;
    }

    /** Cross-pod overlap race, RACE_ROUNDS rounds on a fresh cluster each. */
    static void overlapRace(ReservationConfig config, Verdict verdict) {
        // TODO(service): race workload + double-booking counter
    }

    /** 20x hot-slot burst, BURST_ROUNDS measured rounds; round 0 is a JIT warm-up. */
    static void burst(ReservationConfig config, Verdict verdict) {
        // TODO(service): burst loop
    }

    /** One assertion per hard constraint in Constraints.java. */
    static void checkConstraints(RunReport r, Verdict verdict) {
        // TODO(service): constraint assertions
    }
}
