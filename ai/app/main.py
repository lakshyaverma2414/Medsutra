from fastapi import FastAPI, Header, Query
from fastapi.middleware.cors import CORSMiddleware
from app.ai_context_loader import AIContextLoader
from app.ai_module_service import AIChatService
from app.chat_memory import ChatMemoryService
from app.config import settings
from app.hospital_selector import HospitalSelector
from app.models import (
    ChatRequest,
    ChatResponse,
    EmergencyAnalysisDTO,
    ForecastDTO,
    ResourceAnalysisDTO,
    TriageRequest,
    TriageResponse,
)
from app.ollama_client import OllamaClient
from app.triage_engine import TriageEngine


app = FastAPI(
    title="MedSutra AI Triage & Clinical Assistant Service",
    version="2.0.0",
    description="Patient-aware emergency triage and grounded hospital network AI chat powered by Ollama.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://localhost:5173",
        "http://127.0.0.1:5173",
        "http://localhost:4173",
        "http://127.0.0.1:4173",
    ],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

ollama_client = OllamaClient(settings)
triage_engine = TriageEngine(ollama_client)
hospital_selector = HospitalSelector(settings)
chat_memory_service = ChatMemoryService()
ai_context_loader = AIContextLoader(settings, chat_memory_service)
ai_chat_service = AIChatService(ai_context_loader, ollama_client)


@app.get("/health")
def health() -> dict:
    return {"status": "UP", "service": settings.service_name, "model": settings.ollama_model}


@app.post("/triage", response_model=TriageResponse)
def triage(request: TriageRequest) -> TriageResponse:
    if request.patientId:
        patient = ai_context_loader._load_selected_patient(request.patientId)
        if patient:
            if not request.patientName and patient.get("name"):
                request.patientName = str(patient["name"])
            if request.patientAge == 35 and patient.get("age") is not None:
                request.patientAge = int(patient["age"])
            if not request.patientGender and patient.get("gender"):
                request.patientGender = str(patient["gender"])
            if not request.bloodGroup and patient.get("blood_group"):
                request.bloodGroup = str(patient["blood_group"])
            if not request.allergies and patient.get("allergies"):
                request.allergies = str(patient["allergies"])
            if not request.medicalHistory and patient.get("medical_history"):
                request.medicalHistory = str(patient["medical_history"])
            if not request.existingConditions and patient.get("condition"):
                request.existingConditions = str(patient["condition"])

    analysis = triage_engine.analyze_request(request)
    return hospital_selector.select_best_hospital(request, analysis)


@app.post("/ai/chat", response_model=ChatResponse)
@app.post("/api/ai/chat", response_model=ChatResponse)
def chat(request: ChatRequest, authorization: str | None = Header(default=None)) -> ChatResponse:
    jwt_token = extract_token(authorization)
    reply, intent = ai_chat_service.chat(
        request.hospitalId,
        request.message,
        jwt_token=jwt_token,
        patient_id=request.patientId,
        session_id=request.sessionId,
    )
    return ChatResponse(reply=reply, hospitalId=str(request.hospitalId), intent=intent)


@app.get("/ai/analysis/resources", response_model=ResourceAnalysisDTO)
@app.get("/api/ai/analysis/resources", response_model=ResourceAnalysisDTO)
def get_resource_analysis(hospitalId: str = Query(default="1")) -> ResourceAnalysisDTO:
    return ai_chat_service.get_resource_analysis(hospitalId)


@app.get("/ai/analysis/emergencies", response_model=EmergencyAnalysisDTO)
@app.get("/api/ai/analysis/emergencies", response_model=EmergencyAnalysisDTO)
def get_emergency_analysis(hospitalId: str = Query(default="1")) -> EmergencyAnalysisDTO:
    return ai_chat_service.get_emergency_analysis(hospitalId)


@app.get("/ai/analysis/forecast", response_model=ForecastDTO)
@app.get("/api/ai/analysis/forecast", response_model=ForecastDTO)
def get_forecast(hospitalId: str = Query(default="1")) -> ForecastDTO:
    return ai_chat_service.get_forecast(hospitalId)


@app.get("/ai/chat/network-status", response_model=ChatResponse)
@app.get("/api/ai/chat/network-status", response_model=ChatResponse)
def get_network_status() -> ChatResponse:
    return ChatResponse(reply=ai_chat_service.get_network_status(), intent="network_status")


@app.get("/ai/chat/hospital-status/{hospital_id}", response_model=ChatResponse)
@app.get("/api/ai/chat/hospital-status/{hospital_id}", response_model=ChatResponse)
def get_hospital_status(hospital_id: str) -> ChatResponse:
    return ChatResponse(reply=ai_chat_service.get_hospital_status(hospital_id), hospitalId=hospital_id, intent="hospital_status")


def extract_token(authorization: str | None) -> str:
    if authorization and authorization.startswith("Bearer "):
        return authorization[7:]
    return ""
