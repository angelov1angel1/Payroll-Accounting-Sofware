// Payslip pages: eingabe.html (form) and ausgabe.html (list).
// All calculations happen in the backend (Java), this file only checks the form,
// talks to the API (api.js) and shows what comes back.
document.addEventListener("DOMContentLoaded", function () {
  const form = document.getElementById("salaryForm");
  const resultContainer = document.getElementById("resultsContainer");

  const user = getLoggedInUser();
  if (!user) {
    alert("Bitte loggen Sie sich ein, um Ihre Lohnabrechnungen zu sehen.");
    window.redirectToLogin();
    return;
  }

  // The payslips on the page, exactly as the API sends them.
  let lohnabrechnungen = [];

  // ---------- eingabe.html: the form ----------

  // Shows the message under the field when ok is false, and returns ok.
  function check(id, ok, message) {
    document.getElementById(`${id}-error`).textContent = ok ? "" : message;
    return ok;
  }

  const checks = {
    monatslohn: (v) =>
      check(
        "monatslohn",
        parseFloat(v) > 0,
        "Bitte geben Sie einen gültigen Monatslohn grösser als 0 ein!",
      ),
    alter: (v) =>
      check(
        "alter",
        parseInt(v, 10) > 0,
        "Bitte geben Sie ein gültiges Alter grösser als 0 ein!",
      ),
    anzahlKinder: (v) =>
      check(
        "anzahlKinder",
        parseInt(v, 10) >= 0,
        "Bitte geben Sie eine gültige Anzahl der Kinder ein!",
      ),
    freiwilligePK: (v) =>
      check(
        "freiwilligePK",
        (parseFloat(v) || 0) >= 0 && (parseFloat(v) || 0) <= 15,
        "Bitte geben Sie einen Prozentsatz zwischen 0 und 15 für die freiwillige PK-Abgabe ein!",
      ),
    abrechnungsdatum: (v) =>
      check(
        "abrechnungsdatum",
        v !== "",
        "Bitte geben Sie ein gültiges Datum ein!",
      ),
  };

  // check each field while typing
  for (const id of Object.keys(checks)) {
    const input = document.getElementById(id);
    input?.addEventListener("input", () => checks[id](input.value));
  }

  form?.addEventListener("submit", async function (event) {
    event.preventDefault();
    const value = (id) => document.getElementById(id).value;

    // run every check, so all messages show at once
    const results = Object.keys(checks).map((id) => checks[id](value(id)));
    if (results.includes(false)) return;

    try {
      const saved = await Api.createPayslip(user.id, {
        rolle: value("role"),
        laDatum: value("abrechnungsdatum"),
        monatslohn: parseFloat(value("monatslohn")),
        alter: parseInt(value("alter"), 10),
        anzKinder: parseInt(value("anzahlKinder"), 10),
        freiwilligePk: parseFloat(value("freiwilligePK")) || 0,
      });
      lohnabrechnungen.push(saved);
    } catch (error) {
      alert(fehlermeldung(error));
      return;
    }

    form.reset();
    alert("Lohnabrechnung gespeichert!");
    if (resultContainer) render();
  });

  // ---------- ausgabe.html: the list ----------
  if (!resultContainer) return;

  let editMode = false;
  const chf = (betrag) => `${betrag.toFixed(2)} CHF`;

  // The rows of one payslip as [label, amount, explanation],
  // shared by the cards, the CSV and the PDF.
  function zeilen(data) {
    const rows = [
      [
        "Monatslohn",
        data.monatslohn,
        "Der feste Lohn, den der Mitarbeiter monatlich erhält.",
      ],
      [
        "Kinderzulagen",
        data.kinderzulagen,
        "250 CHF Zuschlag für jedes anspruchsberechtigte Kind des Mitarbeiters.",
      ],
      [
        "Bruttolohn",
        data.bruttolohn,
        "Die Summe aus Monatslohn und Kinderzulagen vor Abzügen.",
      ],
      [
        "AHV (5.3%)",
        data.ahv,
        "Abzug für die Alters- und Hinterlassenenversicherung.",
      ],
      ["ALV (1.1%)", data.alv, "Abzug für die Arbeitslosenversicherung."],
      [
        `PK (${data.pkProzent.toFixed(1)}%)`,
        data.pk,
        "Abzug für die Pensionskasse (berufliche Vorsorge).",
      ],
      [
        `Freiwillige PK-Abgabe (${data.freiwilligePk}%)`,
        data.freiwilligePkBetrag,
        "Zusätzliche freiwillige Abgabe für die Pensionskasse.",
      ],
    ];
    if (data.rolle === "arbeitgeber") {
      rows.push([
        "BU (0.5%)",
        data.bu,
        "Abzug für die Berufsunfallversicherung.",
      ]);
    }
    if (data.rolle === "arbeitnehmer") {
      rows.push([
        "NBU (0.5%)",
        data.nbu,
        "Abzug für die Nichtberufsunfallversicherung.",
      ]);
    }
    rows.push(["Abzüge", data.abzuege, "Die Summe aller Abzüge."]);
    rows.push([
      "Nettolohn",
      data.nettolohn,
      "Der verbleibende Betrag nach allen Abzügen.",
    ]);
    return rows;
  }

  function render() {
    if (lohnabrechnungen.length === 0) {
      resultContainer.innerHTML = "<p>Keine Lohnabrechnungen vorhanden.</p>";
      return;
    }
    resultContainer.innerHTML = lohnabrechnungen
      .map((data, index) => {
        const rows = zeilen(data)
          .map(([label, betrag, erklaerung]) =>
            label === "Nettolohn"
              ? `<tr><td><b>${label}</b></td><td><b>${chf(betrag)}</b></td><td>${erklaerung}</td></tr>`
              : `<tr><td>${label}</td><td>${chf(betrag)}</td><td>${erklaerung}</td></tr>`,
          )
          .join("");
        const action = editMode
          ? `<button class="btn btn-danger position-absolute bottom-0 end-0 m-3 delete-lohnabrechnung" data-index="${index}" aria-label="Lohnabrechnung vom ${data.laDatum} löschen">X</button>`
          : `<input type="checkbox" class="compare-checkbox" data-index="${index}" aria-label="Lohnabrechnung vom ${data.laDatum} vergleichen" />`;
        return `
          <div class="card mt-3 p-3 position-relative">
            <h5>Lohnabrechnung vom ${data.laDatum}</h5>
            <table class="table">
              <tr><td>Rolle</td><td>${data.rolle}</td></tr>
              <tr><td>Alter</td><td>${data.alter}</td></tr>
              ${rows}
            </table>
            ${action}
          </div>`;
      })
      .join("");
  }

  async function laden() {
    resultContainer.innerHTML = "<p>Lohnabrechnungen werden geladen...</p>";
    try {
      lohnabrechnungen = await Api.getPayslips(user.id);
    } catch (error) {
      alert(fehlermeldung(error));
    }
    render();
  }

  laden();

  const editModeBtn = document.getElementById("editMode");
  editModeBtn?.addEventListener("click", function () {
    editMode = !editMode;
    editModeBtn.textContent = editMode ? "Bearbeiten beenden" : "Bearbeiten";
    render();
  });

  resultContainer.addEventListener("click", async function (event) {
    if (!event.target.classList.contains("delete-lohnabrechnung")) return;
    const id = lohnabrechnungen[event.target.dataset.index]?.id;
    if (id === undefined) return;

    try {
      await Api.deletePayslip(id);
    } catch (error) {
      // 404 = it's already gone, so only remove it here too
      if (error.status !== 404) {
        alert(fehlermeldung(error));
        return;
      }
    }
    lohnabrechnungen = lohnabrechnungen.filter((data) => data.id !== id);
    render();
  });

  document
    .getElementById("clearData")
    ?.addEventListener("click", async function () {
      try {
        await Api.deleteAllPayslips(user.id);
      } catch (error) {
        alert(fehlermeldung(error));
        return;
      }
      lohnabrechnungen = [];
      render();
      alert("Alle Lohnabrechnungen wurden gelöscht!");
    });

  document
    .getElementById("compareButton")
    ?.addEventListener("click", function () {
      const selected = document.querySelectorAll(".compare-checkbox:checked");
      if (selected.length === 0) {
        alert("Bitte wählen Sie mindestens eine Lohnabrechnung aus!");
        return;
      }
      const table = document.getElementById("comparison-result");
      table.innerHTML =
        "<tr><th>Lohnabrechnung</th><th>Monat</th><th>Jahr</th><th>Betrag</th></tr>";
      selected.forEach((checkbox) => {
        const data = lohnabrechnungen[checkbox.dataset.index];
        const datum = new Date(data.laDatum);
        const row = document.createElement("tr");
        row.innerHTML = `
          <td>Lohnabrechnung vom ${data.laDatum}</td>
          <td>${datum.toLocaleString("de-DE", { month: "long" })}</td>
          <td>${datum.getFullYear()}</td>
          <td>${chf(data.nettolohn)}</td>`;
        table.appendChild(row);
      });
      document.getElementById("comparison-table").style.display = "block";
    });

  document
    .getElementById("resetButton")
    ?.addEventListener("click", function () {
      document
        .querySelectorAll(".compare-checkbox")
        .forEach((checkbox) => (checkbox.checked = false));
      document.getElementById("comparison-table").style.display = "none";
    });

  document.getElementById("exportCSV")?.addEventListener("click", function () {
    if (lohnabrechnungen.length === 0) {
      alert("Keine Lohnabrechnungen vorhanden, um als CSV zu exportieren!");
      return;
    }
    const rows = [];
    lohnabrechnungen.forEach((data) => {
      rows.push([`Lohnabrechnung vom ${data.laDatum}`, "betrag", "erklärung"]);
      rows.push(["Rolle", data.rolle, ""]);
      zeilen(data).forEach(([label, betrag, erklaerung]) =>
        rows.push([label, betrag.toFixed(2), erklaerung]),
      );
      rows.push(["", "", ""]);
    });
    const csv = "\uFEFF" + rows.map((row) => row.join(";")).join("\n");
    const link = document.createElement("a");
    link.setAttribute("href", encodeURI("data:text/csv;charset=utf-8," + csv));
    link.setAttribute("download", "lohnabrechnungen.csv");
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  });

  document.getElementById("exportPDF")?.addEventListener("click", function () {
    if (lohnabrechnungen.length === 0) {
      alert("Keine Lohnabrechnungen vorhanden, um als PDF zu exportieren!");
      return;
    }
    const doc = new window.jspdf.jsPDF();
    let y = 10;
    lohnabrechnungen.forEach((data) => {
      doc.text(`Lohnabrechnung vom ${data.laDatum}`, 10, y);
      doc.autoTable({
        head: [["Kategorie", "Betrag", "Erklärung"]],
        body: zeilen(data).map(([label, betrag, erklaerung]) => [
          label,
          chf(betrag),
          erklaerung,
        ]),
        startY: y + 10,
      });
      y = doc.previousAutoTable.finalY + 10;
    });
    doc.save("lohnabrechnungen.pdf");
  });
});
