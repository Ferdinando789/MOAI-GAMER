// Adapted from OpenTikTok v1.0.0 (tv.js), MIT. See LICENSE in this directory.
return (() => {
    const visible = element => {
        const rect = element.getBoundingClientRect();
        return rect.width > 4 && rect.height > 4 && rect.right > 0 && rect.left < innerWidth
            && rect.bottom > 0 && rect.top < innerHeight;
    };
    // Android sends 9 on page load, 3 on Back, ±1 vertically, ±2 horizontally and 0 on OK.
    const search = location.pathname.startsWith('/search');
    const detail = location.pathname.includes('/video/');
    if (direction === 3) {
        if (detail) return 'toolbar';
        return search ? 'feed' : 'toolbar';
    }
    if (!search && direction === -2) return 'toolbar';

    if (/^\/(login|signup)(\/|$)/.test(location.pathname)) return "guest";

    // The interests sheet can mount after playback starts, without role=dialog.
    // Suppress only this optional prompt, never submit preferences or dismiss login.
    if (!document.getElementById('moai-remote-style')) {
        const style = document.createElement('style');
        style.id = 'moai-remote-style';
        style.textContent = [
            '#moai-grid *{box-sizing:border-box}',
            '[data-moai-interests]{display:none!important}'
        ].join('');
        document.head.appendChild(style);
        const interests = /(?:qué te interesa|qué te gusta|elige tus intereses|what are you interested in|choose your interests|select your interests)/i;
        const refresh = () => {
            for (const item of document.querySelectorAll('h1,h2,h3,[role="heading"],button')) {
                if (!interests.test(item.textContent) && !/[(]0\s*\/\s*3[)]/.test(item.textContent)) continue;
                for (let box = item.parentElement; box && box !== document.body; box = box.parentElement) {
                    if (box.querySelector('video,iframe')) break;
                    if (!/(animales|animals)/i.test(box.textContent) ||
                        !/(deportes|sports)/i.test(box.textContent)) continue;
                    const modal = box.closest('[role="dialog"],[aria-modal="true"],dialog') || box;
                    if (modal.querySelector('video,iframe')) break;
                    // Include the dimmed backdrop when it belongs only to this sheet.
                    let layer = modal;
                    while (layer.parentElement && layer.parentElement !== document.body) {
                        const parent = layer.parentElement;
                        if (parent.querySelector('video,iframe,main,nav,a[href*="/video/"]')) break;
                        if (getComputedStyle(parent).position === 'fixed') {
                            layer = parent;
                            break;
                        }
                        layer = parent;
                    }
                    layer.setAttribute('data-moai-interests', '');
                    break;
                }
            }
        };
        refresh();
        let pending = false;
        new MutationObserver(records => {
            if (pending || !records.some(record => record.addedNodes.length)) return;
            pending = true;
            setTimeout(() => {
                pending = false;
                refresh();
            }, 300);
        }).observe(document.body, {childList:true, subtree:true});
    }
    if (!search && direction === 9) return;
    if (!search && !detail && !["/", "/foryou", "/foryou/"].includes(location.pathname)) return "toolbar";
    if (search) {
        // Keep an independent TV selection even when TikTok replaces its tiles.
        if (!window.moaiGrid) {
            const panel = document.createElement('div');
            panel.id = 'moai-grid';
            panel.style.cssText = 'position:fixed;inset:0;z-index:2147483647;background:#09192b;color:white;padding:2vh 3vw;font:3.4vh sans-serif;display:grid;grid-template-rows:7vh 1fr;gap:1vh;box-sizing:border-box';
            const heading = document.createElement('div');
            const tiles = document.createElement('div');
            tiles.style.cssText = 'display:grid;grid-template-columns:repeat(4,1fr);grid-template-rows:repeat(2,1fr);gap:2vh;min-height:0';
            panel.append(heading, tiles);
            document.body.appendChild(panel);
            const entries = new Map();
            let index = 0;
            let target = restore;
            let last = '';
            let waiting = true;
            let loadedCount = 0;
            const paint = () => {
                const list = [...entries.values()];
                heading.textContent = list.length
                    ? 'Videos   ·   ' + (index + 1) + ' de ' + list.length
                    : waiting ? 'Buscando videos…' : 'Sin videos públicos disponibles. Probá otra búsqueda con la lupa.';
                const page = Math.floor(index / 8) * 8;
                const cards = list.slice(page, page + 8);
                const signature = JSON.stringify([index, cards]);
                if (signature === last) return;
                last = signature;
                tiles.replaceChildren();
                cards.forEach((item, offset) => {
                    const active = page + offset === index;
                    const tile = document.createElement('div');
                    tile.style.cssText = 'position:relative;overflow:hidden;border-radius:2vh;min-width:0;background:#162c43;border:1vh solid ' + (active ? '#66e5f3' : 'transparent');
                    if (item.image) {
                        const image = document.createElement('img');
                        image.src = item.image;
                        image.style.cssText = 'width:100%;height:100%;object-fit:contain';
                        tile.appendChild(image);
                    }
                    const caption = document.createElement('div');
                    caption.style.cssText = 'position:absolute;bottom:0;left:0;right:0;padding:1vh;white-space:nowrap;text-overflow:ellipsis;overflow:hidden;background:' + (active ? '#66e5f3;color:#061729' : '#071523ed;color:white');
                    caption.textContent = (page + offset + 1) + ' · ' + item.title;
                    tile.dataset.index = page + offset;
                    tile.appendChild(caption);
                    tiles.appendChild(tile);
                });
            };
            const collect = () => {
                for (const link of document.querySelectorAll('a[href*="/video/"]')) {
                    if (link.origin !== location.origin || !/^\/@[^/]+\/video\/\d+$/.test(link.pathname)) continue;
                    const rect = link.getBoundingClientRect();
                    if (rect.width < 5 || rect.height < 5) continue;
                    const img = link.querySelector('img');
                    const image = img && (img.currentSrc || img.src);
                    const old = entries.get(link.pathname);
                    if (old?.image || (!old && entries.size >= 200)) continue;
                    const title = (img?.alt || link.title || link.textContent.trim() || link.pathname.split('/')[1]).slice(0, 100);
                    entries.set(link.pathname, {image: image && image.startsWith('https://') ? image : '', title});
                    if (target === link.pathname) {
                        index = [...entries.keys()].indexOf(target);
                        target = '';
                    }
                }
                paint();
                if (target && entries.size > loadedCount && entries.size < 200) {
                    loadedCount = entries.size;
                    loadMore();
                }
            };
            const loadMore = () => {
                const links = document.querySelectorAll('a[href*="/video/"]');
                links[links.length - 1]?.scrollIntoView({block:'end'});
            };
            let scheduled = false;
            new MutationObserver(records => {
                if (scheduled || records.every(r => panel.contains(r.target))) return;
                scheduled = true;
                setTimeout(() => {
                    scheduled = false;
                    collect();
                }, 250);
            }).observe(document.body, {subtree:true,childList:true,attributes:true,attributeFilter:['src','href']});
            setTimeout(() => {
                waiting = false;
                collect();
            }, 9000);
            window.moaiGrid = (key, tap) => {
                collect();
                if (key === 9) return;
                target = '';
                if (!entries.size) return key < 0 ? 'toolbar' : 'empty';
                if (key === 0) {
                    if (tap[0] >= 0) {
                        const tile = document.elementFromPoint(tap[0] * innerWidth, tap[1] * innerHeight)?.closest('#moai-grid [data-index]');
                        if (!tile) return;
                        index = Number(tile.dataset.index);
                        paint();
                    }
                    return {index, links:[...entries.keys()].map(path => location.origin + path)};
                }
                if ((key === -2 && index % 4 === 0) || (key === -1 && index < 4)) return 'toolbar';
                const next = index + (Math.abs(key) === 2 ? Math.sign(key) : key * 4);
                if (next >= entries.size) {
                    loadMore();
                    if (key === 1 && index < entries.size - 1) index = entries.size - 1;
                } else index = next;
                paint();
                if (index >= entries.size - 4) loadMore();
            };
        }
        return window.moaiGrid(direction, tap);
    }

    const videos = [...document.querySelectorAll('video')];
    const centered = video => {
        const rect = video.getBoundingClientRect();
        return visible(video) && rect.top < innerHeight / 2 && rect.bottom > innerHeight / 2;
    };
    const current = videos.find(v => centered(v) && !v.paused) ||
        videos.find(centered) || videos.find(v => visible(v) && !v.paused) || videos.find(visible);
    if (!current) return "empty";
    if (direction === 0) {
        if (current.paused) current.play().catch(() => {});
        else current.pause();
        return;
    }

    const step = Math.sign(direction);
    const action = step > 0
        ? '[data-e2e="arrow-right"],button[aria-label="Next video"],button[aria-label="Siguiente video"]'
        : '[data-e2e="arrow-left"],button[aria-label="Previous video"],button[aria-label="Video anterior"]';
    const button = [...document.querySelectorAll(action)].find(visible);
    if (button) {
        button.click();
        return;
    }

    const neighbor = videos[videos.indexOf(current) + step];
    if (neighbor) {
        neighbor.scrollIntoView({ block: 'center', behavior: 'instant' });
        return;
    }
    // On virtualized lists the neighboring video need not exist before scrolling.
    for (let node = current.parentElement; node; node = node.parentElement) {
        if (/auto|scroll/.test(getComputedStyle(node).overflowY) && node.scrollHeight > node.clientHeight) {
            node.scrollBy(0, step * node.clientHeight);
            return;
        }
    }
    window.scrollBy(0, step * innerHeight);
})();
