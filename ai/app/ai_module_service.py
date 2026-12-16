from __future__ import annotations

import re
from typing import Optional

from app.ai_context_loader import AIContextLoader
from app.models import EmergencyAnalysisDTO, ForecastDTO, ResourceAnalysisDTO
from app.ollama_client import OllamaClient
from app.utils import (
    contains_any,
    infer_severity,
    infer_specialization,
    normalize_blood_group,
    normalize_text,
)


class AIChatService:
    def __init__(self, context_loader: AIContextLoader, ollama_client: OllamaClient) -> None:
        self.context_loader = context_loader
        self.ollama_client = ollama_client

    def chat(
        self,
        hospital_id: str,
        user_message: str,
        jwt_token: str = "",
        patient_id: Optional[int] = None,
        session_id: Optional[str] = None,
    ) -> tuple[str, str]:
        hid = self.context_loader.parse_hospital_id(hospital_id)
        session_key = session_id or (f"patient:{patient_id}:h:{hid}" if patient_id else f"hospital:{hid}")

        try:
            context = self.context_loader.load_context_data(hid, patient_id=patient_id)
            if not context.get("hospital"):
                return f"Hospital #{hid} was not found in MedSutra.", "error"

            resource_analysis = self.get_resource_analysis(hid, context=context)
            emergency_analysis = self.get_emergency_analysis(hid, context=context)
            forecast = self.get_forecast(hid, context=context)
            intent = self._detect_intent(user_message)
            history_text = self.context_loader.get_history_text(session_key)

            # For clinical symptom triage questions, compute structured patient-aware triage guidance first.
            symptom_guidance = self._build_symptom_guidance(user_message, context) if intent == "symptom_triage" else ""

            system_prompt = self._build_system_prompt(
                self.context_loader.format_context_for_llm(context),
                resource_analysis,
                emergency_analysis,
                forecast,
                intent=intent,
                history_text=history_text,
                symptom_guidance=symptom_guidance,
            )

            self.context_loader.save_message(session_key, "user", user_message)

            ai_response = ""
            try:
                ai_response = self.ollama_client.generate(
                    f"{system_prompt}\n\nUser Question: {user_message}\n\nVerified Answer:",
                    num_predict=320,
                    timeout=18,
                ).strip()
            except Exception:
                ai_response = ""

            if not ai_response or self._looks_ungrounded(ai_response, context, intent):
                ai_response = self._build_grounded_reply(
                    user_message,
                    context,
                    resource_analysis,
                    emergency_analysis,
                    forecast,
                    intent=intent,
                    symptom_guidance=symptom_guidance,
                )

            self.context_loader.save_message(session_key, "assistant", ai_response)
            return ai_response, intent
        except Exception as exc:
            return f"Unable to process MedSutra AI request right now ({exc}).", "error"

    def get_resource_analysis(self, hospital_id: str | int, context: dict | None = None) -> ResourceAnalysisDTO:
        ctx = context if context is not None else self.context_loader.load_context_data(hospital_id)
        icu_beds = self.context_loader.get_resource_units(ctx, "ICU Bed")
        ventilators = self.context_loader.get_resource_units(ctx, "Ventilator")
        oxygen_beds = self.context_loader.get_resource_units(ctx, "Oxygen Cylinder")

        if icu_beds <= 2 or ventilators <= 1:
            capacity_status = "CRITICAL"
            recommendation = "Escalate capacity planning immediately and prepare inter-hospital support."
        elif icu_beds <= 5 or ventilators <= 3 or oxygen_beds <= 5:
            capacity_status = "MODERATE"
            recommendation = "Monitor ICU, ventilator, and oxygen cylinder levels closely during the next shift."
        else:
            capacity_status = "STABLE"
            recommendation = "Current critical-care resource levels are healthy; continue routine monitoring."

        return ResourceAnalysisDTO(
            icuBeds=icu_beds,
            ventilators=ventilators,
            oxygenBeds=oxygen_beds,
            capacityStatus=capacity_status,
            recommendation=recommendation,
        )

    def get_emergency_analysis(self, hospital_id: str | int, context: dict | None = None) -> EmergencyAnalysisDTO:
        ctx = context if context is not None else self.context_loader.load_context_data(hospital_id)
        active_emergencies = self.context_loader.get_active_emergency_count(ctx)
        critical_cases = self.context_loader.get_critical_emergency_count(ctx)

        if critical_cases > 0:
            recommendation = "Allocate ICU-ready staff and ambulance support to the critical queue immediately."
        elif active_emergencies > 0:
            recommendation = "Keep emergency triage active and confirm ambulance dispatch status."
        else:
            recommendation = "Emergency load is stable; no immediate escalation is required."

        return EmergencyAnalysisDTO(
            activeEmergencies=active_emergencies,
            criticalCases=critical_cases,
            recommendation=recommendation,
        )

    def get_forecast(self, hospital_id: str | int, context: dict | None = None) -> ForecastDTO:
        ctx = context if context is not None else self.context_loader.load_context_data(hospital_id)
        available_icu = self.context_loader.get_resource_units(ctx, "ICU Bed")
        active_emergencies = self.context_loader.get_active_emergency_count(ctx)
        pending_transfers = self.context_loader.get_pending_transfer_count(ctx)
        critical_patients = self.context_loader.get_critical_patient_count(ctx)
        predicted_demand = active_emergencies + pending_transfers + critical_patients

        if predicted_demand <= available_icu:
            risk_level = "LOW"
            recommendation = "Current ICU availability looks manageable; continue routine monitoring."
        elif predicted_demand <= available_icu + 2:
            risk_level = "MEDIUM"
            recommendation = "Monitor ICU admissions closely and keep one transfer pathway ready."
        else:
            risk_level = "HIGH"
            recommendation = "Request additional ICU beds from nearby hospitals and pre-alert transfer teams."

        return ForecastDTO(
            availableICU=available_icu,
            activeEmergencies=active_emergencies,
            pendingTransfers=pending_transfers,
            criticalPatients=critical_patients,
            predictedDemand=predicted_demand,
            riskLevel=risk_level,
            recommendation=recommendation,
        )

    def get_network_status(self) -> str:
        hospitals = self.context_loader.load_hospital_network_data().get("hospitals", [])
        if not hospitals:
            return "No hospitals available in the network."
        lines = ["=== MedSutra Hospital Network Status ===", f"Total Hospitals: {len(hospitals)}", ""]
        for h in hospitals:
            lines.append(
                f"- {h.get('name')} (#{h.get('id')}): ICU={h.get('icu_beds', 0)}, Vent={h.get('ventilators', 0)}, Oxygen={h.get('oxygen_cylinders', 0)}, FreeBeds={h.get('available_beds', 0)}, ReadyAmb={h.get('available_ambulances', 0)}, Blood={h.get('blood_units', 0)}, Emergencies={h.get('active_emergencies', 0)}"
            )
        return "\n".join(lines)

    def get_hospital_status(self, hospital_id: str) -> str:
        context = self.context_loader.load_context_data(hospital_id)
        return self.context_loader.format_context_for_llm(context)

    def _detect_intent(self, message: str) -> str:
        m = normalize_text(message)
        if contains_any(m, ("blood", "a+", "a-", "b+", "b-", "ab+", "ab-", "o+", "o-", "donor", "platelet", "plasma")):
            return "blood"
        if contains_any(m, ("doctor", "specialist", "cardiolog", "neurolog", "orthoped", "pulmonolog", "pediatric", "gynecolog", "opd", "appointment", "consultation")):
            return "doctors_appointments"
        if contains_any(m, ("emergency", "ambulance", "sos", "dispatch")):
            return "emergency"
        if contains_any(m, ("icu", "ventilator", "oxygen", "resource", "bed", "capacity", "forecast", "hospital", "network")):
            return "resources"
        if contains_any(m, ("pain", "fever", "cough", "bleed", "dizzy", "vomit", "nausea", "breath", "headache", "chest", "fracture", "burn", "symptom", "unconscious", "allergy", "stroke", "seizure")):
            return "symptom_triage"
        return "general"

    def _build_symptom_guidance(self, user_message: str, context: dict) -> str:
        severity = infer_severity(user_message)
        specialization, _ = infer_specialization(user_message)
        patient = context.get("selected_patient") or {}
        if patient:
            age = int(patient.get("age") or 35)
            if age >= 60 and contains_any(user_message, ("chest", "breath", "dizzy", "stroke")):
                severity = "critical"
            if age < 14 and specialization == "general medicine":
                specialization = "pediatrics"

        hospitals = context.get("network_hospitals", [])
        matching_doctors = [
            d for d in context.get("doctors", [])
            if specialization in normalize_text(f"{d.get('department', '')} {d.get('specialization', '')}")
        ]
        hospital_name = (context.get("hospital") or {}).get("name", "nearest MedSutra hospital")

        parts = [f"Symptom Triage Assessment: Severity={severity.upper()}, Recommended Department={specialization.title()}."]
        if patient:
            parts.append(
                f"Patient Profile Considered: {patient.get('name')} ({patient.get('age')}y, Blood {normalize_blood_group(patient.get('blood_group')) or 'Unknown'}, Allergies: {patient.get('allergies') or 'None'}, History: {patient.get('medical_history') or 'None'})."
            )
        if severity == "critical":
            parts.append("ACTION: Seek immediate emergency care or submit the MedSutra Emergency Form (/emergency/form) for rapid ambulance dispatch.")
        else:
            parts.append(f"ACTION: Consult a {specialization.title()} specialist at {hospital_name} via /patient/appointments, or seek ER if symptoms worsen.")
        if matching_doctors:
            doc_str = ", ".join(f"{d.get('name')} ({d.get('department')})" for d in matching_doctors[:3])
            parts.append(f"Available specialists at {hospital_name}: {doc_str}.")
        elif hospitals:
            ready = [h.get("name") for h in hospitals if int(h.get("icu_beds") or 0) > 0][:3]
            if ready:
                parts.append(f"ICU-ready network hospitals: {', '.join(ready)}.")
        return " ".join(parts)

    def _build_system_prompt(
        self,
        hospital_context: str,
        resource_analysis: ResourceAnalysisDTO,
        emergency_analysis: EmergencyAnalysisDTO,
        forecast: ForecastDTO,
        *,
        intent: str,
        history_text: str,
        symptom_guidance: str,
    ) -> str:
        history_block = f"\nRecent conversation:\n{history_text}\n" if history_text else ""
        symptom_block = f"\nClinical Triage Pre-Check:\n{symptom_guidance}\n" if symptom_guidance else ""
        return f"""
You are MedSutra AI Assistant for hospital operations and patient guidance.
STRICT GROUNDING RULES:
1. Quote ONLY exact counts, hospital names, blood units, doctor names, and emergency/appointment statuses from VERIFIED LIVE DATA below. Never invent numbers or doctor names.
2. Notice the difference between blood stock ledger totals and valid non-expired batches if both appear.
3. For medical symptoms, provide MedSutra hospital triage guidance: state urgency/severity, recommended medical department, matching MedSutra doctors/hospitals from VERIFIED LIVE DATA, and whether to book an appointment (/patient/appointments) or request an ambulance (/emergency/form). Do NOT refuse with generic 'I cannot provide medical advice' disclaimers; give safe triage & navigation guidance.
4. Answer concisely (3-6 bullet points or a tight summary directly answering the user's question).
{history_block}{symptom_block}
VERIFIED LIVE DATA:
{hospital_context}

COMPUTED METRICS:
- ICU Beds: {resource_analysis.icuBeds} | Ventilators: {resource_analysis.ventilators} | Oxygen Cylinders: {resource_analysis.oxygenBeds} | Capacity Status: {resource_analysis.capacityStatus}
- Active Emergencies: {emergency_analysis.activeEmergencies} | Critical Inter-Hospital Emergencies: {emergency_analysis.criticalCases}
- Forecast ICU Demand: {forecast.predictedDemand} vs {forecast.availableICU} ICU Beds (Risk: {forecast.riskLevel})
""".strip()

    @staticmethod
    def _looks_ungrounded(reply: str, context: dict, intent: str) -> bool:
        if len(reply.strip()) < 12:
            return True
        lower = reply.lower()
        # Catch common hallucinated disclaimers or refusals when MedSutra guidance/data exists
        if any(phrase in lower for phrase in ("can't provide medical advice", "cannot provide medical advice", "cannot diagnose", "not able to provide medical")):
            return True
        if intent == "blood" and "no access" in lower:
            return True
        if intent == "resources" and "0 ventilator" in lower and any(
            str(r.get("name", "")).upper() == "VENTILATOR" and int(r.get("units", 0) or 0) > 0
            for r in context.get("resources", [])
        ):
            return True
        return False

    def _build_grounded_reply(
        self,
        user_message: str,
        context: dict,
        resource_analysis: ResourceAnalysisDTO,
        emergency_analysis: EmergencyAnalysisDTO,
        forecast: ForecastDTO,
        *,
        intent: str,
        symptom_guidance: str,
    ) -> str:
        hospital = context.get("hospital") or {}
        hospital_name = str(hospital.get("name") or "the selected hospital")

        if intent == "symptom_triage" and symptom_guidance:
            return symptom_guidance

        if intent == "blood":
            blood_stock = context.get("blood_stock") or {}
            usable_batches = context.get("usable_batch_blood") or {}
            asked_group = self._extract_blood_group(user_message)
            if asked_group:
                ledger_units = blood_stock.get(asked_group, 0)
                batch_units = usable_batches.get(asked_group, 0)
                network_matches = [
                    f"{item['hospital_name']} ({item['units']} units)"
                    for item in context.get("network_hospitals_blood", context.get("blood_network", []))
                    if item.get("blood_type") == asked_group and int(item.get("units") or 0) > 0
                ][:4]
                net_text = ", ".join(network_matches) if network_matches else "none listed in network"
                return (
                    f"{hospital_name} — {asked_group} stock: {ledger_units} units on blood stock ledger"
                    + (f" ({batch_units} units in non-expired blood-bank batches)." if usable_batches else ".")
                    + f" Network availability for {asked_group}: {net_text}."
                )

            stock_summary = ", ".join(f"{g}: {u}" for g, u in blood_stock.items()) or "No stock rows recorded"
            batch_summary = ", ".join(f"{g}: {u}" for g, u in usable_batches.items() if u > 0)
            reply = f"{hospital_name} blood stock ledger: {stock_summary}."
            if usable_batches:
                reply += f" Non-expired blood-bank batches: {batch_summary or '0 usable units (seeded batches expired)'}."
            return reply

        if intent == "doctors_appointments":
            doctors = context.get("doctors") or []
            appointments = context.get("appointments") or []
            matched = [
                f"{d.get('name')} ({d.get('department')}, ₹{d.get('consultation_fee')})"
                for d in doctors[:6]
            ]
            doc_summary = ", ".join(matched) if matched else "No doctors listed"
            return (
                f"{hospital_name} doctors: {doc_summary}. "
                f"Recorded appointments in current view: {len(appointments)}."
            )

        if intent == "emergency":
            amb_avail = self.context_loader.get_resource_units(context, "Ambulance")
            return (
                f"{hospital_name}: {emergency_analysis.activeEmergencies} active emergencies "
                f"({emergency_analysis.criticalCases} critical inter-hospital), {amb_avail} ready ambulances. "
                f"{emergency_analysis.recommendation} Forecast risk: {forecast.riskLevel}."
            )

        if intent == "resources":
            free_beds = self.context_loader.get_resource_units(context, "Available Beds")
            amb_avail = self.context_loader.get_resource_units(context, "Ambulance")
            return (
                f"{hospital_name} resources ({resource_analysis.capacityStatus}): "
                f"{resource_analysis.icuBeds} ICU beds, {resource_analysis.ventilators} ventilators, "
                f"{resource_analysis.oxygenBeds} oxygen cylinders, {free_beds} free ward beds, {amb_avail} ready ambulances. "
                f"{forecast.recommendation}"
            )

        free_beds = self.context_loader.get_resource_units(context, "Available Beds")
        blood_total = sum((context.get("blood_stock") or {}).values())
        return (
            f"{hospital_name} overview — Capacity: {resource_analysis.capacityStatus} "
            f"(ICU: {resource_analysis.icuBeds}, Ventilators: {resource_analysis.ventilators}, Oxygen: {resource_analysis.oxygenBeds}, Free Beds: {free_beds}), "
            f"Blood ledger: {blood_total} units, Active emergencies: {emergency_analysis.activeEmergencies}, "
            f"Doctors on roster: {len(context.get('doctors') or [])}."
        )

    @staticmethod
    def _extract_blood_group(message: str) -> Optional[str]:
        match = re.search(r"\b(AB|A|B|O)\s*([+-]|POSITIVE|NEGATIVE|PLUS|MINUS)\b", message, re.IGNORECASE)
        if not match:
            return None
        token = f"{match.group(1)}_{match.group(2)}" if len(match.group(2)) > 1 else f"{match.group(1)}{match.group(2)}"
        return normalize_blood_group(token)
