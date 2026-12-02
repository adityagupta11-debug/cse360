package tp3Tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import aiSearchTerms.OllamaSearchTermProvider;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import entityClasses.RefinementContent;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/*******
 * <p> Title: OllamaSearchTermProviderTest Class. </p>
 *
 * <p> Description: KAN-30 JUnit tests for OllamaSearchTermProvider's constructors, source and
 * suggest, using a local HTTP stub instead of a real model.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
class OllamaSearchTermProviderTest {

	private HttpServer server;
	private final RefinementContent lesson = new RefinementContent(
			"JavaFX launch configuration",
			"Tools and Setup",
			"The team could not start the JavaFX application in Eclipse.",
			"Configure the module path before running the JavaFX application.");

	@AfterEach
	void stop() {
		if (server != null) server.stop(0);
	}

	private URI serve(int status, String body, AtomicReference<String> captured) throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/api/generate", exchange -> {
			captured.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, bytes.length);
			try (var out = exchange.getResponseBody()) {
				out.write(bytes);
			}
		});
		server.start();
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/generate");
	}

	private static String ollamaReply(String modelText) {
		JsonObject reply = new JsonObject();
		reply.addProperty("response", modelText);
		return reply.toString();
	}

	/** Validates suggest sends the expected request and parses the reply; validates source. */
	@Test
	void requestIsStructuredAndReplyIsParsed() throws Exception {
		var captured = new AtomicReference<String>();
		URI uri = serve(200, ollamaReply("{\"terms\": [\"classpath\", \"openjfx\"]}"), captured);
		var provider = new OllamaSearchTermProvider("test-fixture", uri);
		assertEquals(List.of("classpath", "openjfx"), provider.suggest(lesson, List.of("eclipse")));
		JsonObject sent = JsonParser.parseString(captured.get()).getAsJsonObject();
		assertEquals("test-fixture", sent.get("model").getAsString());
		assertFalse(sent.get("stream").getAsBoolean());
		assertEquals("json", sent.get("format").getAsString());
		String prompt = sent.get("prompt").getAsString();
		assertTrue(prompt.contains(lesson.situation()));
		assertTrue(prompt.contains("\"existingSearchTerms\":[\"eclipse\"]"));
		assertEquals("Ollama local model: test-fixture", provider.source());
	}

	/** Validates suggest reports an error status with an actionable message. */
	@Test
	void errorStatusIsActionable() throws Exception {
		URI uri = serve(500, "{}", new AtomicReference<>());
		var e = assertThrows(IllegalStateException.class,
				() -> new OllamaSearchTermProvider("fixture", uri).suggest(lesson, List.of()));
		assertTrue(e.getMessage().contains("paste"));
	}

	/** Validates suggest reports a refused connection. */
	@Test
	void refusedConnectionIsReported() throws Exception {
		int closedPort;
		try (ServerSocket probe = new ServerSocket(0)) {
			closedPort = probe.getLocalPort();
		}
		URI uri = URI.create("http://127.0.0.1:" + closedPort + "/api/generate");
		var e = assertThrows(IllegalStateException.class,
				() -> new OllamaSearchTermProvider("fixture", uri).suggest(lesson, List.of()));
		assertTrue(e.getMessage().contains("not running"));
	}

	/** Validates suggest refuses a reply over 64 KB. */
	@Test
	void oversizedReplyIsRefused() throws Exception {
		URI uri = serve(200, ollamaReply("a".repeat(70000)), new AtomicReference<>());
		assertThrows(IllegalArgumentException.class,
				() -> new OllamaSearchTermProvider("fixture", uri).suggest(lesson, List.of()));
	}

	/** Validates suggest refuses a reply without "response" or that is not JSON. */
	@Test
	void unexpectedReplyIsRefused() throws Exception {
		URI uri = serve(200, "{\"done\": true}", new AtomicReference<>());
		assertThrows(IllegalArgumentException.class,
				() -> new OllamaSearchTermProvider("fixture", uri).suggest(lesson, List.of()));
		stop();
		URI notJson = serve(200, "<html>proxy error</html>", new AtomicReference<>());
		assertThrows(IllegalArgumentException.class,
				() -> new OllamaSearchTermProvider("fixture", notJson).suggest(lesson, List.of()));
	}

	/** Validates the constructors refuse non-local endpoints and invalid model names. */
	@Test
	void remoteEndpointAndInvalidModelAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> new OllamaSearchTermProvider(
				"fixture", URI.create("http://example.com/api/generate")));
		assertThrows(IllegalArgumentException.class, () -> new OllamaSearchTermProvider(
				"fixture", URI.create("https://127.0.0.1:11434/api/generate")));
		assertThrows(IllegalArgumentException.class, () -> new OllamaSearchTermProvider(
				"fixture", URI.create("http://user@127.0.0.1:11434/api/generate")));
		assertThrows(IllegalArgumentException.class, () -> new OllamaSearchTermProvider(null));
		assertThrows(IllegalArgumentException.class, () -> new OllamaSearchTermProvider("bad model"));
	}
}
