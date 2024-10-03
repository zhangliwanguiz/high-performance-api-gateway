package org.zlw.register_center_api;

import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;

public interface RegisterCenter {
    void init(String registerAddress, String env);
    void register(ServiceDefinition serviceDefinition, ServiceInstance serviceInstance);
    void deregister(ServiceDefinition serviceDefinition, ServiceInstance serviceInstance);
    /**
     * 订阅所有服务变更
     */
    void subscribeAllServices(RegisterCenterListener registerCenterListener);
}
