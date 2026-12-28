"""Run after clean build and runGameTestServer -PtestNamespaces=mari_port -PtestDir=runs/port."""
import hashlib
import json
import re
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parent
original = root.parent / "Flavor-Immersed-Daily-Mari-1.21.1"
mod = "flavor_immersed_daily_mari"
runtime = json.loads((root/"runs/port/port_results.json").read_text(encoding="utf8"))
assert not runtime["errors"], runtime["errors"]
jar, = (root/"build/libs").glob("*.jar")
archive = zipfile.ZipFile(jar)
names = set(archive.namelist())
assert len(names) == len(archive.namelist())
classes = [n for n in names if n.endswith(".class")]
for n in classes:
    data = archive.read(n)
    assert n.startswith("com/"+mod+"/") and int.from_bytes(data[6:8],"big")==61, n
    assert b"net/neoforged" not in data and b"GameTests" not in data, n
assert b"m_" in archive.read("com/"+mod+"/CoastalShellfish.class")
assert b"m_" in archive.read("mari.refmap.json")
assert b"MixinConfigs: mari.shoal.mixins.json" in archive.read("META-INF/MANIFEST.MF")
assert not any(n.endswith(".jar") for n in names)
print(jar.name, len(classes), "Java 17 classes, SRG and refmap OK")

def unique(pairs):
    obj = dict(pairs)
    assert len(obj)==len(pairs), "duplicate JSON key"
    return obj

for name in names:
    if name.endswith((".json",".mcmeta")):
        data = archive.read(name)
        assert b"neoforge:" not in data, name
        obj = json.loads(data, object_pairs_hook=unique)
        if name.startswith("assets/"+mod+"/models/"):
            for tex in obj.get("textures",{}).values() if isinstance(obj.get("textures"),dict) else []:
                if isinstance(tex,str) and tex.startswith(mod+":"):
                    assert "assets/"+mod+"/textures/"+tex.split(":")[1]+".png" in names, (name,tex)
        if "/blockstates/" in name or "/models/" in name:
            for target in re.findall(r'"(?:model|parent)"\\s*:\\s*"'+mod+':([^"]+)"',data.decode()):
                assert "assets/"+mod+"/models/"+target+".json" in names, (name,target)

paths = {}
for base in (original/"src/main/resources", original/"src/generated/resources"):
    for file in base.rglob("*"):
        if not file.is_file() or ".cache" in file.parts: continue
        parts = list(file.relative_to(base).parts)
        if parts[0]=="data":
            if parts[2] in ("recipe","advancement","loot_table"): parts[2]+="s"
            elif parts[2]=="neoforge": parts[2]="forge"
            elif parts[2]=="tags" and parts[3] in ("item","block","entity_type","fluid","game_event"): parts[3]+="s"
        name = "/".join(parts).replace("META-INF/neoforge.mods.toml","META-INF/mods.toml")
        assert name not in paths and name in names, name
        paths[name] = file
        if "/lang/" in name:
            old=json.loads(file.read_bytes())
            new=json.loads(archive.read(name))
            assert old.items() <= new.items()
            assert new.keys()-old.keys()=={"guide."+mod+".ingredient."+k for k in ("salad_algae","soup_algae")}
        elif name.startswith("assets/"):
            assert hashlib.sha256(file.read_bytes()).digest()==hashlib.sha256(archive.read(name)).digest(), name
        if "/recipes/" in name:
            src = json.loads(file.read_bytes())
            dst = json.loads(archive.read(name))
            for key in ["result","container"]:
                if key in src:
                    value=src[key]
                    if isinstance(dst[key],str):
                        assert value["count"]==1
                        src[key]=value["id"]
                    else: value["item"]=value.pop("id")
            for ingredient in src.get("ingredients",[]):
                if ingredient.get("tag")=="c:eggs": ingredient["tag"]="forge:eggs"
            if "neoforge:conditions" in src:
                src["conditions"]=src.pop("neoforge:conditions")
                for cond in src["conditions"]: cond["type"]="forge:mod_loaded"
            assert src==dst, name
added={n for n in names if not n.endswith("/") and n.startswith(("data/","assets/"))}-paths.keys()
assert added=={"assets/minecraft/atlases/blocks.json", *("data/"+mod+"/worldgen/"+k+"/ore_diamond_medium.json" for k in ("placed_feature","configured_feature"))},added
for category, folder in [("item","models/item"),("block","blockstates"),("entity_type","textures/entity")]:
    prefix="assets/"+mod+"/"+folder+"/"
    expected={mod+":"+Path(n).stem for n in paths if n.startswith(prefix)}
    if category=="item": expected.remove(mod+":coastal_tongs_open")
    actual=set(runtime[category])
    assert expected==actual and len(actual)==len(runtime[category]), (category,expected^actual)
    print(category,len(actual))
assert runtime["block_entity_type"]==[mod+":specimen_display"]
assert runtime["creative_mode_tab"]==[mod+":main"]
assert not runtime["recipe_type"] and not runtime["recipe_serializer"]
for key in ["recipes","advancements","loot_tables","tags","models","worldgen","coastal_species"]:
    print(key,sum("/"+key+"/" in n for n in paths))
print("PNG",sum(n.endswith(".png") for n in paths),"language keys",sum(len(json.loads(archive.read(n))) for n in paths if "/lang/" in n))
