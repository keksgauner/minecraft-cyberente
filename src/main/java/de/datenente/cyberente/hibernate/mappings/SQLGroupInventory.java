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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Items, level and XP of a player in one world group. */
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(
        name = "group_inventories",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_group_inventories_player_group",
                    columnNames = {"playerUuid", "groupName"})
        })
@NamedQuery(
        name = SQLGroupInventory.HQL_GET_LIST_BY_PLAYER_UUID,
        query = "FROM SQLGroupInventory inventory WHERE inventory.playerUuid = :playerUuid")
@NamedQuery(
        name = SQLGroupInventory.HQL_GET_BY_PLAYER_AND_GROUP,
        query = "FROM SQLGroupInventory inventory"
                + " WHERE inventory.playerUuid = :playerUuid AND inventory.groupName = :groupName")
public class SQLGroupInventory extends TimestampEntity {

    public static final String HQL_GET_LIST_BY_PLAYER_UUID = "@HQL_GET_SQLGROUPINVENTORY_LIST_BY_PLAYER_UUID";
    public static final String HQL_GET_BY_PLAYER_AND_GROUP = "@HQL_GET_SQLGROUPINVENTORY_BY_PLAYER_AND_GROUP";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = 36)
    String playerUuid;

    /** Binary collation: "Space" and "space" are different groups. */
    @Column(nullable = false, columnDefinition = "varchar(255) character set utf8mb4 collate utf8mb4_bin")
    String groupName;

    /** Base64 NBT, see {@code NbtInventory}. */
    @Column(nullable = false, columnDefinition = "mediumtext")
    String contents;

    @Column(nullable = false)
    int level;

    @Column(nullable = false)
    float exp;

    /** Number of the write that stored the items, see {@code WriteRule}; not the version field of Hibernate. */
    @Column(nullable = false)
    long version;
}
