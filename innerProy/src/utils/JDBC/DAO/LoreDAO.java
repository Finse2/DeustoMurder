
package utils.JDBC.DAO;

import EasterEgg.Lore.LoreDiscovery;

import utils.JDBC.DatabaseService;

import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Represents the lore DAO.
 */
public final class LoreDAO {

    /** Database stored as <code>DatabaseService</code>. */
    private final DatabaseService database;

    // =====================================================
    // CONSTRUCTORS
    // =====================================================

    /**
     * Creates a new <code>LoreDAO</code>.
     */
    public LoreDAO() {

        this(DatabaseService.getInstance());
    }

    /**
     * Creates a new <code>LoreDAO</code>.
     * Updates <code>this.database</code>.
     *
     * @param database database (<code>DatabaseService</code>)
     */
    public LoreDAO(DatabaseService database) {

        this.database =
                Objects.requireNonNull(database);
    }

    // =====================================================
    // SAVE DISCOVERY
    // =====================================================

    /**
     * Saves the discovery.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @throws Exception if the operation reports this exception
     */
    public void saveDiscovery(
            UUID playerId,
            LoreDiscovery discovery
    ) throws Exception {

        Objects.requireNonNull(playerId);

        validateDiscovery(discovery);

        database.execute(db -> {

            db.executeUpdate("""

                    INSERT INTO player_lore_discoveries (

                        player_id,

                        discovery_id,

                        discovered_at
                    )

                    SELECT player_id, ?, ?

                    FROM players

                    WHERE player_id = ?

                    ON CONFLICT (
                        player_id,
                        discovery_id
                    )

                    DO NOTHING

                    """,

                    discovery.name(),

                    System.currentTimeMillis(),

                    playerId.toString()
            );

            // Verify that the discovery exists.
            // This also detects nonexistent player IDs.

            try (ResultSet rs = db.executeQuery("""

                    SELECT 1

                    FROM player_lore_discoveries

                    WHERE player_id = ?

                    AND discovery_id = ?

                    """,

                    playerId.toString(),

                    discovery.name()
            )) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Could not persist lore discovery."
                    );
                }
            }

            return null;
        });
    }

    // =====================================================
    // LOAD DISCOVERIES
    // =====================================================

    /**
     * Loads the discoveries.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the resulting <code>Set&lt;LoreDiscovery&gt;</code> value
     * @throws Exception if the operation reports this exception
     */
    public Set<LoreDiscovery> loadDiscoveries(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            EnumSet<LoreDiscovery> discoveries =
                    EnumSet.noneOf(
                            LoreDiscovery.class
                    );

            try (ResultSet rs = db.executeQuery("""

                    SELECT discovery_id

                    FROM player_lore_discoveries

                    WHERE player_id = ?

                    ORDER BY discovered_at

                    """,

                    playerId.toString()
            )) {

                while (rs.next()) {

                    String identifier =
                            rs.getString(
                                    "discovery_id"
                            );

                    try {

                        LoreDiscovery discovery =
                                LoreDiscovery.valueOf(
                                        identifier
                                );

                        validateDiscovery(discovery);

                        discoveries.add(discovery);

                    } catch (IllegalArgumentException e) {

                        throw new SQLException(

                                "Invalid stored lore discovery: "
                                        + identifier,

                                e
                        );
                    }
                }
            }

            return Set.copyOf(discoveries);
        });
    }

    // =====================================================
    // CHECK DISCOVERY
    // =====================================================

    /**
     * Reports whether the discovery is present.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @param discovery discovery (<code>LoreDiscovery</code>)
     * @return whether the discovery is present
     * @throws Exception if the operation reports this exception
     */
    public boolean hasDiscovery(
            UUID playerId,
            LoreDiscovery discovery
    ) throws Exception {

        Objects.requireNonNull(playerId);

        validateDiscovery(discovery);

        return database.execute(db -> {

            try (ResultSet rs = db.executeQuery("""

                    SELECT 1

                    FROM player_lore_discoveries

                    WHERE player_id = ?

                    AND discovery_id = ?

                    """,

                    playerId.toString(),

                    discovery.name()
            )) {

                return rs.next();
            }
        });
    }

    // =====================================================
    // DISCOVERY COUNT
    // =====================================================

    /**
     * Returns the discovery count.
     *
     * @param playerId player ID (<code>UUID</code>)
     * @return the discovery count
     * @throws Exception if the operation reports this exception
     */
    public int getDiscoveryCount(
            UUID playerId
    ) throws Exception {

        Objects.requireNonNull(playerId);

        return database.execute(db -> {

            try (ResultSet rs = db.executeQuery("""

                    SELECT COUNT(*) AS total

                    FROM player_lore_discoveries

                    WHERE player_id = ?

                    """,

                    playerId.toString()
            )) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Could not count lore discoveries."
                    );
                }

                return rs.getInt("total");
            }
        });
    }

    // =====================================================
    // VALIDATION
    // =====================================================

    /**
     * Validates the discovery.
     *
     * @param discovery discovery (<code>LoreDiscovery</code>)
     */
    private static void validateDiscovery(
            LoreDiscovery discovery
    ) {

        Objects.requireNonNull(discovery);

        switch (discovery) {

            case COUNCIL_DISCOVERED,
                 FINAL_DECISION,
                 FINAL_TRANSMISSION ->

                    throw new IllegalArgumentException(

                            "Discovery requires derived or "
                                    + "ending-specific persistence: "
                                    + discovery
                    );

            default -> {

                // Ordinary discovery.
            }
        }
    }
}
