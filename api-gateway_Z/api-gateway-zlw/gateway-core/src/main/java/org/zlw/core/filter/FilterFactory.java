package org.zlw.core.filter;

import org.zlw.core.context.GatewayContext;

/**
 * 工厂接口
 */
public interface FilterFactory {

    /**
     * 构建过滤器链条
     * @param ctx 上下文
     * @return
     * @throws Exception
     */
    GatewayFilterChain buildFilterChain(GatewayContext ctx) throws Exception;

    /**
     * 通过过滤器ID获取过滤器
     * @param filterId
     * @return
     * @param <T> 可能是多种类型
     * @throws Exception
     */
    <T> T getFilterInfo(String filterId) throws Exception;
}