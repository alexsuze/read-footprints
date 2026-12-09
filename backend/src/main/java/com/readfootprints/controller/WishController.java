package com.readfootprints.controller;

import com.readfootprints.config.AuthFilter;
import com.readfootprints.model.Book;
import com.readfootprints.model.User;
import com.readfootprints.model.Wish;
import com.readfootprints.service.BookService.BookForm;
import com.readfootprints.service.WishService;
import com.readfootprints.service.WishService.Duplicates;
import com.readfootprints.service.WishService.WishForm;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 願望清單 API（2026-12-09）。 */
@RestController
@RequestMapping("/api/wishes")
public class WishController {

    private final WishService service;

    public WishController(WishService service) {
        this.service = service;
    }

    @GetMapping
    public List<Wish> list(@RequestAttribute(AuthFilter.USER) User me) {
        return service.list(me);
    }

    /** 新增 / 修改願望或買到時檢查重複；exclude 是正在編輯的願望 id */
    @GetMapping("/duplicates")
    public Duplicates duplicates(@RequestAttribute(AuthFilter.USER) User me,
                                 @RequestParam(required = false) String title,
                                 @RequestParam(required = false) String isbn,
                                 @RequestParam(required = false) String exclude) {
        return service.duplicates(me, title, isbn, exclude);
    }

    @GetMapping("/{id}")
    public Wish get(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id) {
        return service.get(me, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Wish create(@RequestAttribute(AuthFilter.USER) User me, @RequestBody WishForm form) {
        return service.create(me, form);
    }

    @PutMapping("/{id}")
    public Wish update(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id, @RequestBody WishForm form) {
        return service.update(me, id, form);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id) {
        service.delete(me, id);
    }

    /** 買到了：body 是書的表單，建好書後刪掉願望，回傳新書 */
    @PostMapping("/{id}/purchase")
    @ResponseStatus(HttpStatus.CREATED)
    public Book purchase(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id, @RequestBody BookForm form) {
        return service.purchase(me, id, form);
    }
}
