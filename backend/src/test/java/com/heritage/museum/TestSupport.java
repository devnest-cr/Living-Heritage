package com.heritage.museum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Role;
import com.heritage.museum.entity.User;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.security.CurrentUser;

/** 单元测试共用的小工具：模拟登录、构造实体、断言业务异常的状态码。 */
public final class TestSupport {

    private TestSupport() {
    }

    /** 以指定身份登录（写入 SecurityContext），测试结束后要调用 SecurityContextHolder.clearContext()。 */
    public static CurrentUser login(Long id, String username, Role role) {
        CurrentUser me = new CurrentUser(id, username, role);
        SecurityContextHolder.getContext().setAuthentication(authentication(me));
        return me;
    }

    public static UsernamePasswordAuthenticationToken authentication(CurrentUser me) {
        return new UsernamePasswordAuthenticationToken(me, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + me.role().name())));
    }

    /** 用 mock 代替 User 实体，只提供 id / 用户名 / 昵称。 */
    public static User user(Long id, String name) {
        User u = mock(User.class);
        when(u.getId()).thenReturn(id);
        when(u.getUsername()).thenReturn(name);
        when(u.getNickname()).thenReturn(name);
        return u;
    }

    /** id 和 version 由 JPA 维护、没有 setter，测试里用反射写入。 */
    public static HeritageItem item(Long id, ContentStatus status, User creator, int version) {
        HeritageItem item = new HeritageItem();
        ReflectionTestUtils.setField(item, "id", id);
        ReflectionTestUtils.setField(item, "version", version);
        item.setName("苏绣");
        item.setStatus(status);
        item.setCreator(creator);
        return item;
    }

    /** 断言抛出 BusinessException 且状态码符合预期，返回异常便于继续检查提示信息。 */
    public static BusinessException expectBusinessError(ThrowingCallable call, int code) {
        Throwable t = catchThrowable(call);
        assertThat(t).isInstanceOf(BusinessException.class);
        BusinessException e = (BusinessException) t;
        assertThat(e.getCode()).as(e.getMessage()).isEqualTo(code);
        return e;
    }
}
