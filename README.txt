DEUSTO MURDER — ACHIEVEMENT ARCHIVE, PHASE 4
Base: main 46a3d664cabbb144a28cef83afb7c89d46dc386a

1. Extract the archive at the repository root. The innerProy directory contains
   eight new classes in ui/achievements and AchievementInterfaceMock.
2. From the repository root, run:
      git apply --check profile-integration.patch
      git apply profile-integration.patch
   Alternatively, in innerProy/src/ui/profile/ProfileDialog.java replace the
   existing createAchievementsPanel() method with:
      private JPanel createAchievementsPanel() {
          return new ui.achievements.ProfileAchievementPanel();
      }
   The old private createAchievement(String, int) helper is no longer called;
   it may be removed later along with unused ProfileData legacy helpers.
3. Run mockClasses.AchievementInterfaceMock with an isolated rqlite database:
      -Drqlite.http.port=4401 -Drqlite.raft.port=4402 -Drqlite.directory=./rqlite-achievement-test
4. Launch app.Main, open the investigator profile, and click Open achievement archive.
   Verify the search, category/status filters, sorting, scroll, refresh, tier icons,
   classified placeholders, and live progression on a profile with saved matches.

No new migration, resource downloads or JDBC changes required. The view uses
existing catalogue assets; missing icons fall back to a drawn emblem. The archive
loads data and image thumbnails on a SwingWorker. The UI shows all milestone
progress and separate collector progress (which excludes the collector itself).
Locked secrets are masked in the presentation model, not only visually.

Scope: collection interface and profile summary; no unlock animations or WinnerScreen
changes in this batch. The project still needs a real multiplayer and visual UI test.
