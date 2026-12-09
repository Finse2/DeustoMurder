"""Compile and launch the Swing courtyard from a checkout, using stock Python and JDK 25."""

import argparse
import os
from pathlib import Path
import subprocess
import sys
from zipfile import ZIP_DEFLATED, ZipFile


ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "build" / "courtyard"
CLASSES = BUILD / "classes"
CLASSPATH = os.pathsep.join(str(path) for path in (CLASSES, ROOT / "lib" / "*", ROOT / "innerProy" / "ressources"))
SCENE_PACKAGE = "activation.Screen.Lobby."


def compile_sources():
    CLASSES.mkdir(parents=True, exist_ok=True)
    paths = sorted((ROOT / "innerProy" / "src").rglob("*.java")) + sorted((ROOT / "tests").rglob("*.java"))
    argfile = BUILD / "sources.txt"
    argfile.write_text("".join(f'"{path.relative_to(ROOT).as_posix()}"\n' for path in paths), encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "-classpath", str(ROOT / "lib" / "*"),
                    "-d", str(CLASSES), "@" + str(argfile)], cwd=ROOT, check=True)


def run_java(main_class, arguments=(), headless=True, check_summary=False, low_quality=False):
    command = ["java", "-ea"]
    if headless:
        command.append("-Djava.awt.headless=true")
    if low_quality:
        command.append("-Ddeusto.lobby.lowQuality=true")
    command.extend(["-cp", CLASSPATH, main_class, *arguments])
    if not check_summary:
        subprocess.run(command, cwd=ROOT, check=True)
        return
    # The original deck and start tests report failed assertions in stdout with exit code zero.
    result = subprocess.run(command, cwd=ROOT, check=True, stdout=subprocess.PIPE)
    sys.stdout.buffer.write(result.stdout)
    sys.stdout.flush()
    if b"Failed: 0" not in result.stdout:
        raise SystemExit(f"{main_class} reported failed assertions")


def package_demo():
    resources = ROOT / "innerProy" / "ressources"
    output = BUILD / "courtyard-demo.jar"
    # The rehearsal only needs the renderer, its entry model and the packet types referenced by it.
    classes = ["mockClasses/LobbyDemo", "activation/Screen/Lobby/LobbyScene",
               "activation/Screen/Lobby/LobbyActor", "activation/Screen/Lobby/CourtyardPath",
               "activation/Screen/Lobby/LobbyAssets", "activation/Screen/Lobby/LobbyRoster",
               "Networking/packets/LobbyStatePacket", "Networking/packets/LobbyPortraitPacket",
               "Networking/common/Packet", "Networking/common/PacketType"]
    with ZipFile(output, "w") as jar:
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMain-Class: mockClasses.LobbyDemo\r\n\r\n")
        for name in classes:
            jar.write(CLASSES / (name + ".class"), name + ".class", ZIP_DEFLATED)
            for nested in CLASSES.glob(name + "$*.class"):
                jar.write(nested, nested.relative_to(CLASSES).as_posix(), ZIP_DEFLATED)
        for resource in [resources / "LobbyClaustro.png", resources / "DefaultProfile.jpg",
                         *sorted((resources / "lobby").rglob("*"))]:
            if resource.is_file():
                jar.write(resource, resource.relative_to(resources).as_posix())
        jar.write(ROOT / "LICENSE", "META-INF/LICENSE")
    print(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    subcommands = parser.add_subparsers(dest="action", required=True)
    subcommands.add_parser("test")
    subcommands.add_parser("package-demo")
    for name in ("demo", "benchmark"):
        subcommands.add_parser(name).add_argument("--low-quality", action="store_true")
    subcommands.add_parser("snapshot").add_argument("file", type=Path)
    subcommands.add_parser("window-test").add_argument("--capture", type=Path)
    args = parser.parse_args()
    compile_sources()
    if args.action == "demo":
        run_java("mockClasses.LobbyDemo", headless=False, low_quality=args.low_quality)
    elif args.action == "package-demo":
        package_demo()
    elif args.action == "test":
        run_java(SCENE_PACKAGE + "CourtyardTest")
        run_java("mockClasses.testing.LobbyNetworkTest")
        for name in ("DeckManagerTest", "GameStartTest", "PlayableMatchMockTest", "ProfileStatisticsIntegrationTest",
                     "DiceRollAnimationTest"):
            run_java("mockClasses.testing." + name, check_summary=name in ("DeckManagerTest", "GameStartTest"))
        for name in ("MultiplayerIdentityMock", "NetworkMatchIntegrationMock"):
            run_java("mockClasses." + name)
    elif args.action == "snapshot":
        destination = args.file.resolve()
        destination.parent.mkdir(parents=True, exist_ok=True)
        run_java(SCENE_PACKAGE + "CourtyardBenchmark", ["--snapshot", str(destination)])
    elif args.action == "window-test":
        capture = []
        if args.capture:
            destination = args.capture.resolve()
            destination.parent.mkdir(parents=True, exist_ok=True)
            capture = [str(destination)]
        run_java(SCENE_PACKAGE + "CourtyardWindowTest", capture, headless=False)
    else:
        run_java(SCENE_PACKAGE + "CourtyardBenchmark", low_quality=args.low_quality)


if __name__ == "__main__":
    main()
