package com.readfootprints.repository;

import com.readfootprints.model.WishCover;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface WishCoverRepository extends MongoRepository<WishCover, String> {
}
