package com.readfootprints.service;

import com.readfootprints.model.Book;
import com.readfootprints.model.Category;
import com.readfootprints.model.User;
import com.readfootprints.model.Wish;
import com.readfootprints.model.WishCover;
import com.readfootprints.repository.CategoryRepository;
import com.readfootprints.repository.WishCoverRepository;
import com.readfootprints.repository.WishRepository;
import com.readfootprints.service.BookService.BookForm;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * 願望清單（2026-12-09）：只看得到自己的，別人的 id 一律 404。
 * 買到了：用書的表單建一本書（沒換書封就沿用願望的書封），成功後刪掉這筆願望。
 */
@Service
public class WishService {

    private static final int MAX_COVER = 1_000_000; // 同書籍

    private final WishRepository wishes;
    private final WishCoverRepository covers;
    private final CategoryRepository categories;
    private final BookService books;
    private final MongoTemplate mongo;

    public WishService(WishRepository wishes, WishCoverRepository covers, CategoryRepository categories,
                       BookService books, MongoTemplate mongo) {
        this.wishes = wishes;
        this.covers = covers;
        this.categories = categories;
        this.books = books;
        this.mongo = mongo;
    }

    public record WishForm(String title, String isbn, List<String> authors, List<String> translators,
                           String publisher, String publishDate, String categoryId, Integer wordCount,
                           String buyUrl, Integer price, String cover) {}

    public record Match(String id, String title) {}

    /** 重複檢查結果：書庫與願望清單裡同書名或同 ISBN 的項目 */
    public record Duplicates(List<Match> books, List<Match> wishes) {}

    public List<Wish> list(User me) {
        Map<String, String> names = categoryNames(me.id);
        List<Wish> list = wishes.findByUserIdOrderByCreatedAtDesc(me.id);
        for (Wish w : list) {
            w.categoryName = names.get(w.categoryId);
            // 縮圖功能之前就存在的願望：第一次列出時補做縮圖
            if (w.thumb == null) {
                String cover = covers.findById(w.id).map(c -> c.data).orElse(null);
                w.thumb = cover == null ? "" : Thumbnail.of(cover);
                wishes.save(w);
            }
        }
        return list;
    }

    public Wish get(User me, String id) {
        Wish w = owned(me, id);
        w.categoryName = categoryNames(me.id).get(w.categoryId);
        w.cover = covers.findById(id).map(c -> c.data).orElse(null);
        return w;
    }

    public Wish create(User me, WishForm f) {
        validate(me, f);
        Wish w = new Wish();
        w.userId = me.id;
        w.createdAt = Instant.now();
        apply(w, f);
        wishes.save(w);
        saveCover(w, f.cover());
        return w;
    }

    public Wish update(User me, String id, WishForm f) {
        Wish w = owned(me, id);
        validate(me, f);
        apply(w, f);
        wishes.save(w);
        saveCover(w, f.cover());
        return w;
    }

    public void delete(User me, String id) {
        Wish w = owned(me, id);
        wishes.delete(w);
        covers.deleteById(id);
    }

    /** 買到了：建書（價格、購買日期等用表單上的值），書封沒改就帶願望的，成功後刪掉願望 */
    public Book purchase(User me, String id, BookForm f) {
        Wish w = owned(me, id);
        String cover = f.cover() != null ? f.cover() : covers.findById(id).map(c -> c.data).orElse(null);
        BookForm withCover = new BookForm(f.title(), f.isbn(), f.authors(), f.translators(), f.publisher(),
                f.publishDate(), f.categoryId(), f.read(), f.readDate(), f.buyUrl(), f.price(), f.buyDate(),
                f.wordCount(), cover, f.reading(), f.readingSince());
        Book book = books.create(me, withCover);
        wishes.delete(w);
        covers.deleteById(id);
        return book;
    }

    /** 書名（忽略大小寫與前後空白）或 ISBN（忽略 - 與空白）相同就算重複；excludeId 是正在編輯的願望 */
    public Duplicates duplicates(User me, String title, String isbn, String excludeId) {
        String t = normTitle(title);
        String i = normIsbn(isbn);
        if (t.isEmpty() && i.isEmpty()) return new Duplicates(List.of(), List.of());
        Query q = new Query(where("user_id").is(me.id));
        q.fields().include("title", "isbn");
        List<Match> bookMatches = mongo.find(q, Book.class).stream()
                .filter(b -> same(t, i, b.title, b.isbn))
                .map(b -> new Match(b.id, b.title)).toList();
        List<Match> wishMatches = wishes.findByUserIdOrderByCreatedAtDesc(me.id).stream()
                .filter(w -> !w.id.equals(excludeId) && same(t, i, w.title, w.isbn))
                .map(w -> new Match(w.id, w.title)).toList();
        return new Duplicates(bookMatches, wishMatches);
    }

    static boolean same(String title, String isbn, String otherTitle, String otherIsbn) {
        return (!title.isEmpty() && title.equals(normTitle(otherTitle)))
                || (!isbn.isEmpty() && isbn.equals(normIsbn(otherIsbn)));
    }

    static String normTitle(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    static String normIsbn(String s) {
        return s == null ? "" : s.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    private void apply(Wish w, WishForm f) {
        w.title = f.title().trim();
        w.isbn = f.isbn();
        w.authors = clean(f.authors());
        w.translators = clean(f.translators());
        w.publisher = f.publisher();
        w.publishDate = f.publishDate();
        w.categoryId = f.categoryId() == null || f.categoryId().isBlank() ? null : f.categoryId();
        w.wordCount = f.wordCount();
        w.buyUrl = f.buyUrl();
        w.price = f.price();
    }

    /** cover：null 不變、空字串移除、其他為新書封 */
    private void saveCover(Wish w, String cover) {
        if (cover == null) return;
        if (cover.isEmpty()) covers.deleteById(w.id);
        else covers.save(new WishCover(w.id, cover));
        w.spineColor = SpineColor.of(cover);
        w.thumb = cover.isEmpty() ? "" : Thumbnail.of(cover);
        wishes.save(w);
    }

    private void validate(User me, WishForm f) {
        if (f.title() == null || f.title().isBlank()) throw badRequest("請填寫書名");
        if (f.title().length() > 200) throw badRequest("書名太長");
        if (f.price() != null && f.price() < 0) throw badRequest("價格不可為負數");
        if (f.wordCount() != null && f.wordCount() < 0) throw badRequest("字數不可為負數");
        if (f.cover() != null && !f.cover().isEmpty()) {
            if (!f.cover().startsWith("data:image/")) throw badRequest("書封格式不正確");
            if (f.cover().length() > MAX_COVER) throw badRequest("書封太大");
        }
        if (f.categoryId() != null && !f.categoryId().isBlank()
                && categories.findById(f.categoryId()).filter(c -> me.id.equals(c.userId)).isEmpty()) {
            throw badRequest("找不到此分類");
        }
    }

    private Wish owned(User me, String id) {
        return wishes.findById(id).filter(w -> me.id.equals(w.userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此願望"));
    }

    private Map<String, String> categoryNames(String owner) {
        return categories.findByUserIdOrderByNameAsc(owner).stream()
                .collect(Collectors.toMap(c -> c.id, (Category c) -> c.name));
    }

    private static List<String> clean(List<String> names) {
        return names == null ? List.of() : names.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
