"""Run with Blender -b --python-exit-code 2 -P audit_sources.py to audit all packed source files."""
from pathlib import Path
import json
import bpy

here = Path(__file__).resolve().parent
for role in json.loads((here/"cast.json").read_text()):
    path = here/"sources"/(role+".blend")
    bpy.ops.wm.open_mainfile(filepath=str(path))
    rigs = [obj for obj in bpy.context.scene.objects if obj.type=="ARMATURE"]
    assert len(rigs)==1 and len(rigs[0].pose.bones)>=50, "Missing humanoid rig: "+role
    meshes = [obj for obj in bpy.context.scene.objects if obj.type=="MESH"]
    for obj in meshes:
        assert len(obj.data.vertices)>0 and len(obj.data.polygons)>0 and obj.data.uv_layers, obj.name
        assert obj.data.materials and obj.data.materials[0].use_nodes, obj.name
        assert any(m.type=="ARMATURE" and m.object==rigs[0] for m in obj.modifiers), obj.name
        assert any(v.groups for v in obj.data.vertices), "Missing vertex weights: "+obj.name
    images = [im for im in bpy.data.images if im.source=="FILE"]
    assert images and all(im.packed_file and im.packed_file.size>0 for im in images), "External texture: "+role
    print(f"{role}: {len(meshes)} textured meshes, {sum(len(o.data.polygons) for o in meshes)} polygons, "
          f"{len(rigs[0].pose.bones)} bones, {len(images)} packed images",flush=True)
