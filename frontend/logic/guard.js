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

  // The user { id, username } is saved at login (auth.js). Take it from
  // sessionStorage, or from localStorage when a new tab opens.
  // Users saved before the API existed have no id, so they have to log in again.
  function readUser(storage) {
    try {
      const user = JSON.parse(storage.getItem("loggedInUser"));
      return user && user.id ? user : null;
    } catch (error) {
      return null;
    }
  }

  const user = readUser(sessionStorage) || readUser(localStorage);
  if (!user) {
    sessionStorage.removeItem("loggedInUser");
    localStorage.removeItem("loggedInUser");
    window.location.replace(AUTH_URL);
    return;
  }
  sessionStorage.setItem("loggedInUser", JSON.stringify(user));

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
