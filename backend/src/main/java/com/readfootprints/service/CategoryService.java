package com.readfootprints.service;

import com.readfootprints.model.Book;
import com.readfootprints.model.Category;
import com.readfootprints.model.CategoryRequest;
import com.readfootprints.model.User;
import com.readfootprints.model.Wish;
import com.readfootprints.repository.CategoryRepository;
import com.readfootprints.repository.CategoryRequestRepository;
import com.readfootprints.repository.UserRepository;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.data.mongodb.core.query.Criteria.where;

/**
 * 分類管理（規劃書 4.6）。2026-12-10 起全站共用一套，只有管理員能新增、改名、刪除；
 * 刪除後所有人用這個分類的書與願望都變未分類。
 * 改版前每人各自的舊分類在「分類轉換」前仍看得到、選得到，轉換後就只剩共用分類。
 */
@Service
public class CategoryService {

    public static final int MAX_NAME = 30;

    private final CategoryRepository repo;
    private final CategoryRequestRepository requests;
    private final UserRepository users;
    private final UserService userService;
    private final MongoTemplate mongo;

    public CategoryService(CategoryRepository repo, CategoryRequestRepository requests, UserRepository users,
                           UserService userService, MongoTemplate mongo) {
        this.repo = repo;
        this.requests = requests;
        this.users = users;
        this.userService = userService;
        this.mongo = mongo;
    }

    /** 共用分類，加上自己還沒轉換的舊分類 */
    public List<Category> list(User me) {
        List<Category> all = new ArrayList<>(repo.findByUserIdIsNullOrderByNameAsc());
        all.addAll(repo.findByUserIdOrderByNameAsc(me.id));
        all.sort(Comparator.comparing(c -> c.name));
        return all;
    }

    /** 分類 id → 名稱：共用分類 + 書主還沒轉換的舊分類 */
    public Map<String, String> names(String owner) {
        Map<String, String> names = new HashMap<>();
        repo.findByUserIdIsNullOrderByNameAsc().forEach(c -> names.put(c.id, c.name));
        if (owner != null) repo.findByUserIdOrderByNameAsc(owner).forEach(c -> names.put(c.id, c.name));
        return names;
    }

    /** 書或願望能不能用這個分類：共用分類，或自己的舊分類 */
    public boolean usable(User me, String id) {
        return repo.findById(id).filter(c -> c.userId == null || c.userId.equals(me.id)).isPresent();
    }

    public Category create(User me, String name) {
        UserService.requireAdmin(me);
        Category c = new Category();
        c.name = validName(me, name, null);
        return repo.save(c);
    }

    public Category rename(User me, String id, String name) {
        UserService.requireAdmin(me);
        Category c = editable(me, id);
        String next = name == null ? "" : name.trim();
        if (next.equals(c.name)) return c;
        c.name = validName(me, next, c.id);
        return repo.save(c);
    }

    /** 刪除前顯示「共 N 本書使用中（含其他使用者）」 */
    public record Usage(long books, long wishes, long otherUsersBooks) {}

    public Usage usage(User me, String id) {
        UserService.requireAdmin(me);
        Category c = editable(me, id);
        long books = mongo.count(new Query(where("categoryId").is(c.id)), Book.class);
        long mine = mongo.count(new Query(where("categoryId").is(c.id).and("userId").is(me.id)), Book.class);
        return new Usage(books, mongo.count(new Query(where("categoryId").is(c.id)), Wish.class), books - mine);
    }

    public void delete(User me, String id) {
        UserService.requireAdmin(me);
        Category c = editable(me, id);
        repo.delete(c);
        Query used = new Query(where("categoryId").is(c.id));
        mongo.updateMulti(used, new Update().unset("categoryId"), Book.class);
        mongo.updateMulti(used, new Update().unset("categoryId"), Wish.class);
    }

    /** 同名（不分大小寫）的共用分類 */
    public Category findShared(String name) {
        String key = key(name);
        return repo.findByUserIdIsNullOrderByNameAsc().stream().filter(c -> key(c.name).equals(key)).findFirst().orElse(null);
    }

    /** 核准申請：已經有同名共用分類就直接用，沒有才新增 */
    Category ensureShared(String name) {
        Category c = findShared(name);
        if (c != null) return c;
        c = new Category();
        c.name = name.trim();
        return repo.save(c);
    }

