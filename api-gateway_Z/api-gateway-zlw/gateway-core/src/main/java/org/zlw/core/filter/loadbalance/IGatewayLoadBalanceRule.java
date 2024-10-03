package org.zlw.core.filter.loadbalance;

import org.zlw.common.config.ServiceInstance;
import org.zlw.core.context.GatewayContext;

/**
 * 负载均衡顶级接口
 */
public interface IGatewayLoadBalanceRule {

    /**
     * 通过上下文参数获取服务实例
     */
    ServiceInstance choose(GatewayContext ctx);

    /**
     * 通过服务ID拿到对应的服务实例
     */
    ServiceInstance choose(String serviceId, boolean gray);
}

