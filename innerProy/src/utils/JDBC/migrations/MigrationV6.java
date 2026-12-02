package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Logger;

public final class MigrationV6
        implements DatabaseMigrationManager.Migration {

    private static final Logger LOGGER =
            Logger.getLogger(MigrationV6.class.getName());

    private record RequirementUpdate(
            String code,
            long bronze,
            long gold,
            long diamond,
            long champ
    ) {}

    private static final RequirementUpdate[] UPDATES = {

            new RequirementUpdate(
                    "VISIT_EVERY_ROOM_IN_A_MATCH",
                    1, 5, 15, 30
            ),

            new RequirementUpdate(
                    "ENTER_THE_SAME_ROOM_5_TIMES_IN_ONE_MATCH",
                    1, 5, 10, 25
            ),

            new RequirementUpdate(
                    "TOTAL_ACHIEVEMENT_MILESTONES_UNLOCKED",
                    10, 30, 70, 160
            )
    };

    // MIGRATION INFORMATION

    @Override
    public int version() {
        return 6;
    }

    @Override
    public String description() {
        return "Correct achievement progression requirements";
    }

    // APPLY MIGRATION

    @Override
    public void apply(DBManager db)
            throws SQLException {

        LOGGER.info(
                "Updating achievement requirements..."
        );

        for (RequirementUpdate update : UPDATES) {

            updateRequirements(db, update);
        }

        LOGGER.info(
                "Achievement requirements updated."
        );
    }

    // UPDATE REQUIREMENTS

    private void updateRequirements(
            DBManager db,
            RequirementUpdate update
    ) throws SQLException {

        int affected = db.executeUpdate("""
                UPDATE achievements

                SET bronze_requirement = ?,
                    gold_requirement = ?,
                    diamond_requirement = ?,
                    champ_requirement = ?

                WHERE achievement_code = ?
                """,

                update.bronze(),
                update.gold(),
                update.diamond(),
                update.champ(),

                update.code()
        );

        if (affected > 0) {

            LOGGER.info(
                    "Updated achievement: " + update.code()
            );

        } else {

            LOGGER.info(
                    "Achievement not registered yet: "
                            + update.code()
            );
        }
    }

    // VERIFY MIGRATION

    @Override
    public void verify(DBManager db)
            throws SQLException {

        if (!db.tableExists("achievements")) {

            throw new SQLException(
                    "Missing achievements table."
            );
        }

        if (!db.tableExists("player_achievements")) {

            throw new SQLException(
                    "Missing player_achievements table."
            );
        }

        for (RequirementUpdate update : UPDATES) {

            verifyRequirements(db, update);
        }

        LOGGER.info(
                "Achievement migration verified successfully."
        );
    }

    // VERIFY INDIVIDUAL ACHIEVEMENT

    private void verifyRequirements(
            DBManager db,
            RequirementUpdate update
    ) throws SQLException {

        try (ResultSet rs = db.executeQuery("""
                SELECT achievement_code
                FROM achievements

                WHERE achievement_code = ?

                AND (
                    bronze_requirement IS NOT ?
                    OR gold_requirement IS NOT ?
                    OR diamond_requirement IS NOT ?
                    OR champ_requirement IS NOT ?
                )
                """,

                update.code(),

                update.bronze(),
                update.gold(),
                update.diamond(),
                update.champ()
        )) {

            if (rs.next()) {

                throw new SQLException(
                        "Incorrect achievement requirements: "
                                + update.code()
                );
            }
        }
    }
}