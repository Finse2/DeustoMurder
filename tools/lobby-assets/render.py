"""Run in Blender 4.5 background mode. See README.md for a reproducible command."""
import argparse
import json
import math
import sys
from pathlib import Path

import addon_utils
import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from motion import pose

CAST = json.loads((HERE / "cast.json").read_text())
LAYOUT = [("walk_forward",0), ("walk_diagonal_left",0), ("walk_diagonal_right",0),
          ("idle",0), ("idle",24), ("idle",48), ("turn_left",0), ("turn_right",0),
          ("walk_away",0)]
COUNTS = {"idle":72, "turn_left":18, "turn_right":18}


def find(cache, name, extension):
    for pack in ("makehuman_system_assets","dress01","suits01","shoes01","gloves01","glasses01","jewelry01"):
        results = list((cache / pack).glob(f"*/*/{name}.{extension}"))
        if len(results) == 1:
            return results[0]
    raise FileNotFoundError(name)


def mh_values(path):
    pairs = {}
    for line in path.read_text(encoding="utf-8-sig", errors="replace").splitlines():
        parts = line.strip().split(maxsplit=1)
        if len(parts) == 2:
            pairs[parts[0].lower()] = parts[1].strip()
    return pairs


def surface(obj, mhmat, kind, style=None):
    """Read original UV textures. Preserve cutout alpha on hair, brows and eyewear."""
    values = mh_values(mhmat)
    mat = bpy.data.materials.new(obj.name + ".surface")
    mat.use_nodes = True
    nodes = mat.node_tree.nodes
    link = mat.node_tree.links.new
    shader = nodes.get("Principled BSDF")
    shader.inputs["Roughness"].default_value = .48 if kind in ("skin","eyes","shoes") else .69
    if kind == "skin":
        shader.inputs["Subsurface Weight"].default_value = .055
        shader.inputs["Subsurface Scale"].default_value = .009
    diffuse = values.get("diffusetexture")
    if diffuse:
        texture = nodes.new("ShaderNodeTexImage")
        texture.image = bpy.data.images.load(str(mhmat.parent / diffuse), check_existing=True)
        color = texture.outputs["Color"]
        if style in ("emerald","burgundy","charcoal","umber","silver","blackhair"):
            # A luminance ramp preserves textile print, fabric folds and silver highlights.
            palettes = {
                "emerald": ((.007,.038,.026),(.09,.31,.19)),
                "burgundy": ((.025,.003,.008),(.42,.068,.112)),
                "charcoal": ((.008,.010,.012),(.64,.62,.55)),
                "umber": ((.010,.006,.003),(.86,.69,.49)),
                "silver": ((.115,.106,.098),(.65,.64,.59)),
                "blackhair": ((.006,.004,.003),(.11,.065,.041)),
            }
            ramp = nodes.new("ShaderNodeValToRGB")
            dark, light = palettes[style]
            ramp.color_ramp.elements[0].color = (*dark,1)
            ramp.color_ramp.elements[1].color = (*light,1)
            link(color, ramp.inputs[0])
            color = ramp.outputs[0]
        link(color, shader.inputs["Base Color"])
        if kind in ("hair","brows","lashes","glasses") or values.get("transparent","").lower()=="true":
            link(texture.outputs["Alpha"], shader.inputs["Alpha"])
            mat.surface_render_method = "DITHERED"
    if kind == "gloves":
        shader.inputs["Base Color"].default_value = (.74,.70,.64,1)
        for wire in list(shader.inputs["Base Color"].links):
            mat.node_tree.links.remove(wire)
    if kind == "jewelry":
        shader.inputs["Metallic"].default_value = .32
        shader.inputs["Roughness"].default_value = .25
    if values.get("normalmaptexture"):
        tex = nodes.new("ShaderNodeTexImage")
        tex.image = bpy.data.images.load(str(mhmat.parent/values["normalmaptexture"]), check_existing=True)
        tex.image.colorspace_settings.name = "Non-Color"
        normal = nodes.new("ShaderNodeNormalMap")
        normal.inputs["Strength"].default_value = .38
        link(tex.outputs["Color"],normal.inputs["Color"])
        link(normal.outputs["Normal"],shader.inputs["Normal"])
    obj.data.materials.clear()
    obj.data.materials.append(mat)


