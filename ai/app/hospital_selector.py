from __future__ import annotations

from collections import defaultdict
from typing import Iterable

import psycopg2
from psycopg2.extras import RealDictCursor

from app.config import Settings
from app.models import (
    HospitalCandidate,
    HospitalRecommendation,
    TriageAnalysis,
    TriageRequest,
    TriageResponse,
)
from app.utils import clean_capabilities, haversine_km, normalize_blood_group, normalize_text


SPECIALIZATION_RESOURCE_MAP = {
    "cardiology": ("icu", "ventilator", "ambulance"),
    "neurology": ("icu", "ventilator", "ambulance"),
    "orthopedics": ("general bed", "ambulance"),
    "gynecology": ("general bed", "ambulance"),
    "pulmonology": ("oxygen cylinder", "ventilator", "icu"),
    "pediatrics": ("general bed", "icu", "ambulance"),
    "general medicine": ("general bed", "ambulance"),
}


class HospitalSelector:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings

    def select_best_hospital(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
    ) -> TriageResponse:
        hospitals = self._load_hospital_candidates()
        if not hospitals:
            raise ValueError("No hospitals found in PostgreSQL.")

        if analysis.severity == "critical":
            stabilization = self._select_stabilization_hospital(request, analysis, hospitals)
            transfer = self._select_transfer_hospital(
                request,
                analysis,
                hospitals,
                exclude_hospital_id=stabilization.id,
            ) or stabilization

            reason = (
                f"Critical {analysis.specialization} case routed nearest ALS/ICU stabilization center "
                f"({stabilization.name}, {haversine_km(request.userLat, request.userLng, stabilization.lat, stabilization.lng)} km away"
                f", {int(stabilization.resources.get('available_ambulances', 0))} ambulances ready"
                f", {int(stabilization.resources.get('icu', 0))} ICU beds)."
            )
            if transfer.id != stabilization.id:
                reason += f" Definitive specialty center identified: {transfer.name}."

            return TriageResponse(
                severity=analysis.severity,
                specialization=analysis.specialization,
                requiredCapabilities=analysis.required_capabilities,
                summary=analysis.summary,
                firstAidSteps=analysis.first_aid_steps,
                redFlags=analysis.red_flags,
                estimatedUrgencyScore=analysis.urgency_score,
                patientContextUsed=analysis.patient_context_used,
                routingReason=reason,
                stabilizationHospital=self._to_recommendation(request, analysis, stabilization),
                transferHospital=self._to_recommendation(request, analysis, transfer),
                recommendedHospital=self._to_recommendation(request, analysis, stabilization),
            )

        best = self._select_best_match(request, analysis, hospitals)
        dist = haversine_km(request.userLat, request.userLng, best.lat, best.lng)
        reason = (
            f"Matched {analysis.severity} {analysis.specialization} case to {best.name} "
            f"({dist} km away, {int(best.resources.get('available_ambulances', 0))} ambulances available)."
        )

        return TriageResponse(
            severity=analysis.severity,
            specialization=analysis.specialization,
            requiredCapabilities=analysis.required_capabilities,
            summary=analysis.summary,
            firstAidSteps=analysis.first_aid_steps,
            redFlags=analysis.red_flags,
            estimatedUrgencyScore=analysis.urgency_score,
            patientContextUsed=analysis.patient_context_used,
            routingReason=reason,
            recommendedHospital=self._to_recommendation(request, analysis, best),
        )

    def _load_hospital_candidates(self) -> list[HospitalCandidate]:
        base_rows = self._fetch_hospital_base_rows()
        specialties_by_hospital = self._fetch_doctor_specialties()
        blood_by_hospital = self._fetch_blood_by_hospital()

        hospitals: list[HospitalCandidate] = []
        for row in base_rows:
            hid = int(row["id"])
            icu_from_beds = int(row["icu_bed_free"] or 0)
            icu_from_res = int(row["res_icu_units"] or 0)
            gen_from_beds = int(row["general_bed_free"] or 0)
            gen_from_res = int(row["res_general_units"] or 0)
            avail_amb = int(row["available_ambulances"] or 0)
            total_amb = max(int(row["total_ambulances"] or 0), int(row["res_ambulance_units"] or 0))
            blood_map = blood_by_hospital.get(hid, {})

            resources = {
                "icu": float(max(icu_from_res, icu_from_beds)),
                "ventilator": float(row["res_ventilator_units"] or 0),
                "oxygen cylinder": float(row["res_oxygen_units"] or 0),
                "general bed": float(max(gen_from_res, gen_from_beds)),
                "available_ambulances": float(avail_amb),
                "ambulance": float(avail_amb if total_amb > 0 else row["res_ambulance_units"] or 0),
                "blood units": float(sum(blood_map.values())),
                "active emergencies": float(row["active_emergencies"] or 0),
                "pending transfers": float(row["pending_transfers"] or 0),
            }

            capabilities = clean_capabilities(
                self._derive_capabilities(
                    row["name"],
                    resources,
                    specialties_by_hospital.get(hid, []),
                )
            )

            hospitals.append(
                HospitalCandidate(
                    id=hid,
                    name=row["name"],
                    phone=row["phone"],
                    email=row["email"],
                    address=row["address"],
                    lat=float(row["lat"] or 0),
                    lng=float(row["lng"] or 0),
                    capabilities=capabilities,
                    resources=resources,
                    blood_groups=blood_map,
                )
            )

        return hospitals

    def _fetch_hospital_base_rows(self) -> list[dict]:
        query = """
            SELECT
                h.id,
                h.name,
                h.phone,
                h.email,
                h.address,
                h.lat,
                h.lng,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'ICU_BED'), 0) AS res_icu_units,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'VENTILATOR'), 0) AS res_ventilator_units,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'OXYGEN_CYLINDER'), 0) AS res_oxygen_units,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'GENERAL_BED'), 0) AS res_general_units,
                COALESCE((SELECT MAX(r.units) FROM resource r WHERE r.hospital_id = h.id AND r.name = 'AMBULANCE'), 0) AS res_ambulance_units,
                COALESCE((SELECT COUNT(*) FROM bed b JOIN ward w ON w.id = b.ward_id WHERE b.hospital_id = h.id AND b.patient_id IS NULL AND LOWER(COALESCE(w.type, '')) LIKE '%icu%'), 0) AS icu_bed_free,
                COALESCE((SELECT COUNT(*) FROM bed b LEFT JOIN ward w ON w.id = b.ward_id WHERE b.hospital_id = h.id AND b.patient_id IS NULL AND LOWER(COALESCE(w.type, '')) NOT LIKE '%icu%'), 0) AS general_bed_free,
                COALESCE((SELECT COUNT(*) FROM ambulance a WHERE a.hospital_id = h.id AND UPPER(COALESCE(a.status, '')) = 'AVAILABLE'), 0) AS available_ambulances,
                COALESCE((SELECT COUNT(*) FROM ambulance a WHERE a.hospital_id = h.id), 0) AS total_ambulances,
                COALESCE((SELECT COUNT(*) FROM feature_emergency fe WHERE (fe.created_by_id = h.id OR fe.accepted_by_id = h.id) AND UPPER(COALESCE(fe.status, '')) IN ('PENDING', 'ACCEPTED')), 0)
                  + COALESCE((SELECT COUNT(*) FROM hospital_user_emergency hue WHERE hue.hospital_id = h.id AND COALESCE(hue.active, true) = true AND LOWER(COALESCE(hue.emergency_status, '')) <> 'completed'), 0) AS active_emergencies,
                COALESCE((SELECT COUNT(*) FROM feature_transfer ft WHERE ft.from_hospital_id = h.id AND UPPER(COALESCE(ft.status, '')) = 'PENDING'), 0) AS pending_transfers
            FROM hospital h
            ORDER BY h.id
        """
        with self._connect() as connection:
            with connection.cursor(cursor_factory=RealDictCursor) as cursor:
                cursor.execute(query)
                return list(cursor.fetchall())

    def _fetch_blood_by_hospital(self) -> dict[int, dict[str, int]]:
        query = "SELECT hospital_id, blood_group, COALESCE(units, 0) AS units FROM blood_stock"
        result: dict[int, dict[str, int]] = defaultdict(dict)
        try:
            with self._connect() as connection:
                with connection.cursor(cursor_factory=RealDictCursor) as cursor:
                    cursor.execute(query)
                    for row in cursor.fetchall():
                        hid = row["hospital_id"]
                        group = normalize_blood_group(row["blood_group"])
                        if hid and group:
                            result[int(hid)][group] = result[int(hid)].get(group, 0) + int(row["units"] or 0)
        except psycopg2.Error:
            pass
        return result

    def _fetch_doctor_specialties(self) -> dict[int, list[str]]:
        query = """
            SELECT hospital_id, department, specialization
            FROM doctor
            WHERE hospital_id IS NOT NULL
              AND UPPER(COALESCE(status, 'ACTIVE')) <> 'INACTIVE'
        """
        try:
            with self._connect() as connection:
                with connection.cursor(cursor_factory=RealDictCursor) as cursor:
                    cursor.execute(query)
                    specialties_by_hospital: dict[int, list[str]] = defaultdict(list)
                    for row in cursor.fetchall():
                        hid = int(row["hospital_id"])
                        if row["department"]:
                            specialties_by_hospital[hid].append(str(row["department"]))
                        values = row["specialization"] or []
                        if isinstance(values, str):
                            values = [values]
                        for value in values:
                            specialties_by_hospital[hid].append(str(value))
                    return specialties_by_hospital
        except psycopg2.Error:
            return {}

    def _derive_capabilities(
        self,
        hospital_name: str,
        resources: dict[str, float],
        doctor_specialties: Iterable[str],
    ) -> list[str]:
        capabilities = ["general medicine", "emergency"]
        capabilities.extend(doctor_specialties)

        if resources.get("icu", 0) > 0:
            capabilities.append("icu")
        if resources.get("ventilator", 0) > 0:
            capabilities.append("critical care")
        if resources.get("available_ambulances", 0) > 0 or resources.get("ambulance", 0) > 0:
            capabilities.append("ambulance")
        if resources.get("oxygen cylinder", 0) > 0:
            capabilities.append("pulmonology")
        if resources.get("blood units", 0) > 0:
            capabilities.append("blood_bank")

        normalized_name = normalize_text(hospital_name)
        if any(token in normalized_name for token in ("apollo", "medanta", "care", "bombay")):
            capabilities.extend(["cardiology", "neurology"])
        if any(token in normalized_name for token in ("government", "myh", "trauma")):
            capabilities.append("trauma")
        if any(token in normalized_name for token in ("choithram", "shalby", "index")):
            capabilities.append("orthopedics")

        return capabilities

    def _select_stabilization_hospital(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
        hospitals: list[HospitalCandidate],
    ) -> HospitalCandidate:
        capable = [
            h for h in hospitals
            if h.resources.get("available_ambulances", 0) > 0
            and (h.resources.get("icu", 0) > 0 or h.resources.get("ventilator", 0) > 0)
        ]
        if not capable:
            capable = [h for h in hospitals if h.resources.get("icu", 0) > 0 or h.resources.get("ambulance", 0) > 0]
        candidates = capable or hospitals

        return min(
            candidates,
            key=lambda h: (
                haversine_km(request.userLat, request.userLng, h.lat, h.lng)
                - (1.5 if analysis.specialization in set(h.capabilities) else 0.0)
                - (1.0 if analysis.blood_required and h.blood_groups.get(analysis.blood_required, 0) > 0 else 0.0)
                + (h.resources.get("active emergencies", 0) * 0.4),
                -self._stabilization_capacity(h),
            ),
        )

    def _select_transfer_hospital(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
        hospitals: list[HospitalCandidate],
        exclude_hospital_id: int | None,
    ) -> HospitalCandidate | None:
        candidates = [h for h in hospitals if h.id != exclude_hospital_id]
        if not candidates:
            return None

        return max(
            candidates,
            key=lambda h: self._composite_match_score(request, analysis, h),
        )

    def _select_best_match(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
        hospitals: list[HospitalCandidate],
    ) -> HospitalCandidate:
        return max(
            hospitals,
            key=lambda h: self._composite_match_score(request, analysis, h),
        )

    def _composite_match_score(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
        hospital: HospitalCandidate,
    ) -> float:
        dist_km = haversine_km(request.userLat, request.userLng, hospital.lat, hospital.lng)
        spec_score = self._specialization_score(hospital, analysis)
        res_score = self._resource_match_score(hospital, analysis)
        blood_bonus = 0.0
        if analysis.blood_required:
            units = hospital.blood_groups.get(analysis.blood_required, 0)
            blood_bonus = 4.0 if units >= 5 else (2.0 if units > 0 else -2.0)
        amb_bonus = 3.0 if hospital.resources.get("available_ambulances", 0) > 0 else -5.0
        load_penalty = hospital.resources.get("active emergencies", 0) * 0.75
        distance_penalty = dist_km * (1.2 if analysis.severity == "critical" else 1.5)
        return (spec_score * 3.0) + (res_score * 0.25) + blood_bonus + amb_bonus - load_penalty - distance_penalty

    def _specialization_score(self, hospital: HospitalCandidate, analysis: TriageAnalysis) -> float:
        capabilities = set(clean_capabilities(hospital.capabilities))
        score = 0.0
        if analysis.specialization in capabilities:
            score += 6.0
        required = set(clean_capabilities(analysis.required_capabilities))
        score += float(len(capabilities.intersection(required))) * 2.0
        if analysis.severity == "critical" and "icu" in capabilities:
            score += 2.0
        return score

    def _resource_match_score(self, hospital: HospitalCandidate, analysis: TriageAnalysis) -> float:
        resource_names = SPECIALIZATION_RESOURCE_MAP.get(analysis.specialization, ("general bed", "ambulance"))
        score = sum(min(hospital.resources.get(name, 0.0), 20.0) for name in resource_names)
        if analysis.severity == "critical":
            score += min(hospital.resources.get("icu", 0.0), 20.0) * 1.2
            score += min(hospital.resources.get("ventilator", 0.0), 20.0) * 1.0
        return score

    def _stabilization_capacity(self, hospital: HospitalCandidate) -> float:
        return (
            hospital.resources.get("icu", 0.0) * 2.0
            + hospital.resources.get("ventilator", 0.0) * 1.5
            + hospital.resources.get("available_ambulances", 0.0) * 1.5
        )

    def _to_recommendation(
        self,
        request: TriageRequest,
        analysis: TriageAnalysis,
        hospital: HospitalCandidate,
    ) -> HospitalRecommendation:
        matched = sorted(
            cap for cap in set(hospital.capabilities)
            if cap == analysis.specialization or cap in set(analysis.required_capabilities)
        )
        return HospitalRecommendation(
            id=hospital.id,
            name=hospital.name,
            phone=hospital.phone,
            email=hospital.email,
            address=hospital.address,
            lat=hospital.lat,
            lng=hospital.lng,
            distanceKm=haversine_km(request.userLat, request.userLng, hospital.lat, hospital.lng),
            availableAmbulances=int(hospital.resources.get("available_ambulances", 0)),
            icuBeds=int(hospital.resources.get("icu", 0)),
            matchedSpecialties=matched,
        )

    def _connect(self):
        return psycopg2.connect(**self.settings.database_connection_kwargs())
