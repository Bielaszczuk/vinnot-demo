"""Gemini generateContent client with Google Search grounding.

The API key travels only in the x-goog-api-key header; it is never part of a URL,
an exception message, a log line or the state file.
"""

import http.client
import json
import re
import time
import urllib.error
import urllib.request

ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
DEFAULT_MODEL = "gemini-3.8-flash"
RETRYABLE = {429, 500, 502, 503, 504}
FATAL = {401, 403, 404}
MAX_RESPONSE_BYTES = 4_000_000
MODEL_PATTERN = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,99}$")


class GeminiError(Exception):
    """A failure that affects one region; the run continues."""


class RateLimited(GeminiError):
    """HTTP 429 persisted through every retry; the run stops."""


class CreditsDepleted(GeminiError):
    """HTTP 402: prepaid credits are depleted; the run stops."""


class FatalApiError(GeminiError):
    """Key, permission or model problem (401/403/404); the run stops."""


def default_transport(url, body, headers, timeout):
    request = urllib.request.Request(url, data=body, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            return (response.status, {k.lower(): v for k, v in response.headers.items()},
                    response.read(MAX_RESPONSE_BYTES))
    except urllib.error.HTTPError as error:
        try:
            payload = error.read(MAX_RESPONSE_BYTES)
        except OSError:
            payload = b""
        headers = {k.lower(): v for k, v in (error.headers or {}).items()}
        return error.code, headers, payload


def answer_text(body):
    try:
        data = json.loads(body)
    except (ValueError, TypeError) as error:
        raise GeminiError("response is not JSON") from error
    candidates = data.get("candidates") if isinstance(data, dict) else None
    if not candidates:
        raise GeminiError("response has no candidates")
    candidate = candidates[0]
    parts = (candidate.get("content") or {}).get("parts") or []
    text = "".join(part.get("text", "") for part in parts if isinstance(part, dict))
    if not text.strip():
        raise GeminiError(f"empty answer ({candidate.get('finishReason', 'unknown')})")
    return text


class GeminiClient:
    def __init__(self, api_key, model=DEFAULT_MODEL, transport=default_transport, sleep=time.sleep,
                 attempts=4, base_delay=2.0, timeout=180.0, on_request=None):
        if not api_key or not api_key.strip():
            raise ValueError("Gemini API key is empty")
        if not MODEL_PATTERN.match(model or ""):
            raise ValueError("invalid model name")
        self._api_key = api_key.strip()
        self.url = ENDPOINT.format(model=model)
        self.transport = transport
        self.sleep = sleep
        self.attempts = max(1, attempts)
        self.base_delay = base_delay
        self.timeout = timeout
        self.on_request = on_request

    def _delay(self, attempt, headers):
        retry_after = (headers or {}).get("retry-after", "")
        if str(retry_after).strip().isdigit():
            return min(int(retry_after), 120)
        return min(self.base_delay * 2 ** attempt, 60)

    def generate(self, prompt):
        body = json.dumps({
            "contents": [{"role": "user", "parts": [{"text": prompt}]}],
            "tools": [{"google_search": {}}],
        }).encode("utf-8")
        headers = {"Content-Type": "application/json", "x-goog-api-key": self._api_key}
        for attempt in range(self.attempts):
            last = attempt + 1 == self.attempts
            if self.on_request:
                self.on_request()
            try:
                status, response_headers, payload = self.transport(self.url, body, headers, self.timeout)
            except (OSError, http.client.HTTPException) as error:
                if last:
                    raise GeminiError(f"network error ({type(error).__name__})") from None
                self.sleep(self._delay(attempt, None))
                continue
            if status == 200:
                return answer_text(payload)
            if status == 402:
                raise CreditsDepleted("HTTP 402: prepaid credits depleted")
            if status in FATAL:
                raise FatalApiError(f"HTTP {status}: check the API key, its permissions and the model name")
            if status in RETRYABLE and not last:
                self.sleep(self._delay(attempt, response_headers))
                continue
            if status == 429:
                raise RateLimited(f"HTTP 429 after {self.attempts} attempts")
            raise GeminiError(f"HTTP {status}")
        raise GeminiError("no attempt made")
