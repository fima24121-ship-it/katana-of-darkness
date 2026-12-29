# GROW WITH RAIN — stylized asset generator
# Run in Blender 3.6+ / 4.x: Scripting > Open > Run Script.
# Creates editable, UV-mapped, textured low-poly/smooth assets and exports FBX files.
import bpy, math, os, random
try:
    bpy.ops.preferences.addon_enable(module='io_scene_fbx')
except Exception:
    pass
from mathutils import Vector
from math import sin, cos, pi
random.seed(2412)

_script_text = next((t for t in bpy.data.texts if t.name.endswith("generate_gwr_assets.py")), None)
_script_dir = os.path.dirname(_script_text.filepath) if _script_text and _script_text.filepath else ""
_project_dir = os.path.dirname(bpy.data.filepath) if bpy.data.filepath else ""
OUT = os.path.join(_script_dir or _project_dir or os.getcwd(), "GWR_Exports")
os.makedirs(OUT, exist_ok=True)

# Clean scene
bpy.ops.object.select_all(action='SELECT')
bpy.ops.object.delete(use_global=False)
for datablocks in (bpy.data.meshes, bpy.data.curves, bpy.data.materials):
    pass

def mat(name, color, rough=.72, noise_scale=5.0, bump=.12, metallic=0.0):
    m=bpy.data.materials.new(name); m.diffuse_color=(*color,1); m.use_nodes=True
    n=m.node_tree.nodes; l=m.node_tree.links
    bs=n.get("Principled BSDF"); bs.inputs["Base Color"].default_value=(*color,1)
    bs.inputs["Roughness"].default_value=rough; bs.inputs["Metallic"].default_value=metallic
    tex=n.new("ShaderNodeTexNoise"); tex.inputs["Scale"].default_value=noise_scale
    tex.inputs["Detail"].default_value=3.0; tex.inputs["Roughness"].default_value=.72
    ramp=n.new("ShaderNodeValToRGB"); ramp.color_ramp.elements[0].position=.2
    ramp.color_ramp.elements[0].color=(*(c*.72 for c in color),1)
    ramp.color_ramp.elements[1].position=.82
    ramp.color_ramp.elements[1].color=(*(min(1,c*1.22) for c in color),1)
    l.new(tex.outputs["Fac"],ramp.inputs["Fac"]); l.new(ramp.outputs["Color"],bs.inputs["Base Color"])
    if bump:
        b=n.new("ShaderNodeBump"); b.inputs["Strength"].default_value=bump
        b.inputs["Distance"].default_value=.08; l.new(tex.outputs["Fac"],b.inputs["Height"])
        l.new(b.outputs["Normal"],bs.inputs["Normal"])
    return m

grass=mat("Meadow | fine organic grain",(0.18,.48,.20),.9,18,.18)
grass_hi=mat("Sunlit grass",(0.38,.68,.22),.9,24,.12)
earth=mat("Rich soil",(0.22,.105,.045),1,13,.3)
rock=mat("Warm sandstone",(0.36,.29,.22),.95,7,.2)
bark=mat("Chestnut bark",(0.19,.075,.035),.92,12,.28)
leaf1=mat("Canopy | emerald",(0.055,.31,.12),.86,9,.16)
leaf2=mat("Canopy | lime tips",(.25,.55,.09),.86,12,.12)
leaf3=mat("Canopy | deep green",(.025,.19,.085),.9,8,.14)
paint=mat("Garage | warm ivory",(.88,.77,.56),.62,5,.08)
roof=mat("Garage | terracotta",(.58,.13,.075),.58,7,.1)
trim=mat("Painted teal trim",(.035,.31,.31),.48,6,.06)
wood=mat("Planter | honey wood",(.47,.23,.085),.76,11,.16)
metal=mat("Dark metal",(.075,.095,.105),.35,8,.08,.45)
glass=mat("Turquoise glass",(.11,.58,.67),.2,3,.02,.15)
flower=mat("Flower | coral",(.98,.22,.22),.55,9,.05)
petal=mat("Flower | golden",(.98,.67,.12),.55,9,.05)

