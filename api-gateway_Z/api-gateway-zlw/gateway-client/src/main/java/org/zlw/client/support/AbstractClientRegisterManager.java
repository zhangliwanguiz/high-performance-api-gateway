package org.zlw.client.support;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.zlw.client.core.ApiProperties;
import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;
import org.zlw.register_center_api.RegisterCenter;

import java.util.ServiceLoader;

/**
 * 公共的属性封装在这里
 * 抽象的注册管理器
 * 用于不同协议的支持
 */
@Slf4j
public abstract class AbstractClientRegisterManager {
    /**
     * 需要一个配置
     */
    @Getter
    private ApiProperties apiProperties;
    /**
     * 注册中心客户端
     */
    private RegisterCenter registerCenter;

    protected AbstractClientRegisterManager(ApiProperties apiProperties) {
        this.apiProperties = apiProperties;

        //初始化注册中心对象
        ServiceLoader<RegisterCenter> serviceLoader = ServiceLoader.load(RegisterCenter.class);
        registerCenter = serviceLoader.findFirst().orElseThrow(() -> {
            log.error("not found RegisterCenter impl");
            return new RuntimeException("not found RegisterCenter impl");
        });
        registerCenter.init(apiProperties.getRegisterAddress(), apiProperties.getEnv());
    }


    protected void register(ServiceDefinition serviceDefinition, ServiceInstance serviceInstance) {
        registerCenter.register(serviceDefinition, serviceInstance);
    }
}
