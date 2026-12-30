// Disposable database only. This creates a unique user and channel on the isolated frontend.
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { basename, dirname, join, resolve } from "node:path";

if (process.env.E2E_DB_NAME !== "isles_review")
  throw new Error("Use a disposable isles_review database");
const CHROME =
  process.env.CHROME_PATH ||
  "C:/Program Files/Google/Chrome/Application/chrome.exe";
const PORT = 19337;
const ORIGIN = "http://127.0.0.1:18236";
const profile = mkdtempSync(join(tmpdir(), "isles-ui-"));
const chrome = spawn(
  CHROME,
  [
    "--headless=new",
    `--remote-debugging-port=${PORT}`,
    `--user-data-dir=${profile}`,
    "--no-first-run",
    "--no-default-browser-check",
    "--disable-gpu",
    "--window-size=1440,1000",
  ],
  { stdio: "ignore" },
);

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function waitDevtools() {
  for (let i = 0; i < 40; i++) {
    try {
      const r = await fetch(`http://127.0.0.1:${PORT}/json/version`);
      if (r.ok) return r.json();
    } catch {
      /* retry */
    }
    await sleep(250);
  }
  throw new Error("Chrome DevTools 未就绪");
}

function cdp(ws) {
  let id = 0;
  const pending = new Map();
  const events = [];
  ws.addEventListener("message", (e) => {
    const msg = JSON.parse(e.data);
    if (msg.id && pending.has(msg.id)) {
      const { resolve, reject } = pending.get(msg.id);
      pending.delete(msg.id);
      msg.error
        ? reject(new Error(JSON.stringify(msg.error)))
        : resolve(msg.result);
    } else if (msg.method) {
      events.push(msg);
    }
  });
  const send = (method, params = {}) =>
    new Promise((resolve, reject) => {
      const msgId = ++id;
      pending.set(msgId, { resolve, reject });
      ws.send(JSON.stringify({ id: msgId, method, params }));
    });
  return { send, events };
}

