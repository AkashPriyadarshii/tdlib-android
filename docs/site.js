(function () {
  // 1. Marquee pause/play toggle (WCAG 2.2.2)
  var stripPauseBtn = document.querySelector('.strip-pause');
  var stripTrack = document.querySelector('.strip .in');
  if (stripPauseBtn && stripTrack) {
    stripPauseBtn.addEventListener('click', function () {
      var paused = stripTrack.style.animationPlayState === 'paused';
      stripTrack.style.animationPlayState = paused ? 'running' : 'paused';
      stripPauseBtn.setAttribute('aria-pressed', paused ? 'false' : 'true');
      stripPauseBtn.setAttribute('aria-label', paused ? 'Pause scrolling specs' : 'Play scrolling specs');
      stripPauseBtn.textContent = paused ? 'Pause' : 'Play';
    });
  }

  // 2. Hero terminal tabs (mouse + keyboard arrows/Home/End)
  var termTabs = Array.prototype.slice.call(document.querySelectorAll('.term-tab'));
  var termPanels = document.querySelectorAll('.term [role="tabpanel"]');
  function activateTermTab(tab, focusTab) {
    termTabs.forEach(function (t) {
      t.classList.remove('active');
      t.setAttribute('aria-selected', 'false');
      t.setAttribute('tabindex', '-1');
    });
    termPanels.forEach(function (p) { p.hidden = true; });
    tab.classList.add('active');
    tab.setAttribute('aria-selected', 'true');
    tab.setAttribute('tabindex', '0');
    var target = document.getElementById(tab.getAttribute('aria-controls'));
    if (target) target.hidden = false;
    if (focusTab) tab.focus();
  }
  termTabs.forEach(function (tab, idx) {
    tab.addEventListener('click', function () { activateTermTab(tab, false); });
    tab.addEventListener('keydown', function (e) {
      var nextIdx = -1;
      if (e.key === 'ArrowRight') nextIdx = (idx + 1) % termTabs.length;
      else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + termTabs.length) % termTabs.length;
      else if (e.key === 'Home') nextIdx = 0;
      else if (e.key === 'End') nextIdx = termTabs.length - 1;
      if (nextIdx !== -1) {
        e.preventDefault();
        activateTermTab(termTabs[nextIdx], true);
      }
    });
  });

  // 3. Copy buttons with aria-live status
  var copyStatus = document.getElementById('copy-status');
  document.querySelectorAll('[data-copy]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var container = btn.closest('.term, .code-wrap') || btn.parentElement;
      var code = container
        ? (container.querySelector('[role="tabpanel"]:not([hidden])') || container.querySelector('code, pre'))
        : null;
      var text = code ? (code.innerText || code.textContent || '').replace(/\u00a0/g, ' ') : '';
      if (!text) return;
      function onCopied() {
        btn.textContent = 'Copied';
        btn.classList.add('copied');
        if (copyStatus) copyStatus.textContent = 'Copied to clipboard';
        setTimeout(function () {
          btn.textContent = 'Copy';
          btn.classList.remove('copied');
          if (copyStatus) copyStatus.textContent = '';
        }, 1600);
      }
      function onCopyFail() {
        btn.textContent = 'Copy failed';
        if (copyStatus) copyStatus.textContent = 'Copy failed';
        setTimeout(function () {
          btn.textContent = 'Copy';
          if (copyStatus) copyStatus.textContent = '';
        }, 1600);
      }
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(onCopied).catch(onCopyFail);
      } else {
        try {
          var ta = document.createElement('textarea');
          ta.value = text;
          ta.setAttribute('readonly', '');
          ta.style.position = 'fixed';
          ta.style.opacity = '0';
          document.body.appendChild(ta);
          ta.select();
          var ok = document.execCommand('copy');
          document.body.removeChild(ta);
          if (ok) onCopied();
          else onCopyFail();
        } catch (err) {
          onCopyFail();
        }
      }
    });
  });

  // 4. Scroll-reveal observer (index only, opt-in)
  var reveals = document.querySelectorAll('.rv');
  if (reveals.length) {
    function revealVisible() {
      reveals.forEach(function (el) {
        if (!el.classList.contains('in') && el.getBoundingClientRect().top <= window.innerHeight * 1.05) {
          el.classList.add('in');
        }
      });
    }
    if ('IntersectionObserver' in window) {
      var io = new IntersectionObserver(function (entries) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) {
            entry.target.classList.add('in');
            io.unobserve(entry.target);
          }
        });
      }, { threshold: 0.05 });
      reveals.forEach(function (el) { io.observe(el); });
      window.addEventListener('scroll', revealVisible, { passive: true });
      revealVisible();
    } else {
      reveals.forEach(function (el) { el.classList.add('in'); });
    }
  }

  // 5. Interactive Pipeline Gate Preview
  var gateRows = document.querySelectorAll('[data-gate-cmd]');
  var gateLabel = document.getElementById('gate-preview-label');
  var gateCmd = document.getElementById('gate-preview-cmd');
  if (gateRows.length && gateLabel && gateCmd) {
    gateRows.forEach(function (row) {
      row.addEventListener('click', function () {
        gateRows.forEach(function (r) {
          r.classList.remove('active');
          r.setAttribute('aria-pressed', 'false');
        });
        row.classList.add('active');
        row.setAttribute('aria-pressed', 'true');
        gateLabel.textContent = row.getAttribute('data-gate-label') || 'gate';
        gateCmd.textContent = row.getAttribute('data-gate-cmd') || '';
      });
      var desc = row.nextElementSibling;
      if (desc && desc.classList.contains('v')) {
        desc.style.cursor = 'pointer';
        desc.addEventListener('click', function () { row.click(); });
      }
    });
  }

  // 6. AAB vs Universal APK Size Toggle
  var sizeBtns = document.querySelectorAll('[data-size-mode]');
  var sizeReadout = document.getElementById('size-readout');
  if (sizeBtns.length && sizeReadout) {
    sizeBtns.forEach(function (btn) {
      btn.addEventListener('click', function () {
        sizeBtns.forEach(function (b) {
          b.classList.remove('active');
          b.setAttribute('aria-pressed', 'false');
        });
        btn.classList.add('active');
        btn.setAttribute('aria-pressed', 'true');
        sizeReadout.textContent = btn.getAttribute('data-size-text') || '';
      });
    });
  }

  // 7. Cmd+K / '/' Quick-Jump Dialog
  var cmdDialog = document.getElementById('cmd-dialog');
  var cmdOpenBtn = document.getElementById('cmd-open');
  var cmdCloseBtn = document.getElementById('cmd-close');
  if (cmdDialog) {
    if (cmdOpenBtn) cmdOpenBtn.addEventListener('click', function () { cmdDialog.showModal(); });
    if (cmdCloseBtn) cmdCloseBtn.addEventListener('click', function () { cmdDialog.close(); });
    cmdDialog.addEventListener('click', function (e) {
      if (e.target === cmdDialog) cmdDialog.close();
    });
    document.addEventListener('keydown', function (e) {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        if (cmdDialog.open) cmdDialog.close();
        else cmdDialog.showModal();
      }
    });
  }

  // 8. Local static preview routing
  if (location.hostname === 'localhost' || location.hostname === '127.0.0.1' || location.protocol === 'file:') {
    var prefix = location.protocol === 'file:' ? './' : '/';
    document.querySelectorAll('a[href^="/"]').forEach(function (a) {
      var href = a.getAttribute('href');
      if (href === '/') a.setAttribute('href', prefix + 'index.html');
      else if (!href.includes('.') && !href.includes('#')) a.setAttribute('href', prefix + href.slice(1) + '.html');
    });
  }
})();
