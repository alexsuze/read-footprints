package com.readfootprints.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

/**
 * 分類申請（2026-12-10）：一般使用者申請新增共用分類，管理員核准或拒絕。
 * 分類轉換時，一般使用者原有、共用分類裡沒有的分類也會變成申請（migrated = true），
 * 並記下原本用這個分類的書與願望，核准後自動歸回去。
 */
@Document("category_requests")
@CompoundIndex(name = "status_created", def = "{'status': 1, 'created_at': 1}")
@CompoundIndex(name = "user_created", def = "{'user_id': 1, 'created_at': -1}")
public class CategoryRequest {

    public static final String PENDING = "pending";
    public static final String APPROVED = "approved";
    public static final String REJECTED = "rejected";

    @Id
    public String id;
    @Field("user_id")
    public String userId;
    public String name;
    /** 申請說明（選填） */
    public String note;
    public String status;
    /** 拒絕原因（選填） */
    public String reason;
    /** 核准後對應的共用分類 */
    @Field("category_id")
    public String categoryId;
    /** 分類轉換產生的申請才有：原本用這個分類的書與願望，核准後套用 */
    @Field("book_ids")
    public List<String> bookIds = List.of();
    @Field("wish_ids")
    public List<String> wishIds = List.of();
    public boolean migrated;
    @Field("created_at")
    public Instant createdAt;
    @Field("decided_at")
    public Instant decidedAt;

    /** 管理員看的時候帶入申請人名稱 */
    @Transient
    public String userName;
}
