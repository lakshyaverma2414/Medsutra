import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import {
  Heart,
  Send,
  Hospital,
  Droplets,
  Ambulance,
  Calendar,
  Bot,
  Sparkles,
} from "lucide-react";
import { motion } from "motion/react";
import { MobileMenu } from "../../../shared/components/mobile-menu";
import { BackButton } from "../../../shared/components/back-button";

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || "http://localhost:3000";

type ChatMessage = {
  id: number;
  type: "bot" | "user";
  text: string;
  time: string;
};

type HospitalOption = {
  id: number | string;
  name: string;
};

export function MedicalChat() {
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);
  const [hospitals, setHospitals] = useState<HospitalOption[]>([]);
  const [selectedHospitalId, setSelectedHospitalId] = useState<string>(() => {
    return (
      localStorage.getItem("hospitalId") ||
      localStorage.getItem("hospital_id") ||
      "1"
    );
  });
  const endRef = useRef<HTMLDivElement | null>(null);

  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      id: 1,
      type: "bot",
      text: "Hello! I'm MedSutra AI Assistant. Ask about live ICU/ventilator/oxygen capacity, blood stock, hospital doctors, appointments, or describe patient symptoms for instant triage guidance.",
      time: new Date().toLocaleTimeString([], {
        hour: "2-digit",
        minute: "2-digit",
      }),
    },
  ]);

  useEffect(() => {
    fetch(`${API_BASE_URL}/auth/hospitals`)
      .then((res) => (res.ok ? res.json() : []))
      .then((list) => {
        if (Array.isArray(list) && list.length > 0) {
          setHospitals(list);
        }
      })
      .catch(() => undefined);
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, loading]);

  const quickActions = [
    {
      icon: Hospital,
      label: "Emergency hospitals",
      action: "/user/emergency-hospitals",
    },
    {
      icon: Droplets,
      label: "Donate blood",
      action: "/blood-donation",
    },
    {
      icon: Ambulance,
      label: "Request ambulance",
      action: "/emergency/form",
    },
    {
      icon: Calendar,
      label: "Book appointment",
      action: "/patient/appointments",
    },
  ];

  const samplePrompts = [
    "What ICU beds, ventilators, oxygen cylinders, and ambulances are available right now?",
    "Check O+ blood availability in this hospital and across the network.",
    "Which Cardiology or Neurology doctors are available here?",
    "Patient has chest pain and difficulty breathing — what triage severity and first-aid apply?",
  ];

  const getToken = () =>
    localStorage.getItem("token") ||
    localStorage.getItem("jwt") ||
    localStorage.getItem("accessToken") ||
    "";

  const sendText = async (rawText: string) => {
    const trimmedMessage = rawText.trim();
    if (!trimmedMessage || loading) return;

    const now = new Date().toLocaleTimeString([], {
      hour: "2-digit",
      minute: "2-digit",
    });

    setMessages((prev) => [
      ...prev,
      { id: Date.now(), type: "user", text: trimmedMessage, time: now },
    ]);
    setMessage("");
    setLoading(true);

    try {
      const token = getToken();
      const headers: Record<string, string> = {
        "Content-Type": "application/json",
      };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }

      const response = await fetch(`${API_BASE_URL}/ai/chat`, {
        method: "POST",
        headers,
        body: JSON.stringify({
          hospitalId: String(selectedHospitalId || "1"),
          message: trimmedMessage,
        }),
      });

      const data = await response.json().catch(() => ({}));
      if (!response.ok) {
        throw new Error(
          data?.message || data?.detail || `AI request failed (${response.status})`,
        );
      }

      const botText =
        data?.reply ||
        data?.response ||
        "I received your request, but no answer was returned.";

      setMessages((prev) => [
        ...prev,
        {
          id: Date.now() + 1,
          type: "bot",
          text: botText,
          time: new Date().toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit",
          }),
        },
      ]);
    } catch (error) {
      setMessages((prev) => [
        ...prev,
        {
          id: Date.now() + 1,
          type: "bot",
          text:
            error instanceof Error
              ? `Unable to reach MedSutra AI right now: ${error.message}`
              : "Unable to reach MedSutra AI right now.",
          time: new Date().toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit",
          }),
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#F5F7FA] flex flex-col">
      <header className="bg-white border-b border-border px-4 py-4 sticky top-0 z-40 shadow-sm">
        <div className="max-w-4xl mx-auto flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <MobileMenu userType="user" />
            <BackButton />
            <Link to="/" className="flex items-center gap-2">
              <Heart className="w-6 h-6 text-[#C0392B]" />
              <span
                className="text-lg"
                style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
              >
                MedSutra
              </span>
            </Link>
          </div>

          {hospitals.length > 0 && (
            <div className="flex items-center gap-2">
              <label
                htmlFor="chat-hospital-select"
                className="text-xs font-semibold text-foreground/70"
              >
                Hospital context:
              </label>
              <select
                id="chat-hospital-select"
                value={selectedHospitalId}
                onChange={(e) => setSelectedHospitalId(e.target.value)}
                className="rounded-lg border border-border bg-white px-3 py-1.5 text-xs font-medium text-foreground focus:border-[#1F3A5F] focus:outline-none"
              >
                {hospitals.map((h) => (
                  <option key={h.id} value={String(h.id)}>
                    {h.name}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>
      </header>

      <div className="bg-gradient-to-r from-[#1F3A5F] to-[#2A4A6F] text-white px-4 py-5">
        <div className="max-w-4xl mx-auto flex items-center gap-4">
          <div className="w-14 h-14 bg-white/20 rounded-2xl flex items-center justify-center backdrop-blur-sm">
            <Bot className="w-7 h-7" />
          </div>
          <div>
            <h1
              className="text-xl sm:text-2xl mb-1"
              style={{ fontFamily: "Poppins, sans-serif", fontWeight: 700 }}
            >
              MedSutra AI Clinical & Hospital Assistant
            </h1>
            <div className="flex items-center gap-2 text-xs sm:text-sm text-white/80">
              <div className="w-2 h-2 bg-green-400 rounded-full animate-pulse" />
              {loading
                ? "Analyzing live hospital context..."
                : "Online • Live DB Grounded + Symptom Triage"}
            </div>
          </div>
        </div>
      </div>

      <div className="bg-white border-b border-border px-4 py-3">
        <div className="max-w-4xl mx-auto space-y-3">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-2.5">
            {quickActions.map((action, index) => (
              <Link
                key={index}
                to={action.action}
                className="px-3 py-2.5 border border-border rounded-xl hover:border-[#1F3A5F] hover:bg-[#1F3A5F]/5 transition flex items-center gap-2.5"
              >
                <action.icon className="w-4 h-4 text-[#1F3A5F] shrink-0" />
                <span className="text-xs font-medium text-foreground/80">
                  {action.label}
                </span>
              </Link>
            ))}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1 text-xs font-semibold text-[#1F3A5F]">
              <Sparkles className="w-3.5 h-3.5" /> Ask AI:
            </span>
            {samplePrompts.map((prompt, idx) => (
              <button
                key={idx}
                type="button"
                disabled={loading}
                onClick={() => sendText(prompt)}
                className="rounded-full border border-slate-200 bg-slate-50 px-3 py-1 text-xs text-slate-700 hover:border-[#1F3A5F] hover:bg-[#1F3A5F]/5 transition text-left"
              >
                {prompt}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto px-4 py-5">
        <div className="max-w-4xl mx-auto space-y-4">
          {messages.map((msg) => (
            <motion.div
              key={msg.id}
              initial={{ opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              className={`flex ${msg.type === "user" ? "justify-end" : "justify-start"}`}
            >
              <div
                className={`max-w-[85%] md:max-w-[70%] rounded-2xl px-4 py-3 ${
                  msg.type === "user"
                    ? "bg-[#1F3A5F] text-white"
                    : "bg-white border border-slate-200 shadow-sm text-slate-800"
                }`}
              >
                <p className="text-sm mb-1 whitespace-pre-wrap leading-relaxed">
                  {msg.text}
                </p>
                <p
                  className={`text-[11px] ${
                    msg.type === "user" ? "text-white/60" : "text-slate-400"
                  }`}
                >
                  {msg.time}
                </p>
              </div>
            </motion.div>
          ))}

          {loading && (
            <div className="flex justify-start">
              <div className="bg-white border border-slate-200 shadow-sm rounded-2xl px-4 py-3">
                <div className="flex items-center gap-2">
                  <span className="w-2 h-2 rounded-full bg-[#1F3A5F] animate-bounce" />
                  <span
                    className="w-2 h-2 rounded-full bg-[#1F3A5F] animate-bounce"
                    style={{ animationDelay: "0.15s" }}
                  />
                  <span
                    className="w-2 h-2 rounded-full bg-[#1F3A5F] animate-bounce"
                    style={{ animationDelay: "0.3s" }}
                  />
                </div>
              </div>
            </div>
          )}
          <div ref={endRef} />
        </div>
      </div>

      <div className="bg-white border-t border-border px-4 py-4 sticky bottom-0">
        <div className="max-w-4xl mx-auto flex gap-3">
          <input
            type="text"
            value={message}
            disabled={loading}
            onChange={(e) => setMessage(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                sendText(message);
              }
            }}
            placeholder={
              loading
                ? "MedSutra AI is thinking..."
                : "Ask about beds, ICU, blood groups, doctors, or describe symptoms..."
            }
            className="flex-1 px-4 py-3 rounded-xl border-2 border-border focus:border-[#1F3A5F] outline-none transition disabled:bg-slate-100 text-sm"
          />
          <button
            onClick={() => sendText(message)}
            disabled={loading || !message.trim()}
            className="px-6 py-3 bg-[#1F3A5F] text-white rounded-xl hover:bg-[#2A4A6F] transition flex items-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed text-sm font-medium"
          >
            <Send className="w-4 h-4" />
            <span className="hidden sm:inline">
              {loading ? "Sending..." : "Send"}
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}
