
package com.example.entity;

import java.time.Instant;

import org.springframework.data.annotation.Id;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
//@Document(collection = "documents")
public class Document {
	@Id
	private String id;

	// original uploaded filename
	private String name;

	// custom saved name for edited/derived files (nullable)
	private String savedName;

	// mime type
	private String type;

	// size in bytes
	private long size;

	// upload timestamp stored as Instant
	private Instant uploadDate;

	// raw bytes
	private byte[] content;

}
