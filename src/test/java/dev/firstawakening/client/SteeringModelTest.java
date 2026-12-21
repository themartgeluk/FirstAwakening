package dev.firstawakening.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SteeringModelTest {
    @Test
    void steeringAcceleratesSmoothlyAndRemainsBounded() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 200; i++) model.tick(false, true, true, false);
        assertTrue(model.sideOffset() > 0.0f);
        assertTrue(model.sideOffset() <= 12.0f);
        assertTrue(model.forwardOffset() > 0.0f);
        assertTrue(model.forwardOffset() <= 12.0f);
    }

    @Test
    void renderInterpolationTracksOnlyTheSmallPerTickMovement() {
        SteeringModel model = new SteeringModel();
        model.tick(false, true, true, false);
        float halfwaySide = model.interpolatedSide(0.5f);
        assertTrue(halfwaySide > 0.0f);
        assertTrue(halfwaySide < model.sideOffset());
        assertTrue(model.sideOffset() < 0.09f);
    }

    @Test
    void releasingKeysStopsWithoutRecentering() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 30; i++) model.tick(false, true, true, false);
        float before = model.sideOffset();
        for (int i = 0; i < 30; i++) model.tick(false, false, false, false);
        assertTrue(model.sideOffset() >= before);
        float stopped = model.sideOffset();
        model.tick(false, false, false, false);
        assertEquals(stopped, model.sideOffset(), 0.001f);
    }

    @Test
    void centeringAndResetClearOffsets() {
        SteeringModel model = new SteeringModel();
        for (int i = 0; i < 20; i++) model.tick(false, true, false, true);
        model.center(1.0f);
        assertEquals(0.0f, model.sideOffset(), 0.0001f);
        assertEquals(0.0f, model.forwardOffset(), 0.0001f);
        model.tick(true, false, false, true);
        model.reset();
        assertEquals(0.0f, model.interpolatedSide(0.5f));
        assertEquals(0.0f, model.interpolatedForward(0.5f));
    }
}
