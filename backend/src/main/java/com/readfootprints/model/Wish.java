package com.readfootprints.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

/**
 * 願望清單（2026-12-09）：想買的書，欄位跟書一樣（沒有閱讀狀態與購買日期）。
 * 只有自己看得到；「買到了」會變成一本書加進書庫，願望直接刪掉。書封另存 wish_covers。
 */
@Document("wishes")
public class Wish {

    @Id
    public String id;
    @Indexed
    @Field("user_id")
    public String userId;
    public String title;
    public String isbn;
    public List<String> authors = List.of();
    public List<String> translators = List.of();
    public String publisher;
    @Field("publish_date")
    public String publishDate;
    @Field("category_id")
    public String categoryId;
    @Field("word_count")
    public Integer wordCount;
    @Field("buy_url")
    public String buyUrl;
    /** 看到時的價格，買到時可以改成實際價格 */
    public Integer price;
    /** 由書封算出的主色，清單卡片的色塊用 */
    @Field("spine_color")
    public String spineColor;
    /** 清單用的小縮圖（寬 120px JPEG data URL）；null = 還沒產生，"" = 讀不了的格式 */
    public String thumb;
    @Field("created_at")
    public Instant createdAt;

    @Transient
    public String categoryName;
    /** 只有單筆 API 會帶 */
    @Transient
    public String cover;
}