def mesh_obj(name, verts, faces, material, smooth=False):
    me=bpy.data.meshes.new(name+"Mesh"); me.from_pydata(verts,[],faces); me.materials.append(material); me.update()
    ob=bpy.data.objects.new(name,me); bpy.context.collection.objects.link(ob)
    if smooth:
        for p in me.polygons: p.use_smooth=True
    return ob

def uv_sphere(name, loc, scale, material, seg=20, rings=12):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=seg, ring_count=rings, location=loc)
    o=bpy.context.object; o.name=name; o.scale=scale; o.data.materials.append(material)
    for p in o.data.polygons:p.use_smooth=True
    return o

def bevel_box(name, loc, scale, material, bevel=.12):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc); o=bpy.context.object; o.name=name
    o.dimensions=scale; bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
    o.data.materials.append(material); mod=o.modifiers.new("Soft crafted edges","BEVEL"); mod.width=bevel; mod.segments=3
    o.modifiers.new("Weighted corner normals","WEIGHTED_NORMAL"); return o

def cylinder_between(name, a, b, r1, r2, material, vertices=12):
    a=Vector(a); b=Vector(b); d=b-a
    bpy.ops.mesh.primitive_cone_add(vertices=vertices, radius1=r1, radius2=r2, depth=d.length, location=(a+b)/2)
    o=bpy.context.object; o.name=name; o.rotation_mode='QUATERNION'; o.rotation_quaternion=d.to_track_quat('Z','Y')
    o.data.materials.append(material)
    for p in o.data.polygons:
        if len(p.vertices)>4:p.use_smooth=True
    return o

def join_export(objects, name):
    # Convert text/curve details into mesh geometry before combining.
    bpy.ops.object.select_all(action='DESELECT')
    for o in objects:o.select_set(True)
    bpy.context.view_layer.objects.active=objects[0]
    for o in list(objects):
        if o.type != 'MESH':
            bpy.ops.object.select_all(action='DESELECT')
            o.select_set(True); bpy.context.view_layer.objects.active=o
            bpy.ops.object.convert(target='MESH')
    bpy.ops.object.select_all(action='DESELECT')
    objects=[o for o in objects if o.name in bpy.context.scene.objects]
    for o in objects:o.select_set(True)
    bpy.context.view_layer.objects.active=objects[0]
    bpy.ops.object.join()
    ob=objects[0]; ob.name=name
    # Put every exported asset pivot at its ground/origin reference so Roblox PivotTo is predictable.
    bpy.context.scene.cursor.location=(0,0,0)
    bpy.ops.object.origin_set(type='ORIGIN_CURSOR')
    # Apply modifiers and create a real UV texture atlas from the procedural materials.
    bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
    bpy.ops.object.select_all(action='DESELECT'); ob.select_set(True); bpy.context.view_layer.objects.active=ob
    bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(island_margin=.012); bpy.ops.object.mode_set(mode='OBJECT')
    atlas=bpy.data.images.new(name+"_BaseColor",width=2048,height=2048,alpha=True)
    atlas.filepath_raw=os.path.join(OUT,name+"_BaseColor.png"); atlas.file_format='PNG'
    for m in ob.data.materials:
        if not m or not m.use_nodes: continue
        nodes=m.node_tree.nodes; bs=nodes.get("Principled BSDF")
        tex=nodes.new("ShaderNodeTexImage"); tex.image=atlas; nodes.active=tex
    scene=bpy.context.scene
    scene.render.engine='CYCLES'
    scene.cycles.samples=16
    scene.render.bake.margin=12
    scene.render.bake.use_pass_color=True
    scene.render.bake.use_pass_direct=False
    scene.render.bake.use_pass_indirect=False
    bpy.ops.object.bake(type='DIFFUSE')
    atlas.save()
    for m in ob.data.materials:
        if not m or not m.use_nodes: continue
        nodes=m.node_tree.nodes; bs=nodes.get("Principled BSDF")
        tex=next((n for n in nodes if n.type=='TEX_IMAGE' and n.image==atlas),None)
        if tex and bs: m.node_tree.links.new(tex.outputs['Color'],bs.inputs['Base Color'])
    bpy.ops.export_scene.fbx(filepath=os.path.join(OUT,name+".fbx"),use_selection=True,apply_scale_options='FBX_SCALE_ALL',add_leaf_bones=False,embed_textures=True)
    return ob

