DEUSTO MURDER — ROOT TERMINAL ACHIEVEMENT COMMANDS
Base revision: 710ec51bed4779e82d87355c75498890e37523a7

INSTALL
1. Extract this archive into the repository root (the directory containing innerProy).
2. From the repository root, run:
   git apply --check admin-achievements.patch
   git apply admin-achievements.patch
3. Rebuild the project in IntelliJ.
4. Run mockClasses.AdminCommandMock and mockClasses.AdminPermissionMock.
5. Run mockClasses.AdminAchievementCommandMock with an isolated rqlite database:
   -Drqlite.http.port=4401 -Drqlite.raft.port=4402 -Drqlite.directory=./rqlite-admin-achievement-test

ROOT TERMINAL COMMANDS
ACHIEVEMENTS
GRANT_ACHIEVEMENT WIN_GAMES GOLD
GRANT_ACHIEVEMENT LUCK_OF_THE_GODS
GRANT_ALL_ACHIEVEMENTS CONFIRM

The optional tier defaults to the highest tier defined for that family.
Only ROOT may execute the three new commands. All changes target the currently
initialized LOCAL persistent profile; no remote profile grant is implemented.
Collector progression is derived automatically rather than directly granted.
The current player achievement progress is raised, never lowered. Actual match
statistics and match history are not fabricated. Bulk grants are sequential
and can be safely retried if interrupted. Authorization is recorded in the
existing audit log; command details are logged through java.util.logging.
Use a disposable test profile/database if you do not want permanent unlocks.
Refresh or reopen the Achievement Archive after granting. No unlock animation
is implemented in this change.

VALIDATION
Patch structure was checked against exact source-anchor fixtures, and the new
command implementation passed nine smoke assertions against in-memory API
compatible test doubles. Full repository compilation and actual JDBC tests
remain to be run in the user's environment.
