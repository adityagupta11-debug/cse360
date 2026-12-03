package aiSearchTerms;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import entityClasses.RefinementContent;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/*******
 * <p> Title: OllamaSearchTermProvider Class. </p>
 *
 * <p> Description: KAN-30 optional provider that calls a local Ollama model (POST
 * /api/generate, stream=false, format=json) named by TP3_OLLAMA_MODEL.  Only loopback endpoints
 * are allowed.  The HTTP code repeats KAN-31's OllamaRefinementProvider so that code was not
 * changed while in review; merging them is a Sprint 2 refactoring item.</p>
 *
 * <p> Tested by OllamaSearchTermProviderTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public final class OllamaSearchTermProvider implements SearchTermProvider {

	/** The environment variable that names the installed Ollama model. */
	public static final String MODEL_VARIABLE = "TP3_OLLAMA_MODEL";

	private static final URI DEFAULT_ENDPOINT = URI.create("http://127.0.0.1:11434/api/generate");
	private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "localhost", "[::1]");
	private static final int MAX_BODY_BYTES = 65536;

	private final String model;
	private final URI endpoint;


	/*******
	 * <p> Method: OllamaSearchTermProvider(String model) </p>
	 *
	 * <p> Description: Uses the default local Ollama address.</p>
	 *
	 * @param model the installed model's name
	 *
	 * @throws IllegalArgumentException when the model name is invalid
	 */
	public OllamaSearchTermProvider(String model) {
		this(model, DEFAULT_ENDPOINT);
	}


	/*******
	 * <p> Method: OllamaSearchTermProvider(String model, URI endpoint) </p>
	 *
	 * <p> Description: Uses another loopback address (for tests).</p>
	 *
	 * @param model the installed model's name
	 * @param endpoint an http URL on 127.0.0.1, localhost or [::1]
	 *
	 * @throws IllegalArgumentException when the model name or endpoint is not allowed
	 */
	public OllamaSearchTermProvider(String model, URI endpoint) {
		if (model == null || !model.matches("[A-Za-z0-9._:/-]{1,120}"))
			throw new IllegalArgumentException(
					"Set " + MODEL_VARIABLE + " to the name of an installed Ollama model.");
		if (endpoint == null || !"http".equals(endpoint.getScheme())
				|| !LOOPBACK.contains(endpoint.getHost()) || endpoint.getUserInfo() != null)
			throw new IllegalArgumentException("Only a local Ollama endpoint is supported.");
		this.model = model;
		this.endpoint = endpoint;
	}


	/*******
	 * <p> Method: String source() </p>
	 *
	 * <p> Description: Names the model.</p>
	 *
	 * @return "Ollama local model: " and the model name
	 */
	@Override
	public String source() {
		return "Ollama local model: " + model;
	}


	/*******
	 * <p> Method: List&lt;String&gt; suggest(RefinementContent lesson,
	 * List&lt;String&gt; currentTerms) </p>
	 *
	 * <p> Description: Sends the prompt to the local model and parses its answer.</p>
	 *
	 * @param lesson the lesson's public fields
	 * @param currentTerms the saved terms
	 *
	 * @return the raw suggested terms
	 *
	 * @throws InterruptedException when the request is interrupted
	 *
	 * <p> Tested by OllamaSearchTermProviderTest. </p>
	 */
	@Override
	public List<String> suggest(RefinementContent lesson, List<String> currentTerms)
			throws InterruptedException {
		JsonObject body = new JsonObject();
		body.addProperty("model", model);
		body.addProperty("prompt", SearchTermPrompt.build(lesson, currentTerms));
		body.addProperty("stream", false);
		body.addProperty("format", "json");
		// Redirects are refused because a redirect could send lesson text to another host.
		HttpClient client = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(5))
				.followRedirects(HttpClient.Redirect.NEVER)
				.build();
		HttpRequest request = HttpRequest.newBuilder(endpoint)
				.timeout(Duration.ofSeconds(60))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body.toString()))
				.build();
		try {
			HttpResponse<java.io.InputStream> response =
					client.send(request, HttpResponse.BodyHandlers.ofInputStream());
			try (java.io.InputStream stream = response.body()) {
				// One extra byte detects an oversized answer without reading all of it.
				byte[] bytes = stream.readNBytes(MAX_BODY_BYTES + 1);
				if (response.statusCode() != 200)
					throw new IllegalStateException("The local AI service could not suggest terms."
							+ " Check the installed model, or paste an answer from your AI tool.");
				if (bytes.length > MAX_BODY_BYTES)
					throw new IllegalArgumentException(
							"The local AI answer was too large. Nothing was changed.");
				JsonObject result;
				try {
					result = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8))
							.getAsJsonObject();
				} catch (RuntimeException notJson) {
					throw new IllegalArgumentException("The local AI returned an unexpected answer.");
				}
				if (!result.has("response") || !result.get("response").isJsonPrimitive())
					throw new IllegalArgumentException("The local AI returned an unexpected answer.");
				return SearchTermPrompt.parse(result.get("response").getAsString());
			}
		} catch (IOException unavailable) {
			throw new IllegalStateException("The local AI service is not running. Start Ollama"
					+ " with the configured model, or paste an answer from your AI tool.", unavailable);
		}
	}
}
