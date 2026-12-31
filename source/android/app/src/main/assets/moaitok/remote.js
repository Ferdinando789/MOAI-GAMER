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

    if (/^\/(login|signup)(\/|$)/.test(location.pathname)) return "guest";

    // The interests sheet can mount after playback starts, without role=dialog.
    // Suppress only this optional prompt, never submit preferences or dismiss login.
    if (!document.getElementById('moai-remote-style')) {
        const style = document.createElement('style');
        style.id = 'moai-remote-style';
        style.textContent = [
            '#moai-grid *{box-sizing:border-box}',
            // TikTok's layout containment anchors fixed video to a clipped card.
            // Keep the original media element and its audio clock in place.
            'body.moai-stage *{visibility:hidden!important}',
            '.moai-parent{contain:none!important;transform:none!important;',
            // Preserve scrollTop so the feed keeps the selected clip playing.
            'will-change:auto!important;content-visibility:visible!important}',
            // The feed overrides size and offsets with its own !important rules.
            'html body.moai-stage .moai-parent video.moai-cinema{position:fixed!important;inset:0!important;width:100vw!important;',
            'visibility:visible!important;object-position:center!important;',
            'height:100vh!important;max-width:none!important;max-height:none!important;',
            'object-fit:contain!important;transform:none!important;background:#050911;z-index:2147483645!important;}',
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
    if (!search && !detail && !["/", "/foryou", "/foryou/"].includes(location.pathname)) return "toolbar";
    if (search) {
        // Keep an independent TV selection even when TikTok replaces its tiles.
        if (!window.moaiGrid) {
            const panel = document.createElement('div');
            panel.id = 'moai-grid';
            const css = document.createElement('style');
            css.textContent = `
                #moai-grid {
                    position:fixed; inset:0; z-index:2147483647; box-sizing:border-box;
                    background:linear-gradient(150deg,#0d2034,#071322 60%);
                    color:#f5f9ff; padding:1vh 3.75vw 3vh; font:3.6vh sans-serif;
                    display:grid; grid-template-rows:10vh 1fr; gap:1.8vh;
                }
                #moai-grid .heading {display:flex;align-items:center;gap:2vw;min-width:0}
                #moai-grid .term {font-size:5vh;font-weight:700;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}
                #moai-grid .count {margin-left:auto;white-space:nowrap;color:#bdd0e3;font-variant-numeric:tabular-nums}
                #moai-grid .tiles {display:grid;grid-template-columns:repeat(4,1fr);grid-template-rows:repeat(2,minmax(0,1fr));gap:2.8vh;min-height:0}
                #moai-grid .tile {
                    position:relative;overflow:hidden;border-radius:2.4vh;min-width:0;
                    background:#183049;box-shadow:0 0 0 .35vh #ffffff24;
                }
                #moai-grid .tile[data-active="true"] {
                    box-shadow:0 0 0 1vh #63eadf,0 1vh 3vh #0008;z-index:1;
                }
                #moai-grid .ambient {position:absolute;inset:-12%;background-size:cover;background-position:center;filter:blur(2vh);opacity:.48}
                #moai-grid img {position:absolute;inset:0;width:100%;height:100%;object-fit:contain}
                #moai-grid .caption {
                    position:absolute;bottom:0;left:0;right:0;padding:7vh 1.7vh 1.4vh;
                    background:linear-gradient(transparent,#040c18e8 52%,#040c18);
                }
                #moai-grid .label {
                    color:white;font:600 3.65vh/1.18 sans-serif;display:-webkit-box;
                    -webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;overflow-wrap:anywhere;
                }
                #moai-grid .play {
                    display:none;position:absolute;left:1.6vh;top:1.6vh;background:#63eadf;color:#071322;
                    border-radius:50%;width:6.5vh;height:6.5vh;text-align:center;font:700 3vh/6.5vh sans-serif;
                }
                #moai-grid [data-active="true"] .play {display:block}
                #moai-grid.away .tile[data-active="true"] {box-shadow:0 0 0 .5vh #7890a5}
                #moai-grid.away .play {display:none}
                #moai-grid .notice {grid-area:1/1/3/5;align-self:center;text-align:center;color:#c6d9eb;font-size:4.2vh}
            `;
            document.head.appendChild(css);
            const part = (name, text = '') => {
                const node = document.createElement('div');
                node.className = name;
                node.textContent = text;
                return node;
            };
            const heading = part('heading');
            const count = part('count');
            heading.append(part('term', location.search ? new URLSearchParams(location.search).get('q') || 'Videos' : 'Videos'), count);
            const tiles = part('tiles');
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
                count.textContent = list.length ? (index + 1) + ' de ' + list.length : '';
                const page = Math.floor(index / 8) * 8;
                const cards = list.slice(page, page + 8);
                // Keep the decoded thumbnails mounted while navigating the same page.
                const signature = JSON.stringify([page, cards, !cards.length && waiting]);
                if (signature !== last) {
                    last = signature;
                    tiles.replaceChildren();
                    if (!cards.length) {
                        tiles.appendChild(part('notice', waiting ? 'Buscando videos…'
                            : 'Sin videos públicos disponibles. Probá otra búsqueda con la lupa.'));
                    }
                    cards.forEach((item, offset) => {
                        const tile = part('tile');
                        tile.dataset.index = String(page + offset);
                        if (item.image) {
                            const image = document.createElement('img');
                            image.src = item.image;
                            image.alt = '';
                            const ambient = part('ambient');
                            ambient.style.backgroundImage = 'url(' + JSON.stringify(item.image) + ')';
                            tile.append(ambient, image);
                        }
                        const caption = part('caption');
                        caption.appendChild(part('label', item.title));
                        tile.append(caption, part('play', '▶'));
                        tiles.append(tile);
                    });
                }
                for (const tile of tiles.children) {
                    tile.dataset.active = String(tile.dataset.index === String(index));
                }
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

    const cinemaClass = 'moai-cinema';
    const clearCinema = () => {
        document.body.classList?.remove('moai-stage');
        for (const parent of document.querySelectorAll('.moai-parent')) {
            parent.classList.remove('moai-parent');
        }
        for (const video of document.querySelectorAll('video.' + cinemaClass)) {
            video.classList.remove(cinemaClass);
        }
    };
    const pickVideo = () => {
        const videos = [...document.querySelectorAll('video')];
        const centered = video => {
            const rect = video.getBoundingClientRect();
            return visible(video) && rect.top < innerHeight / 2 && rect.bottom > innerHeight / 2;
        };
        return videos.find(v => centered(v) && !v.paused) ||
            videos.find(centered) || videos.find(v => visible(v) && !v.paused) || videos.find(visible);
    };
    const updateCinema = () => {
        if (location.pathname.startsWith('/search') || /^\/(login|signup)(\/|$)/.test(location.pathname)
                || [...document.querySelectorAll('[aria-modal="true"],dialog[open],[role="dialog"]')].some(visible)) {
            clearCinema();
            return;
        }
        clearCinema();
        const active = pickVideo();
        if (!active) return;
        for (let node = active.parentElement; node && node !== document.body; node = node.parentElement) {
            node.classList.add('moai-parent');
        }
        active.classList.add(cinemaClass);
        document.body.classList?.add('moai-stage');
        for (const video of document.querySelectorAll('video')) {
            if (video !== active && !video.paused) video.pause();
        }
    };
    const scheduleCinema = () => {
        clearTimeout(window.moaiCinemaTimer);
        window.moaiCinemaTimer = setTimeout(updateCinema, 650);
    };
    if (direction === 9) {
        scheduleCinema();
        if (!window.moaiCinemaWatching) {
            window.moaiCinemaWatching = true;
            document.addEventListener('playing', scheduleCinema, true);
            document.addEventListener('focusin', scheduleCinema, true);
        }
        return;
    }
    if (Math.abs(direction) === 1) clearCinema();
    const videos = [...document.querySelectorAll('video')];
    const current = pickVideo();
    if (!current) {
        scheduleCinema();
        return "empty";
    }
    scheduleCinema();
    if (direction === 0) {
        if (current.paused) {
            current.play().catch(() => {});
            return "playing";
        }
        current.pause();
        return "paused";
    }
    if (Math.abs(direction) >= 2) {
        const time = current.currentTime;
        const ranges = current.seekable;
        if (!Number.isFinite(current.duration) || !Number.isFinite(time) || !ranges?.length) {
            return "not-seekable";
        }
        for (let i = 0; i < ranges.length; i++) {
            if (time < ranges.start(i) || time > ranges.end(i)) continue;
            current.currentTime = Math.max(ranges.start(i),
                Math.min(time + Math.sign(direction) * 10, ranges.end(i)));
            return direction > 0 ? "forward" : "rewind";
        }
        return "not-seekable";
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
