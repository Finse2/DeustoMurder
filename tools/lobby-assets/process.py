"""Validate Blender's private contact sheets and publish separate transparent runtime PNGs."""
import argparse
import hashlib
import json
from pathlib import Path
from statistics import median
from tempfile import TemporaryDirectory

from PIL import Image

HERE = Path(__file__).resolve().parent
DEFAULT_OUTPUT = HERE.parents[1] / "innerProy/ressources/lobby/characters"
DIRECTIONS = {"idle":"front", "walk_forward":"front", "walk_away":"back",
              "walk_diagonal_left":"left", "walk_diagonal_right":"right",
              "turn_left":"right_to_front", "turn_right":"left_to_front"}


def load_tiles(directory):
    layout = json.loads((directory/"layout.json").read_text())
    w, h = layout["width"], layout["height"]
    clips = {key:[None]*count for key,count in layout["counts"].items()}
    bounds = []
    for f in range(24):
        with Image.open(directory/f"sheet-{f:02}.png") as sheet:
            sheet.load()
            if sheet.mode!="RGBA" or sheet.size!=(3*w,3*h):
                raise ValueError(f"Invalid RGBA sheet {directory} frame {f}")
            for n,(state,offset) in enumerate(layout["layout"]):
                i = f+offset
                if i>=len(clips[state]):
                    continue
                x,y = n%3*w,n//3*h
                tile = sheet.crop((x,y,x+w,y+h))
                alpha = tile.getchannel("A")
                box = alpha.getbbox()
                if not box or alpha.getextrema()!=(0,255):
                    raise ValueError(f"Empty or opaque {state}/{i}")
                if box[0]<=0 or box[1]<=0 or box[2]>=w or box[3]>=h:
                    raise ValueError(f"Clipped {directory.name}/{state}/{i} {box}")
                bounds.append(box)
                clips[state][i] = tile
    # A single crop per character avoids changing the foot pivot at a state change.
    crop = (min(b[0] for b in bounds)-1, min(b[1] for b in bounds)-1,
            max(b[2] for b in bounds)+1, max(b[3] for b in bounds)+1)
    sole = round(median(im.getchannel("A").getbbox()[3] for im in clips["idle"]))
    head = round(median(im.getchannel("A").getbbox()[1] for im in clips["idle"]))
    return clips,crop,(layout["anchor"][0]-crop[0],sole-crop[1]),sole-head


def export(directory, root):
    clips, crop, (ax,ay), body = load_tiles(directory)
    role = directory.name
    destination = root/role
    root.mkdir(parents=True,exist_ok=True)
    w,h = crop[2]-crop[0],crop[3]-crop[1]
    total = 0
    with TemporaryDirectory(dir=root) as staging:
        staging = Path(staging)
        metadata = ["# 24 FPS in-place cycles. Speed in metres per second. Anchors in cropped pixels."]
        for state, frames in clips.items():
            looping = not state.startswith("turn")
            if looping and frames[0].tobytes()==frames[-1].tobytes():
                frames.pop()
            out = staging/state
            out.mkdir()
            hashes = set()
            for index, tile in enumerate(frames):
                sprite = tile.crop(crop)
                hashes.add(hashlib.sha256(sprite.tobytes()).digest())
                target = out/f"{index:03}.png"
                sprite.save(target,compress_level=8)
                with Image.open(target) as decoded:
                    decoded.load()
                    if decoded.tobytes()!=sprite.tobytes() or decoded.mode!="RGBA":
                        raise ValueError("PNG round-trip failure: "+str(target))
            if len(hashes)<2:
                raise ValueError("Static animation: "+state)
            info = {"count":len(frames),"fps":24,"loop":str(looping).lower(),"width":w,"height":h,
                    "anchorX":ax,"anchorY":ay,"bodyHeight":body,"direction":DIRECTIONS[state],
                    "speed":.84 if state.startswith("walk") else 0}
            metadata.extend(f"{state}.{k}={v}" for k,v in info.items())
            total += len(frames)
        # Stage all data first. Metadata is published last so a failed validation
        # can never mark a partially generated set as ready.
        manifest = staging/"metadata.properties"
        manifest.write_text("\n".join(metadata)+"\n",encoding="ascii")
        destination.mkdir(exist_ok=True)
        for state in clips:
            folder = destination/state
            folder.mkdir(exist_ok=True)
            produced = {p.name for p in (staging/state).iterdir()}
            for p in (staging/state).iterdir():
                p.replace(folder/p.name)
            for stale in folder.glob("[0-9][0-9][0-9].png"):
                if stale.name not in produced:
                    stale.unlink()
        manifest.replace(destination/manifest.name)
    print(f"{role}: {total} verified RGBA frames, {w}x{h}, pivot ({ax},{ay}), body {body}px",flush=True)


if __name__=="__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("sheets",type=Path)
    parser.add_argument("--output",type=Path,default=DEFAULT_OUTPUT)
    parser.add_argument("--character")
    args = parser.parse_args()
    roles = [args.character] if args.character else json.loads((HERE/"cast.json").read_text())
    for role in roles:
        export(args.sheets/role,args.output)
