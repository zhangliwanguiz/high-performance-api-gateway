package org.zlw.core.filter.gray;

import lombok.extern.slf4j.Slf4j;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.filter.Filter;
import org.zlw.core.filter.FilterAspect;

import static org.zlw.common.constants.FilterConst.*;

@Slf4j
@FilterAspect(id=GRAY_FILTER_ID,
        name = GRAY_FILTER_NAME,
        order = GRAY_FILTER_ORDER)
public class GrayFilter implements Filter {
    @Override
    public void doFilter(GatewayContext ctx) throws Exception {
        //测试灰度功能待时候使用
        String gray = ctx.getRequest().getHeaders().get("gray");
        if ("true".equals(gray)) {
            ctx.setGray(true);
        }
//选取一部分用户作为灰度用户
        String clientIp = ctx.getRequest().getClientIp();//获取客户端ip
        int res = clientIp.hashCode() & (1024 - 1); //等价于对1024取模
        if (res == 1) {
            //1024分之一对概率
            ctx.setGray(true);
        }

    }
}
