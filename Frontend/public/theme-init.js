// Runs before the app renders so the page never flashes the wrong theme.
// Same rule as src/shared/lib/theme.ts: each signed-in user has "blogai-theme:{userId}",
// guests use "blogai-theme". A separate file (not inline) so the CSP needs no script hash.
(function () {
  var theme = null;
  try {
    var auth = JSON.parse(localStorage.getItem("auth-storage") || "null");
    var userId = auth && auth.state && auth.state.user && auth.state.user.id;
    if (userId) theme = localStorage.getItem("blogai-theme:" + userId);
    if (!theme) theme = localStorage.getItem("blogai-theme");
  } catch (e) {
    theme = localStorage.getItem("blogai-theme");
  }
  theme = theme || "system";
  var prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
  if (theme === "dark" || (theme === "system" && prefersDark)) {
    document.documentElement.classList.add("dark");
  }
})();
