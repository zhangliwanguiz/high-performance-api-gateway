package org.zlw.register_center_api;

import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;

import java.util.Set;

/**
 * 监听器用来做一些回调控制
 */
public interface RegisterCenterListener {
//服务定义，服务实例列表
    void onChange(ServiceDefinition serviceDefinition,
                  Set<ServiceInstance> serviceInstanceSet);
}
