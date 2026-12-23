"""Browser screenshot tests with inlined assets; no network needed (about:blank + set_content)."""
from pathlib import Path
from base64 import b64encode
from playwright.sync_api import sync_playwright
from html import escape
import json
root=Path(__file__).resolve().parents[1]
d=root/'app/src/main/assets/atik_demo'
html=(d/'index.html').read_text()
css=(d/'styles.css').read_text()
js=(d/'app.js').read_text()
imgs={}
for f in (d/'assets').glob('*'):
 typ='image/webp' if f.suffix=='.webp' else 'image/png'
 imgs[f.name]=f'data:{typ};base64,{b64encode(f.read_bytes()).decode()}'
css=css.replace("url('assets/header_illustration.webp')",f"url('{imgs['header_illustration.webp']}')")
js=js.replace("const A='assets/';",f'const IMG={json.dumps(imgs)};')
js=js.replace('${A+e.image}','${IMG[e.image]}')
js=js.replace("${A+(white?'logo_white.webp':'logo_primary.webp')}","${IMG[white?'logo_white.webp':'logo_primary.webp']}")
js=js.replace('${A}hero_senja.webp',"${IMG['hero_senja.webp']}")
js=js.replace('${A}poster_senja.webp',"${IMG['poster_senja.webp']}")
html=html.replace('<link rel="stylesheet" href="styles.css">',f'<style>{css}</style>')
html=html.replace('<script src="app.js"></script>',f'<script>{js}</script>')
errs=[];views={}
with sync_playwright() as pw:
 b=pw.chromium.launch(headless=True,executable_path='/usr/bin/chromium',args=['--no-sandbox','--disable-dev-shm-usage'],timeout=15000)
 page=b.new_page(viewport={'width':1260,'height':940},device_scale_factor=1)
 page.on('pageerror',lambda err:errs.append(str(err)))
 page.set_content(html,wait_until='load',timeout=25000)
 page.wait_for_timeout(600)
 assert page.locator('#app h1').count()>0,'No home page heading'
 out=root/'docs'
 for name,route in [('home','home'),('explore','explore'),('dashboard','dashboard'),('account','account'),('detail','detail'),('methods','methods')]:
  page.locator(f'#sidebarLinks button[data-go="{route}"]').click()
  page.wait_for_timeout(60)
  assert page.locator('#app .page-scroll').count()==1,name
  src=str(out/f'QA_VISUAL_{name}.png')
  page.screenshot(path=src,animations='disabled')
  views[name]={'screenshot':Path(src).name,'rendered_dom_chars':len(page.locator('#app').inner_html())}
 # Modal click interaction
 page.locator('#sidebarLinks button[data-action="ticket"]').click()
 assert page.locator('.bottom-sheet').count()==1,'Ticket sheet missing'
 page.locator('[data-action="incQty"]').click()
 assert page.locator('.bottom-sheet').count()==1
 page.locator('#sidebarLinks button[data-action="filter"]').click()
 assert page.locator('.bottom-sheet').count()==1
 page.locator('#sidebarLinks button[data-action="cancel"]').click()
 assert page.locator('.modal-center').count()==1
 # Test all 24 screens at typical mobile width and a narrow 320px device.
 routes=['login','register','verify','account','home','explore','detail','buyer','confirm','methods','instructions','success','tickets','eticket','dashboard','eoverify','myevents','editor','participants','checkin','report','staff','plans','campaign']
 mobile_results={}
 for w,h in [(390,844),(320,680)]:
  page.set_viewport_size({'width':w,'height':h})
  page.wait_for_timeout(80)
  assert page.locator('.preview-sidebar').is_hidden()
  for key in routes:
   # Hidden desktop navigation is still an internal QA harness for route selection.
   page.evaluate('(route) => document.querySelector(`#sidebarLinks button[data-go="${route}"]`).click()', key)
   dims=page.locator('#app').evaluate('(el) => ({viewport:el.clientWidth, scrollWidth:el.scrollWidth, heading:!!el.querySelector("h1,h2")})')
   if dims['scrollWidth']>dims['viewport']+2:
    errs.append(f'Horizontal overflow: {key} at {w}px: {dims}')
   if not dims['heading']:errs.append(f'No heading: {key} at {w}px')
   mobile_results[f'{w}:{key}']=dims
  if w==390:
   page.evaluate('() => document.querySelector(`#sidebarLinks button[data-go="home"]`).click()')
   page.screenshot(path=str(out/'QA_VISUAL_MOBILE.png'),animations='disabled')
 b.close()
report={'status':'PASS' if not errs else 'FAIL','desktop_screenshots':views,'mobile_screenshot':'QA_VISUAL_MOBILE.png','mobile_routes_checked':len(mobile_results),'browser_errors':errs,'conditions':'Chromium set_content with inlined asset data; visual QA is representative desktop Chromium, not Android UI'}
(root/'docs/QA_BROWSER_REPORT.json').write_text(json.dumps(report,indent=2,ensure_ascii=False))
print(json.dumps(report,indent=2,ensure_ascii=False))
if errs: raise SystemExit(1)
