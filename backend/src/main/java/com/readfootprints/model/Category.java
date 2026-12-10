package com.readfootprints.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * 分類。規劃書第 8 節、4.6。
 * 2026-12-10 改為全站共用：userId 為 null 的是共用分類，只有管理員能增刪改，一般使用者用「分類申請」提出。
 * userId 有值的是改版前每人各自的舊分類，管理員在設定頁執行「分類轉換」後就不會再有。
 */
@Document("categories")
@CompoundIndex(name = "owner_name", def = "{'user_id': 1, 'name': 1}", unique = true)
public class Category {

    @Id
    public String id;
    @Field("user_id")
    public String userId;
    public String name;
    @Field("legacy_id")
    public Integer legacyId; // 1.0 的 id，匯入時用；匯入功能已移除，舊資料保留
}
