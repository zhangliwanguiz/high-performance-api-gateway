package org.zlw.core;

import io.jsonwebtoken.Jwt;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.impl.DefaultClaims;
import org.junit.Test;

import java.util.Date;

public class JwtTest {

    @Test
    public void jwt() {
        String secretKey = System.getenv().getOrDefault("JWT_SECRET", "local-dev-secret-change-me");
        String token = Jwts.builder()
                .setSubject("10000")//用户id
                .setIssuedAt(new Date())//时间
                .signWith(SignatureAlgorithm.HS256, secretKey)//签名算法
                .compact();//生成token、
        /**
         * .分隔
         *1. header头
         * 2. payload负载
         * 3. signature签名
         */
        System.out.println(token);

        Jwt jwt = Jwts.parser().setSigningKey(secretKey).parse(token);
        System.out.println(jwt);
        String subject = ((DefaultClaims) jwt.getBody()).getSubject();
        System.out.println(subject);
    }
}