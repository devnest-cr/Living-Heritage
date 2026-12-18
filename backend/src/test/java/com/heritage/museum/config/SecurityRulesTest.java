package com.heritage.museum.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.TestSupport;
import com.heritage.museum.entity.Role;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.JwtService;

/**
 * SecurityConfig 的路径级权限：只加载安全配置和一个接住所有 /api/** 的探测 Controller，
 * 通过即 200，未登录 401，角色不够 403。方法上的 @PreAuthorize（如只有编辑能新建）不在这里测。
 */
@WebMvcTest(controllers = SecurityRulesTest.ProbeController.class)
@Import({ SecurityConfig.class, SecurityRulesTest.ProbeController.class })
class SecurityRulesTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @RestController
    static class ProbeController {

        @RequestMapping("/api/**")
        String ok() {
            return "ok";
        }
    }

    @ParameterizedTest(name = "{2} {0} {1} -> {3}")
    @CsvSource({
            // 前台公开浏览
            "GET,  /api/items,                       ANONYMOUS, 200",
            "GET,  /api/items/1,                     ANONYMOUS, 200",
            "POST, /api/items,                       ANONYMOUS, 401",
            "GET,  /api/inheritors/1,                ANONYMOUS, 200",
            "GET,  /api/exhibitions,                 ANONYMOUS, 200",
            "GET,  /api/categories,                  ANONYMOUS, 200",
            "GET,  /api/slots,                       ANONYMOUS, 200",
            "GET,  /api/stats/public/overview,       ANONYMOUS, 200",
            "GET,  /api/comments,                    ANONYMOUS, 200",
            // 认证
            "POST, /api/auth/login,                  ANONYMOUS, 200",
            "POST, /api/auth/register,               ANONYMOUS, 200",
            "GET,  /api/auth/me,                     ANONYMOUS, 401",
            "GET,  /api/auth/me,                     USER,      200",
            // 个人功能：登录即可
            "GET,  /api/comments/mine,               ANONYMOUS, 401",
            "GET,  /api/comments/mine,               USER,      200",
            "POST, /api/comments,                    ANONYMOUS, 401",
            "POST, /api/comments,                    USER,      200",
            "POST, /api/favorites,                   USER,      200",
            "POST, /api/reservations,                ANONYMOUS, 401",
            "POST, /api/reservations,                USER,      200",
            // 媒体：读取公开，上传和媒体库限编辑/管理员
            "GET,  /api/media/5/stream,              ANONYMOUS, 200",
            "GET,  /api/media/5/thumbnail,           ANONYMOUS, 200",
            "GET,  /api/media/5,                     ANONYMOUS, 401",
            "GET,  /api/media,                       USER,      403",
            "POST, /api/media/merge,                 AUDITOR,   403",
            "POST, /api/media/merge,                 EDITOR,    200",
            "POST, /api/media/merge,                 ADMIN,     200",
            // 内容后台
            "GET,  /api/admin/items,                 ANONYMOUS, 401",
            "GET,  /api/admin/items,                 USER,      403",
            "GET,  /api/admin/items,                 EDITOR,    200",
            "GET,  /api/admin/inheritors,            AUDITOR,   200",
            "GET,  /api/admin/exhibitions,           ADMIN,     200",
            // 审核台
            "GET,  /api/admin/audits/pending,        USER,      403",
            "GET,  /api/admin/audits/pending,        EDITOR,    403",
            "GET,  /api/admin/audits/pending,        AUDITOR,   200",
            "GET,  /api/admin/audits/pending,        ADMIN,     200",
            // 系统管理：仅管理员
            "GET,  /api/admin/users,                 EDITOR,    403",
            "GET,  /api/admin/users,                 AUDITOR,   403",
            "GET,  /api/admin/users,                 ADMIN,     200",
            "POST, /api/admin/slots,                 AUDITOR,   403",
            "POST, /api/admin/slots,                 ADMIN,     200",
            "GET,  /api/admin/categories,            EDITOR,    403",
            "GET,  /api/admin/stats/overview,        AUDITOR,   403",
            "GET,  /api/admin/stats/overview,        ADMIN,     200",
            "POST, /api/admin/reservations/verify,   EDITOR,    403",
            "POST, /api/admin/reservations/verify,   ADMIN,     200"
    })
    void pathRules(String method, String path, String role, int expected) throws Exception {
        MockHttpServletRequestBuilder req = request(HttpMethod.valueOf(method), path);
        if (!"ANONYMOUS".equals(role)) {
            CurrentUser me = new CurrentUser(1L, "tester", Role.valueOf(role));
            req = req.with(authentication(TestSupport.authentication(me)));
        }
        mvc.perform(req).andExpect(status().is(expected));
    }
}
