// Adapted from OpenTikTok v1.0.0 (tv.js), MIT. See LICENSE in this directory.
return (() => {
    const visible = element => {
        const rect = element.getBoundingClientRect();
        return rect.width > 4 && rect.height > 4 && rect.right > 0 && rect.left < innerWidth
            && rect.bottom > 0 && rect.top < innerHeight;
    };
    // Adapt OpenTikTok's focus navigation to the site's visible buttons and dialogs.
    const marker = 'moai-remote-focus';
    const path = location.pathname;
    const feed = path === '/' || path.replace(/\/$/, '') === '/foryou';
    const search = path.startsWith('/search');
    const watching = feed || path.includes('/video/');
    const previous = document.querySelector('.' + marker);
    const dialogs = [...document.querySelectorAll('[role="dialog"], dialog[open], [aria-modal="true"]')].filter(visible);
    const dialog = dialogs.at(-1);
    const horizontal = Math.abs(direction) === 2;
    const selector = 'button, a[href], [role="button"], input:not([type="hidden"]), select, textarea';
    const resultLinks = search && !dialog
        ? [...document.querySelectorAll('a[href*="/video/"]')].filter(el => {
            const rect = el.getBoundingClientRect();
            return rect.width > 4 && rect.height > 4;
        })
        : [];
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
    const results = [...resultsByUrl.values()];
    const controls = results.length ? results : [...(dialog || document).querySelectorAll(selector)]
        .filter(el => !el.disabled && el.getAttribute('aria-disabled') !== 'true' && visible(el));
    const selected = controls.includes(previous) ? previous : null;
    const focus = element => {
        previous?.classList.remove(marker);
        if (!element) return;
        if (!document.getElementById('moai-remote-style')) {
            const style = document.createElement('style');
            style.id = 'moai-remote-style';
            style.textContent = '.' + marker + '{outline:3px solid #66e5f3!important;outline-offset:-3px!important;}';
            document.head.appendChild(style);
        }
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
        else if (!dialog && direction === -2) {
            selected.blur();
            focus(null);
            return "toolbar";
        } else if (search && !dialog && !horizontal) {
            window.scrollBy(0, direction * innerHeight / 2);
        }
    };
    if (watching && !dialog && direction === -2) return "toolbar";
    if (dialog || !watching) {
        if (direction !== 0 && controls.length === 0 && !dialog && !horizontal) {
            window.scrollBy(0, direction * innerHeight / 2);
        } else if (direction !== 0) return navigate();
        else if (selected) selected.click();
        else focus(controls.find(visible) || controls[0]);
        return;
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
