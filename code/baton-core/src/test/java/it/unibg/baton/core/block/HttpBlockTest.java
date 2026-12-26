package it.unibg.baton.core.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class HttpBlockTest {

	@Test
	void exposesExpectedMetadataAndPorts() {
		HttpBlock block = new HttpBlock();

		assertEquals("HttpBlock", block.getName());
		assertFalse(block.getDescription().isBlank());

		assertTrue(block.input("protocol"));
		assertTrue(block.input("domain"));
		assertTrue(block.input("path"));
		assertTrue(block.input("method"));
		assertTrue(block.output("statusCode"));
		assertTrue(block.output("body"));

		assertFalse(block.input("unknown"));
		assertFalse(block.output("unknown"));

		assertTrue(block.getInputPort().getIndex().get("protocol").isRequired());
		assertTrue(block.getInputPort().getIndex().get("domain").isRequired());
		assertTrue(block.getInputPort().getIndex().get("path").isRequired());
		assertTrue(block.getInputPort().getIndex().get("method").isRequired());

		assertTrue(block.getOutputPort().getIndex().get("statusCode").isRequired());
		assertFalse(block.getOutputPort().getIndex().get("body").isRequired());
	}

	@Test
	void constructorRejectsNullHttpClient() {
		assertThrows(NullPointerException.class, () -> new HttpBlock(null));
	}

	@Test
	void executesGetRequestAndReturnsStatusCodeAndBody() throws Exception {
		String responseBody = "{\"message\":\"hello world\"}";
		AtomicReference<String> receivedRequestLine = new AtomicReference<>();

		try (MiniHttpServer server = new MiniHttpServer(200, "OK", responseBody, receivedRequestLine)) {
			HttpBlock block = new HttpBlock();
			Map<String, Object> out = block.run(Map.of(
					"protocol", "http",
					"domain", "127.0.0.1:" + server.getPort(),
					"path", "/api/foo/bar",
					"method", "GET"
			));

			BigDecimal statusCode = assertInstanceOf(BigDecimal.class, out.get("statusCode"));
			String body = assertInstanceOf(String.class, out.get("body"));

			assertEquals(0, new BigDecimal("200").compareTo(statusCode));
			assertEquals(responseBody, body);
			assertEquals("GET /api/foo/bar HTTP/1.1", receivedRequestLine.get());
		}
	}

	@Test
	void executesGetRequestWithQueryString() throws Exception {
		AtomicReference<String> receivedRequestLine = new AtomicReference<>();

		try (MiniHttpServer server = new MiniHttpServer(200, "OK", "ok", receivedRequestLine)) {
			HttpBlock block = new HttpBlock();
			Map<String, Object> out = block.run(Map.of(
					"protocol", "http",
					"domain", "127.0.0.1:" + server.getPort(),
					"path", "/api/items?page=2&filter=active%20only",
					"method", "GET"
			));

			assertEquals(0, new BigDecimal("200").compareTo((BigDecimal) out.get("statusCode")));
			assertEquals("ok", out.get("body"));
			assertEquals("GET /api/items?page=2&filter=active%20only HTTP/1.1", receivedRequestLine.get());
		}
	}

	@Test
	void omitsBodyWhenServerReturnsEmptyOrBlankBody() throws Exception {
		try (MiniHttpServer server = new MiniHttpServer(204, "No Content", "", new AtomicReference<>())) {
			HttpBlock block = new HttpBlock();
			Map<String, Object> out = block.run(Map.of(
					"protocol", "http",
					"domain", "127.0.0.1:" + server.getPort(),
					"path", "/api/empty",
					"method", "GET"
			));

			assertEquals(0, new BigDecimal("204").compareTo((BigDecimal) out.get("statusCode")));
			assertFalse(out.containsKey("body"));
			assertNull(out.get("body"));
		}

		try (MiniHttpServer server = new MiniHttpServer(200, "OK", "   \n\t  ", new AtomicReference<>())) {
			HttpBlock block = new HttpBlock();
			Map<String, Object> out = block.run(Map.of(
					"protocol", "http",
					"domain", "127.0.0.1:" + server.getPort(),
					"path", "/api/spaces",
					"method", "GET"
			));

			assertEquals(0, new BigDecimal("200").compareTo((BigDecimal) out.get("statusCode")));
			assertFalse(out.containsKey("body"));
		}
	}

	@Test
	void returnsNon2xxStatusCodeAndErrorBody() throws Exception {
		try (MiniHttpServer server = new MiniHttpServer(404, "Not Found", "resource not found", new AtomicReference<>())) {
			HttpBlock block = new HttpBlock();
			Map<String, Object> out = block.run(Map.of(
					"protocol", "http",
					"domain", "127.0.0.1:" + server.getPort(),
					"path", "/api/missing",
					"method", "GET"
			));

			assertEquals(0, new BigDecimal("404").compareTo((BigDecimal) out.get("statusCode")));
			assertEquals("resource not found", out.get("body"));
		}
	}

	@Test
	void throwsIllegalStateExceptionWhenServerIsUnreachable() throws IOException {
		int unusedPort;
		try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			unusedPort = socket.getLocalPort();
		}

		HttpBlock block = new HttpBlock();
		assertThrows(IllegalStateException.class, () -> block.run(Map.of(
				"protocol", "http",
				"domain", "127.0.0.1:" + unusedPort,
				"path", "/api/test",
				"method", "GET"
		)));
	}

	@Test
	void acceptsValidDomainsForHttpAndHttps() {
		List<String> validDomains = List.of(
				"example.com",
				"api.sub-domain.example.org",
				"localhost",
				"localhost:8080",
				"127.0.0.1",
				"127.0.0.1:8080",
				"[::1]",
				"[::1]:8443"
		);

		for (String validDomain : validDomains) {
			URI httpUri = HttpBlock.buildAndValidateUri("http", validDomain, "/api/foo/bar");
			URI httpsUri = HttpBlock.buildAndValidateUri("https", validDomain, "/api/foo/bar");

			assertEquals("http://" + validDomain + "/api/foo/bar", httpUri.toString());
			assertEquals("https://" + validDomain + "/api/foo/bar", httpsUri.toString());
		}
	}

	@Test
	void rejectsInvalidDomains() {
		HttpBlock block = new HttpBlock();
		List<String> invalidDomains = List.of(
				"http://example.com",
				"https://example.com",
				"example.com/api",
				"example.com?a=1",
				"example.com#frag",
				"user@example.com",
				"bad domain.com",
				"-example.com",
				"example-.com",
				".example.com",
				"example.com.",
				"example..com",
				"example.123",
				"example.com:",
				"example.com:0",
				"example.com:65536",
				"example.com:abc",
				"999.1.1.1",
				"127.0.0",
				"127.0.0.01",
				"[::1",
				"[]",
				"example.com\\test"
		);

		for (String invalidDomain : invalidDomains) {
			assertThrows(IllegalArgumentException.class, () -> block.run(Map.of(
					"protocol", "https",
					"domain", invalidDomain,
					"path", "/api/foo/bar",
					"method", "GET"
			)), "Expected IllegalArgumentException for domain: " + invalidDomain);
		}
	}

	@Test
	void acceptsValidPaths() {
		List<String> validPaths = List.of(
				"/",
				"/api/foo/bar",
				"/v1/users/123-abc_def.json",
				"/api/items?page=1&limit=20",
				"/api/search?q=hello%20world"
		);

		for (String validPath : validPaths) {
			URI uri = HttpBlock.buildAndValidateUri("https", "example.com", validPath);
			assertEquals("https://example.com" + validPath, uri.toString());
		}
	}

	@Test
	void rejectsInvalidPaths() {
		HttpBlock block = new HttpBlock();
		List<String> invalidPaths = List.of(
				"api/foo/bar",
				"relative",
				"/api/foo bar",
				"/api/foo#section",
				"/api/%2",
				"/api/%ZZ",
				"/api\\bar",
				"/api/foo\nbar"
		);

		for (String invalidPath : invalidPaths) {
			assertThrows(IllegalArgumentException.class, () -> block.run(Map.of(
					"protocol", "https",
					"domain", "example.com",
					"path", invalidPath,
					"method", "GET"
			)), "Expected IllegalArgumentException for path: " + invalidPath);
		}
	}

	@Test
	void throwsValidationExceptionWhenInputsAreMissingOrInvalidSelection() {
		HttpBlock block = new HttpBlock();

		assertThrows(ValidationException.class, () -> block.run(Map.of()));
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"protocol", "ftp",
				"domain", "example.com",
				"path", "/api/foo",
				"method", "GET"
		)));
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"protocol", "https",
				"domain", "example.com",
				"path", "/api/foo",
				"method", "POST"
		)));
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"protocol", "https",
				"domain", "   ",
				"path", "/api/foo",
				"method", "GET"
		)));
		assertThrows(ValidationException.class, () -> block.run(Map.of(
				"protocol", "https",
				"domain", "example.com",
				"path", "   ",
				"method", "GET"
		)));

		Map<String, Object> withNull = new HashMap<>();
		withNull.put("protocol", "http");
		withNull.put("domain", null);
		withNull.put("path", "/api/foo");
		withNull.put("method", "GET");
		assertThrows(ValidationException.class, () -> block.run(withNull));
	}

	/**
	 * Mini server HTTP su loopback usando solo java.base (ServerSocket),
	 * così i test funzionano offline senza dipendenze esterne.
	 */
	private static final class MiniHttpServer implements AutoCloseable {
		private final ServerSocket serverSocket;
		private final Thread thread;

		MiniHttpServer(int statusCode, String reason, String body, AtomicReference<String> capturedRequestLine)
				throws IOException {
			this.serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
			this.thread = new Thread(() -> serveOnce(statusCode, reason, body, capturedRequestLine));
			this.thread.setDaemon(true);
			this.thread.start();
		}

		int getPort() {
			return serverSocket.getLocalPort();
		}

		private void serveOnce(int statusCode, String reason, String body, AtomicReference<String> capturedRequestLine) {
			try (Socket client = serverSocket.accept();
				 BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
				 OutputStream out = client.getOutputStream()) {

				String requestLine = reader.readLine();
				capturedRequestLine.set(requestLine);

				String line;
				while ((line = reader.readLine()) != null && !line.isEmpty()) {
					// Consuma gli header della richiesta
				}

				byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
				StringBuilder headers = new StringBuilder();
				headers.append("HTTP/1.1 ").append(statusCode).append(' ').append(reason).append("\r\n");
				headers.append("Content-Type: text/plain; charset=utf-8\r\n");
				headers.append("Content-Length: ").append(bodyBytes.length).append("\r\n");
				headers.append("Connection: close\r\n\r\n");

				out.write(headers.toString().getBytes(StandardCharsets.US_ASCII));
				if (statusCode != 204 && bodyBytes.length > 0) {
					out.write(bodyBytes);
				}
				out.flush();
			} catch (IOException ignored) {
				// Chiusura socket in fase di teardown
			}
		}

		@Override
		public void close() throws IOException {
			serverSocket.close();
			try {
				thread.join(2000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}
}