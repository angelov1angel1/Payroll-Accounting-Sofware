document.addEventListener("DOMContentLoaded", function () {
  const profilForm = document.getElementById("profilForm");
  const profilAnzeigen = document.getElementById("profilAnzeigen");
  const bearbeitenButton = document.getElementById("bearbeitenButton");
  const inputs = profilForm?.querySelectorAll("input");
  const anzeigenFelder = {
    vorname: document.getElementById("anzeigeVorname"),
    personalnummer: document.getElementById("anzeigePersonalnummer"),
    name: document.getElementById("anzeigeName"),
    wohnort: document.getElementById("anzeigeWohnort"),
    arbeit: document.getElementById("anzeigeArbeit"),
    arbeitsplatz: document.getElementById("anzeigeArbeitsplatz"),
  };

  function validateProfilInputs() {
    let isValid = true;

    inputs?.forEach((input) => {
      if (input.id === "personalnummer") {
        const value = parseInt(input.value, 10);
        if (isNaN(value) || value < 0) {
          input.classList.add("is-invalid");
          isValid = false;
          alert("Die Personalnummer muss 0 oder eine positive Zahl sein!");
        } else {
          input.classList.remove("is-invalid");
          input.classList.add("is-valid");
        }
      } else if (input.value.trim() === "") {
        input.classList.add("is-invalid");
        isValid = false;
      } else {
        input.classList.remove("is-invalid");
        input.classList.add("is-valid");
      }
    });

    return isValid;
  }

  // The logged-in user { id, username } from api.js.
  const user = getLoggedInUser();
  if (!user) {
    alert("Bitte loggen Sie sich ein, um Ihr Profil zu sehen.");
    window.redirectToLogin();
    return;
  }

  // The profile as the API sent it last (never contains the password).
  let profil = {};

  function profilAnzeigenModus() {
    for (const key in anzeigenFelder) {
      if (anzeigenFelder[key]) {
        anzeigenFelder[key].textContent = profil[key] || "Nicht angegeben";
      }
    }
    profilForm?.classList.add("d-none");
    profilAnzeigen?.classList.remove("d-none");
  }

  function profilBearbeitenModus() {
    inputs?.forEach((input) => {
      input.value = profil[input.id] || "";
      input.classList.remove("is-valid", "is-invalid");
    });
    profilForm?.classList.remove("d-none");
    profilAnzeigen?.classList.add("d-none");
  }

  async function ladeProfil() {
    try {
      profil = await Api.getProfile(user.id);
    } catch (error) {
      alert(fehlermeldung(error));
    }
    profilAnzeigenModus();
  }

  bearbeitenButton?.addEventListener("click", profilBearbeitenModus);

  profilForm?.addEventListener("submit", async function (event) {
    event.preventDefault();
    if (!validateProfilInputs()) {
      alert("Bitte füllen Sie alle Felder korrekt aus!");
      return;
    }

    const profileData = {};
    inputs?.forEach((input) => {
      profileData[input.id] = input.value;
    });

    try {
      profil = await Api.saveProfile(user.id, profileData);
    } catch (error) {
      alert(fehlermeldung(error));
      return;
    }

    alert("Profil gespeichert!");
    profilAnzeigenModus();
  });

  ladeProfil();
});
