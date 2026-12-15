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
    var copyLabel = btn.getAttribute('aria-label');
    btn.addEventListener('click', function () {
      var container = btn.closest('.term, .code-wrap, .gate-preview') || btn.parentElement;
      var code = container
        ? (container.querySelector('[role="tabpanel"]:not([hidden])') || container.querySelector('pre, code'))
        : null;
      var text = code ? (code.innerText || code.textContent || '').replace(/\u00a0/g, ' ').trim() : '';
      if (!text) return;

      // Accessible name tracks state (static aria-label would swallow the text swap).
      function setCopyLabel(stateText) {
        btn.setAttribute('aria-label', copyLabel ? copyLabel + ': ' + stateText : stateText);
      }
      function resetLater() {
        if (btn._copyTimer) clearTimeout(btn._copyTimer);
        btn._copyTimer = setTimeout(function () {
          btn.textContent = 'Copy';
          btn.classList.remove('copied');
          if (copyLabel) btn.setAttribute('aria-label', copyLabel);
          else btn.removeAttribute('aria-label');
          if (copyStatus) copyStatus.textContent = '';
        }, 1600);
      }
      function onCopied() {
        btn.textContent = 'Copied';
        btn.classList.add('copied');
        setCopyLabel('Copied');
        if (copyStatus) copyStatus.textContent = 'Copied to clipboard';
        resetLater();
      }
      function onCopyFail() {
        btn.textContent = 'Copy failed';
        btn.classList.remove('copied');
        setCopyLabel('Copy failed');
        if (copyStatus) copyStatus.textContent = 'Copy failed';
        resetLater();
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
    var reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reducedMotion || !('IntersectionObserver' in window)) {
      reveals.forEach(function (el) { el.classList.add('in'); });
    } else {
      var revealVisible = function () {
        reveals.forEach(function (el) {
          if (!el.classList.contains('in') && el.getBoundingClientRect().top <= window.innerHeight * 1.05) {
            el.classList.add('in');
          }
        });
      };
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
    }
  }

  // 5. Interactive Pipeline Gate Preview (click + ArrowUp/ArrowDown)
  var gateRows = Array.prototype.slice.call(document.querySelectorAll('[data-gate-cmd]'));
  var gateLabel = document.getElementById('gate-preview-label');
  var gateCmd = document.getElementById('gate-preview-cmd');
  if (gateRows.length && gateLabel && gateCmd) {
    function activateGate(row, focusRow) {
      gateRows.forEach(function (r) {
        r.classList.remove('active');
        r.setAttribute('aria-pressed', 'false');
      });
      row.classList.add('active');
      row.setAttribute('aria-pressed', 'true');
      gateLabel.textContent = row.getAttribute('data-gate-label') || 'gate';
      gateCmd.textContent = row.getAttribute('data-gate-cmd') || '';
      if (focusRow) row.focus();
    }
    gateRows.forEach(function (row, idx) {
      row.addEventListener('click', function () { activateGate(row, false); });
      row.addEventListener('keydown', function (e) {
        var nextIdx = -1;
        if (e.key === 'ArrowDown') nextIdx = (idx + 1) % gateRows.length;
        else if (e.key === 'ArrowUp') nextIdx = (idx - 1 + gateRows.length) % gateRows.length;
        else if (e.key === 'Home') nextIdx = 0;
        else if (e.key === 'End') nextIdx = gateRows.length - 1;
        if (nextIdx !== -1) {
          e.preventDefault();
          activateGate(gateRows[nextIdx], true);
        }
      });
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

  // 7. Mobile primary nav menu (<=820px disclosure; ONE owner for open state:
  //    setMenuOpen writes aria-expanded, the button label and panel.hidden together)
  var menuBtn = document.getElementById('menu-button');
  var menuPanel = menuBtn ? document.getElementById(menuBtn.getAttribute('aria-controls')) : null;
  if (menuBtn && menuPanel) {
    var mobileNavMq = window.matchMedia('(max-width: 820px)');
    function setMenuOpen(open) {
      var expanded = false;
      if (!mobileNavMq.matches) {
        // Desktop: links are the inline nav (always visible), button is CSS-hidden.
        menuPanel.hidden = false;
      } else {
        expanded = !!open;
        menuPanel.hidden = !expanded;
      }
      menuBtn.setAttribute('aria-expanded', expanded ? 'true' : 'false');
      menuBtn.setAttribute('aria-label', expanded ? 'Close menu' : 'Menu');
    }
    function isMenuOpen() { return menuBtn.getAttribute('aria-expanded') === 'true'; }
    menuBtn.addEventListener('click', function () { setMenuOpen(!isMenuOpen()); });
    // Link activation closes (navigation then proceeds from the same click).
    menuPanel.querySelectorAll('a').forEach(function (link) {
      link.addEventListener('click', function () { setMenuOpen(false); });
    });
    // Non-modal disclosure: no Tab trap. Esc from the button/panel closes and
    // returns focus to the menu button.
    document.addEventListener('keydown', function (e) {
      if (e.key !== 'Escape' || !isMenuOpen()) return;
      if (menuBtn.contains(document.activeElement) || menuPanel.contains(document.activeElement)) {
        setMenuOpen(false);
        menuBtn.focus();
      }
    });
    // Crossing the breakpoint resets state: >820px shows the inline nav and
    // clears the disclosure, <=820px starts closed.
    if (typeof mobileNavMq.addEventListener === 'function') {
      mobileNavMq.addEventListener('change', function () { setMenuOpen(false); });
    } else if (typeof mobileNavMq.addListener === 'function') {
      mobileNavMq.addListener(function () { setMenuOpen(false); });
    }
    setMenuOpen(false);
  }

  // 8. Cmd+K / '/' Quick-Jump Dialog
  var cmdDialog = document.getElementById('cmd-dialog');
  var cmdOpenBtn = document.getElementById('cmd-open');
  var cmdCloseBtn = document.getElementById('cmd-close');
  if (cmdDialog) {
    var cmdItems = Array.prototype.slice.call(cmdDialog.querySelectorAll('.cmd-item'));
    var lastTrigger = null;
    function openCmdDialog(triggerEl) {
      if (cmdDialog.open) return;
      lastTrigger = triggerEl || document.activeElement;
      cmdDialog.showModal();
      if (cmdItems.length) cmdItems[0].focus();
    }
    if (cmdOpenBtn) {
      cmdOpenBtn.addEventListener('click', function () { openCmdDialog(cmdOpenBtn); });
    }
    if (cmdCloseBtn) {
      cmdCloseBtn.addEventListener('click', function () { cmdDialog.close(); });
    }
    cmdDialog.addEventListener('close', function () {
      if (lastTrigger && typeof lastTrigger.focus === 'function') {
        lastTrigger.focus();
      }
    });
    cmdDialog.addEventListener('click', function (e) {
      if (e.target === cmdDialog) cmdDialog.close();
    });
    function cmdFocusables() {
      return Array.prototype.slice.call(cmdDialog.querySelectorAll('a[href], button:not([disabled])')).filter(function (el) {
        return !el.hidden && el.getClientRects().length;
      });
    }
    cmdDialog.addEventListener('keydown', function (e) {
      if (!cmdItems.length) return;
      if (e.key === 'Tab') {
        var focusables = cmdFocusables();
        if (!focusables.length) return;
        var current = focusables.indexOf(document.activeElement);
        var tabNext = e.shiftKey
          ? (current <= 0 ? focusables.length - 1 : current - 1)
          : (current === -1 || current === focusables.length - 1 ? 0 : current + 1);
        e.preventDefault();
        focusables[tabNext].focus();
        return;
      }
      var idx = cmdItems.indexOf(document.activeElement);
      var nextIdx = -1;
      if (e.key === 'ArrowDown') nextIdx = idx === -1 ? 0 : (idx + 1) % cmdItems.length;
      else if (e.key === 'ArrowUp') nextIdx = idx === -1 ? cmdItems.length - 1 : (idx - 1 + cmdItems.length) % cmdItems.length;
      else if (e.key === 'Home') nextIdx = 0;
      else if (e.key === 'End') nextIdx = cmdItems.length - 1;
      if (nextIdx !== -1) {
        e.preventDefault();
        cmdItems[nextIdx].focus();
      }
    });
    document.addEventListener('keydown', function (e) {
      var tag = document.activeElement ? document.activeElement.tagName : '';
      var inField = tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' ||
        (document.activeElement && document.activeElement.isContentEditable);
      // Invariant: bare "/" opens quick jump only when focus is on <body>; a focused control keeps its own "/" behaviour.
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        if (cmdDialog.open) cmdDialog.close();
        else openCmdDialog(cmdOpenBtn || document.activeElement);
      } else if (!inField && (!document.activeElement || document.activeElement === document.body) && !e.metaKey && !e.ctrlKey && !e.altKey && e.key === '/' && !cmdDialog.open) {
        e.preventDefault();
        openCmdDialog(cmdOpenBtn || document.activeElement);
      }
    });
  }

  // 9. Local static preview routing (supports /path#hash)
  if (location.hostname === 'localhost' || location.hostname === '127.0.0.1' || location.protocol === 'file:') {
    var prefix = location.protocol === 'file:' ? './' : '/';
    document.querySelectorAll('a[href^="/"]').forEach(function (a) {
      var href = a.getAttribute('href');
      if (!href) return;
      var parts = href.split('#');
      var pathPart = parts[0];
      var hashPart = parts.length > 1 ? '#' + parts.slice(1).join('#') : '';
      if (pathPart === '/') {
        a.setAttribute('href', prefix + 'index.html' + hashPart);
      } else if (pathPart.indexOf('.') === -1) {
        a.setAttribute('href', prefix + pathPart.slice(1) + '.html' + hashPart);
      }
    });
  }
})();
