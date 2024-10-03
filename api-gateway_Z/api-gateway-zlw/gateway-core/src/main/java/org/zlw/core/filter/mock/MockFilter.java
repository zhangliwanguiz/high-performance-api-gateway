package org.zlw.core.filter.mock;

import lombok.extern.slf4j.Slf4j;
import org.zlw.common.config.Rule;
import org.zlw.common.utils.JSONUtil;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.filter.Filter;
import org.zlw.core.filter.FilterAspect;
import org.zlw.core.helper.ResponseHelper;
import org.zlw.core.response.GatewayResponse;

import java.util.Map;

import static org.zlw.common.constants.FilterConst.*;

@Slf4j
@FilterAspect(id=MOCK_FILTER_ID,
        name = MOCK_FILTER_NAME,
        order = MOCK_FILTER_ORDER)
public class MockFilter implements Filter {
    @Override
    public void doFilter(GatewayContext ctx) throws Exception {
        Rule.FilterConfig config = ctx.getRule().getFilterConfig(MOCK_FILTER_ID);
        if (config == null) {
            return;
        }
//映射成map
        Map<String, String> map = JSONUtil.parse(config.getConfig(), Map.class);
        //GET 路径 :  值
        String value = map.get(ctx.getRequest().getMethod().name() + " " + ctx.getRequest().getPath());
        //命中规则
        if (value != null) {
            ctx.setResponse(GatewayResponse.buildGatewayResponse(value));
            ctx.written();
            ResponseHelper.writeResponse(ctx);
//            log.info("mock {} {} {}", ctx.getRequest().getMethod(), ctx.getRequest().getPath(), value);
            ctx.terminated();
        }
    }
}