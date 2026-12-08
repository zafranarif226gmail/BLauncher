/* Browser regression tests: actual site interactions, mobile layouts, accessibility and failure state.
   npm install && npm test. For an existing tool install use BROWSER_MODULES=/path/to/node_modules. */
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const http = require('node:http');
const { createRequire } = require('node:module');
const modules = process.env.BROWSER_MODULES ? createRequire(path.join(process.env.BROWSER_MODULES, '..', 'package.json')) : require;
const { chromium: playwright } = modules('playwright-core');
const chromiumModule = modules('@sparticuz/chromium');
const chromium = chromiumModule.default || chromiumModule;
const AxeBuilder = modules('@axe-core/playwright').default;
const root = path.resolve(__dirname, '..');
const release = JSON.parse(fs.readFileSync(path.join(root,'release.json')));
const mime = {'.html':'text/html','.css':'text/css','.js':'text/javascript','.json':'application/json','.svg':'image/svg+xml','.txt':'text/plain'};
(async () => {
  const server = http.createServer((req,res) => {
    const relative = decodeURIComponent(new URL(req.url,'http://localhost').pathname);
    const file = path.resolve(root, '.'+(relative==='/'?'/index.html':relative));
    if(!file.startsWith(root+path.sep)) {res.writeHead(403).end();return;}
    try { const data=fs.readFileSync(file);res.writeHead(200,{'Content-Type':mime[path.extname(file)]||'application/octet-stream'}).end(data); }
    catch {res.writeHead(404).end('Not found');}
  });
  await new Promise(resolve=>server.listen(0,'0.0.0.0',resolve));
  const browser = await playwright.launch({args:chromium.args.filter(a=>!a.includes("disable-web-security")&&!a.includes("allow-running-insecure-content")),executablePath:await chromium.executablePath(),headless:true});
  let checks=0;
  try {
    const context=await browser.newContext();
    const page=await context.newPage();
    const errors=[];page.on('pageerror',e=>errors.push(e.message));
    const missing=[];page.on('response',r=>{if(r.status()>=400)missing.push(r.url());});
    const base=process.env.SITE_URL||`http://127.0.0.1:${server.address().port}`;
    await page.goto(base,{waitUntil:'networkidle'});
    assert.match(await page.title(),/BLauncher/);checks++;
    assert.equal(await page.locator('.download-warning').count(),0);checks++;
    assert.doesNotMatch(await page.locator('body').textContent(),/Before you install|The filename “1.0” does not change app version/);checks++;
    await page.locator('.site-loader.active').waitFor({state:'detached',timeout:6000});
    assert.equal(await page.locator('.site-loader.active').count(),0);checks++;
    const motion=page.locator('.motion-toggle');
    assert.equal(await motion.isVisible(),true);checks++;
    await motion.click();
    assert.equal(await motion.getAttribute('aria-pressed'),'true');checks++;
    assert.equal(await page.locator('.world').evaluate(el=>getComputedStyle(el).animationName),'none');checks++;
    await motion.click();
    assert.equal(await motion.getAttribute('aria-pressed'),'false');checks++;
    assert.equal(await page.locator('.feature-card').first().evaluate(el=>getComputedStyle(el).opacity),'1');checks++;

    assert.equal(await page.locator('#apk-download').getAttribute('href'),release.apkUrl);checks++;
    assert.equal(await page.locator('#apk-download').getAttribute('aria-disabled'),null);checks++;
    assert.equal(await page.locator('#checksum').textContent(),release.sha256);checks++;
    assert.equal(await page.locator('#build-link').getAttribute('href'),release.buildUrl);checks++;
    assert.equal(await page.locator('#apk-download').getAttribute('download'),release.filename);checks++;
    assert.equal(await page.locator('[data-full-version]').textContent(),release.version);checks++;
    assert.match(await page.locator('#features').textContent(),/Offline mode turns on automatically/);checks++;
    assert.match(await page.locator('#features').textContent(),/Settings → Other/);checks++;
    assert.match(await page.locator('#features').textContent(),/successful buffer submissions over actual elapsed time/);checks++;
    assert.match(await page.locator('details').filter({hasText:'Is BLauncher entirely Rust now?'}).textContent(),/not a completed Rust rewrite or a proven FPS boost/);checks++;
    assert.match(await page.locator('details').filter({hasText:'Does a higher FPS limit'}).textContent(),/not the target or physical screen scanout/);checks++;
    assert.equal(await page.locator('.creator-link').count(),2);checks++;
    for (const area of ['.creator-credit-top','footer .creator-credit']) {
      const credit=page.locator(area);
      assert.equal(await credit.textContent(),'Made by Arif the gamer and other developer');checks++;
      assert.equal(await credit.locator('a').getAttribute('href'),'https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G');checks++;
      assert.equal(await credit.locator('a').evaluate(el=>getComputedStyle(el).color),'rgb(255, 130, 130)');checks++;
    }
    assert.doesNotMatch(await page.locator('body').textContent(),/Google (?:login|sign-in)|2\.10\.6|2\.11\.0/);checks++;
    assert.equal(await page.locator('#trailer-link, .trailer-panel, a[href="#trailer"]').count(),0);checks++;
    assert.doesNotMatch(await page.locator('body').textContent(),/THE BLAUNCHER FEATURE TRAILER|PRESS PLAY|THINK BIG|Watch \/ download trailer|Read the narration script/);checks++;
    assert.equal(await page.locator('.qr-card, #share, img[src*="website-qr"], a[href*="website-qr"]').count(),0);checks++;
    assert.doesNotMatch(await page.locator('body').textContent(),/Watch.*trailer|Save the website QR|One scan away|Scan to open/i);checks++;
    for(const link of await page.getByRole('link',{name:/View source/}).all()) {
      assert.equal(await link.getAttribute('href'),'https://github.com/zafranarif226gmail/BLauncher');checks++;
    }
    await page.getByRole('link',{name:'Features',exact:true}).click();
    assert.equal(new URL(page.url()).hash,'#features');checks++;
    await page.getByRole('link',{name:'How to install',exact:true}).click();
    assert.equal(new URL(page.url()).hash,'#install');checks++;
    await page.getByRole('link',{name:'FAQ',exact:true}).click();
    assert.equal(new URL(page.url()).hash,'#faq');checks++;
    const questions=page.locator('details');assert.equal(await questions.count(),8);checks++;
    for(const item of await questions.all()) { await item.locator('summary').click();assert.equal(await item.getAttribute('open'),'');checks++; }
    await context.grantPermissions(['clipboard-read','clipboard-write']);
    await page.locator('#copy-checksum').click();
    assert.equal(await page.evaluate(()=>navigator.clipboard.readText()),release.sha256);checks++;
    const apkRequest=[];
    await page.route(release.apkUrl,route=>{apkRequest.push(route.request().url());return route.fulfill({status:200,headers:{'Content-Type':'application/vnd.android.package-archive','Content-Disposition':'attachment; filename=test-routing-only.apk'},body:'Routing test only; not an APK'});});
    // Route the download as navigation in the test; browsers can bypass page routing for
    // native download-attribute requests. The production anchor retains its download hint.
    await page.locator('#apk-download').evaluate(el=>el.removeAttribute('download'));
    await page.locator('#apk-download').click();await page.waitForTimeout(1000);
    assert.equal(apkRequest[0],release.apkUrl);checks++;
    assert.match(await page.locator('#download-status').textContent(),/Download requested/);checks++;
    const screenshots=process.env.SCREENSHOT_DIR;
    for(const width of [360,390,768,1440]) {
      await page.setViewportSize({width,height:1000});await page.goto(base,{waitUntil:'networkidle'});
      assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),`Horizontal overflow at ${width}`);checks++;
      const findings=await new AxeBuilder({page}).withTags(['wcag2a','wcag2aa','wcag21aa']).analyze();
      const failures=findings.violations.filter(v=>['critical','serious'].includes(v.impact));
      if(failures.length) console.log(JSON.stringify(failures.map(v=>({id:v.id,impact:v.impact,nodes:v.nodes.map(n=>({target:n.target,summary:n.failureSummary}))})),null,2));
      assert.equal(failures.length,0,`Serious/critical accessibility failures at ${width}`);checks++;
      if(screenshots && [390,1440].includes(width)) {
        fs.mkdirSync(screenshots,{recursive:true});await page.screenshot({path:path.join(screenshots,`website-${width}.png`),fullPage:true,animations:'disabled'});
      }
    }
    assert.deepEqual(errors,[]);checks++;
    assert.deepEqual(missing,[]);checks++;
    await page.emulateMedia({reducedMotion:'reduce'});
    assert.equal(await page.locator('.world').evaluate(el=>getComputedStyle(el).animationName),'none');checks++;
    assert.equal(await page.locator('.site-loader.active').count(),0);checks++;
    const noJS=await browser.newContext({javaScriptEnabled:false});
    const staticPage=await noJS.newPage();await staticPage.goto(base);
    assert.equal(await staticPage.locator('.site-loader').isVisible(),false);checks++;
    assert.equal(await staticPage.locator('.feature-card').first().isVisible(),true);checks++;
    await noJS.close();
    const badContext=await browser.newContext();const badPage=await badContext.newPage();
    await badPage.route('**/release.js',r=>r.fulfill({contentType:'text/javascript',body:'window.BLAUNCHER_RELEASE = {apkUrl:"javascript:alert(1)"};'}));
    await badPage.goto(base,{waitUntil:'networkidle'});
    assert.equal(await badPage.locator('#apk-download').getAttribute('aria-disabled'),'true');checks++;
    assert.match(await badPage.locator('#download-status').textContent(),/disabled/);checks++;
    assert.equal(await badPage.locator('#copy-checksum').isDisabled(),true);checks++;
    await badContext.close();
    console.log(`PASS: ${checks} browser checks, including 4 responsive sizes, source/download routing, clipboard, FAQ, reduced motion, accessibility and invalid-metadata handling.`);
    if(process.env.REPORT_PATH)fs.writeFileSync(process.env.REPORT_PATH,JSON.stringify({result:'passed',checks,base,version:release.version,apkSha256:release.sha256,notes:['APK binary transfer is tested separately; browser test intercepts the download request.','Axe check covers serious/critical WCAG A/AA findings, not a complete manual accessibility audit.']},null,2)+'\n');
  } finally {await browser.close();await new Promise(resolve=>server.close(resolve));}
})().catch(e=>{console.error(e);process.exit(1);});
