package org.zlw.core.filter;

import lombok.extern.slf4j.Slf4j;
import org.zlw.core.context.GatewayContext;

import java.util.ArrayList;
import java.util.List;
/**
 * @DESCRIPTION: 过滤器链条类
 */
@Slf4j
public class GatewayFilterChain {
    /**
     * 一系列过滤器集合
     */
    private List<Filter> filters = new ArrayList<>();
    /**
     * 添加过滤器
     * @param filter
     * @return
     */

    public GatewayFilterChain addFilter(Filter filter){
        filters.add(filter);
        return this;
    }

    /**
     * 添加过滤器集合
     * @param filter
     * @return
     */
    public GatewayFilterChain addFilterList(List<Filter> filter){
        filters.addAll(filter);
        return this;
    }

    /**
     * 执行过滤器
     * @param ctx
     * @return
     * @throws Exception
     */
    public GatewayContext doFilter(GatewayContext ctx) throws Exception {
        if(filters.isEmpty()){
            return ctx;
        }
        try {
            for(Filter fl: filters){

                //执行过滤器
                fl.doFilter(ctx);
                //判断是否执行完成
                if (ctx.isTerminated()) {
                    break;
                }
            }
        }catch (Exception e){
            log.error("执行过滤器发生异常,异常信息：{}",e.getMessage());
            throw e;
        }
        return ctx;
    }
}
