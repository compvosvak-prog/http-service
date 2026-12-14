package app.domain;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class VehicleTest {
    @Test
    void startedMinutes() {
        assertEquals(1L, Vehicle.startedMinutes(Duration.ZERO));
        assertEquals(1L, Vehicle.startedMinutes(Duration.ofNanos(1)));
        assertEquals(1L, Vehicle.startedMinutes(Duration.ofSeconds(60)));
        assertEquals(2L, Vehicle.startedMinutes(Duration.ofSeconds(60).plusNanos(1)));
        assertEquals(2L, Vehicle.startedMinutes(Duration.ofSeconds(61)));
        assertEquals(1L, Vehicle.startedMinutes(Duration.ofSeconds(-1)));
    }

    @Test
    void startedHours() {
        assertEquals(1L, Vehicle.startedHours(1));
        assertEquals(1L, Vehicle.startedHours(59));
        assertEquals(1L, Vehicle.startedHours(60));
        assertEquals(2L, Vehicle.startedHours(61));
        assertEquals(2L, Vehicle.startedHours(120));
        assertEquals(3L, Vehicle.startedHours(121));
    }

    @Test
    void caseInsensitiveTypesAndStatuses() {
        assertEquals(VehicleType.CAR, VehicleType.parse(" car "));
        assertEquals(VehicleStatus.AVAILABLE, VehicleStatus.parse("available"));
        assertThrows(ValidationException.class, () -> VehicleType.parse("TRAIN"));
        assertThrows(ValidationException.class, () -> VehicleStatus.parse("BROKEN"));
    }
}
