const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

// Run the actual WebView script against a changing set of public links.
const script = fs.readFileSync("source/android/app/src/main/assets/moaitok/remote.js", "utf8");
// Match the asset limit in MoaiTokActivity.onCreate.
assert(Buffer.byteLength(script, "utf8") <= 32 * 1024, "remote.js supera el límite de lectura de MoaiTok");
function page(pathname, restore = "") {
    const origin = "https://www.tiktok.com";
    const nodes = new Map();
    const links = [];
    const createElement = () => ({
        style: {}, dataset: {}, children: [],
        append(...items) { this.children.push(...items); },
        appendChild(item) { nodes.set(item.id, item); },
        replaceChildren() { this.children = []; },
        contains() { return false; }
    });
    let scheduled;
    let cinema = false;
    const video = {
        parentElement: {classList: {add() { this.active = true; }, remove() { this.active = false; }}},
        classList: { add() { cinema = true; }, remove() { cinema = false; } },
        paused: false,
        getBoundingClientRect: () => ({width:500,height:400,left:0,right:500,top:0,bottom:400}),
        pause() { this.paused = true; },
        play() { this.paused = false; return Promise.resolve(); }
    };
    const document = {
        createElement, addEventListener() {}, head:createElement(), body:createElement(),
        getElementById: id => nodes.get(id),
        querySelectorAll(selector) {
            if (selector.startsWith("a[")) return links;
            if (selector === ".moai-parent" && video.parentElement.classList.active) return [video.parentElement];
            if (selector === "video" || (selector === "video.moai-cinema" && cinema)) return [video];
            return [];
        },
        elementFromPoint: () => ({closest: () => ({dataset:{index:"2"}})})
    };
    const context = vm.createContext({
        document, location:{origin,pathname}, window:{scrollBy() {}}, innerWidth:800, innerHeight:450, clearTimeout() {},
        getComputedStyle: () => ({overflowY:"visible"}),
        MutationObserver:class { observe() {} }, setTimeout(fn) { scheduled = fn; }
    });
    function key(direction, tap = [-1,-1]) {
        context.direction = direction;
        context.restore = restore;
        context.tap = tap;
        return vm.runInContext("(() => {" + script + "})()",context);
    }
    function add(id, host = origin) {
        links.push({
            origin:host, pathname:"/@persona/video/" + id, textContent:"Video " + id,
            getBoundingClientRect:video.getBoundingClientRect,
            querySelector:() => null, scrollIntoView() {}
        });
    }
    return {key,add,links,video,flush: () => scheduled?.(), isCinema: () => cinema, grid: () => nodes.get("moai-grid")};
}

const grid = page("/search/video");
grid.key(9);
assert.equal(grid.key(0),"empty");
for (let id = 0; id < 13; id++) grid.add(id);
grid.add(1);
grid.add(99,"https://example.org");
grid.add("invalid");
assert.equal(grid.key(-2),"toolbar");
grid.key(2);
grid.key(1);
const tiles = grid.grid().children[1];
const original = tiles.children[1];
grid.key(-2);
assert.equal(tiles.children[1],original);
assert.equal(tiles.children[4].dataset.active,"true");
assert.equal(tiles.children.filter(tile => tile.dataset.active === "true").length,1);
grid.key(2);
grid.key(1);
const selection = grid.key(0);
assert.equal(selection.index,9);
assert.equal(selection.links.length,13);
assert.equal(selection.links[9],"https://www.tiktok.com/@persona/video/9");
grid.links.reverse();
assert.equal(grid.key(0).index,9);
grid.key(-1);
grid.key(-2);
assert.equal(grid.key(0).index,4);
assert.equal(grid.key(0,[0.6,0.2]).index,2);
assert.equal(grid.key(3),"feed");

const restored = page("/search/video","/@persona/video/9");
for (let id = 0; id < 12; id++) restored.add(id);
restored.key(9);
assert.equal(restored.key(0).index,9);
const feed = page("/foryou");
feed.key(9);
feed.flush();
assert(feed.isCinema());
assert(feed.video.parentElement.classList.active);
feed.key(1);
assert(!feed.video.parentElement.classList.active);
feed.flush();
feed.key(0);
assert(feed.video.paused);
feed.key(0);
assert(!feed.video.paused);
feed.video.duration = 25;
feed.video.currentTime = 8;
feed.video.seekable = { length: 1, start: () => 0, end: () => 25 };
assert.equal(feed.key(-2), "rewind");
assert.equal(feed.video.currentTime, 0);
assert.equal(feed.key(2), "forward");
assert.equal(feed.video.currentTime, 10);
feed.video.currentTime = 23;
assert.equal(feed.key(2), "forward");
assert.equal(feed.video.currentTime, 25);
feed.video.duration = Infinity;
assert.equal(feed.key(2), "not-seekable");
assert.equal(feed.key(3), "toolbar");
assert.equal(page("/login").key(9),"guest");
console.log("MoaiTok OK");
