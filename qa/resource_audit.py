"""Static resource and manifest consistency checks. Not a substitute for assembleDebug."""
from pathlib import Path
import re, json, xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
java=root/'app/src/main/java'
res=root/'app/src/main/res'
assets=root/'app/src/main/assets/atik_demo'
xmls=list(res.rglob('*.xml'))
errors=[];warnings=[]
for f in xmls+[root/'app/src/main/AndroidManifest.xml']:
 try:ET.parse(f)
 except ET.ParseError as ex:errors.append(f'XML invalid: {f.relative_to(root)}: {ex}')
ids=set(); draw=set(f.stem for f in (res/'drawable').glob('*')); layouts=set(f.stem for f in (res/'layout').glob('*.xml'))
for f in xmls:
 text=f.read_text(errors='replace')
 ids.update(re.findall(r'@\+id/([A-Za-z0-9_]+)',text))
 for ref in re.findall(r'@drawable/([A-Za-z0-9_]+)',text):
  if ref not in draw:errors.append(f'Missing @drawable/{ref} referenced by {f.name}')
 for ref in re.findall(r'@layout/([A-Za-z0-9_]+)',text):
  if ref not in layouts:errors.append(f'Missing @layout/{ref} referenced by {f.name}')
krefs=set();drefs=set();lrefs=set()
for f in java.rglob('*.kt'):
 t=f.read_text(errors='replace')
 t=re.sub(r'android\.R\.(?:id|drawable|layout)\.[A-Za-z0-9_]+','',t)
 krefs.update(re.findall(r'R\.id\.([A-Za-z0-9_]+)',t));drefs.update(re.findall(r'R\.drawable\.([A-Za-z0-9_]+)',t));lrefs.update(re.findall(r'R\.layout\.([A-Za-z0-9_]+)',t))
for ref in sorted(krefs-ids):errors.append('Kotlin ID missing in XML: '+ref)
for ref in sorted(drefs-draw):errors.append('Kotlin drawable missing: '+ref)
for ref in sorted(lrefs-layouts):errors.append('Kotlin layout missing: '+ref)
for f in (assets/'assets').iterdir():
 if not f.is_file():errors.append('Unexpected non-file asset '+str(f))
for ref in ['header_illustration.webp','logo_white.webp','logo_primary.webp','hero_senja.webp','poster_senja.webp','poster_ruang.webp','poster_design.webp']:
 if not (assets/'assets'/ref).is_file():errors.append('Missing demo asset: '+ref)
manifest=(root/'app/src/main/AndroidManifest.xml').read_text()
if 'ClientPreviewActivity' not in manifest:errors.append('Missing client preview Activity in manifest')
if 'android.intent.category.LAUNCHER' not in manifest:errors.append('Missing launcher intent filter')
if 'ATIK_SUPABASE_PUBLISHABLE_KEY' not in (root/'app/build.gradle.kts').read_text():warnings.append('No configured publishable key field')
report={'status':'PASS' if not errors else 'FAIL','resource_xml_files_checked':len(xmls),'kotlin_source_files_checked':len(list(java.rglob('*.kt'))),'id_refs':len(krefs),'xml_ids':len(ids),'drawable_refs':len(drefs),'layout_refs':len(lrefs),'errors':errors,'warnings':warnings,'limitations':['No Android SDK available: cannot compile/link resources','No physical Android UI rendering available']}
(root/'docs/QA_RESOURCE_AUDIT.json').write_text(json.dumps(report,indent=2,ensure_ascii=False))
print(json.dumps(report,indent=2,ensure_ascii=False))
if errors:exit(1)
