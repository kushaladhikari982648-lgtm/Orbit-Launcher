(() => {
  const button = document.getElementById('download-button');
  const version = document.getElementById('release-version');
  const date = document.getElementById('release-date');
  const status = document.getElementById('download-status');

  const setDownloadAvailable = (available, downloadUrl) => {
    button.classList.toggle('disabled', !available);
    button.setAttribute('aria-disabled', String(!available));
    if (available) button.href = downloadUrl;
    else button.removeAttribute('href');
  };

  fetch('release.json', { cache: 'no-store' })
    .then(response => {
      if (!response.ok) throw new Error('Release metadata is unavailable');
      return response.json();
    })
    .then(release => {
      if (release.download_url) {
        setDownloadAvailable(true, release.download_url);
        if (release.name || release.tag_name) {
          version.textContent = release.name || release.tag_name;
        }
        if (release.published_at) {
          const published = new Date(release.published_at);
          if (!Number.isNaN(published.getTime())) {
            date.textContent = published.toLocaleDateString();
          }
        }
        if (!release.apk_name) status.textContent = 'Android APK · latest published build';
        else if (release.full_runtime === false) status.textContent = release.apk_name + ' · separate runtime required';
        else status.textContent = release.apk_name + ' · full runtime included';
      } else {
        setDownloadAvailable(false);
        version.textContent = 'Not published yet';
        status.textContent = 'The download button will activate after the first APK release.';
      }
    })
    .catch(() => {
      setDownloadAvailable(false);
      status.textContent = 'Release details are unavailable. Please try again later.';
    });
})();
