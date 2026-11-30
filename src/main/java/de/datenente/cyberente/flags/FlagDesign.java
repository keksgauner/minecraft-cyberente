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
package de.datenente.cyberente.flags;

import java.util.List;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;

/**
 * A flag picture from {@code flags.json}.
 *
 * @param id short id, e.g. {@code de}
 * @param name display name, e.g. {@code Deutschland}
 * @param width columns (pixels along the flag)
 * @param height pixels from top to bottom
 * @param columns runs per column, see {@link FlagGrid}
 * @param bannerBase base color of the banner look (item and Bedrock fallback)
 * @param bannerPatterns banner patterns, bottom layer first
 */
public record FlagDesign(
        String id,
        String name,
        int width,
        int height,
        List<List<FlagGrid.Run<Material>>> columns,
        DyeColor bannerBase,
        List<Pattern> bannerPatterns) {

    public int displayCount() {
        return FlagGrid.displayCount(this.columns);
    }

    public Material bannerMaterial() {
        return Material.valueOf(this.bannerBase.name() + "_BANNER");
    }

    public Material wallBannerMaterial() {
        return Material.valueOf(this.bannerBase.name() + "_WALL_BANNER");
    }

    public Material particleMaterial() {
        return Material.valueOf(this.bannerBase.name() + "_WOOL");
    }
}
