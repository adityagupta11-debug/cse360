package aiRefinement;

import com.google.gson.*;
import entityClasses.RefinementContent;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * KAN-31 optional local-model adapter using Ollama POST /api/generate, stream=false. The endpoint
 * is fixed to loopback; no credentials, private notes or remote endpoint are used. HTTP behavior is
 * verified by OllamaProviderTest against an explicitly labeled local stub. A live model requires
 * TP3_OLLAMA_MODEL and a running local installation.
 *
 * @author Kanish Garg
 */
public final class OllamaRefinementProvider implements RefinementProvider {
  private final String model;
  private final URI endpoint;

  public OllamaRefinementProvider(String model) {
    this(model, URI.create("http://127.0.0.1:11434/api/generate"));
  }

  /**
   * Loopback endpoint override supports isolated HTTP contract tests, not arbitrary destinations.
   */
  public OllamaRefinementProvider(String model, URI endpoint) {
    if (model == null || !model.matches("[A-Za-z0-9._:/-]{1,120}"))
      throw new IllegalArgumentException("Set TP3_OLLAMA_MODEL to an installed model name.");
    if (!"http".equals(endpoint.getScheme())
        || !SetHolder.LOCAL.contains(endpoint.getHost())
        || endpoint.getUserInfo() != null)
      throw new IllegalArgumentException("Only a local Ollama endpoint is supported.");
    this.model = model;
    this.endpoint = endpoint;
  }

  private static final class SetHolder {
    static final java.util.Set<String> LOCAL = java.util.Set.of("127.0.0.1", "localhost", "[::1]");
  }

  public String source() {
    return "Ollama local model: " + model;
  }

  public RefinementContent suggest(RefinementContent original) throws Exception {
    JsonObject body = new JsonObject();
    body.addProperty("model", model);
    body.addProperty("prompt", RefinementPrompt.build(original));
    body.addProperty("stream", false);
    body.addProperty("format", "json");
    HttpClient client =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    HttpRequest request =
        HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();
    try {
      var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
      try (var stream = response.body()) {
        byte[] bytes = stream.readNBytes(65537);
        if (response.statusCode() != 200)
          throw new IllegalStateException(
              "The local AI service could not generate wording. Check the installed model or use"
                  + " manual AI input.");
        if (bytes.length > 65536)
          throw new IllegalArgumentException(
              "The local AI response was too large. No lesson was changed.");
        JsonObject result =
            JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!result.has("response") || !result.get("response").isJsonPrimitive())
          throw new IllegalArgumentException("The local AI returned an unexpected response.");
        return RefinementPrompt.parse(result.get("response").getAsString(), original);
      }
    } catch (java.io.IOException e) {
      throw new IllegalStateException(
          "The local AI service is unavailable. Start Ollama with the configured model, or use"
              + " manual AI input.",
          e);
    }
  }
}
