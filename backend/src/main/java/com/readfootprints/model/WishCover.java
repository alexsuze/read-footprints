package com.readfootprints.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** 願望的書封 Base64 data URL，_id 等於願望的 id（同 book_covers）。 */
@Document("wish_covers")
public class WishCover {

    @Id
    public String id;
    public String data;

    public WishCover() {}

    public WishCover(String id, String data) {
        this.id = id;
        this.data = data;
    }
}
