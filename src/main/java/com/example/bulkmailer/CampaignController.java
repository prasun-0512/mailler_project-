package com.example.bulkmailer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class CampaignController {

    @PostMapping("/campaigns")
    public ResponseEntity<Map<String, Object>> createCampaign(
            @RequestParam("file") MultipartFile file,
            @RequestParam("subject") String subject,
            @RequestParam("message") String message,
            @RequestParam(value = "fromName", required = false, defaultValue = "Growth Lab") String fromName) {

        List<Map<String, String>> recipients = parseCsv(file);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("subject", subject);
        response.put("message", message);
        response.put("fromName", fromName);
        response.put("recipientCount", recipients.size());
        response.put("recipients", recipients);
        return ResponseEntity.ok(response);
    }

    private List<Map<String, String>> parseCsv(MultipartFile file) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (CSVParser parser = CSVFormat.DEFAULT.withFirstRecordAsHeader().parse(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<>();
                for (String header : parser.getHeaderNames()) {
                    row.put(header, record.get(header));
                }
                rows.add(row);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid CSV file", e);
        }
        return rows;
    }
}
