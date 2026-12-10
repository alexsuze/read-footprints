package com.readfootprints.service;

import com.readfootprints.config.AppProperties;
import com.readfootprints.model.Book;
import com.readfootprints.model.Category;
import com.readfootprints.model.CategoryRequest;
import com.readfootprints.model.User;
import com.readfootprints.model.Wish;
import com.readfootprints.repository.CategoryRequestRepository;
import com.readfootprints.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * 分類申請（2026-12-10）：一般使用者申請新增共用分類，寄信通知管理員；
 * 管理員在設定頁核准（加入共用分類）或拒絕（原因選填）；申請人審核前可撤回。
 * 同一個名稱（不分大小寫）審核中時不能重複申請。
 */
@Service
public class CategoryRequestService {

    static final int MAX_TEXT = 200;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");
    private static final Logger log = LoggerFactory.getLogger(CategoryRequestService.class);

    private final CategoryRequestRepository repo;
    private final CategoryService categories;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final EmailService email;
    private final AppProperties props;

    public CategoryRequestService(CategoryRequestRepository repo, CategoryService categories, UserRepository users,
                                  MongoTemplate mongo, EmailService email, AppProperties props) {
        this.repo = repo;
        this.categories = categories;
        this.users = users;
        this.mongo = mongo;
        this.email = email;
        this.props = props;
    }

    public record RequestForm(String name, String note) {}

    /** 自己的申請，新的在前 */
    public List<CategoryRequest> mine(User me) {
        return repo.findByUserIdOrderByCreatedAtDesc(me.id);
    }

    /** 管理員：待審核的申請，舊的在前，帶申請人名稱 */
    public List<CategoryRequest> pending(User me) {
        UserService.requireAdmin(me);
        List<CategoryRequest> list = repo.findByStatusOrderByCreatedAtAsc(CategoryRequest.PENDING);
        Map<String, User> owners = users.findAllById(list.stream().map(r -> r.userId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(u -> u.id, Function.identity()));
        list.forEach(r -> {
            User u = owners.get(r.userId);
            r.userName = u == null ? "（已刪除的使用者）" : CategoryService.display(u);
        });
        return list;
    }

    public CategoryRequest create(User me, RequestForm f) {
        if (me.admin) throw badRequest("管理員可以直接新增分類");
        String name = CategoryService.checkName(f == null ? null : f.name());
        String note = f.note() == null ? "" : f.note().trim();
        if (note.length() > MAX_TEXT) throw badRequest("說明最多 " + MAX_TEXT + " 字");
        Category existing = categories.findShared(name);
        if (existing != null) throw conflict("已有「%s」分類，直接選用即可".formatted(existing.name));
        boolean pendingSame = repo.findByStatusOrderByCreatedAtAsc(CategoryRequest.PENDING).stream()
                .anyMatch(r -> CategoryService.key(r.name).equals(CategoryService.key(name)));
        if (pendingSame) throw conflict("「%s」已經有人申請，正在審核中".formatted(name));
        CategoryRequest r = new CategoryRequest();
        r.userId = me.id;
        r.name = name;
        r.note = note;
        r.status = CategoryRequest.PENDING;
        r.createdAt = Instant.now();
        repo.save(r);
        notifyAdmin(me, r);
        return r;
    }

    /** 申請人撤回：只有審核中的可以撤回，直接刪掉 */
    public void withdraw(User me, String id) {
        CategoryRequest r = repo.findById(id).filter(x -> me.id.equals(x.userId)).orElseThrow(CategoryRequestService::notFound);
        if (!CategoryRequest.PENDING.equals(r.status)) throw conflict("已審核的申請不能撤回");
        repo.delete(r);
    }

    /** 核准：加入共用分類（已有同名就直接用）；轉換來的申請把原本的書與願望歸回這個分類 */
    public CategoryRequest approve(User me, String id) {
        UserService.requireAdmin(me);
        CategoryRequest r = pendingOne(id);
        Category c = categories.ensureShared(r.name);
        if (!r.bookIds.isEmpty()) {
            mongo.updateMulti(new Query(where("id").in(r.bookIds).and("userId").is(r.userId).and("categoryId").is(null)),
                    new Update().set("categoryId", c.id), Book.class);
        }
        if (!r.wishIds.isEmpty()) {
            mongo.updateMulti(new Query(where("id").in(r.wishIds).and("userId").is(r.userId).and("categoryId").is(null)),
                    new Update().set("categoryId", c.id), Wish.class);
        }
        r.status = CategoryRequest.APPROVED;
        r.categoryId = c.id;
        r.decidedAt = Instant.now();
        return repo.save(r);
    }

    public CategoryRequest reject(User me, String id, String reason) {
        UserService.requireAdmin(me);
        CategoryRequest r = pendingOne(id);
        String text = reason == null ? "" : reason.trim();
        if (text.length() > MAX_TEXT) throw badRequest("原因最多 " + MAX_TEXT + " 字");
        r.status = CategoryRequest.REJECTED;
        r.reason = text;
        r.decidedAt = Instant.now();
        return repo.save(r);
    }

    private CategoryRequest pendingOne(String id) {
        CategoryRequest r = repo.findById(id).orElseThrow(CategoryRequestService::notFound);
        if (!CategoryRequest.PENDING.equals(r.status)) throw conflict("這筆申請已經審核過了");
        return r;
    }

    /** 寄信通知管理員；寄不出去只記錄，不影響申請 */
    private void notifyAdmin(User me, CategoryRequest r) {
        String to = props.auth().adminEmail();
        if (to == null || to.isBlank()) return;
        String who = CategoryService.display(me);
        String link = props.frontendUrl() + "#/settings?tab=categories";
        String when = r.createdAt.atZone(UserService.ZONE).format(WHEN);
        String note = r.note.isEmpty() ? "（沒有填）" : r.note;
        String html = """
                <div style="font-family:sans-serif;line-height:1.6;color:#2B2A28">
                <h2 style="margin:0 0 12px">有新的分類申請</h2>
                <p>分類名稱：%s<br>申請人：%s<br>說明：%s<br>時間：%s（台北時間）</p>
                <p><a href="%s" style="display:inline-block;padding:10px 18px;border-radius:5px;background:#8B6B4A;color:#F5F0E6;text-decoration:none">前往分類管理審核</a></p>
                </div>""".formatted(HtmlUtils.htmlEscape(r.name), HtmlUtils.htmlEscape(who), HtmlUtils.htmlEscape(note),
                when, HtmlUtils.htmlEscape(link));
        String text = "有新的分類申請\n分類名稱：%s\n申請人：%s\n說明：%s\n時間：%s（台北時間）\n前往分類管理審核：%s"
                .formatted(r.name, who, note, when, link);
        try {
            email.send(to.trim(), "[分類申請] %s 申請新增分類「%s」".formatted(who, r.name), html, text);
        } catch (IllegalStateException e) {
            log.warn("分類申請通知寄送失敗", e);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此申請");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
