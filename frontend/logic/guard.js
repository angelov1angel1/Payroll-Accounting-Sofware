// Shared login guard for all protected pages (index, eingabe, ausgabe, profil).
// Load it synchronously in <head> so the redirect happens before the page renders.
(function () {
  // Resolve the login page relative to this script (frontend/logic/guard.js),
  // so the path is correct no matter which folder the page sits in.
  const AUTH_URL = new URL("../pages/auth.html", document.currentScript.src)
    .href;

  window.redirectToLogin = function () {
    window.location.href = AUTH_URL;
  };

  // Copy the user from localStorage (set at login) into sessionStorage
  // first, then decide whether the visitor is logged in.
  if (!sessionStorage.getItem("loggedInUser")) {
    const localUser = JSON.parse(localStorage.getItem("loggedInUser"));
    if (localUser) {
      sessionStorage.setItem("loggedInUser", JSON.stringify(localUser));
    } else {
      window.location.replace(AUTH_URL);
      return;
    }
  }

  document.addEventListener("DOMContentLoaded", function () {
    document
      .getElementById("signOutButton")
      ?.addEventListener("click", function () {
        sessionStorage.removeItem("loggedInUser");
        localStorage.removeItem("loggedInUser");
        alert("Sie wurden erfolgreich abgemeldet.");
        window.redirectToLogin();
      });
  });
})();
