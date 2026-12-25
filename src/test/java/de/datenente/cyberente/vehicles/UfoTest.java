/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.vehicles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.vehicles.UfoFlight.Controls;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class UfoTest {

    static final Controls FORWARD = new Controls(true, false, false, false, false, false);
    static final Controls UP = new Controls(false, false, false, false, true, false);
    static final Controls DOWN = new Controls(false, false, false, false, false, true);
    static final Controls RIGHT = new Controls(false, false, false, true, false, false);

    static void steer(UfoFlight flight, Controls controls, int ticks) {
        for (int tick = 0; tick < ticks; tick++) flight.steer(controls);
    }

    // region Flying by hand
    @Test
    void theUfoSpeedsUpToItsTopSpeedAndHoversWithoutKeys() {
        UfoFlight flight = new UfoFlight(0f);
        steer(flight, FORWARD, 200);
        assertEquals(UfoFlight.MAX_SPEED, flight.speed(), 1e-9);
        assertEquals(UfoFlight.MAX_TILT, flight.tilt(), 1e-4);
        steer(flight, Controls.NONE, 200);
        assertEquals(0, flight.speed(), 1e-9);
        assertEquals(0, flight.climb(), 1e-9);
    }

    @Test
    void jumpClimbsAndSprintSinks() {
        UfoFlight flight = new UfoFlight(0f);
        steer(flight, UP, 50);
        assertEquals(UfoFlight.MAX_CLIMB, flight.climb(), 1e-9);
        steer(flight, DOWN, 50);
        assertEquals(-UfoFlight.MAX_CLIMB, flight.climb(), 1e-9);
    }

    @Test
    void atTheCeilingTheUfoKeepsItsSpeedButClimbsNoFurther() {
        UfoFlight flight = new UfoFlight(0f);
        steer(flight, new Controls(true, false, false, false, true, false), 50);
        double speed = flight.speed();
        flight.ceiling();
        assertEquals(0, flight.climb(), 1e-9);
        assertEquals(speed, flight.speed(), 1e-9);
        steer(flight, DOWN, 5);
        flight.ceiling();
        assertTrue(flight.climb() < 0, "sinking stays possible");
    }

    @Test
    void theUfoTurnsOnTheSpot() {
        UfoFlight flight = new UfoFlight(170f);
        steer(flight, RIGHT, 5);
        assertEquals(0, flight.speed(), 1e-9);
        assertEquals(-170f, flight.yaw(), 1e-4, "the yaw wraps at 180");
    }

    @Test
    void bedrockPilotsTurnTowardsTheirView() {
        UfoFlight flight = new UfoFlight(0f);
        flight.steerTowards(1f);
        assertEquals(0f, flight.yaw(), "inside the dead zone");
        flight.steerTowards(90f);
        assertEquals(UfoFlight.TURN, flight.yaw(), 1e-4);
    }

    @Test
    void theUndersideAlwaysTurnsAndFasterAtSpeed() {
        UfoFlight flight = new UfoFlight(0f);
        assertEquals(UfoFlight.IDLE_SPIN, flight.spin(), 1e-4);
        steer(flight, FORWARD, 200);
        assertEquals(UfoFlight.IDLE_SPIN + UfoFlight.SPEED_SPIN, flight.spin(), 1e-4);
    }
    // endregion

    // region Trip
    @Test
    void theAscentSpeedsUpToItsLimit() {
        double climb = -0.3;
        for (int tick = 0; tick < 100; tick++) {
            double next = UfoTrip.ascent(climb);
            assertTrue(next > 0 && next >= climb, "tick " + tick);
            climb = next;
        }
        assertEquals(UfoTrip.MAX_ASCENT, climb, 1e-9);
    }

    @Test
    void theDescentIsFastHighUpAndSlowAtTheGround() {
        assertEquals(-UfoTrip.MAX_DESCENT, UfoTrip.descent(250), 1e-9);
        assertEquals(-UfoTrip.MIN_DESCENT, UfoTrip.descent(0.5), 1e-9);
        // It reaches the ground and never sinks further than it is high in the last blocks
        double gap = 250;
        int ticks = 0;
        while (gap > UfoTrip.LANDED_GAP) {
            double sink = -UfoTrip.descent(gap);
            assertTrue(sink <= Math.max(gap, UfoTrip.MIN_DESCENT), "gap " + gap);
            gap -= sink;
            ticks++;
        }
        assertTrue(ticks < 20 * 20, "landing takes " + ticks + " ticks");
    }

    @Test
    void theUndersideSpinsUpDuringTheWarmUp() {
        assertEquals(UfoFlight.IDLE_SPIN, UfoTrip.warmupSpin(0), 1e-4);
        assertEquals(UfoTrip.TRIP_SPIN, UfoTrip.warmupSpin(UfoTrip.WARMUP_TICKS), 1e-4);
        assertEquals(UfoTrip.TRIP_SPIN, UfoTrip.warmupSpin(10 * UfoTrip.WARMUP_TICKS), 1e-4);
        assertEquals(3, UfoTrip.secondsLeft(1));
        assertEquals(0, UfoTrip.secondsLeft(UfoTrip.WARMUP_TICKS));
    }

    @Test
    void clientsTurnTheUndersideTheShortWay() {
        // Between two updates the underside turns by less than half a circle, else it would turn back
        assertTrue(UfoTrip.TRIP_SPIN * UfoModel.INTERPOLATION_TICKS < 180f);
    }
    // endregion

    // region Model
    @Test
    void theUndersideTurnsAroundTheCenter() {
        UfoModel.Part plate = UfoModel.RING.getFirst();
        Quaternionf quarter = UfoModel.ring(0f, 0f, 90f);
        Vector3f corner = UfoModel.corner(plate, 0, quarter);
        // The middle of the turned plate is still on the axis
        Vector3f middle =
                quarter.transform(new Vector3f(plate.size()).mul(0.5f)).add(corner);
        assertEquals(0f, middle.x, 1e-4);
        assertEquals(0f, middle.z, 1e-4);
        assertEquals(plate.center().y, middle.y, 1e-4);
    }

    @Test
    void passengersSitUnderTheDome() {
        UfoModel.Part dome = UfoModel.HULL.get(3);
        for (Vector3f place : UfoModel.PASSENGERS) {
            assertTrue(Math.abs(place.x) < dome.size().x / 2f && Math.abs(place.z) < dome.size().z / 2f);
        }
    }
    // endregion
}