def create_character(name, cache):
    addon_utils.enable("bl_ext.user_default.mpfb", default_set=True)
    from bl_ext.user_default.mpfb.services import HumanService, TargetService
    cfg = CAST[name]
    macro = TargetService.get_default_macro_info_dict()
    macro.update({k:cfg[k] for k in ("age","gender","weight")})
    macro["race"] = {k:float(k==cfg["heritage"]) for k in macro["race"]}
    body = HumanService.create_human(macro_detail_dict=macro)
    body.name = name.title()
    surface(body,find(cache,cfg["skin"],"mhmat"),"skin")
    rig = HumanService.add_builtin_rig(body,"game_engine")
    items = [("low-poly","Eyes","eyes"),(cfg["brows"],"Eyebrows","brows"),
             ("eyelashes01","Eyelashes","lashes"),(cfg["hair"],"Hair","hair"),
             (cfg["outfit"],"Clothes","clothes"),(cfg["shoes"],"Clothes","shoes")]
    for asset in cfg["extra"]:
        kind = "jewelry" if "pearl" in asset else "gloves" if "gloves" in asset else "glasses" if "glasses" in asset else "hat"
        items.append((asset,"Clothes",kind))
    for asset, asset_type, kind in items:
        path = find(cache,asset,"mhclo")
        obj = HumanService.add_mhclo_asset(str(path),body,asset_type=asset_type,
                                            subdiv_levels=0,material_type="NONE")
        style = cfg["palette"] if kind=="clothes" else None
        if kind=="hair":
            style = "silver" if name=="professor" else "blackhair"
        surface(obj,path.parent / mh_values(path)["material"],kind,style)
    # Bake shape keys and clothing exclusion masks in the rest pose. Keep real skin weights.
    meshes = [ob for ob in bpy.context.scene.objects if ob.type=="MESH"]
    for ob in meshes:
        arm = next(m for m in ob.modifiers if m.type=="ARMATURE")
        arm.show_viewport = False
    bpy.context.view_layer.update()
    graph = bpy.context.evaluated_depsgraph_get()
    for ob in meshes:
        mesh = bpy.data.meshes.new_from_object(ob.evaluated_get(graph),preserve_all_data_layers=True,depsgraph=graph)
        ob.modifiers.clear()
        ob.data = mesh
        arm = ob.modifiers.new("Skin","ARMATURE")
        arm.object = rig
        arm.use_deform_preserve_volume = True
        if not mesh.vertices or not mesh.polygons or not mesh.uv_layers:
            raise ValueError("Invalid geometry/UVs on "+ob.name)
        for poly in mesh.polygons:
            poly.use_smooth = True
    return rig


def add_light(name, rotation, strength, rgb, angle):
    light = bpy.data.lights.new(name,"SUN")
    ob = bpy.data.objects.new(name, light)
    bpy.context.collection.objects.link(ob)
    ob.rotation_euler = (-Vector(rotation)).to_track_quat("-Z","Y").to_euler()
    light.color = rgb
    light.energy = strength
    light.angle = math.radians(angle)
    # Each light points obliquely across the image plane so tiles do not shadow
    # their neighbours. Self-shadow gives the faces, lapels and hair depth.
    light.use_shadow = True