    static String key(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    static String checkName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > MAX_NAME) throw badRequest("分類名稱需為 1 到 " + MAX_NAME + " 字");
        return n;
    }

    private String validName(User me, String name, String selfId) {
        String n = checkName(name);
        boolean taken = list(me).stream().anyMatch(c -> !c.id.equals(selfId) && key(c.name).equals(key(n)));
        if (taken) throw new ResponseStatusException(HttpStatus.CONFLICT, "已有此分類");
        return n;
    }

    /** 管理員能改共用分類，以及自己還沒轉換的舊分類 */
    private Category editable(User me, String id) {
        return repo.findById(id).filter(c -> c.userId == null || c.userId.equals(me.id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此分類"));
    }

    // ---------- 分類轉換（一次性）：每人各自的舊分類 → 共用分類 ----------

    /** merge：併入同名共用分類；shared：管理員的分類直接變共用；request：轉成分類申請 */
    public record PlanItem(String categoryId, String name, String userId, String userName, boolean admin,
                           long books, long wishes, String action) {}

    public List<PlanItem> migrationPlan(User me) {
        UserService.requireAdmin(me);
        User admin = userService.admin();
        List<Category> legacy = repo.findByUserIdIsNotNull();
        if (legacy.isEmpty()) return List.of();
        Map<String, String> actions = plan(legacy, sharedKeys(), admin == null ? me.id : admin.id);
        Map<String, User> owners = users.findAllById(legacy.stream().map(c -> c.userId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(u -> u.id, Function.identity()));
        return legacy.stream()
                .map(c -> {
                    User u = owners.get(c.userId);
                    Query used = new Query(where("userId").is(c.userId).and("categoryId").is(c.id));
                    return new PlanItem(c.id, c.name, c.userId, u == null ? "（已刪除的使用者）" : display(u),
                            u != null && u.admin, mongo.count(used, Book.class), mongo.count(used, Wish.class),
                            actions.get(c.id));
                })
                .sorted(Comparator.comparing((PlanItem p) -> !p.admin()).thenComparing(PlanItem::userName)
                        .thenComparing(PlanItem::name))
                .toList();
    }

    public record MigrationResult(int shared, int merged, int requested) {}

    public MigrationResult migrate(User me) {
        UserService.requireAdmin(me);
        List<Category> legacy = new ArrayList<>(repo.findByUserIdIsNotNull());
        // 管理員的先做，其他人才能併進管理員轉過來的共用分類
        legacy.sort(Comparator.comparing((Category c) -> !c.userId.equals(me.id)));
        Map<String, String> actions = plan(legacy, sharedKeys(), me.id);
        int shared = 0, merged = 0, requested = 0;
        for (Category c : legacy) {
            switch (actions.get(c.id)) {
                case "shared" -> {
                    c.userId = null;
                    repo.save(c);
                    shared++;
                }
                case "merge" -> {
                    Category target = findShared(c.name);
                    Query used = new Query(where("userId").is(c.userId).and("categoryId").is(c.id));
                    mongo.updateMulti(used, new Update().set("categoryId", target.id), Book.class);
                    mongo.updateMulti(used, new Update().set("categoryId", target.id), Wish.class);
                    repo.delete(c);
                    merged++;
                }
                default -> {
                    Query used = new Query(where("userId").is(c.userId).and("categoryId").is(c.id));
                    CategoryRequest r = new CategoryRequest();
                    r.userId = c.userId;
                    r.name = c.name;
                    r.note = "改版前原有的分類（系統轉換）";
                    r.status = CategoryRequest.PENDING;
                    r.migrated = true;
                    r.bookIds = mongo.find(used, Book.class).stream().map(b -> b.id).toList();
                    r.wishIds = mongo.find(used, Wish.class).stream().map(w -> w.id).toList();
                    r.createdAt = Instant.now();
                    requests.save(r);
                    mongo.updateMulti(used, new Update().unset("categoryId"), Book.class);
                    mongo.updateMulti(used, new Update().unset("categoryId"), Wish.class);
                    repo.delete(c);
                    requested++;
                }
            }
        }
        return new MigrationResult(shared, merged, requested);
    }

    /**
     * 每個舊分類怎麼處理。名稱比對不分大小寫：
     * 管理員的分類與共用分類同名就併入，否則直接變共用；
     * 其他人的分類與（轉換後的）共用分類同名就併入，否則轉成申請。
     */
    static Map<String, String> plan(List<Category> legacy, Set<String> sharedKeys, String adminId) {
        Set<String> finalKeys = new HashSet<>(sharedKeys);
        Map<String, String> actions = new HashMap<>();
        for (Category c : legacy) {
            if (!c.userId.equals(adminId)) continue;
            actions.put(c.id, finalKeys.add(key(c.name)) ? "shared" : "merge");
        }
        for (Category c : legacy) {
            if (c.userId.equals(adminId)) continue;
            actions.put(c.id, finalKeys.contains(key(c.name)) ? "merge" : "request");
        }
        return actions;
    }

    private Set<String> sharedKeys() {
        return repo.findByUserIdIsNullOrderByNameAsc().stream().map(c -> key(c.name)).collect(Collectors.toSet());
    }

    static String display(User u) {
        return u.name == null || u.name.isBlank() ? u.email : u.name;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
