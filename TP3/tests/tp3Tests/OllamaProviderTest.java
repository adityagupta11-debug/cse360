package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import aiRefinement.*;
import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import entityClasses.RefinementContent;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

/**
 * HTTP contract tests use a local stub, not a live AI model or a model-quality evaluation.
 *
 * @author Kanish Garg
 */
class OllamaProviderTest {
  private HttpServer server;
  private final RefinementContent input =
      new RefinementContent(
          "A valid lesson title",
          "Testing",
          "An adequate original situation for this test.",
          "An adequate original lesson explanation for this test.");

  @AfterEach
  void stop() {
    if (server != null) server.stop(0);
  }

  private URI serve(int status, String body, AtomicReference<String> request) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/generate",
        x -> {
          request.set(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
          x.getResponseHeaders().add("Content-Type", "application/json");
          x.sendResponseHeaders(status, bytes.length);
          try (var out = x.getResponseBody()) {
            out.write(bytes);
          }
        });
    server.start();
    return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/api/generate");
  }

  @Test
  void requestIsStructuredAndResponseIsParsed() throws Exception {
    JsonObject candidate = new JsonObject();
    candidate.addProperty("title", "A clearer lesson title");
    candidate.addProperty("situation", input.situation());
    candidate.addProperty("lessonText", input.lessonText());
    JsonObject body = new JsonObject();
    body.addProperty("response", candidate.toString());
    var captured = new AtomicReference<String>();
    URI uri = serve(200, body.toString(), captured);
    var value = new OllamaRefinementProvider("test-fixture", uri).suggest(input);
    assertEquals("A clearer lesson title", value.title());
    assertEquals(input.category(), value.category());
    JsonObject request = JsonParser.parseString(captured.get()).getAsJsonObject();
    assertFalse(request.get("stream").getAsBoolean());
    assertEquals("json", request.get("format").getAsString());
    assertEquals("test-fixture", request.get("model").getAsString());
    assertTrue(request.get("prompt").getAsString().contains(input.situation()));
  }

  @Test
  void failureStatusIsActionable() throws Exception {
    URI uri = serve(500, "{}", new AtomicReference<>());
    var e =
        assertThrows(
            IllegalStateException.class,
            () -> new OllamaRefinementProvider("fixture", uri).suggest(input));
    assertTrue(e.getMessage().contains("manual"));
  }

  @Test
  void excessiveResponseIsRejected() throws Exception {
    URI uri = serve(200, "x".repeat(66000), new AtomicReference<>());
    assertThrows(
        IllegalArgumentException.class,
        () -> new OllamaRefinementProvider("fixture", uri).suggest(input));
  }

  @Test
  void missingStructuredResponseIsRejected() throws Exception {
    URI uri = serve(200, "{}", new AtomicReference<>());
    assertThrows(
        IllegalArgumentException.class,
        () -> new OllamaRefinementProvider("fixture", uri).suggest(input));
  }

  @Test
  void refusedConnectionDoesNotReturnFakeSuggestion() throws Exception {
    int port;
    try (java.net.ServerSocket socket =
        new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
      port = socket.getLocalPort();
    }
    assertThrows(
        IllegalStateException.class,
        () ->
            new OllamaRefinementProvider(
                    "fixture", URI.create("http://127.0.0.1:" + port + "/api/generate"))
                .suggest(input));
  }

  @Test
  void remoteEndpointAndInvalidModelAreRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new OllamaRefinementProvider(
                "fixture", URI.create("https://example.com/api/generate")));
    assertThrows(IllegalArgumentException.class, () -> new OllamaRefinementProvider(""));
    assertThrows(
        IllegalArgumentException.class, () -> new OllamaRefinementProvider("name\nheader"));
  }
}
