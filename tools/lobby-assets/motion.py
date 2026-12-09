"""In-place FK and two-link leg IK for the CC0 MakeHuman game_engine skeleton."""
from math import cos, pi, sin, sqrt, radians
from mathutils import Quaternion, Vector


def pose(rig, state, frame, count, cast_index):
    bones = rig.pose.bones
    phase = 2 * pi * frame / count
    walk = state.startswith("walk")
    turn = state.startswith("turn")
    breath = sin(phase + cast_index * .57) if state == "idle" else sin(cast_index * .57)
    yaw = {"walk_diagonal_right":48, "walk_diagonal_left":-48, "walk_away":169}.get(state, 0)
    if turn:
        t = frame / (count - 1)
        yaw = (48 if state == "turn_left" else -48) * (1 - t*t*(3-2*t))
    rig.rotation_euler.z = radians(yaw)
    # Each value is a net rotation in the armature's rest coordinate system.
    # Mapping back through the bone's rest basis handles left/right bone roll.
    rotations = {}

    def parent_delta(bone):
        parent = bone.parent
        while parent and parent.name not in rotations:
            parent = parent.parent
        return rotations[parent.name] if parent else Quaternion()

    def assign(name, delta):
        b = bones[name]
        basis = b.bone.matrix_local.to_quaternion()
        b.rotation_mode = "QUATERNION"
        b.rotation_quaternion = basis.inverted() @ parent_delta(b).inverted() @ delta @ basis
        rotations[name] = delta

    def aim(name, direction):
        b = bones[name]
        inherited = parent_delta(b)
        axis = inherited @ (b.bone.tail_local - b.bone.head_local)
        assign(name, axis.rotation_difference(Vector(direction)) @ inherited)

    sway = sin(phase) if walk else breath*.15
    rest = 0. if walk else 1.
    resting_angles = (-4, 6, -3, -7, 5, 1)
    glance = resting_angles[cast_index % len(resting_angles)]
    assign("spine_02", Quaternion((0,0,1), radians(3.1*sway))
           @ Quaternion((1,0,0), radians(-1.5 + .8*breath)))
    assign("head", Quaternion((0,0,1), radians(-1.8*sway + 2.8*breath + rest*glance))
           @ Quaternion((0,1,0), radians(1.1*breath)))
    bones["spine_03"].scale = (1+.0035*breath, 1+.011*breath, 1+.002*breath)

    for side, sign in (("l",1), ("r",-1)):
        stride = sin(phase)*sign if walk else 0.
        swing = max(0., cos(phase)*sign) if walk else 0.
        # Ankle targets follow a low oval. The stance foot stays at floor level.
        thigh, calf, foot = [bones[name + "_" + side].bone for name in ("thigh","calf","foot")]
        hip = thigh.head_local
        ankle = foot.head_local.copy()
        ankle.x = hip.x + sign * (.018 + .006*swing)
        ankle.y += -.21*stride + sign*.025*(not walk)
        ankle.z += .075*swing*swing
        if turn:
            ankle.z += .026*max(0.,sin(2*pi*t)*sign)**2
        delta = ankle - hip
        length = min(delta.length, thigh.length + calf.length - .0002)
        unit = delta.normalized()
        along = (thigh.length**2 - calf.length**2 + length**2)/(2*length)
        projection = Vector((0.,-1.,0.))
        projected = (projection - projection.dot(unit)*unit).normalized()
        knee = hip + along*unit + sqrt(max(0., thigh.length**2-along**2))*projected
        aim(thigh.name, knee-hip)
        aim(calf.name, ankle-knee)
        assign(foot.name, Quaternion((1,0,0), radians(-5.5*swing)))

        arm = .25*stride
        # Upper arms hang close to the jacket. The elbows remain slightly bent.
        upper = Vector((sign*(.14+.02*sway), .05+arm, -1))
        lower = Vector((sign*(.02+.025*sway), -.20+arm*1.42, -1))
        if rest:
            if cast_index in (1,3,4) and side == ("l" if cast_index!=4 else "r"):
                upper = Vector((sign*.19, -.24, -.96))
                lower = Vector((-sign*.54, -.56, .45 if cast_index==3 else -.13))
            if cast_index==5:
                upper = Vector((sign*.14, -.16, -1))
                lower = Vector((-sign*.49, -.34, -.62))
        aim("upperarm_"+side, upper)
        aim("lowerarm_"+side, lower)
        for finger, curl in (("index", 9), ("middle", 13), ("ring", 16), ("pinky", 18)):
            for joint in (1,2,3):
                b = bones[f"{finger}_{joint:02}_{side}"]
                bend = Quaternion((0,1,0), radians(sign*curl))
                assign(b.name, bend @ parent_delta(b))
    return yaw
