package utils.JDBC.migrations;

import utils.JDBC.DBManager;
import utils.JDBC.DatabaseMigrationManager;
import java.sql.SQLException;

/** Freeze the existing career order and append new awards independently of remote clocks. */
public final class MigrationV9 implements DatabaseMigrationManager.Migration {
    @Override public int version() { return 9; }
    @Override public String description() { return "Track local award order per profile"; }

    @Override public void apply(DBManager db) throws SQLException {
        // Pre-v9 awards already satisfied the (finished_at, match_id) ordering invariant.
        // Leave those in bucket zero so duplicate validation sees the original career prefix.
        if (!DatabaseMigrationManager.columnExists(db, "achievement_match_awards", "receipt_order")) {
            db.execute("""
                    ALTER TABLE achievement_match_awards ADD COLUMN receipt_order
                    INTEGER NOT NULL DEFAULT 0 CHECK (receipt_order >= 0)
                    """);
        }
        db.execute("""
                CREATE UNIQUE INDEX IF NOT EXISTS idx_award_receipt_order
                ON achievement_match_awards(player_id, receipt_order) WHERE receipt_order > 0
                """);
    }

    @Override public void verify(DBManager db) throws SQLException {
        if (!DatabaseMigrationManager.columnExists(db, "achievement_match_awards", "receipt_order")) {
            throw new SQLException("Missing local award order.");
        }
        try (var rows = db.executeQuery("""
                SELECT 1 FROM sqlite_master WHERE type = 'index'
                  AND name = 'idx_award_receipt_order' AND tbl_name = 'achievement_match_awards'
                """)) {
            if (!rows.next()) throw new SQLException("Missing local award ordering index.");
        }
    }
}
