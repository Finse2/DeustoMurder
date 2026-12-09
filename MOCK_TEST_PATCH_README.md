# DeustoMurder — mock suite corrections

Base: dbf5a92 project snapshot, with the Bluetooth/App Builder patch. This archive overlays 11 mock Java classes only. No production class, Bluetooth helper, build script, database or Git history is modified.

## Why
- Four DAO/legacy mocks now require at least the schema version that introduced their feature, and continue to test actual operations against the current V8 database.
- MigrationV2Mock explicitly registers V2 only. DatabaseMigrationManagerMock uses an empty migration list (V1-only) for downgrade rejection; its deliberately failing V3 no longer runs after an accidental upgrade to V8.
- AchievementStatisticsMock now checks that ordinary wins do NOT award Luck of the Gods (five consecutive first-turn blind victories are tested by AchievementMatchDAOMock). It still checks ordinary winning-streak progression and retention after loss.
- AdminServerMock checks the current report for local admin overrides; existing logout/access checks remain.
- GameStartTest reflects the 21-card catalogue (9 room cards excluding the accusation room, 6 actors, 6 weapons), reserving 3 solution cards. This also fixes the dependent TurnHistoryIntegrationMock assertion.
- DeustoBotIntegrationMock checks the uncommitted pending-refutation state, selects a valid private card, then checks the exact revision increment. Save/load continuation also resolves choices deterministically and compares pending state.
- NetworkMatchIntegrationMock rejects fabricated completion packets from both guest and host. It then uses authorized local admin commands to arrange an accusation-room position and read the authoritative solution for the test. A real accusation packet triggers server validation and result broadcast; winner, loser, UUID, solution and equality on both clients are still checked. This is not a test of normal board navigation to the room.

## Verification
All 11 updated Java files compiled with JDK 21 against the reviewed project. The existing AllMockTests runner reported PASS for GameStartTest, TurnHistoryIntegrationMock, DeustoBotIntegrationMock, AdminServerMock and NetworkMatchIntegrationMock. Seven database-dependent cases have NOT been rerun with rqlite: this Linux environment does not have a native rqlited binary, and the archive contains Windows rqlited.exe only. No claim is made that the entire suite is now green. Physical Bluetooth is not tested by this patch.

## Install
Close the game. From the project root, inspect git status and unzip -o the archive into the existing root. It contains only mockClasses files and this README. Do not delete the original directories. Recompile in IntelliJ, then run AllMockTests with --automatic. Preserve any local modifications to the same mock files before overwriting.