try {
  await waitDevtools();
  const target = await (
    await fetch(
      `http://127.0.0.1:${PORT}/json/new?${encodeURIComponent(ORIGIN + "/")}`,
      { method: "PUT" },
    )
  ).json();
  const ws = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((res, rej) => {
    ws.addEventListener("open", res);
    ws.addEventListener("error", rej);
  });
  const { send } = cdp(ws);
  await send("Page.enable");
  await send("Runtime.enable");
  await send("Network.enable");

  const evaluate = async (expression, awaitPromise = false) => {
    const result = await send("Runtime.evaluate", {
      expression,
      returnByValue: true,
      awaitPromise,
    });
    if (result.exceptionDetails) {
      throw new Error(
        result.exceptionDetails.exception?.description ?? "evaluate failed",
      );
    }
    return result.result?.value;
  };

  async function waitFor(code, seconds = 30) {
    for (let i = 0; i < seconds * 5; i++) {
      try {
        if (await evaluate(code)) return;
      } catch {}
      await sleep(200);
    }
    console.log(
      await evaluate(
        'location.pathname+" "+document.body.innerText.slice(-240)',
      ),
    );
    throw Error("timeout " + code);
  }
  await waitFor(
    'location.pathname==="/hot" && document.body.innerText.length>30',
    55,
  );
  console.log("guest -> hot");
  const setup = await evaluate(
    `(async()=>{
    let token=''
    async function call(path,body) {
      const res=await fetch('/api/v1'+path,{method:body?'POST':'GET',headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},body:body&&JSON.stringify(body)})
      if(!res.ok)throw Error(path+' '+res.status)
      return res.json()
    }
    let u={username:'ui'+Date.now(),password:'UITestPass'+Date.now()}
    await call('/auth/register',{...u,nickname:'测试者'})
    token=(await call('/auth/login',u)).accessToken
    const c=await call('/channels',{name:'Demo'+Date.now(),type:'PUBLIC',avatarUrl:'/uploads/default-avatar.png'})
    const b=await call('/channels/'+c.id+'/boards')
    const tooMany=await fetch('/api/v1/channels/'+c.id+'/posts',{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},body:JSON.stringify({boardId:b.items[0].id,title:'Overflow',content:'Should reject'+'<img src="/uploads/default-avatar.png">'.repeat(10),contentFormat:'HTML'})})
    if(tooMany.status!==400)throw Error('expected validation error on 10 images, got '+tooMany.status)
    const p=await call('/channels/'+c.id+'/posts',{boardId:b.items[0].id,title:'Test',content:'Testing media',contentFormat:'PLAIN',coverUrl:'/uploads/default-avatar.png'})
    return {c:c.id,p:p.id}
  })()`,
    true,
  );
  const go = async (path) => {
    await send("Page.navigate", { url: ORIGIN + path });
    await sleep(1000);
  };
  await go("/");
  await waitFor('location.pathname==="/feed"');
  console.log("member -> feed");
  await go("/channels/" + setup.c);
  await waitFor('document.querySelector(".post-card__cover img")');
  let ratio = await evaluate(
    'document.querySelector(".post-card__cover").offsetWidth/document.querySelector(".post-card").offsetWidth',
  );
  console.log("cover ratio", ratio);
  assert(ratio > 0.2 && ratio < 0.26);
  await evaluate(
    '[...document.querySelectorAll(".post-composer button")].find(b=>b.textContent.trim()==="发长文").click()',
  );
  await waitFor('document.querySelector(".rich-editor__content")');
  const pick = async (sel, n) =>
    evaluate(
      `(async()=>{
    const box=document.querySelector(${JSON.stringify(sel)})
    if(${n}>1 && !box.multiple)throw Error('no multiple')
    const files=new DataTransfer(), canvas=document.createElement('canvas')
    canvas.width=480;canvas.height=300
    for(let i=0;i<${n};i++){
      const ctx=canvas.getContext('2d');ctx.fillStyle='hsl('+i*30+' 70% 45%)';ctx.fillRect(0,0,480,300)
      const blob=await new Promise(r=>canvas.toBlob(r))
      files.items.add(new File([blob],i+'.png',{type:'image/png'}))
    }
    box.files=files.files;box.dispatchEvent(new Event('change',{bubbles:true}))
    await Promise.resolve()
    return true
  })()`,
      true,
    );
  await evaluate(
    `(()=>{let el=document.querySelector('.rich-editor__content');el.focus();el.innerText='Batch test';el.dispatchEvent(new Event('input',{bubbles:true}))})()`,
  );
  const crop = async (selector, aspect, original) => {
    await waitFor("document.querySelector(" + JSON.stringify(selector) + ")");
    await pick(selector, 1);
    await waitFor(
      'document.querySelector(".image-crop-upload__box")?.offsetWidth>0',
    );
    const [ratio, buttons] = await evaluate(
      '(()=>{let box=document.querySelector(".image-crop-upload__box");return [box.offsetWidth/box.offsetHeight,document.querySelectorAll(".image-crop-dialog .el-dialog__footer button").length]})()',
    );
    assert(Math.abs(ratio - aspect) < 0.03);
    assert.equal(buttons, original ? 3 : 2);
    await evaluate(
      'document.querySelector(".image-crop-dialog .el-dialog__footer .el-button--primary").click()',
    );
    await waitFor(
      '!document.querySelector(".image-crop-upload__box")?.offsetWidth',
    );
    await waitFor(
      "document.querySelector(" +
        JSON.stringify(
          selector.split(" input")[0] + " .image-crop-upload__preview img",
        ) +
        ")?.naturalWidth>0",
    );
    console.log("cropped", aspect, original);
  };
  await crop(
    ".post-composer--full .image-crop-upload input[type=file]",
    16 / 9,
    true,
  );
  await pick(".rich-editor input[type=file]", 10);
  await waitFor(
    'document.querySelectorAll(".rich-editor__content img").length===9',
  );
  let mediaOrder = await evaluate(
    '[...document.querySelectorAll(".rich-editor__content img")].map(n=>n.alt).join()',
  );
  console.log("article images", mediaOrder);
  assert.equal(mediaOrder, "0,1,2,3,4,5,6,7,8");
  await evaluate(
    'document.querySelector(".post-composer--full .el-button--primary").click()',
  );
  await waitFor(
    '!document.querySelector(".post-composer--full")?.offsetWidth && document.body.innerText.includes("Batch test")',
  );
  console.log("article published");
  await go("/posts/" + setup.p);
  await waitFor('document.querySelector(".comment-composer textarea")');
  await evaluate(
    `(()=>{let el=document.querySelector('.comment-composer textarea');el.value='Long comment text '.repeat(40);el.dispatchEvent(new Event('input',{bubbles:true}))})()`,
  );
  await send("Network.emulateNetworkConditions", {
    offline: false,
    latency: 350,
    downloadThroughput: 1000000,
    uploadThroughput: 100000,
  });
  await pick(".comment-composer input[type=file]", 3);
  assert(
    await evaluate(
      `(()=>{let b=document.querySelector('.comment-composer .el-button--primary');b.click();document.querySelector('.comment-composer textarea').dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',ctrlKey:true,bubbles:true}));return b.disabled})()`,
    ),
  );
  await waitFor(
    'document.querySelectorAll(".comment-composer__media-item").length===3',
  );
  assert.equal(
    await evaluate('document.querySelectorAll(".comment-item").length'),
    0,
  );
  await evaluate(
    'document.querySelector(".comment-composer .el-button--primary").click()',
  );
  await waitFor(
    'document.querySelectorAll(".comment-item .media-viewer__cell").length===3',
  );
  await send("Network.emulateNetworkConditions", {
    offline: false,
    latency: 0,
    downloadThroughput: -1,
    uploadThroughput: -1,
  });
  const measures = await evaluate(
    `(()=>{const rect=s=>document.querySelector(s).getBoundingClientRect();return {diff:Math.abs(rect('.comment-item__avatar').top-rect('.comment-item__name').top),size:rect('.comment-item .media-viewer__cell').width}})()`,
  );
  console.log("comment race and attachments", measures);
  assert(measures.diff < 12 && measures.size <= 104);
  await evaluate(
    'document.querySelector(".comment-item .media-viewer__cell").click()',
  );
  await waitFor(
    'document.querySelector(".media-lightbox img") || document.querySelector("[role=dialog] img")',
    5,
  );
  console.log("PASS preview");
  await go("/manage/" + setup.c + "/profile");
  await crop(".channel-profile-form__cover input[type=file]", 4, false);
  await go("/my-channels");
  await waitFor(
    'document.querySelector(".my-channels-page__actions .el-button--primary")',
  );
  await evaluate(
    'document.querySelector(".my-channels-page__actions .el-button--primary").click()',
  );
  await crop(".create-channel__avatar input[type=file]", 1, false);
  console.log("PASS crop modes and uploads");
  ws.close();
} finally {
  chrome.kill();
  await sleep(500);
  if (
    dirname(resolve(profile)) === resolve(tmpdir()) &&
    /^isles-ui-[a-zA-Z0-9]{6}$/.test(basename(profile))
  ) {
    try {
      rmSync(profile, { recursive: true, force: true });
    } catch {
      /* Chrome may still be closing. */
    }
  }
}
