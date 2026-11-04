import json
import os
from datetime import date, datetime
from decimal import Decimal
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

import psycopg
from dotenv import load_dotenv
from psycopg.rows import dict_row

# Loads the .env file from the project root (one folder above backend/)
load_dotenv(os.path.join(os.path.dirname(__file__), "..", ".env"))

HOST = os.getenv("HOST", "127.0.0.1")
PORT = int(os.getenv("PORT", "8000"))
DATABASE_URL = os.getenv("DATABASE_URL")
if not DATABASE_URL:
	raise SystemExit("DATABASE_URL is not set. Copy .env.example to .env and fill it in.")


def get_connection():
	# "with get_connection() as conn" commits on success, rolls back on error, then closes
	return psycopg.connect(DATABASE_URL, row_factory=dict_row, connect_timeout=10)


def initialize_database():
	with get_connection() as connection:
		connection.execute(
			"""
			CREATE TABLE IF NOT EXISTS payroll_records (
				id SERIAL PRIMARY KEY,
				username TEXT NOT NULL,
				role TEXT NOT NULL,
				payroll_date DATE NOT NULL,
				gross_salary NUMERIC(12, 2) NOT NULL,
				age INTEGER NOT NULL,
				children INTEGER NOT NULL,
				voluntary_pension_percent NUMERIC(5, 2) NOT NULL,
				deductions NUMERIC(12, 2) NOT NULL,
				net_salary NUMERIC(12, 2) NOT NULL,
				created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
			)
			"""
		)


def calculate_payroll(payload):
	required_fields = (
		"username",
		"role",
		"abrechnungsdatum",
		"monatslohn",
		"alter",
		"anzahlKinder",
	)
	missing_fields = [field for field in required_fields if field not in payload]
	if missing_fields:
		raise ValueError(f"Missing fields: {', '.join(missing_fields)}")

	username = str(payload["username"]).strip()
	role = str(payload["role"]).strip()
	payroll_date = str(payload["abrechnungsdatum"]).strip()
	gross_salary = float(payload["monatslohn"])
	age = int(payload["alter"])
	children = int(payload["anzahlKinder"])
	voluntary_pension_percent = float(payload.get("freiwilligePK", 0))

	if not username or role not in {"arbeitnehmer", "arbeitgeber"}:
		raise ValueError("username and a valid role are required")
	try:
		date.fromisoformat(payroll_date)
	except ValueError as error:
		raise ValueError("abrechnungsdatum must use YYYY-MM-DD") from error
	if gross_salary <= 0 or age <= 0 or children < 0:
		raise ValueError("salary and age must be positive; children cannot be negative")
	if not 0 <= voluntary_pension_percent <= 15:
		raise ValueError("freiwilligePK must be between 0 and 15")

	social_insurance = gross_salary * 0.053
	unemployment_insurance = gross_salary * 0.011
	pension_rate = 0 if age < 25 else 0.07 if age <= 34 else 0.10 if age <= 44 else 0.15 if age <= 54 else 0.18 if age <= 65 else 0
	pension_contribution = gross_salary * (pension_rate + voluntary_pension_percent / 100)
	child_allowance = children * 200
	deductions = social_insurance + unemployment_insurance + pension_contribution
	net_salary = gross_salary - deductions + child_allowance

	return {
		"username": username,
		"role": role,
		"abrechnungsdatum": payroll_date,
		"monatslohn": round(gross_salary, 2),
		"alter": age,
		"anzahlKinder": children,
		"freiwilligePK": voluntary_pension_percent,
		"abzuege": round(deductions, 2),
		"kinderzulagen": round(child_allowance, 2),
		"nettolohn": round(net_salary, 2),
		"abzuegeDetails": {
			"ahv_iv_eo": round(social_insurance, 2),
			"arbeitslosenversicherung": round(unemployment_insurance, 2),
			"pensionskasse": round(pension_contribution, 2),
		},
	}


def json_default(value):
	if isinstance(value, Decimal):
		return float(value)
	if isinstance(value, (date, datetime)):
		return value.isoformat()
	raise TypeError(f"Cannot serialize {type(value).__name__}")


