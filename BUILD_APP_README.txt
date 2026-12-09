DEUSTOMURDER — NATIVE APP BUILDER
=================================
Adapted from SordlandTreeViewerAppBuilderv5. The entry point remains app.Main.

1. INTEGRATED PROJECT
---------------------
This snapshot already includes the AppBuilder. No patch or stash is required.
The source is the current DeustoMurder-main ZIP supplied by the project owner.
All original game files and resources are retained. The builder adapts resource
paths, writable history and the native database executable location. It also
supports the new tutorial and profile resource readers.
The supplied ZIP did not contain .git, so this distribution is a source snapshot,
not a repository with Git history. Do not copy it over a newer Git checkout
without reviewing the changes first. Build outputs under build/ and dist/
are ignored by Git.

2. BUILD MACHINE REQUIREMENTS
-----------------------------
- Full JDK 21 or newer, including javac, jar, jlink and jpackage. JDK 25 is
  recommended to match the supplied IntelliJ project; JavaFX is not required.
  JAVA_HOME can explicitly select a JDK (the builder never downloads Java).
- Original lib/rqlite-jdbc-10.6.1.0.jar and the complete innerProy/ressources/.
- Native rqlited executable for the target OS/architecture. Prefer rqlite
  10.6.5 (the version specified by DatabaseConfig in the supplied project).
  The builder copies it into the package and uses it before any attempt at
  installation. It will not install or download a database server itself.
- For redistribution, include applicable third-party license notices. Set
  RQLITE_LICENSE_PATH to the rqlite license from the matching distribution;
  the builder copies it when specified. The repository LICENSE is included
  when present. Review any separately licensed bundled resources as well.

3. MACOS — BUILD ON MACOS
-------------------------
If needed, install rqlite on the BUILD machine using Homebrew:
    brew install rqlite
Or supply the appropriate rqlited executable explicitly (absolute path):
    export RQLITED_PATH="/path/to/rqlited"
Optional:
    export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
    export APP_VERSION=1.0.0
    export RQLITE_LICENSE_PATH="/path/to/rqlite/LICENSE"

From the repository root:
    chmod +x 'Build macOS App.command' scripts/*.sh
    ./scripts/package-macos.sh
Or double-click Build macOS App.command in Finder after chmod.

Output:
    dist/macos/app/DeustoMurder.app
    dist/macos/DeustoMurder-macOS.zip
    dist/macos/dmg/DeustoMurder-1.0.0.dmg

The JDK architecture determines the application architecture; the builder
checks rqlited against it using lipo. Use a matching binary and JDK (Apple
Silicon or Intel). The macOS package is not Developer ID signed/notarized by
this builder; macOS Gatekeeper may restrict distribution to other computers.

4. WINDOWS — BUILD ON WINDOWS
------------------------------
The builder searches RQLITED_PATH, PATH, and the project's existing default
rqlite installation location (%USERPROFILE%\.deustomurder\rqlite\rqlited.exe),
then the two existing rqlite test folders in the complete repository.
If it isn't installed, obtain the correct binary from the official release:
    https://github.com/rqlite/rqlite/releases/tag/v10.6.5
Then set the path in PowerShell, for example:
    $env:RQLITED_PATH = 'C:\tools\rqlite\rqlited.exe'
    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-25'
    $env:APP_VERSION = '1.0.0'
    $env:RQLITE_LICENSE_PATH = 'C:\tools\rqlite\LICENSE'
Only set JAVA_HOME if necessary; adjust all example paths to your computer.

From the root in PowerShell:
    .\scripts\package-windows.cmd
Or double-click Build Windows App.cmd when the required paths are discoverable
from that environment. Variables set in one PowerShell session apply to its
child processes, not to an independently opened Explorer window.

Output:
    dist\windows\app\DeustoMurder\DeustoMurder.exe
    dist\windows\DeustoMurder-Windows.zip
    dist\windows\installer\DeustoMurder-1.0.0.exe (optional)

WiX must be installed and on PATH for the optional installer, in a version
supported by the selected JDK's jpackage. A WiX/installer failure does not
invalidate the already-created portable app and ZIP. Keep the entire portable
folder together; the launcher EXE alone is not a self-contained executable.
Match the rqlited architecture to the Windows target and JDK. Packages are
unsigned; Windows SmartScreen may show a warning.

5. WHAT IS BUNDLED
------------------
- Compiled game and dependencies from lib/*.jar.
- Complete innerProy/ressources/ directory, including multimedia.
- Achievement CSV catalogue and related CSVs.
- Private Java runtime generated with jlink, including Swing and JDBC modules.
- Native rqlited, used for the existing RQLITE_MANAGED database mode.
- DeustoMurder icon, supplied artwork preserved with real alpha transparency.

The recipient does not need Java, IntelliJ, WiX, Homebrew or a separate rqlite
installation when the native package is built correctly. User data is still
stored in the existing home-directory locations (.deustomurder/.deustoCluedo
and other paths already used by the game); the installed app is not used as
a writable data directory. Networking/firewall requirements are unchanged.
The builder does not include your current database or user profile.

The package version defaults to 1.0.0 (builder setting, not a verified game
release version). Rebuilds replace build/appbuilder/ and the corresponding
platform directory inside dist/. Back up previous releases before rebuilding.

6. VALIDATION / LIMITATIONS
---------------------------
- Source patch checked and applied to the supplied shallow copy with git apply.
- All supplied Java sources compiled after the patch on OpenJDK 21.
- Shell scripts syntax-checked.
- Linux jpackage smoke test with the real AppPaths helper and test fixtures
  launched from an unrelated working directory: dependency JAR, resource
  path, CSV, native executable path and writable history all passed.
- The supplied shallow copy has no binary game assets or JDBC JAR. Actual
  gameplay, real JDBC/rqlite startup, Windows packaging, macOS packaging and
  installer execution have NOT been tested here. Build on each native OS
  from the complete repository and launch the resulting application before
  distributing it. PowerShell was not available in the test environment.
