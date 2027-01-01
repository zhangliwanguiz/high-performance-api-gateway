package org.zlw.core.filter.user;

import io.jsonwebtoken.Jwt;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.impl.DefaultClaims;
//import io.netty.handler.codec.http.cookie.Cookie;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.zlw.common.enums.ResponseCode;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.Config;
import org.zlw.core.ConfigLoader;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.filter.Filter;
import org.zlw.core.filter.FilterAspect;

import static org.zlw.common.constants.FilterConst.*;

@Slf4j
@FilterAspect(id= USER_AUTH_FILTER_ID,
        name = USER_AUTH_FILTER_NAME,
        order =USER_AUTH_FILTER_ORDER )
public class UserAuthFilter implements Filter {
    private static final String DEFAULT_SECRET = "local-dev-secret-change-me";
    private static final String COOKIE_NAME = "user-jwt";//cookie名称
    @Override
    public void doFilter(GatewayContext ctx) throws Exception {
        //检查是否需要用户鉴权（配置里面是否配置了该过滤器）
        if (ctx.getRule().getFilterConfig(USER_AUTH_FILTER_ID) == null) {
            return;
        }
        // 从 Cookie 中获取 token；未携带 Cookie 或 token 为空均视为未登录
        io.netty.handler.codec.http.cookie.Cookie cookie = ctx.getRequest().getCookie(COOKIE_NAME);
        String token = cookie == null ? null : cookie.value();
        if (StringUtils.isBlank(token)) {
            throw new ResponseException(ResponseCode.UNAUTHORIZED);// 未登录
        }

        try {
            //解析用户id
            long userId = parseUserId(token);
            //把用户id传给下游，放入上下文中，在构建请求的时候运用
            ctx.getRequest().setUserId(userId);
        } catch (Exception e) {
            throw new ResponseException(ResponseCode.UNAUTHORIZED);//未登录
        }

    }

    /**
     * 解析得到用户id
     * @param token
     * @return
     */
    private long parseUserId(String token) {
        String secretKey = System.getenv("JWT_SECRET");
        if (StringUtils.isBlank(secretKey)) {
            Config config = ConfigLoader.getConfig();
            secretKey = config == null ? DEFAULT_SECRET : config.getJwtSecret();
        }
        Jwt jwt = Jwts.parser().setSigningKey(secretKey).parse(token);//通过密钥解析token
        return Long.parseLong(((DefaultClaims)jwt.getBody()).getSubject());//获取用户id
    }
}

