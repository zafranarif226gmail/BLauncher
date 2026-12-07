'use strict';
(() => {
  const release = window.BLAUNCHER_RELEASE;
  const status = document.getElementById('download-status');
  const download = document.getElementById('apk-download');
  const setText = (selector, value) => document.querySelectorAll(selector).forEach(el => { el.textContent = value; });
  const allowedBinary = url => {
    try {
      const u = new URL(url);
      return u.protocol === 'https:' && u.hostname === 'github.com' &&
        u.pathname.startsWith('/zafranarif226gmail/BLauncher/releases/download/') && u.pathname.endsWith('.apk');
    } catch { return false; }
  };
  if (!release || typeof release.version !== 'string' || !/^\d+\.\d+\.\d+(?:-[a-z0-9]+(?:[.-][a-z0-9]+)*)?$/.test(release.version) || typeof release.commit !== 'string' || !/^[a-f0-9]{40}$/.test(release.commit) || !allowedBinary(release.apkUrl) || release.filename !== 'Blauncher_latest.1.0.apk' || !release.apkUrl.endsWith('/' + release.filename) || !/^[a-f0-9]{64}$/.test(release.sha256) || !Number.isSafeInteger(release.size) || release.size <= 0 || release.checksPassed !== true) {
    status.textContent = 'Release information could not be verified. Download is disabled.';
    setText('[data-size]', 'Unavailable');
    setText('#verification-summary', 'Release metadata unavailable. No verified APK is currently offered by this copy of the website.');
    document.querySelectorAll('.check-list li').forEach(el => { el.textContent = 'Verification unavailable'; });
    return;
  }
  setText('[data-version]', release.version.split('-')[0]);
  setText('[data-full-version]', release.version);
  setText('[data-size]', `${(release.size / 1000000).toFixed(1)} MB`);
  const date = new Date(release.publishedAt);
  setText('[data-date]', Number.isNaN(date.getTime()) ? 'See build log' : date.toLocaleDateString('en-GB', {year:'numeric', month:'short',day:'numeric',timeZone:'UTC'}));
  // Use the immutable release asset directly: no GitHub page, API rate-limit dependency,
  // serverless file-size limit, tracking or expensive proxying of a ~450 MB file.
  download.href = release.apkUrl;
  download.setAttribute('download', release.filename);
  download.removeAttribute('aria-disabled');
  status.textContent = 'Direct APK download · No sign-in required';
  if (typeof release.buildUrl === 'string' && /^https:\/\/github\.com\/zafranarif226gmail\/BLauncher\/actions\/runs\/\d+$/.test(release.buildUrl)) {
    document.getElementById('build-link').href = release.buildUrl;
  }
  setText('#verification-summary', `Built from commit ${release.commit.slice(0, 8)}. Automated build, regression tests, packaged video checks, signature verification and targeted navigation-linkage checks passed.`);
  setText('#checksum', release.sha256);
  const copy = document.getElementById('copy-checksum');
  copy.disabled = false;
  copy.addEventListener('click', async () => {
    try {
      if (!navigator.clipboard || !window.isSecureContext) throw new Error('Clipboard unavailable');
      await navigator.clipboard.writeText(release.sha256);
      copy.textContent = 'Copied ✓';
      document.getElementById('copy-status').textContent = 'SHA-256 checksum copied.';
    } catch {
      const selection = window.getSelection();
      const range = document.createRange();
      range.selectNodeContents(document.getElementById('checksum'));
      selection.removeAllRanges(); selection.addRange(range);
      copy.textContent = 'Select & copy below';
      document.getElementById('copy-status').textContent = 'Copy is unavailable. The checksum is selected for manual copying.';
    }
  });
  download.addEventListener('click', () => {
    status.textContent = 'Download requested. Check your browser’s Downloads list.';
  });
})();
