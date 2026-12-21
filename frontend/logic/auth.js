document.addEventListener("DOMContentLoaded", function () {
  const authForm = document.getElementById("authForm");
  const registerLink = document.getElementById("registerLink");

  authForm?.addEventListener("submit", async function (event) {
    event.preventDefault();

    const usernameInput = document.getElementById("username");
    const passwordInput = document.getElementById("password");
    const username = usernameInput.value;
    const password = passwordInput.value;

    if (username.length < 5) {
      alert("Der Benutzername muss mindestens 5 Zeichen lang sein.");
      return;
    }

    if (password.length < 5) {
      alert("Das Passwort muss mindestens 5 Zeichen lang sein.");
      return;
    }

    const isRegistration =
      document.querySelector("h1").textContent === "Registrierung";

    try {
      if (isRegistration) {
        await Api.register(username, password);
        alert("Registrierung erfolgreich! Bitte loggen Sie sich ein.");
        usernameInput.value = "";
        passwordInput.value = "";
        switchToLogin();
      } else {
        // remember id, username and the token, that's all the pages need
        const login = await Api.login(username, password);
        const user = {
          id: login.id,
          username: login.username,
          token: login.token,
        };
        localStorage.setItem("loggedInUser", JSON.stringify(user));
        sessionStorage.setItem("loggedInUser", JSON.stringify(user));
        alert("Login erfolgreich!");
        window.location.href = "../index.html";
      }
    } catch (error) {
      if (error.status === 409) {
        alert("Benutzername ist bereits vergeben.");
      } else if (error.status === 401) {
        alert("Ungültige Anmeldedaten.");
      } else if (error.status === 400) {
        alert("Bitte überprüfen Sie Benutzername und Passwort.");
      } else {
        alert(fehlermeldung(error));
      }
    }
  });

  registerLink?.addEventListener("click", function (event) {
    event.preventDefault();
    switchFormMode();
  });

  function switchFormMode() {
    const formTitle = document.querySelector("h1");
    const submitButton = authForm.querySelector("button");
    const usernameInput = document.getElementById("username");
    const passwordInput = document.getElementById("password");

    usernameInput.value = "";
    passwordInput.value = "";

    if (formTitle.textContent === "Login") {
      formTitle.textContent = "Registrierung";
      submitButton.textContent = "Registrieren";
      registerLink.textContent = "Zurück zum Login";
    } else {
      switchToLogin();
    }
  }

  function switchToLogin() {
    const formTitle = document.querySelector("h1");
    const submitButton = authForm.querySelector("button");
    const usernameInput = document.getElementById("username");
    const passwordInput = document.getElementById("password");

    usernameInput.value = "";
    passwordInput.value = "";

    formTitle.textContent = "Login";
    submitButton.textContent = "Einloggen";
    registerLink.textContent = "Jetzt registrieren";
  }
});
