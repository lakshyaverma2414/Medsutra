from __future__ import annotations

from app.models import TriageAnalysis, TriageRequest
from app.ollama_client import OllamaClient
from app.utils import (
    clean_capabilities,
    contains_any,
    higher_severity,
    infer_severity,
    infer_specialization,
    normalize_blood_group,
    normalize_text,
    safe_json_loads,
)


class TriageEngine:
    def __init__(self, ollama_client: OllamaClient) -> None:
        self.ollama_client = ollama_client

    def analyze_request(self, request: TriageRequest) -> TriageAnalysis:
        baseline = self._rule_based_analysis(request)
        prompt = self._build_prompt(request, baseline)

        try:
            raw_response = self.ollama_client.generate(
                prompt,
                format_json=True,
                num_predict=260,
                timeout=12,
            )
            parsed = safe_json_loads(raw_response)
            if parsed:
                return self._merge_with_baseline(parsed, baseline, request)
        except Exception:
            pass

        return baseline

    def _build_prompt(self, request: TriageRequest, baseline: TriageAnalysis) -> str:
        patient_details = [
            f"Age: {request.patientAge}",
            f"Gender: {request.patientGender or 'Not specified'}",
            f"Blood group: {request.bloodGroup or 'Unknown'}",
            f"Allergies: {request.allergies or 'None reported'}",
            f"Medical history / existing conditions: {request.medicalHistory or request.existingConditions or 'None reported'}",
            f"Consciousness: {request.consciousness or 'Not specified'}",
            f"Breathing: {request.breathingStatus or 'Not specified'}",
            f"Vitals: HR={request.heartRate or 'N/A'} bpm, SpO2={request.spo2 or 'N/A'}%, SBP={request.systolicBp or 'N/A'} mmHg, Temp={request.temperatureC or 'N/A'} C",
        ]
        return f"""
You are a clinical emergency triage assistant. Assess the patient carefully based on symptoms AND patient details.
Return ONLY valid JSON matching this exact schema:
{{
  "severity": "low|moderate|critical",
  "specialization": "cardiology|neurology|orthopedics|gynecology|pulmonology|pediatrics|general medicine",
  "required_capabilities": ["emergency", "icu"],
  "summary": "1-2 concise sentences tailored to the patient's age, history, allergies, and symptoms",
  "first_aid_steps": ["3 patient/bystander-safe steps while waiting for ambulance (do NOT suggest IV lines or invasive procedures)"]
}}

Emergency type: {request.emergencyType}
Symptoms description: {request.description}
Patient details:
{chr(10).join('- ' + item for item in patient_details)}
Clinical guardrail baseline: severity={baseline.severity}, specialization={baseline.specialization}, red_flags={baseline.red_flags}
""".strip()

    def _merge_with_baseline(
        self,
        payload: dict,
        baseline: TriageAnalysis,
        request: TriageRequest,
    ) -> TriageAnalysis:
        candidate_severity = normalize_text(str(payload.get("severity") or baseline.severity))
        if candidate_severity not in {"low", "moderate", "critical"}:
            candidate_severity = baseline.severity
        # Safety guardrail: AI output cannot downgrade clinical red-flag severity.
        severity = higher_severity(candidate_severity, baseline.severity)

        candidate_spec = normalize_text(str(payload.get("specialization") or baseline.specialization))
        valid_specs = {
            "cardiology",
            "neurology",
            "orthopedics",
            "gynecology",
            "pulmonology",
            "pediatrics",
            "general medicine",
        }
        specialization = candidate_spec if candidate_spec in valid_specs else baseline.specialization
        if request.patientAge < 14 and specialization == "general medicine":
            specialization = "pediatrics"

        raw_caps = payload.get("required_capabilities")
        capabilities = list(baseline.required_capabilities)
        if isinstance(raw_caps, list):
            capabilities.extend(str(c) for c in raw_caps)
        if severity == "critical":
            capabilities.append("icu")
        capabilities.append("emergency")

        raw_steps = payload.get("first_aid_steps")
        first_aid_steps = (
            [str(step).strip() for step in raw_steps if str(step).strip()][:4]
            if isinstance(raw_steps, list)
            else []
        ) or baseline.first_aid_steps

        summary = str(payload.get("summary") or "").strip() or baseline.summary
        if request.allergies and "allerg" not in summary.lower():
            summary = f"{summary} Alert receiving team of allergy: {request.allergies}."

        urgency_score = baseline.urgency_score
        if severity == "critical" and urgency_score < 85:
            urgency_score = 88
        elif severity == "moderate" and urgency_score < 55:
            urgency_score = 60

        return TriageAnalysis(
            severity=severity,
            specialization=specialization,
            required_capabilities=clean_capabilities(capabilities),
            summary=summary,
            first_aid_steps=first_aid_steps,
            red_flags=baseline.red_flags,
            urgency_score=urgency_score,
            patient_context_used=baseline.patient_context_used,
            blood_required=baseline.blood_required,
        )

    def _rule_based_analysis(self, request: TriageRequest) -> TriageAnalysis:
        combined = f"{request.emergencyType} {request.description} {request.medicalHistory or ''} {request.existingConditions or ''}"
        severity = infer_severity(f"{request.emergencyType} {request.description}")
        specialization, capabilities = infer_specialization(combined)
        red_flags: list[str] = []
        urgency_score = {"low": 30, "moderate": 62, "critical": 86}[severity]

        patient_context_used = any(
            [
                request.patientName,
                request.patientGender,
                request.bloodGroup,
                request.allergies,
                request.medicalHistory,
                request.existingConditions,
                request.consciousness,
                request.breathingStatus,
                request.heartRate is not None,
                request.spo2 is not None,
                request.systolicBp is not None,
                request.temperatureC is not None,
            ]
        )

        # Patient-specific vital and consciousness rules
        consciousness = normalize_text(request.consciousness or "")
        breathing = normalize_text(request.breathingStatus or "")
        history = normalize_text(f"{request.medicalHistory or ''} {request.existingConditions or ''}")

        if consciousness in {"unresponsive", "unconscious"} or "not_breathing" in breathing or "not breathing" in breathing:
            severity = "critical"
            urgency_score = max(urgency_score, 96)
            red_flags.append("Unresponsive or absent breathing — immediate BLS/ALS intervention")
            capabilities.extend(["icu", "critical care"])
        elif consciousness == "drowsy" or "labored" in breathing or "difficulty" in breathing:
            severity = higher_severity(severity, "moderate")
            urgency_score = max(urgency_score, 74)
            red_flags.append("Altered alertness or labored breathing")
            capabilities.append("pulmonology")

        if request.spo2 is not None:
            if request.spo2 < 90:
                severity = "critical"
                urgency_score = max(urgency_score, 94)
                red_flags.append(f"Hypoxemia (SpO2 {request.spo2}%) — immediate oxygen & ventilator readiness")
                capabilities.extend(["icu", "critical care", "pulmonology"])
            elif request.spo2 < 94:
                severity = higher_severity(severity, "moderate")
                urgency_score = max(urgency_score, 72)
                red_flags.append(f"Low oxygen saturation (SpO2 {request.spo2}%)")

        if request.heartRate is not None and (request.heartRate < 45 or request.heartRate > 140):
            severity = "critical"
            urgency_score = max(urgency_score, 90)
            red_flags.append(f"Critical heart rate ({request.heartRate} bpm)")
            capabilities.append("icu")

        if request.systolicBp is not None and (request.systolicBp < 90 or request.systolicBp >= 200):
            severity = "critical"
            urgency_score = max(urgency_score, 90)
            red_flags.append(f"Critical blood pressure (SBP {request.systolicBp} mmHg)")
            capabilities.append("icu")

        if request.temperatureC is not None and request.temperatureC >= 40.0:
            severity = higher_severity(severity, "moderate")
            urgency_score = max(urgency_score, 72)
            red_flags.append(f"Hyperpyrexia ({request.temperatureC}°C)")

        # Age & history risk adjustments
        if request.patientAge >= 60 and contains_any(combined, ("chest", "breath", "dizzy", "stroke", "collapse")):
            severity = "critical"
            urgency_score = max(urgency_score, 91)
            red_flags.append(f"High-risk age ({request.patientAge}y) with cardiopulmonary/neurological presentation")

        if request.patientAge < 14:
            capabilities.append("pediatrics")
            if specialization == "general medicine":
                specialization = "pediatrics"
            if request.patientAge <= 2 and severity != "low":
                severity = "critical"
                urgency_score = max(urgency_score, 89)
                red_flags.append("Infant/toddler high-priority airway & fluid monitoring")

        if contains_any(history, ("cardiac", "heart", "hypertension", "coronary", "stent", "diabetes")) and contains_any(
            f"{request.emergencyType} {request.description}", ("chest", "breath", "dizzy", "collapse", "sweat")
        ):
            severity = "critical"
            specialization = "cardiology"
            urgency_score = max(urgency_score, 93)
            red_flags.append("Prior cardiac/metabolic history increases acute coronary risk")

        if contains_any(history, ("asthma", "copd")) and contains_any(f"{request.emergencyType} {request.description}", ("breath", "wheez", "allergic")):
            severity = higher_severity(severity, "critical")
            specialization = "pulmonology"
            red_flags.append("Airway disease history — high bronchospasm risk")

        blood_required = None
        if contains_any(f"{request.emergencyType} {request.description}", ("bleeding", "accident", "trauma", "hemorrhage")):
            blood_required = normalize_blood_group(request.bloodGroup) or "O-"
            capabilities.append("blood_bank")
            red_flags.append(f"Potential hemorrhage — reserve {blood_required} blood readiness")

        if request.allergies:
            red_flags.append(f"Documented allergies: {request.allergies}")

        if severity == "critical":
            capabilities.extend(["icu", "ambulance"])
        capabilities.append("emergency")

        first_aid_steps = self._build_first_aid_steps(request, specialization, severity)
        summary = self._build_summary(request, specialization, severity, red_flags)

        return TriageAnalysis(
            severity=severity,
            specialization=specialization,
            required_capabilities=clean_capabilities(capabilities),
            summary=summary,
            first_aid_steps=first_aid_steps,
            red_flags=red_flags,
            urgency_score=min(100, urgency_score),
            patient_context_used=patient_context_used,
            blood_required=blood_required,
        )

    def _build_summary(
        self,
        request: TriageRequest,
        specialization: str,
        severity: str,
        red_flags: list[str],
    ) -> str:
        subject = request.patientName or f"{request.patientAge}-year-old patient"
        parts = [
            f"Triaged {subject} ({request.patientAge}y{', ' + request.patientGender if request.patientGender else ''}) as {severity.upper()} {specialization} priority for {request.emergencyType}."
        ]
        if request.bloodGroup:
            parts.append(f"Blood group on record: {normalize_blood_group(request.bloodGroup)}.")
        if red_flags:
            parts.append(red_flags[0] + ".")
        return " ".join(parts)

    def _build_first_aid_steps(
        self,
        request: TriageRequest,
        specialization: str,
        severity: str,
    ) -> list[str]:
        steps: list[str] = []
        combined = normalize_text(f"{request.emergencyType} {request.description}")

        if contains_any(combined, ("chest", "cardiac", "heart")):
            steps.append("Keep patient seated upright and calm; loosen tight clothing and avoid physical exertion.")
            steps.append("Do NOT give food or excess fluids; share prior heart history or ECGs with paramedics.")
        elif contains_any(combined, ("bleed", "accident", "trauma")):
            steps.append("Apply firm, direct pressure to bleeding site with a clean cloth; do not remove soaked gauze.")
            steps.append("Keep head/neck aligned and avoid moving spine/injured limbs unless scene is unsafe.")
        elif contains_any(combined, ("breath", "asthma", "allergic")):
            steps.append("Position patient sitting upright leaning slightly forward to ease breathing.")
            steps.append("Keep prescribed rescue inhaler or epinephrine auto-injector ready if previously prescribed.")
        elif contains_any(combined, ("stroke", "seizure", "unconscious")):
            steps.append("Place on side in recovery position if unconscious and breathing; clear hazards nearby.")
            steps.append("Note exact symptom onset time for hospital stroke team; do not put anything in the mouth.")
        else:
            steps.append("Keep patient resting in a comfortable position and monitor alertness and breathing continuously.")

        if request.allergies:
            steps.append(f"Inform ambulance crew immediately about allergies ({request.allergies}) before medications are given.")
        elif severity == "critical":
            steps.append("Keep emergency phone accessible for paramedic callback and clear pathway for stretcher access.")
        return steps[:4]
