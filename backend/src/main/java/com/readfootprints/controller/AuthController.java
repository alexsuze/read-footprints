package com.readfootprints.controller;

import com.readfootprints.config.AuthFilter;
import com.readfootprints.model.User;
import com.readfootprints.service.TokenService;
import com.readfootprints.service.UserService;
import com.readfootprints.service.UserService.LoginResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 登入 API。/api/auth/google 不需通行證（AuthFilter 放行）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService service;
    private final TokenService tokens;

    public AuthController(UserService service, TokenService tokens) {
        this.service = service;
        this.tokens = tokens;
    }

    public record Renewed(String token) {}

    /**
     * 自動延長登入（2026-12-06）：前端每次打開網站呼叫一次。
     * 通行證剩不到 15 天就發一張新的 30 天通行證，否則 token 為 null（照用舊的）。
     * 能走到這裡代表 AuthFilter 已確認通行證有效、帳號使用中。
     */
    @PostMapping("/renew")
    public Renewed renew(@RequestAttribute(AuthFilter.USER) User user,
                         @RequestHeader("Authorization") String authorization) {
        String current = authorization.substring("Bearer ".length());
        return new Renewed(tokens.shouldRenew(current) ? tokens.issue(user.id) : null);
    }

    /** body：{ credential: Google 回傳的身分憑證 } */
    @PostMapping("/google")
    public LoginResult google(@RequestBody Map<String, String> body) {
        return service.login(body.get("credential"));
    }

    @GetMapping("/me")
    public User me(@RequestAttribute(AuthFilter.USER) User user) {
        return user;
    }

    /** body：{ list_columns: [...] }，回傳更新後的使用者 */
    @PutMapping("/me/list-columns")
    public User saveListColumns(@RequestAttribute(AuthFilter.USER) User user, @RequestBody ListColumns body) {
        return service.saveListColumns(user, body.listColumns());
    }

    public record ListColumns(List<String> listColumns) {}
}
