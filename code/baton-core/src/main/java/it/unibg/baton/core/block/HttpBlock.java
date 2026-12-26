package it.unibg.baton.core.block;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import it.unibg.baton.core.field.NumericField;
import it.unibg.baton.core.field.Option;
import it.unibg.baton.core.field.SelectField;
import it.unibg.baton.core.field.TextField;

public class HttpBlock extends Block {

	private static final String PROTOCOL = "protocol";
	private static final String DOMAIN = "domain";
	private static final String PATH = "path";
	private static final String METHOD = "method";

	private static final String STATUS_CODE = "statusCode";
	private static final String BODY = "body";

	private static final String HTTP = "http";
	private static final String HTTPS = "https";
	private static final String GET = "GET";

	private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

	private static final Pattern HOST_LABEL_PATTERN =
			Pattern.compile("^[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$");
	private static final Pattern IPV4_CANDIDATE_PATTERN =
			Pattern.compile("^[0-9.]+$");
	private static final Pattern IPV6_LITERAL_PATTERN =
			Pattern.compile("^\\[[0-9a-fA-F:.]+\\]$");
	private static final Pattern PORT_PATTERN =
			Pattern.compile("^[0-9]{1,5}$");
	private static final Pattern VALID_PATH_PATTERN =
			Pattern.compile("^/(?:[A-Za-z0-9\\-._~!$&'()*+,;=:@/]|%[0-9A-Fa-f]{2})*$");
	private static final Pattern VALID_QUERY_PATTERN =
			Pattern.compile("^(?:[A-Za-z0-9\\-._~!$&'()*+,;=:@/?]|%[0-9A-Fa-f]{2})*$");

	private static final SelectField protocolField = new SelectField(
			PROTOCOL,
			"HTTP protocol to use",
			true,
			List.of(
					new Option(HTTP, "HTTP"),
					new Option(HTTPS, "HTTPS")
			)
	);

	private static final TextField domainField = new TextField(
			DOMAIN,
			"Server domain or host (optionally with port, e.g. example.com or localhost:8080)",
			true
	);

	private static final TextField pathField = new TextField(
			PATH,
			"API endpoint path starting with '/' (e.g. /api/foo/bar)",
			true
	);

	private static final SelectField methodField = new SelectField(
			METHOD,
			"HTTP method to execute",
			true,
			List.of(
					new Option(GET, "Perform an HTTP GET request")
			)
	);

	private static final NumericField statusCodeField = new NumericField(
			STATUS_CODE,
			"HTTP response status code",
			true
	);

	private static final TextField bodyField = new TextField(
			BODY,
			"HTTP response body as text (omitted if empty)",
			false
	);

	private final HttpClient httpClient;

	public HttpBlock() {
		this(HttpClient.newBuilder()
				.connectTimeout(DEFAULT_TIMEOUT)
				.followRedirects(HttpClient.Redirect.NORMAL)
				.build());
	}

	// Costruttore package-private per test con HttpClient personalizzato
	HttpBlock(HttpClient httpClient) {
		super(
				"HttpBlock",
				"Executes an HTTP/HTTPS GET request to the specified server domain and API path.",
				List.of(protocolField, domainField, pathField, methodField),
				List.of(statusCodeField, bodyField)
		);
		this.httpClient = Objects.requireNonNull(httpClient, "httpClient must not be null");
	}

	@Override
	protected Map<String, Object> exec(Input in) {
		String protocol = in.getText(PROTOCOL);
		String domain = in.getText(DOMAIN);
		String path = in.getText(PATH);
		String method = in.getText(METHOD);

		URI uri = buildAndValidateUri(protocol, domain, path);
		HttpRequest request = buildRequest(uri, method);

		try {
			HttpResponse<String> response = httpClient.send(
					request,
					HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
			);

			BigDecimal statusCode = BigDecimal.valueOf(response.statusCode());
			String body = response.body();

			if (body == null || body.isBlank()) {
				return Map.of(STATUS_CODE, statusCode);
			}
			return Map.of(
					STATUS_CODE, statusCode,
					BODY, body
			);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("HTTP request interrupted: " + e.getMessage(), e);
		} catch (IOException e) {
			throw new IllegalStateException("Error executing HTTP request to " + uri + ": " + e.getMessage(), e);
		}
	}

	private HttpRequest buildRequest(URI uri, String method) {
		return switch (method) {
			case GET -> HttpRequest.newBuilder(uri)
					.timeout(DEFAULT_TIMEOUT)
					.GET()
					.build();
			default -> throw new IllegalStateException("Unsupported HTTP method: " + method);
		};
	}

	static URI buildAndValidateUri(String protocol, String rawDomain, String rawPath) {
		if (!HTTP.equals(protocol) && !HTTPS.equals(protocol)) {
			throw new IllegalArgumentException("Unsupported protocol: " + protocol);
		}

		String validatedDomain = validateDomain(rawDomain);
		String validatedPath = validatePath(rawPath);

		try {
			URI uri = new URI(protocol + "://" + validatedDomain + validatedPath);
			if (!protocol.equalsIgnoreCase(uri.getScheme())
					|| uri.getHost() == null
					|| uri.getRawUserInfo() != null
					|| uri.getRawFragment() != null) {
				throw new IllegalArgumentException("Invalid HTTP URL constructed from domain and path");
			}
			return uri;
		} catch (URISyntaxException e) {
			throw new IllegalArgumentException("Invalid HTTP URL: " + e.getMessage(), e);
		}
	}

