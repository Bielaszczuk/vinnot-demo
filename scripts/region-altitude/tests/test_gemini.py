"""Gemini grounded client: request shape, retries, budget hook and stop conditions."""

import json

import pytest

from region_altitude.gemini import (
    CreditsDepleted, FatalApiError, GeminiClient, GeminiError, RateLimited,
)

KEY = "test-key-not-real-123"


def ok(text):
    body = {"candidates": [{"content": {"parts": [{"text": text[:5]}, {"text": text[5:]}]}}]}
    return 200, {}, json.dumps(body).encode()


class Transport:
    def __init__(self, responses):
        self.responses = list(responses)
        self.calls = []

    def __call__(self, url, body, headers, timeout):
        self.calls.append((url, json.loads(body), dict(headers), timeout))
        response = self.responses.pop(0)
        if isinstance(response, Exception):
            raise response
        return response


def client(transport, **kwargs):
    sleeps = []
    instance = GeminiClient(KEY, "gemini-3.8-flash", transport=transport, sleep=sleeps.append,
                            **kwargs)
    return instance, sleeps


def test_request_shape_uses_grounding_and_header_key():
    transport = Transport([ok('{"min_m": 1}')])
    instance, _ = client(transport)
    assert instance.generate("prompt text") == '{"min_m": 1}'
    url, body, headers, timeout = transport.calls[0]
    assert url == ("https://generativelanguage.googleapis.com/v1beta/models/"
                   "gemini-3.8-flash:generateContent")
    assert body["tools"] == [{"google_search": {}}]
    assert body["contents"][0]["parts"][0]["text"] == "prompt text"
    assert headers["x-goog-api-key"] == KEY
    assert KEY not in url and timeout > 0


def test_retries_429_and_5xx_with_backoff_and_retry_after():
    transport = Transport([(429, {"retry-after": "7"}, b""), (503, {}, b""), ok("{}")])
    instance, sleeps = client(transport, attempts=4, base_delay=2)
    assert instance.generate("p") == "{}"
    assert sleeps == [7, 4]


def test_network_errors_are_retried():
    transport = Transport([TimeoutError("slow"), ConnectionResetError("reset"), ok("{}")])
    instance, sleeps = client(transport, attempts=3, base_delay=1)
    assert instance.generate("p") == "{}"
    assert sleeps == [1, 2]


def test_exhausted_5xx_is_a_row_error():
    transport = Transport([(500, {}, b"")] * 3)
    instance, _ = client(transport, attempts=3)
    with pytest.raises(GeminiError) as error:
        instance.generate("p")
    assert not isinstance(error.value, (RateLimited, CreditsDepleted, FatalApiError))


def test_exhausted_429_stops_the_run():
    transport = Transport([(429, {}, b"")] * 2)
    instance, _ = client(transport, attempts=2)
    with pytest.raises(RateLimited):
        instance.generate("p")


def test_402_stops_without_retry():
    transport = Transport([(402, {}, b'{"error": "credits"}')])
    instance, sleeps = client(transport)
    with pytest.raises(CreditsDepleted):
        instance.generate("p")
    assert len(transport.calls) == 1 and sleeps == []


@pytest.mark.parametrize("status", [401, 403, 404])
def test_auth_and_model_errors_are_fatal(status):
    instance, _ = client(Transport([(status, {}, b"")]))
    with pytest.raises(FatalApiError) as error:
        instance.generate("p")
    assert KEY not in str(error.value)


def test_bad_request_is_a_row_error():
    instance, _ = client(Transport([(400, {}, b"")]))
    with pytest.raises(GeminiError):
        instance.generate("p")


@pytest.mark.parametrize("body", [b"not json", b"{}", b'{"candidates": []}',
                                  b'{"candidates": [{"finishReason": "SAFETY"}]}'])
def test_empty_or_blocked_answers_are_errors(body):
    instance, _ = client(Transport([(200, {}, body)]))
    with pytest.raises(GeminiError):
        instance.generate("p")


def test_on_request_hook_runs_before_every_attempt():
    seen = []
    transport = Transport([(503, {}, b""), ok("{}")])
    instance, _ = client(transport, on_request=lambda: seen.append(len(transport.calls)))
    instance.generate("p")
    assert seen == [0, 1]


def test_on_request_hook_can_stop_before_sending():
    class Budget(Exception):
        pass

    def stop():
        raise Budget()
    transport = Transport([ok("{}")])
    instance, _ = client(transport, on_request=stop)
    with pytest.raises(Budget):
        instance.generate("p")
    assert transport.calls == []


def test_rejects_empty_key_and_model():
    with pytest.raises(ValueError):
        GeminiClient("", "m")
    with pytest.raises(ValueError):
        GeminiClient(KEY, "bad/model")
