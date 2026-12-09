package com.readfootprints.repository;

import com.readfootprints.model.Wish;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface WishRepository extends MongoRepository<Wish, String> {

    List<Wish> findByUserIdOrderByCreatedAtDesc(String userId);
}
