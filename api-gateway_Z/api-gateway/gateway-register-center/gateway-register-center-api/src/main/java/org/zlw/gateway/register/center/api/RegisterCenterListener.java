package org.zlw.gateway.register.center.api;

import org.zlw.common.config.ServiceDefinition;
import org.zlw.common.config.ServiceInstance;

import java.util.Set;

public interface RegisterCenterListener {

    void onChange(ServiceDefinition serviceDefinition,
                  Set<ServiceInstance> serviceInstanceSet);
}
