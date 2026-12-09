# Courtyard cast

The six editable Blender files in `sources/` contain the fitted meshes, UVs, skin weights, a 53-bone MakeHuman skeleton and packed textures. The game loads only the cropped RGBA sequences and Java properties in `innerProy/ressources/lobby/characters/`. It has no Blender, Python, network or video dependency.

## Render a character

Use Python 3.11 or later, Pillow and Blender 4.5.9 LTS. From the repository root, run

```sh
python -m pip install Pillow
python -B tools/lobby-assets/rebuild.py --character detective --blender /path/to/blender
```

Omit `--character` to build the whole cast. On Windows x64, omitting `--blender` uses a Blender executable on PATH or downloads the official portable release into a temporary cache, verifies its pinned SHA-256 and runs it there. With a local Blender installation and the included sources, the render works offline. Use `--cache DIRECTORY` to keep downloads and intermediate sheets in a chosen location.

The default master tile is 192 × 384. The shipped bodies are approximately 340 px tall before runtime scaling. Use `--height 1024` for a 512 × 1024 master tile. All states share one full-body crop, so the pivot and perspective scale survive changes in pose. The seven clips have 24 FPS playback. Each walk has 24 frames, each turn has 18 and the idle has 72. The neutral camera faces the body at about 3 degrees above horizontal. The warm left key and fill, cool roof light and soft floor bounce are fixed in courtyard space.

`motion.py` poses the skeleton in place. Two-link leg IK maintains stance, arm swing counters the advancing leg, and each idle has a breathing cycle and gentle head movement. Turn-left starts facing screen-right and ends facing the camera. Turn-right starts facing screen-left. Walk-away shows the back. The clothing uses fitted, weighted meshes throughout the cycles.

## Change an outfit or add a character

1. Edit an entry in `cast.json`, or add one with a unique resource directory name. The skin, hair, eyebrows, clothes, shoes and accessories refer to filenames in the official packs. The MPFB gender, age, weight and heritage controls shape the face and body. Select an appropriate idle in `motion.py` when extending the cast.
2. Run `python -B tools/lobby-assets/rebuild.py --rebuild-models --character NAME` with the appropriate Blender option. This mode downloads seven official CC0 packs and MPFB v2.0.18. It verifies the archived inputs, privately registers MPFB under the build cache, fits the clothing, transfers rig weights, packs the textures, saves the editable source and renders. A new upstream collection also needs a pinned archive entry and a verified asset-index record in `rebuild.py`.
3. Review front, side and rear sheets under the cache's `render/NAME/` directory. Check hands, shoes, accessories and clothing intersections in motion. `process.py` rejects cut-off bodies, empty tiles, corrupt frames, static animations and invalid alpha. It examines the entire sequence to find its shared crop, removes any repeated loop endpoint, round-trips each exported PNG without loss, and publishes metadata after validating the complete role.
4. For a newly named character, add its directory name to the Java cast catalogue and ensure the server's appearance range includes that index. The four-player capacity is independent from the number of available appearances.

To repack existing intermediate sheets without running Blender, use

```sh
python -B tools/lobby-assets/process.py /path/to/cache/render --character detective
```

## Authorship and verification

The resource license manifest lists the 35 materials, garments, hairstyles and other assets used by this cast, including their authors, pack URLs, SHA-256 digests and source records. The MPFB base mesh, shape targets and skeleton have a separate CC0 record. The procedural motion and costume grading were created for this project. Original unmodified components remain available from the hash-pinned archives. See `innerProy/ressources/lobby/licenses/asset_manifest.json`.

The final build produced 1,224 RGBA PNGs totaling 50.63 MiB, across six roles and 42 clips. All frames passed visibility, margin and lossless decode checks. An initial long dress crossed its tile boundary and was replaced with the current burgundy midi dress. The six packed source files total 110.77 MiB outside the runtime resource path. The source audit checked packed image bytes, weighted geometry, UVs, materials and a connected armature modifier on every mesh. A separate offline render of the Aristocrat from its packed source reproduced the first master sheet pixel for pixel on the build machine.

Run the source audit with

```sh
blender -b --factory-startup --offline-mode --python-exit-code 2 -P tools/lobby-assets/audit_sources.py
```
