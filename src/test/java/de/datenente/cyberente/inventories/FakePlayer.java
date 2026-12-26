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
package de.datenente.cyberente.inventories;

import java.io.IOException;
import org.jspecify.annotations.Nullable;

/** A player whose items are a plain text. {@code file*} is what a crash brings back. */
final class FakePlayer implements Carrier {

    static final String EMPTY = "empty";
    /** Contents that cannot be decoded. */
    static final String BROKEN = "broken";

    @Nullable String group;

    GroupItems items = new GroupItems(EMPTY, 0, 0f);

    @Nullable String fileGroup;

    GroupItems fileItems = this.items;

    boolean readFails;
    boolean replaceFails;

    void carry(String contents) {
        this.items = new GroupItems(contents, 3, 0.5f);
    }

    /** The server died: back to the last saved file. */
    void crash() {
        this.group = this.fileGroup;
        this.items = this.fileItems;
    }

    @Override
    public @Nullable String group() {
        return this.group;
    }

    @Override
    public void setGroup(String newGroup) {
        this.group = newGroup;
    }

    @Override
    public GroupItems read() {
        if (this.readFails) throw new IllegalStateException("cannot serialize");
        return this.items;
    }

    @Override
    public Runnable prepare(@Nullable GroupItems next) throws IOException {
        if (next != null && next.contents().equals(BROKEN)) throw new IOException("broken");
        return () -> {
            if (this.replaceFails) throw new IllegalStateException("cannot replace");
            this.items = next == null ? new GroupItems(EMPTY, 0, 0f) : next;
        };
    }

    @Override
    public void saveFile() {
        this.fileGroup = this.group;
        this.fileItems = this.items;
    }
}
