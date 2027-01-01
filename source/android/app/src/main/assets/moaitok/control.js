// Remote controls shared by the OpenTikTok feed and the site's single-video player.
(() => {
  if (window !== top || window.tvSeek) return;
  // Only position the remote cursor. The viewer controls every touch and drag.
  if (window.falconApp?.postMessage) {
    let lastPosition = '';
    let timer;
    const locateSlider = () => {
      timer = null;
      const handle = document.querySelector(
        '#captcha_slide_button, .secsdk-captcha-drag-icon, .captcha_verify_slide--slidebar, ' +
        '[id*="captcha"] [role="slider"], [class*="captcha"] [role="slider"]'
      );
      const rect = handle?.getBoundingClientRect();
      let position = '';
      if (rect && rect.width > 4 && rect.height > 4 && innerWidth && innerHeight) {
        const x = rect.left + rect.width / 2;
        const y = rect.top + rect.height / 2;
        const hit = document.elementFromPoint(x, y);
        if (hit && (handle.contains(hit) || hit.contains(handle))) {
          position = Math.round(x * 10000 / innerWidth) + ',' + Math.round(y * 10000 / innerHeight);
        }
      }
      // Moving the slider must never move the cursor a second time.
      if (!!position === !!lastPosition) return;
      lastPosition = position;
      window.falconApp.postMessage(position ? 'slider:' + position : 'sliderGone');
    };
    const schedule = () => {
      if (timer == null) timer = setTimeout(locateSlider, 250);
    };
    new MutationObserver(schedule).observe(document, {
      subtree: true, childList: true, attributes: true, attributeFilter: ['hidden', 'aria-hidden']
    });
    window.addEventListener('resize', schedule);
    window.addEventListener('pageshow', schedule);
    schedule();
  }
  let hide;
  const clock = seconds => Math.floor(seconds / 60) + ':' + String(Math.floor(seconds % 60)).padStart(2, '0');
  const notify = message => {
    if (!document.body) return;
    let status = document.getElementById('tv-progress');
    if (!status) {
      status = document.createElement('div');
      status.id = 'tv-progress';
      status.style.cssText = 'position:fixed;z-index:2147483647;bottom:8%;left:50%;transform:translateX(-50%);' +
        'background:#101823ed;color:white;border-radius:30px;padding:10px 20px;font:bold 18px sans-serif;pointer-events:none';
      document.body.append(status);
    }
    status.textContent = message;
    clearTimeout(hide);
    hide = setTimeout(() => status.remove(), 1600);
  };
  window.tvSeek = seconds => {
    const video = window.falconTv?.player();
    if (!video) return false;
    const ranges = video.seekable;
    const time = video.currentTime;
    for (let i = 0; Number.isFinite(video.duration) && i < ranges.length; ++i) {
      if (time < ranges.start(i) || time > ranges.end(i)) continue;
      const target = Math.max(ranges.start(i), Math.min(time + seconds, ranges.end(i)));
      video.currentTime = target;
      notify((seconds > 0 ? '+10 s' : '−10 s') + '   ·   ' + clock(target) + ' / ' + clock(video.duration));
      return true;
    }
    notify('Este video no permite saltos');
    return true;
  };

  const search = location.pathname.startsWith('/search');
  const consume = event => { event.preventDefault(); event.stopImmediatePropagation(); };
  let index = 0;
  const results = new Map();
  const keys = ['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Enter'];
  addEventListener('keydown', event => {
    if (!keys.includes(event.key) || event.target?.matches?.('input,textarea')) return;
    if (!search) {
      if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
        if (window.falconTv?.mode === 'video' && window.falconLean?.active && window.falconLean.back()) {
          consume(event);
          return;
        }
        if (event.key === 'ArrowLeft' && window.falconTv?.player() && window.falconApp?.postMessage) {
          consume(event);
          if (!event.repeat) window.falconApp.postMessage('toolbar');
          return;
        }
        if (window.tvSeek(event.key === 'ArrowLeft' ? -10 : 10)) consume(event);
      }
      return;
    }
    if (panel.hidden || window.falconTv?.popup?.()) return;
    consume(event);
    if (!results.size) return;
    if (event.key === 'Enter') {
      if (!event.repeat) {
        sessionStorage.setItem('tv-position:' + location.search, String(index));
        location.assign([...results.keys()][index]);
      }
      return;
    }
    const delta = {ArrowUp:-4, ArrowDown:4, ArrowLeft:-1, ArrowRight:1}[event.key];
    index = Math.max(0, Math.min(results.size - 1, index + delta));
    paint();
    if (index >= results.size - 4) scrollTo(0, document.documentElement.scrollHeight);
  }, true);

  if (!search) return;
  const make = (tag, text) => {
    const node = document.createElement(tag);
    if (text) node.textContent = text;
    return node;
  };
  const panel = make('section');
  const title = make('header');
  const grid = make('div');
  const query = new URLSearchParams(location.search).get('q') || '';
  let restore = Number(sessionStorage.getItem('tv-position:' + location.search)) || 0;
  let painted = '';
  function paint() {
    const offset = Math.floor(index / 8) * 8;
    title.textContent = 'Resultados para “' + query + '”' +
      (results.size ? '     ·     ' + (index + 1) + ' de ' + results.size : '');
    const signature = offset + ':' + results.size;
    if (painted !== signature) {
      painted = signature;
      grid.replaceChildren();
      for (const item of [...results.values()].slice(offset, offset + 8)) {
        const card = make('article');
        if (item.src) {
          const image = make('img');
          image.src = item.src;
          card.append(image);
        }
        card.append(make('span', item.caption));
        grid.append(card);
      }
      if (!results.size) grid.append(make('p', 'Buscando videos…'));
    }
    [...grid.children].forEach((card, i) => card.classList.toggle('selected', i + offset === index));
  }
  function mount() {
    const style = make('style', [
      '#tv-results{position:fixed;inset:0;background:#0a111e;color:white;z-index:2147483600;padding:3vh 4vw;font:bold 2.8vh sans-serif}',
      '#tv-results header{height:8vh;font-size:4vh;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}',
      '#tv-results div{display:grid;grid-template-columns:repeat(4,1fr);grid-auto-rows:37vh;gap:2vh 1.2vw}',
      '#tv-results article{position:relative;background:#1a2638;border-radius:2vh;overflow:hidden}',
      '#tv-results img{width:100%;height:100%;object-fit:cover}',
      '#tv-results span{position:absolute;inset:auto 0 0;padding:6vh 1vw 2vh;background:linear-gradient(transparent,#050811);overflow-wrap:anywhere}',
      '#tv-results .selected{outline:0.7vh solid #25f4ee}',
      '#tv-results footer{position:absolute;bottom:2.5vh;color:#b6cde3}',
      '#tv-results p{grid-column:1/-1;align-self:center;text-align:center}'
    ].join(''));
    panel.id = 'tv-results';
    panel.append(style, title, grid, make('footer', 'Flechas  Elegir     ·     OK  Ver     ·     Menú  Buscar     ·     Atrás  Para vos'));
    document.body.append(panel);
    paint();
    // Give TikTok's consent and verification dialogs the entire screen.
    const read = () => {
      panel.hidden = !!window.falconTv?.popup?.();
      if (panel.hidden) return;
      const size = results.size;
      for (const link of document.querySelectorAll('a[href*="/video/"]')) {
        if (link.origin !== location.origin || !/^\/@[^/]+\/video\/\d+$/.test(link.pathname)) continue;
        const img = link.querySelector('img');
        const caption = (img?.alt || link.innerText || link.pathname.split('/')[1]).trim().slice(0, 65);
        if (!results.has(link.pathname) || img?.src) results.set(link.pathname, {src:img?.src, caption});
      }
      if (size !== results.size) {
        if (restore && results.size > restore) { index = restore; restore = 0; }
        paint();
      }
    };
    document.addEventListener('play', e => { if (e.target instanceof HTMLVideoElement) e.target.pause(); }, true);
    document.querySelectorAll('video').forEach(v => v.pause());
    read();
    const timer = setInterval(read, 650);
    addEventListener('pagehide', () => clearInterval(timer), {once:true});
    setTimeout(() => {
      if (!results.size && !panel.hidden) grid.firstChild.textContent = 'Sin resultados visibles. Usá Menú para buscar de nuevo o revisá si TikTok pide iniciar sesión.';
    }, 12000);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', mount, {once:true});
  else mount();
})();
