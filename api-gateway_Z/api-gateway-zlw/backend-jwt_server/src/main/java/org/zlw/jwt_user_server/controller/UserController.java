package org.zlw.jwt_user_server.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.zlw.client.core.ApiInvoker;
import org.zlw.client.core.ApiProtocol;
import org.zlw.client.core.ApiService;
import org.zlw.jwt_user_server.dto.UserInfo;
import org.zlw.jwt_user_server.model.User;
import org.zlw.jwt_user_server.service.UserService;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;
import java.util.Date;

@Slf4j
@RequiredArgsConstructor//构造器注入
@RestController//标记为控制器，响应json
@ApiService(serviceId = "backend-user-server", protocol = ApiProtocol.HTTP, patternPath = "/user/**")
public class UserController {
    @Value("${jwt.secret:${JWT_SECRET:local-dev-secret-change-me}}")
    private String secretKey;//JWT 签名密钥，与网关侧保持一致，可通过环境变量 JWT_SECRET 注入
    private static final String COOKIE_NAME = "user-jwt";//cookie名称
    private final UserService userService;//业务层处理业务逻辑。

    /**
     * 登录
     * 处理 /login 路径的 POST 请求
     * @param phoneNumer
     * @param code
     * @param response
     * @return
     * 参数：phoneNumber、code、HttpServletResponse。
     */
    @ApiInvoker(path = "/login")
    @PostMapping("/login")
    public UserInfo login(@RequestParam("phoneNumber") String phoneNumer,
                          @RequestParam("code") String code,
                          HttpServletResponse response) {
        User user = userService.login(phoneNumer, code);//手机号，验证码，校验
        var jwt = Jwts.builder()//生成jwt
                .setSubject(String.valueOf(user.getId()))//用户id
                .setIssuedAt(new Date())//当前时间
                .signWith(SignatureAlgorithm.HS256, secretKey)
                .compact();//生成jwt
        //成功后写jwt在cook里面
        response.addCookie(new Cookie(COOKIE_NAME, jwt));//JWT 添加到响应的 Cookie 中。
        return UserInfo.builder()//用户信息的 UserInfo 对象。
                .id(user.getId())
                .nickname(user.getNickname())
                .phoneNumber(user.getPhoneNumber())
                .build();
    }

    /**
     * 获取用户信息
     * 含有private前缀的路径，需要登录后才能访问。
     * @param userId
     * @return
     */
    @GetMapping("/private/user-info")
    public UserInfo getUserInfo(@RequestHeader("userId") String userId) {
//        log.info("userId :{}", userId);
        var user = userService.getUser(Long.parseLong(userId));//获取用户信息。
        return UserInfo.builder()
                .id(user.getId())
                .nickname(user.getNickname())
                .phoneNumber(user.getPhoneNumber())
                .build();
    }

}

