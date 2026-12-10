package com.readfootprints.repository;

import com.readfootprints.model.CategoryRequest;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CategoryRequestRepository extends MongoRepository<CategoryRequest, String> {

    List<CategoryRequest> findByUserIdOrderByCreatedAtDesc(String userId);

    List<CategoryRequest> findByStatusOrderByCreatedAtAsc(String status);

    boolean existsByStatusAndName(String status, String name);
}
