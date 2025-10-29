
package com.example.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.example.entity.Document;

public interface DocumentRepository extends MongoRepository<Document, String> {
	boolean existsByName(String name);

	Optional<Document> findByName(String name);
}
