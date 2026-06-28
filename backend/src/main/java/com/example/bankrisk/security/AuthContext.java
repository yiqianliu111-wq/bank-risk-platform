package com.example.bankrisk.security;

import com.example.bankrisk.exception.ApiException;

public final class AuthContext {
    private static final ThreadLocal<UserPrincipal> CURRENT = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(UserPrincipal user) {
        CURRENT.set(user);
    }

    public static UserPrincipal current() {
        UserPrincipal user = CURRENT.get();
        if (user == null) {
            throw new ApiException(401, "未登录或登录状态已失效");
        }
        return user;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
