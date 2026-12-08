package littlejlib.rammon;

import org.junit.jupiter.api.Test;

import java.time.*;

import static org.junit.jupiter.api.Assertions.*;

class IdlePeriodTest {

    static Instant at(int minutes) { return Instant.EPOCH.plus(Duration.ofMinutes(minutes)); }

    @Test void onceAfterThreeMinutesOutOfFront() {
        var p = new IdlePeriod(Duration.ofMinutes(3));
        assertFalse(p.due(at(0), true, false));
        assertFalse(p.due(at(2), true, false));
        assertTrue(p.due(at(3), true, false));
        p.done();
        assertFalse(p.due(at(30), true, false));
        assertFalse(p.due(at(31), true, true));
        assertFalse(p.due(at(32), true, false));
        assertTrue(p.due(at(35), true, false));
    }

    @Test void onlyAClearBusyMakesUsWait() {
        assertTrue(Advisor.says("{\"app\":\"x\",\"busy\": true}"));
        assertFalse(Advisor.says("{\"busy\":false}"));
        assertFalse(Advisor.says("unknown command"));
        assertFalse(new Advisor("no-such-program-for-this-test").busy());
    }
}
