package com.example.bulkmailer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SimpleBulkMailerServer {
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", SimpleBulkMailerServer::handleRoot);
        server.createContext("/styles.css", SimpleBulkMailerServer::handleStyles);
        server.createContext("/api/campaigns", SimpleBulkMailerServer::handleCampaign);
        server.createContext("/api/templates", SimpleBulkMailerServer::handleTemplates);
        server.createContext("/api/analytics", SimpleBulkMailerServer::handleAnalytics);
        server.createContext("/health", SimpleBulkMailerServer::handleHealth);
        server.setExecutor(null);
        server.start();
        System.out.println("Server running at http://localhost:8080");
    }

    private static void handleHealth(HttpExchange exchange) throws IOException {
        sendJson(exchange, "{\"status\":\"ok\"}");
    }

    private static void handleRoot(HttpExchange exchange) throws IOException {
        Path path = Path.of("src/main/resources/static/index.html");
        if (!Files.exists(path)) {
            sendText(exchange, 404, "Not found");
            return;
        }

        byte[] response = Files.readAllBytes(path);
        sendBytes(exchange, 200, response, "text/html; charset=UTF-8");
    }

    private static void handleStyles(HttpExchange exchange) throws IOException {
        Path path = Path.of("src/main/resources/static/styles.css");
        if (!Files.exists(path)) {
            sendText(exchange, 404, "Not found");
            return;
        }

        byte[] response = Files.readAllBytes(path);
        sendBytes(exchange, 200, response, "text/css; charset=UTF-8");
    }

    private static void handleTemplates(HttpExchange exchange) throws IOException {
        String json = "[{\"name\":\"Welcome series\",\"description\":\"Introduce new subscribers to your brand.\"},{\"name\":\"Product launch\",\"description\":\"Announce major updates and offers.\"},{\"name\":\"Re-engagement\",\"description\":\"Bring inactive contacts back into your funnel.\"}]";
        sendJson(exchange, json);
    }

    private static void handleAnalytics(HttpExchange exchange) throws IOException {
        String json = "{\"openRate\":\"42%\",\"clickRate\":\"8.3%\",\"delivered\":\"97.2%\"}";
        sendJson(exchange, json);
    }

    private static void handleCampaign(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method not allowed");
            return;
        }

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.startsWith("multipart/form-data")) {
            sendText(exchange, 400, "Expected multipart/form-data");
            return;
        }

        String boundary = contentType.substring(contentType.indexOf("boundary=") + 9);
        byte[] body = exchange.getRequestBody().readAllBytes();
        Map<String, String> formFields = new LinkedHashMap<>();
        List<Map<String, String>> recipients = new ArrayList<>();

        String raw = new String(body, StandardCharsets.UTF_8);
        String[] parts = raw.split("--" + boundary);
        for (String part : parts) {
            if (part == null || part.trim().isEmpty() || part.startsWith("\r\n") || part.startsWith("--")) {
                continue;
            }
            String cleaned = part.replaceFirst("^\\r\\n", "").replaceFirst("\\r\\n$", "");
            if (!cleaned.contains("Content-Disposition")) {
                continue;
            }
            String[] headersAndValue = cleaned.split("\\r\\n\\r\\n", 2);
            if (headersAndValue.length < 2) {
                continue;
            }
            String headerBlock = headersAndValue[0];
            String value = headersAndValue[1].replace("\r\n", "").trim();

            if (headerBlock.contains("name=\"file\"")) {
                String csvContent = headersAndValue[1].replace("\r\n", "\n").trim();
                recipients = parseCsv(csvContent);
            } else if (headerBlock.contains("name=\"subject\"")) {
                formFields.put("subject", value);
            } else if (headerBlock.contains("name=\"message\"")) {
                formFields.put("message", value);
            } else if (headerBlock.contains("name=\"template\"")) {
                formFields.put("template", value);
            } else if (headerBlock.contains("name=\"fromName\"")) {
                formFields.put("fromName", value);
            }
        }

        String subject = formFields.getOrDefault("subject", "Your campaign");
        String message = formFields.getOrDefault("message", "Hello there");
        String template = formFields.getOrDefault("template", "welcome");
        String personalized = personalizeMessage(message, recipients);

        StringBuilder responseBody = new StringBuilder();
        responseBody.append("{\"subject\":\"").append(escapeJson(subject))
                .append("\",\"template\":\"").append(escapeJson(template))
                .append("\",\"fromName\":\"").append(escapeJson(formFields.getOrDefault("fromName", "Mailzzy")))
                .append("\",\"recipientCount\":").append(recipients.size())
                .append(",\"personalizedMessage\":\"").append(escapeJson(personalized))
                .append("\",\"recipients\":").append(recipients.toString())
                .append("}");

        sendJson(exchange, responseBody.toString());
    }

    private static String personalizeMessage(String message, List<Map<String, String>> recipients) {
        String base = message.replace("{firstName}", "there");
        if (!recipients.isEmpty()) {
            Map<String, String> firstRecipient = recipients.get(0);
            String firstName = firstRecipient.getOrDefault("name", firstRecipient.getOrDefault("firstName", "there"));
            base = base.replace("{firstName}", firstName);
        }
        return base;
    }

    private static List<Map<String, String>> parseCsv(String csvContent) {
        List<Map<String, String>> recipients = new ArrayList<>();
        String[] lines = csvContent.split("\\r?\\n");
        if (lines.length == 0) {
            return recipients;
        }

        String[] headers = lines[0].split(",");
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isBlank()) {
                continue;
            }
            String[] values = line.split(",");
            Map<String, String> row = new LinkedHashMap<>();
            for (int j = 0; j < Math.min(headers.length, values.length); j++) {
                row.put(headers[j].trim(), values[j].trim());
            }
            recipients.add(row);
        }
        return recipients;
    }

    private static void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] response = json.getBytes(StandardCharsets.UTF_8);
        sendBytes(exchange, 200, response, "application/json; charset=UTF-8");
    }

    private static void sendText(HttpExchange exchange, int statusCode, String text) throws IOException {
        byte[] response = text.getBytes(StandardCharsets.UTF_8);
        sendBytes(exchange, statusCode, response, "text/plain; charset=UTF-8");
    }

    private static void sendBytes(HttpExchange exchange, int statusCode, byte[] response, String contentType) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(statusCode, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }

    private static String escapeJson(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
