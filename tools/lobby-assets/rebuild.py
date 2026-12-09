"""Re-render the packed cast offline, or rebuild their models from hash-pinned upstream inputs."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
SYSTEM = "makehuman_system_assets"
PACKS = {
    SYSTEM:"b542127a8e25547c7c29c19f2d1d2adb9a664c80396ecd694095dbc8028a0107",
    "dress01":"f49ba54a3c93acd3c3307cc5a96cfc65daf8abfed9212a7e580791d821c9e93a",
    "suits01":"2b1d8676f3863b188e9eea98c1d8f234543d54c440e791d92b819f8ee1861f19",
    "shoes01":"ded3f70428505eabbf1f6d7b5f61196a7366ef20757103d276ad0ed336c35ada",
    "glasses01":"f215c58e09e31b7ee568c814067cb47704cee6da1f6fc01cffb8e9fca37bafdd",
    "gloves01":"ecdaee1d02749d17352791d415cb622a883350cc8a4b90eda3725aef35d9afb2",
    "jewelry01":"46673f27a65f4b9756a823313d487a220a04dd366df704dc3bd4eeba3fc6cb40",
}
MPFB_URL = "https://codeload.github.com/makehumancommunity/mpfb2/zip/refs/tags/v2.0.18"
MPFB_SHA = "ada7c4ff11e79cf6ed9b441bccabc52c9359f2848b988f66e89c14c30b21fed7"
BLENDER_URL = "https://download.blender.org/release/Blender4.5/blender-4.5.9-windows-x64.zip"
BLENDER_SHA = "41da973b9bf95bb312cbeff4d1982feb13259b43c821686b9bafea4dfe5477cf"


def pack_url(name):
    return f"https://files.makehumancommunity.org/asset_packs/{name}/{name}_cc0.zip"


def archive(cache,name,url,expected,destination):
    file = cache/(name+".zip")
    if not file.is_file():
        print("Downloading",url,flush=True)
        partial = file.with_suffix(".part")
        with urllib.request.urlopen(url,timeout=90) as source, partial.open("wb") as target:
            shutil.copyfileobj(source,target)
        partial.replace(file)
    with file.open("rb") as stream:
        if hashlib.file_digest(stream,"sha256").hexdigest()!=expected:
            raise ValueError("Archive SHA-256 mismatch: "+str(file))
    with zipfile.ZipFile(file) as bundle:
        for item in bundle.infolist():
            resolved = (destination/item.filename).resolve()
            if not resolved.is_relative_to(destination.resolve()):
                raise ValueError("Invalid archive member: "+item.filename)
        bundle.extractall(destination)


def prepare_models(cache):
    archive(cache,"mpfb",MPFB_URL,MPFB_SHA,cache)
    shutil.copytree(cache/"mpfb2-2.0.18/src/mpfb",cache/"blender-user/extensions/user_default/mpfb",
                    dirs_exist_ok=True)
    for name,checksum in PACKS.items():
        archive(cache,name,pack_url(name),checksum,cache/name)


def write_manifest(cache):
    cast = json.loads((HERE/"cast.json").read_text())
    indexes = {k:json.loads((cache/k/"packs"/(k+".json")).read_text(encoding="utf-8")) for k in PACKS}
    roles = {}
    selected = {}
    for name,cfg in cast.items():
        ids = ["low-poly","brown","eyelashes01",cfg["skin"],cfg["hair"],cfg["brows"],cfg["outfit"],cfg["shoes"],*cfg["extra"]]
        roles[name] = ids
        for asset in ids:
            pack,record = next((p,index[asset]) for p,index in indexes.items() if asset in index)
            if record["license"]!="CC0":
                raise ValueError("Unapproved upstream asset license: "+asset)
            selected[asset] = {"category":record["type"],"pack":pack,"author":record["author"],
                               "source":record["source"],"license":"CC0-1.0"}
    manifest = {
        "scope":"Six character meshes, fitted garments, UV textures, accessories, skeletal weights and their rendered sprites.",
        "license_reference":"https://creativecommons.org/publicdomain/zero/1.0/",
        "attribution_requirement":"CC0-1.0 does not require attribution. Authors are retained here as credits.",
        "base_mesh_morph_targets_and_game_engine_rig":{
            "author":"MakeHuman Community / MPFB contributors",
            "source":"https://github.com/makehumancommunity/mpfb2/tree/v2.0.18/src/mpfb/data",
            "license":"CC0-1.0",
            "license_evidence":"https://github.com/makehumancommunity/mpfb2/blob/v2.0.18/LICENSE.md",
            "archive_sha256":MPFB_SHA},
        "core_asset_credit":"MakeHuman system collection. Core asset headers credit Data Collection AB, Joel Palmius and Jonas Hauquier.",
        "resource_packs":{p:{"archive":pack_url(p),"sha256":sha,"credits_and_license":"https://static.makehumancommunity.org/assets/assetpacks/"+p+".html"} for p,sha in PACKS.items()},
        "asset_records":dict(sorted(selected.items())), "character_inputs":roles,
        "animation":{"author":"Deusto Murder lobby implementation","source":"tools/lobby-assets/motion.py",
                     "origin":"Original procedural FK/IK motion authored for this project. No external motion clips.",
                     "license":"Project license (repository LICENSE)"},
        "background":{"source":"Existing innerProy/ressources/LobbyClaustro.png","rights":"User-supplied project resource. Separate from the CC0 character collections."}
    }
    licenses = HERE.parents[1]/"innerProy/ressources/lobby/licenses"
    licenses.mkdir(parents=True,exist_ok=True)
    (licenses/"asset_manifest.json").write_text(json.dumps(manifest,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    shutil.copyfile(cache/"mpfb2-2.0.18/LICENSE.ASSETS.md",licenses/"CC0-1.0.md")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--blender",type=Path,help="Blender 4.5 executable; Windows x64 portable build is available automatically")
    parser.add_argument("--cache",type=Path,default=Path(tempfile.gettempdir())/"deusto-character-tools")
    parser.add_argument("--character",action="append",choices=json.loads((HERE/"cast.json").read_text()))
    parser.add_argument("--rebuild-models",action="store_true",help="Acquire original mesh/texture inputs and re-fit the editable .blend sources")
    parser.add_argument("--height",type=int,default=384,help="Uncropped tile height. Set 1024 for 512 x 1024 masters.")
    args = parser.parse_args()
    if not 128<=args.height<=2048 or args.height%2:
        parser.error("--height must be even and between 128 and 2048")
    cache = args.cache.resolve()
    cache.mkdir(parents=True,exist_ok=True)
    blender = args.blender or shutil.which("blender")
    if not blender:
        if sys.platform!="win32":
            parser.error("Supply --blender for this platform")
        blender = cache/"blender-4.5.9-windows-x64/blender.exe"
        if not blender.is_file():
            archive(cache,"blender",BLENDER_URL,BLENDER_SHA,cache)
    env = {**os.environ, "BLENDER_USER_RESOURCES":str(cache/"blender-user")}
    if args.rebuild_models:
        prepare_models(cache)
        write_manifest(cache)
    from process import export, DEFAULT_OUTPUT
    for name in args.character or json.loads((HERE/"cast.json").read_text()):
        cmd = [str(blender),"-b","--factory-startup","--offline-mode","--python-exit-code","2","-P",str(HERE/"render.py"),
               "--","--character",name,"--cache",str(cache),"--output",str(cache/"render"),"--height",str(args.height)]
        if not args.rebuild_models:
            cmd.append("--from-source")
        subprocess.run(cmd,env=env,check=True)
        export(cache/"render"/name,DEFAULT_OUTPUT)


if __name__=="__main__":
    main()
