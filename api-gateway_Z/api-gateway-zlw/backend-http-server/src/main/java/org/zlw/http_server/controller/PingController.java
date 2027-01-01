package org.zlw.http_server.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.zlw.client.core.ApiInvoker;
import org.zlw.client.core.ApiProperties;
import org.zlw.client.core.ApiProtocol;
import org.zlw.client.core.ApiService;

/**
 * 演示接口：通过网关访问时返回 pong 及实例端口，便于观察负载均衡与灰度路由效果
 */
@Slf4j
@RestController
@ApiService(serviceId = "backend-http-server", protocol = ApiProtocol.HTTP, patternPath = "/http-server/**")
public class PingController {

    /**
     * 配置文件映射
     */
    @Autowired
    private ApiProperties apiProperties;

    @Value("${server.port}")
    private int port;

    @ApiInvoker(path = "/http-server/ping")
    @GetMapping("/http-server/ping")
    public String ping() {
        return "pong from port " + port;
    }
}
