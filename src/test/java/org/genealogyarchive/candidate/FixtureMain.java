package org.genealogyarchive.candidate;

import org.genealogyarchive.platform.installation.FixtureMechanisms;
import org.genealogyarchive.preservation.FaultPoints;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Test-only, never packaged: the candidate in a process of its own on a test's files. With {@code gas.test.pause-at=<point>}, a worker says
 * PAUSED there and does not go on.
 */
public final class FixtureMain {

    private FixtureMain() {
    }

    public static void main(String[] args) {
        Integer code = new Candidate(System.getenv(), System.out, FixtureMechanisms.FIXTURE, FixtureActions::new, Pausing.class).run(args);
        if (code != null) {
            System.exit(code);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Pausing {
        @Bean
        FaultPoints faultPoints() {
            String at = System.getProperty("gas.test.pause-at");
            return at == null ? FaultPoints.NONE : (point, operation) -> {
                if (point.name().equals(at)) {
                    System.out.println("PAUSED " + operation);
                    try {
                        Thread.sleep(Long.MAX_VALUE);
                    } catch (InterruptedException e) {
                        throw new IllegalStateException(e);
                    }
                }
            };
        }
    }
}
