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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class CarModelsTest {

    static final CarModels MODELS = CarModels.bundled(Logger.getLogger("test"));

    /** The driver's head while seated (eyes at about 1.65): no solid box may be there. */
    static final Vector3f HEAD_MIN = new Vector3f(-0.25f, 1.25f, -0.25f);

    static final Vector3f HEAD_MAX = new Vector3f(0.25f, 1.75f, 0.25f);

    /**
     * Java item models may span -16..32 pixels; the pack draws the car at 8 pixels per block, centered at 8: at most 3
     * blocks from the center and 4 blocks high.
     */
    static final float MAX_REACH = 3f;

    static final float MAX_HEIGHT = 4f;

    @Test
    void classicComesFirstAndAllModelsAreThere() {
        assertEquals(java.util.List.of("classic", "sports", "sedan", "compact", "van"), MODELS.ids());
        assertEquals("classic", MODELS.orDefault("gibtsnicht").id());
        assertEquals("sports", MODELS.get("SPORTS").orElseThrow().id());
    }

    @Test
    void everyModelHasFourWheelsAndLights() {
        for (String id : MODELS.ids()) {
            CarModel model = MODELS.get(id).orElseThrow();
            assertEquals(4, count(model, CarModel.Role.WHEEL), id);
            assertEquals(2, count(model, CarModel.Role.HEADLIGHT), id);
            assertEquals(2, count(model, CarModel.Role.TAILLIGHT), id);
            assertTrue(model.rear() > 1, id);
        }
    }

    @Test
    void noSolidBoxInTheDriversHeadAndModelsFitTheResourcePack() {
        for (String id : MODELS.ids()) {
            for (CarModel.Part part : MODELS.get(id).orElseThrow().parts()) {
                Vector3f min = new Vector3f(part.center()).sub(new Vector3f(part.size()).div(2));
                Vector3f max = new Vector3f(part.center()).add(new Vector3f(part.size()).div(2));
                boolean inHead = min.x < HEAD_MAX.x
                        && max.x > HEAD_MIN.x
                        && min.y < HEAD_MAX.y
                        && max.y > HEAD_MIN.y
                        && min.z < HEAD_MAX.z
                        && max.z > HEAD_MIN.z;
                if (part.role() != CarModel.Role.GLASS) assertFalse(inHead, id + " " + part);
                float reach = Math.max(Math.max(-min.x, max.x), Math.max(-min.z, max.z));
                assertTrue(reach <= MAX_REACH && min.y >= 0 && max.y <= MAX_HEIGHT, id + " " + part);
            }
        }
    }

    @Test
    void itemModelsKeepTheOldNamesForTheClassicCar() {
        assertEquals("cyberente:car_red", MODELS.orDefault("classic").itemModel("red"));
        assertEquals(
                "cyberente:car_sports_light_blue", MODELS.orDefault("sports").itemModel("light_blue"));
    }

    @Test
    void everyModelHasAGermanName() throws IOException {
        String json = Files.readString(Path.of("src/main/resources/storage/messages.json"), StandardCharsets.UTF_8);
        JsonObject messages = JsonParser.parseString(json).getAsJsonObject();
        for (String id : MODELS.ids()) {
            assertTrue(messages.has("vehicle.model.name." + id), id);
        }
    }

    static long count(CarModel model, CarModel.Role role) {
        return model.parts().stream().filter(part -> part.role() == role).count();
    }
}
