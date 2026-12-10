package com.readfootprints.controller;

import com.readfootprints.config.AuthFilter;
import com.readfootprints.model.CategoryRequest;
import com.readfootprints.model.User;
import com.readfootprints.service.CategoryRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 分類申請 API（2026-12-10）。 */
@RestController
@RequestMapping("/api/category-requests")
public class CategoryRequestController {

    private final CategoryRequestService service;

    public CategoryRequestController(CategoryRequestService service) {
        this.service = service;
    }

    @GetMapping
    public List<CategoryRequest> mine(@RequestAttribute(AuthFilter.USER) User me) {
        return service.mine(me);
    }

    /** 管理員：待審核 */
    @GetMapping("/pending")
    public List<CategoryRequest> pending(@RequestAttribute(AuthFilter.USER) User me) {
        return service.pending(me);
    }

    /** body：{ name, note } */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryRequest create(@RequestAttribute(AuthFilter.USER) User me,
                                  @RequestBody CategoryRequestService.RequestForm form) {
        return service.create(me, form);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id) {
        service.withdraw(me, id);
    }

    @PostMapping("/{id}/approve")
    public CategoryRequest approve(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id) {
        return service.approve(me, id);
    }

    /** body：{ reason }（選填） */
    @PostMapping("/{id}/reject")
    public CategoryRequest reject(@RequestAttribute(AuthFilter.USER) User me, @PathVariable String id,
                                  @RequestBody(required = false) Map<String, String> body) {
        return service.reject(me, id, body == null ? null : body.get("reason"));
    }
}
