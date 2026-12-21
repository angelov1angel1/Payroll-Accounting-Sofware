const API_BASE = "/backend";

class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function apiRequest(method, path, body) {
  const options = { method, headers: {} };
  const user = getLoggedInUser();
  if (user && user.token) {
    options.headers["Authorization"] = `Bearer ${user.token}`;
  }
  if (body !== undefined) {
    options.headers["Content-Type"] = "application/json";
    options.body = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(API_BASE + path, options);
  } catch (error) {
    throw new ApiError(0, "Der Server ist nicht erreichbar.");
  }

  // token missing or expired: log in again (not on the login page itself)
  if (response.status === 401 && !path.startsWith("/auth/")) {
    sessionStorage.removeItem("loggedInUser");
    localStorage.removeItem("loggedInUser");
    window.redirectToLogin();
  }
  if (!response.ok) {
    throw new ApiError(
      response.status,
      `Anfrage fehlgeschlagen (${response.status}).`,
    );
  }
  // 204 No Content has no body
  return response.status === 204 ? null : response.json();
}

const Api = {
  register: (username, password) =>
    apiRequest("POST", "/auth/register", { username, password }),
  login: (username, password) =>
    apiRequest("POST", "/auth/login", { username, password }),
  getProfile: (userId) => apiRequest("GET", `/users/${userId}`),
  saveProfile: (userId, profile) =>
    apiRequest("PUT", `/users/${userId}`, profile),
  getPayslips: (userId) => apiRequest("GET", `/users/${userId}/payslips`),
  createPayslip: (userId, payslip) =>
    apiRequest("POST", `/users/${userId}/payslips`, payslip),
  deletePayslip: (userId, payslipId) =>
    apiRequest("DELETE", `/users/${userId}/payslips/${payslipId}`),
  deleteAllPayslips: (userId) =>
    apiRequest("DELETE", `/users/${userId}/payslips`),
};

// The logged-in user { id, username, token }, saved at login (see auth.js and guard.js).
function getLoggedInUser() {
  for (const storage of [sessionStorage, localStorage]) {
    try {
      const user = JSON.parse(storage.getItem("loggedInUser"));
      if (user && user.id) return user;
    } catch (error) {
      // broken entry: treat it as not logged in
    }
  }
  return null;
}

// A short German message for alerts, based on the HTTP status.
function fehlermeldung(error) {
  if (error.status === 0) return "Der Server ist nicht erreichbar.";
  if (error.status === 400) return "Ungültige Eingabe.";
  if (error.status === 401)
    return "Sitzung abgelaufen. Bitte loggen Sie sich erneut ein.";
  if (error.status === 403) return "Kein Zugriff auf diese Daten.";
  if (error.status === 404) return "Daten nicht gefunden.";
  return `Unerwarteter Fehler (${error.status || error.message}).`;
}