def render(args):
    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)
    name = args.character
    index = list(CAST).index(name)
    src = HERE / "sources" / (name+".blend")
    if args.from_source:
        bpy.ops.wm.open_mainfile(filepath=str(src))
        rig = next(o for o in bpy.context.scene.objects if o.type=="ARMATURE")
    else:
        rig = create_character(name,args.cache)
        pose(rig,"idle",0,72,index)
        bpy.context.view_layer.update()
        bpy.data.orphans_purge(do_recursive=True)
        bpy.ops.file.pack_all()
        bpy.context.preferences.filepaths.save_version = 0
        src.parent.mkdir(parents=True,exist_ok=True)
        bpy.ops.wm.save_as_mainfile(filepath=str(src),compress=True)
    meshes = [ob for ob in bpy.context.scene.objects if ob.type=="MESH"]
    bpy.context.view_layer.update()
    graph = bpy.context.evaluated_depsgraph_get()
    # Ground and frame the actual dressed, posed geometry. Buffer the hat and moving shoes.
    bounds = [ob.matrix_world @ Vector(v) for ob in meshes for v in ob.evaluated_get(graph).bound_box]
    floor = min(p.z for p in bounds)
    top = max(p.z for p in bounds)
    tile_height = (top-floor)/.88
    tile_width = tile_height/2
    up = Vector((0,.055,1)).normalized()
    optic = Vector((0,-1,.055)).normalized()
    camera = bpy.data.cameras.new("Fixed courtyard lens")
    cam = bpy.data.objects.new("Fixed courtyard lens",camera)
    bpy.context.collection.objects.link(cam)
    cam.location = optic*13
    cam.rotation_euler = (-optic).to_track_quat("-Z","Y").to_euler()
    camera.type = "ORTHO"
    camera.ortho_scale = tile_height*3
    scene = bpy.context.scene
    scene.camera = cam
    add_light("Lantern key",(-2,-3,3),2.45,(1,.72,.48),25)
    add_light("Arcade fill",(3,-2,1),1.20,(1,.83,.70),36)
    add_light("Glass roof",(.6,1.4,3),2.65,(.55,.69,1),28)
    add_light("Floor bounce",(0,-2,-.4),.42,(.75,.76,.85),42)
    scene.render.engine = "CYCLES" if args.cycles else "BLENDER_EEVEE_NEXT"
    if args.cycles:
        scene.cycles.samples = args.samples
    else:
        scene.eevee.taa_render_samples = args.samples
    scene.render.use_motion_blur = False
    scene.render.film_transparent = True
    scene.render.use_persistent_data = True
    scene.render.fps = 24
    scene.view_settings.view_transform = "AgX"
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.image_settings.compression = 22
    scene.render.resolution_x = 3*(args.height//2)
    scene.render.resolution_y = 3*args.height
    scene.render.resolution_percentage = 100
    rigs = []
    # Linked mesh data keeps the nine simultaneous views inexpensive. Object-level
    # copies retain independent armature modifiers and independent evaluated poses.
    for tile, (state, offset) in enumerate(LAYOUT):
        actor = rig if tile==0 else rig.copy()
        if tile:
            bpy.context.collection.objects.link(actor)
            mapping = {rig:actor}
            for mesh in meshes:
                cloned = mesh.copy()
                bpy.context.collection.objects.link(cloned)
                mapping[mesh] = cloned
            for mesh in meshes:
                copy = mapping[mesh]
                copy.parent = mapping[mesh.parent]
                next(m for m in copy.modifiers if m.type=="ARMATURE").object = actor
        row,col = divmod(tile,3)
        actor.location = Vector(((col-1)*tile_width,0,-floor)) + up*((1-row-.44)*tile_height)
        rigs.append((actor,state,offset))
    dest = args.output/name
    dest.mkdir(parents=True,exist_ok=True)
    (dest/"layout.json").write_text(json.dumps({"layout":LAYOUT,"counts":{k:COUNTS.get(k,24) for k,_ in LAYOUT},
              "width":args.height//2,"height":args.height,"anchor":[args.height//4,round(.94*args.height)]},indent=2))
    for frame in range(1 if args.preview else 24):
        for actor,state,offset in rigs:
            n = COUNTS.get(state,24)
            pose(actor,state,min(frame+offset,n-1),n,index)
        bpy.context.view_layer.update()
        scene.render.filepath = str(dest/f"sheet-{frame:02}.png")
        bpy.ops.render.render(write_still=True)


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--cache",type=Path,required=True)
    p.add_argument("--output",type=Path,required=True)
    p.add_argument("--character",choices=CAST,required=True)
    p.add_argument("--height",type=int,default=384)
    p.add_argument("--samples",type=int,default=16)
    p.add_argument("--preview",action="store_true")
    p.add_argument("--from-source",action="store_true")
    p.add_argument("--cycles",action="store_true")
    render(p.parse_args(sys.argv[sys.argv.index("--")+1:]))