# ORGANIC ISLAND: dense sculpted terrain mesh, not a flat slab.
verts=[]; faces=[]; nx=nz=55
for iz in range(nz):
    z=-15+30*iz/(nz-1)
    for ix in range(nx):
        x=-19+38*ix/(nx-1); r=math.sqrt((x/19)**2+(z/15)**2)
        t=max(0,min(1,(r-.62)/.38))
        smooth=t*t*(3-2*t)
        y=.15 - 3.6*smooth + .07*sin(x*.42)*cos(z*.31)*(1-smooth)+.04*sin(z*.8+x*.2)*(1-smooth)
        verts.append((x,y,z))
for iz in range(nz-1):
    for ix in range(nx-1):
        a=iz*nx+ix; faces.append((a,a+1,a+1+nx,a+nx))
island=mesh_obj("Island_Terrain_Sculpted",verts,faces,grass,True)
solid=island.modifiers.new("Natural earth depth","SOLIDIFY"); solid.thickness=3.4
sub=island.modifiers.new("Soft terrain","SUBSURF"); sub.levels=1
# rocky irregular underside
for i in range(18):
    ang=2*pi*i/18; x=17*cos(ang); z=13*sin(ang)
    ob=uv_sphere("Rock outcrop",(x,-1.7,z),(2.2,1.3,2.4),rock,16,10)
island_parts=[o for o in bpy.context.scene.objects if o.type=='MESH']
join_export(island_parts,"GWR_Island_Terrain")

# Separate sculpted hill mesh for placement away from player plots.
verts=[]; faces=[]; hn=40
for iz in range(hn+1):
    z=-1+2*iz/hn
    for ix in range(hn+1):
        x=-1+2*ix/hn
        r=math.sqrt(x*x+z*z)
        edge=max(0,1-r)
        y=5.8*(edge**1.25)*(0.94+0.035*sin(x*11+z*4)+0.025*cos(z*13-x*3))
        verts.append((x*14,y,z*12))
for iz in range(hn):
    for ix in range(hn):
        a=iz*(hn+1)+ix
        faces.append((a,a+1,a+hn+2,a+hn+1))
hill=mesh_obj("Hill_Sculpted",verts,faces,grass_hi,True)
solid=hill.modifiers.new("Hill earth depth","SOLIDIFY"); solid.thickness=2.2
join_export([hill],"GWR_Hill_Sculpted")

# TREE VARIANTS: tapered curved trunk, branching limbs and layered organic crowns.
def make_tree(idx, variant=0):
    start=len(bpy.context.scene.objects)
    h=[6.5,7.8,5.8][variant%3]; spread=[2.5,2.9,3.3][variant%3]
    cylinder_between("Curved trunk base",(0,0,0),(0.15,h*.48,0),.48,.24,bark,14)
    cylinder_between("Curved trunk crown",(0.15,h*.48,0),(-.18,h,0.12),.24,.08,bark,12)
    for k in range(5):
        a=2*pi*k/5+idx*.37; p=(.1,h*.48,0)
        q=(cos(a)*spread*.62,h*(.65+.04*(k%2)),sin(a)*spread*.62)
        cylinder_between("Branch",p,q,.19,.07,bark,10)
    # Asymmetric overlapping foliage masses, deliberately non-cubic.
    for k in range(11):
        a=2*pi*k/11+idx*.21; ring=.55 if k<7 else .25
        z=h*(.68+.17*sin(k*2.1))
        x=cos(a)*spread*ring; y=sin(a)*spread*ring
        sc=random.uniform(1.05,1.55)
        uv_sphere("Rounded foliage cluster",(x,z,y),(sc*1.08,sc*.88,sc),[leaf1,leaf2,leaf3][(k+idx)%3],20,12)
    objs=list(bpy.context.scene.objects)[start:]
    return join_export(objs,"GWR_Tree_Variant_"+str(variant+1))

for i in range(3): make_tree(i,i)

# GARAGE: crafted facade, curved roof silhouette, framed glass, roller door and sign.
start=len(bpy.context.scene.objects)
# base building shell with bevelled edges and roof profile
bevel_box("Garage shell",(0,2.1,0),(10,4.2,8),paint,.28)
# front facade (front is -Y)
bevel_box("Roller shutter recess",(0,1.65,-4.08),(5.4,3.1,.18),metal,.12)
for x in [-2.25,-1.5,-.75,0,.75,1.5,2.25]:
    bevel_box("Shutter rib",(x,1.65,-4.2),(.045,2.8,.06),trim,.02)
