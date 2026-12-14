// Run only against an isolated, seeded test database. Never use operational data.
// NODE_PATH must contain playwright. Supply BROWSER_ADMIN_PASSWORD via environment.
const {chromium, firefox, webkit} = require('playwright');
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const base = process.env.BROWSER_TEST_URL || 'http://127.0.0.1:18091';
if (!process.env.BROWSER_ADMIN_PASSWORD) throw Error('BROWSER_ADMIN_PASSWORD required');
const out = process.env.BROWSER_RESULT_DIR || '.runtime/browser-results';
fs.mkdirSync(out, {recursive:true});
const run = {started_at:new Date().toISOString(),base_url:base,synthetic_data:true,results:[]};
const save = () => fs.writeFileSync(path.join(out,'results.json'),JSON.stringify(run,null,2));
const stamp = Date.now();
(async()=>{
 for (const [name, engine, options] of [['chrome',chromium,{channel:'chrome'}],['firefox-playwright',firefox,{}],['webkit-playwright',webkit,{}]]) {
  const browser = await engine.launch({headless:true,...options});
  for(const [mode,viewport] of [['desktop',{width:1440,height:900}],['narrow',{width:390,height:844}]]) {
   const context = await browser.newContext({viewport});
   const page = await context.newPage();
   page.setDefaultTimeout(12000);
   const errors=[]; page.on('pageerror',e=>errors.push(e.message));
   const item={browser:name,version:browser.version(),mode,viewport,checks:[],javascript_errors:errors};
   run.results.push(item);
   async function check(label,fn){
    const s=Date.now();
    try {const detail=await fn();item.checks.push({name:label,passed:true,duration_ms:Date.now()-s,...(detail?{detail}: {})});}
    catch(e){item.checks.push({name:label,passed:false,error:e.message.slice(0,700)});await page.screenshot({path:path.join(out,`${name}-${mode}-failure-${item.checks.length}.png`)}).catch(()=>{});throw e;}
    save();
   }
   async function goto(p){ const r=await page.goto(base+p);assert.equal(r.status(),200); }
   async function submit(form){await Promise.all([page.waitForNavigation(),page.locator(form+' button').last().click()]);}
   async function login(email,password){await goto('/login');await page.locator('form[action="/login"] [name=email]').fill(email);await page.locator('form[action="/login"] [name=password]').fill(password);await submit('form[action="/login"]');assert(!page.url().includes('/login'));}
   async function logout(){await page.locator('form[action="/logout"]').evaluate(f=>f.requestSubmit());await page.waitForURL(u=>!u.pathname.startsWith('/admin'));await goto('/login');}
   try {
    await check('Homepage renders and fits viewport',async()=>{await goto('/');assert(await page.locator('h1').count());assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));await page.screenshot({path:path.join(out,`${name}-${mode}-home.png`),fullPage:true});});
    await check('Catalogue search and empty results',async()=>{await goto('/products?q=CF-001');assert(await page.locator('.product-card').count()>0);await goto('/products?q=NO-SUCH-FIXTURE-XYZ');assert.equal(await page.locator('.product-card').count(),0);});
    await check('Oversized page rejected without HTTP 500',async()=>{const r=await page.goto(base+'/products?page=2147483647');assert.equal(r.status(),400);});
    await check('Product image loads and zoom opens',async()=>{await goto('/products/1');await page.locator('#product-main-image').waitFor();assert(await page.locator('#product-main-image').evaluate(i=>i.complete&&i.naturalWidth>0));await page.locator('button[data-image-zoom]').click();assert(await page.locator('dialog.product-lightbox').evaluate(d=>d.open));await page.locator('button[aria-label="Đóng ảnh phóng to"]').click();});
    const email=`browser-${stamp}-${name}-${mode}@example.test`,password='Browser-Fixture!2026';
    await check('Register synthetic customer',async()=>{await goto('/register');for(const [field,value] of Object.entries({fullName:'Khách kiểm thử trình duyệt',email,password,confirmPassword:password}))await page.locator(`form[action="/register"] [name=${field}]`).fill(value);await submit('form[action="/register"]');assert(page.url().includes('/login'));});
    await check('Customer login',async()=>login(email,password));
    await check('Add, update, remove and re-add cart item',async()=>{await goto('/products/1');await page.locator('#product-quantity').fill('2');await submit('form.buy-form');await goto('/cart');assert.equal(await page.locator('.cart-item').count(),1);await page.locator('form[action="/cart/update"] [name=quantity]').fill('3');await submit('form[action="/cart/update"]');assert.equal(await page.locator('form[action="/cart/update"] [name=quantity]').inputValue(),'3');await submit('form[action="/cart/remove"]');assert.equal(await page.locator('.cart-item').count(),0);await goto('/products/1');await submit('form.buy-form');});
    let orderUrl;
    await check('COD checkout and order detail',async()=>{await goto('/checkout');for(const [field,value] of Object.entries({recipientName:'Khách kiểm thử trình duyệt',phone:'0900000000',address:'Địa chỉ kiểm thử, không giao hàng'}))await page.locator(`form[action="/checkout"] [name=${field}]`).fill(value);await page.locator('[name=paymentMethod][value=COD]').check();await submit('form[action="/checkout"]');assert(/\/orders\/\d+/.test(page.url()));orderUrl=new URL(page.url()).pathname;assert((await page.locator('body').innerText()).includes('95.000'));await page.screenshot({path:path.join(out,`${name}-${mode}-order.png`),fullPage:true});return {order_path:orderUrl};});
    await check('Order appears in customer history',async()=>{await goto('/orders');assert(await page.locator(`a[href="${orderUrl}"]`).count()>0);});
    await check('Customer denied admin access',async()=>{const r=await page.goto(base+'/admin/revenue');assert.equal(r.status(),403);});
    await check('Admin login redirects to analytics',async()=>{await goto('/account');await logout();await login('browser-admin@example.test',process.env.BROWSER_ADMIN_PASSWORD);assert(new URL(page.url()).pathname==='/admin/revenue');assert.equal(await page.locator('.shop-header').count(),0);assert(await page.locator('.admin-sidebar').count());});
    await check('Admin navigation and role separation',async()=>{for(const p of ['/admin/products','/admin/categories','/admin/inventory','/admin/orders','/admin/users','/admin/support'])await goto(p);await goto('/products');assert(new URL(page.url()).pathname==='/admin/revenue');await page.screenshot({path:path.join(out,`${name}-${mode}-admin.png`),fullPage:true});});
    if(mode==='narrow')await check('Admin mobile menu keyboard handling',async()=>{const toggle=page.locator('.admin-menu-toggle');await toggle.click();assert.equal(await toggle.getAttribute('aria-expanded'),'true');await page.keyboard.press('Escape');assert.equal(await toggle.getAttribute('aria-expanded'),'false');assert(await toggle.evaluate(e=>e===document.activeElement));assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));});
    await check('No uncaught JavaScript exceptions',async()=>assert.deepEqual(errors,[]));
   }catch(e){item.aborted=true;}
   await context.close();save();
  }
  await browser.close();
 }
 run.finished_at=new Date().toISOString();save();
 console.log(JSON.stringify(run.results.map(r=>({browser:r.browser,mode:r.mode,passed:r.checks.filter(c=>c.passed).length,failed:r.checks.filter(c=>!c.passed).map(c=>({name:c.name,error:c.error}))})),null,2));
 process.exitCode=run.results.some(r=>r.aborted||r.checks.some(c=>!c.passed))?1:0;
})().catch(e=>{console.error(e.message);save();process.exitCode=1;});
