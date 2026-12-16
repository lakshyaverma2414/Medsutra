import json
import math
import re
from typing import Any, Iterable, Optional


EARTH_RADIUS_KM = 6371.0

BLOOD_GROUP_ALIASES = {
    "A+": "A+",
    "A_POSITIVE": "A+",
    "A_PLUS": "A+",
    "A-": "A-",
    "A_NEGATIVE": "A-",
    "A_MINUS": "A-",
    "B+": "B+",
    "B_POSITIVE": "B+",
    "B_PLUS": "B+",
    "B-": "B-",
    "B_NEGATIVE": "B-",
    "B_MINUS": "B-",
    "AB+": "AB+",
    "AB_POSITIVE": "AB+",
    "AB_PLUS": "AB+",
    "AB-": "AB-",
    "AB_NEGATIVE": "AB-",
    "AB_MINUS": "AB-",
    "O+": "O+",
    "O_POSITIVE": "O+",
    "O_PLUS": "O+",
    "O-": "O-",
    "O_NEGATIVE": "O-",
    "O_MINUS": "O-",
}

SEVERITY_RANK = {"low": 1, "moderate": 2, "critical": 3}


def haversine_km(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    lat1_rad = math.radians(lat1)
    lng1_rad = math.radians(lng1)
    lat2_rad = math.radians(lat2)
    lng2_rad = math.radians(lng2)

    delta_lat = lat2_rad - lat1_rad
    delta_lng = lng2_rad - lng1_rad

    a = (
        math.sin(delta_lat / 2) ** 2
        + math.cos(lat1_rad) * math.cos(lat2_rad) * math.sin(delta_lng / 2) ** 2
    )
    c = 2 * math.atan2(math.sqrt(a), math.sqrt(1 - a))
    return round(EARTH_RADIUS_KM * c, 2)


def normalize_text(value: str) -> str:
    return re.sub(r"\s+", " ", (value or "").lower()).strip()


def normalize_blood_group(value: Optional[str]) -> Optional[str]:
    if not value:
        return None
    cleaned = re.sub(r"\s+", "", value.strip().upper())
    return BLOOD_GROUP_ALIASES.get(cleaned, value.strip().upper())


def contains_any(value: str, candidates: Iterable[str]) -> bool:
    normalized = normalize_text(value)
    return any(candidate in normalized for candidate in candidates)


def safe_json_loads(raw_text: str) -> Optional[dict[str, Any]]:
    if not raw_text:
        return None

    try:
        loaded = json.loads(raw_text)
        return loaded if isinstance(loaded, dict) else None
    except json.JSONDecodeError:
        pass

    match = re.search(r"\{.*\}", raw_text, re.DOTALL)
    if not match:
        return None

    try:
        loaded = json.loads(match.group(0))
        return loaded if isinstance(loaded, dict) else None
    except json.JSONDecodeError:
        return None


def infer_severity(text: str) -> str:
    critical_terms = (
        "unconscious", "unresponsive", "not breathing", "cardiac arrest",
        "severe bleeding", "bleeding heavily", "stroke", "seizure", "chest pain",
        "heart attack", "anaphylaxis", "critical", "collapse", "fainted",
        "allergic", "throat swelling", "choking", "cyanosis", "crushing",
    )
    moderate_terms = (
        "fracture", "shortness of breath", "difficulty breathing", "breathing",
        "high fever", "burn", "pregnant", "labor", "trauma", "accident",
        "vomiting", "dehydration", "infection", "bleeding", "dizziness",
    )

    normalized = normalize_text(text)
    if contains_any(normalized, critical_terms):
        return "critical"
    if contains_any(normalized, moderate_terms):
        return "moderate"
    return "low"


def infer_specialization(text: str) -> tuple[str, list[str]]:
    normalized = normalize_text(text)
    mapping = [
        (("cardiac", "heart", "chest pain", "chest-pain", "palpitation"), ("cardiology", ["cardiology", "icu", "emergency"])),
        (("stroke", "brain", "seizure", "neurology", "unconscious", "unresponsive", "paralysis", "slurred"), ("neurology", ["neurology", "icu", "emergency"])),
        (("fracture", "bone", "orthopedic", "trauma", "accident", "bleeding"), ("orthopedics", ["orthopedics", "trauma", "emergency"])),
        (("pregnant", "labor", "delivery", "gyne", "obstetric"), ("gynecology", ["gynecology", "emergency"])),
        (("breathing", "asthma", "lung", "oxygen", "allergic", "anaphylaxis", "wheezing"), ("pulmonology", ["pulmonology", "icu", "emergency"])),
        (("child", "infant", "pediatric", "baby"), ("pediatrics", ["pediatrics", "emergency"])),
    ]

    for keywords, result in mapping:
        if contains_any(normalized, keywords):
            return result

    return "general medicine", ["general medicine", "emergency"]


def clean_capabilities(capabilities: Iterable[str]) -> list[str]:
    return sorted({normalize_text(capability) for capability in capabilities if capability})


def higher_severity(first: str, second: str) -> str:
    return first if SEVERITY_RANK.get(first, 1) >= SEVERITY_RANK.get(second, 1) else second
