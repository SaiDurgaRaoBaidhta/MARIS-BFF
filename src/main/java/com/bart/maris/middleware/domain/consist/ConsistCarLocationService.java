package com.bart.maris.middleware.domain.consist;

import com.bart.maris.middleware.domain.InvalidRequestException;
import com.bart.maris.middleware.domain.common.LegacyBackend;
import com.bart.maris.middleware.legacy.LegacyProgramService;
import com.bart.maris.rules.Backend;
import com.bart.maris.rules.consist.ChangeYardRules;
import java.util.List;

/**
 * Move a car that is not in a consist to another location (old VHCY01I): the car is looked up when it is typed
 * (VHCY01IS-GET-CAR: VHCY1A4), and Update checks the new location against the locations list (VHCY1A1), the pseudo
 * track room (VHCY1A2) and the car before VHCY1A3 moves it. The rules are in {@link ChangeYardRules}; the messages are
 * the ones the screen shows in its message line.
 */
public final class ConsistCarLocationService {
    private final Backend backend;

    public ConsistCarLocationService(LegacyProgramService legacy) {
        this.backend = new LegacyBackend(legacy);
    }

    /** a car and where it is now; {@code movable} when the screen lets the user enter a new location */
    public record CarLocation(String car, String currentLocation, String track, String position, boolean movable, String message) {}

    /** the result of a move: the screen's message, and its message boxes */
    public record Move(String message, List<String> notices, boolean moved) {}

    private static String car(String car) {
        String c = car == null ? "" : car.strip();
        if (c.isEmpty()) throw new InvalidRequestException("A car number is required.");
        return c;
    }

    /** the screen opened, the car typed and its box left (VHCY01IS-GET-CAR) */
    private ChangeYardRules lookup(String group, String car) {
        ChangeYardRules r = new ChangeYardRules(backend, group == null ? "" : group);
        r.open();
        r.typeCar(car);
        r.getCar();
        return r;
    }

    /** VHCY01IS-GET-CAR: where the car is and whether it may be moved */
    public CarLocation car(String group, String car) {
        ChangeYardRules r = lookup(group, car(car));
        return new CarLocation(r.carText(), r.currentLocation(), r.track(), r.position(), r.updateEnabled(), r.message());
    }

    /** the car typed, the new location typed (VHCY01IS-SW), then Update (VHCY01IS-SW-UPDATE and VHCY01IS-UPDATE-X) */
    public Move move(String group, String car, String location) {
        ChangeYardRules r = lookup(group, car(car));
        r.typeLocation(location == null ? "" : location.strip());
        r.leaveLocation();
        r.update();
        return new Move(r.message(), List.of(), r.moveCalled());
    }
}
