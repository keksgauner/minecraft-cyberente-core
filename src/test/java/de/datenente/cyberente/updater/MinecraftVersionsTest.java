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
package de.datenente.cyberente.updater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class MinecraftVersionsTest {

    private static MinecraftVersions of(String versions) {
        return MinecraftVersions.of("## Installation\n**Minecraft:** " + versions + "\r\n\nText")
                .orElseThrow();
    }

    @Test
    void patchesBelongToTheirVersion() {
        MinecraftVersions versions = of("26.3");
        for (String server : new String[] {"26.3", "26.3.1", "26.3-rc-2"}) assertTrue(versions.fits(server), server);
        for (String server : new String[] {"26.2", "26.2.3", "26.4", "26.30"}) {
            assertFalse(versions.fits(server), server);
        }
    }

    @Test
    void rangesAndLists() {
        MinecraftVersions range = of("26.3.1 - 26.4");
        for (String server : new String[] {"26.3.1", "26.3.9", "26.4", "26.4.2"})
            assertTrue(range.fits(server), server);
        for (String server : new String[] {"26.3", "26.5"}) assertFalse(range.fits(server), server);
        MinecraftVersions list = of("26.2, 26.4");
        assertTrue(list.fits("26.4.1"));
        assertFalse(list.fits("26.3"));
    }

    @Test
    void onlyAnOldServerNeedsAnotherMinecraft() {
        assertEquals(Optional.of("26.4"), of("26.2, 26.5, 26.4").neededBy("26.3"));
        assertEquals(Optional.empty(), of("26.2").neededBy("26.3"));
        assertEquals(Optional.empty(), of("26.3").neededBy("26.3.1"));
    }

    @Test
    void whatNobodyCanReadCountsForAll() {
        for (String text : new String[] {
            "", "Minecraft 26.3", "**Minecraft:** bald", "**Minecraft:** 26.3, neu", "Für **Minecraft:** 26.3"
        }) {
            assertEquals(Optional.empty(), MinecraftVersions.of(text), text);
        }
        assertTrue(of("26.3").fits("26w14a"));
    }
}
