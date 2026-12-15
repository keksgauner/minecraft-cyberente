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
package de.datenente.cyberente.configuration.mappings;

import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import de.datenente.cyberente.updater.PreReleases;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code preReleases} in {@code updater.json}: a list of kinds since configVersion 6. Reads the switch of older files
 * as well: {@code true} = alpha, beta, rc and snapshot, {@code false} = none (only stable releases); a single word
 * counts as a list with one entry.
 */
public final class PreReleasesAdapter extends TypeAdapter<List<String>> {

    @Override
    public void write(JsonWriter out, List<String> value) throws IOException {
        out.beginArray();
        for (String kind : value) out.value(kind);
        out.endArray();
    }

    @Override
    public List<String> read(JsonReader in) throws IOException {
        JsonToken token = in.peek();
        return switch (token) {
            case BOOLEAN -> in.nextBoolean() ? new ArrayList<>(PreReleases.ALL_KNOWN) : new ArrayList<>();
            case STRING -> new ArrayList<>(List.of(in.nextString()));
            case BEGIN_ARRAY -> {
                List<String> kinds = new ArrayList<>();
                in.beginArray();
                while (in.hasNext()) {
                    if (in.peek() == JsonToken.STRING) {
                        kinds.add(in.nextString());
                    } else {
                        // a number or object is no kind: the entry reports it as unknown
                        kinds.add(in.peek().name().toLowerCase(Locale.ROOT));
                        in.skipValue();
                    }
                }
                in.endArray();
                yield kinds;
            }
            default -> {
                in.skipValue();
                yield new ArrayList<>(List.of(token.name().toLowerCase(Locale.ROOT)));
            }
        };
    }
}
