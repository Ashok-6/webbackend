
package com.example.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.entity.Document;
import com.example.repository.DocumentRepository;

@Service
public class DocumentService {
	private final DocumentRepository repository;

	public DocumentService(DocumentRepository repository) {
		this.repository = repository;
	}

	public List<Document> getAll() {
		return repository.findAll();
	}

	public String upload(MultipartFile file) throws IOException {
		String original = file.getOriginalFilename();
		if (original == null)
			original = "unnamed";

		// allow duplicates if you prefer; current behavior: avoid duplicate original
		// name
		if (repository.existsByName(original)) {
			return "EXISTS";
		}
		Document doc = new Document();
		doc.setName(original);
		doc.setSavedName(null);
		doc.setType(file.getContentType());
		doc.setSize(file.getSize());
		doc.setUploadDate(Instant.now());
		doc.setContent(file.getBytes());
		repository.save(doc);
		return "UPLOADED";
	}

	public boolean delete(String id) {
		Optional<Document> opt = repository.findById(id);
		if (opt.isPresent()) {
			repository.deleteById(id);
			return true;
		}
		return false;
	}

	public Optional<Document> findById(String id) {
		return repository.findById(id);
	}

	public byte[] getContent(String id) {
		return repository.findById(id).map(Document::getContent).orElse(null);
	}

	/**
	 * Create a new DOCX from plain text and save as a new DocumentFile in DB.
	 * Returns the saved DocumentFile.
	 */
	public Document saveEditedAsDocx(String originalId, String savedName, String plainText) throws IOException {
		// Build a new DOCX using Apache POI from plainText
		try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
			// simple: split paragraphs by newline
			String[] paragraphs = plainText.split("\\r?\\n");
			for (String p : paragraphs) {
				XWPFParagraph para = doc.createParagraph();
				para.createRun().setText(p);
			}
			doc.write(bos);
			byte[] bytes = bos.toByteArray();

			Document df = new Document();
			df.setName(originalId != null ? (repository.findById(originalId).map(Document::getName).orElse("untitled"))
					: "untitled");
			df.setSavedName(savedName);
			df.setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
			df.setSize(bytes.length);
			df.setUploadDate(Instant.now());
			df.setContent(bytes);
			return repository.save(df);
		}
	}

	/**
	 * Extract plain text from a DOCX (returns null if not DOCX).
	 */
	public String extractPlainTextFromDocx(String id) throws IOException {
		Optional<Document> opt = repository.findById(id);
		if (opt.isEmpty())
			return null;
		Document df = opt.get();
		String type = df.getType();
		if (type == null)
			return null;
		if (!type.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
				&& !type.equals("application/msword")) {
			// not a docx/doc - return null or attempt simple text detection
			return null;
		}
		byte[] bytes = df.getContent();
		try (XWPFDocument doc = new XWPFDocument(new java.io.ByteArrayInputStream(bytes))) {
			StringBuilder sb = new StringBuilder();
			for (XWPFParagraph p : doc.getParagraphs()) {
				sb.append(p.getText()).append("\n");
			}
			return sb.toString().trim();
		}
	}

	public List<Document> getSavedFiles() {
		return repository.findAll().stream().filter(df -> df.getSavedName() != null).toList();
	}
}
