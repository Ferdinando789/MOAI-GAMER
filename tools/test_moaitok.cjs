// Run with node tools/test_moaitok.cjs from the repository root.
const assert = require('node:assert/strict');
const vm = require('node:vm');
const source = require('node:fs').readFileSync('source/android/app/src/main/assets/moaitok/control.js','utf8');

function page(pathname, extras = {}) {
  const listeners = {};
  const storage = new Map();
  const links = [];
  const video = {
    currentTime: 18, duration: 40, paused: true,
    seekable: {length:1, start:()=>2, end:()=>40}
  };
  function element() {
    return {
      children: [], style: {}, classList:{toggle(_,on){this.active = on;}},
      append(...nodes) { this.children.push(...nodes); },
      replaceChildren() { this.children = []; },
      get firstChild() { return this.children[0]; }
    };
  }
  const location = {origin:'https://www.tiktok.com', pathname, search:'?q=ponzio',
    assign(path) { this.selected = path; }};
  const body = element();
  const context = {
    document: {body, documentElement:{scrollHeight:1000}, readyState:'complete', createElement:element, addEventListener(){},
      querySelectorAll(selector){return selector.startsWith('a[') ? links : [];},
      getElementById(){return null;}},
    sessionStorage: {setItem:(k,v)=>storage.set(k,v),getItem:k=>storage.get(k)},
    location, URLSearchParams, addEventListener(key,fn){listeners[key] = fn;},
    setInterval(fn){context.poll = fn;}, clearInterval(){}, setTimeout(){},clearTimeout(){},scrollTo(){},
    falconTv:{player:()=>video, popup:()=>null},
    ...extras
  };
  context.window = context.top = context;
  vm.runInNewContext(source,context);
  function press(key) {
    let consumed = false;
    listeners.keydown({key,preventDefault(){ consumed = true; },stopImmediatePropagation(){}});
    return consumed;
  }
  return {context,video,press,links,body,location};
}
const messages = [];
let checkSlider;
const tv = page('/foryou', {
  falconApp: {postMessage: value => messages.push(value)},
  innerWidth: 1920, innerHeight: 1080,
  MutationObserver: class { observe() {} },
  setTimeout(callback) { checkSlider = callback; return 1; }
});
let left = 200;
const slider = {
  getBoundingClientRect: () => ({left, top: 500, width: 80, height: 80}),
  contains: element => element === slider
};
tv.context.document.querySelector = () => slider;
tv.context.document.elementFromPoint = () => slider;
checkSlider();
left += 40;
checkSlider();
tv.context.document.querySelector = () => null;
checkSlider();
assert.deepEqual(messages, ['slider:1250,5000', 'sliderGone']);
assert(tv.press('ArrowLeft'));
assert.equal(messages.at(-1), 'toolbar');

const feed = page('/foryou');
assert(feed.press('ArrowRight'));
assert.equal(feed.video.currentTime,28);
assert(feed.press('ArrowLeft'));
assert.equal(feed.video.currentTime,18);
assert(feed.video.paused);
feed.video.currentTime = 5;
feed.press('ArrowLeft');
assert.equal(feed.video.currentTime,2);
feed.video.currentTime = 37;
feed.press('ArrowRight');
assert.equal(feed.video.currentTime,40);
feed.video.duration = Infinity;
feed.press('ArrowLeft');
assert.equal(feed.video.currentTime,40);
feed.context.falconTv.player = () => null;
assert(!feed.press('ArrowRight'));
assert(!feed.press('ArrowDown'));

const grid = page('/search/video');
const section = grid.body.firstChild;
grid.context.falconTv.popup = () => ({});
grid.context.poll();
assert(section.hidden);
assert(!grid.press('ArrowDown'));
grid.context.falconTv.popup = () => null;
for (let n = 0; n < 10; ++n) {
  grid.links.push({origin:grid.location.origin,pathname:'/@persona/video/'+n,querySelector:()=>null});
}
grid.links.push({...grid.links[0],origin:'https://example.org',pathname:'/@persona/video/11'});
grid.context.poll();
assert(!section.hidden);
grid.press('ArrowDown');
grid.press('ArrowDown');
grid.press('ArrowRight');
grid.press('ArrowRight');
grid.press('Enter');
assert.equal(grid.location.selected,'/@persona/video/9');
console.log('Controles y grilla OK');
