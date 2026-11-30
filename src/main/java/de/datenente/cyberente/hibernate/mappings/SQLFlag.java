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
package de.datenente.cyberente.hibernate.mappings;

import de.datenente.cyberente.utils.hibernate.TimestampEntity;
import jakarta.persistence.*;
import jakarta.persistence.metamodel.StaticMetamodel;
import java.io.Serializable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/** A placed flag (see {@code flags/FlagData}). */
@RequiredArgsConstructor
@Getter
@Setter
@Entity
@Table(
        name = "flags",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_flags_uuid",
                    columnNames = {"flagUuid"})
        },
        indexes = {@Index(name = "idx_flags_world", columnList = "worldName")})
@NamedQuery(name = SQLFlag.HQL_GET_ALL, query = "FROM SQLFlag sqlFlag")
@StaticMetamodel(SQLFlag.class)
public class SQLFlag extends TimestampEntity implements Serializable {

    public static final String HQL_GET_ALL = "@HQL_GET_SQLFLAG_ALL";

    public SQLFlag(
            final String flagUuid,
            final String worldName,
            final int x,
            final int y,
            final int z,
            final float yaw,
            final String design,
            final double scale,
            final double scaleY,
            final String mount,
            final String createdBy,
            final String createdByName) {
        this.flagUuid = flagUuid;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.design = design;
        this.scale = scale;
        this.scaleY = scaleY;
        this.mount = mount;
        this.createdBy = createdBy;
        this.createdByName = createdByName;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = 36)
    String flagUuid;

    @Column(nullable = false)
    String worldName;

    /** Block the flag hangs on (top mast or pillar block, or the clicked wall block). */
    @Column(nullable = false)
    int x;

    @Column(nullable = false)
    int y;

    @Column(nullable = false)
    int z;

    @Column(nullable = false)
    float yaw;

    @Column(nullable = false, length = 32)
    String design;

    @Column(nullable = false)
    double scale;

    /**
     * Blocks per pixel from top to bottom. Nullable: the column is added by the schema update to
     * existing tables, null (older flags) means the same as {@code scale}.
     */
    @Column
    Double scaleY;

    /** {@code post}, {@code pillar} or {@code wall}; null (older flags) means {@code post}. */
    @Column(length = 16)
    String mount;

    @Column(nullable = false, length = 36)
    String createdBy;

    @Column(nullable = false, length = 16)
    String createdByName;
}
