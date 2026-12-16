from typing import Any, Dict, List, Optional
from pydantic import BaseModel, Field


class TriageRequest(BaseModel):
    emergencyType: str = Field(..., min_length=2)
    description: str = Field(..., min_length=3)
    patientAge: int = Field(default=35, ge=0, le=130)
    userLat: float
    userLng: float
    patientId: Optional[int] = None
    patientName: Optional[str] = None
    patientGender: Optional[str] = None
    bloodGroup: Optional[str] = None
    allergies: Optional[str] = None
    medicalHistory: Optional[str] = None
    existingConditions: Optional[str] = None
    consciousness: Optional[str] = None
    breathingStatus: Optional[str] = None
    heartRate: Optional[int] = Field(default=None, ge=0, le=300)
    spo2: Optional[int] = Field(default=None, ge=0, le=100)
    systolicBp: Optional[int] = Field(default=None, ge=0, le=350)
    temperatureC: Optional[float] = Field(default=None, ge=25.0, le=45.0)


class TriageAnalysis(BaseModel):
    severity: str
    specialization: str
    required_capabilities: List[str] = Field(default_factory=list)
    summary: str
    first_aid_steps: List[str] = Field(default_factory=list)
    red_flags: List[str] = Field(default_factory=list)
    urgency_score: int = 50
    patient_context_used: bool = False
    blood_required: Optional[str] = None


class HospitalCandidate(BaseModel):
    id: Optional[int] = None
    name: str
    phone: str
    email: str
    address: str
    lat: float
    lng: float
    capabilities: List[str] = Field(default_factory=list)
    resources: Dict[str, float] = Field(default_factory=dict)
    blood_groups: Dict[str, int] = Field(default_factory=dict)


class HospitalRecommendation(BaseModel):
    id: Optional[int] = None
    name: str
    phone: str
    email: str
    address: str
    lat: float
    lng: float
    distanceKm: Optional[float] = None
    availableAmbulances: Optional[int] = None
    icuBeds: Optional[int] = None
    matchedSpecialties: List[str] = Field(default_factory=list)


class TriageResponse(BaseModel):
    severity: str
    specialization: str
    requiredCapabilities: List[str] = Field(default_factory=list)
    summary: str = ""
    firstAidSteps: List[str] = Field(default_factory=list)
    redFlags: List[str] = Field(default_factory=list)
    estimatedUrgencyScore: int = 50
    patientContextUsed: bool = False
    routingReason: str = ""
    stabilizationHospital: Optional[HospitalRecommendation] = None
    transferHospital: Optional[HospitalRecommendation] = None
    recommendedHospital: Optional[HospitalRecommendation] = None


class ChatRequest(BaseModel):
    hospitalId: str = Field(default="1")
    message: str = Field(..., min_length=1)
    patientId: Optional[int] = None
    sessionId: Optional[str] = None


class ChatResponse(BaseModel):
    reply: str
    hospitalId: Optional[str] = None
    intent: Optional[str] = None


class ResourceAnalysisDTO(BaseModel):
    icuBeds: int
    ventilators: int
    oxygenBeds: int
    capacityStatus: str
    recommendation: str


class EmergencyAnalysisDTO(BaseModel):
    activeEmergencies: int
    criticalCases: int
    recommendation: str


class ForecastDTO(BaseModel):
    availableICU: int
    activeEmergencies: int
    pendingTransfers: int
    criticalPatients: int
    predictedDemand: int
    riskLevel: str
    recommendation: str


class ChatContextDTO(BaseModel):
    hospital: Dict[str, Any] = Field(default_factory=dict)
    resources: List[Dict[str, Any]] = Field(default_factory=list)
    bloodStock: Dict[str, Any] = Field(default_factory=dict)
    networkBlood: List[Dict[str, Any]] = Field(default_factory=list)
    patients: List[Dict[str, Any]] = Field(default_factory=list)
    emergencies: List[Dict[str, Any]] = Field(default_factory=list)
    transfers: List[Dict[str, Any]] = Field(default_factory=list)
    bloodTransfers: List[Dict[str, Any]] = Field(default_factory=list)
