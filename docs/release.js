async function linkLatestApk() {
  const response = await fetch('https://api.github.com/repos/shikdershondhi/gym-days/releases/latest');
  if (!response.ok) return;
  const release = await response.json();
  const apk = release.assets.find(asset => asset.name === `gym-days-${release.tag_name}.apk`);
  if (!apk) return;
  document.getElementById('download').href = apk.browser_download_url;
  document.getElementById('release').textContent = release.tag_name;
}
linkLatestApk().catch(() => {
  // Keep the GitHub latest-release link available when the API is unreachable.
});
