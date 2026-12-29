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
_preview_index = 0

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

def uv_sphere(name, loc, scale, material, seg=2, rings=12):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, radius=1, location=loc)
    o=bpy.context.object; o.name=name; o.scale=scale; o.data.materials.append(material)
    for p in o.data.polygons:p.use_smooth=False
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
    global _preview_index
    ob.location = ((_preview_index % 3) * 34.0, 0.0, (_preview_index // 3) * 34.0)
    _preview_index += 1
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

# Faceted low-poly hill with angular ridgelines, rock strata and grassy crown.
verts=[(0,6.8,0)]; faces=[]; segments=13
rings=[(0.28,5.9),(0.52,4.2),(0.76,2.1),(1.0,-0.65)]
for ri,(radius,height) in enumerate(rings):
    for j in range(segments):
        a=2*pi*j/segments
        wobble=1+0.075*sin(a*3+ri*1.7)+0.045*cos(a*5-ri)
        x=14*radius*wobble*cos(a); z=12*radius*wobble*sin(a)
        y=height+(0.45*sin(a*2+0.7)+0.25*cos(a*3-0.4))*radius
        if ri==1 and j in (1,5,9): y+=0.8
        if ri==2 and j in (3,7,11): y-=0.45
        verts.append((x,y,z))
for j in range(segments): faces.append((0,1+j,1+(j+1)%segments))
for ri in range(len(rings)-1):
    a0=1+ri*segments; b0=a0+segments
    for j in range(segments):
        a=a0+j; an=a0+(j+1)%segments; b=b0+j; bn=b0+(j+1)%segments
        if (j+ri)%2: faces.extend([(a,b,an),(an,b,bn)])
        else: faces.extend([(a,b,bn),(a,bn,an)])
bottom_index=len(verts)
verts.append((0,-2.15,0))
last_ring=1+(len(rings)-1)*segments
for j in range(segments):
    faces.append((last_ring+j,bottom_index,last_ring+(j+1)%segments))
hill=mesh_obj("Hill_Sculpted_LowPoly",verts,faces,grass_hi,False)
hill.data.materials.append(rock)
for poly in hill.data.polygons:
    center_y=sum(hill.data.vertices[i].co.y for i in poly.vertices)/len(poly.vertices)
    poly.material_index=0 if center_y>2.65 else 1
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

# OPEN-TOP CORRUGATED CARDBOARD GROW BOX with folded flaps and two side hand-grips.
start=len(bpy.context.scene.objects)
cardboard=mat("Recycled kraft cardboard",(0.48,.285,.13),.94,34,.24)
cardboard_light=mat("Folded cardboard edges",(0.66,.44,.24),.92,22,.12)
ink=mat("Box print | forest green",(.12,.25,.16),.78,8,.03)
slot=mat("Handle recess shadow",(.16,.095,.045),1,7,.02)
w=4.25; d=4.05; h=2.25
bevel_box("Cardboard base",(0,.16,0),(w,.28,d),cardboard,.07)
for y in [-d/2,d/2]: bevel_box("Carton wall",(0,h/2,y),(w,h,.16),cardboard,.055)
for x in [-w/2,w/2]: bevel_box("Carton wall",(x,h/2,0),(.16,h,d),cardboard,.055)
for y in [-d/2,d/2]:
    flap=bevel_box("Folded top flap",(0,h+.025,y*.68),(w*.92,.12,.82),cardboard_light,.045)
    flap.rotation_euler[0]=math.radians(8 if y>0 else -8)
for x in [-w/2,w/2]:
    flap=bevel_box("Side top flap",(x*.68,h+.025,0),(.82,.12,d*.88),cardboard_light,.045)
    flap.rotation_euler[1]=math.radians(-8 if x>0 else 8)
for x in [-w/2-.025,w/2+.025]:
    bevel_box("Handle recess",(x,1.52,0),(.035,.34,1.12),slot,.13)
    for z in [-.63,.63]:
        bevel_box("Handle folded lip",(x*1.012,1.52,z),(.07,.12,.16),cardboard_light,.035)
    for y in [1.32,1.72]:
        bevel_box("Handle folded edge",(x*1.012,y,0),(.07,.12,1.05),cardboard_light,.035)
bevel_box("Front label panel",(0,1.34,-d/2-.095),(1.65,.72,.035),cardboard_light,.045)
bevel_box("Label print",(0,1.34,-d/2-.12),(1.38,.48,.025),ink,.025)
bevel_box("Soil volume",(0,1.86,0),(w-.48,.26,d-.48),earth,.12)
for i in range(38):
    a=random.uniform(0,2*pi); r=random.uniform(.18,1.55)
    px=math.cos(a)*r; pz=math.sin(a)*r
    uv_sphere("Soil granule",(px,2.02+random.uniform(0,.035),pz),(random.uniform(.045,.11),.035,random.uniform(.045,.11)),rock)
for i in range(16):
    x=random.uniform(-1.65,1.65); z=random.uniform(-1.5,1.5)
    cylinder_between("Soil fibre",(x,2.02,z),(x+.07,2.05,z+.04),.018,.008,cardboard_light,5)
planter_parts=list(bpy.context.scene.objects)[start:]
join_export(planter_parts,"GWR_Planter_Box")

# FLOWER PLANT: low-poly stem, pointed leaves and layered petals.
start=len(bpy.context.scene.objects)
cylinder_between("Stem",(0,0,0),(.08,2.05,0),.09,.045,leaf1,7)
for side in [-1,1]:
    b=Vector((side*.0,.48,0)); tip=Vector((side*1.0,1.38,.12)); direction=tip-b
    sidev=Vector((-direction.z,0,direction.x)).normalized()*.22
    leafverts=[tuple(b),tuple(b+direction*.48+sidev),tuple(tip),tuple(b+direction*.48-sidev),tuple(b+Vector((0,.12,0)))]
    mesh_obj("Pointed leaf",leafverts,[(0,1,4),(1,2,4),(2,3,4),(3,0,4)],leaf2,False)
for k in range(7):
    a=2*pi*k/7
    uv_sphere("Petal",(0.30*cos(a),2.12+.04*sin(a),.30*sin(a)),(.28,.13,.18),flower)
uv_sphere("Flower heart",(0,2.18,0),(.16,.16,.16),petal)

plant_parts=list(bpy.context.scene.objects)[start:]plant_parts=list(bpy.context.scene.objects)[start:]
join_export(plant_parts,"GWR_Flower_Plant")

# Save a native editable Blender project with all source collections.
bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT,"GWR_Art_Assets.blend"))
print("GWR assets generated in:", OUT)
print("FBX: Island, 3 tree variants, garage, planter box, flower plant")
