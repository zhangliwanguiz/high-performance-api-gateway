package org.zlw.core.filter;

import org.zlw.core.context.GatewayContext;
/**
 * Filter接口  过滤器顶层接口
 */
public interface Filter {
    /**
     * 执行过滤器
     */
    void doFilter(GatewayContext ctx) throws  Exception;
    default int getOrder(){
        /**
         * 反射获取注解
         */
        FilterAspect annotation = this.getClass().getAnnotation(FilterAspect.class);
        if(annotation != null){
            return annotation.order();
        }
        return Integer.MAX_VALUE;
    };
}