class PayrollHandler(BaseHTTPRequestHandler):
	def send_json(self, status, payload):
		response = json.dumps(payload, ensure_ascii=False, default=json_default).encode("utf-8")
		self.send_response(status)
		self.send_header("Content-Type", "application/json; charset=utf-8")
		self.send_header("Content-Length", str(len(response)))
		self.send_header("Access-Control-Allow-Origin", "*")
		self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
		self.send_header("Access-Control-Allow-Headers", "Content-Type")
		self.end_headers()
		self.wfile.write(response)

	def do_OPTIONS(self):
		self.send_json(HTTPStatus.NO_CONTENT, {})

	def do_GET(self):
		parsed_url = urlparse(self.path)
		if parsed_url.path == "/api/health":
			try:
				with get_connection() as connection:
					connection.execute("SELECT 1")
				self.send_json(HTTPStatus.OK, {"status": "ok", "database": "connected"})
			except psycopg.Error as error:
				self.send_json(HTTPStatus.SERVICE_UNAVAILABLE, {"status": "error", "database": str(error)})
			return
		if parsed_url.path == "/api/payroll":
			username = parse_qs(parsed_url.query).get("username", [None])[0]
			if not username:
				self.send_json(HTTPStatus.BAD_REQUEST, {"error": "username is required"})
				return
			try:
				with get_connection() as connection:
					rows = connection.execute(
						"SELECT * FROM payroll_records WHERE username = %s ORDER BY payroll_date DESC, id DESC",
						(username,),
					).fetchall()
			except psycopg.Error as error:
				print(f"Database error: {error}")
				self.send_json(HTTPStatus.INTERNAL_SERVER_ERROR, {"error": "database error"})
				return
			self.send_json(HTTPStatus.OK, rows)
			return
		self.send_json(HTTPStatus.NOT_FOUND, {"error": "route not found"})

	def do_POST(self):
		if self.path == "/api/payroll/calculate":
			try:
				payload = self.read_json()
				self.send_json(HTTPStatus.OK, calculate_payroll(payload))
			except (ValueError, TypeError, json.JSONDecodeError) as error:
				self.send_json(HTTPStatus.BAD_REQUEST, {"error": str(error)})
			return

		if self.path == "/api/payroll":
			try:
				payroll = calculate_payroll(self.read_json())
				with get_connection() as connection:
					cursor = connection.execute(
						"""
						INSERT INTO payroll_records
						(username, role, payroll_date, gross_salary, age, children,
						 voluntary_pension_percent, deductions, net_salary)
						VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s)
						RETURNING id
						""",
						(
							payroll["username"], payroll["role"], payroll["abrechnungsdatum"],
							payroll["monatslohn"], payroll["alter"], payroll["anzahlKinder"],
							payroll["freiwilligePK"], payroll["abzuege"], payroll["nettolohn"],
						),
					)
					payroll["id"] = cursor.fetchone()["id"]
				self.send_json(HTTPStatus.CREATED, payroll)
			except (ValueError, TypeError, json.JSONDecodeError) as error:
				self.send_json(HTTPStatus.BAD_REQUEST, {"error": str(error)})
			except psycopg.Error as error:
				print(f"Database error: {error}")
				self.send_json(HTTPStatus.INTERNAL_SERVER_ERROR, {"error": "database error"})
			return

		self.send_json(HTTPStatus.NOT_FOUND, {"error": "route not found"})

	def read_json(self):
		content_length = int(self.headers.get("Content-Length", 0))
		if content_length <= 0:
			raise ValueError("request body is required")
		return json.loads(self.rfile.read(content_length))

	def log_message(self, format_string, *args):
		print(f"{self.address_string()} - {format_string % args}")


if __name__ == "__main__":
	try:
		initialize_database()
	except psycopg.Error as error:
		raise SystemExit(f"Could not connect to the database. Check DATABASE_URL in .env.\n{error}")
	print("Connected to database, table payroll_records is ready")
	server = ThreadingHTTPServer((HOST, PORT), PayrollHandler)
	print(f"Payroll API running at http://{HOST}:{PORT}")
	try:
		server.serve_forever()
	except KeyboardInterrupt:
		print("\nStopping payroll API")
	finally:
		server.server_close()
