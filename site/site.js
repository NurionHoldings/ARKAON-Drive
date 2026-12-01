const releaseNode = document.querySelector("#release");

function esc(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function render(release, failed) {
  if (!releaseNode) return;
  if (failed || !release) {
    releaseNode.innerHTML = '<p class="ready bad">버전 정보를 읽지 못했습니다</p><p class="notes">site/version.json 을 배포한 뒤 다시 확인해 주세요.</p>';
    return;
  }
  const ready = Boolean(release.apkReady);
  const held = release.distribution === "held";
  const badge = ready
    ? '<p class="ready">APK 다운로드 가능</p>'
    : held
      ? '<p class="ready wait">정식 배포 보류</p>'
      : '<p class="ready wait">APK 준비 중</p>';
  const action = ready
    ? `<p><a class="button" href="${esc(release.apkUrl)}">APK ${esc(release.versionName)} 받기</a></p>`
    : `<p class="notes">${esc(release.holdReason || "실기기 빌드가 올라오면 이 자리에서 받습니다.")}</p>`;
  releaseNode.innerHTML = `
    ${badge}
    <dl>
      <dt>버전</dt><dd>${esc(release.versionName)} (${esc(release.versionCode)})</dd>
      <dt>최소 Android</dt><dd>API ${esc(release.minSdk)}</dd>
      <dt>게시일</dt><dd>${esc(release.publishedAt)}</dd>
      <dt>검사값</dt><dd>${esc(release.sha256 || "아직 없음")}</dd>
    </dl>
    <p class="notes">${esc(release.notes || "")}</p>
    ${action}
  `;
}

fetch("./version.json", { cache: "no-store" })
  .then((response) => {
    if (!response.ok) throw new Error(String(response.status));
    return response.json();
  })
  .then((release) => render(release, false))
  .catch(() => render(null, true));
