package dev.firstawakening.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SteeringModelTest {
    @Test
    void steeringAcceleratesSmoothlyAndRemainsBounded() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 200; i++) model.tick(false, true, true, false);
        assertTrue(model.sideOffset() > 0.0f);
        assertTrue(model.sideOffset() <= 4.0f);
        assertTrue(model.forwardOffset() > 0.0f);
        assertTrue(model.forwardOffset() <= 5.0f);
    }

    @Test
    void releasingKeysGraduallyReturnsTowardZero() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 30; i++) model.tick(false, true, true, false);
        float before = model.sideOffset();
        for (int i = 0; i < 10; i++) model.tick(false, false, false, false);
        assertTrue(model.sideOffset() < before);
        assertTrue(model.sideOffset() > 0.0f);
    }

    @Test
    void oppositeKeysCancelAndCenteringConverges() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 20; i++) model.tick(false, true, false, true);
        model.tick(true, true, true, true);
        model.center(1.0f);
        assertEquals(0.0f, model.sideOffset(), 0.0001f);
        assertEquals(0.0f, model.forwardOffset(), 0.0001f);
    }

    @Test
    void resetClearsAllOffsets() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 20; i++) model.tick(true, false, false, true);
        model.reset();
        assertEquals(0.0f, model.sideOffset());
        assertEquals(0.0f, model.forwardOffset());
        assertEquals(0.0f, model.interpolatedSide(0.5f));
        assertEquals(0.0f, model.interpolatedForward(0.5f));
    }
}
