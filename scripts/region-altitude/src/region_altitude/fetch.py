"""SSRF-safe, bounded HTTPS page fetching.

Every hop (including redirects) must be https on port 443, resolve only to public
addresses, and is then connected to the resolved address itself (pinned, so a second
DNS answer cannot redirect the connection). Bodies are capped in bytes and time and
only HTML or plain text is accepted.
"""

import codecs
import http.client
import ipaddress
import re
import socket
import ssl
import time
import zlib
from dataclasses import dataclass
from urllib.parse import quote, urljoin, urlsplit

from .verify import html_to_text

DEFAULT_TIMEOUT = 8.0
DEFAULT_MAX_BYTES = 2_000_000
REDIRECTS = {301, 302, 303, 307, 308}
TEXT_TYPES = {"text/html", "application/xhtml+xml", "text/plain"}
USER_AGENT = "Mozilla/5.0 (compatible; region-altitude-research/0.1)"
_NAT64 = ipaddress.ip_network("64:ff9b::/96")
_CHARSET = re.compile(r"charset\s*=\s*\"?([\w.:-]+)", re.IGNORECASE)


class FetchError(Exception):
    pass


class UnsafeUrl(FetchError):
    pass


@dataclass
class RawResponse:
    status: int
    headers: dict
    body: object


class _PinnedHTTPSConnection(http.client.HTTPSConnection):
    def __init__(self, host, address, port, timeout, context):
        super().__init__(host, port, timeout=timeout, context=context)
        self._address = address

    def connect(self):
        sock = socket.create_connection((self._address, self.port), self.timeout)
        self.sock = self._context.wrap_socket(sock, server_hostname=self.host)


class _Body:
    def __init__(self, response, connection):
        self.response = response
        self.connection = connection

    def read(self, size):
        return self.response.read(size)

    def close(self):
        self.connection.close()


def https_request(address, host, port, target, timeout):
    connection = _PinnedHTTPSConnection(host, address, port, timeout, ssl.create_default_context())
    try:
        connection.request("GET", target, headers={
            "User-Agent": USER_AGENT,
            "Accept": "text/html,application/xhtml+xml,text/plain;q=0.9",
            "Accept-Encoding": "gzip, identity",
        })
        response = connection.getresponse()
    except BaseException:
        connection.close()
        raise
    headers = {name.lower(): value for name, value in response.getheaders()}
    return RawResponse(response.status, headers, _Body(response, connection))


def resolve_addresses(host, port):
    infos = socket.getaddrinfo(host, port, type=socket.SOCK_STREAM)
    return list(dict.fromkeys(info[4][0] for info in infos))


def is_public_address(address):
    try:
        ip = ipaddress.ip_address(address.split("%", 1)[0])
    except ValueError:
        return False
    if ip.version == 6:
        embedded = ip.ipv4_mapped or ip.sixtofour
        if embedded is None and ip in _NAT64:
            embedded = ipaddress.IPv4Address(int(ip) & 0xFFFFFFFF)
        if embedded is None and ip.teredo:
            embedded = ip.teredo[1]
        if embedded is not None:
            return is_public_address(str(embedded))
    return ip.is_global and not ip.is_multicast and not ip.is_reserved


def _check_url(url):
    if not isinstance(url, str) or not url.strip():
        raise UnsafeUrl("empty URL")
    parts = urlsplit(url.strip())
    if parts.scheme.lower() != "https":
        raise UnsafeUrl("only https URLs are fetched")
    if parts.username is not None or parts.password is not None:
        raise UnsafeUrl("URLs with credentials are rejected")
    try:
        port = parts.port
        host = parts.hostname.encode("idna").decode("ascii") if parts.hostname else None
    except (ValueError, UnicodeError) as error:
        raise UnsafeUrl("invalid host or port") from error
    if not host:
        raise UnsafeUrl("URL without host")
    if port not in (None, 443):
        raise UnsafeUrl("only port 443 is fetched")
    target = quote(parts.path or "/", safe="/%:@!$&'()*+,;=~-._")
    if parts.query:
        target += "?" + quote(parts.query, safe="/%:@!$&'()*+,;=~-._?")
    return host, 443, target


class PageFetcher:
    def __init__(self, resolve=resolve_addresses, request=https_request, timeout=DEFAULT_TIMEOUT,
                 max_bytes=DEFAULT_MAX_BYTES, max_redirects=4):
        self._resolve = resolve
        self._request = request
        self.timeout = float(timeout)
        self.max_bytes = max_bytes
        self.max_redirects = max_redirects

    def _public_address(self, host, port):
        try:
            addresses = self._resolve(host, port)
        except (OSError, UnicodeError) as error:
            raise FetchError("DNS resolution failed") from error
        if not addresses:
            raise FetchError("DNS returned no address")
        for address in addresses:
            if not is_public_address(address):
                raise UnsafeUrl("host resolves to a non-public address")
        return addresses[0]

    def fetch(self, url):
        """Return the page text (tags stripped for HTML) or raise FetchError/UnsafeUrl."""
        current = url
        for _ in range(self.max_redirects + 1):
            host, port, target = _check_url(current)
            address = self._public_address(host, port)
            try:
                response = self._request(address, host, port, target, self.timeout)
            except (OSError, http.client.HTTPException, ValueError) as error:
                raise FetchError(f"request failed ({type(error).__name__})") from error
            try:
                if response.status in REDIRECTS:
                    location = response.headers.get("location")
                    if not location:
                        raise FetchError("redirect without location")
                    current = urljoin(current, location.strip())
                    continue
                if response.status != 200:
                    raise FetchError(f"HTTP {response.status}")
                return self._decode(response)
            finally:
                close = getattr(response.body, "close", None)
                if close:
                    close()
        raise FetchError("too many redirects")

    def _read(self, body):
        chunks, size, deadline = [], 0, time.monotonic() + 2 * self.timeout
        try:
            while size < self.max_bytes:
                chunk = body.read(min(65536, self.max_bytes - size))
                if not chunk:
                    break
                chunks.append(chunk)
                size += len(chunk)
                if time.monotonic() > deadline:
                    raise FetchError("body read too slow")
        except (OSError, http.client.HTTPException) as error:
            raise FetchError(f"body read failed ({type(error).__name__})") from error
        return b"".join(chunks)

    def _decode(self, response):
        content_type = response.headers.get("content-type", "")
        media = content_type.split(";", 1)[0].strip().lower()
        if media not in TEXT_TYPES:
            raise FetchError(f"unsupported content type {media or 'none'}")
        encoding = response.headers.get("content-encoding", "identity").strip().lower()
        if encoding not in ("", "identity", "gzip"):
            raise FetchError(f"unsupported content encoding {encoding}")
        data = self._read(response.body)
        if encoding == "gzip":
            try:
                data = zlib.decompressobj(16 + zlib.MAX_WBITS).decompress(data, self.max_bytes)
            except zlib.error as error:
                raise FetchError("invalid gzip body") from error
        charset = _CHARSET.search(content_type)
        name = charset.group(1) if charset else "utf-8"
        try:
            codecs.lookup(name)
        except LookupError:
            name = "utf-8"
        text = data[: self.max_bytes].decode(name, errors="replace")
        return text if media == "text/plain" else html_to_text(text)
