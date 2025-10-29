
package com.example.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.entity.Document;
import com.example.service.DocumentService;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api/documents")
public class DocumentController {

	private final DocumentService service;

	public DocumentController(DocumentService service) {
		this.service = service;
	}

	// Get all documents
	@GetMapping
	public ResponseEntity<List<Map<String, Object>>> getAll() {
		List<Document> all = service.getAll();
		List<Map<String, Object>> output = all.stream().map(this::documentToMap).collect(Collectors.toList());
		return ResponseEntity.ok(output);
	}

	// ✅ Upload document
	@PostMapping("/upload")
	public ResponseEntity<String> uploadDocument(@RequestParam("file") MultipartFile file) {
		if (file == null || file.isEmpty()) {
			return ResponseEntity.badRequest().body("No file provided");
		}
		try {
			String result = service.upload(file);
			switch (result) {
			case "EXISTS":
				return ResponseEntity.status(HttpStatus.CONFLICT).body("File with same name already exists");
			case "UPLOADED":
				return ResponseEntity.ok("Uploaded successfully");
			default:
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Unexpected status: " + result);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Upload failed: " + e.getMessage());
		}
	}

	// Delete document
	@DeleteMapping("/{id}")
	public ResponseEntity<String> delete(@PathVariable String id) {
		boolean deleted = service.delete(id);
		return deleted ? ResponseEntity.ok("Deleted successfully")
				: ResponseEntity.status(HttpStatus.NOT_FOUND).body("Document not found");
	}

	// Download document
	@GetMapping("/download/{id}")
	public ResponseEntity<byte[]> download(@PathVariable String id) {
		var docOpt = service.findById(id);
		if (docOpt.isEmpty())
			return ResponseEntity.notFound().build();

		Document doc = docOpt.get();
		byte[] content = service.getContent(id);
		if (content == null)
			return ResponseEntity.notFound().build();

		String filename = doc.getSavedName() != null ? doc.getSavedName() : doc.getName();
		String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8);

		HttpHeaders headers = new HttpHeaders();
		headers.setContentLength(content.length);
		headers.setContentType(
				MediaType.parseMediaType(doc.getType() != null ? doc.getType() : "application/octet-stream"));
		headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded);

		return ResponseEntity.ok().headers(headers).body(content);
	}

	// Extract text from DOCX
	@GetMapping("/extract/{id}")
	public ResponseEntity<?> extractText(@PathVariable String id) {
		try {
			String text = service.extractPlainTextFromDocx(id);
			if (text == null) {
				return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
						.body(Map.of("error", "Not a DOCX or cannot extract text"));
			}
			return ResponseEntity.ok(Map.of("text", text));
		} catch (IOException e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
		}
	}

	// Save edited DOCX
	@PostMapping("/saveEdited")
	public ResponseEntity<?> saveEdited(@RequestBody Map<String, String> body) {
		try {
			String originalId = body.get("originalId");
			String savedName = body.get("savedName");
			String text = body.get("text");

			if (savedName == null || savedName.isBlank()) {
				savedName = "edited_" + Instant.now().toEpochMilli() + ".docx";
			}
			if (!savedName.toLowerCase().endsWith(".docx"))
				savedName += ".docx";

			Document saved = service.saveEditedAsDocx(originalId, savedName, text);
			return ResponseEntity.ok(documentToMap(saved));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body(Map.of("error", "Save edited failed: " + e.getMessage()));
		}
	}

	// Get saved (edited) documents
	@GetMapping("/saved")
	public ResponseEntity<List<Map<String, Object>>> getSavedFiles() {
		List<Document> saved = service.getSavedFiles();
		List<Map<String, Object>> output = saved.stream().map(this::documentToMap).collect(Collectors.toList());
		return ResponseEntity.ok(output);
	}

	// Helper to map Document to frontend-safe Map
	private Map<String, Object> documentToMap(Document d) {
		Map<String, Object> m = new HashMap<>();
		m.put("id", d.getId() != null ? d.getId() : "");
		m.put("name", d.getName() != null ? d.getName() : "");
		m.put("savedName", d.getSavedName() != null ? d.getSavedName() : "");
		m.put("type", d.getType() != null ? d.getType() : "");
		m.put("size", d.getSize());
		m.put("uploadDate", d.getUploadDate() != null ? d.getUploadDate() : null);
		return m;
	}
}
