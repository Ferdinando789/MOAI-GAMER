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
        if (detail) return 'results';
        return search ? 'feed' : 'toolbar';
    }
    if (!search && direction === -2) return 'toolbar';

    // The interests sheet can mount after playback starts, without role=dialog.
    // Suppress only this optional prompt, never submit preferences or dismiss login.
    if (!document.getElementById('moai-remote-style')) {
        const style = document.createElement('style');
        style.id = 'moai-remote-style';
        style.textContent = [
            '.moai-remote-focus{outline:3px solid #66e5f3!important;outline-offset:-3px!important}',
            '[data-moai-interests]{display:none!important}'
        ].join('');
        document.head.appendChild(style);
        const interests = /(?:qué te interesa|qué te gusta|elige tus intereses|what are you interested in|choose your interests|select your interests)/i;
        const refresh = () => {
            if (search && !document.querySelector(".moai-remote-focus")) {
                const first = [...document.querySelectorAll('a[href*="/video/"]')].find(visible);
                if (first) first.classList.add("moai-remote-focus");
            }
            for (const item of document.querySelectorAll('h1,h2,h3,[role="heading"],button')) {
                if (!interests.test(item.textContent) && !/[(]0\s*\/\s*3[)]/.test(item.textContent)) continue;
                for (let box = item.parentElement; box && box !== document.body; box = box.parentElement) {
                    if (box.querySelector('video,iframe')) break;
                    if (!/(animales|animals)/i.test(box.textContent) ||
                        !/(deportes|sports)/i.test(box.textContent)) continue;
                    const modal = box.closest('[role="dialog"],[aria-modal="true"],dialog') || box;
                    if (modal.querySelector('video,iframe')) break;
                    modal.setAttribute('data-moai-interests', '');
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
    const marker = 'moai-remote-focus';
    const previous = document.querySelector('.' + marker);
    const horizontal = Math.abs(direction) === 2;
    const resultLinks = !search ? [] : [...document.querySelectorAll('a[href*="/video/"]')].filter(el => {
        const rect = el.getBoundingClientRect();
        return rect.width > 4 && rect.height > 4 && el.origin === location.origin
            && /^\/@[^/]+\/video\/\d+/.test(el.pathname);
    });
    const resultsByUrl = new Map();
    for (const link of resultLinks) {
        const url = new URL(link.href);
        const key = url.pathname;
        const existing = resultsByUrl.get(key);
        // Prefer the tile over the smaller duplicate thumbnail/title links.
        if (!existing || link.getBoundingClientRect().height > existing.getBoundingClientRect().height) {
            resultsByUrl.set(key, link);
        }
    }
    const controls = [...resultsByUrl.values()];
    const selected = controls.includes(previous) ? previous : null;
    const focus = element => {
        previous?.classList.remove(marker);
        if (!element) return;
        element.classList.add(marker);
        element.focus({ preventScroll: true });
        element.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    };
    const center = element => {
        const rect = element.getBoundingClientRect();
        return [rect.left + rect.width / 2, rect.top + rect.height / 2];
    };
    const navigate = () => {
        if (!selected) {
            focus(controls.find(visible) || controls[0]);
            return;
        }
        const [x, y] = center(selected);
        let next = null;
        let distance = Infinity;
        for (const control of controls) {
            if (control === selected) continue;
            const [nx, ny] = center(control);
            const step = Math.sign(direction) * (horizontal ? nx - x : ny - y);
            if (step <= 3) continue;
            const score = step + 3 * Math.abs(horizontal ? ny - y : nx - x);
            if (score < distance) {
                next = control;
                distance = score;
            }
        }
        if (next) focus(next);
        else if (direction < 0) return 'toolbar';
    };
    if (search) {
        if (!controls.length) return direction < 0 ? 'toolbar' : 'empty';
        if (direction === 0) {
            location.assign((selected || controls.find(visible) || controls[0]).href);
            return;
        }
        if (direction === 9) {
            if (!selected) focus(controls.find(visible) || controls[0]);
            return;
        }
        return navigate();
    }

    const videos = [...document.querySelectorAll('video')];
    const centered = video => {
        const rect = video.getBoundingClientRect();
        return visible(video) && rect.top < innerHeight / 2 && rect.bottom > innerHeight / 2;
    };
    const current = videos.find(v => centered(v) && !v.paused) ||
        videos.find(centered) || videos.find(v => visible(v) && !v.paused) || videos.find(visible);
    if (!current) return;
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
