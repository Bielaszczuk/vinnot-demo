"""SSRF-safe, bounded fetching of source pages (DNS and HTTP stubbed)."""

import gzip
import io

import pytest

from region_altitude.fetch import FetchError, PageFetcher, RawResponse, UnsafeUrl

PUBLIC = "93.184.216.34"


class Stub:
    def __init__(self, responses, addresses=None):
        self.responses = list(responses)
        self.addresses = addresses or {}
        self.calls = []

    def resolve(self, host, port):
        return self.addresses.get(host, [PUBLIC])

    def request(self, ip, host, port, target, timeout):
        self.calls.append((ip, host, port, target, timeout))
        response = self.responses.pop(0)
        if isinstance(response, Exception):
            raise response
        return response


def html(body, status=200, content_type="text/html; charset=utf-8", headers=None):
    data = body.encode("utf-8") if isinstance(body, str) else body
    return RawResponse(status, {"content-type": content_type, **(headers or {})}, io.BytesIO(data))


def fetcher(stub, **kwargs):
    return PageFetcher(resolve=stub.resolve, request=stub.request, **kwargs)


def test_fetches_text_through_pinned_public_address():
    stub = Stub([html("<p>Valle de Uco 1.700 msnm</p>")])
    text = fetcher(stub).fetch("https://wines.example/uco?x=1")
    assert "valle de uco" in text.lower()
    assert stub.calls == [(PUBLIC, "wines.example", 443, "/uco?x=1", 8.0)]


@pytest.mark.parametrize("url", [
    "http://wines.example/", "ftp://wines.example/", "https://user:pw@wines.example/",
    "https://wines.example:8443/", "https:///nohost", "javascript:alert(1)", "",
])
def test_rejects_non_https_credentials_and_odd_ports(url):
    stub = Stub([])
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch(url)
    assert stub.calls == []


@pytest.mark.parametrize("address", [
    "127.0.0.1", "10.1.2.3", "172.16.0.5", "192.168.1.1", "169.254.169.254", "100.64.0.1",
    "0.0.0.0", "224.0.0.1", "::1", "fe80::1", "fc00::1", "::ffff:127.0.0.1", "::ffff:10.0.0.1",
])
def test_rejects_private_loopback_and_link_local_resolutions(address):
    stub = Stub([], {"wines.example": [address]})
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch("https://wines.example/")
    assert stub.calls == []


def test_rejects_when_any_resolved_address_is_private():
    stub = Stub([], {"wines.example": [PUBLIC, "10.0.0.7"]})
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch("https://wines.example/")


def test_rejects_private_ip_literal_host():
    stub = Stub([], {"127.0.0.1": ["127.0.0.1"]})
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch("https://127.0.0.1/")


def test_dns_failure_is_a_fetch_error():
    def broken(host, port):
        raise OSError("no such host")
    with pytest.raises(FetchError):
        PageFetcher(resolve=broken, request=Stub([]).request).fetch("https://wines.example/")


def test_follows_redirects_revalidating_each_hop():
    stub = Stub([html("", 301, headers={"location": "/final"}), html("<p>ok</p>")])
    assert fetcher(stub).fetch("https://wines.example/start").strip() == "ok"
    assert [call[3] for call in stub.calls] == ["/start", "/final"]


def test_redirect_to_private_host_is_rejected():
    stub = Stub([html("", 302, headers={"location": "https://internal.example/"})],
                {"internal.example": ["10.0.0.9"]})
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch("https://wines.example/")
    assert len(stub.calls) == 1


def test_redirect_to_http_is_rejected():
    stub = Stub([html("", 302, headers={"location": "http://wines.example/"})])
    with pytest.raises(UnsafeUrl):
        fetcher(stub).fetch("https://wines.example/")


def test_too_many_redirects():
    stub = Stub([html("", 302, headers={"location": "/again"}) for _ in range(10)])
    with pytest.raises(FetchError):
        fetcher(stub, max_redirects=3).fetch("https://wines.example/")
    assert len(stub.calls) == 4


@pytest.mark.parametrize("content_type", ["application/pdf", "image/png", "", "application/json"])
def test_rejects_non_text_content(content_type):
    stub = Stub([html("%PDF", content_type=content_type)])
    with pytest.raises(FetchError):
        fetcher(stub).fetch("https://wines.example/doc")


def test_plain_text_is_accepted_without_tag_stripping():
    stub = Stub([html("Valle de Uco <900 m>", content_type="text/plain")])
    assert fetcher(stub).fetch("https://wines.example/t.txt") == "Valle de Uco <900 m>"


def test_http_error_status_is_a_fetch_error():
    with pytest.raises(FetchError):
        fetcher(Stub([html("gone", 404)])).fetch("https://wines.example/")


def test_body_is_capped():
    stub = Stub([html("<p>" + "a" * 3_000_000 + "</p>")])
    text = fetcher(stub, max_bytes=1000).fetch("https://wines.example/")
    assert len(text) <= 1000


def test_timeout_is_a_fetch_error():
    stub = Stub([TimeoutError("timed out")])
    with pytest.raises(FetchError):
        fetcher(stub).fetch("https://wines.example/")


def test_gzip_body_is_decoded_within_cap():
    body = gzip.compress(b"<p>Valle de Uco 900 m</p>")
    stub = Stub([html(body, headers={"content-encoding": "gzip"})])
    assert "900 m" in fetcher(stub).fetch("https://wines.example/")


def test_gzip_bomb_is_capped():
    body = gzip.compress(b"a" * 5_000_000)
    stub = Stub([html(body, content_type="text/plain", headers={"content-encoding": "gzip"})])
    assert len(fetcher(stub, max_bytes=2048).fetch("https://wines.example/")) <= 2048


def test_unknown_charset_falls_back_to_utf8():
    stub = Stub([html("<p>viñedo</p>", content_type="text/html; charset=bogus-9")])
    assert "viñedo" in fetcher(stub).fetch("https://wines.example/")
