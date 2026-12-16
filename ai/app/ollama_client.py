import requests
from app.config import Settings


class OllamaClient:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.session = requests.Session()

    def generate(
        self,
        prompt: str,
        *,
        format_json: bool = False,
        num_predict: int | None = None,
        timeout: float | None = None,
    ) -> str:
        payload = {
            "model": self.settings.ollama_model,
            "prompt": prompt,
            "stream": False,
            "keep_alive": "15m",
            "options": {
                "temperature": self.settings.ollama_temperature,
                "num_predict": num_predict or self.settings.ollama_num_predict,
            },
        }
        if format_json:
            payload["format"] = "json"

        response = self.session.post(
            self.settings.ollama_endpoint,
            json=payload,
            timeout=timeout or self.settings.request_timeout_seconds,
        )
        response.raise_for_status()
        body = response.json()
        return str(body.get("response", "")).strip()
