package com.readfootprints.service;

import com.readfootprints.model.Category;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CategoryServiceTest {

    private static Category cat(String id, String user, String name) {
        Category c = new Category();
        c.id = id;
        c.userId = user;
        c.name = name;
        return c;
    }

    @Test
    void adminCategoriesBecomeSharedOthersMergeOrRequest() {
        List<Category> legacy = List.of(
                cat("a1", "admin", "推理"), cat("a2", "admin", "科幻"), cat("a3", "admin", "散文"),
                cat("u1", "bob", "推理"), cat("u2", "bob", "SciFi"), cat("u3", "bob", "漫畫"),
                cat("u4", "amy", "散文 "), cat("u5", "amy", "漫畫"));
        Map<String, String> plan = CategoryService.plan(legacy, Set.of("scifi", "散文"), "admin");
        assertEquals("shared", plan.get("a1"));
        assertEquals("shared", plan.get("a2"));
        assertEquals("merge", plan.get("a3"), "管理員的分類與現有共用分類同名就併入");
        assertEquals("merge", plan.get("u1"), "與管理員轉過來的分類同名");
        assertEquals("merge", plan.get("u2"), "不分大小寫");
        assertEquals("request", plan.get("u3"));
        assertEquals("merge", plan.get("u4"), "忽略前後空白");
        assertEquals("request", plan.get("u5"), "兩個人都有、共用沒有的分類各自變申請");
    }

    @Test
    void adminDuplicateNamesMergeIntoFirst() {
        Map<String, String> plan = CategoryService.plan(
                List.of(cat("a1", "admin", "Dune"), cat("a2", "admin", "dune")), Set.of(), "admin");
        assertEquals("shared", plan.get("a1"));
        assertEquals("merge", plan.get("a2"));
    }
}
