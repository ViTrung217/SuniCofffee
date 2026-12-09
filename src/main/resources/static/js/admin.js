(() => {
  const toggle = document.querySelector('.admin-menu-toggle');
  const sidebar = document.querySelector('.admin-sidebar');
  const backdrop = document.querySelector('.admin-backdrop');
  if (!toggle || !sidebar || !backdrop) return;
  const mobile = window.matchMedia('(max-width: 1000px)');
  let open = false;
  const sync = (next, restoreFocus = false) => {
    open = next && mobile.matches;
    document.documentElement.classList.toggle('admin-menu-open', open);
    toggle.setAttribute('aria-expanded', String(open));
    backdrop.hidden = !open;
    sidebar.inert = mobile.matches && !open;
    if (open) sidebar.querySelector('.admin-nav-close').focus();
    else if (restoreFocus) toggle.focus();
  };
  toggle.addEventListener('click', () => sync(!open, open));
  backdrop.addEventListener('click', () => sync(false, true));
  sidebar.querySelector('.admin-nav-close').addEventListener('click', () => sync(false, true));
  document.addEventListener('keydown', event => {
    if (!open) return;
    if (event.key === 'Escape') { sync(false, true); return; }
    if (event.key !== 'Tab') return;
    const items = [...sidebar.querySelectorAll('a[href], button:not([disabled])')];
    const first = items[0], last = items[items.length - 1];
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
    if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
  });
  mobile.addEventListener('change', () => sync(false));
  sync(false);
})();
