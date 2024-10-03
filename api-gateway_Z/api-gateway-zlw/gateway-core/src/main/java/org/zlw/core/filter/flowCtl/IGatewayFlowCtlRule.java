package org.zlw.core.filter.flowCtl;

import org.zlw.common.config.Rule;

/**
 * 执行限流的接口
 */
public interface IGatewayFlowCtlRule {

    void doFlowCtlFilter(Rule.FlowCtlConfig flowCtlConfig, String serviceId);

}