	private static String validateDomain(String rawDomain) {
		if (rawDomain == null || rawDomain.isBlank()) {
			throw new IllegalArgumentException("Domain must not be blank");
		}

		String domain = rawDomain.trim();
		if (domain.contains("://")
				|| domain.indexOf('/') >= 0
				|| domain.indexOf('?') >= 0
				|| domain.indexOf('#') >= 0
				|| domain.indexOf('@') >= 0
				|| domain.indexOf('\\') >= 0) {
			throw new IllegalArgumentException("Domain must contain only host and optional port: " + domain);
		}

		for (int i = 0; i < domain.length(); i++) {
			char c = domain.charAt(i);
			if (Character.isWhitespace(c) || Character.isISOControl(c)) {
				throw new IllegalArgumentException("Domain contains invalid whitespace or control characters: " + domain);
			}
		}

		String host;
		String portPart = null;

		if (domain.startsWith("[")) {
			int closingBracket = domain.indexOf(']');
			if (closingBracket < 0) {
				throw new IllegalArgumentException("Unclosed IPv6 bracket in domain: " + domain);
			}
			host = domain.substring(0, closingBracket + 1);
			if (!IPV6_LITERAL_PATTERN.matcher(host).matches() || !host.contains(":")) {
				throw new IllegalArgumentException("Invalid IPv6 host in domain: " + domain);
			}
			if (closingBracket + 1 < domain.length()) {
				if (domain.charAt(closingBracket + 1) != ':') {
					throw new IllegalArgumentException("Unexpected characters after IPv6 literal: " + domain);
				}
				portPart = domain.substring(closingBracket + 2);
			}
		} else {
			if (domain.indexOf('[') >= 0 || domain.indexOf(']') >= 0) {
				throw new IllegalArgumentException("Invalid bracket placement in domain: " + domain);
			}
			int firstColon = domain.indexOf(':');
			int lastColon = domain.lastIndexOf(':');
			if (firstColon != lastColon) {
				throw new IllegalArgumentException("Invalid domain format (wrap IPv6 addresses in brackets): " + domain);
			}
			if (firstColon >= 0) {
				host = domain.substring(0, firstColon);
				portPart = domain.substring(firstColon + 1);
			} else {
				host = domain;
			}
			validateHost(host);
		}

		if (portPart != null) {
			validatePort(portPart);
		}

		return domain;
	}

	private static void validateHost(String host) {
		if (host.isEmpty() || host.length() > 253) {
			throw new IllegalArgumentException("Invalid host length: " + host);
		}

		if (IPV4_CANDIDATE_PATTERN.matcher(host).matches()) {
			String[] octets = host.split("\\.", -1);
			if (octets.length != 4) {
				throw new IllegalArgumentException("Invalid IPv4 address: " + host);
			}
			for (String octet : octets) {
				if (octet.isEmpty() || octet.length() > 3 || (octet.length() > 1 && octet.startsWith("0"))) {
					throw new IllegalArgumentException("Invalid IPv4 octet in host: " + host);
				}
				int value = Integer.parseInt(octet);
				if (value < 0 || value > 255) {
					throw new IllegalArgumentException("IPv4 octet out of range in host: " + host);
				}
			}
			return;
		}

		if (host.startsWith(".") || host.endsWith(".")) {
			throw new IllegalArgumentException("Host must not start or end with a dot: " + host);
		}

		String[] labels = host.split("\\.", -1);
		for (String label : labels) {
			if (!HOST_LABEL_PATTERN.matcher(label).matches()) {
				throw new IllegalArgumentException("Invalid domain label '" + label + "' in host: " + host);
			}
		}

		if (labels.length > 1 && labels[labels.length - 1].matches("^[0-9]+$")) {
			throw new IllegalArgumentException("Top-level domain cannot be all numeric: " + host);
		}
	}

	private static void validatePort(String portPart) {
		if (!PORT_PATTERN.matcher(portPart).matches()) {
			throw new IllegalArgumentException("Invalid port: " + portPart);
		}
		int port = Integer.parseInt(portPart);
		if (port < 1 || port > 65535) {
			throw new IllegalArgumentException("Port out of valid range (1-65535): " + port);
		}
	}

	private static String validatePath(String rawPath) {
		if (rawPath == null || rawPath.isBlank()) {
			throw new IllegalArgumentException("Path must not be blank");
		}

		String path = rawPath.trim();
		if (!path.startsWith("/")) {
			throw new IllegalArgumentException("Path must start with '/': " + path);
		}
		if (path.indexOf('#') >= 0 || path.indexOf('\\') >= 0) {
			throw new IllegalArgumentException("Path contains forbidden characters ('#' or '\\'): " + path);
		}

		int queryIndex = path.indexOf('?');
		String pathPart = (queryIndex >= 0) ? path.substring(0, queryIndex) : path;
		String queryPart = (queryIndex >= 0) ? path.substring(queryIndex + 1) : null;

		if (!VALID_PATH_PATTERN.matcher(pathPart).matches()) {
			throw new IllegalArgumentException("Invalid HTTP path: " + path);
		}
		if (queryPart != null && !VALID_QUERY_PATTERN.matcher(queryPart).matches()) {
			throw new IllegalArgumentException("Invalid HTTP query string in path: " + path);
		}

		return path;
	}
}