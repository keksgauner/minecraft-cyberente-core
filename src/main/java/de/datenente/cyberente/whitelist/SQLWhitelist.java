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
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.hibernate.SharedColumns;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * A whitelist: the one all servers share or that of one server. The tables are also there for other programs such as a
 * website, see {@code docs/whitelist.md}. These classes only describe them, {@link WhitelistTables} reads and writes them.
 */
@Entity
@Table(name = "whitelist_lists")
public class SQLWhitelist {

    /** Case does not matter when a player is looked for by name. */
    static final String NAME_COLUMN = "varchar(64) character set utf8mb4 collate utf8mb4_general_ci";

    static final int LIST_LENGTH = 32;

    /** {@code *} for all servers, else the name of the server. */
    @Id
    @Column(length = LIST_LENGTH)
    String name;

    /** Only counts for servers without a {@link SQLWhitelistSwitch}. Written until Core 7.3.0. */
    @Column(nullable = false)
    boolean enabled;

    @Column(nullable = false, columnDefinition = SharedColumns.TIME)
    LocalDateTime changed;

    /** Null for the console. */
    @Column(columnDefinition = SharedColumns.UUID)
    String changedByUuid;

    @Column(nullable = false, columnDefinition = NAME_COLUMN)
    String changedByName;
}
