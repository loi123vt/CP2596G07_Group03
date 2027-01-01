package mypack.sbeans;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Stateless;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import java.io.InputStream;
import java.io.StringReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;

@Stateless
public class LocalAiClientService {
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private String model;
    private String endpoint;
    private int timeoutSeconds;

    @PostConstruct
    public void init() {
        Properties props = new Properties();
        try (InputStream is = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("META-INF/ai-config.properties")) {
            if (is != null) {
                props.load(is);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not load META-INF/ai-config.properties", e);
        }
        this.model = props.getProperty("ai.ollama.model", "gemma3:4b").trim();
        this.endpoint = props.getProperty("ai.ollama.endpoint", "http://127.0.0.1:11434/api/chat").trim();
        this.timeoutSeconds = Integer.parseInt(props.getProperty("ai.ollama.timeout.seconds", "180").trim());
    }

    public String getModelName() {
        return model;
    }

    public JsonObject generateStructuredJson(String systemInstruction, String userPrompt,
                                             String imageBase64, String imageMimeType) throws Exception {
        return generateStructuredJson(systemInstruction, userPrompt, imageBase64, imageMimeType, 320, 2048);
    }

    /** Same as above but lets the caller choose the output length (used by AI news drafts). */
    public JsonObject generateStructuredJson(String systemInstruction, String userPrompt,
                                             String imageBase64, String imageMimeType,
                                             int numPredict, int numCtx) throws Exception {
        JsonArrayBuilder messages = Json.createArrayBuilder()
                .add(Json.createObjectBuilder()
                        .add("role", "system")
                        .add("content", systemInstruction));

        JsonObject userMessage = Json.createObjectBuilder()
                .add("role", "user")
                .add("content", userPrompt)
                .build();
        if (imageBase64 != null && !imageBase64.isBlank()) {
            String cleanBase64 = imageBase64.contains(",")
                    ? imageBase64.substring(imageBase64.indexOf(',') + 1)
                    : imageBase64;
            userMessage = Json.createObjectBuilder(userMessage)
                    .add("images", Json.createArrayBuilder().add(cleanBase64))
                    .build();
        }
        messages.add(userMessage);

        String requestBody = Json.createObjectBuilder()
                .add("model", model)
                .add("stream", false)
                .add("keep_alive", "30m")
                .add("format", "json")
                .add("options", Json.createObjectBuilder()
                        .add("temperature", 0.1)
                        .add("top_p", 0.9)
                        .add("top_k", 20)
                        .add("num_ctx", numCtx)
                        .add("num_predict", numPredict))
                .add("messages", messages)
                .build()
                .toString();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (ConnectException e) {
            throw new Exception("Could not connect to Ollama at 127.0.0.1:11434. Start Ollama and download the model "
                    + model + " with `ollama pull " + model + "`.", e);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String detail = extractOllamaError(response.body());
            if (response.statusCode() == 404) {
                throw new Exception("Ollama does not have model " + model + ". Run `ollama pull " + model + "` and try again.");
            }
            throw new Exception("Ollama returned HTTP " + response.statusCode()
                    + (detail.isBlank() ? "." : ": " + detail));
        }

        try (JsonReader reader = Json.createReader(new StringReader(response.body()))) {
            JsonObject root = reader.readObject();
            JsonObject message = root.getJsonObject("message");
            if (message == null || !message.containsKey("content")) {
                throw new Exception("Ollama returned no suggested content.");
            }
            String jsonText = message.getString("content").trim();
            if (jsonText.startsWith("```")) {
                jsonText = jsonText.replaceAll("^```[a-zA-Z]*\\s*", "").replaceAll("\\s*```$", "").trim();
            }
            try (JsonReader innerReader = Json.createReader(new StringReader(jsonText))) {
                return innerReader.readObject();
            }
        }
    }

    private String extractOllamaError(String responseBody) {
        try (JsonReader reader = Json.createReader(new StringReader(responseBody))) {
            return reader.readObject().getString("error", "").trim();
        } catch (Exception e) {
            return "";
        }
    }
}