for x in [-3.8,3.8]:
    bevel_box("Window frame",(x,2.5,-4.12),(1.15,1.7,.18),trim,.1)
    bevel_box("Window glass",(x,2.5,-4.23),(.88,1.4,.05),glass,.06)
# pitched roof as custom extruded profile
v=[(-5,4.2,-4),(5,4.2,-4),(5,4.2,4),(-5,4.2,4),(-5,6.0,0),(5,6.0,0)]
f=[(0,1,5,4),(1,2,5),(2,3,4,5),(3,0,4),(0,3,2,1)]
roofob=mesh_obj("Pitched roof",v,f,roof)
# eaves and decorative fascia
for y in [-4.15,4.15]:
    bevel_box("Roof fascia",(0,4.25,y),(10.4,.25,.3),trim,.1)
bevel_box("Garage sign",(0,4.65,-4.32),(4.5,.85,.18),trim,.15)
# sign lettering
bpy.ops.object.text_add(location=(0,4.55,-4.44),rotation=(math.radians(90),0,0))
txt=bpy.context.object; txt.name="GROW sign"; txt.data.body="GROW"; txt.data.align_x='CENTER'; txt.data.size=.62; txt.data.extrude=.012; txt.data.materials.append(petal)
# roof decorative vents
for x in [-3,0,3]:
    bevel_box("Roof vent",(x,5.25,.4),(.7,.3,.9),metal,.12)
garage_parts=list(bpy.context.scene.objects)[start:]
join_export(garage_parts,"GWR_Garage_Studio")

# PLANTER BOX: thick crafted timber boards, inset soil, corner posts, decorative metal bands.
start=len(bpy.context.scene.objects)
w=4.4; d=3.6; h=1.15
bevel_box("Planter bottom",(0,.25,0),(w,.35,d),wood,.14)
for y in [-d/2,d/2]:
    for row in range(2):
        bevel_box("Long timber board",(0,.48+row*.43,y),(w,.42,.22),wood,.09)
for x in [-w/2,w/2]:
    for row in range(2):
        bevel_box("Side timber board",(x,.48+row*.43,0),(.22,.42,d),wood,.09)
for x in [-w/2+.12,w/2-.12]:
    for z in [-d/2+.12,d/2-.12]:
        bevel_box("Corner joinery",(x,.92,z),(.32,1.25,.32),trim,.08)
bevel_box("Rich soil surface",(0,1.04,0),(w-.42,.18,d-.42),earth,.18)
for y in [-d/2-.12,d/2+.12]:
    for x in [-1.4,0,1.4]:
        bevel_box("Metal planter bracket",(x,.82,y),(.12,.75,.08),metal,.035)
planter_parts=list(bpy.context.scene.objects)[start:]
join_export(planter_parts,"GWR_Planter_Box")

# FLOWER PLANT: curved stem, leaves, layered petals and a detailed centre.
start=len(bpy.context.scene.objects)
cylinder_between("Stem",(0,0,0),(.05,2.2,0),.10,.055,leaf1,10)
for side in [-1,1]:
    cylinder_between("Leaf stalk",(0,.75,0),(side*.7,1.25,.08),.055,.025,leaf1,8)
    uv_sphere("Leaf blade",(side*.72,1.28,.08),(.52,.12,.25),leaf2,16,10)
for k in range(8):
    a=2*pi*k/8
    uv_sphere("Petal",(0.38*cos(a),2.2+.05*sin(a),.38*sin(a)),(.34,.18,.22),flower if k%2 else petal,16,10)
uv_sphere("Flower heart",(0,2.29,0),(.2,.2,.2),petal,16,10)
plant_parts=list(bpy.context.scene.objects)[start:]
join_export(plant_parts,"GWR_Flower_Plant")

# Save a native editable Blender project with all source collections.
bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT,"GWR_Art_Assets.blend"))
print("GWR assets generated in:", OUT)
print("FBX: Island, 3 tree variants, garage, planter box, flower plant")
