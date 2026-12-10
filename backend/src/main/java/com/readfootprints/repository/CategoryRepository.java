package com.readfootprints.repository;

import com.readfootprints.model.Category;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends MongoRepository<Category, String> {

    /** 改版前每人各自的舊分類 */
    List<Category> findByUserIdOrderByNameAsc(String userId);

    /** 共用分類 */
    List<Category> findByUserIdIsNullOrderByNameAsc();

    Optional<Category> findFirstByUserIdIsNullAndName(String name);

    /** 還沒轉換的舊分類 */
    List<Category> findByUserIdIsNotNull();
}
