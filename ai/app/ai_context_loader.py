from __future__ import annotations

from collections import defaultdict
from typing import Any, Optional

import psycopg2
from psycopg2.extras import RealDictCursor

from app.config import Settings
from app.utils import normalize_blood_group


class AIContextLoader:
    def __init__(self, settings: Settings, chat_memory_service=None) -> None:
        self.settings = settings
        self.chat_memory_service = chat_memory_service

    @staticmethod
    def parse_hospital_id(hospital_id: Any) -> int:
        try:
            parsed = int(str(hospital_id).strip())
            return parsed if parsed > 0 else 1
        except (TypeError, ValueError):
            return 1

    # ------------------------------------------------------------------
    # Hospital network
    # ------------------------------------------------------------------

    def load_hospital_network_data(self) -> dict[str, Any]:
        query = """
            SELECT
                h.id,
                h.name,
                h.phone,
                h.email,
                h.address,
                h.lat,
                h.lng,
                COALESCE((SELECT COUNT(*) FROM bed b WHERE b.hospital_id = h.id AND b.patient_id IS NULL), 0) AS available_beds,
                GREATEST(
                    COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'ICU_BED'), 0),
                    COALESCE((SELECT COUNT(*) FROM bed b JOIN ward w ON w.id = b.ward_id WHERE b.hospital_id = h.id AND b.patient_id IS NULL AND LOWER(COALESCE(w.type, '')) LIKE '%%icu%%'), 0)
                ) AS icu_beds,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'VENTILATOR'), 0) AS ventilators,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'OXYGEN_CYLINDER'), 0) AS oxygen_cylinders,
                COALESCE((SELECT COUNT(*) FROM ambulance a WHERE a.hospital_id = h.id AND UPPER(COALESCE(a.status, '')) = 'AVAILABLE'), 0) AS available_ambulances,
                COALESCE((SELECT COUNT(*) FROM ambulance a WHERE a.hospital_id = h.id), 0) AS ambulances,
                COALESCE((SELECT SUM(bs.units) FROM blood_stock bs WHERE bs.hospital_id = h.id), 0) AS blood_units,
                COALESCE((SELECT COUNT(*) FROM feature_emergency fe WHERE (fe.created_by_id = h.id OR fe.accepted_by_id = h.id) AND UPPER(COALESCE(fe.status, '')) IN ('PENDING', 'ACCEPTED')), 0)
                  + COALESCE((SELECT COUNT(*) FROM hospital_user_emergency hue WHERE hue.hospital_id = h.id AND COALESCE(hue.active, true) = true AND LOWER(COALESCE(hue.emergency_status, '')) <> 'completed'), 0) AS active_emergencies,
                COALESCE((SELECT COUNT(*) FROM feature_transfer ft WHERE ft.from_hospital_id = h.id AND UPPER(COALESCE(ft.status, '')) = 'PENDING'), 0) AS pending_transfers
            FROM hospital h
            ORDER BY h.id
        """
        hospitals = self._fetch_all(query)
        return {"hospitals": hospitals, "hospital_count": len(hospitals)}

    # ------------------------------------------------------------------
    # Single hospital context
    # ------------------------------------------------------------------

    def load_context_data(
        self,
        hospital_id: int | str,
        patient_id: Optional[int] = None,
    ) -> dict[str, Any]:
        hid = self.parse_hospital_id(hospital_id)
        hospital = self._fetch_one(
            """
            SELECT id, name, email, phone, address, lat, lng
            FROM hospital
            WHERE id = %s
            """,
            (hid,),
        )

        if hospital is None:
            return {
                "hospital": None,
                "resources": [],
                "blood_stock": {},
                "usable_batch_blood": {},
                "blood_network": [],
                "doctors": [],
                "patients": [],
                "selected_patient": None,
                "appointments": [],
                "emergencies": [],
                "user_emergencies": [],
                "transfers": [],
                "blood_network_transfers": [],
                "network_hospitals": [],
            }

        resources = self._load_resources(hid)
        blood_stock = self._load_blood_stock_map(hid)
        usable_batch_blood = self._load_usable_batch_blood(hid)
        blood_network = self._load_blood_network(hid)
        doctors = self._load_doctors(hid)
        patients = self._load_patients(hid)
        selected_patient = self._load_selected_patient(patient_id) if patient_id else None
        appointments = self._load_appointments(hid, patient_id)
        emergencies = self._load_emergencies(hid)
        user_emergencies = self._load_user_emergencies(hid)
        transfers = self._load_transfers(hid)
        blood_network_transfers = self._load_blood_network_transfers(hid)
        network_hospitals = self.load_hospital_network_data().get("hospitals", [])

        return {
            "hospital": hospital,
            "resources": resources,
            "blood_stock": blood_stock,
            "usable_batch_blood": usable_batch_blood,
            "blood_network": blood_network,
            "doctors": doctors,
            "patients": patients,
            "selected_patient": selected_patient,
            "appointments": appointments,
            "emergencies": emergencies,
            "user_emergencies": user_emergencies,
            "transfers": transfers,
            "blood_network_transfers": blood_network_transfers,
            "network_hospitals": network_hospitals,
        }

    def _load_resources(self, hospital_id: int) -> list[dict]:
        rows: list[dict] = []
        resource_rows = self._fetch_all(
            "SELECT name, COALESCE(units, 0) AS units FROM resource WHERE hospital_id = %s ORDER BY name",
            (hospital_id,),
        )
        res_map = {str(r["name"]).upper(): int(r["units"] or 0) for r in resource_rows}

        bed_stats = self._fetch_one(
            """
            SELECT
                COUNT(*) FILTER (WHERE b.patient_id IS NULL) AS free_beds,
                COUNT(*) AS total_beds,
                COUNT(*) FILTER (WHERE b.patient_id IS NULL AND LOWER(COALESCE(w.type, '')) LIKE '%%icu%%') AS free_icu_beds
            FROM bed b
            LEFT JOIN ward w ON w.id = b.ward_id
            WHERE b.hospital_id = %s
            """,
            (hospital_id,),
        ) or {}

        amb_stats = self._fetch_one(
            """
            SELECT
                COUNT(*) FILTER (WHERE UPPER(COALESCE(status, '')) = 'AVAILABLE') AS available_ambulances,
                COUNT(*) AS total_ambulances
            FROM ambulance
            WHERE hospital_id = %s
            """,
            (hospital_id,),
        ) or {}

        blood_total = sum(self._load_blood_stock_map(hospital_id).values())

        rows.extend([
            {"name": "ICU_BED", "units": res_map.get("ICU_BED", int(bed_stats.get("free_icu_beds") or 0))},
            {"name": "VENTILATOR", "units": res_map.get("VENTILATOR", 0)},
            {"name": "OXYGEN_CYLINDER", "units": res_map.get("OXYGEN_CYLINDER", 0)},
            {"name": "GENERAL_BED", "units": res_map.get("GENERAL_BED", int(bed_stats.get("free_beds") or 0))},
            {"name": "AVAILABLE_BEDS", "units": int(bed_stats.get("free_beds") or res_map.get("GENERAL_BED", 0))},
            {"name": "WARD_ICU_FREE", "units": int(bed_stats.get("free_icu_beds") or 0)},
            {"name": "AMBULANCE_AVAILABLE", "units": int(amb_stats.get("available_ambulances") or res_map.get("AMBULANCE", 0))},
            {"name": "AMBULANCE_TOTAL", "units": max(int(amb_stats.get("total_ambulances") or 0), res_map.get("AMBULANCE", 0))},
            {"name": "BLOOD_UNITS", "units": blood_total},
        ])
        return rows

    def get_resource_units(self, context: dict[str, Any], resource_name: str) -> int:
        normalized = resource_name.strip().lower()
        aliases = {
            "icu bed": "icu",
            "icu beds": "icu",
            "icu": "icu",
            "ventilator": "ventilator",
            "ventilators": "ventilator",
            "oxygen cylinder": "oxygen",
            "oxygen cylinders": "oxygen",
            "oxygen bed": "oxygen",
            "oxygen beds": "oxygen",
            "oxygen": "oxygen",
            "ambulance": "ambulance",
            "ambulances": "ambulance",
            "blood unit": "blood",
            "blood units": "blood",
            "blood": "blood",
            "available bed": "available_beds",
            "available beds": "available_beds",
            "general bed": "general_bed",
            "bed": "available_beds",
            "beds": "available_beds",
        }
        target = aliases.get(normalized, normalized)
        res_map = {str(r.get("name", "")).strip().upper(): int(r.get("units", 0) or 0) for r in context.get("resources", [])}

        if target == "icu":
            return res_map.get("ICU_BED", res_map.get("WARD_ICU_FREE", 0))
        if target == "ventilator":
            return res_map.get("VENTILATOR", 0)
        if target == "oxygen":
            return res_map.get("OXYGEN_CYLINDER", 0)
        if target == "ambulance":
            return res_map.get("AMBULANCE_AVAILABLE", res_map.get("AMBULANCE_TOTAL", 0))
        if target == "blood":
            return res_map.get("BLOOD_UNITS", 0)
        if target == "general_bed":
            return res_map.get("GENERAL_BED", res_map.get("AVAILABLE_BEDS", 0))
        if target == "available_beds":
            return res_map.get("AVAILABLE_BEDS", res_map.get("GENERAL_BED", 0))
        return 0

    def _load_blood_stock_map(self, hospital_id: int) -> dict[str, int]:
        rows = self._fetch_all(
            "SELECT blood_group, COALESCE(units, 0) AS units FROM blood_stock WHERE hospital_id = %s",
            (hospital_id,),
        )
        merged: dict[str, int] = defaultdict(int)
        for row in rows:
            canon = normalize_blood_group(row.get("blood_group"))
            if canon:
                merged[canon] += int(row.get("units") or 0)
        return dict(sorted(merged.items()))

    def _load_usable_batch_blood(self, hospital_id: int) -> dict[str, int]:
        try:
            rows = self._fetch_all(
                """
                SELECT blood_group, COALESCE(SUM(GREATEST(units_available - units_reserved, 0)), 0) AS units
                FROM blood_inventory_batch
                WHERE hospital_id = %s AND expiry_date > CURRENT_DATE
                GROUP BY blood_group
                """,
                (hospital_id,),
            )
            merged: dict[str, int] = defaultdict(int)
            for row in rows:
                canon = normalize_blood_group(row.get("blood_group"))
                if canon:
                    merged[canon] += int(row.get("units") or 0)
            return dict(sorted(merged.items()))
        except psycopg2.Error:
            return {}

    def _load_blood_network(self, hospital_id: int) -> list[dict]:
        rows = self._fetch_all(
            """
            SELECT h.id AS hospital_id, h.name AS hospital_name, h.phone, bs.blood_group, COALESCE(bs.units, 0) AS units
            FROM blood_stock bs
            JOIN hospital h ON h.id = bs.hospital_id
            WHERE bs.hospital_id <> %s AND COALESCE(bs.units, 0) > 0
            ORDER BY bs.units DESC, h.name
            """,
            (hospital_id,),
        )
        grouped: dict[tuple[int, str, str], int] = defaultdict(int)
        for r in rows:
            canon = normalize_blood_group(r.get("blood_group"))
            if canon:
                key = (int(r["hospital_id"]), str(r["hospital_name"]), canon)
                grouped[key] += int(r["units"] or 0)
        out = [
            {"hospital_id": k[0], "hospital_name": k[1], "blood_type": k[2], "units": v}
            for k, v in grouped.items()
        ]
        out.sort(key=lambda x: (-x["units"], x["hospital_name"]))
        return out[:24]

    def _load_doctors(self, hospital_id: int) -> list[dict]:
        try:
            return self._fetch_all(
                """
                SELECT id, name, department, specialization, consultation_fee, status
                FROM doctor
                WHERE hospital_id = %s
                ORDER BY id
                """,
                (hospital_id,),
            )
        except psycopg2.Error:
            return []

    def _load_patients(self, hospital_id: int) -> list[dict]:
        try:
            return self._fetch_all(
                """
                SELECT id, name, age, gender, blood_group, condition, allergies, medical_history
                FROM patient
                WHERE hospital_id = %s
                ORDER BY id DESC
                LIMIT 15
                """,
                (hospital_id,),
            )
        except psycopg2.Error:
            return []

    def _load_selected_patient(self, patient_id: int) -> dict | None:
        try:
            return self._fetch_one(
                """
                SELECT id, hospital_id, name, age, gender, blood_group, condition, allergies, medical_history
                FROM patient
                WHERE id = %s
                """,
                (patient_id,),
            )
        except psycopg2.Error:
            return None

    def _load_appointments(self, hospital_id: int, patient_id: Optional[int] = None) -> list[dict]:
        try:
            if patient_id:
                return self._fetch_all(
                    """
                    SELECT a.id, a.appointment_date, a.appointment_time, a.status, a.reason, d.name AS doctor_name, h.name AS hospital_name
                    FROM appointment a
                    LEFT JOIN doctor d ON d.id = a.doctor_id
                    LEFT JOIN hospital h ON h.id = a.hospital_id
                    WHERE a.patient_id = %s
                    ORDER BY a.appointment_date DESC, a.appointment_time DESC
                    LIMIT 10
                    """,
                    (patient_id,),
                )
            return self._fetch_all(
                """
                SELECT a.id, a.appointment_date, a.appointment_time, a.status, a.reason, d.name AS doctor_name
                FROM appointment a
                LEFT JOIN doctor d ON d.id = a.doctor_id
                WHERE a.hospital_id = %s AND a.appointment_date >= CURRENT_DATE
                ORDER BY a.appointment_date ASC, a.appointment_time ASC
                LIMIT 15
                """,
                (hospital_id,),
            )
        except psycopg2.Error:
            return []

    def _load_emergencies(self, hospital_id: int) -> list[dict]:
        return self._fetch_all(
            """
            SELECT id, type, priority, status, additional_info, created_by_id, accepted_by_id
            FROM feature_emergency
            WHERE (created_by_id = %s OR accepted_by_id = %s)
              AND UPPER(COALESCE(status, '')) <> 'RESOLVED'
            ORDER BY CASE UPPER(COALESCE(priority, ''))
                WHEN 'CRITICAL' THEN 1 WHEN 'HIGH' THEN 2 WHEN 'MEDIUM' THEN 3 ELSE 4 END, created_at DESC
            """,
            (hospital_id, hospital_id),
        )

    def _load_user_emergencies(self, hospital_id: int) -> list[dict]:
        try:
            return self._fetch_all(
                """
                SELECT id, emergency_type, description, patient_age, emergency_status, active, ambulance_id
                FROM hospital_user_emergency
                WHERE hospital_id = %s AND COALESCE(active, true) = true
                ORDER BY created_at DESC
                LIMIT 10
                """,
                (hospital_id,),
            )
        except psycopg2.Error:
            return []

    def get_active_emergency_count(self, context: dict[str, Any]) -> int:
        inter = sum(1 for e in context.get("emergencies", []) if str(e.get("status", "")).strip().upper() != "RESOLVED")
        public = sum(1 for e in context.get("user_emergencies", []) if e.get("active") is not False and str(e.get("emergency_status", "")).lower() != "completed")
        return inter + public

    def get_critical_emergency_count(self, context: dict[str, Any]) -> int:
        return sum(
            1
            for e in context.get("emergencies", [])
            if str(e.get("status", "")).strip().upper() != "RESOLVED"
            and str(e.get("priority", "")).strip().upper() == "CRITICAL"
        )

    def _load_transfers(self, hospital_id: int) -> list[dict]:
        return self._fetch_all(
            """
            SELECT id, patient_id, from_hospital_id, to_hospital_id, status, progress
            FROM feature_transfer
            WHERE from_hospital_id = %s OR to_hospital_id = %s
            ORDER BY created_at DESC
            LIMIT 10
            """,
            (hospital_id, hospital_id),
        )

    def get_pending_transfer_count(self, context: dict[str, Any]) -> int:
        return sum(1 for t in context.get("transfers", []) if str(t.get("status", "")).strip().upper() == "PENDING")

    def get_critical_patient_count(self, context: dict[str, Any]) -> int:
        return sum(
            1
            for p in context.get("patients", [])
            if any(k in str(p.get("condition", "")).upper() for k in ("CRITICAL", "ICU", "EMERGENCY", "SEVERE"))
        )

    def _load_blood_network_transfers(self, hospital_id: int) -> list[dict]:
        return self._fetch_all(
            """
            SELECT id, blood_group AS blood_type, units, status, progress
            FROM feature_blood_network_transfer
            WHERE from_hospital_id = %s OR to_hospital_id = %s
            ORDER BY created_at DESC
            LIMIT 10
            """,
            (hospital_id, hospital_id),
        )

    # ------------------------------------------------------------------
    # Context formatting
    # ------------------------------------------------------------------

    def format_context_for_llm(self, context: dict[str, Any]) -> str:
        hospital = context.get("hospital") or {}
        resources = context.get("resources", [])
        blood_stock = context.get("blood_stock", {})
        usable_batches = context.get("usable_batch_blood", {})
        blood_network = context.get("blood_network", [])
        doctors = context.get("doctors", [])
        patients = context.get("patients", [])
        selected_patient = context.get("selected_patient")
        appointments = context.get("appointments", [])
        emergencies = context.get("emergencies", [])
        user_emergencies = context.get("user_emergencies", [])
        transfers = context.get("transfers", [])
        network_hospitals = context.get("network_hospitals", [])

        lines = [
            "=== SELECTED HOSPITAL ===",
            f"ID: {hospital.get('id', 'N/A')} | Name: {hospital.get('name', 'N/A')} | Phone: {hospital.get('phone', 'N/A')} | Address: {hospital.get('address', 'N/A')}",
            "",
            "=== HOSPITAL RESOURCES ===",
        ]
        for r in resources:
            lines.append(f"- {r.get('name')}: {r.get('units')}")

        lines.append("")
        lines.append("=== HOSPITAL BLOOD STOCK (OPERATIONAL LEDGER) ===")
        if blood_stock:
            lines.append(", ".join(f"{g}: {u} units" for g, u in blood_stock.items()))
        else:
            lines.append("No blood stock ledger rows.")
        if usable_batches:
            lines.append("Valid non-expired blood bank batches: " + ", ".join(f"{g}: {u} units" for g, u in usable_batches.items()))

        lines.append("")
        lines.append("=== EXTERNAL NETWORK BLOOD STOCK (TOP UNITS) ===")
        for item in blood_network[:12]:
            lines.append(f"- {item.get('hospital_name')}: {item.get('blood_type')} = {item.get('units')} units")

        lines.append("")
        lines.append("=== HOSPITAL DOCTORS ===")
        if doctors:
            for d in doctors[:15]:
                specs = ", ".join(d.get("specialization") or []) if isinstance(d.get("specialization"), list) else str(d.get("specialization") or "")
                lines.append(f"- {d.get('name')} ({d.get('department')}; {specs}; Fee: INR {d.get('consultation_fee')}; Status: {d.get('status')})")
        else:
            lines.append("No doctor records.")

        if selected_patient:
            lines.append("")
            lines.append("=== SIGNED-IN PATIENT PROFILE ===")
            lines.append(
                f"Name: {selected_patient.get('name')} | Age: {selected_patient.get('age')} | Gender: {selected_patient.get('gender')} | Blood: {normalize_blood_group(selected_patient.get('blood_group')) or 'Unknown'} | Allergies: {selected_patient.get('allergies') or 'None'} | Medical History: {selected_patient.get('medical_history') or 'None'} | Condition: {selected_patient.get('condition') or 'Routine'}"
            )

        if appointments:
            lines.append("")
            lines.append("=== APPOINTMENTS ===")
            for a in appointments[:8]:
                lines.append(f"- #{a.get('id')} {a.get('appointment_date')} {a.get('appointment_time')} with {a.get('doctor_name') or 'Doctor'} ({a.get('status')})")

        lines.append("")
        lines.append(f"=== ACTIVE EMERGENCIES (Inter-hospital: {len(emergencies)}, Public SOS: {len(user_emergencies)}) ===")
        for e in emergencies[:6]:
            lines.append(f"- Hospital Emergency #{e.get('id')}: Type={e.get('type')}, Priority={e.get('priority')}, Status={e.get('status')}")
        for ue in user_emergencies[:6]:
            lines.append(f"- Public SOS #{ue.get('id')}: Type={ue.get('emergency_type')}, Age={ue.get('patient_age')}, Status={ue.get('emergency_status')}")

        lines.append("")
        lines.append("=== TRANSFERS ===")
        for t in transfers[:6]:
            lines.append(f"- Transfer #{t.get('id')}: Patient={t.get('patient_id')}, From={t.get('from_hospital_id')} -> To={t.get('to_hospital_id')}, Status={t.get('status')}")

        lines.append("")
        lines.append("=== MEDSUTRA HOSPITAL NETWORK SUMMARY ===")
        for nh in network_hospitals:
            lines.append(
                f"- Hospital #{nh.get('id')} {nh.get('name')}: ICU={nh.get('icu_beds')}, Vent={nh.get('ventilators')}, FreeBeds={nh.get('available_beds')}, ReadyAmb={nh.get('available_ambulances')}, Blood={nh.get('blood_units')}"
            )

        if patients and not selected_patient:
            lines.append("")
            lines.append(f"=== RECENT HOSPITAL PATIENTS ({len(patients)} shown) ===")
            for p in patients[:6]:
                lines.append(f"- Patient #{p.get('id')}: Age={p.get('age')}, Blood={normalize_blood_group(p.get('blood_group')) or 'N/A'}, Condition={p.get('condition') or 'Stable'}")

        return "\n".join(lines)

    def sync_hospital_ai_context(self, hospital_id: int | str) -> None:
        return None

    def save_message(self, session_key: str, role: str, message: str) -> None:
        if self.chat_memory_service is not None:
            try:
                self.chat_memory_service.add_message(str(session_key), role, message)
            except Exception:
                pass

    def get_history_text(self, session_key: str) -> str:
        if self.chat_memory_service is not None:
            try:
                return self.chat_memory_service.get_conversation_context(str(session_key))
            except Exception:
                pass
        return ""

    def _connect(self):
        return psycopg2.connect(**self.settings.database_connection_kwargs())

    def _fetch_all(self, query: str, params: tuple | None = None) -> list[dict]:
        with self._connect() as connection:
            with connection.cursor(cursor_factory=RealDictCursor) as cursor:
                cursor.execute(query, params or ())
                return [dict(r) for r in cursor.fetchall()]

    def _fetch_one(self, query: str, params: tuple | None = None) -> dict | None:
        with self._connect() as connection:
            with connection.cursor(cursor_factory=RealDictCursor) as cursor:
                cursor.execute(query, params or ())
                row = cursor.fetchone()
                return dict(row) if row else None
