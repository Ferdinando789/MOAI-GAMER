// Adapted from OpenTikTok v1.0.0 (tv.js), MIT. See LICENSE in this directory.
(() => {
    const visible = element => {
        const rect = element.getBoundingClientRect();
        return rect.width > 4 && rect.height > 4 && rect.bottom > 0 && rect.top < innerHeight;
    };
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

    const action = direction > 0
        ? '[data-e2e="arrow-right"],button[aria-label="Next video"],button[aria-label="Siguiente video"]'
        : '[data-e2e="arrow-left"],button[aria-label="Previous video"],button[aria-label="Video anterior"]';
    const button = [...document.querySelectorAll(action)].find(visible);
    if (button) {
        button.click();
        return;
    }

    const neighbor = videos[videos.indexOf(current) + direction];
    if (neighbor) {
        neighbor.scrollIntoView({ block: 'center', behavior: 'instant' });
        return;
    }
    // On virtualized lists the neighboring video need not exist before scrolling.
    for (let node = current.parentElement; node; node = node.parentElement) {
        if (/auto|scroll/.test(getComputedStyle(node).overflowY) && node.scrollHeight > node.clientHeight) {
            node.scrollBy(0, direction * node.clientHeight);
            return;
        }
    }
    window.scrollBy(0, direction * innerHeight);
})();
